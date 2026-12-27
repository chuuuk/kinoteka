package ua.kinoteka.app.data.remote

import android.content.Context
import com.google.firebase.FirebaseApp
import com.google.firebase.FirebaseOptions
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.ListenerRegistration
import com.google.firebase.firestore.SetOptions
import com.google.firebase.firestore.Source
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.tasks.await
import ua.kinoteka.app.BuildConfig
import ua.kinoteka.app.data.local.CustomListEntity
import ua.kinoteka.app.data.local.FilmEntity
import ua.kinoteka.app.data.model.AppUser
import ua.kinoteka.app.data.model.FilmNotification
import ua.kinoteka.app.data.model.FirebaseCustomConfig
import ua.kinoteka.app.data.model.MediaCategory
import ua.kinoteka.app.data.model.PeerFilmRecord
import ua.kinoteka.app.util.AppLogger
import ua.kinoteka.app.util.Formatters
import ua.kinoteka.app.util.LogSource
import ua.kinoteka.app.util.NotificationHelper

data class FirebaseAuthSnapshot(
    val isInitialized: Boolean = false,
    val isConfigured: Boolean = false,
    val isSignedIn: Boolean = false,
    val email: String? = null,
    val uid: String? = null,
    val displayName: String? = null,
    val projectId: String? = null
)

data class SharedApiKeys(
    val tmdbKey: String = "",
    val omdbKey: String = "",
    val geminiKey: String = "",
    val aiRoutingConfigJson: String = ""
) {
    val hasAny: Boolean
        get() = tmdbKey.isNotBlank() ||
            omdbKey.isNotBlank() ||
            geminiKey.isNotBlank() ||
            aiRoutingConfigJson.isNotBlank()
}

data class SharedSyncStats(
    val outgoingCount: Int = 0,
    val incomingCount: Int = 0
)

class FirebaseManager(private val context: Context) {

    companion object {
        val ADMIN_EMAIL: String get() = BuildConfig.ADMIN_EMAIL.trim()
        const val LEGACY_COLLECTION_FILMS = "films_db"
        const val COLLECTION_USERS = "users"
        const val SUBCOLLECTION_FILMS = "films"
        const val SUBCOLLECTION_LISTS = "lists"
        const val COLLECTION_SHARED_LISTS = "shared_lists"
        const val COLLECTION_NOTIFICATIONS = "notifications"
        const val COLLECTION_APP_CONFIG = "app_config"
        const val COLLECTION_TV_SPECIALS_CACHE = "tv_specials_cache"
        const val DOC_SHARED_KEYS = "shared_keys"
        const val DOC_LEGACY_MIGRATION = "legacy_migration"
        private const val CUSTOM_APP_PREFIX = "kinoteka_custom_"

        fun isAdminEmail(email: String?): Boolean = false

        fun pendingDocId(email: String): String {
            val normalized = email.trim().lowercase().replace(Regex("[^a-z0-9._-]"), "_")
            return "pending_$normalized"
        }

        fun stableCustomAppName(projectId: String): String =
            "$CUSTOM_APP_PREFIX${projectId.replace(Regex("[^a-zA-Z0-9_]"), "_")}"
    }

    private var activeApp: FirebaseApp? = null
    private var activeAuth: FirebaseAuth? = null
    private var activeFirestore: FirebaseFirestore? = null
    private var authListener: FirebaseAuth.AuthStateListener? = null

    private var personalFilmsListener: ListenerRegistration? = null
    private var personalListsListener: ListenerRegistration? = null
    private var ownedSharedListsListener: ListenerRegistration? = null
    private var incomingSharedByUidListener: ListenerRegistration? = null
    private var incomingSharedByEmailListener: ListenerRegistration? = null
    private val ownedSharedDocs = mutableMapOf<String, CustomListEntity>()
    private val incomingSharedByUidDocs = mutableMapOf<String, CustomListEntity>()
    private val incomingSharedByEmailDocs = mutableMapOf<String, CustomListEntity>()
    private val sharedListFilmListeners = mutableMapOf<String, ListenerRegistration>()
    private val peerFilmListeners = mutableMapOf<String, ListenerRegistration>()
    private val peerFilmsByUid = mutableMapOf<String, List<PeerFilmRecord>>()
    private var sharedKeysListener: ListenerRegistration? = null
    private var usersListener: ListenerRegistration? = null
    private var notificationsListener: ListenerRegistration? = null
    private var activeConfig: FirebaseCustomConfig? = null
    @Volatile
    private var lastSyncedSharedKeysSignature: String? = null

    private fun sharedKeysSignature(
        tmdbKey: String,
        omdbKey: String,
        geminiKey: String,
        aiRoutingConfigJson: String
    ): String = listOf(
        tmdbKey.trim(),
        omdbKey.trim(),
        geminiKey.trim(),
        aiRoutingConfigJson.trim()
    ).joinToString("\u001F")

    private val _authState = MutableStateFlow(FirebaseAuthSnapshot())
    val authState: StateFlow<FirebaseAuthSnapshot> = _authState.asStateFlow()

    private val _isSyncing = MutableStateFlow(false)
    val isSyncing: StateFlow<Boolean> = _isSyncing.asStateFlow()

    private val _sharedSyncStats = MutableStateFlow(SharedSyncStats())
    val sharedSyncStats: StateFlow<SharedSyncStats> = _sharedSyncStats.asStateFlow()

    private val _registeredUsers = MutableStateFlow<List<AppUser>>(emptyList())
    val registeredUsers: StateFlow<List<AppUser>> = _registeredUsers.asStateFlow()

    private val _peerFilmsSnapshot = MutableStateFlow<Map<String, List<PeerFilmRecord>>>(emptyMap())
    val peerFilmsSnapshot: StateFlow<Map<String, List<PeerFilmRecord>>> = _peerFilmsSnapshot.asStateFlow()

    private val _notifications = MutableStateFlow<List<FilmNotification>>(emptyList())
    val notifications: StateFlow<List<FilmNotification>> = _notifications.asStateFlow()

    val isSignedIn: Boolean get() = activeAuth?.currentUser != null
    val currentUid: String? get() = activeAuth?.currentUser?.uid
    val currentEmailNormalized: String?
        get() = activeAuth?.currentUser?.email?.trim()?.lowercase()?.takeIf { it.isNotBlank() }

    fun currentConfig(): FirebaseCustomConfig? = activeConfig

    @Synchronized
    fun initialize(customConfig: FirebaseCustomConfig?) {
        detachAuthListener()
        stopAccountSync()

        if (customConfig != null && customConfig.isValid()) {
            try {
                val stableName = stableCustomAppName(customConfig.projectId)
                val existingSame = FirebaseApp.getApps(context).firstOrNull { it.name == stableName }

                val app = if (existingSame != null &&
                    existingSame.options.apiKey == customConfig.apiKey &&
                    existingSame.options.applicationId == customConfig.appId
                ) {
                    existingSame
                } else {
                    FirebaseApp.getApps(context)
                        .filter { it.name.startsWith(CUSTOM_APP_PREFIX) }
                        .forEach { oldApp -> runCatching { oldApp.delete() } }

                    val builder = FirebaseOptions.Builder()
                        .setProjectId(customConfig.projectId)
                        .setApiKey(customConfig.apiKey)
                        .setApplicationId(customConfig.appId)
                    if (customConfig.storageBucket.isNotBlank()) {
                        builder.setStorageBucket(customConfig.storageBucket)
                    }
                    FirebaseApp.initializeApp(context, builder.build(), stableName)
                }

                activeApp = app
                activeConfig = customConfig
                activeAuth = FirebaseAuth.getInstance(app)
                activeFirestore = FirebaseFirestore.getInstance(app)
                attachAuthListener()
                updateAuthState()
                AppLogger.info(LogSource.FIREBASE, "Ініціалізовано Firebase: ${customConfig.projectId}")
            } catch (e: Exception) {
                AppLogger.error(LogSource.FIREBASE, "Помилка ініціалізації Firebase", e)
                activeApp = null
                activeAuth = null
                activeFirestore = null
                updateAuthState()
            }
        } else {
            val defaultApp = runCatching {
                FirebaseApp.getApps(context).firstOrNull { it.name == FirebaseApp.DEFAULT_APP_NAME }
                    ?: FirebaseApp.initializeApp(context)
            }.getOrNull()

            if (defaultApp != null) {
                activeApp = defaultApp
                activeConfig = FirebaseCustomConfig(
                    projectId = defaultApp.options.projectId.orEmpty(),
                    apiKey = defaultApp.options.apiKey,
                    appId = defaultApp.options.applicationId,
                    storageBucket = defaultApp.options.storageBucket.orEmpty()
                )
                activeAuth = FirebaseAuth.getInstance(defaultApp)
                activeFirestore = FirebaseFirestore.getInstance(defaultApp)
                attachAuthListener()
                updateAuthState()
                AppLogger.info(LogSource.FIREBASE, "Використовується стандартний Firebase: ${defaultApp.options.projectId}")
            } else {
                activeApp = null
                activeConfig = null
                activeAuth = null
                activeFirestore = null
                updateAuthState()
                AppLogger.info(LogSource.FIREBASE, "Firebase не налаштовано — імпортуйте конфіг для входу")
            }
        }
    }

    private fun attachAuthListener() {
        val auth = activeAuth ?: return
        val listener = FirebaseAuth.AuthStateListener {
            updateAuthState()
        }
        authListener = listener
        auth.addAuthStateListener(listener)
    }

    private fun detachAuthListener() {
        val auth = activeAuth
        val listener = authListener
        if (auth != null && listener != null) {
            runCatching { auth.removeAuthStateListener(listener) }
        }
        authListener = null
    }

    private fun updateAuthState() {
        val user: FirebaseUser? = activeAuth?.currentUser
        _authState.value = FirebaseAuthSnapshot(
            isInitialized = true,
            isConfigured = activeApp != null,
            isSignedIn = user != null,
            email = user?.email,
            uid = user?.uid,
            displayName = user?.displayName,
            projectId = activeConfig?.projectId
        )
    }

    suspend fun signIn(email: String, password: String): Result<FirebaseUser> {
        val auth = activeAuth ?: return Result.failure(
            IllegalStateException("Firebase не підключено. Імпортуйте конфіг (.txt / .json) або підключіть свій Firebase.")
        )
        return try {
            AppLogger.info(LogSource.FIREBASE, "Спроба входу для $email")
            val result = auth.signInWithEmailAndPassword(email.trim(), password).await()
            val user = result.user ?: error("Не вдалося отримати дані користувача")
            updateAuthState()
            AppLogger.info(LogSource.FIREBASE, "Успішний вхід: ${user.email}")
            Result.success(user)
        } catch (e: Exception) {
            AppLogger.error(LogSource.FIREBASE, "Помилка входу", e)
            val msg = when {
                e.message?.contains("INVALID_LOGIN_CREDENTIALS", ignoreCase = true) == true ||
                e.message?.contains("password is invalid", ignoreCase = true) == true ||
                e.message?.contains("no user record", ignoreCase = true) == true ->
                    "Невірний email або пароль"
                e.message?.contains("badly formatted", ignoreCase = true) == true ->
                    "Некоректний формат email"
                e.message?.contains("network", ignoreCase = true) == true ->
                    "Немає підключення до мережі"
                else -> e.localizedMessage ?: "Помилка входу в Firebase"
            }
            Result.failure(IllegalStateException(msg, e))
        }
    }

    fun signOut() {
        stopAccountSync()
        runCatching { activeAuth?.signOut() }
        _registeredUsers.value = emptyList()
        _notifications.value = emptyList()
        updateAuthState()
        AppLogger.info(LogSource.FIREBASE, "Вихід з акаунту виконано")
    }

    suspend fun upsertCurrentUser(displayName: String, preferRemote: Boolean = true) {
        val db = activeFirestore ?: return
        val user = activeAuth?.currentUser ?: return
        val email = user.email.orEmpty().trim()

        var remoteName: String? = null
        try {
            val doc = db.collection(COLLECTION_USERS).document(user.uid).get(Source.SERVER).await()
            remoteName = doc.getString("displayName")?.trim()?.takeIf { it.isNotBlank() }
        } catch (_: Exception) {}

        val resolvedName = if (preferRemote) {
            remoteName.orEmpty()
                .ifBlank { displayName.trim() }
                .ifBlank { user.displayName?.trim().orEmpty() }
                .ifBlank { email.substringBefore("@") }
                .ifBlank { "Користувач" }
        } else {
            displayName.trim()
                .ifBlank { remoteName.orEmpty() }
                .ifBlank { user.displayName?.trim().orEmpty() }
                .ifBlank { email.substringBefore("@") }
                .ifBlank { "Користувач" }
        }

        try {
            val currentDoc = runCatching {
                db.collection(COLLECTION_USERS).document(user.uid).get().await()
            }.getOrNull()
            val existingIsAdmin = currentDoc?.getBoolean("isAdmin") == true

            val payload = hashMapOf<String, Any>(
                "uid" to user.uid,
                "displayName" to resolvedName,
                "email" to email,
                "isPending" to false,
                "updatedAt" to System.currentTimeMillis()
            )
            if (existingIsAdmin) {
                payload["isAdmin"] = true
            }
            db.collection(COLLECTION_USERS)
                .document(user.uid)
                .set(payload, SetOptions.merge())
                .await()
            AppLogger.info(LogSource.FIREBASE, "Профіль збережено у $COLLECTION_USERS/${user.uid}: $resolvedName")
        } catch (e: Exception) {
            AppLogger.warn(LogSource.FIREBASE, "Не вдалося зберегти профіль у $COLLECTION_USERS: ${e.message}")
        }
    }

