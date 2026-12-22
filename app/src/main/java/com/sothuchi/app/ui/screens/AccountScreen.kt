package com.sothuchi.app.ui.screens

import android.app.Activity
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.Logout
import androidx.compose.material.icons.outlined.DeleteForever
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.MarkEmailRead
import androidx.compose.material.icons.outlined.Password
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material.icons.outlined.Visibility
import androidx.compose.material.icons.outlined.VisibilityOff
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.credentials.exceptions.GetCredentialCancellationException
import androidx.credentials.exceptions.NoCredentialException
import com.google.firebase.FirebaseNetworkException
import com.google.firebase.FirebaseTooManyRequestsException
import com.google.firebase.auth.FirebaseAuthInvalidCredentialsException
import com.google.firebase.auth.FirebaseAuthInvalidUserException
import com.google.firebase.auth.FirebaseAuthRecentLoginRequiredException
import com.google.firebase.auth.FirebaseAuthUserCollisionException
import com.google.firebase.auth.FirebaseAuthWeakPasswordException
import com.sothuchi.app.cloud.Account
import com.sothuchi.app.cloud.Cloud
import com.sothuchi.app.cloud.SyncProblem
import com.sothuchi.app.R
import com.sothuchi.app.cloud.SyncState
import com.sothuchi.app.domain.PasswordProblem
import com.sothuchi.app.domain.initialOf
import com.sothuchi.app.domain.passwordProblem
import com.sothuchi.app.ui.LocalVi
import com.sothuchi.app.ui.components.BackTopBar
import com.sothuchi.app.ui.components.HeroCard
import com.sothuchi.app.ui.components.SocialSignIn
import com.sothuchi.app.ui.components.softCard
import com.sothuchi.app.ui.fx.ScratchReveal
import com.sothuchi.app.ui.mascot.CatMascot
import com.sothuchi.app.ui.mascot.CatMood
import com.sothuchi.app.ui.tr
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch
import java.text.DateFormat
import java.util.Date
import java.util.Locale

/** One line saying where the data stands. */
@Composable
fun syncStatus(state: SyncState): String {
    val vi = LocalVi.current
    return when {
        state.syncing -> tr("Syncing…", "Đang đồng bộ…")
        state.problem == SyncProblem.OFFLINE -> tr("Not synced: can't reach the server", "Chưa đồng bộ: không kết nối được máy chủ")
        state.problem == SyncProblem.TOO_BIG -> tr("Not synced: too much data for one account", "Chưa đồng bộ: dữ liệu quá lớn")
        state.problem == SyncProblem.BAD_DATA -> tr("Not synced: update the app to read the account's data", "Chưa đồng bộ: hãy cập nhật app để đọc dữ liệu tài khoản")
        state.syncedAt > 0 -> tr("Synced at ", "Đã đồng bộ lúc ") +
            DateFormat.getDateTimeInstance(DateFormat.SHORT, DateFormat.SHORT, com.sothuchi.app.l10n.L10n.locale)
                .format(Date(state.syncedAt))
        else -> tr("Not synced yet", "Chưa đồng bộ")
    }
}

