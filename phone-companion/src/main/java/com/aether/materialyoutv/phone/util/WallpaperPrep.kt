package com.aether.materialyoutv.phone.util

import android.content.Context
import android.graphics.Bitmap
import android.graphics.ImageDecoder
import android.net.Uri
import java.io.ByteArrayOutputStream
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

object WallpaperPrep {
    /**
     * Decodes the picked photo (ImageDecoder applies EXIF rotation), shrinks it so the long edge
     * is at most [maxEdge] px and returns JPEG bytes. Keeps uploads small for the TV's weak Wi-Fi/RAM.
     */
    fun toJpeg(context: Context, uri: Uri, maxEdge: Int = 1920, quality: Int = 88): ByteArray {
        val source = ImageDecoder.createSource(context.contentResolver, uri)
        val bitmap = ImageDecoder.decodeBitmap(source) { decoder, info, _ ->
            val w = info.size.width
            val h = info.size.height
            val scale = min(1f, maxEdge.toFloat() / max(w, h))
            decoder.setTargetSize(max(1, (w * scale).roundToInt()), max(1, (h * scale).roundToInt()))
            decoder.allocator = ImageDecoder.ALLOCATOR_SOFTWARE
        }
        return ByteArrayOutputStream().use { out ->
            bitmap.compress(Bitmap.CompressFormat.JPEG, quality, out)
            bitmap.recycle()
            out.toByteArray()
        }
    }
}