    /**
     * Synchronizes the signed-in user's profile in `users/{uid}`, automatically sets `isAdmin = true`
     * for the designated Admin account (configured via `ADMIN_EMAIL` in `local.properties`), and auto-merges any pre-added
     * pending document (`users/pending_{normalizedEmail}`) including its `allowedContacts` and
     * any `shared_lists` references before deleting the temporary pending document.
     */
    suspend fun syncCurrentUserProfileAndMergePending(fallbackDisplayName: String): String {
        val db = activeFirestore ?: return fallbackDisplayName
        val user = activeAuth?.currentUser ?: return fallbackDisplayName
        val uid = user.uid
        val email = user.email.orEmpty().trim()
        val normEmail = email.lowercase()

        var existingDisplayName: String? = null
        var existingHasAllowedContacts = false
        var existingIsAdmin = false
        try {
            val currentDoc = runCatching {
                db.collection(COLLECTION_USERS).document(uid).get(Source.SERVER).await()
            }.getOrElse {
                db.collection(COLLECTION_USERS).document(uid).get().await()
            }
            if (currentDoc.exists()) {
                existingDisplayName = currentDoc.getString("displayName")?.trim()?.takeIf { it.isNotBlank() }
                existingHasAllowedContacts = currentDoc.contains("allowedContacts")
                existingIsAdmin = currentDoc.getBoolean("isAdmin") == true
            }
        } catch (e: Exception) {
            AppLogger.warn(LogSource.FIREBASE, "Не вдалося прочитати $COLLECTION_USERS/$uid: ${e.message}")
        }

        // Check for pre-created pending document matching this email (`users/pending_{normalizedEmail}`)
        var migratedAllowedContacts: List<String>? = null
        var pendingDisplayName: String? = null
        if (normEmail.isNotBlank()) {
            val expectedPendingId = pendingDocId(normEmail)
            val pendingDoc = runCatching {
                val direct = db.collection(COLLECTION_USERS).document(expectedPendingId).get(Source.SERVER).await()
                if (direct.exists()) {
                    direct
                } else {
                    // Fallback scan in case pending doc used a different pending_* id with same email
                    db.collection(COLLECTION_USERS)
                        .whereEqualTo("isPending", true)
                        .get(Source.SERVER)
                        .await()
                        .documents
                        .firstOrNull { d ->
                            d.id != uid && d.getString("email")?.trim()?.equals(normEmail, ignoreCase = true) == true
                        }
                }
            }.getOrNull()

            if (pendingDoc != null && pendingDoc.exists()) {
                val oldPendingId = pendingDoc.id
                pendingDisplayName = pendingDoc.getString("displayName")?.trim()?.takeIf { it.isNotBlank() }
                val rawContacts = (pendingDoc.get("allowedContacts") as? List<*>)
                    ?.mapNotNull { it?.toString()?.trim()?.takeIf { s -> s.isNotBlank() } }
                    ?.distinct()
                if (rawContacts != null) {
                    migratedAllowedContacts = rawContacts
                }

                // 1. Migrate any shared_lists referencing oldPendingId -> uid
                runCatching {
                    val sharedSnap = db.collection(COLLECTION_SHARED_LISTS).get(Source.SERVER).await()
                    sharedSnap.documents.forEach { listDoc ->
                        val owner = listDoc.getString("ownerUid").orEmpty()
                        val sharedWith = (listDoc.get("sharedWithUids") as? List<*>)
                            ?.mapNotNull { it?.toString()?.takeIf { s -> s.isNotBlank() } }
                            .orEmpty()
                        val updates = hashMapOf<String, Any>()
                        if (owner == oldPendingId) {
                            updates["ownerUid"] = uid
                        }
                        if (sharedWith.contains(oldPendingId)) {
                            updates["sharedWithUids"] = sharedWith.map { if (it == oldPendingId) uid else it }.distinct()
                        }
                        if (updates.isNotEmpty()) {
                            listDoc.reference.set(updates, SetOptions.merge()).await()
                        }
                    }
                }.onFailure { err ->
                    AppLogger.warn(LogSource.FIREBASE, "Помилка міграції shared_lists для $oldPendingId: ${err.message}")
                }

                // 2. Replace any oldPendingId references inside other users' allowedContacts with normEmail
                runCatching {
                    val allUsersSnap = db.collection(COLLECTION_USERS).get(Source.SERVER).await()
                    allUsersSnap.documents.forEach { otherDoc ->
                        if (otherDoc.id == oldPendingId || otherDoc.id == uid) return@forEach
                        val contacts = (otherDoc.get("allowedContacts") as? List<*>)
                            ?.mapNotNull { it?.toString()?.trim()?.takeIf { s -> s.isNotBlank() } }
                            ?: return@forEach
                        if (contacts.contains(oldPendingId)) {
                            val updated = contacts.map { if (it == oldPendingId) normEmail else it }.distinct()
                            otherDoc.reference.set(mapOf("allowedContacts" to updated), SetOptions.merge()).await()
                        }
                    }
                }

                // 3. Delete temporary pending document after reading its fields
                runCatching {
                    pendingDoc.reference.delete().await()
                    AppLogger.info(LogSource.FIREBASE, "Об'єднано та видалено тимчасовий профіль $oldPendingId -> $uid")
                }.onFailure { err ->
                    AppLogger.warn(LogSource.FIREBASE, "Не вдалося видалити $oldPendingId: ${err.message}")
                }
            }
        }

        val resolvedName = existingDisplayName
            ?: pendingDisplayName
            ?: fallbackDisplayName.trim().takeIf { it.isNotBlank() }
            ?: user.displayName?.trim()?.takeIf { it.isNotBlank() }
            ?: email.substringBefore("@").takeIf { it.isNotBlank() }
            ?: "Користувач"

        try {
            val payload = hashMapOf<String, Any>(
                "uid" to uid,
                "displayName" to resolvedName,
                "email" to email,
                "isPending" to false,
                "updatedAt" to System.currentTimeMillis()
            )
            if (existingIsAdmin) {
                payload["isAdmin"] = true
            }
            if (!existingHasAllowedContacts && migratedAllowedContacts != null) {
                payload["allowedContacts"] = migratedAllowedContacts
            }
            db.collection(COLLECTION_USERS)
                .document(uid)
                .set(payload, SetOptions.merge())
                .await()
            AppLogger.info(
                LogSource.FIREBASE,
                "Профіль синхронізовано ($COLLECTION_USERS/$uid, isAdmin=$existingIsAdmin, mergedPending=${migratedAllowedContacts != null})"
            )
        } catch (e: Exception) {
            AppLogger.warn(LogSource.FIREBASE, "Помилка оновлення $COLLECTION_USERS/$uid: ${e.message}")
        }

        return resolvedName
    }

    /**
     * Fetches the authenticated user's saved nickname from `users/{uid}` (server-first, cache fallback).
     */
    suspend fun fetchCurrentUserDisplayName(): String? {
        val db = activeFirestore ?: return null
        val uid = currentUid ?: return null
        return try {
            val doc = runCatching {
                db.collection(COLLECTION_USERS).document(uid).get(Source.SERVER).await()
            }.getOrElse {
                db.collection(COLLECTION_USERS).document(uid).get().await()
            }
            doc.getString("displayName")?.trim()?.takeIf { it.isNotBlank() }
        } catch (e: Exception) {
            AppLogger.warn(LogSource.FIREBASE, "Не вдалося прочитати нікнейм із $COLLECTION_USERS/$uid: ${e.message}")
            null
        }
    }

    /**
     * One-time legacy migration from global `films_db` -> `users/{uid}/films` for the primary account only.
     * Ensures the primary account preserves existing movies while a newly logged-in 2nd account starts clean.
     */
    suspend fun migrateLegacyFilmsIfEligible(displayName: String) {
        val db = activeFirestore ?: return
        val user = activeAuth?.currentUser ?: return
        val uid = user.uid

        try {
            val userDocRef = db.collection(COLLECTION_USERS).document(uid)
            val userDoc = userDocRef.get(Source.SERVER).await()
            if (userDoc.getBoolean("legacyMigrated") == true) return

            // If user already has personal films, mark migrated and skip
            val existingPersonal = userDocRef.collection(SUBCOLLECTION_FILMS).limit(1).get(Source.SERVER).await()
            if (!existingPersonal.isEmpty) {
                userDocRef.set(mapOf("legacyMigrated" to true), SetOptions.merge()).await()
                return
            }

            // Check if another user already claimed legacy migration
            val markerRef = db.collection(COLLECTION_APP_CONFIG).document(DOC_LEGACY_MIGRATION)
            val markerDoc = runCatching { markerRef.get(Source.SERVER).await() }.getOrNull()
            val claimedBy = markerDoc?.getString("migratedByUid").orEmpty()
            if (claimedBy.isNotBlank() && claimedBy != uid) {
                userDocRef.set(mapOf("legacyMigrated" to true), SetOptions.merge()).await()
                AppLogger.info(LogSource.FIREBASE, "Legacy films_db вже перенесено іншим акаунтом — новий акаунт починає чисто")
                return
            }

            val legacySnap = db.collection(LEGACY_COLLECTION_FILMS).get(Source.SERVER).await()
            if (legacySnap.isEmpty) {
                userDocRef.set(mapOf("legacyMigrated" to true), SetOptions.merge()).await()
                return
            }

            val emailPrefix = user.email?.substringBefore("@")?.trim().orEmpty()
            val cleanDisplay = displayName.trim()
            val fbDisplay = user.displayName?.trim().orEmpty()
            val ownerAliases = listOf(cleanDisplay, fbDisplay, emailPrefix)
                .filter { it.isNotBlank() }
                .map { it.lowercase() }
                .toSet()

            val allLegacyFilms = legacySnap.documents.mapNotNull { parseFilmDocument(it, isPersonal = true) }
            val matchedFilms = allLegacyFilms.filter { film ->
                val added = film.addedBy.trim().lowercase()
                added.isEmpty() ||
                    added == "користувач" ||
                    added == "локальний користувач" ||
                    ownerAliases.contains(added)
            }

            if (matchedFilms.isNotEmpty()) {
                AppLogger.info(LogSource.FIREBASE, "Одноразова міграція ${matchedFilms.size} фільмів із films_db у users/$uid/films")
                val discoveredLists = mutableSetOf<String>()
                matchedFilms.chunked(400).forEach { chunk ->
                    val batch = db.batch()
                    chunk.forEach { film ->
                        val docRef = userDocRef.collection(SUBCOLLECTION_FILMS).document(film.id)
                        batch.set(docRef, filmToFirestoreMap(film), SetOptions.merge())
                        film.customLists.forEach { if (it.isNotBlank()) discoveredLists.add(it) }
                    }
                    batch.commit().await()
                }
                if (discoveredLists.isNotEmpty()) {
                    val listBatch = db.batch()
                    discoveredLists.forEachIndexed { idx, name ->
                        val ref = userDocRef.collection(SUBCOLLECTION_LISTS).document(name)
                        listBatch.set(
                            ref,
                            hashMapOf(
                                "name" to name,
                                "sortOrder" to idx,
                                "createdAt" to System.currentTimeMillis()
                            ),
                            SetOptions.merge()
                        )
                    }
                    listBatch.commit().await()
                }
                runCatching {
                    markerRef.set(
                        mapOf("migratedByUid" to uid, "migratedAt" to System.currentTimeMillis()),
                        SetOptions.merge()
                    ).await()
                }
            }

            userDocRef.set(mapOf("legacyMigrated" to true), SetOptions.merge()).await()
        } catch (e: Exception) {
            AppLogger.warn(LogSource.FIREBASE, "Міграція legacy films_db пропущена: ${e.message}")
        }
    }