/** Sign in or create an account; once signed in, the profile, the sync status and account management. */
@Composable
fun AccountScreen(cloud: Cloud, state: SyncState, onSyncNow: () -> Unit, onDelete: suspend () -> Unit, onBack: () -> Unit) {
    Scaffold(
        topBar = { BackTopBar(tr("Account", "Tài khoản"), onBack) },
        containerColor = MaterialTheme.colorScheme.background,
    ) { pad ->
        Column(
            Modifier.padding(pad).fillMaxSize().imePadding().verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp).padding(bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            val account = state.account
            when {
                !cloud.ready -> HeroCard {
                    Text(tr("Accounts aren't set up in this build", "Bản cài này chưa được cấu hình tài khoản"), style = MaterialTheme.typography.titleMedium)
                    Spacer(Modifier.height(8.dp))
                    Text(
                        tr("It needs google-services.json from a Firebase project. The steps are in FIREBASE.md.", "Cần file google-services.json của dự án Firebase. Các bước nằm trong FIREBASE.md."),
                        style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                account == null -> ScratchReveal { Column(verticalArrangement = Arrangement.spacedBy(12.dp)) { SignInForm(cloud) } }
                else -> SignedIn(cloud, account, state, onSyncNow, onDelete)
            }
        }
    }
}

/** What went wrong, in words the person can act on. Null when they simply closed the Google sheet. */
private fun explain(e: Throwable, vi: Boolean, passwordOnly: Boolean): String? {
    fun t(en: String, v: String) = if (vi) v else en
    return when (e) {
        is GetCredentialCancellationException -> null
        is NoCredentialException -> t("No Google account on this phone. Add one in the phone's Settings first.", "Máy chưa có tài khoản Google. Hãy thêm trong Cài đặt của máy.")
        is FirebaseNetworkException -> t("No internet connection", "Không có kết nối mạng")
        is FirebaseTooManyRequestsException -> t("Too many tries. Wait a little.", "Thử quá nhiều lần. Đợi một lát rồi thử lại.")
        is FirebaseAuthWeakPasswordException -> t("The password needs at least 6 characters", "Mật khẩu cần ít nhất 6 ký tự")
        is FirebaseAuthUserCollisionException -> t("This email already has an account", "Email này đã có tài khoản")
        is FirebaseAuthRecentLoginRequiredException -> t("For safety, sign out, sign in again and retry.", "Để an toàn, hãy đăng xuất, đăng nhập lại rồi làm lại.")
        is FirebaseAuthInvalidCredentialsException -> when (e.errorCode) {
            "ERROR_INVALID_EMAIL" -> t("That email address isn't valid", "Email không hợp lệ")
            "ERROR_USER_MISMATCH" -> t("That is a different account", "Bạn đã chọn một tài khoản khác")
            else ->
                if (passwordOnly) t("The current password is wrong", "Mật khẩu hiện tại không đúng")
                else t("Wrong email or password", "Sai email hoặc mật khẩu")
        }
        is FirebaseAuthInvalidUserException ->
            if (e.errorCode == "ERROR_USER_MISMATCH") t("That is a different account", "Bạn đã chọn một tài khoản khác")
            else t("Wrong email or password", "Sai email hoặc mật khẩu")
        else -> t("Something went wrong: ", "Có lỗi: ") + (e.localizedMessage ?: e.javaClass.simpleName)
    }
}

/** Runs one account request at a time and keeps what to tell the person afterwards. */
private class Request(private val scope: CoroutineScope, private val vi: Boolean, private val passwordOnly: Boolean) {
    var busy by mutableStateOf(false)
        private set
    var message by mutableStateOf<String?>(null)
        private set
    var failed by mutableStateOf(false)
        private set

    fun clear() { message = null }

    fun fail(text: String) { failed = true; message = text }

    fun run(done: String? = null, then: () -> Unit = {}, action: suspend () -> Unit) {
        if (busy) return
        busy = true
        message = null
        scope.launch {
            try {
                action()
                failed = false
                message = done
                then()
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                failed = true
                message = explain(e, vi, passwordOnly)
            } finally {
                busy = false
            }
        }
    }
}

@Composable
private fun rememberRequest(passwordOnly: Boolean = false): Request {
    val scope = rememberCoroutineScope()
    val vi = LocalVi.current
    return remember(vi) { Request(scope, vi, passwordOnly) }
}

@Composable
private fun Message(request: Request) {
    request.message?.let {
        Text(it, style = MaterialTheme.typography.bodySmall, color = if (request.failed) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.tertiary)
    }
}

/** A password box with an eye to check what was typed. */
@Composable
private fun PasswordField(
    value: String, onChange: (String) -> Unit, label: String, last: Boolean = true, onDone: () -> Unit = {},
    /** Tells the cat when to cover its eyes: this box has focus and the password is hidden. */
    onCover: (Boolean) -> Unit = {},
) {
    var visible by remember { mutableStateOf(false) }
    var focused by remember { mutableStateOf(false) }
    LaunchedEffect(focused, visible) { onCover(focused && !visible) }
    DisposableEffect(Unit) { onDispose { onCover(false) } }
    OutlinedTextField(
        value, { onChange(it.take(100)) }, Modifier.fillMaxWidth().onFocusChanged { focused = it.isFocused }, label = { Text(label) }, singleLine = true,
        shape = MaterialTheme.shapes.medium,
        visualTransformation = if (visible) VisualTransformation.None else PasswordVisualTransformation(),
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password, imeAction = if (last) ImeAction.Done else ImeAction.Next),
        keyboardActions = KeyboardActions(onDone = { onDone() }),
        trailingIcon = {
            IconButton(onClick = { visible = !visible }) {
                Icon(
                    if (visible) Icons.Outlined.VisibilityOff else Icons.Outlined.Visibility,
                    tr("Show or hide the password", "Ẩn hoặc hiện mật khẩu"),
                )
            }
        },
    )
}

@Composable
private fun problemText(problem: PasswordProblem) = when (problem) {
    PasswordProblem.TOO_SHORT -> tr("The password needs at least 6 characters", "Mật khẩu cần ít nhất 6 ký tự")
    PasswordProblem.MISMATCH -> tr("The two passwords don't match", "Hai mật khẩu không giống nhau")
}

@Composable
private fun SignInForm(cloud: Cloud) {
    val context = LocalContext.current
    val request = rememberRequest()
    var email by rememberSaveable { mutableStateOf("") }
    var password by remember { mutableStateOf("") }
    var again by remember { mutableStateOf("") }
    var creating by rememberSaveable { mutableStateOf(false) }
    val msgEmail = tr("Enter your email", "Nhập email")
    val msgPassword = tr("Enter your password", "Nhập mật khẩu")
    val msgReset = tr("If that email has an account, a reset link was sent to it.", "Nếu email này có tài khoản, liên kết đặt lại mật khẩu đã được gửi tới đó.")
    val problem = if (creating) passwordProblem(password, again)?.let { problemText(it) } else null

    fun edited(change: () -> Unit) { change(); request.clear() }

    fun submit() {
        val address = email.trim()
        val missing = when {
            address.isEmpty() -> msgEmail
            password.isEmpty() -> msgPassword
            else -> problem
        }
        if (missing != null) request.fail(missing)
        else request.run { if (creating) cloud.register(address, password) else cloud.signIn(address, password) }
    }

    // The cat shields its eyes while a password is typed (a different box may take over, so each reports on its own).
    var coverA by remember { mutableStateOf(false) }
    var coverB by remember { mutableStateOf(false) }
    val cover = androidx.compose.animation.core.animateFloatAsState(
        if (coverA || coverB) 1f else 0f, androidx.compose.animation.core.spring(dampingRatio = 0.7f, stiffness = 380f), label = "cover",
    )
    CatMascot(CatMood.HELLO, Modifier.fillMaxWidth().wrapContentWidth().width(132.dp), adjust = { it.copy(cover = cover.value) })
    Text(
        tr("Sign in to keep your data when you change phones. The app works without it.", "Đăng nhập để không mất dữ liệu khi đổi máy. Không đăng nhập vẫn dùng app bình thường."),
        Modifier.fillMaxWidth(), textAlign = TextAlign.Center,
        style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
    // The email form, used alone or under the Google button.
    val emailForm: @Composable () -> Unit = {
        OutlinedTextField(
            email, { edited { email = it.take(100) } }, Modifier.fillMaxWidth(), label = { Text("Email") }, singleLine = true,
            shape = MaterialTheme.shapes.medium,
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email, imeAction = ImeAction.Next),
        )
        PasswordField(password, { edited { password = it } }, tr("Password", "Mật khẩu"), last = !creating, onDone = ::submit, onCover = { coverA = it })
        if (creating) PasswordField(again, { edited { again = it } }, tr("Password again", "Nhập lại mật khẩu"), onDone = ::submit, onCover = { coverB = it })
        Message(request)
        Button(onClick = ::submit, enabled = !request.busy, modifier = Modifier.fillMaxWidth().height(52.dp)) {
            if (request.busy) CircularProgressIndicator(Modifier.size(22.dp), strokeWidth = 2.dp)
            else Text(if (creating) tr("Create account", "Tạo tài khoản") else tr("Sign in", "Đăng nhập"))
        }
        TextButton(onClick = { edited { creating = !creating; again = "" } }, Modifier.fillMaxWidth()) {
            Text(if (creating) tr("I already have an account", "Tôi đã có tài khoản") else tr("Create a new account", "Tạo tài khoản mới"))
        }
        if (!creating) TextButton(
            onClick = {
                val address = email.trim()
                if (address.isEmpty()) request.fail(msgEmail) else request.run(msgReset) { cloud.resetPassword(address) }
            },
            modifier = Modifier.fillMaxWidth(),
        ) { Text(tr("Forgot password?", "Quên mật khẩu?")) }
    }
    if (cloud.googleReady(context)) {
        SocialSignIn(
            label = tr("Continue with Google", "Tiếp tục với Google"),
            logo = painterResource(R.drawable.ic_google_logo),
            busy = request.busy,
            orText = tr("or with email", "hoặc dùng email"),
            onPick = { request.run { cloud.signInWithGoogle(context as Activity) } },
            onUseAnother = { request.clear() },
            message = { Message(request) },
            email = emailForm,
        )
    } else {
        if (com.sothuchi.app.BuildConfig.DEBUG) {
            // For whoever builds the app: say why there is no Google button instead of leaving it out silently.
            Text(
                tr(
                    "Google sign-in is off in this build: add the SHA-1, turn on Google in Firebase, then download google-services.json again (see FIREBASE.md).",
                    "Đăng nhập Google chưa bật ở bản này: thêm SHA-1, bật Google trong Firebase rồi tải lại google-services.json (xem FIREBASE.md).",
                ),
                Modifier.fillMaxWidth(), textAlign = TextAlign.Center,
                style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error,
            )
        }
        emailForm()
    }
}

private enum class AccountDialog { NAME, PASSWORD, SIGN_OUT, DELETE }

@Composable
private fun SignedIn(cloud: Cloud, account: Account, state: SyncState, onSyncNow: () -> Unit, onDelete: suspend () -> Unit) {
    val context = LocalContext.current
    val request = rememberRequest()
    var dialog by rememberSaveable { mutableStateOf<AccountDialog?>(null) }
    val msgSent = tr("Sent. Open the link in the email, then tap \"I've confirmed\".", "Đã gửi. Mở liên kết trong email, rồi bấm \"Tôi đã xác minh\".")
    val msgNotYet = tr("Not confirmed yet", "Email vẫn chưa được xác minh")
    val msgPasswordDone = tr("Password changed", "Đã đổi mật khẩu")

    // An email confirmed in the browser shows up after a reload.
    LaunchedEffect(account.uid) { runCatching { cloud.refresh() } }

    HeroCard {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.size(56.dp).clip(CircleShape).background(MaterialTheme.colorScheme.surface), contentAlignment = Alignment.Center) {
                Text(initialOf(account.name, account.email), style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.ExtraBold, color = MaterialTheme.colorScheme.primary)
            }
            Spacer(Modifier.width(14.dp))
            Column(Modifier.weight(1f)) {
                if (account.name.isNotBlank()) Text(account.name, style = MaterialTheme.typography.titleMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text(account.email, style = if (account.name.isBlank()) MaterialTheme.typography.titleMedium else MaterialTheme.typography.bodyMedium, maxLines = 2, overflow = TextOverflow.Ellipsis)
                Text(
                    if (!account.hasPassword) tr("Signed in with Google", "Đăng nhập bằng Google")
                    else if (account.verified) tr("Email confirmed", "Email đã xác minh")
                    else tr("Email not confirmed", "Email chưa xác minh"),
                    style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
        Spacer(Modifier.height(12.dp))
        Text(
            syncStatus(state), style = MaterialTheme.typography.bodySmall,
            color = if (state.problem != null) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
    Button(onClick = onSyncNow, enabled = !state.syncing, modifier = Modifier.fillMaxWidth().height(52.dp)) {
        Text(tr("Sync now", "Đồng bộ ngay"))
    }
    Message(request)

    Column(Modifier.fillMaxWidth().softCard(MaterialTheme.shapes.medium).padding(vertical = 4.dp)) {
        ActionRow(Icons.Outlined.Edit, tr("Change display name", "Đổi tên hiển thị")) { dialog = AccountDialog.NAME }
        if (account.hasPassword) ActionRow(Icons.Outlined.Password, tr("Change password", "Đổi mật khẩu")) { dialog = AccountDialog.PASSWORD }
        if (account.hasPassword && !account.verified) {
            ActionRow(Icons.Outlined.MarkEmailRead, tr("Send confirmation email", "Gửi email xác minh")) {
                request.run(msgSent) { cloud.sendVerification() }
            }
            ActionRow(Icons.Outlined.Refresh, tr("I've confirmed", "Tôi đã xác minh")) {
                request.run(then = { if (!cloud.verified()) request.fail(msgNotYet) }) { cloud.refresh() }
            }
        }
    }
    Column(Modifier.fillMaxWidth().softCard(MaterialTheme.shapes.medium).padding(vertical = 4.dp)) {
        ActionRow(Icons.AutoMirrored.Outlined.Logout, tr("Sign out", "Đăng xuất")) { dialog = AccountDialog.SIGN_OUT }
        ActionRow(Icons.Outlined.DeleteForever, tr("Delete account", "Xóa tài khoản"), danger = true) { dialog = AccountDialog.DELETE }
    }

    val close = { dialog = null }
    when (dialog) {
        AccountDialog.NAME -> NameDialog(cloud, account.name, close)
        AccountDialog.PASSWORD -> PasswordDialog(cloud, onChanged = { close(); request.run(msgPasswordDone) {} }, onDismiss = close)
        AccountDialog.SIGN_OUT -> AlertDialog(
            onDismissRequest = close,
            title = { Text(tr("Sign out?", "Đăng xuất?")) },
            text = { Text(tr("The data stays on this phone. It stops syncing until you sign in again.", "Dữ liệu vẫn ở trên máy này. App ngừng đồng bộ cho đến khi bạn đăng nhập lại.")) },
            confirmButton = { TextButton(onClick = { close(); request.run { cloud.signOut(context) } }) { Text(tr("Sign out", "Đăng xuất")) } },
            dismissButton = { TextButton(onClick = close) { Text(tr("Cancel", "Hủy")) } },
        )
        AccountDialog.DELETE -> DeleteDialog(cloud, account, onDelete, close)
        null -> {}
    }
}

@Composable
private fun ActionRow(icon: ImageVector, title: String, danger: Boolean = false, onClick: () -> Unit) {
    val color = if (danger) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurface
    Row(Modifier.fillMaxWidth().clickable(onClick = onClick).padding(horizontal = 16.dp, vertical = 15.dp), verticalAlignment = Alignment.CenterVertically) {
        Icon(icon, null, Modifier.size(22.dp), tint = color)
        Spacer(Modifier.width(16.dp))
        Text(title, style = MaterialTheme.typography.bodyLarge, color = color)
    }
}

@Composable
private fun NameDialog(cloud: Cloud, current: String, onDismiss: () -> Unit) {
    val request = rememberRequest()
    var name by rememberSaveable { mutableStateOf(current) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(tr("Display name", "Tên hiển thị")) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(name, { name = it.take(40); request.clear() }, Modifier.fillMaxWidth(), singleLine = true, shape = MaterialTheme.shapes.medium)
                Message(request)
            }
        },
        confirmButton = {
            TextButton(onClick = { request.run(then = onDismiss) { cloud.rename(name.trim()) } }, enabled = !request.busy) { Text(tr("Save", "Lưu")) }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text(tr("Cancel", "Hủy")) } },
    )
}

@Composable
private fun PasswordDialog(cloud: Cloud, onChanged: () -> Unit, onDismiss: () -> Unit) {
    val request = rememberRequest(passwordOnly = true)
    var current by remember { mutableStateOf("") }
    var new by remember { mutableStateOf("") }
    var again by remember { mutableStateOf("") }
    val msgCurrent = tr("Enter your current password", "Nhập mật khẩu hiện tại")
    val problem = passwordProblem(new, again)?.let { problemText(it) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(tr("Change password", "Đổi mật khẩu")) },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                PasswordField(current, { current = it; request.clear() }, tr("Current password", "Mật khẩu hiện tại"), last = false)
                PasswordField(new, { new = it; request.clear() }, tr("New password", "Mật khẩu mới"), last = false)
                PasswordField(again, { again = it; request.clear() }, tr("New password again", "Nhập lại mật khẩu mới"))
                Message(request)
            }
        },
        confirmButton = {
            TextButton(
                onClick = {
                    val wrong = if (current.isEmpty()) msgCurrent else problem
                    if (wrong != null) request.fail(wrong) else request.run(then = onChanged) { cloud.changePassword(current, new) }
                },
                enabled = !request.busy,
            ) { Text(tr("Change", "Đổi")) }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text(tr("Cancel", "Hủy")) } },
    )
}

