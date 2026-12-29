package com.example.sociomusic

import android.app.Application
import com.example.sociomusic.data.MusicRepository
import com.example.sociomusic.data.local.AppDatabase
import com.example.sociomusic.data.remote.*
import okhttp3.OkHttpClient
import org.schabi.newpipe.extractor.NewPipe
import org.schabi.newpipe.extractor.localization.Localization
import androidx.media3.database.StandaloneDatabaseProvider
import androidx.media3.datasource.cache.SimpleCache
import androidx.media3.datasource.cache.LeastRecentlyUsedCacheEvictor
import java.util.concurrent.TimeUnit

@OptIn(androidx.media3.common.util.UnstableApi::class)
class App : Application() {
    val http by lazy {
        OkHttpClient.Builder()
            .connectTimeout(15, TimeUnit.SECONDS)
            .readTimeout(20, TimeUnit.SECONDS)
            .build()
    }
    val musicSource by lazy { MusicSource() }
    val databaseProvider by lazy { StandaloneDatabaseProvider(this) }
    val audioCache by lazy { SimpleCache(java.io.File(cacheDir, "media3_audio"), LeastRecentlyUsedCacheEvictor(512L * 1024L * 1024L), databaseProvider) }
    val repository by lazy {
        MusicRepository(musicSource, LrcLibApi(http), AppDatabase.create(this).dao(),
            com.example.sociomusic.data.SettingsStore(this), audioCache, http, java.io.File(filesDir, "offline_tracks"))
    }

    override fun onCreate() {
        super.onCreate()
        NewPipe.init(NewPipeDownloader(http), Localization("en", "US"))
    }
}
