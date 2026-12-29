package com.example.sociomusic.widget

import android.content.ComponentName
import android.content.Context
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.*
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.glance.*
import androidx.glance.action.*
import androidx.glance.appwidget.*
import androidx.glance.appwidget.action.ActionCallback
import androidx.glance.appwidget.action.actionRunCallback
import androidx.glance.layout.*
import androidx.glance.material3.ColorProviders
import androidx.glance.text.*
import androidx.glance.unit.ColorProvider
import androidx.media3.session.MediaController
import androidx.media3.session.SessionToken
import com.example.sociomusic.App
import com.example.sociomusic.MainActivity
import com.example.sociomusic.R
import com.example.sociomusic.playback.PlaybackService
import com.example.sociomusic.playback.toMediaItem
import com.example.sociomusic.playback.toTrack
import com.example.sociomusic.ui.accent
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.guava.await

enum class Kind { COMPACT, CARD, LYRICS }

abstract class BaseWidget(private val kind: Kind) : GlanceAppWidget() {
    override suspend fun provideGlance(context: Context, id: GlanceId) {
        val app = context.applicationContext as App
        provideContent {
            val data by WidgetHub.data.collectAsState()
            val settings by app.repository.settings.settings.collectAsState()
            val scheme = darkColorScheme(primary = settings.theme.accent())
            GlanceTheme(colors = ColorProviders(light = scheme, dark = scheme)) { Content(kind, data) }
        }
    }
}

class CompactWidget : BaseWidget(Kind.COMPACT)
class CardWidget : BaseWidget(Kind.CARD)
class LyricsWidget : BaseWidget(Kind.LYRICS)

class CompactReceiver : GlanceAppWidgetReceiver() { override val glanceAppWidget = CompactWidget() }
class CardReceiver : GlanceAppWidgetReceiver() { override val glanceAppWidget = CardWidget() }
class LyricsReceiver : GlanceAppWidgetReceiver() { override val glanceAppWidget = LyricsWidget() }

private val openKey = ActionParameters.Key<String>("open")
private val commandKey = ActionParameters.Key<String>("command")

