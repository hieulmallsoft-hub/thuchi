package com.sothuchi.app.ui.screens

import androidx.compose.ui.draw.scale
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.grid.LazyHorizontalGrid
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.material.icons.filled.UnfoldMore
import com.sothuchi.app.domain.currencySymbol
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.SwapHoriz
import androidx.compose.material3.*
import com.sothuchi.app.ui.components.softCard
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import com.sothuchi.app.domain.formatMoney
import com.sothuchi.app.ui.LocalVi
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.sothuchi.app.data.Snapshot
import com.sothuchi.app.data.Wallet
import com.sothuchi.app.domain.balances
import com.sothuchi.app.ui.components.*
import com.sothuchi.app.ui.money
import com.sothuchi.app.ui.tr
import kotlinx.coroutines.launch

@Composable
fun WalletsScreen(
    data: Snapshot,
    snack: SnackbarHostState,
    onSave: (Wallet) -> Unit,
    onRemove: suspend (Wallet) -> Boolean,
    onTransfer: () -> Unit,
    onBack: () -> Unit,
    /** Marks the total card so it can glide in from the balance card on Overview. */
    heroModifier: Modifier = Modifier,
) {
    val vi = LocalVi.current
    val cur = com.sothuchi.app.ui.LocalCurrency.current
    val dec = com.sothuchi.app.domain.fractionDigits(cur)
    // Totals are in the main currency; each wallet row and the editor use the wallet's own money, as stored.
    val baseBal = balances(data.wallets, data.txns)
    val stored = data.raw ?: data
    val bal = com.sothuchi.app.domain.nativeBalances(stored)
    val active = stored.wallets.filter { !it.archived }
    val archived = stored.wallets.filter { it.archived }
    var editing by remember { mutableStateOf<Wallet?>(null) }
    var adding by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()
    val msgDeleted = tr("Wallet deleted", "Đã xóa ví")
    val msgArchived = tr("This wallet has history, so it was hidden instead. Its entries are kept.", "Ví đã có giao dịch nên được ẩn đi, lịch sử vẫn giữ nguyên.")

    Scaffold(
        topBar = { BackTopBar(tr("Wallets", "Ví"), onBack) },
        floatingActionButton = {
            ExtendedFloatingActionButton(onClick = { adding = true }, icon = { Icon(Icons.Default.Add, tr("New wallet", "Thêm ví")) }, text = { Text(tr("New wallet", "Thêm ví")) }, containerColor = MaterialTheme.colorScheme.primary, contentColor = MaterialTheme.colorScheme.onPrimary, shape = androidx.compose.foundation.shape.CircleShape)
        },
        containerColor = MaterialTheme.colorScheme.background,
    ) { pad ->
        LazyColumn(Modifier.padding(pad), contentPadding = PaddingValues(20.dp, 4.dp, 20.dp, 110.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            item {
                HeroCard(heroModifier) {
                    // The wallet opens by itself a moment after arriving (its coins pop out); a tap closes or opens it.
                    var walletOpen by remember { mutableStateOf(false) }
                    val calmWallet = com.sothuchi.app.ui.motion.LocalReduceMotion.current
                    LaunchedEffect(Unit) { if (!calmWallet) { kotlinx.coroutines.delay(450); walletOpen = true } }
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Text(tr("Total", "Tổng cộng"), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            AnimatedAmount(active.sumOf { baseBal[it.id] ?: 0 }, { formatMoney(it, vi, code = cur) }, style = MaterialTheme.typography.headlineMedium, memoryKey = "walletsTotal")
                        }
                        com.sothuchi.app.ui.fx.WalletOpening(walletOpen, { walletOpen = !walletOpen })
                    }
                    if (active.size >= 2) {
                        Spacer(Modifier.height(12.dp))
                        Button(onClick = onTransfer) {
                            Icon(Icons.Default.SwapHoriz, null); Spacer(Modifier.width(6.dp)); Text(tr("Move money between wallets", "Chuyển tiền giữa các ví"))
                        }
                    }
                }
            }
            itemsIndexed(active, key = { _, w -> w.id }) { i, w -> Box(Modifier.appear(i + 1).animateItem()) { WalletRow(w, bal[w.id] ?: 0) { editing = w } } }
            if (archived.isNotEmpty()) {
                item { Text(tr("Hidden wallets", "Ví đã ẩn"), style = MaterialTheme.typography.labelLarge, modifier = Modifier.padding(top = 8.dp)) }
                items(archived, key = { it.id }) { w -> WalletRow(w, bal[w.id] ?: 0, dim = true) { editing = w } }
            }
        }
    }

    if (adding || editing != null) {
        val w = editing
        WalletDialog(
            initial = w,
            takenNames = stored.wallets.filter { it.id != w?.id }.map { it.name },
            currentBalance = w?.let { bal[it.id] ?: 0 } ?: 0,
            hasHistory = w != null && stored.txns.any { it.walletId == w.id || it.toWalletId == w.id },
            onDismiss = { adding = false; editing = null },
            onSave = { onSave(it); adding = false; editing = null },
            // Without a wallet nothing can be recorded, so the last one stays.
            onRemove = w?.takeIf { !it.archived && active.size > 1 }?.let {
                {
                    editing = null
                    scope.launch { snack.showSnackbar(if (onRemove(it)) msgDeleted else msgArchived) }
                }
            },
            onRestore = w?.takeIf { it.archived }?.let { { onSave(it.copy(archived = false)); editing = null } },
        )
    }
}

