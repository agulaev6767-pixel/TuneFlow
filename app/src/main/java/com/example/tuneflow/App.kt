package com.example.tuneflow

import android.app.Application
import com.example.tuneflow.data.MusicRepository
import com.example.tuneflow.data.local.AppDatabase
import com.example.tuneflow.data.remote.*
import okhttp3.OkHttpClient
import org.schabi.newpipe.extractor.NewPipe
import org.schabi.newpipe.extractor.localization.Localization
import java.util.concurrent.TimeUnit

class App : Application() {
    val http by lazy {
        OkHttpClient.Builder()
            .connectTimeout(15, TimeUnit.SECONDS)
            .readTimeout(20, TimeUnit.SECONDS)
            .build()
    }
    val musicSource by lazy { MusicSource() }
    val repository by lazy {
        MusicRepository(musicSource, LrcLibApi(http), AppDatabase.create(this).dao())
    }

    override fun onCreate() {
        super.onCreate()
        NewPipe.init(NewPipeDownloader(http), Localization("en", "US"))
    }
}
