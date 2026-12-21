package com.sothuchi.app.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.Backspace
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.sothuchi.app.ui.tr

/**
 * Number pad for amounts. The bottom left key is "000" for currencies without decimals (đồng amounts are almost
 * always thousands) and the decimal point for the others; it reports "." and is labelled with the reader's own sign.
 */
@Composable
fun Keypad(onKey: (String) -> Unit, modifier: Modifier = Modifier, keyHeight: Dp = 54.dp, decimals: Boolean = false) {
    val point = if (com.sothuchi.app.ui.LocalVi.current) "," else "."
    val haptic = LocalHapticFeedback.current
    val rows = listOf(listOf("1", "2", "3"), listOf("4", "5", "6"), listOf("7", "8", "9"), listOf(if (decimals) "." else "000", "0", "⌫"))
    // Plain keys on the white sheet, like a phone dialer: big light digits, a soft press instead of boxes.
    Column(modifier, verticalArrangement = Arrangement.spacedBy(2.dp)) {
        for (r in rows) Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            for (k in r) Box(
                Modifier.weight(1f).height(keyHeight)
                    .bounceClick(pressedScale = 0.88f, shape = MaterialTheme.shapes.medium) {
                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove); onKey(k)
                    },
                contentAlignment = Alignment.Center,
            ) {
                if (k == "⌫") Icon(Icons.AutoMirrored.Outlined.Backspace, tr("Delete", "Xóa"), Modifier.size(24.dp))
                else Text(if (k == ".") point else k, fontSize = 28.sp, fontWeight = FontWeight.Light, color = MaterialTheme.colorScheme.onSurface)
            }
        }
    }
}
