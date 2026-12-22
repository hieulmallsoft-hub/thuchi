package com.sothuchi.app.data

import android.content.Context
import android.graphics.Bitmap
import android.net.Uri
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import java.io.File

/**
 * The page behind the app: nothing (the plain cream or dark page), one of a few soft colour washes, or the person's
 * own photo. Kept in its own preferences file, away from the money data and the synced settings.
 */
object Wallpaper {
    /** "none", "preset:<n>" or "photo". */
    var kind by mutableStateOf("none")
        private set

    /** How much of the page colour is laid over a photo so text stays readable, 0.15 to 0.9. */
    var cover by mutableFloatStateOf(0.55f)
        private set

    /** Goes up when the photo changes, so it is read again. */
    var version by mutableIntStateOf(0)
        private set

    val active: Boolean get() = kind != "none"

    private var loaded = false

    private fun prefs(context: Context) = context.applicationContext.getSharedPreferences("look", Context.MODE_PRIVATE)

    fun file(context: Context) = File(context.filesDir, "wallpaper.jpg")

    /** Reads what was chosen last time (call before the first screen is drawn). */
    fun load(context: Context) {
        if (loaded) return
        loaded = true
        val p = prefs(context)
        kind = p.getString("kind", "none").orEmpty().let { if (it == "photo" && !file(context).exists()) "none" else it }
        cover = p.getFloat("cover", 0.55f).coerceIn(0.15f, 0.9f)
    }

    fun usePreset(context: Context, n: Int) = set(context, "preset:$n")

    fun clear(context: Context) = set(context, "none")

    /** Keeps [uri] (a picture from the gallery or the camera) as the page, scaled to at most 1600 px on its longest side. */
    fun usePhoto(context: Context, uri: Uri): Boolean {
        val bmp = PhotoStore.decodeForWallpaper(context, uri) ?: return false
        file(context).outputStream().use { bmp.compress(Bitmap.CompressFormat.JPEG, 85, it) }
        version++
        set(context, "photo")
        return true
    }

    fun setCover(context: Context, value: Float) {
        cover = value.coerceIn(0.15f, 0.9f)
        prefs(context).edit().putFloat("cover", cover).apply()
    }

    private fun set(context: Context, value: String) {
        kind = value
        prefs(context).edit().putString("kind", value).apply()
        if (value != "photo") file(context).delete()
    }
}
