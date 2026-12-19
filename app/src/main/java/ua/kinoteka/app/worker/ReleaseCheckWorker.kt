package ua.kinoteka.app.worker

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import androidx.work.Constraints
import androidx.work.CoroutineWorker
import androidx.work.Data
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.ExistingWorkPolicy
import androidx.work.NetworkType
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import kotlinx.coroutines.delay
import okhttp3.OkHttpClient
import ua.kinoteka.app.BuildConfig
import ua.kinoteka.app.data.local.AppDatabase
import ua.kinoteka.app.data.local.FilmEntity
import ua.kinoteka.app.data.local.LocalNotificationEntity
import ua.kinoteka.app.data.model.FilmNotification
import ua.kinoteka.app.data.preferences.PreferencesRepository
import ua.kinoteka.app.data.remote.TmdbApiService
import ua.kinoteka.app.util.AppLogger
import ua.kinoteka.app.util.LogSource
import ua.kinoteka.app.util.NotificationHelper
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.util.concurrent.TimeUnit

/**
 * Periodic (every 2 days) & exact-alarm background worker that:
 * 1. Refreshes TMDB theatrical & digital release dates for upcoming unwatched Watchlist items
 *    to catch postponements and newly announced digital releases.
 * 2. Fires distinct local notifications on theatrical and digital release dates (respecting DND
 *    and the user's «Нагадування про релізи» toggle) and records them into `local_notifications`
 *    so they appear in the unified «Сповіщення» bell popover.
 * 3. Schedules an exact/inexact AlarmManager wakeup for the earliest upcoming release date at 10:00.
 */
