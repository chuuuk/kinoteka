package ua.kinoteka.app.util

import android.Manifest
import android.annotation.SuppressLint
import android.app.AlarmManager
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.PowerManager
import android.provider.Settings
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import ua.kinoteka.app.MainActivity
import ua.kinoteka.app.R
import ua.kinoteka.app.data.local.FilmEntity
import ua.kinoteka.app.data.model.FilmNotification
import ua.kinoteka.app.data.preferences.UserPreferences
import java.util.Calendar

enum class TestNotificationType(val labelUk: String) {
    RECOMMENDED("Порекомендували фільм"),
    THANKED("Подякували"),
    THEATRICAL_RELEASE("Вийшов у прокат"),
    DIGITAL_RELEASE("Вийшов цифровий реліз"),
    EPISODE_FAVORITE("Вихід нової серії (Бажане)")
}

data class DndScheduleConfig(
    val enabled: Boolean = false,
    val startHour: Int = UserPreferences.DEFAULT_DND_START_HOUR,
    val startMinute: Int = UserPreferences.DEFAULT_DND_START_MINUTE,
    val endHour: Int = UserPreferences.DEFAULT_DND_END_HOUR,
    val endMinute: Int = UserPreferences.DEFAULT_DND_END_MINUTE,
    val silentNotifications: Boolean = true
)

object NotificationHelper {
    const val CHANNEL_ID_LOUD = "kinoteka_recommendations_loud"
    const val CHANNEL_ID_SILENT = "kinoteka_recommendations_silent"
    const val CHANNEL_ID_SOCIAL = "kinoteka_social"
    const val CHANNEL_ID_RELEASE_THEATRICAL = "kinoteka_release_theatrical"
    const val CHANNEL_ID_RELEASE_DIGITAL = "kinoteka_release_digital"
    const val CHANNEL_ID_RELEASE_EPISODE = "kinoteka_release_episode"
    const val EXTRA_NOTIFICATION_ID = "extra_kinoteka_notification_id"

    private const val PREFS_NOTIFIED = "kinoteka_notified_recs"
    private const val KEY_IDS = "notified_ids"

    private const val PREFS_DND = "kinoteka_dnd_cache"
    private const val KEY_DND_ENABLED = "dnd_enabled"
    private const val KEY_DND_START_H = "dnd_start_h"
    private const val KEY_DND_START_M = "dnd_start_m"
    private const val KEY_DND_END_H = "dnd_end_h"
    private const val KEY_DND_END_M = "dnd_end_m"
    private const val KEY_DND_SILENT = "dnd_silent"
    private const val KEY_RELEASE_NOTIFICATIONS = "release_notifications_enabled"

    fun ensureChannels(context: Context) {
        val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager

        val loudChannel = NotificationChannel(
            CHANNEL_ID_LOUD,
            "Рекомендації Кінотеки",
            NotificationManager.IMPORTANCE_HIGH
        ).apply {
            description = "Звукові сповіщення про нові рекомендації фільмів та серіалів"
            enableVibration(true)
        }

        val silentChannel = NotificationChannel(
            CHANNEL_ID_SILENT,
            "Рекомендації (Тихі)",
            NotificationManager.IMPORTANCE_LOW
        ).apply {
            description = "Тихі сповіщення у шторці без звуку та вібрації під час «Не турбувати»"
            setSound(null, null)
            enableVibration(false)
        }

        val socialChannel = NotificationChannel(
            CHANNEL_ID_SOCIAL,
            "Рекомендації та подяки",
            NotificationManager.IMPORTANCE_HIGH
        ).apply {
            description = "Сповіщення про рекомендовані фільми та подяки від друзів"
            enableVibration(true)
        }

        val theatricalChannel = NotificationChannel(
            CHANNEL_ID_RELEASE_THEATRICAL,
            "Прем'єри в кіно",
            NotificationManager.IMPORTANCE_HIGH
        ).apply {
            description = "Нагадування про вихід фільмів у кінопрокат"
            enableVibration(true)
        }

        val digitalChannel = NotificationChannel(
            CHANNEL_ID_RELEASE_DIGITAL,
            "Цифрові релізи",
            NotificationManager.IMPORTANCE_HIGH
        ).apply {
            description = "Нагадування про появу фільмів у цифровому релізі"
            enableVibration(true)
        }

        val episodeChannel = NotificationChannel(
            CHANNEL_ID_RELEASE_EPISODE,
            "Нові серії серіалів",
            NotificationManager.IMPORTANCE_HIGH
        ).apply {
            description = "Сповіщення про вихід нових серій серіалів із вашого списку"
            enableVibration(true)
        }

        manager.createNotificationChannel(loudChannel)
        manager.createNotificationChannel(silentChannel)
        manager.createNotificationChannel(socialChannel)
        manager.createNotificationChannel(theatricalChannel)
        manager.createNotificationChannel(digitalChannel)
        manager.createNotificationChannel(episodeChannel)
    }

