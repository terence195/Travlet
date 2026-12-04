package com.terence.travlet.data

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Matrix
import java.io.File

/** Saves a small copy of each scanned photo, so expenses can show what was scanned. */
object PhotoStore {

    /** Rotates the photo upright, shrinks it to at most 1024 px and saves it. Returns the file path. */
    fun save(context: Context, photo: Bitmap, rotationDegrees: Int): String {
        val scale = minOf(1f, 1024f / maxOf(photo.width, photo.height))
        val matrix = Matrix().apply {
            postScale(scale, scale)
            postRotate(rotationDegrees.toFloat())
        }
        val upright = Bitmap.createBitmap(photo, 0, 0, photo.width, photo.height, matrix, true)
        val dir = File(context.filesDir, "photos").apply { mkdirs() }
        val file = File(dir, "scan_${System.currentTimeMillis()}.jpg")
        file.outputStream().use { upright.compress(Bitmap.CompressFormat.JPEG, 80, it) }
        return file.absolutePath
    }

    /** Loads a small thumbnail (about [sizePx] wide) for lists. */
    fun thumbnail(path: String, sizePx: Int): Bitmap? {
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeFile(path, bounds)
        if (bounds.outWidth <= 0) return null
        var sample = 1
        while (bounds.outWidth / (sample * 2) >= sizePx) sample *= 2
        return BitmapFactory.decodeFile(path, BitmapFactory.Options().apply { inSampleSize = sample })
    }

    fun delete(path: String?) {
        if (path != null) File(path).delete()
    }
}
