package com.sothuchi.app.ui.components

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import com.sothuchi.app.data.Wallpaper
import com.sothuchi.app.ui.theme.pageColor

/** The soft colour washes to pick from: top colour, bottom colour (light mode), and the same for dark mode. */
val WallpaperPresets: List<List<Color>> = listOf(
    listOf(Color(0xFFFFE3DA), Color(0xFFFFF5EE), Color(0xFF3A2622), Color(0xFF1E1513)), // peach
    listOf(Color(0xFFDDF3E8), Color(0xFFF4FBF7), Color(0xFF1F3329), Color(0xFF121A16)), // mint
    listOf(Color(0xFFDCEBFA), Color(0xFFF5F9FE), Color(0xFF1E2C3B), Color(0xFF11171D)), // sky
    listOf(Color(0xFFEBDFF7), Color(0xFFFAF6FD), Color(0xFF2D2339), Color(0xFF17121C)), // lilac
    listOf(Color(0xFFFFF0C9), Color(0xFFFFFAEE), Color(0xFF38301B), Color(0xFF1B1710)), // butter
)

fun presetBrush(n: Int, dark: Boolean): Brush {
    val p = WallpaperPresets[n.coerceIn(0, WallpaperPresets.lastIndex)]
    return Brush.verticalGradient(if (dark) listOf(p[2], p[3]) else listOf(p[0], p[1]))
}

/** Drawn behind every screen: the chosen colour wash or photo, with the page colour laid over a photo so text stays readable. */
@Composable
fun WallpaperLayer(dark: Boolean) {
    val kind = Wallpaper.kind
    when {
        kind.startsWith("preset:") -> Box(Modifier.fillMaxSize().background(presetBrush(kind.removePrefix("preset:").toIntOrNull() ?: 0, dark)))
        kind == "photo" -> {
            val context = LocalContext.current
            val photo by rememberPhoto(Wallpaper.file(context), 1600, Wallpaper.version)
            Box(Modifier.fillMaxSize().background(pageColor(dark))) {
                photo?.let { Image(it, null, Modifier.fillMaxSize(), contentScale = ContentScale.Crop) }
                Box(Modifier.fillMaxSize().background(pageColor(dark).copy(alpha = Wallpaper.cover)))
            }
        }
    }
}
