package com.sothuchi.app.ui.screens

import android.Manifest
import android.content.ClipData
import android.content.Intent
import android.net.Uri
import android.provider.OpenableColumns
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.ui.graphics.Color
import com.sothuchi.app.data.Pin
import com.sothuchi.app.notify.Reminder
import com.sothuchi.app.ui.theme.*
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.*
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.foundation.background
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.draw.clip
import com.sothuchi.app.ui.components.Caption
import com.sothuchi.app.ui.components.ScreenTitle
import com.sothuchi.app.ui.components.softCard
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.sothuchi.app.cloud.SyncState
import com.sothuchi.app.data.LangPref
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.outlined.Payments
import com.sothuchi.app.data.localCurrency
import com.sothuchi.app.domain.currencySymbol
import com.sothuchi.app.domain.fold
import com.sothuchi.app.domain.moneyLocale
import com.sothuchi.app.ui.LocalVi
import com.sothuchi.app.data.Settings
import com.sothuchi.app.data.ThemePref
import com.sothuchi.app.ui.components.SectionCard
import com.sothuchi.app.ui.tr
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.time.LocalDate

/** Where the privacy policy is published (GitHub Pages of the repository). */
const val PRIVACY_POLICY_URL = "https://hieulmallsoft-hub.github.io/thuchi/privacy-policy.html"

class SettingsActions(
    val update: ((Settings) -> Settings) -> Unit,
    val backupJson: () -> String,
    val csv: () -> String,
    val restore: suspend (String) -> Result<Int>,
    val deleteAll: suspend () -> Unit,
    val openWallets: () -> Unit,
    val openCategories: () -> Unit,
    val openBudgets: () -> Unit,
    val openGifts: () -> Unit,
    val openAccount: () -> Unit,
    /** Opens the form where the person changes ad choices. Null when Google does not require it here. */
    val adChoices: (() -> Unit)? = null,
    /** Opens the privacy policy in the browser. */
    val openPrivacyPolicy: () -> Unit = {},
    /** Renames starter wallets and categories that still have their default names to [lang]. */
    val relabel: (String) -> Unit,
    /** Changes the main currency; with convert=true also rewrites the saved amounts. False when the rates are missing. */
    val switchCurrency: suspend (String?, Boolean, LangPref?) -> Boolean,
    val undoConversion: suspend () -> Unit,
)

