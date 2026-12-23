package com.sothuchi.app.ui.screens

import androidx.compose.runtime.LaunchedEffect
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import com.sothuchi.app.data.Category
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.ui.graphics.graphicsLayer
import com.sothuchi.app.ui.components.Shaker
import com.sothuchi.app.ui.components.appear
import com.sothuchi.app.ui.motion.Motion
import androidx.compose.material.icons.filled.Check
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.scaleIn
import androidx.compose.ui.draw.drawBehind
import com.sothuchi.app.ui.theme.Green
import com.sothuchi.app.ui.components.bounceClick
import com.sothuchi.app.ui.components.shake
import kotlinx.coroutines.launch
import androidx.compose.foundation.border
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.filled.UnfoldMore
import androidx.compose.material.icons.outlined.CalendarMonth
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.EditNote
import androidx.compose.material.icons.outlined.PhotoCamera
import com.sothuchi.app.ui.components.ReceiptThumb
import com.sothuchi.app.ui.components.ReceiptViewer
import com.sothuchi.app.ui.components.rememberPhotoPicker
import com.sothuchi.app.ui.components.Caption
import com.sothuchi.app.ui.components.PillToggle
import com.sothuchi.app.ui.components.softCard
import com.sothuchi.app.ui.theme.MoneyDisplay
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.SwapVert
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.sothuchi.app.data.Snapshot
import com.sothuchi.app.data.Txn
import com.sothuchi.app.data.TxnType
import com.sothuchi.app.data.Wallet
import com.sothuchi.app.domain.AmountInput
import com.sothuchi.app.domain.cur
import com.sothuchi.app.domain.nativeBalances
import com.sothuchi.app.ui.moneyIn
import com.sothuchi.app.domain.balances
import com.sothuchi.app.domain.group
import com.sothuchi.app.ui.LocalVi
import com.sothuchi.app.ui.components.BackTopBar
import com.sothuchi.app.ui.components.IconBubble
import com.sothuchi.app.ui.components.Keypad
import com.sothuchi.app.ui.dayLabel
import com.sothuchi.app.ui.money
import com.sothuchi.app.ui.theme.typeColor
import com.sothuchi.app.ui.tr
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneOffset

/**
 * Add or edit one transaction. Built for speed: the amount pad is always on screen, the last wallet used is
 * preselected, and Save is one tap away.
 */
