package com.example.sociomusic.ui

import androidx.compose.animation.core.*
import androidx.compose.foundation.*
import androidx.compose.foundation.gestures.*
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.*
import androidx.compose.ui.geometry.*
import androidx.compose.ui.graphics.*
import androidx.compose.ui.input.pointer.*
import androidx.compose.ui.platform.*
import androidx.compose.ui.unit.*
import android.media.AudioManager
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.sociomusic.data.Track
import kotlin.math.abs

@Composable
fun GestureMode(vm: MainViewModel, track: Track, close: () -> Unit) {
    val audio = LocalContext.current.getSystemService(AudioManager::class.java)
    Dialog(close, DialogProperties(usePlatformDefaultWidth = false)) {
        Column(
            Modifier.fillMaxSize().background(Color.Black)
                .pointerInput(Unit) { detectTapGestures { vm.player.togglePlay() } }
                .pointerInput(Unit) {
                    var total = Offset.Zero
                    var step = 0f
                    var vertical: Boolean? = null
                    detectDragGestures(
                        onDragStart = { total = Offset.Zero; step = 0f; vertical = null },
                        onDragEnd = { if (vertical == false && abs(total.x) > 120f) { if (total.x < 0) vm.player.next() else vm.player.previous() } }
                    ) { change, d ->
                        change.consume()
                        total += d
                        if (vertical == null) vertical = abs(d.y) > abs(d.x)
                        if (vertical == true) {
                            step -= d.y
                            if (abs(step) > 60f) {
                                audio.adjustStreamVolume(AudioManager.STREAM_MUSIC, if (step > 0) AudioManager.ADJUST_RAISE else AudioManager.ADJUST_LOWER, AudioManager.FLAG_SHOW_UI)
                                step = 0f
                            }
                        }
                    }
                }.padding(24.dp),
            Arrangement.Center, Alignment.CenterHorizontally
        ) {
            Cover(track.artworkUrl, Modifier.fillMaxWidth().aspectRatio(1f).clip(androidx.compose.foundation.shape.RoundedCornerShape(32.dp)))
            Spacer(Modifier.height(24.dp))
            Text(track.title, color = Color.White, style = MaterialTheme.typography.headlineMedium, textAlign = TextAlign.Center, maxLines = 2)
            Text(track.artist, color = Color.Gray, style = MaterialTheme.typography.titleLarge)
            Spacer(Modifier.height(32.dp))
            Text("← → трек · ↑ ↓ громкость · тап — пауза", color = Color.Gray)
            BTextButton(close) { Text("Выйти") }
        }
    }
}