    private fun parseFilmDocument(doc: DocumentSnapshot, isPersonal: Boolean): FilmEntity? = runCatching {
        val tmdbId = (doc.getLong("tmdbId") ?: return@runCatching null).toInt()
        val mediaType = doc.getString("mediaType") ?: "movie"
        val genreIds = (doc.get("genreIds") as? List<*>)
            ?.mapNotNull { (it as? Number)?.toInt() }
            ?: emptyList()
        val genres = (doc.get("genres") as? List<*>)
            ?.mapNotNull { it?.toString()?.takeIf { s -> s.isNotBlank() } }
            ?: emptyList()
        val countries = (doc.get("countries") as? List<*>)
            ?.mapNotNull { it?.toString()?.takeIf { s -> s.isNotBlank() } }
            ?.map { Formatters.localizeCountry(it) }
            ?.distinct()
            ?: emptyList()
        val customLists = (doc.get("customLists") as? List<*>)
            ?.mapNotNull { it?.toString()?.takeIf { s -> s.isNotBlank() } }
            ?: emptyList()
        val vibeTags = (doc.get("vibeTags") as? List<*>)
            ?.mapNotNull { it?.toString()?.trim()?.takeIf { s -> s.isNotBlank() } }
            ?.distinct()
            ?.take(3)
            ?: emptyList()
        val themedEpisodes = ua.kinoteka.app.data.model.ThemedEpisodeSerializer.fromFirestoreList(
            doc.get("themedEpisodes")
        )
        val themedEpisodesJson = if (themedEpisodes.isNotEmpty()) {
            ua.kinoteka.app.data.model.ThemedEpisodeSerializer.toJson(themedEpisodes)
        } else {
            "[]"
        }

        val rawOverview = doc.getString("overview").orEmpty()
        val sanitizedOverview = if (Formatters.hasUkrainianOverview(rawOverview)) rawOverview else ""

        FilmEntity(
            id = doc.id,
            tmdbId = tmdbId,
            mediaType = mediaType,
            category = doc.getString("category")
                ?: MediaCategory.resolve(mediaType, genreIds).key,
            titleUk = doc.getString("titleUk").orEmpty(),
            originalTitle = doc.getString("originalTitle").orEmpty(),
            overview = sanitizedOverview,
            overviewEn = doc.getString("overviewEn"),
            posterUrl = doc.getString("posterUrl"),
            year = doc.getLong("year")?.toInt(),
            imdbId = doc.getString("imdbId"),
            imdbRating = doc.getDouble("imdbRating"),
            tmdbRating = doc.getDouble("tmdbRating"),
            genres = genres,
            genreIds = genreIds,
            countries = countries,
            runtimeMinutes = doc.getLong("runtimeMinutes")?.toInt(),
            seasonsCount = doc.getLong("seasonsCount")?.toInt(),
            trailerKey = doc.getString("trailerKey"),
            isWatched = doc.getBoolean("isWatched") ?: false,
            isRewatch = doc.getBoolean("isRewatch") ?: false,
            isFavorite = doc.getBoolean("isFavorite") ?: false,
            customLists = customLists,
            addedBy = doc.getString("addedByName")?.takeIf { it.isNotBlank() }
                ?: doc.getString("addedBy")
                ?: "Користувач",
            addedByUid = doc.getString("addedByUid").orEmpty(),
            addedAt = doc.getLong("addedAt") ?: System.currentTimeMillis(),
            updatedAt = doc.getLong("updatedAt") ?: System.currentTimeMillis(),
            isPersonal = isPersonal,
            collectionId = doc.getLong("collectionId")?.toInt()?.takeIf { it > 0 },
            collectionName = doc.getString("collectionName")?.takeIf { it.isNotBlank() },
            theatricalReleaseDate = doc.getString("theatricalReleaseDate")?.takeIf { it.isNotBlank() },
            digitalReleaseDate = doc.getString("digitalReleaseDate")?.takeIf { it.isNotBlank() },
            vibeTags = vibeTags,
            themedEpisodesJson = themedEpisodesJson,
            seasonNumber = doc.getLong("seasonNumber")?.toInt() ?: 0,
            episodeNumber = doc.getLong("episodeNumber")?.toInt() ?: 0,
            inWatchlist = doc.getBoolean("inWatchlist") ?: customLists.isEmpty(),
            tasteRating = doc.getLong("tasteRating")?.toInt(),
            parentTmdbId = doc.getLong("parentTmdbId")?.toInt() ?: 0,
            parentImdbId = doc.getString("parentImdbId"),
            parentCanonicalKey = doc.getString("parentCanonicalKey").orEmpty(),
            episodeTitle = doc.getString("episodeTitle"),
            episodeAirYear = doc.getLong("episodeAirYear")?.toInt(),
            seriesStackKey = doc.getString("seriesStackKey").orEmpty(),
            seriesStackId = doc.getString("seriesStackId").orEmpty()
        )
    }.getOrNull()

    private fun filmToFirestoreMap(film: FilmEntity): HashMap<String, Any?> {
        val map = hashMapOf<String, Any?>(
            "tmdbId" to film.tmdbId,
            "mediaType" to film.mediaType,
            "category" to film.category,
            "titleUk" to film.titleUk,
            "originalTitle" to film.originalTitle,
            "overview" to film.overview,
            "overviewEn" to film.overviewEn,
            "posterUrl" to film.posterUrl,
            "year" to film.year,
            "imdbId" to film.imdbId,
            "imdbRating" to film.imdbRating,
            "tmdbRating" to film.tmdbRating,
            "genres" to film.genres,
            "genreIds" to film.genreIds,
            "countries" to film.countries,
            "runtimeMinutes" to film.runtimeMinutes,
            "seasonsCount" to film.seasonsCount,
            "trailerKey" to film.trailerKey,
            "isWatched" to film.isWatched,
            "isRewatch" to film.isRewatch,
            "isFavorite" to film.isFavorite,
            "customLists" to film.customLists,
            "inWatchlist" to film.inWatchlist,
            "addedBy" to film.addedBy,
            "addedByName" to film.addedBy,
            "addedByUid" to film.addedByUid,
            "addedAt" to film.addedAt,
            "updatedAt" to film.updatedAt,
            "collectionId" to film.collectionId,
            "collectionName" to film.collectionName,
            "theatricalReleaseDate" to film.theatricalReleaseDate,
            "digitalReleaseDate" to film.digitalReleaseDate,
            "seasonNumber" to film.seasonNumber,
            "episodeNumber" to film.episodeNumber,
            "tasteRating" to film.tasteRating,
            "parentTmdbId" to film.parentTmdbId,
            "parentImdbId" to film.parentImdbId,
            "parentCanonicalKey" to film.parentCanonicalKey,
            "episodeTitle" to film.episodeTitle,
            "episodeAirYear" to film.episodeAirYear,
            "seriesStackKey" to film.seriesStackKey,
            "seriesStackId" to film.seriesStackId
        )
        // Non-destructive merge: never overwrite existing Firestore vibeTags or themedEpisodes with empty lists
        if (film.vibeTags.isNotEmpty()) {
            map["vibeTags"] = film.vibeTags
        }
        val themedList = ua.kinoteka.app.data.model.ThemedEpisodeSerializer.fromJson(film.themedEpisodesJson)
        if (themedList.isNotEmpty()) {
            map["themedEpisodes"] = ua.kinoteka.app.data.model.ThemedEpisodeSerializer.toFirestoreList(themedList)
        }
        return map
    }

    private fun parseSharedListDocument(doc: DocumentSnapshot): CustomListEntity? {
        val docId = doc.id.trim()
        if (docId.isBlank()) return null
        val title = doc.getString("title")?.trim()?.takeIf { it.isNotEmpty() }
            ?: doc.getString("name")?.trim()?.takeIf { it.isNotEmpty() }
            ?: docId
        val ownerUid = doc.getString("ownerUid").orEmpty().trim()
        val ownerEmail = doc.getString("ownerEmail").orEmpty().trim().lowercase()
        val sharedWithUids = (doc.get("sharedWithUids") as? List<*>)
            ?.mapNotNull { it?.toString()?.trim()?.takeIf { s -> s.isNotBlank() } }
            ?.distinct()
            ?: emptyList()
        val sharedWithEmails = (doc.get("sharedWithEmails") as? List<*>)
            ?.mapNotNull { it?.toString()?.trim()?.lowercase()?.takeIf { s -> s.isNotBlank() } }
            ?.distinct()
            ?: emptyList()
        return CustomListEntity(
            name = title,
            sortOrder = (doc.getLong("sortOrder") ?: 0L).toInt(),
            createdAt = doc.getLong("createdAt") ?: System.currentTimeMillis(),
            isShared = true,
            ownerUid = ownerUid,
            sharedWithUids = sharedWithUids,
            listId = docId,
            ownerEmail = ownerEmail,
            sharedWithEmails = sharedWithEmails
        )
    }

    fun startAccountSync(
        onPersonalFilms: (films: List<FilmEntity>, isFromServer: Boolean) -> Unit,
        onPersonalLists: (lists: List<CustomListEntity>, isFromServer: Boolean) -> Unit,
        onSharedLists: (lists: List<CustomListEntity>, isFromServer: Boolean) -> Unit,
        onSharedListFilms: (listDocId: String, films: List<FilmEntity>) -> Unit,
        onSharedListRemoved: (listDocId: String) -> Unit,
        onSharedKeys: (SharedApiKeys) -> Unit,
        onRemoteTabOrder: (List<String>) -> Unit = {},
        onRemoteDisplayName: (String) -> Unit = {}
    ) {
        stopAccountSync()
        val db = activeFirestore ?: return
        val uid = currentUid ?: return
        val normEmail = currentEmailNormalized

        _isSyncing.value = true
        AppLogger.info(LogSource.FIREBASE, "Запуск ізольованої синхронізації для users/$uid")

        val personalFilmsCol = db.collection(COLLECTION_USERS).document(uid).collection(SUBCOLLECTION_FILMS)
        val personalListsCol = db.collection(COLLECTION_USERS).document(uid).collection(SUBCOLLECTION_LISTS)

        // 1. Immediate server pull for personal films
        personalFilmsCol
            .get(Source.SERVER)
            .addOnSuccessListener { snapshot ->
                val films = snapshot.documents.mapNotNull { parseFilmDocument(it, isPersonal = true) }
                AppLogger.info(LogSource.FIREBASE, "Особиста бібліотека users/$uid/films: ${films.size} записів")
                onPersonalFilms(films, true)
                _isSyncing.value = false
            }
            .addOnFailureListener { error ->
                AppLogger.warn(LogSource.FIREBASE, "Серверний запит users/$uid/films не вдався: ${error.message}")
                _isSyncing.value = false
            }

        // 2. Real-time personal films listener
        personalFilmsListener = personalFilmsCol
            .addSnapshotListener { snapshot, error ->
                if (error != null) {
                    AppLogger.error(LogSource.FIREBASE, "Помилка слухача users/$uid/films", error)
                    _isSyncing.value = false
                    return@addSnapshotListener
                }
                if (snapshot == null) return@addSnapshotListener
                val fromServer = !snapshot.metadata.isFromCache
                val films = snapshot.documents.mapNotNull { parseFilmDocument(it, isPersonal = true) }
                if (fromServer || films.isNotEmpty()) {
                    onPersonalFilms(films, fromServer)
                }
                if (fromServer) {
                    _isSyncing.value = false
                }
            }

        // 3. Real-time personal custom lists listener
        personalListsListener = personalListsCol
            .addSnapshotListener { snapshot, error ->
                if (error != null) {
                    AppLogger.warn(LogSource.FIREBASE, "Помилка слухача users/$uid/lists: ${error.message}")
                    return@addSnapshotListener
                }
                if (snapshot == null) return@addSnapshotListener
                val fromServer = !snapshot.metadata.isFromCache
                val lists = snapshot.documents.mapNotNull { doc ->
                    val name = doc.getString("name")?.trim()?.takeIf { it.isNotEmpty() } ?: doc.id
                    if (name.isBlank()) return@mapNotNull null
                    CustomListEntity(
                        name = name,
                        sortOrder = (doc.getLong("sortOrder") ?: 0L).toInt(),
                        createdAt = doc.getLong("createdAt") ?: System.currentTimeMillis(),
                        isShared = false,
                        ownerUid = uid,
                        sharedWithUids = emptyList()
                    )
                }
                if (fromServer || lists.isNotEmpty()) {
                    onPersonalLists(lists, fromServer)
                }
            }

        // 4. Targeted dual-key real-time shared lists listeners (ownerUid + sharedWithUids + sharedWithEmails)
        fun emitMergedSharedLists(fromServer: Boolean) {
            val merged = linkedMapOf<String, CustomListEntity>()
            ownedSharedDocs.forEach { (id, entity) -> merged[id] = entity }
            incomingSharedByUidDocs.forEach { (id, entity) -> merged.putIfAbsent(id, entity) }
            incomingSharedByEmailDocs.forEach { (id, entity) -> merged.putIfAbsent(id, entity) }

            val visibleLists = merged.values.toList()
            val visibleIds = merged.keys.toSet()

            val outgoingCount = visibleLists.count { it.ownerUid == uid }
            val incomingCount = visibleLists.count { it.ownerUid != uid }
            _sharedSyncStats.value = SharedSyncStats(
                outgoingCount = outgoingCount,
                incomingCount = incomingCount
            )

            // Detach film listeners for removed/unshared lists
            val staleIds = sharedListFilmListeners.keys.filter { !visibleIds.contains(it) }
            staleIds.forEach { staleId ->
                sharedListFilmListeners.remove(staleId)?.remove()
                onSharedListRemoved(staleId)
            }

            // Attach film listeners for newly visible shared lists keyed by canonical listId (docId)
            visibleIds.forEach { docId ->
                if (!sharedListFilmListeners.containsKey(docId)) {
                    val reg = db.collection(COLLECTION_SHARED_LISTS)
                        .document(docId)
                        .collection(SUBCOLLECTION_FILMS)
                        .addSnapshotListener { filmSnap, filmErr ->
                            if (filmErr != null || filmSnap == null) return@addSnapshotListener
                            val sharedFilms = filmSnap.documents.mapNotNull {
                                parseFilmDocument(it, isPersonal = false)
                            }
                            onSharedListFilms(docId, sharedFilms)
                        }
                    sharedListFilmListeners[docId] = reg
                }
            }

            if (fromServer || visibleLists.isNotEmpty()) {
                onSharedLists(visibleLists, fromServer)
            }
        }

        ownedSharedListsListener = db.collection(COLLECTION_SHARED_LISTS)
            .whereEqualTo("ownerUid", uid)
            .addSnapshotListener { snapshot, error ->
                if (error != null) {
                    AppLogger.warn(LogSource.FIREBASE, "Помилка слухача власних $COLLECTION_SHARED_LISTS: ${error.message}")
                    return@addSnapshotListener
                }
                if (snapshot == null) return@addSnapshotListener
                ownedSharedDocs.clear()
                snapshot.documents.mapNotNull(::parseSharedListDocument).forEach { entity ->
                    ownedSharedDocs[entity.cloudDocId] = entity
                }
                emitMergedSharedLists(!snapshot.metadata.isFromCache)
            }

        incomingSharedByUidListener = db.collection(COLLECTION_SHARED_LISTS)
            .whereArrayContains("sharedWithUids", uid)
            .addSnapshotListener { snapshot, error ->
                if (error != null) {
                    AppLogger.warn(LogSource.FIREBASE, "Помилка слухача вхідних (UID) $COLLECTION_SHARED_LISTS: ${error.message}")
                    return@addSnapshotListener
                }
                if (snapshot == null) return@addSnapshotListener
                incomingSharedByUidDocs.clear()
                snapshot.documents.mapNotNull(::parseSharedListDocument).forEach { entity ->
                    incomingSharedByUidDocs[entity.cloudDocId] = entity
                }
                emitMergedSharedLists(!snapshot.metadata.isFromCache)
            }

        if (!normEmail.isNullOrBlank()) {
            incomingSharedByEmailListener = db.collection(COLLECTION_SHARED_LISTS)
                .whereArrayContains("sharedWithEmails", normEmail)
                .addSnapshotListener { snapshot, error ->
                    if (error != null) {
                        AppLogger.warn(LogSource.FIREBASE, "Помилка слухача вхідних (Email) $COLLECTION_SHARED_LISTS: ${error.message}")
                        return@addSnapshotListener
                    }
                    if (snapshot == null) return@addSnapshotListener
                    incomingSharedByEmailDocs.clear()
                    snapshot.documents.mapNotNull(::parseSharedListDocument).forEach { entity ->
                        incomingSharedByEmailDocs[entity.cloudDocId] = entity
                    }
                    emitMergedSharedLists(!snapshot.metadata.isFromCache)
                }
        }

        // 5. Shared API keys & unified AI routing config listener (single source of truth managed by Admin)
        sharedKeysListener = db.collection(COLLECTION_APP_CONFIG)
            .document(DOC_SHARED_KEYS)
            .addSnapshotListener { doc, error ->
                if (error != null || doc == null || !doc.exists()) return@addSnapshotListener
                val keys = SharedApiKeys(
                    tmdbKey = doc.getString("tmdbKey").orEmpty().trim(),
                    omdbKey = doc.getString("omdbKey").orEmpty().trim(),
                    geminiKey = doc.getString("geminiKey").orEmpty().trim(),
                    aiRoutingConfigJson = doc.getString("aiRoutingConfigJson").orEmpty().trim()
                )
                lastSyncedSharedKeysSignature = sharedKeysSignature(
                    keys.tmdbKey,
                    keys.omdbKey,
                    keys.geminiKey,
                    keys.aiRoutingConfigJson
                )
                if (keys.hasAny) {
                    onSharedKeys(keys)
                }
            }

        // 6. Real-time Users discovery listener (filters out only doc.id == currentUid downstream)
        usersListener = db.collection(COLLECTION_USERS)
            .addSnapshotListener { snapshot, error ->
                if (error != null) {
                    AppLogger.warn(LogSource.FIREBASE, "Не вдалося завантажити $COLLECTION_USERS: ${error.message}")
                    return@addSnapshotListener
                }
                if (snapshot == null) return@addSnapshotListener
                val users = snapshot.documents.mapNotNull { doc ->
                    val docUid = doc.id.ifBlank { doc.getString("uid").orEmpty() }
                    if (docUid.isBlank()) return@mapNotNull null
                    val docEmail = doc.getString("email").orEmpty().trim()
                    val docIsAdmin = doc.getBoolean("isAdmin") == true
                    val docIsPending = doc.getBoolean("isPending") ?: docUid.startsWith("pending_")
                    val allowedContacts: List<String>? = if (doc.contains("allowedContacts")) {
                        (doc.get("allowedContacts") as? List<*>)
                            ?.mapNotNull { it?.toString()?.trim()?.takeIf { s -> s.isNotBlank() } }
                            ?.distinct()
                            ?: emptyList()
                    } else {
                        null
                    }
                    AppUser(
                        uid = docUid,
                        displayName = doc.getString("displayName").orEmpty(),
                        email = docEmail,
                        isAdmin = docIsAdmin,
                        isPending = docIsPending,
                        allowedContacts = allowedContacts
                    )
                }.sortedBy { it.label.lowercase() }
                AppLogger.info(LogSource.FIREBASE, "Каталог користувачів $COLLECTION_USERS: ${users.size}")
                _registeredUsers.value = users

                // Sync persisted tabOrder & displayName from current user's profile doc if present
                val meDoc = snapshot.documents.firstOrNull { it.id == uid }
                val remoteDisplayName = meDoc?.getString("displayName")?.trim()
                if (!remoteDisplayName.isNullOrBlank()) {
                    onRemoteDisplayName(remoteDisplayName)
                }
                val remoteTabOrder = (meDoc?.get("tabOrder") as? List<*>)
                    ?.mapNotNull { it as? String }
                    ?.filter { it.isNotBlank() }
                if (!remoteTabOrder.isNullOrEmpty()) {
                    onRemoteTabOrder(remoteTabOrder)
                }
            }

        // 7. Real-time Incoming Notifications listener + native Android notification trigger
        notificationsListener = db.collection(COLLECTION_NOTIFICATIONS)
            .whereEqualTo("recipientUid", uid)
            .addSnapshotListener { snapshot, error ->
                if (error != null) {
                    AppLogger.warn(LogSource.FIREBASE, "Помилка слухача $COLLECTION_NOTIFICATIONS: ${error.message}")
                    return@addSnapshotListener
                }
                if (snapshot == null) return@addSnapshotListener
                val items = snapshot.documents.mapNotNull { doc ->
                    val tmdbId = (doc.getLong("tmdbId") ?: return@mapNotNull null).toInt()
                    FilmNotification(
                        id = doc.id,
                        recipientUid = doc.getString("recipientUid").orEmpty(),
                        senderUid = doc.getString("senderUid").orEmpty(),
                        senderName = doc.getString("senderName") ?: "Користувач",
                        tmdbId = tmdbId,
                        mediaType = doc.getString("mediaType") ?: "movie",
                        titleUk = doc.getString("titleUk").orEmpty(),
                        posterUrl = doc.getString("posterUrl"),
                        year = doc.getLong("year")?.toInt(),
                        isRead = doc.getBoolean("isRead") ?: false,
                        createdAt = doc.getLong("createdAt") ?: 0L,
                        isThanked = doc.getBoolean("isThanked") ?: false,
                        type = doc.getString("type") ?: FilmNotification.TYPE_RECOMMENDATION,
                        messageBody = doc.getString("messageBody")
                    )
                }.sortedByDescending { it.createdAt }
                _notifications.value = items

                // Fire native system notification for any new unread recommendation
                items.filter { !it.isRead }.forEach { unread ->
                    NotificationHelper.showRecommendationIfNew(context, unread)
                }
            }
    }

