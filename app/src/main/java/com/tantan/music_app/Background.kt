package com.tantan.music_app

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Color
import android.graphics.ImageDecoder
import android.graphics.Rect
import android.net.Uri
import android.view.WindowManager
import androidx.core.graphics.scale
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.IOException
import kotlin.math.max
import kotlin.math.roundToInt

object Background {
    fun file(context: Context) = File(context.filesDir, "background.jpg")

    /** Chép ảnh vào app ở cỡ màn hình và tự chọn độ tối cho đọc được chữ. */
    suspend fun import(context: Context, uri: Uri) = withContext(Dispatchers.IO) {
        val screen = context.getSystemService(WindowManager::class.java).maximumWindowMetrics.bounds
        val bitmap = ImageDecoder.decodeBitmap(ImageDecoder.createSource(context.contentResolver, uri)) { decoder, info, _ ->
            val fit = max(screen.width() / info.size.width.toFloat(), screen.height() / info.size.height.toFloat()).coerceAtMost(1f)
            val width = (info.size.width * fit).roundToInt().coerceAtLeast(1)
            val height = (info.size.height * fit).roundToInt().coerceAtLeast(1)
            decoder.setTargetSize(width, height)
            // Ảnh panorama: không cắt phần thừa thì bitmap vượt mức Canvas cho vẽ, app sập.
            val cropWidth = width.coerceAtMost(screen.width())
            val cropHeight = height.coerceAtMost(screen.height())
            decoder.crop = Rect((width - cropWidth) / 2, (height - cropHeight) / 2, (width + cropWidth) / 2, (height + cropHeight) / 2)
            decoder.allocator = ImageDecoder.ALLOCATOR_SOFTWARE
        }
        val temp = File(context.filesDir, "background.tmp")
        val written = temp.outputStream().use { bitmap.compress(Bitmap.CompressFormat.JPEG, 92, it) }
        if (!written || !temp.renameTo(file(context))) throw IOException("Không lưu được ảnh nền")
        val tiny = bitmap.scale(16, 32)
        val lumas = (0 until 16 * 32).map { i ->
            val c = tiny.getPixel(i % 16, i / 16)
            (0.2126 * Color.red(c) + 0.7152 * Color.green(c) + 0.0722 * Color.blue(c)).roundToInt()
        }
        val dim = autoDim(lumas)
        withContext(Dispatchers.Main) { Store.update { it.copy(bg = BgMode.OWN, bgVersion = it.bgVersion + 1, dim = dim) } }
    }

    /** Ảnh quá lớn (bản 1.1 lưu panorama không cắt) coi như chưa có, vẽ ra là sập. [sample]: thu nhỏ bấy nhiêu lần. */
    fun decodeOwn(context: Context, sample: Int = 1): Bitmap? = file(context).takeIf { it.exists() }
        ?.let { BitmapFactory.decodeFile(it.path, BitmapFactory.Options().apply { inSampleSize = sample }) }
        ?.takeIf { it.byteCount < 90_000_000 }

    /** Nền cho widget: ảnh bìa của bài, không có thì theo nền trong Cài đặt. null = nền màu trơn. */
    fun widgetBitmap(context: Context, trackUri: String, settings: Settings): Bitmap? {
        val source = loadArt(context, trackUri, WIDGET_WIDTH)
            ?: (if (settings.bg == BgMode.OWN) decodeOwn(context, sample = 2) else null)
            ?: return null
        val height = (source.width / 2).coerceAtMost(source.height)
        return soften(Bitmap.createBitmap(source, 0, (source.height - height) / 2, source.width, height), settings.blur)
    }

    /** Widget không có Modifier.blur: thu nhỏ rồi phóng to từng nấc 2 lần, mờ gần bằng [blur] dp trên màn hình app. */
    private fun soften(band: Bitmap, blur: Int): Bitmap {
        if (blur == 0) return band
        val small = WIDGET_DP / (1 + blur)
        var image = band
        while (image.width > small) (image.width / 2).coerceAtLeast(small).let { image = image.scale(it, (it / 2).coerceAtLeast(1)) }
        while (image.width < WIDGET_DP) (image.width * 2).coerceAtMost(WIDGET_DP).let { image = image.scale(it, it / 2) }
        return image
    }

    private const val WIDGET_WIDTH = 720
    private const val WIDGET_DP = 360
}
