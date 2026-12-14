package com.sothuchi.app.ui.screens

import android.app.Activity
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.Backspace
import androidx.compose.material.icons.filled.Fingerprint
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.core.view.WindowCompat
import com.sothuchi.app.data.Pin
import com.sothuchi.app.ui.components.Shaker
import com.sothuchi.app.ui.components.bounceClick
import com.sothuchi.app.ui.components.shake
import com.sothuchi.app.ui.theme.LocalDark
import com.sothuchi.app.ui.tr
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/** Four dots and a number pad. [onComplete] gets the code; returning false shakes and clears. */
@Composable
private fun PinEntry(
    onComplete: (String) -> Boolean,
    color: Color,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    keyHeight: Dp = 56.dp,
    onFingerprint: (() -> Unit)? = null,
) {
    var pin by remember { mutableStateOf("") }
    val shaker = remember { Shaker() }
    val scope = rememberCoroutineScope()
    val haptic = LocalHapticFeedback.current

    Column(modifier, horizontalAlignment = Alignment.CenterHorizontally) {
        Row(Modifier.shake(shaker).padding(vertical = 14.dp), horizontalArrangement = Arrangement.spacedBy(18.dp)) {
            repeat(Pin.LENGTH) { i ->
                val filled = i < pin.length
                val scale by animateFloatAsState(if (filled) 1.25f else 1f, spring(dampingRatio = 0.4f), label = "dot")
                val c by animateColorAsState(if (filled) color else color.copy(alpha = 0.25f), label = "dotColor")
                Box(Modifier.size(14.dp).graphicsLayer { scaleX = scale; scaleY = scale }.clip(CircleShape).background(c))
            }
        }
        val rows = listOf(listOf("1", "2", "3"), listOf("4", "5", "6"), listOf("7", "8", "9"), listOf("fp", "0", "⌫"))
        for (r in rows) Row {
            for (k in r) {
                if (k == "fp" && onFingerprint == null) {
                    Spacer(Modifier.weight(1f))
                    continue
                }
                Box(
                    Modifier.weight(1f).height(keyHeight).bounceClick(enabled = enabled, pressedScale = 0.85f, shape = CircleShape) {
                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        when (k) {
                            "fp" -> onFingerprint?.invoke()
                            "⌫" -> pin = pin.dropLast(1)
                            else -> if (pin.length < Pin.LENGTH) {
                                pin += k
                                if (pin.length == Pin.LENGTH) scope.launch {
                                    delay(120) // let the last dot be seen
                                    if (!onComplete(pin)) shaker.shake()
                                    pin = ""
                                }
                            }
                        }
                    },
                    contentAlignment = Alignment.Center,
                ) {
                    when (k) {
                        "fp" -> Icon(Icons.Default.Fingerprint, tr("Use phone lock", "Dùng khóa của máy"), Modifier.size(32.dp), tint = color)
                        "⌫" -> Icon(Icons.AutoMirrored.Outlined.Backspace, tr("Delete", "Xóa"), Modifier.size(24.dp), tint = color)
                        else -> Text(k, fontSize = 28.sp, fontWeight = FontWeight.Medium, color = color)
                    }
                }
            }
        }
    }
}