/** A currency change waiting for the answer: [from] and [to] are the money before and after; [language] is set with it when the language changed too. */
private data class PendingCurrency(val pick: String?, val from: String, val to: String, val language: LangPref? = null, val busy: Boolean = false, val failed: Boolean = false)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsScreen(settings: Settings, snack: SnackbarHostState, sync: SyncState, actions: SettingsActions) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var langDialog by remember { mutableStateOf(false) }
    var currencyDialog by remember { mutableStateOf(false) }
    val msgConverted = tr("Amounts converted at today's rate", "Đã quy đổi số tiền theo tỷ giá hôm nay")
    val msgUndoConvert = tr("Undo", "Hoàn tác")
    var pendingCurrency by remember { mutableStateOf<PendingCurrency?>(null) }
    var themeDialog by remember { mutableStateOf(false) }
    var wallpaperSheet by remember { mutableStateOf(false) }
    var timeDialog by remember { mutableStateOf(false) }
    var pendingRestore by remember { mutableStateOf<String?>(null) }
    var confirmWipe by remember { mutableStateOf(false) }
    var setPin by remember { mutableStateOf(false) }
    // What to do once the current PIN has been typed; null when not asking.
    var afterPin by remember { mutableStateOf<(() -> Unit)?>(null) }

    val msgSaved = tr("Saved %s", "Đã lưu %s")
    val msgShare = tr("Share", "Chia sẻ")
    val msgFailed = tr("Couldn't save the file", "Không lưu được file")
    val msgBadFile = tr("This file isn't a backup of this app, or it is damaged.", "File này không phải bản sao lưu của app, hoặc đã bị hỏng.")
    val msgRestored = tr("Restored %d entries", "Đã khôi phục %d ghi chép")
    val msgWiped = tr("All data deleted", "Đã xóa toàn bộ dữ liệu")
    val msgNoNotif = tr("Notifications are turned off for this app.", "Thông báo của app đang bị tắt.")
    val msgOpenSettings = tr("Turn on", "Bật lại")
    val msgSentTest = tr("Sent. Pull down the status bar to see it.", "Đã gửi. Vuốt thanh trạng thái xuống để xem.")
    val msgLockOn = tr("App lock is on", "Đã bật khóa ứng dụng")
    val testTitle = tr("Test reminder", "Thử nhắc nhở")
    val testText = tr("Reminders work. Tap to add an entry.", "Nhắc nhở đã hoạt động. Chạm để ghi một khoản.")

    fun notificationsBlocked() = scope.launch {
        if (snack.showSnackbar(msgNoNotif, msgOpenSettings) == SnackbarResult.ActionPerformed) {
            context.startActivity(
                Intent(android.provider.Settings.ACTION_APP_NOTIFICATION_SETTINGS)
                    .putExtra(android.provider.Settings.EXTRA_APP_PACKAGE, context.packageName),
            )
        }
    }

    fun share(uri: Uri, type: String) {
        val send = Intent(Intent.ACTION_SEND).setType(type).putExtra(Intent.EXTRA_STREAM, uri)
            .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        send.clipData = ClipData.newRawUri(null, uri)
        runCatching { context.startActivity(Intent.createChooser(send, msgShare)) }
    }

    fun writeTo(uri: Uri?, type: String, text: () -> String) {
        if (uri == null) return
        scope.launch {
            // The name the file ended up with (the picker may add "(1)"), so it can be found later.
            val name = withContext(Dispatchers.IO) {
                runCatching {
                    context.contentResolver.openOutputStream(uri, "wt")!!.use { it.write(text().toByteArray()) }
                    context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { c ->
                        if (c.moveToFirst()) c.getString(0) else null
                    }.orEmpty()
                }.getOrNull()
            }
            if (name == null) snack.showSnackbar(msgFailed)
            else if (snack.showSnackbar(msgSaved.format(name), msgShare, duration = SnackbarDuration.Long) == SnackbarResult.ActionPerformed) share(uri, type)
        }
    }

    val backupLauncher = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/json")) { writeTo(it, "application/json", actions.backupJson) }
    val csvLauncher = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("text/csv")) { writeTo(it, "text/csv", actions.csv) }
    val restoreLauncher = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) scope.launch {
            val text = withContext(Dispatchers.IO) {
                runCatching { context.contentResolver.openInputStream(uri)!!.use { readText(it, MAX_BACKUP_BYTES) } }.getOrNull()
            }
            if (text == null) snack.showSnackbar(msgBadFile) else pendingRestore = text
        }
    }
    val notifPermission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        if (granted) actions.update { it.copy(reminderOn = true) } else notificationsBlocked()
    }

    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 20.dp).padding(bottom = 24.dp)) {
        ScreenTitle(tr("Settings", "Cài đặt"))

        Group(tr("Account", "Tài khoản")) {
            val account = sync.account
            Item(Icons.Outlined.AccountCircle, account?.email ?: tr("Sign in to sync", "Đăng nhập để đồng bộ"), onClick = actions.openAccount)
            if (account != null) Text(
                syncStatus(sync), style = MaterialTheme.typography.bodySmall,
                modifier = Modifier.padding(start = 54.dp, end = 16.dp, bottom = 10.dp),
                color = if (sync.problem != null) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }

        Group(tr("Money", "Quản lý tiền")) {
            Item(Icons.Outlined.AccountBalanceWallet, tr("Wallets", "Ví"), onClick = actions.openWallets)
            Item(Icons.Outlined.Category, tr("Categories", "Danh mục"), onClick = actions.openCategories)
            Item(Icons.Outlined.Savings, tr("Budgets", "Ngân sách"), onClick = actions.openBudgets)
            Item(Icons.Outlined.CardGiftcard, tr("Gift book", "Sổ mừng"), onClick = actions.openGifts)
            Item(Icons.Outlined.Payments, tr("Currency", "Đơn vị tiền"), currencyLabel(settings.currency, LocalVi.current)) { currencyDialog = true }
        }

        Group(tr("General", "Chung")) {
            Item(Icons.Outlined.PrivacyTip, tr("Privacy policy", "Chính sách quyền riêng tư"), onClick = actions.openPrivacyPolicy)
            actions.adChoices?.let { Item(Icons.Outlined.PrivacyTip, tr("Ad choices", "Lựa chọn quảng cáo"), onClick = it) }
            Item(Icons.Outlined.Language, tr("Language", "Ngôn ngữ"), if (settings.language == LangPref.SYSTEM) tr("Phone setting", "Theo điện thoại") else langName(settings.language)) { langDialog = true }
            Item(Icons.Outlined.DarkMode, tr("Theme", "Giao diện"), when (settings.theme) {
                ThemePref.SYSTEM -> tr("Phone setting", "Theo điện thoại"); ThemePref.LIGHT -> tr("Light", "Sáng"); ThemePref.DARK -> tr("Dark", "Tối")
            }) { themeDialog = true }
            Item(Icons.Outlined.Wallpaper, tr("Wallpaper", "Ảnh nền"), when {
                com.sothuchi.app.data.Wallpaper.kind == "photo" -> tr("Your photo", "Ảnh của bạn")
                com.sothuchi.app.data.Wallpaper.active -> tr("Soft colour", "Màu nhẹ")
                else -> tr("None", "Mặc định")
            }) { wallpaperSheet = true }
        }

        Group(tr("Reminder & security", "Nhắc nhở và bảo mật")) {
            val time = "%02d:%02d".format(settings.reminderHour, settings.reminderMinute)
            SwitchItem(
                Icons.Outlined.Notifications, tr("Evening reminder", "Nhắc ghi chép buổi tối"),
                if (settings.reminderOn) tr("At $time, on days you haven't written anything", "Lúc $time, nếu hôm đó bạn chưa ghi gì")
                else tr("Only on days you haven't written anything", "Chỉ nhắc những ngày bạn chưa ghi gì"),
                settings.reminderOn,
            ) { on ->
                if (on && Build.VERSION.SDK_INT >= 33) notifPermission.launch(Manifest.permission.POST_NOTIFICATIONS)
                else actions.update { it.copy(reminderOn = on) }
            }
            AnimatedVisibility(settings.reminderOn) {
                Column {
                    Item(Icons.Outlined.Schedule, tr("Time", "Giờ nhắc"), time) { timeDialog = true }
                    // Nobody wants to wait until evening to find out whether it works.
                    Item(Icons.Outlined.NotificationsActive, tr("Send a test notification", "Gửi thử thông báo")) {
                        if (Reminder.notify(context, testTitle, testText)) scope.launch { snack.showSnackbar(msgSentTest) }
                        else notificationsBlocked()
                    }
                }
            }
            SwitchItem(
                Icons.Outlined.Lock, tr("App lock", "Khóa ứng dụng"),
                tr("4-digit PIN, or your fingerprint", "Mã PIN 4 số, hoặc vân tay"), settings.lockOn,
            ) { on ->
                if (on) setPin = true
                else {
                    val off = { actions.update { it.copy(lockOn = false, pinHash = "") } }
                    if (settings.pinHash.isEmpty()) off() else afterPin = off
                }
            }
            AnimatedVisibility(settings.lockOn) {
                Item(Icons.Outlined.Password, tr("Change PIN", "Đổi mã PIN")) {
                    if (settings.pinHash.isEmpty()) setPin = true else afterPin = { setPin = true }
                }
            }
        }

        Group(tr("Your data", "Dữ liệu")) {
            Item(Icons.Outlined.Backup, tr("Back up to a file", "Sao lưu ra file")) {
                backupLauncher.launch("sothuchi-${LocalDate.now()}.json")
            }
            // Any type: file apps label a .json file in different ways, and a greyed-out backup can't be picked.
            // The content is checked after picking.
            Item(Icons.Outlined.Restore, tr("Restore from a file", "Khôi phục từ file")) { restoreLauncher.launch(arrayOf("*/*")) }
            Item(Icons.Outlined.TableChart, tr("Export to Excel (CSV)", "Xuất ra Excel (CSV)")) { csvLauncher.launch("sothuchi-${LocalDate.now()}.csv") }
            Item(Icons.Outlined.DeleteForever, tr("Delete all data", "Xóa toàn bộ dữ liệu"), danger = true) { confirmWipe = true }
        }

        Text(
            if (sync.account == null) tr("Your data stays on this phone unless you sign in.", "Dữ liệu chỉ nằm trên điện thoại của bạn, trừ khi bạn đăng nhập.")
            else tr("Your data is also saved to your account. The PIN stays on this phone.", "Dữ liệu được lưu thêm vào tài khoản của bạn. Mã PIN chỉ nằm trên máy này."),
            style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(vertical = 8.dp),
        )
        val version = remember { runCatching { context.packageManager.getPackageInfo(context.packageName, 0).versionName }.getOrNull() ?: "" }
        Text(tr("Version ", "Phiên bản ") + version, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }

    if (setPin) SetPinDialog(
        onDone = { pin ->
            setPin = false
            actions.update { it.copy(lockOn = true, pinHash = Pin.hash(pin)) }
            scope.launch { snack.showSnackbar(msgLockOn) }
        },
        onDismiss = { setPin = false },
    )
    afterPin?.let { then ->
        CheckPinDialog(settings.pinHash, onOk = { afterPin = null; then() }, onDismiss = { afterPin = null })
    }

    if (currencyDialog) CurrencyDialog(settings.currencyPref, { currencyDialog = false }) { code ->
        // Does the new money differ from today's? Then ask whether the saved amounts should be converted.
        val next = settings.copy(currencyPref = code).currency
        if (next != settings.currency) pendingCurrency = PendingCurrency(code, settings.currency, next)
        else actions.update { it.copy(currencyPref = code) }
    }
    pendingCurrency?.let { p ->
        AlertDialog(
            onDismissRequest = { pendingCurrency = null },
            title = { Text(tr("Change to ${p.to}?", "Đổi sang ${p.to}?")) },
            text = {
                Text(
                    if (p.failed) tr("Could not get exchange rates. Check the internet and try again, or only change how amounts are shown.", "Không lấy được tỷ giá. Hãy kiểm tra mạng rồi thử lại, hoặc chỉ đổi cách hiển thị.")
                    else tr(
                        "Convert what is saved from ${p.from} to ${p.to} at today's rate, or keep the numbers and only change the sign?",
                        "Quy đổi số đã ghi từ ${p.from} sang ${p.to} theo tỷ giá hôm nay, hay giữ nguyên con số và chỉ đổi ký hiệu?",
                    ),
                )
            },
            confirmButton = {
                TextButton(enabled = !p.busy, onClick = {
                    pendingCurrency = p.copy(busy = true, failed = false)
                    scope.launch {
                        if (actions.switchCurrency(p.pick, true, p.language)) {
                            pendingCurrency = null
                            p.language?.let { actions.relabel(settings.copy(language = it).lang) }
                            snack.currentSnackbarData?.dismiss()
                            if (snack.showSnackbar(msgConverted, msgUndoConvert, duration = SnackbarDuration.Long) == SnackbarResult.ActionPerformed) actions.undoConversion()
                        } else pendingCurrency = p.copy(busy = false, failed = true)
                    }
                }) { Text(if (p.busy) tr("Converting…", "Đang quy đổi…") else tr("Convert amounts", "Quy đổi số tiền")) }
            },
            dismissButton = {
                Row {
                    TextButton(enabled = !p.busy, onClick = {
                        actions.update { it.copy(currencyPref = p.pick, language = p.language ?: it.language) }
                        p.language?.let { actions.relabel(settings.copy(language = it).lang) }
                        pendingCurrency = null
                    }) { Text(tr("Only the sign", "Chỉ đổi ký hiệu")) }
                    TextButton(enabled = !p.busy, onClick = { pendingCurrency = null }) { Text(tr("Cancel", "Hủy")) }
                }
            },
        )
    }

    if (langDialog) Choice(
        tr("Language", "Ngôn ngữ"),
        LangPref.values().map { it to (if (it == LangPref.SYSTEM) tr("Phone setting", "Theo điện thoại") else langName(it)) },
        settings.language, { langDialog = false },
    ) { v ->
        // The currency follows the language unless a currency was picked by hand. Either way the amounts are in the old
        // currency, so ask whether to convert them or keep the numbers and only change the sign.
        // The language is applied only once the person answers, so a conversion still knows the money it starts from.
        val next = settings.copy(language = v, currencyPref = null).currency
        if (next != settings.currency) pendingCurrency = PendingCurrency(null, settings.currency, next, language = v)
        else {
            actions.update { it.copy(language = v) }
            actions.relabel(settings.copy(language = v).lang)
        }
    }

    if (wallpaperSheet) WallpaperSheet { wallpaperSheet = false }

    if (themeDialog) Choice(
        tr("Theme", "Giao diện"),
        listOf(ThemePref.SYSTEM to tr("Phone setting", "Theo điện thoại"), ThemePref.LIGHT to tr("Light", "Sáng"), ThemePref.DARK to tr("Dark", "Tối")),
        settings.theme, { themeDialog = false },
    ) { v -> actions.update { it.copy(theme = v) } }

    if (timeDialog) {
        val state = rememberTimePickerState(settings.reminderHour, settings.reminderMinute, is24Hour = true)
        AlertDialog(
            onDismissRequest = { timeDialog = false },
            title = { Text(tr("Reminder time", "Giờ nhắc")) },
            text = { TimePicker(state) },
            confirmButton = {
                TextButton(onClick = { actions.update { it.copy(reminderHour = state.hour, reminderMinute = state.minute) }; timeDialog = false }) { Text("OK") }
            },
            dismissButton = { TextButton(onClick = { timeDialog = false }) { Text(tr("Cancel", "Hủy")) } },
        )
    }

    pendingRestore?.let { text ->
        AlertDialog(
            onDismissRequest = { pendingRestore = null },
            title = { Text(tr("Replace all data?", "Thay toàn bộ dữ liệu?")) },
            text = { Text(tr("Everything in the app now will be replaced by the backup. Back up first if unsure.", "Toàn bộ dữ liệu hiện tại sẽ bị thay bằng bản sao lưu. Nếu chưa chắc, hãy sao lưu trước.")) },
            confirmButton = {
                TextButton(onClick = {
                    pendingRestore = null
                    scope.launch {
                        actions.restore(text).fold(
                            { n -> snack.showSnackbar(msgRestored.format(n)) },
                            { snack.showSnackbar(msgBadFile) },
                        )
                    }
                }) { Text(tr("Restore", "Khôi phục"), color = MaterialTheme.colorScheme.error) }
            },
            dismissButton = { TextButton(onClick = { pendingRestore = null }) { Text(tr("Cancel", "Hủy")) } },
        )
    }

    if (confirmWipe) {
        AlertDialog(
            onDismissRequest = { confirmWipe = false },
            title = { Text(tr("Delete everything?", "Xóa toàn bộ?")) },
            text = {
                Text(
                    tr("All entries, wallets, categories and budgets will be deleted. This can't be undone.", "Mọi ghi chép, ví, danh mục và ngân sách sẽ bị xóa, không lấy lại được.") +
                        if (sync.account != null) tr(" The copy in your account is cleared too.", " Bản lưu trong tài khoản cũng bị xóa theo.") else "",
                )
            },
            confirmButton = {
                TextButton(onClick = { confirmWipe = false; scope.launch { actions.deleteAll(); snack.showSnackbar(msgWiped) } }) {
                    Text(tr("Delete", "Xóa"), color = MaterialTheme.colorScheme.error)
                }
            },
            dismissButton = { TextButton(onClick = { confirmWipe = false }) { Text(tr("Cancel", "Hủy")) } },
        )
    }
}

/** A backup is a few MB at most; anything far bigger is not ours. */
private const val MAX_BACKUP_BYTES = 30_000_000

/** The file as text, or null if it is bigger than [limit]: reading stops there instead of loading all of it. */
private fun readText(input: java.io.InputStream, limit: Int): String? {
    val out = java.io.ByteArrayOutputStream()
    val buffer = ByteArray(64 * 1024)
    while (true) {
        val n = input.read(buffer)
        if (n < 0) return out.toByteArray().decodeToString()
        if (out.size() + n > limit) return null
        out.write(buffer, 0, n)
    }
}

@Composable
private fun Group(title: String, content: @Composable ColumnScope.() -> Unit) {
    Caption(title, Modifier.padding(top = 18.dp, bottom = 8.dp, start = 4.dp))
    Column(Modifier.fillMaxWidth().softCard(MaterialTheme.shapes.medium).padding(vertical = 4.dp), content = content)
}

/** The leading icon of a settings row: a plain line icon. */
@Composable
private fun RowIcon(icon: ImageVector, danger: Boolean = false) {
    Icon(icon, null, Modifier.size(22.dp), tint = if (danger) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurface)
}

@Composable
private fun Item(icon: ImageVector, title: String, value: String? = null, danger: Boolean = false, onClick: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().clickable(onClick = onClick).padding(horizontal = 16.dp, vertical = 15.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        RowIcon(icon, danger)
        Spacer(Modifier.width(16.dp))
        Text(
            title, style = MaterialTheme.typography.bodyLarge, modifier = Modifier.weight(1f), maxLines = 2,
            color = if (danger) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurface,
        )
        if (value != null) Text(value, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1)
        Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, null, Modifier.size(20.dp), tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.7f))
    }
}