@Composable
private fun Content(kind: Kind, data: WidgetData) {
    Box(GlanceModifier.fillMaxSize().background(Color(0xFF08080A)).cornerRadius(24.dp)) {
        if (kind != Kind.COMPACT) data.background?.let {
            Image(ImageProvider(it), null, GlanceModifier.fillMaxSize(), ContentScale.Crop)
        }
        // Только лёгкое затемнение поверх размытой обложки — без серой плашки.
        if (kind != Kind.COMPACT) {
            Box(GlanceModifier.fillMaxSize().background(Color(0x66090012))) {}
        }
        when (kind) {
            Kind.COMPACT -> Row(
                GlanceModifier.fillMaxSize().padding(8.dp).clickable(actionStartActivity<MainActivity>()),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Image(
                    data.art?.let { ImageProvider(it) } ?: ImageProvider(R.drawable.ic_launcher),
                    null, GlanceModifier.size(54.dp).cornerRadius(10.dp), ContentScale.Crop
                )
                Column(GlanceModifier.defaultWeight().padding(horizontal = 9.dp)) {
                    Text(data.title, maxLines = 1, style = TextStyle(ColorProvider(Color.White), 14.sp, FontWeight.Bold))
                    Text(data.artist, maxLines = 1, style = TextStyle(ColorProvider(Color(0xFFD8D0E4)), 11.sp))
                }
                Buttons(data, false)
            }
            Kind.CARD -> Row(
                GlanceModifier.fillMaxSize().padding(10.dp).clickable(actionStartActivity<MainActivity>()),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Image(
                    data.art?.let { ImageProvider(it) } ?: ImageProvider(R.drawable.ic_launcher),
                    null, GlanceModifier.fillMaxHeight().width(92.dp).cornerRadius(16.dp), ContentScale.Crop
                )
                Column(
                    GlanceModifier.defaultWeight().fillMaxHeight().padding(start = 12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(data.title, maxLines = 2, style = TextStyle(ColorProvider(Color.White), 16.sp, FontWeight.Bold))
                    Text(data.artist, maxLines = 1, style = TextStyle(ColorProvider(Color(0xFFD8D0E4)), 12.sp))
                    Spacer(GlanceModifier.defaultWeight())
                    Row(GlanceModifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                        Buttons(data, false)
                    }
                }
            }
            Kind.LYRICS -> Column(
                GlanceModifier.fillMaxSize().padding(8.dp).clickable(
                    actionStartActivity<MainActivity>(actionParametersOf(openKey to "lyrics"))
                ),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(GlanceModifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    Image(
                        data.art?.let { ImageProvider(it) } ?: ImageProvider(R.drawable.ic_launcher),
                        null, GlanceModifier.size(40.dp).cornerRadius(10.dp), ContentScale.Crop
                    )
                    Column(GlanceModifier.defaultWeight().padding(start = 10.dp)) {
                        Text(data.title, maxLines = 1, style = TextStyle(ColorProvider(Color.White), 14.sp, FontWeight.Bold))
                        Text(data.artist, maxLines = 1, style = TextStyle(ColorProvider(Color(0xFFD8D0E4)), 11.sp))
                    }
                }
                Spacer(GlanceModifier.height(5.dp))
                Column(GlanceModifier.fillMaxWidth().defaultWeight(), verticalAlignment = Alignment.CenterVertically) {
                    Text(data.previousLine, maxLines = 4,
                        style = TextStyle(ColorProvider(Color(0xFFBDB4CC)), 14.sp, FontWeight.Medium))
                    Text(data.activeLine.ifEmpty { data.text.ifEmpty { "♪" } }, maxLines = 4,
                        style = TextStyle(ColorProvider(Color.White), 20.sp, FontWeight.Bold))
                    Text(data.nextLine, maxLines = 4,
                        style = TextStyle(ColorProvider(Color(0xFFD0C7DC)), 15.sp, FontWeight.Medium))
                    Text(data.nextLine2, maxLines = 4,
                        style = TextStyle(ColorProvider(Color(0xFFBDB4CC)), 15.sp, FontWeight.Medium))
                }
                Row(GlanceModifier.fillMaxWidth().height(40.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                    Buttons(data, true)
                }
            }
        }
    }
}

@Composable
private fun Buttons(data: WidgetData, like: Boolean) {
    Control(R.drawable.ic_w_prev, "prev", "Назад")
    Control(if (data.playing) R.drawable.ic_w_pause else R.drawable.ic_w_play, "toggle", "Играть или пауза")
    Control(R.drawable.ic_w_next, "next", "Вперёд")
    if (like) Control(if (data.liked) R.drawable.ic_w_liked else R.drawable.ic_w_like, "like", "Лайк")
}

@Composable
private fun Control(icon: Int, command: String, label: String) = Image(
    ImageProvider(icon), label,
    GlanceModifier.size(40.dp).padding(8.dp)
        .clickable(actionRunCallback<CommandAction>(actionParametersOf(commandKey to command)))
)

class CommandAction : ActionCallback {
    override suspend fun onAction(context: Context, glanceId: GlanceId, parameters: ActionParameters) =
        withContext(Dispatchers.Main) {
            val app = context.applicationContext as App
            val token = SessionToken(app, ComponentName(app, PlaybackService::class.java))
            val player = MediaController.Builder(app, token).buildAsync().await()
            try {
                // сервис только что запустился: восстанавливаем последний трек
                if (player.mediaItemCount == 0) {
                    val last = app.repository.recent.first().firstOrNull() ?: return@withContext
                    player.setMediaItem(last.toMediaItem())
                    player.prepare()
                }
                when (parameters[commandKey]) {
                    "prev" -> player.seekToPrevious()
                    "next" -> player.seekToNext()
                    "like" -> player.currentMediaItem?.toTrack()?.let {
                        app.repository.setFavorite(it, !app.repository.isFavorite(it.id).first())
                    }
                    else -> if (player.playWhenReady && player.playbackState != 1 && player.playbackState != 4) {
                        player.pause()
                    } else {
                        if (player.playbackState == 1) player.prepare()
                        if (player.playbackState == 4) player.seekToDefaultPosition()
                        player.play()
                    }
                }
                delay(1500)
            } finally {
                player.release()
            }
        }
}
