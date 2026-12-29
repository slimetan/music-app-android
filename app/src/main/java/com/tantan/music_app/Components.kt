package com.tantan.music_app

import android.content.Context
import android.graphics.Bitmap
import android.util.LruCache
import android.util.Size
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Slider
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.core.net.toUri
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

val Accent = Color(0xFFFFC400)
val InkOnAccent = Color(0xFF231B40)
val NightColor = Color(0xFF1B1533)
val Soft = Color(0xFFDDD7EC)
val Glass = Color(0x33FFFFFF)

@Composable
fun IconAction(icon: Int, label: String, modifier: Modifier = Modifier, tint: Color = Color.White, onClick: () -> Unit) {
    IconButton(onClick, modifier.size(48.dp)) { Icon(painterResource(icon), label, Modifier.size(26.dp), tint) }
}

/** Ảnh bìa trong tệp nhạc, null nếu không có. Đọc đĩa: gọi ngoài luồng chính. */
fun loadArt(context: Context, uri: String, px: Int): Bitmap? =
    if (uri.isEmpty()) null else runCatching { context.contentResolver.loadThumbnail(uri.toUri(), Size(px, px), null) }.getOrNull()

private object ArtCache {
    private val none = Bitmap.createBitmap(1, 1, Bitmap.Config.ALPHA_8)
    private val cache = object : LruCache<String, Bitmap>(32 * 1024 * 1024) {
        override fun sizeOf(key: String, value: Bitmap) = value.allocationByteCount
    }

    fun peek(uri: String, px: Int): ImageBitmap? = cache.get("$px$uri")?.takeIf { it !== none }?.asImageBitmap()

    suspend fun load(context: Context, uri: String, px: Int): ImageBitmap? = withContext(Dispatchers.IO) {
        val key = "$px$uri"
        if (cache.get(key) == null) {
            cache.put(key, loadArt(context, uri, px) ?: none)
        }
        peek(uri, px)
    }
}

/** Ảnh bìa trong tệp nhạc, không có thì là nốt nhạc trên nền kính. */
@Composable
fun Art(uri: String?, px: Int, corner: Dp, noteFraction: Float, modifier: Modifier) {
    val context = LocalContext.current
    val image by produceState(uri?.let { ArtCache.peek(it, px) }, uri) { value = uri?.let { ArtCache.load(context, it, px) } }
    Box(modifier.clip(RoundedCornerShape(corner)).background(Glass), Alignment.Center) {
        when (val art = image) {
            null -> Icon(painterResource(R.drawable.ic_note), null, Modifier.fillMaxSize(noteFraction), Color(0xC0FFFFFF))
            else -> Image(art, null, Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
        }
    }
}

@Composable
fun AppBackground(settings: Settings) {
    val context = LocalContext.current
    Box(Modifier.fillMaxSize().background(Color.Black)) {
        val fill = Modifier.fillMaxSize().blur(settings.blur.dp)
        when (settings.bg) {
            BgMode.NONE -> return@Box
            BgMode.OWN -> {
                val own by produceState<ImageBitmap?>(null, settings.bgVersion) {
                    value = withContext(Dispatchers.IO) { Background.decodeOwn(context)?.asImageBitmap() }
                }
                own?.let { Image(it, null, fill, contentScale = ContentScale.Crop) }
            }
        }
        Box(Modifier.fillMaxSize().background(Color.Black.copy(alpha = settings.dim / 100f)))
    }
}

@Composable
fun glassFieldColors() = TextFieldDefaults.colors(
    focusedContainerColor = Glass, unfocusedContainerColor = Glass, focusedIndicatorColor = Color.Transparent, unfocusedIndicatorColor = Color.Transparent,
    cursorColor = Accent, focusedPlaceholderColor = Soft, unfocusedPlaceholderColor = Soft,
)

/** Thanh trượt mảnh như ảnh mẫu; thanh mặc định của Material 3 quá dày. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ThinSlider(value: Float, range: ClosedFloatingPointRange<Float>, label: String, modifier: Modifier = Modifier, onDone: () -> Unit = {}, onChange: (Float) -> Unit) {
    Slider(
        value = value.coerceIn(range),
        onValueChange = onChange,
        onValueChangeFinished = onDone,
        valueRange = range,
        modifier = modifier.semantics { contentDescription = label },
        thumb = { Box(Modifier.size(16.dp).background(Color.White, CircleShape)) },
        track = { state ->
            val span = state.valueRange.endInclusive - state.valueRange.start
            Box(Modifier.fillMaxWidth().height(3.dp).background(Color(0x4DFFFFFF), CircleShape)) {
                Box(Modifier.fillMaxHeight().fillMaxWidth(if (span > 0) (state.value - state.valueRange.start) / span else 0f).background(Color.White, CircleShape))
            }
        },
    )
}