class ReleaseCheckWorker(
    appContext: Context,
    params: WorkerParameters
) : CoroutineWorker(appContext, params) {

    override suspend fun doWork(): Result {
        return try {
            val prefsRepo = PreferencesRepository(applicationContext)
            val prefs = prefsRepo.getPreferencesOnce()
            NotificationHelper.saveDndConfig(applicationContext, prefs)

            if (!prefs.releaseNotificationsEnabled) {
                cancelNextReleaseAlarm(applicationContext)
                return Result.success()
            }

            val refreshFromTmdb = inputData.getBoolean(KEY_REFRESH_TMDB, true)
            val db = AppDatabase.getInstance(applicationContext)
            val filmDao = db.filmDao()
            val localNotifDao = db.localNotificationDao()

            val tmdbKey = prefs.tmdbApiKeyOverride.ifBlank { BuildConfig.DEFAULT_TMDB_API_KEY }
            val allPersonal = filmDao.getAllFilmsOnce().filter { it.isPersonal }
            val unwatchedPersonal = allPersonal
                .filter { !it.isWatched }
                .sortedByDescending { it.isFavorite }

            val today = LocalDate.now()
            val yesterday = today.minusDays(1)
            var earliestExtraFutureDate: LocalDate? = null

            if (refreshFromTmdb && tmdbKey.isNotBlank()) {
                val client = OkHttpClient.Builder()
                    .connectTimeout(15, TimeUnit.SECONDS)
                    .readTimeout(20, TimeUnit.SECONDS)
                    .build()
                val tmdbApi = TmdbApiService(client)

                // 1. Refresh theatrical & digital dates (prioritizing wishlisted «Бажане» titles)
                val candidates = unwatchedPersonal.filter { film ->
                    shouldRefreshReleaseDates(film, today)
                }

                if (candidates.isNotEmpty()) {
                    AppLogger.info(LogSource.TMDB, "Перевірка дат релізу для ${candidates.size} стрічок у «Подивитись»")
                }

                for (film in candidates) {
                    val (theatrical, digital) = tmdbApi.fetchReleaseDates(film.tmdbId, film.mediaType, tmdbKey)
                    val newTheatrical = theatrical ?: film.theatricalReleaseDate
                    val newDigital = digital?.takeIf { it != newTheatrical } ?: film.digitalReleaseDate?.takeIf { it != newTheatrical }
                    if (newTheatrical != film.theatricalReleaseDate || newDigital != film.digitalReleaseDate) {
                        val updated = film.copy(
                            theatricalReleaseDate = newTheatrical,
                            digitalReleaseDate = newDigital,
                            updatedAt = System.currentTimeMillis()
                        )
                        filmDao.upsert(updated)
                        AppLogger.info(
                            LogSource.TMDB,
                            "Оновлено дати релізу «${film.titleUk}»: світ=${newTheatrical ?: "—"}, цифра=${newDigital ?: "—"}"
                        )
                    }
                    delay(160L)
                }

                // 2. Episode-by-episode alerts for staggered TV series (prioritizing wishlisted «Бажане» series)
                val tvCandidates = allPersonal
                    .filter { it.mediaType.equals("tv", ignoreCase = true) && (it.isFavorite || !it.isWatched) }
                    .filter { it.isFavorite || it.year == null || it.year >= today.year - 5 }
                    .sortedByDescending { it.isFavorite }

                if (tvCandidates.isNotEmpty()) {
                    val notifiedEpisodeKeys = prefsRepo.getNotifiedEpisodeKeysOnce().toMutableSet()
                    for (series in tvCandidates) {
                        val epInfo = tmdbApi.fetchTvEpisodeReleaseInfo(series.tmdbId, tmdbKey)
                        if (epInfo != null && epInfo.isStaggeredSeason) {
                            val epAirDate = parseDate(epInfo.airDate)
                            if (epAirDate != null && (epAirDate == today || epAirDate == yesterday)) {
                                val episodeKey = "${series.id}_S${epInfo.seasonNumber}_E${epInfo.episodeNumber}"
                                if (!notifiedEpisodeKeys.contains(episodeKey)) {
                                    val epSuffix = epInfo.episodeName?.let { ": $it" }.orEmpty()
                                    val body = "«${series.titleUk}» — Сезон ${epInfo.seasonNumber}, Серія ${epInfo.episodeNumber}$epSuffix"
                                    val notifId = "${FilmNotification.TYPE_RELEASE_EPISODE}_$episodeKey"
                                    val entity = LocalNotificationEntity(
                                        id = notifId,
                                        tmdbId = series.tmdbId,
                                        mediaType = series.mediaType,
                                        titleUk = series.titleUk,
                                        posterUrl = series.posterUrl,
                                        year = series.year,
                                        type = FilmNotification.TYPE_RELEASE_EPISODE,
                                        releaseDate = epInfo.airDate,
                                        messageBody = body,
                                        isRead = false,
                                        createdAt = System.currentTimeMillis(),
                                        isPriorityFavorite = series.isFavorite
                                    )
                                    localNotifDao.insertIfAbsent(entity)
                                    NotificationHelper.showRecommendationIfNew(applicationContext, entity.toFilmNotification())
                                    prefsRepo.addNotifiedEpisodeKey(episodeKey)
                                    notifiedEpisodeKeys.add(episodeKey)
                                    AppLogger.info(LogSource.TMDB, "Сповіщення про нову серію: $body")
                                }
                            }
                            val nextEpDate = parseDate(epInfo.nextEpisodeAirDate)
                            if (nextEpDate != null && nextEpDate.isAfter(today)) {
                                if (earliestExtraFutureDate == null || nextEpDate.isBefore(earliestExtraFutureDate)) {
                                    earliestExtraFutureDate = nextEpDate
                                }
                            }
                        }
                        delay(160L)
                    }
                }
            }

            evaluateAndScheduleDueReleases(
                context = applicationContext,
                allFilms = filmDao.getAllFilmsOnce(),
                localNotifDao = localNotifDao,
                extraEarliestFutureDate = earliestExtraFutureDate
            )
            Result.success()
        } catch (e: Exception) {
            AppLogger.warn(LogSource.APP, "Помилка перевірки релізів: ${e.message}")
            Result.retry()
        }
    }

    private fun shouldRefreshReleaseDates(film: FilmEntity, today: LocalDate): Boolean {
        val theatrical = parseDate(film.theatricalReleaseDate)
        val digital = parseDate(film.digitalReleaseDate)
        // Refresh if missing dates for recent/upcoming titles, or if theatrical/digital is upcoming or recent
        if (theatrical == null) {
            val y = film.year ?: return true
            return y >= today.year - 1
        }
        if (!theatrical.isBefore(today.minusDays(14))) return true
        if (film.mediaType == "movie") {
            if (digital == null && !theatrical.isBefore(today.minusDays(210))) return true
            if (digital != null && !digital.isBefore(today.minusDays(7))) return true
        }
        return false
    }

    companion object {
        const val ACTION_CHECK_RELEASES = "ua.kinoteka.app.ACTION_CHECK_RELEASES"
        private const val REQUEST_CODE_RELEASE_ALARM = 7409
        private const val UNIQUE_PERIODIC_WORK = "kinoteka_release_check_periodic"
        private const val UNIQUE_IMMEDIATE_WORK = "kinoteka_release_check_now"
        private const val KEY_REFRESH_TMDB = "refresh_tmdb"

        private fun parseDate(iso: String?): LocalDate? =
            iso?.takeIf { it.length >= 10 }?.let { runCatching { LocalDate.parse(it.take(10)) }.getOrNull() }

        /**
         * Evaluates all unwatched personal films for theatrical & digital releases due today
         * (or missed yesterday for items added prior to release), records them in Room's
         * `local_notifications` bell center, triggers local system notifications respecting DND,
         * and schedules the next future alarm.
         */
        suspend fun evaluateAndScheduleDueReleases(
            context: Context,
            allFilms: List<FilmEntity>,
            localNotifDao: ua.kinoteka.app.data.local.LocalNotificationDao,
            extraEarliestFutureDate: LocalDate? = null
        ) {
            if (!NotificationHelper.isReleaseNotificationsEnabled(context)) {
                cancelNextReleaseAlarm(context)
                return
            }

            val prefsRepo = PreferencesRepository(context)
            val notifiedReleaseKeys = prefsRepo.getNotifiedReleaseKeysOnce().toMutableSet()

            val zone = ZoneId.systemDefault()
            val today = LocalDate.now(zone)
            val yesterday = today.minusDays(1)
            val unwatched = allFilms
                .filter { it.isPersonal && !it.isWatched }
                .sortedByDescending { it.isFavorite }

            var earliestFutureDate: LocalDate? = extraEarliestFutureDate

            for (film in unwatched) {
                val addedLocalDate = Instant.ofEpochMilli(film.addedAt).atZone(zone).toLocalDate()
                val theatrical = parseDate(film.theatricalReleaseDate)
                val digital = parseDate(film.digitalReleaseDate)?.takeIf { it != theatrical }

                if (theatrical != null) {
                    if (theatrical == today || (theatrical == yesterday && !addedLocalDate.isAfter(theatrical))) {
                        triggerReleaseAlert(
                            context = context,
                            localNotifDao = localNotifDao,
                            prefsRepo = prefsRepo,
                            notifiedReleaseKeys = notifiedReleaseKeys,
                            film = film,
                            type = FilmNotification.TYPE_RELEASE_THEATRICAL,
                            releaseDateIso = theatrical.toString()
                        )
                    } else if (theatrical.isAfter(today)) {
                        if (earliestFutureDate == null || theatrical.isBefore(earliestFutureDate)) {
                            earliestFutureDate = theatrical
                        }
                    }
                }

                if (digital != null) {
                    if (digital == today || (digital == yesterday && !addedLocalDate.isAfter(digital))) {
                        triggerReleaseAlert(
                            context = context,
                            localNotifDao = localNotifDao,
                            prefsRepo = prefsRepo,
                            notifiedReleaseKeys = notifiedReleaseKeys,
                            film = film,
                            type = FilmNotification.TYPE_RELEASE_DIGITAL,
                            releaseDateIso = digital.toString()
                        )
                    } else if (digital.isAfter(today)) {
                        if (earliestFutureDate == null || digital.isBefore(earliestFutureDate)) {
                            earliestFutureDate = digital
                        }
                    }
                }
            }

            if (earliestFutureDate != null) {
                scheduleNextReleaseAlarm(context, earliestFutureDate)
            } else {
                cancelNextReleaseAlarm(context)
            }
        }

        private suspend fun triggerReleaseAlert(
            context: Context,
            localNotifDao: ua.kinoteka.app.data.local.LocalNotificationDao,
            prefsRepo: PreferencesRepository,
            notifiedReleaseKeys: MutableSet<String>,
            film: FilmEntity,
            type: String,
            releaseDateIso: String
        ) {
            val id = "${type}_${film.id}_$releaseDateIso"
            if (notifiedReleaseKeys.contains(id)) return

            val body = if (type == FilmNotification.TYPE_RELEASE_THEATRICAL) {
                "🎬 Сьогодні світова прем'єра: ${film.titleUk}"
            } else {
                "📲 Вийшов у цифрі: ${film.titleUk}"
            }

            val existing = localNotifDao.getById(id)
            if (existing == null) {
                val entity = LocalNotificationEntity(
                    id = id,
                    tmdbId = film.tmdbId,
                    mediaType = film.mediaType,
                    titleUk = film.titleUk,
                    posterUrl = film.posterUrl,
                    year = film.year,
                    type = type,
                    releaseDate = releaseDateIso,
                    messageBody = body,
                    isRead = false,
                    createdAt = System.currentTimeMillis(),
                    isPriorityFavorite = film.isFavorite
                )
                localNotifDao.insertIfAbsent(entity)
                NotificationHelper.showRecommendationIfNew(context, entity.toFilmNotification())
                prefsRepo.addNotifiedReleaseKey(id)
                notifiedReleaseKeys.add(id)
            } else if (!existing.isRead) {
                NotificationHelper.showRecommendationIfNew(context, existing.toFilmNotification())
                prefsRepo.addNotifiedReleaseKey(id)
                notifiedReleaseKeys.add(id)
            }
        }

        private fun buildAlarmPendingIntent(context: Context): PendingIntent {
            val intent = Intent(context, NotificationAlarmReceiver::class.java).apply {
                action = ACTION_CHECK_RELEASES
            }
            return PendingIntent.getBroadcast(
                context,
                REQUEST_CODE_RELEASE_ALARM,
                intent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
        }

        @Volatile
        private var lastScheduledReleaseDateIso: String? = null

        fun scheduleNextReleaseAlarm(context: Context, targetDate: LocalDate) {
            val targetIso = targetDate.toString()
            if (lastScheduledReleaseDateIso == targetIso) {
                return
            }
            val zone = ZoneId.systemDefault()
            val triggerMillis = targetDate.atTime(10, 0).atZone(zone).toInstant().toEpochMilli()
            val now = System.currentTimeMillis()
            val safeTrigger = triggerMillis.coerceAtLeast(now + 60_000L)
            val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager
            val pi = buildAlarmPendingIntent(context)
            try {
                if (NotificationHelper.canScheduleExactAlarms(context)) {
                    alarmManager.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, safeTrigger, pi)
                } else {
                    alarmManager.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, safeTrigger, pi)
                }
                lastScheduledReleaseDateIso = targetIso
                AppLogger.info(LogSource.APP, "Заплановано нагадування про реліз на $targetDate о 10:00")
            } catch (_: SecurityException) {
                runCatching {
                    alarmManager.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, safeTrigger, pi)
                    lastScheduledReleaseDateIso = targetIso
                }
            }
        }

        fun cancelNextReleaseAlarm(context: Context) {
            lastScheduledReleaseDateIso = null
            val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager
            runCatching { alarmManager.cancel(buildAlarmPendingIntent(context)) }
        }

        fun schedulePeriodic(context: Context) {
            val constraints = Constraints.Builder()
                .setRequiredNetworkType(NetworkType.CONNECTED)
                .build()
            val request = PeriodicWorkRequestBuilder<ReleaseCheckWorker>(2, TimeUnit.DAYS)
                .setConstraints(constraints)
                .setInputData(Data.Builder().putBoolean(KEY_REFRESH_TMDB, true).build())
                .build()
            WorkManager.getInstance(context).enqueueUniquePeriodicWork(
                UNIQUE_PERIODIC_WORK,
                ExistingPeriodicWorkPolicy.KEEP,
                request
            )
        }

        fun enqueueImmediateCheck(context: Context, refreshFromTmdb: Boolean = false) {
            val builder = OneTimeWorkRequestBuilder<ReleaseCheckWorker>()
                .setInputData(Data.Builder().putBoolean(KEY_REFRESH_TMDB, refreshFromTmdb).build())
            if (refreshFromTmdb) {
                builder.setConstraints(
                    Constraints.Builder().setRequiredNetworkType(NetworkType.CONNECTED).build()
                )
            }
            WorkManager.getInstance(context).enqueueUniqueWork(
                UNIQUE_IMMEDIATE_WORK,
                ExistingWorkPolicy.REPLACE,
                builder.build()
            )
        }

        fun cancelAll(context: Context) {
            cancelNextReleaseAlarm(context)
            val wm = WorkManager.getInstance(context)
            wm.cancelUniqueWork(UNIQUE_PERIODIC_WORK)
            wm.cancelUniqueWork(UNIQUE_IMMEDIATE_WORK)
        }
    }
}
