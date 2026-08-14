package com.jatamata.jarvis

import android.content.ContentResolver
import android.content.Context
import android.graphics.*
import android.net.Uri
import java.io.File
import java.io.FileOutputStream

/**
 * Utilities for loading, auto-cropping to 1:1 square, resizing, and
 * saving profile avatars as circular-cropped JPEGs.
 */
object AvatarCropUtil {

    private const val OUTPUT_SIZE = 512   // final saved image is 512×512 px
    private const val JPEG_QUALITY = 90

    /**
     * Decode a content URI (gallery pick) → crop to centered 1:1 square →
     * resize to 512×512 → save as JPEG to [destFile].
     * Returns the circular Bitmap for immediate display, or null on error.
     */
    fun processGalleryUri(
        context: Context,
        uri: Uri,
        destFile: File
    ): Bitmap? {
        return try {
            val resolver: ContentResolver = context.contentResolver
            val original: Bitmap = resolver.openInputStream(uri)?.use { stream ->
                BitmapFactory.decodeStream(stream)
            } ?: return null

            val squared = centerCropSquare(original)
            val scaled   = Bitmap.createScaledBitmap(squared, OUTPUT_SIZE, OUTPUT_SIZE, true)
            saveBitmapToFile(scaled, destFile)
            makeCircleBitmap(scaled)
        } catch (e: Exception) {
            e.printStackTrace()
            null
        }
    }

    /**
     * Crop a camera-captured Bitmap → 1:1 → 512×512 → save.
     * Camera thumbnails from `data` extra are tiny; this still crops correctly.
     */
    fun processCameraBitmap(
        bitmap: Bitmap,
        destFile: File
    ): Bitmap? {
        return try {
            val squared = centerCropSquare(bitmap)
            val scaled   = Bitmap.createScaledBitmap(squared, OUTPUT_SIZE, OUTPUT_SIZE, true)
            saveBitmapToFile(scaled, destFile)
            makeCircleBitmap(scaled)
        } catch (e: Exception) {
            e.printStackTrace()
            null
        }
    }

    /**
     * Load a previously saved avatar file and return a circular Bitmap.
     * Returns null if the file doesn't exist or can't be decoded.
     */
    fun loadCircularAvatar(file: File): Bitmap? {
        if (!file.exists()) return null
        return try {
            val bmp = BitmapFactory.decodeFile(file.absolutePath) ?: return null
            makeCircleBitmap(bmp)
        } catch (e: Exception) {
            e.printStackTrace()
            null
        }
    }

    // ── Private helpers ────────────────────────────────────────────────────

    /** Crop bitmap to centered square (the largest possible 1:1 region). */
    private fun centerCropSquare(src: Bitmap): Bitmap {
        val w = src.width
        val h = src.height
        return if (w == h) {
            src
        } else {
            val size = minOf(w, h)
            val x = (w - size) / 2
            val y = (h - size) / 2
            Bitmap.createBitmap(src, x, y, size, size)
        }
    }

    /** Draw bitmap inside a circle, everything outside is transparent. */
    fun makeCircleBitmap(src: Bitmap): Bitmap {
        val size = minOf(src.width, src.height)
        val output = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(output)
        val paint  = Paint(Paint.ANTI_ALIAS_FLAG)

        // Draw circle mask
        canvas.drawCircle(size / 2f, size / 2f, size / 2f, paint)

        // Composite source bitmap inside the circle
        paint.xfermode = PorterDuffXfermode(PorterDuff.Mode.SRC_IN)
        canvas.drawBitmap(src, 0f, 0f, paint)
        paint.xfermode = null

        return output
    }

    /** Save a Bitmap as JPEG to destFile. */
    private fun saveBitmapToFile(bmp: Bitmap, destFile: File) {
        destFile.parentFile?.mkdirs()
        FileOutputStream(destFile).use { out ->
            bmp.compress(Bitmap.CompressFormat.JPEG, JPEG_QUALITY, out)
        }
    }
}
