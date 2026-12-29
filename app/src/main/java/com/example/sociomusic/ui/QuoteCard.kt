package com.example.sociomusic.ui

import android.content.ClipData
import android.content.Context
import android.content.Intent
import android.graphics.*
import android.text.StaticLayout
import android.text.TextPaint
import android.text.TextUtils
import androidx.core.content.FileProvider
import androidx.palette.graphics.Palette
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
        var art: Bitmap? = null
        val url = track.artworkUrl
        for (candidate in listOfNotNull(url, url?.replace("maxresdefault", "hqdefault")).distinct()) {
            val request = ImageRequest.Builder(context).data(candidate).size(1280).allowHardware(false).build()
            art = (SingletonImageLoader.get(context).execute(request) as? SuccessResult)?.image?.toBitmap() ?: continue
            // у hqdefault чёрные поля сверху и снизу
            if ("hqdefault" in candidate) art?.let { art = Bitmap.createBitmap(it, 0, it.height / 8, it.width, it.height * 3 / 4) }
            break
        }
        val swatches = art?.let { Palette.from(it).generate().swatches.sortedByDescending { s -> s.population }.map { s -> s.rgb } }.orEmpty()
        val colors = (swatches + listOf(0xFF6D3BBF.toInt(), 0xFF1F6F8B.toInt(), 0xFFA8326E.toInt())).take(3)

        val paint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.WHITE; typeface = Typeface.DEFAULT_BOLD; textSize = 58f }
        val text = lines.joinToString("\n")
        val quote = StaticLayout.Builder.obtain(text, 0, text.length, paint, 888).setLineSpacing(12f, 1f).build()
        val height = 96 + 200 + 48 + quote.height + 48 + 40 + 96
        val bitmap = Bitmap.createBitmap(1080, height, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)

        canvas.drawColor(colors[0])
        val glow = Paint(Paint.DITHER_FLAG)
        val centers = listOf(0f to 0f, 1080f to height * .35f, 200f to height.toFloat())
        colors.forEachIndexed { i, c ->
            val (x, y) = centers[i]
            glow.shader = RadialGradient(x, y, maxOf(1080, height) * .85f, c, c and 0x00FFFFFF, Shader.TileMode.CLAMP)
            canvas.drawRect(0f, 0f, 1080f, height.toFloat(), glow)
        }
        canvas.drawColor(Color.argb(115, 0, 0, 0)) // затемнение 0.45

        val frame = RectF(40f, 40f, 1040f, height - 40f)
        val glass = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.argb(26, 255, 255, 255) }
        canvas.drawRoundRect(frame, 48f, 48f, glass)
        glass.style = Paint.Style.STROKE; glass.strokeWidth = 2f; glass.color = Color.argb(80, 255, 255, 255)
        canvas.drawRoundRect(frame, 48f, 48f, glass)

        art?.let {
            val side = minOf(it.width, it.height)
            val crop = Rect((it.width - side) / 2, (it.height - side) / 2, (it.width + side) / 2, (it.height + side) / 2)
            val place = RectF(96f, 96f, 296f, 296f)
            canvas.save()
            canvas.clipPath(Path().apply { addRoundRect(place, 28f, 28f, Path.Direction.CW) })
            canvas.drawBitmap(it, crop, place, Paint(Paint.FILTER_BITMAP_FLAG))
            canvas.restore()
        }
        fun label(value: String, x: Float, y: Float, size: Float, alpha: Int) {
            val p = TextPaint(paint).apply { textSize = size; this.alpha = alpha }
            canvas.drawText(TextUtils.ellipsize(value, p, 984f - x, TextUtils.TruncateAt.END).toString(), x, y, p)
        }
        label(track.title, 328f, 188f, 44f, 255)
        label(track.artist, 328f, 246f, 36f, 180)
        canvas.save(); canvas.translate(96f, 344f); quote.draw(canvas); canvas.restore()
        label("SocioMusic", 96f, height - 96f, 32f, 160)

        val dir = java.io.File(context.cacheDir, "shared").apply { mkdirs() }
        java.io.File(dir, "socio-quote.png").also { f -> f.outputStream().use { bitmap.compress(Bitmap.CompressFormat.PNG, 100, it) } }
    }
    val uri = FileProvider.getUriForFile(context, context.packageName + ".fileprovider", file)
    val send = Intent(Intent.ACTION_SEND).setType("image/png").putExtra(Intent.EXTRA_STREAM, uri).addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
    send.clipData = ClipData.newRawUri("quote", uri)
    context.startActivity(Intent.createChooser(send, "Поделиться строчкой"))
}
