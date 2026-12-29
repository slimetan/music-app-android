package com.tantan.music_app

import android.content.Context
import android.graphics.Bitmap
import android.util.Log
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.glance.ColorFilter
import androidx.glance.GlanceId
import androidx.glance.GlanceModifier
import androidx.glance.Image
import androidx.glance.ImageProvider
import androidx.glance.LocalSize
import androidx.glance.action.ActionParameters
import androidx.glance.action.actionParametersOf
import androidx.glance.action.actionStartActivity
import androidx.glance.action.clickable
import androidx.glance.appwidget.GlanceAppWidget
import androidx.glance.appwidget.GlanceAppWidgetReceiver
import androidx.glance.appwidget.SizeMode
import androidx.glance.appwidget.action.ActionCallback
import androidx.glance.appwidget.action.actionRunCallback
import androidx.glance.appwidget.cornerRadius
import androidx.glance.appwidget.provideContent
import androidx.glance.background
import androidx.glance.layout.Alignment
import androidx.glance.layout.Box
import androidx.glance.layout.Column
import androidx.glance.layout.ContentScale
import androidx.glance.layout.Row
import androidx.glance.layout.Spacer
import androidx.glance.layout.fillMaxSize
import androidx.glance.layout.fillMaxWidth
import androidx.glance.layout.padding
import androidx.glance.layout.size
import androidx.glance.layout.width
import androidx.glance.text.FontWeight
import androidx.glance.text.Text
import androidx.glance.text.TextStyle
import androidx.glance.unit.ColorProvider
import androidx.media3.common.util.UnstableApi
import androidx.media3.common.util.Util
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull

class MusicWidgetReceiver : GlanceAppWidgetReceiver() {
    override val glanceAppWidget = MusicWidget()
}

private val ROW = DpSize(180.dp, 50.dp)
private val PANEL = DpSize(180.dp, 116.dp)
private val white = ColorProvider(Color.White)
private val soft = ColorProvider(Color(0xFFD3CCE6))
private val accent = ColorProvider(Accent)

class MusicWidget : GlanceAppWidget() {
    override val sizeMode = SizeMode.Responsive(setOf(ROW, PANEL))

    override suspend fun provideGlance(context: Context, id: GlanceId) = provideContent {
        val now by Store.now.collectAsState()
        val settings by Store.settings.collectAsState()
        val art by produceState<Bitmap?>(null, now.uri) {
            value = withContext(Dispatchers.IO) {
                loadArt(context, now.uri, 160)
            }
        }
        val background by produceState<Bitmap?>(null, now.uri, settings.bg, settings.bgVersion, settings.blur) {
            value = withContext(Dispatchers.IO) { Background.widgetBitmap(context, now.uri, settings) }
        }
        Content(now, now.path in settings.favorites, art, background, settings.dim)
    }
}

