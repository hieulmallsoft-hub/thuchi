package com.sothuchi.app.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Slider
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.sothuchi.app.data.Wallpaper
import com.sothuchi.app.ui.theme.LocalDark
import com.sothuchi.app.ui.components.WallpaperPresets
import com.sothuchi.app.ui.components.presetBrush
import com.sothuchi.app.ui.components.rememberPhotoPicker
import com.sothuchi.app.ui.tr

/** Choosing the page behind the app: a colour wash, a photo from the gallery or camera, or nothing. Changes show straight away. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun WallpaperSheet(onDismiss: () -> Unit) {
    val context = LocalContext.current
    val dark = LocalDark.current
    val picker = rememberPhotoPicker { uri -> Wallpaper.usePhoto(context, uri) }
    ModalBottomSheet(onDismissRequest = onDismiss, sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true), containerColor = MaterialTheme.colorScheme.surface) {
        Column(
            Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).navigationBarsPadding().padding(horizontal = 20.dp).padding(bottom = 20.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            Text(tr("Wallpaper", "Ảnh nền"), style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)

            Text(tr("Your own photo", "Ảnh của bạn"), style = MaterialTheme.typography.labelLarge)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedButton(onClick = picker.gallery) { Text(tr("Pick photo", "Chọn ảnh")) }
                OutlinedButton(onClick = picker.camera) { Text(tr("Take photo", "Chụp ảnh")) }
            }
            if (Wallpaper.kind == "photo") {
                Text(tr("Photo cover (higher = easier to read)", "Độ phủ lên ảnh (cao hơn = chữ dễ đọc hơn)"), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Slider(value = Wallpaper.cover, onValueChange = { Wallpaper.setCover(context, it) }, valueRange = 0.15f..0.9f)
            }

            Text(tr("Soft colours", "Màu nền nhẹ"), style = MaterialTheme.typography.labelLarge)
            // Scrolls sideways, so every colour stays reachable on a narrow phone.
            Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                // "None": the plain page.
                Swatch(selected = Wallpaper.kind == "none", Modifier.background(MaterialTheme.colorScheme.surfaceVariant)) { Wallpaper.clear(context) }
                WallpaperPresets.indices.forEach { n ->
                    Swatch(selected = Wallpaper.kind == "preset:$n", Modifier.background(presetBrush(n, dark))) { Wallpaper.usePreset(context, n) }
                }
            }
            Text(
                tr("The first square is the plain page. Cards and amounts keep their own colours on any wallpaper.", "Ô đầu tiên là nền mặc định. Thẻ và số tiền vẫn giữ màu riêng trên mọi ảnh nền."),
                style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            if (Wallpaper.active) TextButton(onClick = { Wallpaper.clear(context) }) { Text(tr("Back to the plain page", "Về nền mặc định"), color = MaterialTheme.colorScheme.error) }
            Spacer(Modifier.height(4.dp))
        }
    }
}

@Composable
private fun Swatch(selected: Boolean, look: Modifier, onClick: () -> Unit) {
    Box(
        Modifier.size(width = 48.dp, height = 64.dp).clip(RoundedCornerShape(14.dp)).then(look)
            .border(if (selected) 3.dp else 1.dp, if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(14.dp))
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center,
    ) { if (selected) Text("✓", color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.Bold) }
}
