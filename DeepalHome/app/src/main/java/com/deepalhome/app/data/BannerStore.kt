package com.deepalhome.app.data

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Matrix
import android.media.ExifInterface
import android.net.Uri
import java.io.File

/**
 * The optional Home-page banner photo. The picture the user picks is copied,
 * shrunk and turned the right way up into the app's private storage, so it
 * stays on this tablet only (it is never part of the app's code or backups).
 */
object BannerStore {
    private const val FILE = "banner.jpg"
    private const val MAX_SIDE = 1920

    private fun file(context: Context) = File(context.filesDir, FILE)

    fun load(context: Context): Bitmap? {
        val f = file(context)
        if (!f.exists()) return null
        return try { BitmapFactory.decodeFile(f.absolutePath) } catch (ignored: Throwable) { null }
    }

    /** Copies the picked image in. Returns the stored bitmap, or null if it could not be read. */
    fun save(context: Context, uri: Uri): Bitmap? {
        val resolver = context.contentResolver
        return try {
            // 1. Read the size only, then pick a sample size so big photos don't use too much memory.
            val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            resolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, bounds) } ?: return null
            if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return null
            var sample = 1
            while (maxOf(bounds.outWidth, bounds.outHeight) / (sample * 2) >= MAX_SIDE) sample *= 2

            // 2. Decode.
            val opts = BitmapFactory.Options().apply { inSampleSize = sample }
            var bmp = resolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, opts) } ?: return null

            // 3. Turn it the right way up (phone photos often store rotation separately).
            val rotation = try {
                resolver.openInputStream(uri)?.use {
                    when (ExifInterface(it).getAttributeInt(ExifInterface.TAG_ORIENTATION, ExifInterface.ORIENTATION_NORMAL)) {
                        ExifInterface.ORIENTATION_ROTATE_90 -> 90f
                        ExifInterface.ORIENTATION_ROTATE_180 -> 180f
                        ExifInterface.ORIENTATION_ROTATE_270 -> 270f
                        else -> 0f
                    }
                } ?: 0f
            } catch (ignored: Exception) { 0f }
            if (rotation != 0f) {
                val m = Matrix().apply { postRotate(rotation) }
                bmp = Bitmap.createBitmap(bmp, 0, 0, bmp.width, bmp.height, m, true)
            }

            // 4. Final size limit, then save as JPEG.
            val longest = maxOf(bmp.width, bmp.height)
            if (longest > MAX_SIDE) {
                val k = MAX_SIDE.toFloat() / longest
                bmp = Bitmap.createScaledBitmap(bmp, (bmp.width * k).toInt(), (bmp.height * k).toInt(), true)
            }
            val tmp = File(context.filesDir, "$FILE.tmp")
            tmp.outputStream().use { bmp.compress(Bitmap.CompressFormat.JPEG, 88, it) }
            if (!tmp.renameTo(file(context))) { tmp.copyTo(file(context), overwrite = true); tmp.delete() }
            bmp
        } catch (ignored: Throwable) {
            null
        }
    }

    fun remove(context: Context) {
        file(context).delete()
    }
}