@Composable
private fun Content(now: NowPlaying, favorite: Boolean, art: Bitmap?, background: Bitmap?, dim: Int) {
    val panel = LocalSize.current.height >= PANEL.height
    Box(GlanceModifier.fillMaxSize().cornerRadius(24.dp).background(NightColor).clickable(actionStartActivity<MainActivity>())) {
        if (background != null) {
            Image(ImageProvider(background), null, GlanceModifier.fillMaxSize(), ContentScale.Crop)
            Box(GlanceModifier.fillMaxSize().background(Color.Black.copy(alpha = dim / 100f))) {}
        }
        Column(GlanceModifier.fillMaxSize().padding(horizontal = 10.dp, vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
            Row(GlanceModifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Box(GlanceModifier.size(46.dp).cornerRadius(6.dp).background(Color(0x40FFFFFF)), Alignment.Center) {
                    if (art != null) Image(ImageProvider(art), null, GlanceModifier.fillMaxSize(), ContentScale.Crop)
                    else Image(ImageProvider(R.drawable.ic_note), null, GlanceModifier.size(24.dp), colorFilter = ColorFilter.tint(soft))
                }
                Spacer(GlanceModifier.width(10.dp))
                Column(GlanceModifier.defaultWeight()) {
                    Text(now.title.ifEmpty { "Chưa phát bài nào" }, style = TextStyle(white, 15.sp, FontWeight.Medium), maxLines = 1)
                    Text(now.artist.ifEmpty { "Bấm để chọn nhạc" }, style = TextStyle(soft, 13.sp), maxLines = 1)
                }
                if (!panel) {
                    PlayPause(now.playing, 28.dp, white)
                    Command(R.drawable.ic_next, "Bài sau", WidgetCommand.NEXT)
                }
            }
            if (panel) Row(GlanceModifier.fillMaxWidth().padding(top = 6.dp), Alignment.CenterHorizontally, Alignment.CenterVertically) {
                val slot = GlanceModifier.defaultWeight()
                Box(slot, Alignment.Center) { Command(if (favorite) R.drawable.ic_full else R.drawable.ic_heart, if (favorite) "Bỏ yêu thích" else "Yêu thích", WidgetCommand.FAVORITE, if (favorite) accent else white) }
                Box(slot, Alignment.Center) { Command(R.drawable.ic_prev, "Bài trước", WidgetCommand.PREVIOUS) }
                Box(slot, Alignment.Center) {
                    Box(GlanceModifier.size(48.dp).cornerRadius(24.dp).background(accent), Alignment.Center) { PlayPause(now.playing, 28.dp, ColorProvider(InkOnAccent)) }
                }
                Box(slot, Alignment.Center) { Command(R.drawable.ic_next, "Bài sau", WidgetCommand.NEXT) }
                Box(slot, Alignment.Center) { Command(R.drawable.ic_shuffle, if (now.shuffle) "Tắt trộn bài" else "Trộn bài", WidgetCommand.SHUFFLE, if (now.shuffle) accent else white) }
            }
        }
    }
}

@Composable
private fun PlayPause(playing: Boolean, icon: Dp, color: ColorProvider) =
    Command(if (playing) R.drawable.ic_pause else R.drawable.ic_play, if (playing) "Tạm dừng" else "Phát", WidgetCommand.PLAY_PAUSE, color, icon)

@Composable
private fun Command(icon: Int, label: String, command: WidgetCommand, color: ColorProvider = white, size: Dp = 24.dp) {
    Box(GlanceModifier.size(48.dp).clickable(actionRunCallback<WidgetAction>(actionParametersOf(commandKey to command.name))), Alignment.Center) {
        Image(ImageProvider(icon), label, GlanceModifier.size(size), colorFilter = ColorFilter.tint(color))
    }
}

private enum class WidgetCommand { PLAY_PAUSE, NEXT, PREVIOUS, SHUFFLE, FAVORITE }

private val commandKey = ActionParameters.Key<String>("command")

@androidx.annotation.OptIn(UnstableApi::class)
class WidgetAction : ActionCallback {
    override suspend fun onAction(context: Context, glanceId: GlanceId, parameters: ActionParameters) = withContext(Dispatchers.Main) {
        val command = WidgetCommand.valueOf(parameters[commandKey] ?: return@withContext)
        if (command == WidgetCommand.FAVORITE) {
            Store.now.value.path?.let(Store::toggleFavorite)
            return@withContext
        }
        val controller = runCatching { connectController(context) }.getOrElse {
            Log.w("MusicWidget", "Không nối được dịch vụ phát", it)
            return@withContext
        }
        when (command) {
            WidgetCommand.PLAY_PAUSE -> Util.handlePlayPauseButtonAction(controller)
            WidgetCommand.NEXT -> { controller.seekToNext(); Util.handlePlayButtonAction(controller) }
            WidgetCommand.PREVIOUS -> { controller.seekToPrevious(); Util.handlePlayButtonAction(controller) }
            else -> controller.shuffleModeEnabled = !controller.shuffleModeEnabled
        }
        // Dịch vụ chỉ tự sống sau khi đã vào foreground, nên giữ kết nối tới lúc đó.
        if (controller.playWhenReady) withTimeoutOrNull(4_000) { while (!controller.isPlaying) delay(50) }
        delay(700)
        controller.release()
    }
}
