package com.example.sociomusic.ui

import android.content.ClipData
import android.content.Context
import android.content.Intent
import android.graphics.*
import android.text.Layout
import android.text.StaticLayout
import android.text.TextPaint
import androidx.core.content.FileProvider
import coil3.SingletonImageLoader
import coil3.request.ImageRequest
import coil3.request.SuccessResult
import coil3.request.allowHardware
import coil3.toBitmap
import com.example.sociomusic.data.Track
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

suspend fun shareQuote(context: Context, track: Track, lines: List<String>) {
    val file = withContext(Dispatchers.IO) {
        val bitmap = Bitmap.createBitmap(1080, 1350, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)
        val art = track.artworkUrl?.let { url ->
            val request = ImageRequest.Builder(context).data(url).size(720).allowHardware(false).build()
            (SingletonImageLoader.get(context).execute(request) as? SuccessResult)?.image?.toBitmap()
        }
        canvas.drawColor(Color.rgb(28, 18, 44))
        if (art != null) {
            // увеличенная размытая обложка фоном
            val small = Bitmap.createScaledBitmap(art, 24, 24, true)
            canvas.drawBitmap(small, null, Rect(-135, 0, 1215, 1350), Paint(Paint.FILTER_BITMAP_FLAG))
            canvas.drawColor(Color.argb(150, 0, 0, 0))
            val side = minOf(art.width, art.height)
            val crop = Rect((art.width - side) / 2, (art.height - side) / 2, (art.width + side) / 2, (art.height + side) / 2)
            canvas.drawBitmap(art, crop, Rect(72, 72, 492, 492), Paint(Paint.FILTER_BITMAP_FLAG))
        }
        val paint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.WHITE; typeface = Typeface.DEFAULT_BOLD; textSize = 60f }
        val text = lines.joinToString("\n")
        fun layout() = StaticLayout.Builder.obtain(text, 0, text.length, paint, 936).setAlignment(Layout.Alignment.ALIGN_NORMAL).setLineSpacing(10f, 1f).build()
        var block = layout()
        while (block.height > 620 && paint.textSize > 24f) { paint.textSize -= 4f; block = layout() }
        canvas.save(); canvas.translate(72f, 550f); block.draw(canvas); canvas.restore()
        fun label(value: String, y: Float, size: Float, alpha: Int) {
            paint.textSize = size; paint.alpha = alpha
            canvas.drawText(if (value.length > 40) value.take(39) + "…" else value, 72f, y, paint)
        }
        label(track.artist, 1225f, 40f, 255)
        label(track.title, 1275f, 32f, 180)
        paint.textAlign = Paint.Align.RIGHT; paint.textSize = 28f; paint.alpha = 130
        canvas.drawText("SocioMusic", 1008f, 1320f, paint)
        val dir = java.io.File(context.cacheDir, "shared").apply { mkdirs() }
        java.io.File(dir, "socio-quote.png").also { f -> f.outputStream().use { bitmap.compress(Bitmap.CompressFormat.PNG, 100, it) } }
    }
    val uri = FileProvider.getUriForFile(context, context.packageName + ".fileprovider", file)
    val send = Intent(Intent.ACTION_SEND).setType("image/png").putExtra(Intent.EXTRA_STREAM, uri).addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
    send.clipData = ClipData.newRawUri("quote", uri)
    context.startActivity(Intent.createChooser(send, "Поделиться строчкой"))
}