/** Deleting needs fresh proof of who is asking: the password, or Google's sheet again. */
@Composable
private fun DeleteDialog(cloud: Cloud, account: Account, onDelete: suspend () -> Unit, onDismiss: () -> Unit) {
    val context = LocalContext.current
    val request = rememberRequest(passwordOnly = true)
    var password by remember { mutableStateOf("") }
    val msgCurrent = tr("Enter your current password", "Nhập mật khẩu hiện tại")
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(tr("Delete this account?", "Xóa tài khoản này?")) },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(tr("The account and the copy of your data on the server are removed for good. The data on this phone stays.", "Tài khoản và bản dữ liệu trên máy chủ bị xóa vĩnh viễn. Dữ liệu trên máy này vẫn giữ nguyên."))
                if (account.hasPassword) PasswordField(password, { password = it; request.clear() }, tr("Password", "Mật khẩu"))
                else Text(tr("You'll be asked to pick your Google account again.", "Bạn sẽ được yêu cầu chọn lại tài khoản Google."))
                Message(request)
            }
        },
        confirmButton = {
            TextButton(
                onClick = {
                    if (account.hasPassword && password.isEmpty()) request.fail(msgCurrent)
                    else request.run(then = onDismiss) {
                        if (account.hasPassword) cloud.confirmPassword(password) else cloud.confirmGoogle(context as Activity)
                        onDelete()
                    }
                },
                enabled = !request.busy,
            ) { Text(tr("Delete", "Xóa"), color = MaterialTheme.colorScheme.error) }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text(tr("Cancel", "Hủy")) } },
    )
}

