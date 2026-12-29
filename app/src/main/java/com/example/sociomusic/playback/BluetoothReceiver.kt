package com.example.sociomusic.playback

import android.bluetooth.BluetoothClass
import android.bluetooth.BluetoothDevice
import android.content.BroadcastReceiver
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import androidx.media3.session.MediaController
import androidx.media3.session.SessionToken
import com.example.sociomusic.App
import com.example.sociomusic.data.WaveSource
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.guava.await

class BluetoothReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action != BluetoothDevice.ACTION_ACL_CONNECTED) return
        val app = context.applicationContext as App
        if (!app.repository.settings.settings.value.btAutoWave) return
        @Suppress("DEPRECATION")
        val device = intent.getParcelableExtra<BluetoothDevice>(BluetoothDevice.EXTRA_DEVICE)
        // только аудиоустройства, не часы и не клавиатуры
        val audio = runCatching { device?.bluetoothClass?.majorDeviceClass == BluetoothClass.Device.Major.AUDIO_VIDEO }.getOrDefault(false)
        if (!audio) return
        val pending = goAsync()
        CoroutineScope(Dispatchers.Main).launch {
            var controller: MediaController? = null
            try {
                withTimeout(9_000) {
                    val c = MediaController.Builder(app, SessionToken(app, ComponentName(app, PlaybackService::class.java))).buildAsync().await()
                    controller = c
                    delay(1_000) // даём системе переключить звук на наушники
                    if (c.mediaItemCount == 0) {
                        var tracks = (app.repository.favorites.first() + app.repository.recent.first()).distinctBy { it.id }.shuffled()
                        if (tracks.isEmpty()) tracks = app.repository.search("популярная музыка", WaveSource.ALL)
                        if (tracks.isEmpty()) return@withTimeout
                        c.setMediaItems(tracks.map { it.toMediaItem() })
                    }
                    c.prepare()
                    c.play()
                    delay(4_000) // сервис успевает перейти в foreground
                }
            } catch (e: Exception) {
                android.util.Log.w("BluetoothReceiver", e)
            } finally {
                controller?.release()
                pending.finish()
            }
        }
    }
}