    /**
     * Dynamically observes `users/{otherUid}/films` ONLY for active peer accounts currently visible
     * to the signed-in user according to the admin visibility matrix (`allowedContacts`).
     * Automatically detaches listeners and purges cached records whenever a peer is hidden.
     */
    @Synchronized
    fun syncVisiblePeerLibraries(visiblePeers: List<AppUser>) {
        val db = activeFirestore
        val myUid = currentUid
        if (db == null || myUid.isNullOrBlank()) {
            peerFilmListeners.values.forEach { runCatching { it.remove() } }
            peerFilmListeners.clear()
            peerFilmsByUid.clear()
            _peerFilmsSnapshot.value = emptyMap()
            return
        }

        val myEmail = _authState.value.email.orEmpty().trim().lowercase()
        val myName = _authState.value.displayName.orEmpty().trim().lowercase()
        val targetPeers = visiblePeers.filter { peer ->
            if (peer.isPending || peer.uid.isBlank() || peer.uid == myUid) return@filter false
            if (myEmail.isNotBlank() && peer.normalizedEmail == myEmail) return@filter false
            if (myName.isNotBlank() && (peer.displayName.trim().lowercase() == myName || peer.label.trim().lowercase() == myName)) {
                return@filter false
            }
            true
        }
        val targetUids = targetPeers.map { it.uid }.toSet()

        // Detach listeners for any peers no longer visible
        val staleUids = peerFilmListeners.keys.filter { it !in targetUids }
        if (staleUids.isNotEmpty()) {
            staleUids.forEach { staleUid ->
                runCatching { peerFilmListeners.remove(staleUid)?.remove() }
                peerFilmsByUid.remove(staleUid)
            }
            _peerFilmsSnapshot.value = peerFilmsByUid.toMap()
        }

        // Attach real-time listeners for newly visible peers
        targetPeers.forEach { peer ->
            val peerUid = peer.uid
            if (peerFilmListeners.containsKey(peerUid)) return@forEach
            val reg = db.collection(COLLECTION_USERS)
                .document(peerUid)
                .collection(SUBCOLLECTION_FILMS)
                .addSnapshotListener { snapshot, error ->
                    if (error != null) {
                        AppLogger.warn(
                            LogSource.FIREBASE,
                            "Помилка читання бібліотеки користувача ${peer.label}: ${error.message}"
                        )
                        return@addSnapshotListener
                    }
                    if (snapshot == null) return@addSnapshotListener
                    val records = snapshot.documents.mapNotNull { doc ->
                        val tmdbId = (doc.getLong("tmdbId") ?: 0L).toInt()
                        val imdbId = doc.getString("imdbId")?.trim()?.takeIf { it.isNotBlank() }
                        val origTitle = doc.getString("originalTitle")?.trim().orEmpty()
                        val titleUk = doc.getString("titleUk")?.trim().orEmpty()
                        if (tmdbId <= 0 && imdbId == null && origTitle.isBlank() && titleUk.isBlank()) {
                            return@mapNotNull null
                        }
                        val year = doc.getLong("year")?.toInt()
                        val addedAt = doc.getLong("addedAt") ?: doc.getLong("updatedAt") ?: 0L
                        val isWatched = doc.getBoolean("isWatched") ?: false
                        PeerFilmRecord(
                            filmId = doc.id,
                            tmdbId = tmdbId,
                            imdbId = imdbId,
                            originalTitle = origTitle.ifBlank { titleUk },
                            titleUk = titleUk.ifBlank { origTitle },
                            year = year,
                            addedAt = addedAt,
                            isWatched = isWatched
                        )
                    }
                    synchronized(this) {
                        if (peerFilmListeners.containsKey(peerUid)) {
                            peerFilmsByUid[peerUid] = records
                            _peerFilmsSnapshot.value = peerFilmsByUid.toMap()
                        }
                    }
                }
            peerFilmListeners[peerUid] = reg
        }
    }

    fun stopAccountSync() {
        personalFilmsListener?.remove()
        personalFilmsListener = null
        personalListsListener?.remove()
        personalListsListener = null
        ownedSharedListsListener?.remove()
        ownedSharedListsListener = null
        incomingSharedByUidListener?.remove()
        incomingSharedByUidListener = null
        incomingSharedByEmailListener?.remove()
        incomingSharedByEmailListener = null
        ownedSharedDocs.clear()
        incomingSharedByUidDocs.clear()
        incomingSharedByEmailDocs.clear()
        sharedListFilmListeners.values.forEach { it.remove() }
        sharedListFilmListeners.clear()
        synchronized(this) {
            peerFilmListeners.values.forEach { runCatching { it.remove() } }
            peerFilmListeners.clear()
            peerFilmsByUid.clear()
            _peerFilmsSnapshot.value = emptyMap()
        }
        sharedKeysListener?.remove()
        sharedKeysListener = null
        usersListener?.remove()
        usersListener = null
        notificationsListener?.remove()
        notificationsListener = null
        _sharedSyncStats.value = SharedSyncStats()
        _isSyncing.value = false
    }

    // --- Personal Film & List Writes ---

    suspend fun pushPersonalFilm(film: FilmEntity) {
        val db = activeFirestore ?: return
        val uid = currentUid ?: return
        try {
            db.collection(COLLECTION_USERS)
                .document(uid)
                .collection(SUBCOLLECTION_FILMS)
                .document(film.id)
                .set(filmToFirestoreMap(film), SetOptions.merge())
                .await()
            AppLogger.info(LogSource.FIREBASE, "Збережено в users/$uid/films: ${film.titleUk}")
        } catch (e: Exception) {
            AppLogger.error(LogSource.FIREBASE, "Помилка збереження ${film.id}", e)
        }
    }

    suspend fun deletePersonalFilm(filmId: String) {
        val db = activeFirestore ?: return
        val uid = currentUid ?: return
        try {
            db.collection(COLLECTION_USERS)
                .document(uid)
                .collection(SUBCOLLECTION_FILMS)
                .document(filmId)
                .delete()
                .await()
        } catch (e: Exception) {
            AppLogger.error(LogSource.FIREBASE, "Помилка видалення $filmId", e)
        }
    }

    /**
     * Atomically deletes multiple personal & shared-list film documents in a single Firestore WriteBatch
     * (chunked at 450 ops) to avoid N incremental snapshot callbacks and counter flicker.
     */
    suspend fun deleteFilmsBatch(films: List<FilmEntity>, sharedDocIdByName: Map<String, String>) {
        val db = activeFirestore ?: return
        val uid = currentUid ?: return
        if (films.isEmpty()) return
        try {
            val refs = mutableListOf<com.google.firebase.firestore.DocumentReference>()
            films.forEach { film ->
                if (film.isPersonal) {
                    refs.add(
                        db.collection(COLLECTION_USERS)
                            .document(uid)
                            .collection(SUBCOLLECTION_FILMS)
                            .document(film.id)
                    )
                }
                film.customLists.forEach { listName ->
                    val docId = sharedDocIdByName[listName] ?: return@forEach
                    refs.add(
                        db.collection(COLLECTION_SHARED_LISTS)
                            .document(docId)
                            .collection(SUBCOLLECTION_FILMS)
                            .document(film.id)
                    )
                }
            }
            refs.chunked(450).forEach { chunk ->
                val batch = db.batch()
                chunk.forEach { ref -> batch.delete(ref) }
                batch.commit().await()
            }
            AppLogger.info(LogSource.FIREBASE, "Пакетно видалено ${films.size} фільмів (${refs.size} документів)")
        } catch (e: Exception) {
            AppLogger.error(LogSource.FIREBASE, "Помилка пакетного видалення фільмів", e)
        }
    }