@Composable
private fun WalletRow(w: Wallet, balance: Long, dim: Boolean = false, onClick: () -> Unit) {
    val vi = LocalVi.current
    val cur = w.currency.ifBlank { com.sothuchi.app.ui.LocalCurrency.current }
    val dec = com.sothuchi.app.domain.fractionDigits(cur)
    Column(Modifier.fillMaxWidth().softCard(MaterialTheme.shapes.medium).clickable(onClick = onClick)) {
        Row(Modifier.padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
            IconBubble(w.icon, 42.dp, w.color)
            Spacer(Modifier.width(12.dp))
            Text(w.name, Modifier.weight(1f), fontWeight = FontWeight.Medium, color = if (dim) MaterialTheme.colorScheme.onSurfaceVariant else Color.Unspecified)
            AnimatedAmount(
                balance, { formatMoney(it, vi, code = cur) }, fontWeight = FontWeight.SemiBold,
                color = if (balance < 0) MaterialTheme.colorScheme.error else Color.Unspecified, memoryKey = "wallet${w.id}",
            )
        }
    }
}

/**
 * Add or edit a wallet. The user types what is in the wallet right now; the app works out the starting balance
 * from the history, so fixing a wrong balance never rewrites past entries.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun WalletDialog(
    initial: Wallet?,
    takenNames: List<String>,
    currentBalance: Long,
    hasHistory: Boolean,
    onDismiss: () -> Unit,
    onSave: (Wallet) -> Unit,
    onRemove: (() -> Unit)?,
    onRestore: (() -> Unit)?,
) {
    var name by remember { mutableStateOf(initial?.name ?: "") }
    var icon by remember { mutableStateOf(initial?.icon ?: "👛") }
    var color by remember { mutableStateOf(initial?.color ?: ColorChoices.first()) }
    var balance by remember { mutableStateOf(currentBalance.coerceAtLeast(0)) }
    // Only a balance the user actually typed changes anything (a negative one can't be shown in the field).
    var balanceTouched by remember { mutableStateOf(false) }
    var confirmRemove by remember { mutableStateOf(false) }
    val main = com.sothuchi.app.ui.LocalCurrency.current
    val vi = LocalVi.current
    var own by remember { mutableStateOf(initial?.currency ?: "") }
    var pickCurrency by remember { mutableStateOf(false) }
    val duplicate = takenNames.any { it.equals(name.trim(), ignoreCase = true) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (initial == null) tr("New wallet", "Thêm ví") else tr("Edit wallet", "Sửa ví")) },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState())) {
                OutlinedTextField(name, { name = it.take(40) }, label = { Text(tr("Name", "Tên ví")) }, singleLine = true,
                    isError = duplicate, supportingText = if (duplicate) ({ Text(tr("That name is already used", "Tên này đã có rồi")) }) else null, modifier = Modifier.fillMaxWidth())
                Spacer(Modifier.height(10.dp))
                // The wallet's own money: the amount field and the figures below follow it.
                androidx.compose.runtime.CompositionLocalProvider(com.sothuchi.app.ui.LocalCurrency provides own.ifBlank { main }) {
                    Row(
                        Modifier.fillMaxWidth().clip(MaterialTheme.shapes.small).clickable(enabled = !hasHistory) { pickCurrency = true }.padding(vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(Modifier.weight(1f)) {
                            Text(tr("Currency", "Đơn vị tiền"), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            Text(
                                if (own.isBlank()) tr("Same as the app", "Giống app") + " (${currencySymbol(main, vi)} $main)" else "${currencySymbol(own, vi)} $own",
                                style = MaterialTheme.typography.bodyLarge,
                            )
                            if (hasHistory) Text(
                                tr("Can't change once there are entries", "Đã có giao dịch nên không đổi được"),
                                style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        if (!hasHistory) Icon(Icons.Default.UnfoldMore, null, Modifier.size(18.dp), tint = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    Spacer(Modifier.height(6.dp))
                    MoneyField(balance, { balance = it; balanceTouched = true }, tr("Money in it now", "Số dư hiện tại"), Modifier.fillMaxWidth())
                    if (initial != null && currentBalance < 0) {
                        Text(tr("Now: ", "Hiện tại: ") + money(currentBalance), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error)
                    }
                }
                Spacer(Modifier.height(12.dp))
                IconColorPicker(icon, color, { icon = it }, { color = it })
                if (onRestore != null) TextButton(onClick = onRestore) { Text(tr("Show this wallet again", "Hiện lại ví này")) }
                if (onRemove != null) TextButton(onClick = { confirmRemove = true }) { Text(tr("Delete wallet", "Xóa ví"), color = MaterialTheme.colorScheme.error) }
            }
        },
        confirmButton = {
            TextButton(enabled = name.isNotBlank() && !duplicate, onClick = {
                val base = initial ?: Wallet(name = "", icon = icon, color = color)
                // Keep the history and change only the starting point, so the balance shown equals what was typed.
                val flow = currentBalance - (initial?.initialBalance ?: 0)
                val newInitial = if (initial != null && !balanceTouched) initial.initialBalance else balance - flow
                onSave(base.copy(name = name.trim(), icon = icon, color = color, initialBalance = newInitial, currency = own))
            }) { Text(tr("Save", "Lưu")) }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text(tr("Cancel", "Hủy")) } },
    )

    if (pickCurrency) CurrencyDialog(
        current = own.ifBlank { null }, onDismiss = { pickCurrency = false }, showNote = false,
        followText = tr("Same as the app", "Giống app") + " ($main)",
    ) { code ->
        val next = if (code == main) "" else code.orEmpty()
        if (next != own) { own = next; balance = 0; balanceTouched = true }
    }

    if (confirmRemove && onRemove != null) {
        AlertDialog(
            onDismissRequest = { confirmRemove = false },
            title = { Text(tr("Delete this wallet?", "Xóa ví này?")) },
            text = { Text(tr("If it has entries it will be hidden instead, so your history still adds up.", "Nếu ví đã có giao dịch, ví sẽ được ẩn đi để lịch sử vẫn đúng.")) },
            confirmButton = { TextButton(onClick = { confirmRemove = false; onRemove() }) { Text(tr("Delete", "Xóa"), color = MaterialTheme.colorScheme.error) } },
            dismissButton = { TextButton(onClick = { confirmRemove = false }) { Text(tr("Cancel", "Hủy")) } },
        )
    }
}

/** Emoji grid and color dots, shared by the wallet and category dialogs. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun IconColorPicker(icon: String, color: Long, onIcon: (String) -> Unit, onColor: (Long) -> Unit) {
    Text(tr("Icon", "Biểu tượng"), style = MaterialTheme.typography.labelLarge)
    Spacer(Modifier.height(6.dp))
    // Two swipeable rows, opened at the current icon, so the dialog stays short.
    val grid = rememberLazyGridState(initialFirstVisibleItemIndex = IconChoices.indexOf(icon).coerceAtLeast(0) / 2 * 2)
    LazyHorizontalGrid(
        rows = GridCells.Fixed(2), state = grid, modifier = Modifier.fillMaxWidth().height(92.dp),
        horizontalArrangement = Arrangement.spacedBy(4.dp), verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        items(IconChoices) { e ->
            val scale by animateFloatAsState(if (e == icon) 1.2f else 1f, spring(dampingRatio = 0.45f), label = "icon")
            Box(
                Modifier.size(44.dp).clip(CircleShape)
                    .background(if (e == icon) Color(color).copy(alpha = 0.22f) else Color.Transparent)
                    .clickable { onIcon(e) },
                contentAlignment = Alignment.Center,
            ) { Text(e, fontSize = 20.sp, modifier = Modifier.scale(scale)) }
        }
    }
    Spacer(Modifier.height(12.dp))
    Text(tr("Color", "Màu"), style = MaterialTheme.typography.labelLarge)
    Spacer(Modifier.height(6.dp))
    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        ColorChoices.forEach { c ->
            Box(
                Modifier.size(30.dp).clip(CircleShape).background(Color(c))
                    .then(if (c == color) Modifier.border(3.dp, MaterialTheme.colorScheme.onSurface, CircleShape) else Modifier)
                    .clickable { onColor(c) },
            )
        }
    }
}
