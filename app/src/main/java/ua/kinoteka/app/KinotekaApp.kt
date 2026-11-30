package ua.kinoteka.app

import android.app.Application
import okhttp3.Dns
import okhttp3.OkHttpClient
import okhttp3.Protocol
import ua.kinoteka.app.data.local.AppDatabase
import ua.kinoteka.app.data.preferences.PreferencesRepository
import ua.kinoteka.app.data.remote.FirebaseManager
import ua.kinoteka.app.data.remote.GeminiApiService
import ua.kinoteka.app.data.remote.OmdbApiService
import ua.kinoteka.app.data.remote.TmdbApiService
import ua.kinoteka.app.data.remote.WhereToWatchService
import ua.kinoteka.app.data.repository.KinotekaRepository
import ua.kinoteka.app.util.AppLogger
import ua.kinoteka.app.util.LogSource
import ua.kinoteka.app.util.NotificationHelper
import java.net.Inet6Address
import java.net.InetAddress
import java.util.concurrent.TimeUnit

class KinotekaApp : Application() {

    lateinit var repository: KinotekaRepository
        private set

    override fun onCreate() {
        super.onCreate()
        AppLogger.info(LogSource.APP, "Запуск Кінотека v${BuildConfig.APP_VERSION_NAME}")
        NotificationHelper.ensureChannels(this)

        val okHttpClient = OkHttpClient.Builder()
            .connectTimeout(15, TimeUnit.SECONDS)
            .readTimeout(30, TimeUnit.SECONDS)
            .writeTimeout(30, TimeUnit.SECONDS)
            .build()

        // Dedicated Gemini HTTP client: HTTP/1.1 + IPv4-first DNS + strict timeouts to prevent 45s hangs
        val ipv4FirstDns = object : Dns {
            override fun lookup(hostname: String): List<InetAddress> {
                return InetAddress.getAllByName(hostname).sortedBy { it is Inet6Address }
            }
        }
        val geminiOkHttpClient = OkHttpClient.Builder()
            .protocols(listOf(Protocol.HTTP_1_1))
            .dns(ipv4FirstDns)
            .connectTimeout(15, TimeUnit.SECONDS)
            .readTimeout(30, TimeUnit.SECONDS)
            .writeTimeout(20, TimeUnit.SECONDS)
            .callTimeout(45, TimeUnit.SECONDS)
            .build()

        val database = AppDatabase.getInstance(this)
        val preferencesRepository = PreferencesRepository(this)
        val firebaseManager = FirebaseManager(this)
        val tmdbApi = TmdbApiService(okHttpClient)
        val omdbApi = OmdbApiService(okHttpClient)
        val geminiApi = GeminiApiService(this, geminiOkHttpClient)
        val whereToWatchService = WhereToWatchService(okHttpClient)

        repository = KinotekaRepository(
            appContext = this,
            filmDao = database.filmDao(),
            customListDao = database.customListDao(),
            localNotificationDao = database.localNotificationDao(),
            preferencesRepository = preferencesRepository,
            firebaseManager = firebaseManager,
            tmdbApi = tmdbApi,
            omdbApi = omdbApi,
            geminiApi = geminiApi,
            whereToWatchService = whereToWatchService,
            httpClient = okHttpClient
        )
    }
}