@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun AddTxnScreen(
    data: Snapshot,
    editing: Txn?,
    startType: TxnType,
    onSave: (Txn) -> Unit,
    onDelete: (Txn) -> Unit,
    onManageCategories: (TxnType) -> Unit,
    onAddCategory: (Category) -> Unit,
    onBack: () -> Unit,
    /** A draft heard from the microphone: sum, category and note filled in, to be checked and saved. */
    prefillAmount: Long = 0,
    prefillCategory: Long? = null,
    prefillNote: String = "",
    rates: com.sothuchi.app.domain.RateTable? = null,
) {
    val vi = LocalVi.current
    val mainCurrency = com.sothuchi.app.ui.LocalCurrency.current
    /** The money of a wallet: the entry is typed in the currency of the wallet it belongs to. */
    fun curOf(id: Long?) = data.wallets.firstOrNull { it.id == id }?.cur(mainCurrency) ?: mainCurrency
    // Short screens get a tighter layout; while typing a note the phone's keyboard takes over from the number pad.
    val compact = LocalConfiguration.current.screenHeightDp < 720
    val typing = WindowInsets.isImeVisible
    val landscape = LocalConfiguration.current.run { screenWidthDp > screenHeightDp }
    var addingCategory by rememberSaveable { mutableStateOf(false) }
    // The category just created here: picked and scrolled to as soon as it comes back from the database.
    var newCategory by rememberSaveable { mutableStateOf<String?>(null) }
    val catGrid = rememberLazyGridState()
    val focus = LocalFocusManager.current
    val activeWallets = data.wallets.filter { !it.archived || it.id == editing?.walletId || it.id == editing?.toWalletId }
    // The wallet last used for this kind of entry: spending usually comes from cash, salary goes to the bank.
    val lastWallet = (data.txns.firstOrNull { it.type == startType } ?: data.txns.firstOrNull())
        ?.walletId?.takeIf { id -> activeWallets.any { it.id == id && !it.archived } }

    var type by rememberSaveable { mutableStateOf(editing?.type ?: startType) }
    var amount by rememberSaveable(stateSaver = androidx.compose.runtime.saveable.Saver<AmountInput, String>({ it.text }, { AmountInput.parse(it) })) {
        mutableStateOf(AmountInput.of(editing?.amount ?: prefillAmount, com.sothuchi.app.domain.fractionDigits(curOf(editing?.walletId ?: lastWallet ?: activeWallets.firstOrNull()?.id))))
    }
    var categoryId by rememberSaveable { mutableStateOf(editing?.categoryId ?: prefillCategory) }
    var walletId by rememberSaveable { mutableStateOf(editing?.walletId ?: lastWallet ?: activeWallets.firstOrNull()?.id) }
    var toWalletId by rememberSaveable {
        mutableStateOf(editing?.toWalletId ?: activeWallets.firstOrNull { it.id != (editing?.walletId ?: lastWallet ?: activeWallets.firstOrNull()?.id) }?.id)
    }
    val currency = curOf(walletId)
    val decimals = com.sothuchi.app.domain.fractionDigits(currency)
    val toCurrency = curOf(toWalletId)
    var date by rememberSaveable { mutableStateOf(editing?.date ?: LocalDate.now()) }
    var note by rememberSaveable { mutableStateOf(editing?.note ?: prefillNote) }
    // The photo of the bill is filed under the entry's creation time, which a new entry gets here, before it exists.
    val context = androidx.compose.ui.platform.LocalContext.current
    val receiptKey = rememberSaveable { editing?.createdAt ?: System.currentTimeMillis() }
    val receiptVersion = com.sothuchi.app.data.PhotoStore.version
    val hasReceipt = remember(receiptVersion, receiptKey) { com.sothuchi.app.data.PhotoStore.receiptFile(context, receiptKey).exists() }
    var viewReceipt by rememberSaveable { mutableStateOf(false) }
    val receiptPicker = rememberPhotoPicker { uri -> com.sothuchi.app.data.PhotoStore.saveReceipt(context, receiptKey, uri) }
    var error by remember { mutableStateOf<String?>(null) }
    var pickDate by remember { mutableStateOf(false) }
    var confirmDelete by remember { mutableStateOf(false) }
    // The Save button turns into a green check while the screen closes; it is a mark, not a wait.
    var saved by remember { mutableStateOf(false) }
    LaunchedEffect(saved) { if (saved) { kotlinx.coroutines.delay(1500); saved = false } }
    val shaker = remember { Shaker() }
    val scope = rememberCoroutineScope()
    val accent by animateColorAsState(typeColor(type), tween(350), label = "accent")

    val cats = data.categories.filter { it.type == type && (!it.archived || it.id == categoryId) }
    if (type != TxnType.TRANSFER && categoryId != null && cats.none { it.id == categoryId }) categoryId = null

    LaunchedEffect(cats, newCategory) {
        val i = cats.indexOfFirst { it.name == newCategory }
        if (i < 0) return@LaunchedEffect
        categoryId = cats[i].id
        newCategory = null
        error = null
        catGrid.animateScrollToItem(i)
    }

    val msgAmount = tr("Enter an amount", "Nhập số tiền")
    val msgCategory = tr("Pick a category", "Chọn danh mục")
    val msgWallet = tr("Pick a wallet", "Chọn ví")
    val msgOneWallet = tr("Add a second wallet to transfer", "Cần có ít nhất 2 ví để chuyển tiền")
    val msgSame = tr("Pick two different wallets", "Chọn hai ví khác nhau")
    val msgNoRates = tr("Exchange rates are needed: connect to the internet once", "Cần tỷ giá: hãy kết nối mạng một lần")

    fun save() {
        val w = walletId
        error = when {
            amount.minor(decimals) <= 0 -> msgAmount
            w == null -> msgWallet
            type != TxnType.TRANSFER && categoryId == null -> msgCategory
            type == TxnType.TRANSFER && activeWallets.size < 2 -> msgOneWallet
            type == TxnType.TRANSFER && (toWalletId == null || toWalletId == w) -> msgSame
            type == TxnType.TRANSFER && currency != toCurrency && rates?.has(currency) != true || type == TxnType.TRANSFER && currency != toCurrency && rates?.has(toCurrency) != true -> msgNoRates
            else -> null
        }
        if (saved) return
        if (error != null || w == null) { scope.launch { shaker.shake() }; return }
        saved = true
        val base = editing ?: Txn(type = type, amount = 0, walletId = w, date = date, createdAt = receiptKey)
        onSave(
            base.copy(
                type = type, amount = amount.minor(decimals), walletId = w,
                toWalletId = if (type == TxnType.TRANSFER) toWalletId else null,
                toAmount = if (type == TxnType.TRANSFER) com.sothuchi.app.domain.transferReceived(amount.minor(decimals), currency, toCurrency, rates) else null,
                categoryId = if (type == TxnType.TRANSFER) null else categoryId,
                note = note.trim(), date = date,
            ),
        )
    }

    Scaffold(
        topBar = {
            BackTopBar(
                if (editing == null) tr("New entry", "Ghi chép mới") else tr("Edit entry", "Sửa ghi chép"),
                onBack,
            ) {
                if (editing != null) IconButton(onClick = { confirmDelete = true }) {
                    Icon(Icons.Outlined.Delete, tr("Delete", "Xóa"), tint = MaterialTheme.colorScheme.error)
                }
            }
        },
        containerColor = MaterialTheme.colorScheme.background,
        // The keypad sheet runs under the navigation bar itself; it pads its own content.
        contentWindowInsets = WindowInsets.statusBars,
    ) { pad ->
        // The three parts of the screen, stacked when upright and side by side when the phone is on its side
        // (stacked there, the keys and Save would fall off the bottom).
        val typeToggle: @Composable () -> Unit = {
            PillToggle(
                listOf(TxnType.EXPENSE to tr("Expense", "Chi tiêu"), TxnType.INCOME to tr("Income", "Thu nhập"), TxnType.TRANSFER to tr("Transfer", "Chuyển ví")),
                type, { type = it; error = null },
                Modifier.padding(horizontal = 20.dp), tint = { typeColor(it) },
            )
        }
        val amountDisplay: @Composable () -> Unit = {
            // Amount: each keypress slides the new number in, up when it grows and down when a digit is deleted.
            AnimatedContent(
                amount,
                transitionSpec = {
                    val up = targetState.text.length >= initialState.text.length
                    (slideInVertically(spring(dampingRatio = 0.7f, stiffness = Spring.StiffnessMediumLow)) { h -> if (up) h / 2 else -h / 2 } + fadeIn(tween(160))) togetherWith
                        (slideOutVertically(tween(160)) { h -> if (up) -h / 2 else h / 2 } + fadeOut(tween(120)))
                },
                modifier = Modifier.fillMaxWidth().padding(top = if (compact) 4.dp else 18.dp, bottom = if (compact) 4.dp else 14.dp).shake(shaker),
                label = "amount",
            ) { a ->
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.Center, verticalAlignment = Alignment.Bottom) {
                    Text(
                        if (a.value == 0L && a.frac == null) "0" else com.sothuchi.app.domain.formatTyped(a, vi),
                        style = MoneyDisplay, fontSize = if (a.digits.length + (a.frac?.length ?: 0) > 10 || compact) 38.sp else 48.sp,
                        color = if (a.value == 0L && a.frac.isNullOrEmpty()) MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.6f) else accent, maxLines = 1,
                    )
                    Text(
                        " " + com.sothuchi.app.domain.currencySymbol(currency, vi), style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Light,
                        color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(bottom = 6.dp),
                    )
                }
            }
        }
        val form: @Composable (Modifier) -> Unit = { modifier ->
            Column(modifier.verticalScroll(rememberScrollState()).padding(horizontal = 20.dp)) {
                AnimatedContent(type == TxnType.TRANSFER, transitionSpec = { fadeIn(tween(220)) togetherWith fadeOut(tween(120)) }, label = "section") { transfer ->
                    Column {
                        if (transfer) {
                            val bal = nativeBalances(data)
                            Column(Modifier.fillMaxWidth().softCard(MaterialTheme.shapes.medium)) {
                                WalletPicker(tr("From", "Từ ví"), activeWallets, walletId, bal) { if (it == toWalletId) toWalletId = walletId; walletId = it; error = null }
                                Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
                                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                                    Box(
                                        Modifier.size(36.dp).clip(CircleShape).background(MaterialTheme.colorScheme.surfaceVariant)
                                            .clickable { val a = walletId; walletId = toWalletId; toWalletId = a },
                                        contentAlignment = Alignment.Center,
                                    ) { Icon(Icons.Default.SwapVert, tr("Swap", "Đổi chiều"), Modifier.size(18.dp)) }
                                }
                                WalletPicker(tr("To", "Đến ví"), activeWallets, toWalletId, bal) { if (it == walletId) walletId = toWalletId; toWalletId = it; error = null }
                                // Between two currencies: what the other wallet will receive, at today's rate.
                                val sent = amount.minor(decimals)
                                val got = if (sent > 0) com.sothuchi.app.domain.transferReceived(sent, currency, toCurrency, rates) else null
                                if (currency != toCurrency) {
                                    val rate = rates?.between(currency, toCurrency)
                                    // Written the readable way round: 1 USD = 26,000 VND, not 1 VND = 0.0000385 USD.
                                    val nf = java.text.NumberFormat.getNumberInstance(com.sothuchi.app.l10n.L10n.locale)
                                    fun shown(x: Double) = nf.apply { maximumFractionDigits = if (x >= 100) 0 else if (x >= 1) 2 else 4 }.format(x)
                                    val line = rate?.let { if (it < 1) "1 $toCurrency = " + shown(1 / it) + " $currency" else "1 $currency = " + shown(it) + " $toCurrency" }
                                    val arrives = got?.let { moneyIn(it, toCurrency) }
                                    Text(
                                        when {
                                            rate == null -> tr("Exchange rates are not loaded yet", "Chưa có tỷ giá")
                                            arrives != null -> tr("Arrives: $arrives", "Nhận được: $arrives") + "  (${line.orEmpty()})"
                                            else -> line.orEmpty()
                                        },
                                        style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
                                    )
                                }
                            }
                        } else {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Caption(tr("Category", "Danh mục"), Modifier.weight(1f))
                                Text(
                                    tr("+ New", "+ Thêm"), style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurface,
                                    modifier = Modifier.clip(CircleShape).clickable { addingCategory = true }.padding(horizontal = 10.dp, vertical = 6.dp),
                                )
                                Text(
                                    tr("Edit", "Sửa"), style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.clip(CircleShape).clickable { onManageCategories(type) }.padding(horizontal = 10.dp, vertical = 6.dp),
                                )
                            }
                            Spacer(Modifier.height(6.dp))
                            // Four to a row, all visible at once; the grid is exactly as tall as its rows (Add counts as one).
                            val catRows = (cats.size + 1 + 3) / 4
                            LazyVerticalGrid(
                                GridCells.Fixed(4), state = catGrid, userScrollEnabled = false,
                                modifier = Modifier.fillMaxWidth().height((catRows * 98).dp),
                                horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp),
                            ) {
                                itemsIndexed(cats, key = { _, c -> c.id }) { i, c ->
                                    val sel = c.id == categoryId
                                    val bg by animateColorAsState(if (sel) MaterialTheme.colorScheme.surface else Color.Transparent, label = "catBg")
                                    val iconScale by animateFloatAsState(if (sel) 1.12f else 1f, spring(dampingRatio = 0.4f, stiffness = Spring.StiffnessMedium), label = "catScale")
                                    val borderAlpha by animateFloatAsState(if (sel) 1f else 0f, Motion.micro(), label = "catBorder")
                                    // A ring of the category's colour spreads from the icon when it is picked (not on first showing).
                                    val ring = remember { Animatable(1f) }
                                    val firstShow = remember { booleanArrayOf(true) }
                                    LaunchedEffect(sel) {
                                        if (sel && !firstShow[0]) { ring.snapTo(0f); ring.animateTo(1f, Motion.micro(Motion.MICRO_MAX + 60)) }
                                        firstShow[0] = false
                                    }
                                    Column(
                                        Modifier.appear(i, distance = 14f).width(78.dp).fillMaxHeight()
                                            .bounceClick(shape = MaterialTheme.shapes.medium) { categoryId = c.id; error = null }
                                            .background(bg)
                                            .border(1.5.dp, Color(c.color).copy(alpha = borderAlpha), MaterialTheme.shapes.medium)
                                            .padding(vertical = 8.dp),
                                        horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center,
                                    ) {
                                        Box(
                                            Modifier.drawBehind {
                                                if (ring.value < 1f) drawCircle(
                                                    Color(c.color).copy(alpha = (1f - ring.value) * 0.55f), 22.dp.toPx() + 16.dp.toPx() * ring.value,
                                                    style = androidx.compose.ui.graphics.drawscope.Stroke(2.5.dp.toPx()),
                                                )
                                            }.graphicsLayer { scaleX = iconScale; scaleY = iconScale },
                                        ) { IconBubble(c.icon, 44.dp, c.color) }
                                        Spacer(Modifier.height(6.dp))
                                        Text(
                                            c.name, style = MaterialTheme.typography.labelSmall, maxLines = 1, overflow = TextOverflow.Ellipsis,
                                            textAlign = TextAlign.Center, fontWeight = if (sel) FontWeight.SemiBold else FontWeight.Normal,
                                            color = if (sel) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant,
                                            modifier = Modifier.padding(horizontal = 4.dp),
                                        )
                                    }
                                }
                                item {
                                    Column(
                                        Modifier.width(78.dp).fillMaxHeight().clip(MaterialTheme.shapes.medium).clickable { addingCategory = true }.padding(vertical = 8.dp),
                                        horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center,
                                    ) {
                                        Box(
                                            Modifier.size(44.dp).clip(RoundedCornerShape(14.dp)).border(1.dp, MaterialTheme.colorScheme.outline, RoundedCornerShape(14.dp)),
                                            contentAlignment = Alignment.Center,
                                        ) { Icon(Icons.Default.Add, null, Modifier.size(20.dp), tint = MaterialTheme.colorScheme.onSurfaceVariant) }
                                        Spacer(Modifier.height(6.dp))
                                        Text(tr("Add", "Thêm"), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                    }
                                }
                            }
                        }
                    }
                }
                Spacer(Modifier.height(12.dp))
                // Wallet, date and note share one card, like the rows of a form.
                Column(Modifier.fillMaxWidth().softCard(MaterialTheme.shapes.medium)) {
                    if (type != TxnType.TRANSFER) {
                        WalletPicker(tr("Wallet", "Ví"), activeWallets, walletId, nativeBalances(data)) { walletId = it }
                        HorizontalDivider(Modifier.padding(start = 48.dp), color = MaterialTheme.colorScheme.outlineVariant)
                    }
                    Row(
                        Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(horizontal = 12.dp, vertical = 10.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Icon(Icons.Outlined.CalendarMonth, null, Modifier.padding(start = 4.dp, end = 4.dp).size(20.dp), tint = MaterialTheme.colorScheme.onSurfaceVariant)
                        val other = date != LocalDate.now() && date != LocalDate.now().minusDays(1)
                        listOf(LocalDate.now(), LocalDate.now().minusDays(1)).forEach { d -> DateChip(dayLabel(d, vi), date == d) { date = d } }
                        DateChip(if (other) dayLabel(date, vi) else tr("Other day…", "Ngày khác…"), other) { pickDate = true }
                    }
                    HorizontalDivider(Modifier.padding(start = 48.dp), color = MaterialTheme.colorScheme.outlineVariant)
                    Row(Modifier.padding(start = 16.dp), verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Outlined.EditNote, null, Modifier.size(20.dp), tint = MaterialTheme.colorScheme.onSurfaceVariant)
                        TextField(
                            note, { note = it.take(200) }, Modifier.fillMaxWidth(),
                            placeholder = { Text(tr("Add a note", "Thêm ghi chú")) }, singleLine = true,
                            trailingIcon = if (type == TxnType.TRANSFER) null else ({
                                // The bill photo lives next to the note, where it can always be reached.
                                var menu by remember { mutableStateOf(false) }
                                Box {
                                    IconButton(onClick = { menu = true }) {
                                        if (hasReceipt) ReceiptThumb(receiptKey, 32.dp)
                                        else Icon(Icons.Outlined.PhotoCamera, tr("Bill photo", "Ảnh hóa đơn"), tint = MaterialTheme.colorScheme.onSurfaceVariant)
                                    }
                                    DropdownMenu(expanded = menu, onDismissRequest = { menu = false }) {
                                        if (hasReceipt) {
                                            DropdownMenuItem(text = { Text(tr("View bill photo", "Xem ảnh hóa đơn")) }, onClick = { menu = false; viewReceipt = true })
                                            DropdownMenuItem(text = { Text(tr("Retake", "Chụp lại")) }, onClick = { menu = false; receiptPicker.camera() })
                                            DropdownMenuItem(text = { Text(tr("Pick another photo", "Chọn ảnh khác")) }, onClick = { menu = false; receiptPicker.gallery() })
                                            DropdownMenuItem(
                                                text = { Text(tr("Remove photo", "Xóa ảnh"), color = MaterialTheme.colorScheme.error) },
                                                onClick = { menu = false; com.sothuchi.app.data.PhotoStore.deleteReceipt(context, receiptKey) },
                                            )
                                        } else {
                                            DropdownMenuItem(text = { Text(tr("Take a photo of the bill", "Chụp hóa đơn")) }, onClick = { menu = false; receiptPicker.camera() })
                                            DropdownMenuItem(text = { Text(tr("Pick a photo", "Chọn ảnh từ thư viện")) }, onClick = { menu = false; receiptPicker.gallery() })
                                        }
                                    }
                                }
                            }),
                            colors = TextFieldDefaults.colors(
                                focusedContainerColor = Color.Transparent, unfocusedContainerColor = Color.Transparent,
                                focusedIndicatorColor = Color.Transparent, unfocusedIndicatorColor = Color.Transparent,
                                unfocusedPlaceholderColor = MaterialTheme.colorScheme.onSurfaceVariant,
                            ),
                        )
                    }
                }
                if (viewReceipt) ReceiptViewer(receiptKey) { viewReceipt = false }
                Spacer(Modifier.height(16.dp))
            }
        }
        val padSheet: @Composable (Modifier) -> Unit = { modifier ->
            // Pad and save, on the page itself, as in the reference design.
            Column(modifier.navigationBarsPadding().padding(start = 20.dp, end = 20.dp, bottom = 8.dp)) {
            Column(Modifier.fillMaxWidth()) {
                AnimatedVisibility(error != null, enter = expandVertically() + fadeIn(), exit = shrinkVertically() + fadeOut()) {
                    Text(
                        error ?: "", color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall,
                        textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth().padding(bottom = 4.dp).shake(shaker),
                    )
                }
                AnimatedVisibility(!typing, enter = expandVertically() + fadeIn(), exit = shrinkVertically() + fadeOut()) {
                    Column {
                        Keypad({ focus.clearFocus(); amount = amount.press(it, decimals); error = null }, keyHeight = 44.dp, decimals = decimals > 0)
                        Spacer(Modifier.height(8.dp))
                    }
                }
                val saveColor by animateColorAsState(if (saved) Green else MaterialTheme.colorScheme.primary, Motion.micro(), label = "saveColor")
                Button(
                    onClick = ::save, modifier = Modifier.fillMaxWidth().height(if (compact) 42.dp else 46.dp),
                    shape = RoundedCornerShape(18.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = saveColor, disabledContainerColor = saveColor),
                ) {
                    AnimatedContent(
                        saved, label = "saveLabel",
                        transitionSpec = { (scaleIn(Motion.bouncy(), initialScale = 0.5f) + fadeIn(Motion.micro())) togetherWith fadeOut(Motion.micro(Motion.QUICK)) },
                    ) { done ->
                        if (done) Icon(Icons.Default.Check, tr("Saved", "Đã lưu"), Modifier.size(26.dp))
                        else Text(tr("Save", "Lưu"), fontSize = 17.sp, fontWeight = FontWeight.SemiBold)
                    }
                }
            }
            }
        }
        if (landscape) Row(Modifier.padding(pad).fillMaxSize().imePadding()) {
            Column(Modifier.weight(1f).fillMaxHeight().navigationBarsPadding()) {
                typeToggle()
                amountDisplay()
                form(Modifier.weight(1f))
            }
            padSheet(Modifier.width(300.dp).fillMaxHeight().verticalScroll(rememberScrollState()))
        } else Column(Modifier.padding(pad).fillMaxSize().imePadding()) {
            typeToggle()
            amountDisplay()
            // The form scrolls under a soft fade just above the pad, so it's clear there's more below.
            Box(Modifier.weight(1f).fillMaxWidth()) {
                form(Modifier.fillMaxSize())
                Box(
                    Modifier.align(Alignment.BottomCenter).fillMaxWidth().height(28.dp)
                        .background(Brush.verticalGradient(listOf(Color.Transparent, MaterialTheme.colorScheme.background))),
                )
            }
            padSheet(Modifier.fillMaxWidth())
        }
    }

    if (addingCategory) CategoryDialog(
        initial = null,
        takenNames = data.categories.filter { it.type == type }.map { it.name },
        onDismiss = { addingCategory = false },
        onSave = { name, icon, color ->
            onAddCategory(Category(name = name, icon = icon, color = color, type = type, sort = data.categories.count { it.type == type }))
            newCategory = name
            addingCategory = false
        },
        onRemove = null,
        onRestore = null,
    )

    if (pickDate) {
        val state = rememberDatePickerState(
            initialSelectedDateMillis = date.atStartOfDay().toInstant(ZoneOffset.UTC).toEpochMilli(),
            selectableDates = object : SelectableDates {
                // Up to today: a future entry could land in a month the app can't show yet.
                override fun isSelectableDate(utcTimeMillis: Long) = utcTimeMillis <= LocalDate.now().atStartOfDay().toInstant(ZoneOffset.UTC).toEpochMilli()
                override fun isSelectableYear(year: Int) = year <= LocalDate.now().year
            },
        )
        DatePickerDialog(
            onDismissRequest = { pickDate = false },
            confirmButton = {
                TextButton(onClick = {
                    state.selectedDateMillis?.let { date = Instant.ofEpochMilli(it).atZone(ZoneOffset.UTC).toLocalDate() }
                    pickDate = false
                }) { Text("OK") }
            },
            dismissButton = { TextButton(onClick = { pickDate = false }) { Text(tr("Cancel", "Hủy")) } },
        ) { DatePicker(state) }
    }

    if (confirmDelete && editing != null) {
        AlertDialog(
            onDismissRequest = { confirmDelete = false },
            title = { Text(tr("Delete this entry?", "Xóa ghi chép này?")) },
            confirmButton = { TextButton(onClick = { confirmDelete = false; onDelete(editing) }) { Text(tr("Delete", "Xóa"), color = MaterialTheme.colorScheme.error) } },
            dismissButton = { TextButton(onClick = { confirmDelete = false }) { Text(tr("Cancel", "Hủy")) } },
        )
    }
}