    /**
     * Atomically writes/restores multiple personal & shared-list film documents in a single Firestore WriteBatch.
     */
    suspend fun pushFilmsBatch(films: List<FilmEntity>, sharedDocIdByName: Map<String, String>) {
        val db = activeFirestore ?: return
        val uid = currentUid ?: return
        if (films.isEmpty()) return
        try {
            val writes = mutableListOf<Pair<com.google.firebase.firestore.DocumentReference, HashMap<String, Any?>>>()
            films.forEach { film ->
                if (film.isPersonal) {
                    val ref = db.collection(COLLECTION_USERS)
                        .document(uid)
                        .collection(SUBCOLLECTION_FILMS)
                        .document(film.id)
                    writes.add(ref to filmToFirestoreMap(film))
                }
                film.customLists.forEach { listName ->
                    val docId = sharedDocIdByName[listName] ?: return@forEach
                    val ref = db.collection(COLLECTION_SHARED_LISTS)
                        .document(docId)
                        .collection(SUBCOLLECTION_FILMS)
                        .document(film.id)
                    writes.add(ref to filmToFirestoreMap(film.copy(customLists = listOf(listName))))
                }
            }
            writes.chunked(450).forEach { chunk ->
                val batch = db.batch()
                chunk.forEach { (ref, payload) -> batch.set(ref, payload, SetOptions.merge()) }
                batch.commit().await()
            }
            AppLogger.info(LogSource.FIREBASE, "Пакетно відновлено ${films.size} фільмів (${writes.size} документів)")
        } catch (e: Exception) {
            AppLogger.error(LogSource.FIREBASE, "Помилка пакетного відновлення фільмів", e)
        }
    }

    suspend fun pushPersonalList(list: CustomListEntity) {
        val db = activeFirestore ?: return
        val uid = currentUid ?: return
        try {
            val data = hashMapOf<String, Any>(
                "name" to list.name,
                "sortOrder" to list.sortOrder,
                "createdAt" to list.createdAt,
                "updatedAt" to System.currentTimeMillis()
            )
            db.collection(COLLECTION_USERS)
                .document(uid)
                .collection(SUBCOLLECTION_LISTS)
                .document(list.name)
                .set(data, SetOptions.merge())
                .await()
        } catch (e: Exception) {
            AppLogger.error(LogSource.FIREBASE, "Помилка збереження списку ${list.name}", e)
        }
    }

    suspend fun deletePersonalList(name: String) {
        val db = activeFirestore ?: return
        val uid = currentUid ?: return
        try {
            db.collection(COLLECTION_USERS)
                .document(uid)
                .collection(SUBCOLLECTION_LISTS)
                .document(name)
                .delete()
                .await()
        } catch (e: Exception) {
            AppLogger.error(LogSource.FIREBASE, "Помилка видалення списку $name", e)
        }
    }

    /**
     * Clears ALL personal films and personal lists in Firestore (users/{uid}/films & users/{uid}/lists),
     * leaving shared_lists completely untouched.
     */
    suspend fun clearPersonalCloudData(): Result<Unit> = runCatching {
        val db = activeFirestore ?: error("Firebase не підключено")
        val uid = currentUid ?: error("Необхідно увійти в акаунт")
        val userDoc = db.collection(COLLECTION_USERS).document(uid)

        val filmsSnap = userDoc.collection(SUBCOLLECTION_FILMS).get().await()
        filmsSnap.documents.chunked(400).forEach { chunk ->
            val batch = db.batch()
            chunk.forEach { batch.delete(it.reference) }
            batch.commit().await()
        }

        val listsSnap = userDoc.collection(SUBCOLLECTION_LISTS).get().await()
        listsSnap.documents.chunked(400).forEach { chunk ->
            val batch = db.batch()
            chunk.forEach { batch.delete(it.reference) }
            batch.commit().await()
        }

        AppLogger.info(LogSource.FIREBASE, "Очищено особисту бібліотеку users/$uid (${filmsSnap.size()} фільмів, ${listsSnap.size()} списків)")
    }.onFailure { err ->
        AppLogger.error(LogSource.FIREBASE, "Помилка очищення особистої бібліотеки", err)
    }

    // --- Shared List & Shared List Film Writes ---

    suspend fun pushSharedList(list: CustomListEntity) {
        val db = activeFirestore ?: return
        val uid = currentUid ?: return
        try {
            val docId = list.cloudDocId
            val effectiveOwner = list.ownerUid.ifBlank { uid }
            val effectiveOwnerEmail = list.ownerEmail.trim().lowercase()
                .ifBlank { currentEmailNormalized.orEmpty() }
            val normalizedEmails = list.sharedWithEmails
                .map { it.trim().lowercase() }
                .filter { it.isNotBlank() }
                .distinct()
            val data = hashMapOf<String, Any>(
                "listId" to docId,
                "title" to list.name,
                "name" to list.name,
                "ownerUid" to effectiveOwner,
                "ownerEmail" to effectiveOwnerEmail,
                "sharedWithUids" to list.sharedWithUids.map { it.trim() }.filter { it.isNotBlank() }.distinct(),
                "sharedWithEmails" to normalizedEmails,
                "sortOrder" to list.sortOrder,
                "createdAt" to list.createdAt,
                "updatedAt" to System.currentTimeMillis()
            )
            db.collection(COLLECTION_SHARED_LISTS)
                .document(docId)
                .set(data, SetOptions.merge())
                .await()
            AppLogger.info(
                LogSource.FIREBASE,
                "Синхронізовано спільний список «${list.name}» (id=$docId, emails=${normalizedEmails.size}, uids=${list.sharedWithUids.size})"
            )
        } catch (e: Exception) {
            AppLogger.error(LogSource.FIREBASE, "Помилка збереження спільного списку ${list.name}", e)
        }
    }

    suspend fun deleteSharedList(listDocId: String) {
        val db = activeFirestore ?: return
        if (!isSignedIn) return
        try {
            val listDoc = db.collection(COLLECTION_SHARED_LISTS).document(listDocId)
            val subFilms = runCatching { listDoc.collection(SUBCOLLECTION_FILMS).get().await() }.getOrNull()
            subFilms?.documents?.chunked(400)?.forEach { chunk ->
                val batch = db.batch()
                chunk.forEach { batch.delete(it.reference) }
                batch.commit().await()
            }
            listDoc.delete().await()
            AppLogger.info(LogSource.FIREBASE, "Видалено спільний список: $listDocId")
        } catch (e: Exception) {
            AppLogger.error(LogSource.FIREBASE, "Помилка видалення спільного списку $listDocId", e)
        }
    }

    suspend fun pushFilmToSharedList(listDocId: String, listTitle: String, film: FilmEntity) {
        val db = activeFirestore ?: return
        if (!isSignedIn) return
        try {
            db.collection(COLLECTION_SHARED_LISTS)
                .document(listDocId)
                .collection(SUBCOLLECTION_FILMS)
                .document(film.id)
                .set(filmToFirestoreMap(film.copy(customLists = listOf(listTitle))), SetOptions.merge())
                .await()
        } catch (e: Exception) {
            AppLogger.error(LogSource.FIREBASE, "Помилка збереження ${film.id} у shared_lists/$listDocId", e)
        }
    }

    suspend fun deleteFilmFromSharedList(listDocId: String, filmId: String) {
        val db = activeFirestore ?: return
        if (!isSignedIn) return
        try {
            db.collection(COLLECTION_SHARED_LISTS)
                .document(listDocId)
                .collection(SUBCOLLECTION_FILMS)
                .document(filmId)
                .delete()
                .await()
        } catch (e: Exception) {
            AppLogger.error(LogSource.FIREBASE, "Помилка видалення $filmId із shared_lists/$listDocId", e)
        }
    }

    /**
     * Forces a fresh SERVER fetch across all 3 targeted shared_lists queries (ownerUid, sharedWithUids, sharedWithEmails)
     * plus each shared list's `films` subcollection, updating [sharedSyncStats].
     */
    suspend fun forceFetchSharedListsNow(): Result<Pair<List<CustomListEntity>, Map<String, List<FilmEntity>>>> =
        runCatching {
            val db = activeFirestore ?: error("Firebase не підключено")
            val uid = currentUid ?: error("Необхідно увійти в акаунт")
            val normEmail = currentEmailNormalized

            val merged = linkedMapOf<String, CustomListEntity>()

            val ownedSnap = runCatching {
                db.collection(COLLECTION_SHARED_LISTS)
                    .whereEqualTo("ownerUid", uid)
                    .get(Source.SERVER)
                    .await()
            }.getOrNull()
            ownedSnap?.documents?.mapNotNull(::parseSharedListDocument)?.forEach { merged[it.cloudDocId] = it }

            val byUidSnap = runCatching {
                db.collection(COLLECTION_SHARED_LISTS)
                    .whereArrayContains("sharedWithUids", uid)
                    .get(Source.SERVER)
                    .await()
            }.getOrNull()
            byUidSnap?.documents?.mapNotNull(::parseSharedListDocument)?.forEach { merged.putIfAbsent(it.cloudDocId, it) }

            if (!normEmail.isNullOrBlank()) {
                val byEmailSnap = runCatching {
                    db.collection(COLLECTION_SHARED_LISTS)
                        .whereArrayContains("sharedWithEmails", normEmail)
                        .get(Source.SERVER)
                        .await()
                }.getOrNull()
                byEmailSnap?.documents?.mapNotNull(::parseSharedListDocument)?.forEach { merged.putIfAbsent(it.cloudDocId, it) }
            }

            val lists = merged.values.toList()
            val filmsByDocId = linkedMapOf<String, List<FilmEntity>>()
            lists.forEach { sharedList ->
                val docId = sharedList.cloudDocId
                val fSnap = runCatching {
                    db.collection(COLLECTION_SHARED_LISTS)
                        .document(docId)
                        .collection(SUBCOLLECTION_FILMS)
                        .get(Source.SERVER)
                        .await()
                }.getOrNull()
                filmsByDocId[docId] = fSnap?.documents
                    ?.mapNotNull { parseFilmDocument(it, isPersonal = false) }
                    .orEmpty()
            }

            val outgoingCount = lists.count { it.ownerUid == uid }
            val incomingCount = lists.count { it.ownerUid != uid }
            _sharedSyncStats.value = SharedSyncStats(
                outgoingCount = outgoingCount,
                incomingCount = incomingCount
            )
            AppLogger.info(
                LogSource.FIREBASE,
                "Примусова синхронізація спільних списків: вихідних=$outgoingCount, вхідних=$incomingCount"
            )
            lists to filmsByDocId
        }

    // --- Notifications & Shared API Keys ---

    suspend fun sendRecommendationNotification(
        recipientUid: String,
        senderName: String,
        film: FilmEntity
    ): Result<Unit> = runCatching {
        val db = activeFirestore ?: error("Firebase не підключено")
        val senderUid = currentUid ?: error("Необхідно увійти в акаунт")
        val payload = hashMapOf<String, Any?>(
            "recipientUid" to recipientUid,
            "senderUid" to senderUid,
            "senderName" to senderName.ifBlank { authState.value.email?.substringBefore("@") ?: "Користувач" },
            "tmdbId" to film.tmdbId,
            "mediaType" to film.mediaType,
            "titleUk" to film.titleUk,
            "posterUrl" to film.posterUrl,
            "year" to film.year,
            "isRead" to false,
            "isThanked" to false,
            "type" to FilmNotification.TYPE_RECOMMENDATION,
            "createdAt" to System.currentTimeMillis()
        )
        db.collection(COLLECTION_NOTIFICATIONS).add(payload).await()
        AppLogger.info(LogSource.FIREBASE, "Надіслано рекомендацію «${film.titleUk}» користувачу $recipientUid")
    }.onFailure { err ->
        AppLogger.error(LogSource.FIREBASE, "Помилка надсилання рекомендації", err)
    }

    suspend fun markNotificationRead(notificationId: String) {
        _notifications.value = _notifications.value.map {
            if (it.id == notificationId) it.copy(isRead = true) else it
        }
        val db = activeFirestore ?: return
        if (!isSignedIn) return
        try {
            db.collection(COLLECTION_NOTIFICATIONS)
                .document(notificationId)
                .update("isRead", true)
                .await()
            NotificationHelper.markNotifiedLocally(context, notificationId)
        } catch (e: Exception) {
            AppLogger.warn(LogSource.FIREBASE, "Не вдалося позначити сповіщення прочитаним: ${e.message}")
        }
    }

    suspend fun thankForRecommendation(
        notification: FilmNotification,
        currentUserName: String
    ): Result<Unit> = runCatching {
        val db = activeFirestore ?: error("Firebase не підключено")
        val myUid = currentUid ?: error("Необхідно увійти в акаунт")
        if (notification.isThanked || notification.isThankYou) return@runCatching

        val resolvedName = currentUserName.ifBlank {
            authState.value.displayName?.takeIf { it.isNotBlank() }
                ?: authState.value.email?.substringBefore("@")
                ?: "Користувач"
        }

        // Optimistically update local list immediately
        _notifications.value = _notifications.value.map {
            if (it.id == notification.id) it.copy(isThanked = true, isRead = true) else it
        }

        // 1. Mark original notification as thanked & read
        db.collection(COLLECTION_NOTIFICATIONS)
            .document(notification.id)
            .update(mapOf("isThanked" to true, "isRead" to true))
            .await()
        NotificationHelper.markNotifiedLocally(context, notification.id)

        // 2. Write reverse thank-you notification for the original sender
        if (notification.senderUid.isNotBlank() && notification.senderUid != myUid) {
            val thankBody = "$resolvedName отримав(ла) вашу рекомендацію і дякує за «${notification.titleUk}»!"
            val reversePayload = hashMapOf<String, Any?>(
                "recipientUid" to notification.senderUid,
                "senderUid" to myUid,
                "senderName" to resolvedName,
                "tmdbId" to notification.tmdbId,
                "mediaType" to notification.mediaType,
                "titleUk" to notification.titleUk,
                "posterUrl" to notification.posterUrl,
                "year" to notification.year,
                "isRead" to false,
                "isThanked" to false,
                "type" to FilmNotification.TYPE_THANK_YOU,
                "messageBody" to thankBody,
                "createdAt" to System.currentTimeMillis()
            )
            db.collection(COLLECTION_NOTIFICATIONS).add(reversePayload).await()
            AppLogger.info(
                LogSource.FIREBASE,
                "Надіслано подяку за «${notification.titleUk}» користувачу ${notification.senderName}"
            )
        }
    }.onFailure { err ->
        AppLogger.error(LogSource.FIREBASE, "Помилка надсилання подяки", err)
    }