/** A dialog shell around [PinEntry]. */
@Composable
private fun PinDialog(title: String, note: String, error: Boolean, onDismiss: () -> Unit, step: Int, onComplete: (String) -> Boolean) {
    Dialog(onDismiss) {
        Surface(shape = MaterialTheme.shapes.extraLarge, color = MaterialTheme.colorScheme.surface) {
            Column(Modifier.verticalScroll(rememberScrollState()).padding(20.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                Text(title, style = MaterialTheme.typography.titleLarge, textAlign = TextAlign.Center)
                Spacer(Modifier.height(6.dp))
                Text(
                    note, style = MaterialTheme.typography.bodySmall, textAlign = TextAlign.Center, minLines = 3, // keeps the keys still between steps
                    color = if (error) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant,
                )
                key(step) { PinEntry(onComplete, MaterialTheme.colorScheme.primary) }
                TextButton(onClick = onDismiss) { Text(tr("Cancel", "Hủy")) }
            }
        }
    }
}

/** Choose a new code by typing it twice. */
@Composable
fun SetPinDialog(onDone: (String) -> Unit, onDismiss: () -> Unit) {
    var first by remember { mutableStateOf<String?>(null) }
    var mismatch by remember { mutableStateOf(false) }
    PinDialog(
        title = if (first == null) tr("Choose a 4-digit PIN", "Đặt mã PIN 4 số") else tr("Type it again", "Nhập lại mã PIN"),
        note = if (mismatch) tr("The two codes didn't match. Start again.", "Hai lần nhập không giống nhau. Hãy đặt lại.")
        else tr("If you forget it and the phone has no screen lock, the only way in is to clear the app's data.", "Nếu quên mã mà máy không đặt khóa màn hình, bạn chỉ vào lại được bằng cách xóa dữ liệu app. Hãy sao lưu trước."),
        error = mismatch,
        onDismiss = onDismiss,
        step = if (first == null) 0 else 1,
    ) { pin ->
        val f = first
        if (f == null) { first = pin; mismatch = false; true }
        else if (f == pin) { onDone(pin); true }
        else { first = null; mismatch = true; false }
    }
}

/** Ask for the current code before something that weakens the lock. */
@Composable
fun CheckPinDialog(stored: String, onOk: () -> Unit, onDismiss: () -> Unit) {
    var wrong by remember { mutableStateOf(false) }
    PinDialog(
        title = tr("Enter your PIN", "Nhập mã PIN"),
        note = if (wrong) tr("Wrong PIN", "Sai mã PIN") else tr("The code you use to open the app", "Mã bạn đang dùng để mở app"),
        error = wrong, onDismiss = onDismiss, step = 0,
    ) { pin -> Pin.matches(pin, stored).also { if (it) onOk() else wrong = true } }
}

/**
 * Covers the app until the code is typed. [onSystem] is the phone's own unlock (fingerprint, face or screen lock),
 * null when the phone has none. After 5 wrong codes there is a 30 second wait.
 */
@Composable
fun PinLockScreen(pinHash: String, onUnlocked: () -> Unit, onSystem: (() -> Unit)?, onForgot: (() -> Unit)?) {
    var wrong by rememberSaveable { mutableIntStateOf(0) }
    var wait by remember { mutableIntStateOf(0) }
    LaunchedEffect(wrong) {
        if (wrong > 0 && wrong % 5 == 0) {
            wait = 30
            while (wait > 0) { delay(1000); wait-- }
        }
    }
    // The app theme can differ from the phone's, so set the bar icons to match the page.
    val view = LocalView.current
    val dark = LocalDark.current
    LaunchedEffect(Unit) {
        val window = (view.context as? Activity)?.window ?: return@LaunchedEffect
        WindowCompat.getInsetsController(window, view).apply { isAppearanceLightStatusBars = !dark; isAppearanceLightNavigationBars = !dark }
    }
    Box(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)) {
        Column(
            Modifier.fillMaxSize().systemBarsPadding().verticalScroll(rememberScrollState()).padding(horizontal = 40.dp, vertical = 16.dp),
            horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center,
        ) {
            Box(Modifier.size(64.dp).clip(CircleShape).background(MaterialTheme.colorScheme.surfaceVariant), contentAlignment = Alignment.Center) {
                Icon(Icons.Default.Lock, null, Modifier.size(32.dp), tint = MaterialTheme.colorScheme.onSurface)
            }
            Spacer(Modifier.height(10.dp))
            Text(tr("Money Note is locked", "Sổ Thu Chi đang khóa"), style = MaterialTheme.typography.titleLarge, color = MaterialTheme.colorScheme.onSurface)
            Text(
                when {
                    wait > 0 -> tr("Too many wrong tries. Wait ", "Sai quá nhiều lần. Đợi ") + "$wait" + tr(" s", " giây")
                    wrong > 0 -> tr("Wrong PIN", "Sai mã PIN")
                    else -> tr("Enter your PIN", "Nhập mã PIN")
                },
                style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            PinEntry(
                { pin -> Pin.matches(pin, pinHash).also { if (it) onUnlocked() else wrong++ } },
                MaterialTheme.colorScheme.onSurface, Modifier.widthIn(max = 320.dp), enabled = wait == 0, keyHeight = 64.dp, onFingerprint = onSystem,
            )
            if (onForgot != null) TextButton(onClick = onForgot) { Text(tr("Forgot PIN?", "Quên mã PIN?"), color = MaterialTheme.colorScheme.onSurface) }
        }
    }
}