    fun saveDndConfig(context: Context, prefs: UserPreferences) {
        context.getSharedPreferences(PREFS_DND, Context.MODE_PRIVATE)
            .edit()
            .putBoolean(KEY_DND_ENABLED, prefs.dndEnabled)
            .putInt(KEY_DND_START_H, prefs.dndStartHour)
            .putInt(KEY_DND_START_M, prefs.dndStartMinute)
            .putInt(KEY_DND_END_H, prefs.dndEndHour)
            .putInt(KEY_DND_END_M, prefs.dndEndMinute)
            .putBoolean(KEY_DND_SILENT, prefs.dndSilentNotifications)
            .putBoolean(KEY_RELEASE_NOTIFICATIONS, prefs.releaseNotificationsEnabled)
            .apply()
    }

    fun isReleaseNotificationsEnabled(context: Context): Boolean {
        val sp = context.getSharedPreferences(PREFS_DND, Context.MODE_PRIVATE)
        return sp.getBoolean(KEY_RELEASE_NOTIFICATIONS, true)
    }

    fun readDndConfig(context: Context): DndScheduleConfig {
        val sp = context.getSharedPreferences(PREFS_DND, Context.MODE_PRIVATE)
        return DndScheduleConfig(
            enabled = sp.getBoolean(KEY_DND_ENABLED, false),
            startHour = sp.getInt(KEY_DND_START_H, UserPreferences.DEFAULT_DND_START_HOUR),
            startMinute = sp.getInt(KEY_DND_START_M, UserPreferences.DEFAULT_DND_START_MINUTE),
            endHour = sp.getInt(KEY_DND_END_H, UserPreferences.DEFAULT_DND_END_HOUR),
            endMinute = sp.getInt(KEY_DND_END_M, UserPreferences.DEFAULT_DND_END_MINUTE),
            silentNotifications = sp.getBoolean(KEY_DND_SILENT, true)
        )
    }

    /**
     * Checks whether [now] falls inside the configured Do Not Disturb schedule.
     * Accurately handles both same-day ranges (e.g. 13:00–15:00) and overnight ranges (e.g. 23:00–07:00).
     */
    fun isWithinDndWindow(
        config: DndScheduleConfig,
        now: Calendar = Calendar.getInstance()
    ): Boolean {
        if (!config.enabled) return false
        val nowMinutes = now.get(Calendar.HOUR_OF_DAY) * 60 + now.get(Calendar.MINUTE)
        val startMinutes = config.startHour * 60 + config.startMinute
        val endMinutes = config.endHour * 60 + config.endMinute
        if (startMinutes == endMinutes) return false
        return if (startMinutes < endMinutes) {
            nowMinutes in startMinutes until endMinutes
        } else {
            nowMinutes >= startMinutes || nowMinutes < endMinutes
        }
    }