    suspend fun deleteNotification(notificationId: String): Result<Unit> = runCatching {
        _notifications.value = _notifications.value.filterNot { it.id == notificationId }
        NotificationHelper.cancelSystemNotification(context, notificationId)
        val db = activeFirestore ?: return@runCatching
        if (!isSignedIn) return@runCatching
        db.collection(COLLECTION_NOTIFICATIONS)
            .document(notificationId)
            .delete()
            .await()
    }.onFailure { err ->
        AppLogger.warn(LogSource.FIREBASE, "Не вдалося видалити сповіщення $notificationId: ${err.message}")
    }

    suspend fun clearAllNotifications(): Result<Unit> = runCatching {
        val db = activeFirestore ?: error("Firebase не підключено")
        val myUid = currentUid ?: error("Необхідно увійти в акаунт")
        _notifications.value = emptyList()
        NotificationHelper.clearNotifiedHistory(context)

        val docs = db.collection(COLLECTION_NOTIFICATIONS)
            .whereEqualTo("recipientUid", myUid)
            .get()
            .await()
            .documents

        docs.chunked(450).forEach { chunk ->
            val batch = db.batch()
            chunk.forEach { batch.delete(it.reference) }
            batch.commit().await()
        }
        AppLogger.info(LogSource.FIREBASE, "Очищено всі сповіщення (${docs.size})")
    }.onFailure { err ->
        AppLogger.error(LogSource.FIREBASE, "Помилка очищення сповіщень", err)
    }

    suspend fun fetchSharedApiKeys(): SharedApiKeys? {
        val db = activeFirestore ?: return null
        if (!isSignedIn) return null
        return try {
            val doc = db.collection(COLLECTION_APP_CONFIG)
                .document(DOC_SHARED_KEYS)
                .get()
                .await()
            if (!doc.exists()) return null
            val keys = SharedApiKeys(
                tmdbKey = doc.getString("tmdbKey").orEmpty().trim(),
                omdbKey = doc.getString("omdbKey").orEmpty().trim(),
                geminiKey = doc.getString("geminiKey").orEmpty().trim(),
                aiRoutingConfigJson = doc.getString("aiRoutingConfigJson").orEmpty().trim()
            )
            lastSyncedSharedKeysSignature = sharedKeysSignature(
                keys.tmdbKey,
                keys.omdbKey,
                keys.geminiKey,
                keys.aiRoutingConfigJson
            )
            keys
        } catch (e: Exception) {
            AppLogger.warn(LogSource.FIREBASE, "Помилка читання $COLLECTION_APP_CONFIG/$DOC_SHARED_KEYS: ${e.message}")
            null
        }
    }

    /**
     * Admin-only write to `app_config/shared_keys`. Non-admin accounts are strictly ignored
     * both here and in `firestore.rules` so regular users can never overwrite shared config.
     * Skips redundant writes when the payload matches the last synced remote state.
     */
    suspend fun pushSharedApiKeys(
        tmdbKey: String = "",
        omdbKey: String = "",
        geminiKey: String = "",
        aiRoutingConfigJson: String = "",
        force: Boolean = false
    ) {
        val db = activeFirestore ?: return
        if (!isSignedIn) return
        val uid = currentUid ?: return
        val isUserAdmin = _registeredUsers.value.firstOrNull { it.uid == uid }?.isAdmin == true
        if (!isUserAdmin) {
            AppLogger.warn(LogSource.FIREBASE, "Ігноровано спробу запису $COLLECTION_APP_CONFIG/$DOC_SHARED_KEYS не-адміном")
            return
        }
        val cleanTmdb = tmdbKey.trim()
        val cleanOmdb = omdbKey.trim()
        val cleanGemini = geminiKey.trim()
        val cleanAiJson = aiRoutingConfigJson.trim()
        val sig = sharedKeysSignature(cleanTmdb, cleanOmdb, cleanGemini, cleanAiJson)
        if (!force && sig == lastSyncedSharedKeysSignature) {
            return
        }

        val payload = hashMapOf<String, Any>(
            "updatedAt" to System.currentTimeMillis()
        )
        if (cleanTmdb.isNotBlank()) payload["tmdbKey"] = cleanTmdb
        if (cleanOmdb.isNotBlank()) payload["omdbKey"] = cleanOmdb
        if (cleanGemini.isNotBlank()) payload["geminiKey"] = cleanGemini
        if (cleanAiJson.isNotBlank()) payload["aiRoutingConfigJson"] = cleanAiJson
        if (payload.size <= 1) return

        try {
            db.collection(COLLECTION_APP_CONFIG)
                .document(DOC_SHARED_KEYS)
                .set(payload, SetOptions.merge())
                .await()
            lastSyncedSharedKeysSignature = sig
            AppLogger.info(LogSource.FIREBASE, "Спільні API-ключі та ШІ-конфіг збережено в $COLLECTION_APP_CONFIG/$DOC_SHARED_KEYS")
        } catch (e: Exception) {
            AppLogger.error(LogSource.FIREBASE, "Помилка збереження $COLLECTION_APP_CONFIG/$DOC_SHARED_KEYS", e)
        }
    }

    suspend fun pushUserTabOrder(order: List<String>) {
        val db = activeFirestore ?: return
        val uid = currentUid ?: return
        try {
            db.collection(COLLECTION_USERS)
                .document(uid)
                .set(
                    mapOf(
                        "tabOrder" to order,
                        "updatedAt" to System.currentTimeMillis()
                    ),
                    SetOptions.merge()
                )
                .await()
        } catch (e: Exception) {
            AppLogger.warn(LogSource.FIREBASE, "Не вдалося синхронізувати порядок вкладок: ${e.message}")
        }
    }

    /**
     * Background batch update of old addedBy / addedByName fields across the user's personal movies
     * and any shared list movies authored by this UID when the user renames their nickname.
     */
    suspend fun batchUpdateAuthorNickname(newDisplayName: String) {
        val db = activeFirestore ?: return
        val uid = currentUid ?: return
        val trimmed = newDisplayName.trim()
        if (trimmed.isBlank()) return

        try {
            val refsToUpdate = mutableListOf<com.google.firebase.firestore.DocumentReference>()

            // 1. Personal films
            val personalDocs = db.collection(COLLECTION_USERS)
                .document(uid)
                .collection(SUBCOLLECTION_FILMS)
                .get()
                .await()
                .documents
            personalDocs.forEach { doc ->
                val authorUid = doc.getString("addedByUid").orEmpty()
                if (authorUid.isBlank() || authorUid == uid) {
                    refsToUpdate.add(doc.reference)
                }
            }

            // 2. Shared lists visible to this user (targeted queries compatible with security rules)
            val visibleSharedRefs = linkedMapOf<String, com.google.firebase.firestore.DocumentReference>()
            runCatching {
                db.collection(COLLECTION_SHARED_LISTS)
                    .whereEqualTo("ownerUid", uid).get().await().documents
                    .forEach { visibleSharedRefs[it.id] = it.reference }
            }
            runCatching {
                db.collection(COLLECTION_SHARED_LISTS)
                    .whereArrayContains("sharedWithUids", uid).get().await().documents
                    .forEach { visibleSharedRefs.putIfAbsent(it.id, it.reference) }
            }
            currentEmailNormalized?.let { normEmail ->
                runCatching {
                    db.collection(COLLECTION_SHARED_LISTS)
                        .whereArrayContains("sharedWithEmails", normEmail).get().await().documents
                        .forEach { visibleSharedRefs.putIfAbsent(it.id, it.reference) }
                }
            }
            visibleSharedRefs.values.forEach { listRef ->
                val sharedFilmDocs = runCatching {
                    listRef.collection(SUBCOLLECTION_FILMS).get().await().documents
                }.getOrDefault(emptyList())
                sharedFilmDocs.forEach { fDoc ->
                    if (fDoc.getString("addedByUid") == uid) {
                        refsToUpdate.add(fDoc.reference)
                    }
                }
            }

            val updatePayload = mapOf(
                "addedBy" to trimmed,
                "addedByName" to trimmed,
                "addedByUid" to uid
            )
            refsToUpdate.chunked(450).forEach { chunk ->
                val batch = db.batch()
                chunk.forEach { ref -> batch.set(ref, updatePayload, SetOptions.merge()) }
                batch.commit().await()
            }
            AppLogger.info(LogSource.FIREBASE, "Оновлено нікнейм «$trimmed» у ${refsToUpdate.size} фільмах")
        } catch (e: Exception) {
            AppLogger.warn(LogSource.FIREBASE, "Помилка пакетного оновлення нікнейму: ${e.message}")
        }
    }

    /**
     * Admin-only: Provisions a real Firebase Auth account using a temporary secondary `FirebaseApp`
     * (`"admin-provisioner"`) so the admin remains signed in, creates/syncs the user's Firestore profile
     * (merging any pre-added `users/pending_*` contacts), and deletes the secondary app afterwards.
     */
    suspend fun adminProvisionNewUser(
        email: String,
        password: String,
        displayName: String
    ): Result<AppUser> {
        val db = activeFirestore ?: return Result.failure(IllegalStateException("Firebase не підключено"))
        val meUid = currentUid ?: return Result.failure(IllegalStateException("Доступ лише для адміністратора"))
        val isUserAdmin = _registeredUsers.value.firstOrNull { it.uid == meUid }?.isAdmin == true
        if (!isUserAdmin) {
            return Result.failure(IllegalStateException("Доступ лише для адміністратора"))
        }

        val normEmail = email.trim().lowercase()
        if (normEmail.isBlank() || !normEmail.contains("@") || !normEmail.substringAfter("@").contains(".")) {
            return Result.failure(IllegalArgumentException("Введіть коректний email"))
        }
        if (password.length < 6) {
            return Result.failure(IllegalArgumentException("Пароль має містити щонайменше 6 символів"))
        }

        val baseOptions = activeApp?.options ?: activeConfig?.takeIf { it.isValid() }?.let { cfg ->
            val builder = FirebaseOptions.Builder()
                .setProjectId(cfg.projectId)
                .setApiKey(cfg.apiKey)
                .setApplicationId(cfg.appId)
            if (cfg.storageBucket.isNotBlank()) {
                builder.setStorageBucket(cfg.storageBucket)
            }
            builder.build()
        } ?: return Result.failure(IllegalStateException("Конфігурація Firebase недоступна"))

        val cleanName = displayName.trim().ifBlank { normEmail.substringBefore("@") }
        val provisionerAppName = "admin-provisioner"

        // Ensure no stale secondary app remains before provisioning
        FirebaseApp.getApps(context)
            .firstOrNull { it.name == provisionerAppName }
            ?.let { runCatching { it.delete() } }

        var secondaryApp: FirebaseApp? = null
        var secondaryAuth: FirebaseAuth? = null
        val createdUid: String = try {
            secondaryApp = FirebaseApp.initializeApp(context, baseOptions, provisionerAppName)
            secondaryAuth = FirebaseAuth.getInstance(secondaryApp)
            val result = secondaryAuth.createUserWithEmailAndPassword(normEmail, password).await()
            result.user?.uid?.takeIf { it.isNotBlank() }
                ?: return Result.failure(IllegalStateException("Firebase не повернув UID нового користувача"))
        } catch (e: com.google.firebase.auth.FirebaseAuthUserCollisionException) {
            AppLogger.warn(LogSource.FIREBASE, "Акаунт $normEmail вже існує у Firebase Auth")
            return Result.failure(IllegalStateException("Акаунт із email $normEmail вже існує у Firebase. Оберіть «Існуючий користувач»."))
        } catch (e: com.google.firebase.auth.FirebaseAuthWeakPasswordException) {
            return Result.failure(IllegalArgumentException("Надто простий пароль — введіть щонайменше 6 символів"))
        } catch (e: Exception) {
            AppLogger.error(LogSource.FIREBASE, "Помилка створення користувача $normEmail у Firebase Auth", e)
            return Result.failure(IllegalStateException(e.message ?: "Не вдалося створити акаунт у Firebase", e))
        } finally {
            runCatching { secondaryAuth?.signOut() }
            runCatching { secondaryApp?.delete() }
        }

        // Write active user profile in Firestore (merging any pending pre-added profile if present)
        val now = System.currentTimeMillis()
        val defaultContacts = listOfNotNull(ADMIN_EMAIL.takeIf { it.isNotBlank() })
        val pendingId = pendingDocId(normEmail)

        return try {
            val pendingDoc = runCatching {
                db.collection(COLLECTION_USERS).document(pendingId).get(Source.SERVER).await()
            }.getOrNull()

            val contacts = if (pendingDoc != null && pendingDoc.exists() && pendingDoc.contains("allowedContacts")) {
                (pendingDoc.get("allowedContacts") as? List<*>)
                    ?.mapNotNull { it?.toString()?.trim()?.takeIf { s -> s.isNotBlank() } }
                    ?.distinct()
                    ?: defaultContacts
            } else {
                defaultContacts
            }

            val profilePayload = hashMapOf<String, Any>(
                "uid" to createdUid,
                "email" to normEmail,
                "displayName" to cleanName,
                "isPending" to false,
                "allowedContacts" to contacts,
                "createdAt" to now,
                "updatedAt" to now
            )
            db.collection(COLLECTION_USERS)
                .document(createdUid)
                .set(profilePayload, SetOptions.merge())
                .await()

            if (pendingDoc != null && pendingDoc.exists()) {
                runCatching {
                    db.collection(COLLECTION_USERS).document(pendingId).delete().await()
                }
            }

            AppLogger.info(LogSource.FIREBASE, "Адмін створив нового користувача у Firebase: $normEmail ($createdUid)")
            Result.success(
                AppUser(
                    uid = createdUid,
                    displayName = cleanName,
                    email = normEmail,
                    isAdmin = false,
                    isPending = false,
                    allowedContacts = contacts
                )
            )
        } catch (e: Exception) {
            AppLogger.error(LogSource.FIREBASE, "Акаунт Auth створено ($createdUid), але помилка запису профілю Firestore", e)
            Result.failure(IllegalStateException("Акаунт створено у Firebase Auth, але не вдалося зберегти профіль: ${e.message}", e))
        }
    }

