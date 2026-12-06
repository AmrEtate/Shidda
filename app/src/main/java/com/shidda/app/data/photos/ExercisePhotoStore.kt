package com.shidda.app.data.photos

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Matrix
import android.media.ExifInterface
import android.net.Uri
import com.shidda.app.domain.ImageCompression
import java.io.File
import java.io.FileOutputStream
import java.util.UUID

/**
 * Phase 2 + Phase 3 (point 1) — exercise photos live in app-private
 * storage, so they are included in the Phase 8 backup ZIP and never
 * depend on the gallery still holding the original. Only the local
 * path is stored in Room.
 *
 * Compression (Phase 3): every photo is scaled so its longest side is
 * at most 1080px and saved as JPEG at 80% quality — gallery and camera
 * alike. A 4000px camera photo becomes ~1080px and a fraction of the
 * size, which keeps the app and the backup ZIP light.
 */
class ExercisePhotoStore(private val context: Context) {

    private fun photosDir(): File =
        File(context.filesDir, "exercise_photos").apply { mkdirs() }

    /**
     * Copy a gallery Uri into private storage, compressed.
     * Returns the absolute path, or null.
     */
    fun saveFromUri(uri: Uri): String? = runCatching {
        val bytes = context.contentResolver.openInputStream(uri)?.use { it.readBytes() }
            ?: return null
        val bitmap = BitmapFactory.decodeByteArray(bytes, 0, bytes.size) ?: return null
        val file = File(photosDir(), "${UUID.randomUUID()}.jpg")
        writeCompressed(bitmap, file)
        bitmap.recycle()
        file.absolutePath
    }.getOrNull()

    /** A fresh file for a camera capture (used with TakePicture + FileProvider). */
    fun newCameraFile(): File = File(photosDir(), "${UUID.randomUUID()}.jpg")

    /**
     * Compress a camera file in place (max 1080px, JPEG 80%).
     * Call after TakePicture succeeds, before storing the path.
     * Also fixes EXIF rotation so the photo is not sideways.
     */
    fun compressInPlace(file: File): String? = runCatching {
        val bitmap = BitmapFactory.decodeFile(file.absolutePath) ?: return null
        val rotated = applyExifRotation(file, bitmap)
        writeCompressed(rotated, file)
        if (rotated !== bitmap) bitmap.recycle()
        rotated.recycle()
        file.absolutePath
    }.getOrNull()

    private fun writeCompressed(bitmap: Bitmap, file: File) {
        val (w, h) = ImageCompression.scaledSize(bitmap.width, bitmap.height)
        val scaled = if (w != bitmap.width || h != bitmap.height) {
            Bitmap.createScaledBitmap(bitmap, w, h, true)
        } else {
            bitmap
        }
        FileOutputStream(file).use { out ->
            scaled.compress(Bitmap.CompressFormat.JPEG, ImageCompression.JPEG_QUALITY, out)
        }
        if (scaled !== bitmap) scaled.recycle()
    }

    private fun applyExifRotation(file: File, bitmap: Bitmap): Bitmap {
        val orientation = runCatching { ExifInterface(file).getAttributeInt(
            ExifInterface.TAG_ORIENTATION, ExifInterface.ORIENTATION_NORMAL,
        ) }.getOrDefault(ExifInterface.ORIENTATION_NORMAL)
        val degrees = when (orientation) {
            ExifInterface.ORIENTATION_ROTATE_90 -> 90f
            ExifInterface.ORIENTATION_ROTATE_180 -> 180f
            ExifInterface.ORIENTATION_ROTATE_270 -> 270f
            else -> 0f
        }
        if (degrees == 0f) return bitmap
        val matrix = Matrix().apply { postRotate(degrees) }
        return Bitmap.createBitmap(bitmap, 0, 0, bitmap.width, bitmap.height, matrix, true)
    }

    fun deleteIfExists(path: String?) {
        if (path.isNullOrBlank()) return
        runCatching { File(path).takeIf { it.exists() }?.delete() }
    }
}