    fun hasNotificationPermission(context: Context): Boolean {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.POST_NOTIFICATIONS
            ) == PackageManager.PERMISSION_GRANTED
        } else {
            true
        }
    }

    fun areNotificationsEffectivelyEnabled(context: Context): Boolean {
        return hasNotificationPermission(context) &&
            NotificationManagerCompat.from(context).areNotificationsEnabled()
    }

    fun canScheduleExactAlarms(context: Context): Boolean {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            val am = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager
            am.canScheduleExactAlarms()
        } else {
            true
        }
    }

    fun isIgnoringBatteryOptimizations(context: Context): Boolean {
        val pm = context.getSystemService(Context.POWER_SERVICE) as PowerManager
        return pm.isIgnoringBatteryOptimizations(context.packageName)
    }

    fun openNotificationSettings(context: Context) {
        val intent = Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS).apply {
            putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        runCatching { context.startActivity(intent) }.onFailure {
            openAppDetailsSettings(context)
        }
    }

    fun openExactAlarmSettings(context: Context) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            val intent = Intent(
                Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM,
                Uri.parse("package:${context.packageName}")
            ).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            runCatching { context.startActivity(intent) }.onFailure {
                openAppDetailsSettings(context)
            }
        } else {
            openAppDetailsSettings(context)
        }
    }

    @SuppressLint("BatteryLife")
    fun openBatteryOptimizationSettings(context: Context) {
        val direct = Intent(
            Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS,
            Uri.parse("package:${context.packageName}")
        ).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        runCatching { context.startActivity(direct) }.onFailure {
            val fallback = Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            runCatching { context.startActivity(fallback) }.onFailure {
                openAppDetailsSettings(context)
            }
        }
    }

    private fun openAppDetailsSettings(context: Context) {
        val intent = Intent(
            Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
            Uri.parse("package:${context.packageName}")
        ).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        runCatching { context.startActivity(intent) }
    }

    @Synchronized
    fun wasNotified(context: Context, notificationId: String): Boolean {
        val prefs = context.getSharedPreferences(PREFS_NOTIFIED, Context.MODE_PRIVATE)
        val set = prefs.getStringSet(KEY_IDS, emptySet()) ?: emptySet()
        return set.contains(notificationId)
    }

    @Synchronized
    fun markNotifiedLocally(context: Context, notificationId: String) {
        val prefs = context.getSharedPreferences(PREFS_NOTIFIED, Context.MODE_PRIVATE)
        val current = (prefs.getStringSet(KEY_IDS, emptySet()) ?: emptySet()).toMutableSet()
        current.add(notificationId)
        val trimmed = if (current.size > 300) current.toList().takeLast(200).toSet() else current
        prefs.edit().putStringSet(KEY_IDS, trimmed).apply()
    }

    @Synchronized
    fun clearNotifiedHistory(context: Context) {
        context.getSharedPreferences(PREFS_NOTIFIED, Context.MODE_PRIVATE)
            .edit()
            .clear()
            .apply()
        runCatching { NotificationManagerCompat.from(context).cancelAll() }
    }

    fun cancelSystemNotification(context: Context, notificationId: String) {
        runCatching { NotificationManagerCompat.from(context).cancel(notificationId.hashCode()) }
    }

    fun showRecommendationIfNew(context: Context, item: FilmNotification) {
        if (item.isRead) return
        if (item.isReleaseAlert && !isReleaseNotificationsEnabled(context)) return
        if (wasNotified(context, item.id)) return
        if (!areNotificationsEffectivelyEnabled(context)) return

        val dnd = readDndConfig(context)
        val inDnd = isWithinDndWindow(dnd)
        if (inDnd && !dnd.silentNotifications) {
            // Suppress system notification during DND when Silent Notifications is OFF (in-app Bell stays unread)
            return
        }

        ensureChannels(context)

        val useSilentChannel = inDnd && dnd.silentNotifications
        val channelId = if (useSilentChannel) {
            CHANNEL_ID_SILENT
        } else {
            when (item.type) {
                FilmNotification.TYPE_RELEASE_THEATRICAL -> CHANNEL_ID_RELEASE_THEATRICAL
                FilmNotification.TYPE_RELEASE_DIGITAL -> CHANNEL_ID_RELEASE_DIGITAL
                FilmNotification.TYPE_RELEASE_EPISODE -> CHANNEL_ID_RELEASE_EPISODE
                else -> CHANNEL_ID_LOUD
            }
        }

        val typeSeg = if (item.mediaType.equals("tv", ignoreCase = true)) "tv" else "movie"
        val deepLinkUri = Uri.parse("kinoteka://$typeSeg/${item.tmdbId}")
        val intent = Intent(Intent.ACTION_VIEW, deepLinkUri, context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP
            putExtra(EXTRA_NOTIFICATION_ID, item.id)
        }

        val pendingIntent = PendingIntent.getActivity(
            context,
            item.id.hashCode(),
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val favSuffix = if (item.isPriorityFavorite) " • Бажане" else ""
        val notifTitle = when (item.type) {
            FilmNotification.TYPE_RELEASE_THEATRICAL -> "Світовий реліз$favSuffix"
            FilmNotification.TYPE_RELEASE_DIGITAL -> "Цифровий реліз$favSuffix"
            FilmNotification.TYPE_RELEASE_EPISODE -> "Нова серія$favSuffix"
            FilmNotification.TYPE_THANK_YOU -> "Подяка за рекомендацію"
            else -> "Нова рекомендація в Кінотеці"
        }
        val notifBody = when (item.type) {
            FilmNotification.TYPE_RELEASE_THEATRICAL ->
                item.messageBody?.takeIf { it.isNotBlank() }
                    ?: "🎬 Сьогодні світова прем'єра: ${item.titleUk}"
            FilmNotification.TYPE_RELEASE_DIGITAL ->
                item.messageBody?.takeIf { it.isNotBlank() }
                    ?: "📲 Вийшов у цифрі: ${item.titleUk}"
            FilmNotification.TYPE_RELEASE_EPISODE ->
                item.messageBody?.takeIf { it.isNotBlank() }
                    ?: "«${item.titleUk}» — вийшла нова серія"
            FilmNotification.TYPE_THANK_YOU ->
                item.messageBody?.takeIf { it.isNotBlank() }
                    ?: "${item.senderName} отримав(ла) вашу рекомендацію і дякує за «${item.titleUk}»!"
            else -> "Від: ${item.senderName} — ${item.titleUk}"
        }

        val builder = NotificationCompat.Builder(context, channelId)
            .setSmallIcon(R.drawable.ic_notification_k)
            .setContentTitle(notifTitle)
            .setContentText(notifBody)
            .setStyle(NotificationCompat.BigTextStyle().bigText(notifBody))
            .setAutoCancel(true)
            .setContentIntent(pendingIntent)

        if (useSilentChannel) {
            builder
                .setPriority(NotificationCompat.PRIORITY_LOW)
                .setSilent(true)
        } else {
            builder
                .setPriority(NotificationCompat.PRIORITY_HIGH)
                .setDefaults(NotificationCompat.DEFAULT_ALL)
        }

        runCatching {
            NotificationManagerCompat.from(context).notify(item.id.hashCode(), builder.build())
            markNotifiedLocally(context, item.id)
            AppLogger.info(
                LogSource.APP,
                "Сповіщення (${if (useSilentChannel) "тихе" else "зі звуком"}): ${item.senderName} — ${item.titleUk}"
            )
        }
    }

    fun sendTestNotification(
        context: Context,
        type: TestNotificationType,
        sampleFilm: FilmEntity? = null
    ): Boolean {
        if (!areNotificationsEffectivelyEnabled(context)) {
            AppLogger.warn(LogSource.APP, "Тестове сповіщення [${type.labelUk}] заблоковано: немає системного дозволу")
            return false
        }

        ensureChannels(context)

        val fallbackTitle = when (type) {
            TestNotificationType.RECOMMENDED -> "Дюна: Частина друга"
            TestNotificationType.THANKED -> "Інтерстеллар"
            TestNotificationType.THEATRICAL_RELEASE -> "Гаррі Поттер (2026)"
            TestNotificationType.DIGITAL_RELEASE -> "Дюна: Частина друга"
            TestNotificationType.EPISODE_FAVORITE -> "Останні з нас"
        }
        val filmTitle = sampleFilm?.titleUk?.takeIf { it.isNotBlank() } ?: fallbackTitle

        val (channelId, notifTitle, notifBody) = when (type) {
            TestNotificationType.RECOMMENDED -> Triple(
                CHANNEL_ID_SOCIAL,
                "Нова рекомендація",
                "Вам порекомендували фільм «$filmTitle»"
            )
            TestNotificationType.THANKED -> Triple(
                CHANNEL_ID_SOCIAL,
                "Подяка за рекомендацію",
                "Вашу рекомендацію фільму «$filmTitle» оцінили та подякували"
            )
            TestNotificationType.THEATRICAL_RELEASE -> Triple(
                CHANNEL_ID_RELEASE_THEATRICAL,
                "Прем'єра в кіно",
                "Фільм «$filmTitle» вийшов у прокат"
            )
            TestNotificationType.DIGITAL_RELEASE -> {
                val mediaTerm = if (sampleFilm != null) {
                    if (sampleFilm.mediaType.equals("tv", ignoreCase = true)) {
                        if (sampleFilm.seasonNumber > 0 || sampleFilm.episodeNumber > 0) "Епізод" else "Серіал"
                    } else {
                        "Фільм"
                    }
                } else {
                    "Фільм"
                }
                Triple(
                    CHANNEL_ID_RELEASE_DIGITAL,
                    "Цифровий реліз",
                    "$mediaTerm «$filmTitle» вже доступний у цифровому релізі"
                )
            }
            TestNotificationType.EPISODE_FAVORITE -> Triple(
                CHANNEL_ID_RELEASE_EPISODE,
                "Нова серія • Бажане",
                "«$filmTitle» — Сезон 2, Серія 4: Новий горизонт"
            )
        }

        val intent = if (sampleFilm != null) {
            val typeSeg = if (sampleFilm.mediaType.equals("tv", ignoreCase = true)) "tv" else "movie"
            Intent(Intent.ACTION_VIEW, Uri.parse("kinoteka://$typeSeg/${sampleFilm.tmdbId}"), context, MainActivity::class.java)
        } else {
            Intent(context, MainActivity::class.java)
        }.apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP
        }

        val uniqueId = ((System.currentTimeMillis() % 100_000L).toInt() * 10) + 9000 + type.ordinal
        val pendingIntent = PendingIntent.getActivity(
            context,
            uniqueId,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val notification = NotificationCompat.Builder(context, channelId)
            .setSmallIcon(R.drawable.ic_notification_k)
            .setContentTitle(notifTitle)
            .setContentText(notifBody)
            .setStyle(NotificationCompat.BigTextStyle().bigText(notifBody))
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setDefaults(NotificationCompat.DEFAULT_ALL)
            .setAutoCancel(true)
            .setContentIntent(pendingIntent)
            .build()

        return runCatching {
            NotificationManagerCompat.from(context).notify(uniqueId, notification)
            AppLogger.info(
                LogSource.APP,
                "Тестове сповіщення [${type.labelUk}]: $notifTitle — $notifBody"
            )
            true
        }.getOrElse { err ->
            AppLogger.error(LogSource.APP, "Помилка тестового сповіщення [${type.labelUk}]: ${err.message}")
            false
        }
    }
}