    /**
     * Admin-only: Pre-adds a user as `users/pending_{normalizedEmail}` so they appear in
     * visibility settings & list sharing even before installing/opening the app.
     */
    suspend fun adminAddPendingUser(email: String, displayName: String): Result<AppUser> {
        val db = activeFirestore ?: return Result.failure(IllegalStateException("Firebase не підключено"))
        val meUid = currentUid ?: return Result.failure(IllegalStateException("Доступ лише для адміністратора"))
        val isUserAdmin = _registeredUsers.value.firstOrNull { it.uid == meUid }?.isAdmin == true
        if (!isUserAdmin) {
            return Result.failure(IllegalStateException("Доступ лише для адміністратора"))
        }

        val normEmail = email.trim().lowercase()
        if (normEmail.isBlank() || !normEmail.contains("@") || !normEmail.substringAfter("@").contains(".")) {
            return Result.failure(IllegalArgumentException("Введіть коректний email"))
        }

        val existingActive = _registeredUsers.value.firstOrNull {
            !it.isPending && it.normalizedEmail == normEmail
        }
        if (existingActive != null) {
            return Result.failure(IllegalStateException("Користувач $normEmail вже зареєстрований і активний"))
        }

        val docId = pendingDocId(normEmail)
        val cleanName = displayName.trim().ifBlank { normEmail.substringBefore("@") }
        val now = System.currentTimeMillis()
        val defaultContacts = listOfNotNull(ADMIN_EMAIL.takeIf { it.isNotBlank() })

        return try {
            val existingDoc = runCatching {
                db.collection(COLLECTION_USERS).document(docId).get(Source.SERVER).await()
            }.getOrNull()

            val contactsToKeep = if (existingDoc != null && existingDoc.exists() && existingDoc.contains("allowedContacts")) {
                (existingDoc.get("allowedContacts") as? List<*>)
                    ?.mapNotNull { it?.toString()?.trim()?.takeIf { s -> s.isNotBlank() } }
                    ?.distinct()
                    ?: defaultContacts
            } else {
                defaultContacts
            }

            val payload = hashMapOf<String, Any>(
                "uid" to docId,
                "email" to normEmail,
                "displayName" to cleanName,
                "isPending" to true,
                "allowedContacts" to contactsToKeep,
                "updatedAt" to now
            )
            if (existingDoc == null || !existingDoc.exists()) {
                payload["createdAt"] = now
            }

            db.collection(COLLECTION_USERS)
                .document(docId)
                .set(payload, SetOptions.merge())
                .await()

            AppLogger.info(LogSource.FIREBASE, "Адмін додав користувача (очікує входу): $normEmail ($docId)")
            Result.success(
                AppUser(
                    uid = docId,
                    displayName = cleanName,
                    email = normEmail,
                    isAdmin = false,
                    isPending = true,
                    allowedContacts = contactsToKeep
                )
            )
        } catch (e: Exception) {
            AppLogger.error(LogSource.FIREBASE, "Помилка додавання користувача $normEmail", e)
            Result.failure(IllegalStateException(e.message ?: "Не вдалося додати користувача", e))
        }
    }

    /**
     * Admin-only: Updates the `allowedContacts` visibility list on `users/{targetUid}`.
     */
    suspend fun adminUpdateAllowedContacts(
        targetUid: String,
        allowedContacts: List<String>
    ): Result<Unit> {
        val db = activeFirestore ?: return Result.failure(IllegalStateException("Firebase не підключено"))
        val meUid = currentUid ?: return Result.failure(IllegalStateException("Доступ лише для адміністратора"))
        val isUserAdmin = _registeredUsers.value.firstOrNull { it.uid == meUid }?.isAdmin == true
        if (!isUserAdmin) {
            return Result.failure(IllegalStateException("Доступ лише для адміністратора"))
        }

        val normalized = allowedContacts
            .map { it.trim() }
            .filter { it.isNotBlank() }
            .distinct()

        return try {
            db.collection(COLLECTION_USERS)
                .document(targetUid)
                .set(
                    mapOf(
                        "allowedContacts" to normalized,
                        "updatedAt" to System.currentTimeMillis()
                    ),
                    SetOptions.merge()
                )
                .await()
            AppLogger.info(
                LogSource.FIREBASE,
                "Адмін оновив allowedContacts для $targetUid (${normalized.size} контактів)"
            )
            Result.success(Unit)
        } catch (e: Exception) {
            AppLogger.error(LogSource.FIREBASE, "Помилка оновлення allowedContacts для $targetUid", e)
            Result.failure(IllegalStateException(e.message ?: "Не вдалося зберегти доступ", e))
        }
    }

    /**
     * Admin-only: Updates a managed user's display name, email, and/or password without logging out the admin.
     * - For pending users (`isPending == true`): updates Firestore doc directly (or upgrades to a real Auth account
     *   if [newPassword] is supplied).
     * - For active Auth users: if [newEmail] or [newPassword] is supplied, signs into a temporary secondary
     *   `FirebaseApp("admin-user-editor")` using [currentPassword], updates credentials, updates Firestore,
     *   and immediately deletes the secondary app.
     */
    suspend fun adminUpdateUserProfileAndCredentials(
        targetUser: AppUser,
        newDisplayName: String,
        newEmail: String,
        currentPassword: String,
        newPassword: String
    ): Result<String> {
        val db = activeFirestore ?: return Result.failure(IllegalStateException("Firebase не підключено"))
        val meUid = currentUid ?: return Result.failure(IllegalStateException("Доступ лише для адміністратора"))
        val isUserAdmin = _registeredUsers.value.firstOrNull { it.uid == meUid }?.isAdmin == true
        if (!isUserAdmin) {
            return Result.failure(IllegalStateException("Доступ лише для адміністратора"))
        }

        val cleanName = newDisplayName.trim().ifBlank { targetUser.displayName }
        val cleanNewEmail = newEmail.trim().lowercase().ifBlank { targetUser.normalizedEmail }
        val emailChanged = cleanNewEmail.isNotBlank() && cleanNewEmail != targetUser.normalizedEmail
        val passwordChangeRequested = newPassword.isNotBlank()

        if (emailChanged && (!cleanNewEmail.contains("@") || !cleanNewEmail.substringAfter("@").contains("."))) {
            return Result.failure(IllegalArgumentException("Введіть коректний новий email"))
        }
        if (passwordChangeRequested && newPassword.length < 6) {
            return Result.failure(IllegalArgumentException("Новий пароль має містити щонайменше 6 символів"))
        }

        // Case A: Pending user (no Firebase Auth record yet)
        if (targetUser.isPending) {
            if (passwordChangeRequested) {
                // Upgrade pending user into a full Firebase Auth account with password
                val res = adminProvisionNewUser(
                    email = cleanNewEmail,
                    password = newPassword,
                    displayName = cleanName
                )
                return res.fold(
                    onSuccess = {
                        if (emailChanged && targetUser.uid != pendingDocId(cleanNewEmail)) {
                            runCatching { db.collection(COLLECTION_USERS).document(targetUser.uid).delete().await() }
                        }
                        Result.success("Створено активний акаунт Firebase для $cleanNewEmail")
                    },
                    onFailure = { Result.failure(it) }
                )
            }
            return try {
                val now = System.currentTimeMillis()
                if (emailChanged) {
                    val newDocId = pendingDocId(cleanNewEmail)
                    val payload = hashMapOf<String, Any>(
                        "uid" to newDocId,
                        "email" to cleanNewEmail,
                        "displayName" to cleanName,
                        "isPending" to true,
                        "updatedAt" to now
                    )
                    targetUser.allowedContacts?.let { payload["allowedContacts"] = it }
                    db.collection(COLLECTION_USERS).document(newDocId).set(payload, SetOptions.merge()).await()
                    if (newDocId != targetUser.uid) {
                        runCatching { db.collection(COLLECTION_USERS).document(targetUser.uid).delete().await() }
                    }
                } else {
                    db.collection(COLLECTION_USERS).document(targetUser.uid)
                        .set(mapOf("displayName" to cleanName, "updatedAt" to now), SetOptions.merge())
                        .await()
                }
                Result.success("Дані користувача оновлено")
            } catch (e: Exception) {
                Result.failure(IllegalStateException(e.message ?: "Помилка оновлення профілю", e))
            }
        }

        // Case B: Active Firebase Auth user
        var authStatusNote = ""
        if (emailChanged || passwordChangeRequested) {
            if (currentPassword.isBlank()) {
                return Result.failure(
                    IllegalArgumentException("Вкажіть поточний пароль користувача для зміни Email/пароля або скористайтесь скиданням пароля.")
                )
            }
            val baseOptions = activeApp?.options ?: activeConfig?.takeIf { it.isValid() }?.let { cfg ->
                val b = FirebaseOptions.Builder()
                    .setProjectId(cfg.projectId)
                    .setApiKey(cfg.apiKey)
                    .setApplicationId(cfg.appId)
                if (cfg.storageBucket.isNotBlank()) b.setStorageBucket(cfg.storageBucket)
                b.build()
            } ?: return Result.failure(IllegalStateException("Конфігурація Firebase недоступна"))

            val editorAppName = "admin-user-editor"
            FirebaseApp.getApps(context)
                .firstOrNull { it.name == editorAppName }
                ?.let { runCatching { it.delete() } }

            var secApp: FirebaseApp? = null
            var secAuth: FirebaseAuth? = null
            try {
                secApp = FirebaseApp.initializeApp(context, baseOptions, editorAppName)
                secAuth = FirebaseAuth.getInstance(secApp)
                val signInRes = secAuth.signInWithEmailAndPassword(targetUser.email.trim(), currentPassword).await()
                val secUser = signInRes.user
                    ?: return Result.failure(IllegalStateException("Не вдалося автентифікувати користувача"))
                if (passwordChangeRequested) {
                    secUser.updatePassword(newPassword).await()
                    authStatusNote = "пароль змінено"
                }
                if (emailChanged) {
                    secUser.verifyBeforeUpdateEmail(cleanNewEmail).await()
                    authStatusNote = if (authStatusNote.isBlank()) {
                        "надіслано лист підтвердження на $cleanNewEmail"
                    } else {
                        "$authStatusNote, лист підтвердження надіслано на $cleanNewEmail"
                    }
                }
            } catch (e: Exception) {
                AppLogger.error(LogSource.FIREBASE, "Помилка зміни облікових даних ${targetUser.email}", e)
                val friendly = when {
                    e.message?.contains("INVALID_LOGIN_CREDENTIALS", ignoreCase = true) == true ||
                        e.message?.contains("password is invalid", ignoreCase = true) == true ->
                        "Невірний поточний пароль користувача"
                    e.message?.contains("already in use", ignoreCase = true) == true ->
                        "Email $cleanNewEmail вже використовується іншим акаунтом"
                    else -> e.message ?: "Не вдалося оновити облікові дані у Firebase Auth"
                }
                return Result.failure(IllegalStateException(friendly, e))
            } finally {
                runCatching { secAuth?.signOut() }
                runCatching { secApp?.delete() }
            }
        }

        return try {
            val updates = hashMapOf<String, Any>(
                "displayName" to cleanName,
                "updatedAt" to System.currentTimeMillis()
            )
            if (emailChanged) {
                updates["email"] = cleanNewEmail
            }
            db.collection(COLLECTION_USERS)
                .document(targetUser.uid)
                .set(updates, SetOptions.merge())
                .await()
            val msg = if (authStatusNote.isNotBlank()) {
                "Оновлено: $authStatusNote"
            } else {
                "Профіль «$cleanName» оновлено"
            }
            AppLogger.info(LogSource.FIREBASE, "Адмін оновив користувача ${targetUser.uid}: $msg")
            Result.success(msg)
        } catch (e: Exception) {
            Result.failure(IllegalStateException(e.message ?: "Не вдалося оновити профіль Firestore", e))
        }
    }

    /**
     * Admin-only: Triggers a standard Firebase Auth password reset email for an existing user.
     */
    suspend fun adminSendPasswordReset(email: String): Result<Unit> {
        val auth = activeAuth ?: return Result.failure(IllegalStateException("Firebase не підключено"))
        val meUid = currentUid ?: return Result.failure(IllegalStateException("Доступ лише для адміністратора"))
        val isUserAdmin = _registeredUsers.value.firstOrNull { it.uid == meUid }?.isAdmin == true
        if (!isUserAdmin) {
            return Result.failure(IllegalStateException("Доступ лише для адміністратора"))
        }
        val clean = email.trim()
        if (clean.isBlank() || !clean.contains("@")) {
            return Result.failure(IllegalArgumentException("Некоректний email"))
        }
        return try {
            auth.sendPasswordResetEmail(clean).await()
            AppLogger.info(LogSource.FIREBASE, "Надіслано лист скидання пароля на $clean")
            Result.success(Unit)
        } catch (e: Exception) {
            Result.failure(IllegalStateException(e.message ?: "Не вдалося надіслати лист скидання пароля", e))
        }
    }

