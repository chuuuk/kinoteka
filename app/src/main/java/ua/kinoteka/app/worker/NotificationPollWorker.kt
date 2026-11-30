package ua.kinoteka.app.worker

import android.content.Context
import androidx.work.Constraints
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.ExistingWorkPolicy
import androidx.work.NetworkType
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import com.google.firebase.FirebaseApp
import com.google.firebase.FirebaseOptions
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.coroutines.tasks.await
import ua.kinoteka.app.data.model.FilmNotification
import ua.kinoteka.app.data.preferences.PreferencesRepository
import ua.kinoteka.app.data.remote.FirebaseManager
import ua.kinoteka.app.util.NotificationHelper
import java.util.concurrent.TimeUnit

class NotificationPollWorker(
    appContext: Context,
    params: WorkerParameters
) : CoroutineWorker(appContext, params) {

    override suspend fun doWork(): Result {
        return try {
            val prefs = PreferencesRepository(applicationContext).getPreferencesOnce()
            NotificationHelper.saveDndConfig(applicationContext, prefs)
            val fbConfig = prefs.customFirebaseConfig

            val app = if (fbConfig != null && fbConfig.isValid()) {
                val stableName = FirebaseManager.stableCustomAppName(fbConfig.projectId)
                FirebaseApp.getApps(applicationContext).firstOrNull { it.name == stableName }
                    ?: run {
                        val builder = FirebaseOptions.Builder()
                            .setProjectId(fbConfig.projectId)
                            .setApiKey(fbConfig.apiKey)
                            .setApplicationId(fbConfig.appId)
                        if (fbConfig.storageBucket.isNotBlank()) {
                            builder.setStorageBucket(fbConfig.storageBucket)
                        }
                        FirebaseApp.initializeApp(applicationContext, builder.build(), stableName)
                    }
            } else {
                FirebaseApp.getApps(applicationContext).firstOrNull { it.name == FirebaseApp.DEFAULT_APP_NAME }
                    ?: runCatching { FirebaseApp.initializeApp(applicationContext) }.getOrNull()
            } ?: return Result.success()

            val auth = FirebaseAuth.getInstance(app)
            val currentUid = auth.currentUser?.uid ?: return Result.success()
            val db = FirebaseFirestore.getInstance(app)

            val snapshot = db.collection(FirebaseManager.COLLECTION_NOTIFICATIONS)
                .whereEqualTo("recipientUid", currentUid)
                .get()
                .await()

            snapshot.documents.forEach { doc ->
                if (doc.getBoolean("isRead") == true) return@forEach
                val tmdbId = (doc.getLong("tmdbId") ?: return@forEach).toInt()
                val item = FilmNotification(
                    id = doc.id,
                    recipientUid = doc.getString("recipientUid").orEmpty(),
                    senderUid = doc.getString("senderUid").orEmpty(),
                    senderName = doc.getString("senderName") ?: "Користувач",
                    tmdbId = tmdbId,
                    mediaType = doc.getString("mediaType") ?: "movie",
                    titleUk = doc.getString("titleUk").orEmpty(),
                    posterUrl = doc.getString("posterUrl"),
                    year = doc.getLong("year")?.toInt(),
                    isRead = false,
                    createdAt = doc.getLong("createdAt") ?: 0L,
                    isThanked = doc.getBoolean("isThanked") ?: false,
                    type = doc.getString("type") ?: FilmNotification.TYPE_RECOMMENDATION,
                    messageBody = doc.getString("messageBody")
                )
                NotificationHelper.showRecommendationIfNew(applicationContext, item)
            }
            Result.success()
        } catch (_: Exception) {
            Result.retry()
        }
    }

    companion object {
        private const val UNIQUE_PERIODIC_WORK = "kinoteka_notification_poll"
        private const val UNIQUE_IMMEDIATE_WORK = "kinoteka_notification_poll_now"

        fun schedule(context: Context) {
            val constraints = Constraints.Builder()
                .setRequiredNetworkType(NetworkType.CONNECTED)
                .build()

            val request = PeriodicWorkRequestBuilder<NotificationPollWorker>(
                15,
                TimeUnit.MINUTES
            )
                .setConstraints(constraints)
                .build()

            WorkManager.getInstance(context).enqueueUniquePeriodicWork(
                UNIQUE_PERIODIC_WORK,
                ExistingPeriodicWorkPolicy.KEEP,
                request
            )
        }

        fun enqueueImmediatePoll(context: Context) {
            val constraints = Constraints.Builder()
                .setRequiredNetworkType(NetworkType.CONNECTED)
                .build()

            val request = OneTimeWorkRequestBuilder<NotificationPollWorker>()
                .setConstraints(constraints)
                .build()

            WorkManager.getInstance(context).enqueueUniqueWork(
                UNIQUE_IMMEDIATE_WORK,
                ExistingWorkPolicy.REPLACE,
                request
            )
        }

        fun cancelAll(context: Context) {
            val wm = WorkManager.getInstance(context)
            wm.cancelUniqueWork(UNIQUE_PERIODIC_WORK)
            wm.cancelUniqueWork(UNIQUE_IMMEDIATE_WORK)
        }
    }
}