@Composable
private fun SwitchItem(icon: ImageVector, title: String, sub: String, checked: Boolean, onChange: (Boolean) -> Unit) {
    Row(Modifier.fillMaxWidth().clickable { onChange(!checked) }.padding(horizontal = 14.dp, vertical = 10.dp), verticalAlignment = Alignment.CenterVertically) {
        RowIcon(icon)
        Spacer(Modifier.width(16.dp))
        Column(Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.bodyLarge)
            Text(sub, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Spacer(Modifier.width(8.dp))
        Switch(checked, onChange)
    }
}

@Composable
private fun <T> Choice(title: String, options: List<Pair<T, String>>, selected: T, onDismiss: () -> Unit, onPick: (T) -> Unit) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState())) {
                options.forEach { (v, label) ->
                    Row(Modifier.fillMaxWidth().clickable { onPick(v); onDismiss() }.padding(vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                        RadioButton(v == selected, { onPick(v); onDismiss() })
                        Text(label)
                    }
                }
            }
        },
        confirmButton = {},
        dismissButton = { TextButton(onClick = onDismiss) { Text(tr("Close", "Đóng")) } },
    )
}

/** "VND · ₫ Vietnamese Dong", in the reader's language. */
private fun currencyLabel(code: String, vi: Boolean): String {
    val c = runCatching { java.util.Currency.getInstance(code) }.getOrNull() ?: return code
    val loc = moneyLocale(vi)
    return "$code · ${currencySymbol(code, vi)} ${c.getDisplayName(loc)}"
}

