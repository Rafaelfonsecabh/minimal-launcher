package dev.minimal.launcher

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.ImageDecoder
import android.graphics.Matrix
import android.media.ExifInterface
import android.net.Uri
import android.os.Build
import java.io.File
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

/**
 * Fotos que o usuário adicionou como papel de parede.
 * Cada foto é copiada, já reduzida ao tamanho da tela, para a pasta privada do app.
 */
object CustomWallpapers {
    private const val PREFIX = "foto:"

    private fun dir(c: Context) = File(c.filesDir, "wallpapers").apply { mkdirs() }

    /** Ids das fotos, da mais antiga para a mais nova. */
    fun list(c: Context): List<String> =
        dir(c).listFiles { f -> f.isFile && f.name.endsWith(".jpg") }
            ?.sortedBy { it.name }
            ?.map { PREFIX + it.name }
            ?: emptyList()

    fun isCustom(id: String) = id.startsWith(PREFIX)

    fun fileFor(c: Context, id: String): File? =
        if (isCustom(id)) File(dir(c), id.removePrefix(PREFIX)).takeIf { it.isFile } else null

    fun delete(c: Context, id: String) {
        fileFor(c, id)?.delete()
        if (Prefs.wallpaperId(c) == id) Prefs.setWallpaperId(c, Wallpaper.PRETO.id)
    }

    /** Copia a imagem escolhida. Devolve o id da nova foto, ou null se não deu para ler. Rodar fora da thread principal. */
    fun add(c: Context, uri: Uri): String? = try {
        val dm = c.resources.displayMetrics
        val screenW = min(dm.widthPixels, dm.heightPixels)
        val screenH = max(dm.widthPixels, dm.heightPixels)
        val bitmap = if (Build.VERSION.SDK_INT >= 28) decodeModern(c, uri, screenW, screenH)
        else decodeLegacy(c, uri, screenW, screenH)
        bitmap?.let {
            val file = File(dir(c), "w_${System.currentTimeMillis()}.jpg")
            file.outputStream().use { out -> it.compress(Bitmap.CompressFormat.JPEG, 90, out) }
            PREFIX + file.name
        }
    } catch (_: Exception) {
        null
    } catch (_: OutOfMemoryError) {
        null
    }

    /** Miniatura com pelo menos [width] pixels de largura. */
    fun decodeThumb(file: File, width: Int): Bitmap? {
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeFile(file.path, bounds)
        var sample = 1
        while (bounds.outWidth / (sample * 2) >= width) sample *= 2
        return BitmapFactory.decodeFile(file.path, BitmapFactory.Options().apply { inSampleSize = sample })
    }

    /** Escala para cobrir a tela inteira sem aumentar a imagem. */
    private fun coverScale(w: Int, h: Int, screenW: Int, screenH: Int) =
        max(screenW / w.toFloat(), screenH / h.toFloat()).coerceAtMost(1f)

    @android.annotation.TargetApi(28) // chamada só a partir do Android 9 (ver add)
    private fun decodeModern(c: Context, uri: Uri, screenW: Int, screenH: Int): Bitmap {
        val source = ImageDecoder.createSource(c.contentResolver, uri)
        // O ImageDecoder já corrige a rotação da foto (EXIF).
        return ImageDecoder.decodeBitmap(source) { decoder, info, _ ->
            val scale = coverScale(info.size.width, info.size.height, screenW, screenH)
            decoder.setTargetSize(
                (info.size.width * scale).roundToInt().coerceAtLeast(1),
                (info.size.height * scale).roundToInt().coerceAtLeast(1),
            )
            decoder.allocator = ImageDecoder.ALLOCATOR_SOFTWARE
        }
    }

    private fun decodeLegacy(c: Context, uri: Uri, screenW: Int, screenH: Int): Bitmap? {
        val cr = c.contentResolver
        val rotation = cr.openInputStream(uri)?.use {
            when (ExifInterface(it).getAttributeInt(ExifInterface.TAG_ORIENTATION, ExifInterface.ORIENTATION_NORMAL)) {
                ExifInterface.ORIENTATION_ROTATE_90 -> 90
                ExifInterface.ORIENTATION_ROTATE_180 -> 180
                ExifInterface.ORIENTATION_ROTATE_270 -> 270
                else -> 0
            }
        } ?: 0
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        cr.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, bounds) }
        if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return null
        val swap = rotation == 90 || rotation == 270
        val w = if (swap) bounds.outHeight else bounds.outWidth
        val h = if (swap) bounds.outWidth else bounds.outHeight

        var sample = 1
        while (w / (sample * 2) >= screenW && h / (sample * 2) >= screenH) sample *= 2
        val decoded = cr.openInputStream(uri)?.use {
            BitmapFactory.decodeStream(it, null, BitmapFactory.Options().apply { inSampleSize = sample })
        } ?: return null

        val rw = if (swap) decoded.height else decoded.width
        val rh = if (swap) decoded.width else decoded.height
        val scale = coverScale(rw, rh, screenW, screenH)
        val matrix = Matrix().apply {
            if (rotation != 0) postRotate(rotation.toFloat())
            postScale(scale, scale)
        }
        return Bitmap.createBitmap(decoded, 0, 0, decoded.width, decoded.height, matrix, true)
    }
}
