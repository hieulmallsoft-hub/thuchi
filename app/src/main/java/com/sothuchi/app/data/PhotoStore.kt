package com.sothuchi.app.data

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Matrix
import android.net.Uri
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import java.io.File
import kotlin.math.max
import kotlin.math.min

/**
 * Photos kept on the phone, outside the database: a picture for a category (its icon is then "img:<file>") and the
 * photo of a bill, named after the entry's creation time. Nothing here changes any entry or amount, and the
 * photos are not part of the cloud sync or the backup file.
 */
object PhotoStore {
    const val ICON_PREFIX = "img:"

    /** Goes up whenever a photo is added or removed, so screens showing photos know to look again. */
    var version by mutableIntStateOf(0)
        private set

    /** The entries (by creation time) that have a bill photo, for the paperclip in lists. */
    var keys by mutableStateOf<Set<Long>>(emptySet())
        private set

    private fun dir(context: Context, sub: String) = File(context.filesDir, sub).apply { mkdirs() }

    fun isImageIcon(icon: String) = icon.startsWith(ICON_PREFIX)

    fun iconFile(context: Context, icon: String) = File(dir(context, "icons"), icon.removePrefix(ICON_PREFIX))

    fun receiptFile(context: Context, key: Long) = File(dir(context, "receipts"), "r_$key.jpg")

    /** The entries (by creation time) that have a bill photo. */
    fun receiptKeys(context: Context): Set<Long> =
        dir(context, "receipts").listFiles().orEmpty().mapNotNull { it.name.removePrefix("r_").removeSuffix(".jpg").toLongOrNull() }.toSet()

    /** A square picture, centre-cropped, for a category. Returns the icon text to store, or null if the picture can't be read. */
    fun saveIcon(context: Context, uri: Uri): String? {
        val bmp = decode(context, uri, 384) ?: return null
        val side = min(bmp.width, bmp.height)
        val square = Bitmap.createBitmap(bmp, (bmp.width - side) / 2, (bmp.height - side) / 2, side, side)
        val small = Bitmap.createScaledBitmap(square, 192, 192, true)
        val name = "c_${System.currentTimeMillis()}.jpg"
        File(dir(context, "icons"), name).outputStream().use { small.compress(Bitmap.CompressFormat.JPEG, 88, it) }
        return ICON_PREFIX + name
    }

    /** Keeps a bill photo (longest side 1600 px) for the entry made at [key]. */
    fun saveReceipt(context: Context, key: Long, uri: Uri): Boolean {
        val bmp = decode(context, uri, 1600) ?: return false
        receiptFile(context, key).outputStream().use { bmp.compress(Bitmap.CompressFormat.JPEG, 82, it) }
        keys = keys + key
        version++
        return true
    }

    fun deleteReceipt(context: Context, key: Long) {
        receiptFile(context, key).delete()
        keys = keys - key
        version++
    }

    /** Removes bill photos whose entry is gone (run once at start, never while an entry is being made). */
    fun prune(context: Context, keep: Set<Long>) {
        receiptKeys(context).filter { it !in keep }.forEach { receiptFile(context, it).delete() }
        keys = receiptKeys(context)
        version++
    }

    fun load(file: File, maxSide: Int): Bitmap? = runCatching {
        if (!file.exists()) return null
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeFile(file.path, bounds)
        BitmapFactory.decodeFile(file.path, BitmapFactory.Options().apply { inSampleSize = sample(bounds.outWidth, bounds.outHeight, maxSide) })
    }.getOrNull()

    private fun sample(w: Int, h: Int, maxSide: Int): Int {
        var s = 1
        while (max(w, h) / (s * 2) >= maxSide) s *= 2
        return s
    }

    /** A picture for the page behind the app: upright, longest side at most 1600 px. */
    fun decodeForWallpaper(context: Context, uri: Uri): Bitmap? = decode(context, uri, 1600)

    /** Reads a picture from a content uri, scaled down to at most [maxSide] and turned upright by its EXIF tag. */
    private fun decode(context: Context, uri: Uri, maxSide: Int): Bitmap? = runCatching {
        val resolver = context.contentResolver
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        resolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, bounds) }
        val raw = resolver.openInputStream(uri)?.use {
            BitmapFactory.decodeStream(it, null, BitmapFactory.Options().apply { inSampleSize = sample(bounds.outWidth, bounds.outHeight, maxSide) })
        } ?: return null
        val turn = resolver.openInputStream(uri)?.use {
            when (android.media.ExifInterface(it).getAttributeInt(android.media.ExifInterface.TAG_ORIENTATION, 1)) {
                6 -> 90f; 3 -> 180f; 8 -> 270f; else -> 0f
            }
        } ?: 0f
        var out = raw
        if (turn != 0f) out = Bitmap.createBitmap(raw, 0, 0, raw.width, raw.height, Matrix().apply { postRotate(turn) }, true)
        val longest = max(out.width, out.height)
        if (longest > maxSide) out = Bitmap.createScaledBitmap(out, out.width * maxSide / longest, out.height * maxSide / longest, true)
        out
    }.getOrNull()
}