/** Both the phone and the account changed: the person picks which to keep. */
@Composable
fun ConflictDialog(phoneEntries: Int, accountEntries: Int, onKeepPhone: () -> Unit, onKeepAccount: () -> Unit, onLater: () -> Unit) {
    AlertDialog(
        onDismissRequest = onLater,
        title = { Text(tr("Which data should stay?", "Giữ dữ liệu nào?")) },
        text = {
            Text(
                tr(
                    "This phone has $phoneEntries entries and the account has $accountEntries, and they differ. The one you don't pick is replaced. If unsure, choose Later and back up to a file first.",
                    "Máy này có $phoneEntries ghi chép, tài khoản có $accountEntries, và hai bên khác nhau. Bên không được chọn sẽ bị thay thế. Nếu chưa chắc, chọn Để sau rồi Sao lưu ra file trước.",
                ),
            )
        },
        confirmButton = {
            Column(horizontalAlignment = Alignment.End) {
                TextButton(onClick = onKeepPhone) { Text(tr("Keep this phone's", "Giữ dữ liệu máy này")) }
                TextButton(onClick = onKeepAccount) { Text(tr("Use the account's", "Lấy dữ liệu tài khoản")) }
                TextButton(onClick = onLater) { Text(tr("Later", "Để sau")) }
            }
        },
    )
}