    /**
     * Admin-only: Deletes a user's directory profile and removes them from other users' `allowedContacts`
     * while EXPLICITLY PRESERVING their `"addedBy"` / `"addedByName"` attribution on all shared lists
     * and intersection watch history so nothing is lost for remaining members.
     */
    suspend fun adminDeleteUserPreservingHistory(targetUser: AppUser): Result<Unit> {
        val db = activeFirestore ?: return Result.failure(IllegalStateException("Firebase не підключено"))
        val meUid = currentUid ?: return Result.failure(IllegalStateException("Доступ лише для адміністратора"))
        val isUserAdmin = _registeredUsers.value.firstOrNull { it.uid == meUid }?.isAdmin == true
        if (!isUserAdmin) {
            return Result.failure(IllegalStateException("Доступ лише для адміністратора"))
        }
        if (targetUser.isAdmin || targetUser.uid == currentUid) {
            return Result.failure(IllegalStateException("Неможливо видалити акаунт адміністратора"))
        }

        return try {
            // 1. Remove from other users' allowedContacts (does NOT touch shared_lists films or addedBy!)
            runCatching {
                val allUsersSnap = db.collection(COLLECTION_USERS).get(Source.SERVER).await()
                allUsersSnap.documents.forEach { doc ->
                    if (doc.id == targetUser.uid) return@forEach
                    val contacts = (doc.get("allowedContacts") as? List<*>)
                        ?.mapNotNull { it?.toString()?.trim()?.takeIf { s -> s.isNotBlank() } }
                        ?: return@forEach
                    val filtered = contacts.filterNot { targetUser.matchesIdentifier(it) }
                    if (filtered.size != contacts.size) {
                        doc.reference.set(mapOf("allowedContacts" to filtered), SetOptions.merge()).await()
                    }
                }
            }

            // 2. Delete the user directory document (preserving shared_lists/*/films addedBy attribution intact)
            db.collection(COLLECTION_USERS).document(targetUser.uid).delete().await()
            AppLogger.info(
                LogSource.FIREBASE,
                "Адмін видалив користувача ${targetUser.label} (${targetUser.uid}); підписи «Додав:» у спільних списках збережено"
            )
            Result.success(Unit)
        } catch (e: Exception) {
            AppLogger.error(LogSource.FIREBASE, "Помилка видалення користувача ${targetUser.uid}", e)
            Result.failure(IllegalStateException(e.message ?: "Не вдалося видалити користувача", e))
        }
    }

    /**
     * Resolves a 4-digit pairing code from `tv_pairings/{code}` in Firestore and marks the target
     * TV device document as paired.
     */
    suspend fun resolveTvPairingCode(rawCode: String): Result<String> {
        val db = activeFirestore ?: return Result.failure(IllegalStateException("Firebase не підключено"))
        val cleanCode = rawCode.filter(Char::isDigit).take(4)
        if (cleanCode.length != 4) {
            return Result.failure(IllegalStateException("Введіть 4-значний код із екрана телевізора"))
        }
        return try {
            val snap = db.collection("tv_pairings")
                .document(cleanCode)
                .get(Source.SERVER)
                .await()
            if (!snap.exists()) {
                return Result.failure(IllegalStateException("Код не знайдено. Перевірте 4 цифри на TV."))
            }
            val deviceId = snap.getString("deviceId")?.trim().orEmpty()
            if (deviceId.isBlank()) {
                return Result.failure(IllegalStateException("Некоректний запис TV-пристрою"))
            }
            db.collection("tv_devices")
                .document(deviceId)
                .set(
                    mapOf(
                        "paired" to true,
                        "pairedAt" to com.google.firebase.firestore.FieldValue.serverTimestamp(),
                        "pairedByUid" to (currentUid ?: "")
                    ),
                    SetOptions.merge()
                )
                .await()
            AppLogger.info(LogSource.FIREBASE, "Підключено до TV-пристрою $deviceId за кодом $cleanCode")
            Result.success(deviceId)
        } catch (e: Exception) {
            AppLogger.error(LogSource.FIREBASE, "Помилка підключення TV за кодом $cleanCode", e)
            Result.failure(IllegalStateException(e.message ?: "Не вдалося підключитися до телевізора", e))
        }
    }

    /**
     * Dispatches a CloudStream launch command to `tv_devices/{tvDeviceId}/commands/latest`.
     */
    suspend fun sendTvLaunchCommand(
        tvDeviceId: String,
        title: String,
        originalTitle: String,
        year: Int?,
        mediaType: String,
        directUrl: String?,
        providerName: String? = null
    ): Result<Unit> {
        val db = activeFirestore ?: return Result.failure(IllegalStateException("Firebase не підключено"))
        val cleanDeviceId = tvDeviceId.trim()
        if (cleanDeviceId.isBlank()) {
            return Result.failure(IllegalStateException("Телевізор не підключено"))
        }
        return try {
            val cleanUrl = directUrl?.trim()?.takeIf { it.isNotBlank() }
            val cleanProvider = providerName?.trim()?.takeIf { it.isNotBlank() }
            val payload = linkedMapOf<String, Any?>(
                "commandId" to java.util.UUID.randomUUID().toString(),
                "title" to title.trim(),
                "originalTitle" to originalTitle.trim(),
                "year" to year,
                "mediaType" to mediaType.trim().ifBlank { "movie" },
                "directUrl" to cleanUrl,
                "providerName" to cleanProvider,
                "clientTimestampMs" to System.currentTimeMillis(),
                "timestamp" to com.google.firebase.firestore.FieldValue.serverTimestamp()
            )
            db.collection("tv_devices")
                .document(cleanDeviceId)
                .collection("commands")
                .document("latest")
                .set(payload)
                .await()
            AppLogger.info(
                LogSource.FIREBASE,
                "Відправлено на TV ($cleanDeviceId): «$title» [provider=${cleanProvider ?: "—"}, url=${cleanUrl ?: "—"}]"
            )
            Result.success(Unit)
        } catch (e: Exception) {
            AppLogger.error(LogSource.FIREBASE, "Помилка відправки на TV", e)
            Result.failure(IllegalStateException(e.message ?: "Не вдалося відправити на TV", e))
        }
    }

    /**
     * Real-time observer for Android TV remote diagnostic logs stored at
     * `tv_devices/{tvDeviceId}/logs/latest`.
     */
    fun observeTvDiagnosticLogs(tvDeviceId: String): kotlinx.coroutines.flow.Flow<Result<TvDiagnosticLogs>> =
        kotlinx.coroutines.flow.callbackFlow {
            val db = activeFirestore
            val cleanDeviceId = tvDeviceId.trim()
            if (db == null || cleanDeviceId.isBlank()) {
                trySend(Result.failure(IllegalStateException("Firebase або TV не підключено")))
                close()
                return@callbackFlow
            }
            val registration = db.collection("tv_devices")
                .document(cleanDeviceId)
                .collection("logs")
                .document("latest")
                .addSnapshotListener { snapshot, error ->
                    if (error != null) {
                        trySend(Result.failure(IllegalStateException(error.message ?: "Помилка читання логів ТБ", error)))
                        return@addSnapshotListener
                    }
                    trySend(Result.success(parseTvDiagnosticLogs(snapshot)))
                }
            awaitClose { registration.remove() }
        }

    /**
     * Forces a fresh server read of `tv_devices/{tvDeviceId}/logs/latest`.
     */
    suspend fun fetchTvDiagnosticLogsOnce(tvDeviceId: String): Result<TvDiagnosticLogs> {
        val db = activeFirestore ?: return Result.failure(IllegalStateException("Firebase не підключено"))
        val cleanDeviceId = tvDeviceId.trim()
        if (cleanDeviceId.isBlank()) {
            return Result.failure(IllegalStateException("Телевізор не підключено"))
        }
        return try {
            val snapshot = db.collection("tv_devices")
                .document(cleanDeviceId)
                .collection("logs")
                .document("latest")
                .get(Source.SERVER)
                .await()
            Result.success(parseTvDiagnosticLogs(snapshot))
        } catch (e: Exception) {
            AppLogger.error(LogSource.FIREBASE, "Помилка оновлення логів ТБ", e)
            Result.failure(IllegalStateException(e.message ?: "Не вдалося завантажити логи ТБ", e))
        }
    }

    /**
     * Clears `tv_devices/{tvDeviceId}/logs/latest` and writes `clearedAtMs` so the TV app
     * drops its in-memory ring buffer as well.
     */
    suspend fun clearTvDiagnosticLogs(tvDeviceId: String): Result<Unit> {
        val db = activeFirestore ?: return Result.failure(IllegalStateException("Firebase не підключено"))
        val cleanDeviceId = tvDeviceId.trim()
        if (cleanDeviceId.isBlank()) {
            return Result.failure(IllegalStateException("Телевізор не підключено"))
        }
        return try {
            val nowMs = System.currentTimeMillis()
            db.collection("tv_devices")
                .document(cleanDeviceId)
                .collection("logs")
                .document("latest")
                .set(
                    mapOf(
                        "entries" to emptyList<String>(),
                        "clearedAtMs" to nowMs,
                        "updatedAtMs" to nowMs,
                        "updatedAt" to com.google.firebase.firestore.FieldValue.serverTimestamp()
                    ),
                    SetOptions.merge()
                )
                .await()
            Result.success(Unit)
        } catch (e: Exception) {
            AppLogger.error(LogSource.FIREBASE, "Помилка очищення логів ТБ", e)
            Result.failure(IllegalStateException(e.message ?: "Не вдалося очистити логи ТБ", e))
        }
    }

    private fun parseTvDiagnosticLogs(snapshot: com.google.firebase.firestore.DocumentSnapshot?): TvDiagnosticLogs {
        if (snapshot == null || !snapshot.exists()) return TvDiagnosticLogs()
        val rawEntries = snapshot.get("entries") as? List<*>
        val entries = rawEntries?.mapNotNull { it?.toString()?.takeIf(String::isNotBlank) }.orEmpty()
        val serverTsMs = snapshot.getTimestamp("updatedAt")?.toDate()?.time
        val clientTsMs = snapshot.getLong("updatedAtMs")
        val updatedAtMs = serverTsMs ?: clientTsMs
        val appVersion = snapshot.getString("appVersion")?.trim().orEmpty()
        val androidSdk = snapshot.getLong("androidSdk")?.toInt()
        return TvDiagnosticLogs(
            entries = entries,
            updatedAtMs = updatedAtMs,
            appVersion = appVersion,
            androidSdk = androidSdk
        )
    }

    /**
     * Fetches cached AI-localized/summarized TV special episodes from Firestore
     * at `tv_specials_cache/{cacheKey}` (where `cacheKey = "${tmdbId}_${lang}"`).
     */
    suspend fun fetchCachedSpecialEpisodes(cacheKey: String): Map<Int, Pair<String?, String?>>? {
        val db = activeFirestore ?: return null
        if (!isSignedIn || cacheKey.isBlank()) return null
        return try {
            val doc = db.collection(COLLECTION_TV_SPECIALS_CACHE)
                .document(cacheKey)
                .get()
                .await()
            if (!doc.exists()) return null
            val rawJson = doc.getString("episodesJson")?.trim().orEmpty()
            if (rawJson.isBlank()) return null
            val root = org.json.JSONObject(rawJson)
            val result = linkedMapOf<Int, Pair<String?, String?>>()
            val keys = root.keys()
            while (keys.hasNext()) {
                val k = keys.next()
                val epNum = k.toIntOrNull() ?: continue
                val obj = root.optJSONObject(k) ?: continue
                val title = obj.optString("title", "").trim().takeIf { it.isNotBlank() }
                val overview = obj.optString("overview", "").trim().takeIf { it.isNotBlank() }
                if (title != null || overview != null) {
                    result[epNum] = title to overview
                }
            }
            result.takeIf { it.isNotEmpty() }
        } catch (e: Exception) {
            AppLogger.warn(LogSource.FIREBASE, "Не вдалося прочитати кеш спецвипусків ($cacheKey): ${e.message}")
            null
        }
    }

    /**
     * Persists enriched TV special episode titles & summaries to Firestore `tv_specials_cache/{cacheKey}`
     * so all devices / accounts reuse cached summaries without repeating AI calls.
     */
    suspend fun saveCachedSpecialEpisodes(
        cacheKey: String,
        entries: Map<Int, Pair<String?, String?>>
    ) {
        val db = activeFirestore ?: return
        if (!isSignedIn || cacheKey.isBlank() || entries.isEmpty()) return
        try {
            val root = org.json.JSONObject()
            entries.forEach { (epNum, pair) ->
                val obj = org.json.JSONObject()
                pair.first?.takeIf { it.isNotBlank() }?.let { obj.put("title", it) }
                pair.second?.takeIf { it.isNotBlank() }?.let { obj.put("overview", it) }
                if (obj.length() > 0) {
                    root.put(epNum.toString(), obj)
                }
            }
            if (root.length() == 0) return
            val payload = mapOf(
                "episodesJson" to root.toString(),
                "updatedAt" to System.currentTimeMillis()
            )
            db.collection(COLLECTION_TV_SPECIALS_CACHE)
                .document(cacheKey)
                .set(payload, SetOptions.merge())
                .await()
        } catch (e: Exception) {
            AppLogger.warn(LogSource.FIREBASE, "Не вдалося зберегти кеш спецвипусків ($cacheKey): ${e.message}")
        }
    }
}

data class TvDiagnosticLogs(
    val entries: List<String> = emptyList(),
    val updatedAtMs: Long? = null,
    val appVersion: String = "",
    val androidSdk: Int? = null
)