/** A form row with the chosen wallet and its balance; tap to choose another. */
@Composable
private fun WalletPicker(label: String, wallets: List<Wallet>, selected: Long?, balances: Map<Long, Long>, onPick: (Long) -> Unit) {
    val main = com.sothuchi.app.ui.LocalCurrency.current
    var open by remember { mutableStateOf(false) }
    val w = wallets.firstOrNull { it.id == selected }
    Box {
        Row(
            Modifier.fillMaxWidth().clickable { open = true }.padding(horizontal = 14.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            if (w != null) IconBubble(w.icon, 38.dp, w.color)
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Text(label, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Text(w?.name ?: tr("Choose", "Chọn"), style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.Medium)
            }
            if (w != null) Text(moneyIn(balances[w.id] ?: 0, w.cur(main)), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Icon(Icons.Default.UnfoldMore, null, Modifier.padding(start = 6.dp).size(18.dp), tint = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        DropdownMenu(open, { open = false }, shape = MaterialTheme.shapes.medium, containerColor = MaterialTheme.colorScheme.surface) {
            wallets.filter { !it.archived }.forEach { o ->
                DropdownMenuItem(
                    text = { Text("${o.icon}  ${o.name}") },
                    trailingIcon = { Text(moneyIn(balances[o.id] ?: 0, o.cur(main)), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant) },
                    onClick = { onPick(o.id); open = false },
                )
            }
        }
    }
}

/** Small pill for picking the day: ink when chosen, grey otherwise. */
@Composable
private fun DateChip(label: String, selected: Boolean, onClick: () -> Unit) {
    val bg by animateColorAsState(if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceVariant, label = "chip")
    val fg by animateColorAsState(if (selected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface, label = "chipText")
    Text(
        label, style = MaterialTheme.typography.labelLarge, color = fg, maxLines = 1,
        modifier = Modifier.clip(CircleShape).background(bg).clickable(onClick = onClick).padding(horizontal = 14.dp, vertical = 8.dp),
    )
}
