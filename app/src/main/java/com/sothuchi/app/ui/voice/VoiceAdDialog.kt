package com.sothuchi.app.ui.voice

import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import com.sothuchi.app.data.VoiceQuota
import com.sothuchi.app.ui.tr

/** Shown when the account has used its free voice entries: watch one ad for one more. */
@Composable
fun VoiceAdDialog(onWatch: () -> Unit, onLater: () -> Unit) {
    AlertDialog(
        onDismissRequest = onLater,
        title = { Text(tr("Free voice entries used up", "Đã hết lượt voice miễn phí")) },
        text = {
            Text(
                tr(
                    "Each account gets ${VoiceQuota.FREE} free voice entries. Watch a short ad to get one more.",
                    "Mỗi tài khoản có ${VoiceQuota.FREE} lượt voice miễn phí. Xem một quảng cáo ngắn để dùng thêm 1 lần nữa.",
                ),
            )
        },
        confirmButton = { TextButton(onClick = onWatch) { Text(tr("Watch ad", "Xem quảng cáo")) } },
        dismissButton = { TextButton(onClick = onLater) { Text(tr("Later", "Để sau")) } },
    )
}