/** Every currency the phone knows, searchable by code, name or symbol; the phone's own and the common ones come first. */
@Composable
internal fun CurrencyDialog(
    current: String?, onDismiss: () -> Unit, followText: String? = null, showNote: Boolean = true, onPick: (String?) -> Unit,
) {
    val vi = LocalVi.current
    var query by remember { mutableStateOf("") }
    val first = listOf(localCurrency(), "VND", "USD", "EUR", "GBP", "JPY", "CNY", "KRW", "THB", "SGD", "AUD", "CAD", "INR", "IDR", "PHP", "MYR").distinct()
    val all = remember(vi) {
        // The money in use in each country of the world; historical codes (AFA, ALK…) are left out.
        val known = java.util.Locale.getISOCountries().mapNotNull { c ->
            runCatching { java.util.Currency.getInstance(java.util.Locale("", c)) }.getOrNull()
        }.filter { it.currencyCode != "XXX" && it.defaultFractionDigits >= 0 }.map { it.currencyCode }.toSet()
        (first.filter { it in known } + (known - first.toSet()).sorted())
    }
    val shown = all.filter { query.isBlank() || fold(currencyLabel(it, vi)).contains(fold(query.trim())) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(tr("Currency", "Đơn vị tiền")) },
        text = {
            Column {
                OutlinedTextField(query, { query = it }, Modifier.fillMaxWidth(), singleLine = true, label = { Text(tr("Search", "Tìm")) })
                Spacer(Modifier.height(8.dp))
                LazyColumn(Modifier.heightIn(max = 320.dp)) {
                    // Not picking one: đồng for Vietnamese, the phone's region's money otherwise.
                    if (query.isBlank()) item(key = "auto") {
                        Row(
                            Modifier.fillMaxWidth().clickable { onPick(null); onDismiss() }.padding(vertical = 12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            RadioButton(current == null, null)
                            Spacer(Modifier.width(12.dp))
                            Text(followText ?: tr("Follow the language", "Theo ngôn ngữ của app"), style = MaterialTheme.typography.bodyMedium)
                        }
                    }
                    items(shown, key = { it }) { code ->
                        Row(
                            Modifier.fillMaxWidth().clickable { onPick(code); onDismiss() }.padding(vertical = 12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            RadioButton(code == current, null)
                            Spacer(Modifier.width(12.dp))
                            Text(currencyLabel(code, vi), style = MaterialTheme.typography.bodyMedium)
                        }
                    }
                }
                if (showNote) Spacer(Modifier.height(8.dp))
                if (showNote) Text(
                    tr(
                        "Rates are read from the internet once a day. You can convert what is saved, or only change how it is shown.",
                        "Tỷ giá lấy từ internet mỗi ngày. Bạn có thể quy đổi số đã ghi, hoặc chỉ đổi cách hiển thị.",
                    ),
                    style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text(tr("Close", "Đóng")) } },
    )
}

/** Each language in its own words, so a person can find theirs whatever the app currently shows. */
private fun langName(l: LangPref) = when (l) {
    LangPref.SYSTEM -> ""
    LangPref.VI -> "Tiếng Việt"
    LangPref.EN -> "English"
    LangPref.ES -> "Español"
    LangPref.FR -> "Français"
    LangPref.ZH -> "中文"
    LangPref.JA -> "日本語"
    LangPref.KO -> "한국어"
    LangPref.TH -> "ไทย"
}
