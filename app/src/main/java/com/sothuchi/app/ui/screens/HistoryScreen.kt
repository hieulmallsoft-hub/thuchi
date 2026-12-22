package com.sothuchi.app.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.animateContentSize
import androidx.compose.foundation.background
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.graphicsLayer
import com.sothuchi.app.ui.motion.Motion
import com.sothuchi.app.ui.theme.Red
import kotlinx.coroutines.delay
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.sothuchi.app.data.Snapshot
import com.sothuchi.app.data.Txn
import com.sothuchi.app.data.TxnType
import com.sothuchi.app.domain.matches
import com.sothuchi.app.ui.LocalVi
import com.sothuchi.app.ui.components.*
import com.sothuchi.app.ui.dayLabel
import com.sothuchi.app.ui.money
import com.sothuchi.app.ui.theme.Green
import com.sothuchi.app.ui.tr
import java.time.YearMonth

/** Every entry, by month and grouped by day. A search looks through all months. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun HistoryScreen(
    data: Snapshot,
    initialMonth: YearMonth? = null,
    initialCategory: Long? = null,
    /** Set when this is a category's detail screen rather than the History tab. */
    onBack: (() -> Unit)? = null,
    onOpenTxn: (Txn) -> Unit,
    /** Swiping a row away asks for this; the caller deletes it and offers Undo. Null turns swiping off. */
    onDelete: ((Txn) -> Unit)? = null,
) {
    val vi = LocalVi.current
    var ym by rememberSaveable { mutableStateOf(initialMonth ?: YearMonth.now()) }
    var query by rememberSaveable { mutableStateOf("") }
    var type by rememberSaveable { mutableStateOf<TxnType?>(null) }
    var walletId by rememberSaveable { mutableStateOf<Long?>(null) }
    var categoryId by rememberSaveable { mutableStateOf(initialCategory) }
    var walletMenu by remember { mutableStateOf(false) }
    // The cards arrive one by one when the screen opens; ones scrolled to later just appear.
    var intro by remember { mutableStateOf(true) }
    LaunchedEffect(Unit) { delay(Motion.STANDARD + Motion.staggerDelay(Motion.STAGGER_MAX_ITEMS).toLong()); intro = false }

    val cats = data.categories.associateBy { it.id }
    val wallets = data.wallets.associateBy { it.id }
    val searching = query.isNotBlank()
    val list = data.txns.filter { t ->
        (searching || YearMonth.from(t.date) == ym) &&
            (type == null || t.type == type) &&
            (walletId == null || t.walletId == walletId || t.toWalletId == walletId) &&
            (categoryId == null || t.categoryId == categoryId) &&
            matches(t, query, cats, wallets)
    }
    val income = list.filter { it.type == TxnType.INCOME }.sumOf { it.amount }
    val expense = list.filter { it.type == TxnType.EXPENSE }.sumOf { it.amount }
    val byDay = list.groupBy { it.date }

    LazyColumn(contentPadding = PaddingValues(start = 20.dp, end = 20.dp, bottom = if (onBack == null) 24.dp else 40.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        item {
            Column {
                ScreenTitle(
                    if (onBack == null) tr("History", "Lịch sử") else initialCategory?.let { cats[it]?.name } ?: tr("Details", "Chi tiết"),
                    leading = onBack?.let { back -> { BackButton(back) } },
                ) {
                    if (!searching) MonthSwitcher(ym, { ym = it })
                }
                SearchField(query, { query = it }, tr("Search note, category, amount", "Tìm ghi chú, danh mục, số tiền"))
                Spacer(Modifier.height(12.dp))
                Row(
                    Modifier.bleed(horizontal = 20.dp).horizontalScroll(rememberScrollState()).padding(horizontal = 20.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    listOf(null to tr("All", "Tất cả"), TxnType.EXPENSE to tr("Expense", "Chi"), TxnType.INCOME to tr("Income", "Thu"), TxnType.TRANSFER to tr("Transfer", "Chuyển"))
                        .forEach { (t, label) -> ChoicePill(label, type == t) { type = t } }
                    Box {
                        ChoicePill(
                            walletId?.let { wallets[it]?.name } ?: tr("All wallets", "Mọi ví"), walletId != null,
                            trailing = { Icon(Icons.Default.KeyboardArrowDown, null, Modifier.size(16.dp)) },
                        ) { walletMenu = true }
                        DropdownMenu(walletMenu, { walletMenu = false }, shape = MaterialTheme.shapes.medium, containerColor = MaterialTheme.colorScheme.surface) {
                            DropdownMenuItem(text = { Text(tr("All wallets", "Mọi ví")) }, onClick = { walletId = null; walletMenu = false })
                            data.wallets.forEach { w -> DropdownMenuItem(text = { Text("${w.icon}  ${w.name}") }, onClick = { walletId = w.id; walletMenu = false }) }
                        }
                    }
                    categoryId?.takeIf { onBack == null }?.let { id ->
                        ChoicePill(
                            "${cats[id]?.icon?.glyph() ?: ""} ${cats[id]?.name ?: "?"}", true,
                            trailing = { Icon(Icons.Default.Close, tr("Remove filter", "Bỏ lọc"), Modifier.size(16.dp)) },
                        ) { categoryId = null }
                    }
                }
                Spacer(Modifier.height(16.dp))
                AnimatedVisibility(searching) {
                    Caption(tr("Results in all months: ", "Kết quả mọi tháng: ") + list.size, Modifier.padding(start = 4.dp, bottom = 8.dp))
                }
                // Totals for what's shown; the second moves under the first when both don't fit side by side.
                FlowRow(
                    Modifier.fillMaxWidth().softCard(MaterialTheme.shapes.medium).padding(horizontal = 18.dp, vertical = 14.dp),
                    horizontalArrangement = Arrangement.spacedBy(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Column(Modifier.weight(1f)) {
                        Text(tr("Income", "Thu nhập"), style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Text(money(income, signed = income > 0), style = MaterialTheme.typography.titleMedium, color = Green, maxLines = 1, softWrap = false)
                    }
                    Column(Modifier.weight(1f)) {
                        Text(tr("Spending", "Chi tiêu"), style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Text(money(-expense), style = MaterialTheme.typography.titleMedium, maxLines = 1, softWrap = false)
                    }
                }
            }
        }

        if (list.isEmpty()) item {
            EmptyState(
                if (searching) "🔍" else "📭",
                if (searching) tr("Nothing matches your search.", "Không có kết quả phù hợp.") else tr("No entries in this month.", "Tháng này chưa có ghi chép nào."),
                yarn = !searching,
            )
        }

        // One white card per day, with the day's net on the right.
        itemsIndexed(byDay.entries.toList(), key = { _, it -> "d${it.key}" }) { index, (day, items) ->
            Column(
                Modifier.animateItem().then(if (intro) Modifier.appear(index, distance = 24f) else Modifier)
                    .fillMaxWidth().softCard(MaterialTheme.shapes.medium).animateContentSize(Motion.settle())
                    .padding(horizontal = 12.dp, vertical = 8.dp),
            ) {
                val net = items.sumOf { if (it.type == TxnType.INCOME) it.amount else if (it.type == TxnType.EXPENSE) -it.amount else 0 }
                Row(Modifier.fillMaxWidth().padding(start = 6.dp, end = 6.dp, top = 8.dp, bottom = 2.dp), verticalAlignment = Alignment.CenterVertically) {
                    Text(dayLabel(day, vi), style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(1f))
                    if (net != 0L) Text(
                        money(net, signed = true), style = MaterialTheme.typography.labelLarge,
                        color = if (net > 0) Green else MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                items.forEach { t ->
                    key(t.id) {
                        if (onDelete == null) TxnRow(t, cats, wallets) { onOpenTxn(t) }
                        else SwipeToDelete({ onDelete(t) }) { TxnRow(t, cats, wallets) { onOpenTxn(t) } }
                    }
                }
            }
        }
    }
}

/**
 * A row you can swipe left to delete. The red behind it deepens and its bin grows as you pull, and turns solid
 * once letting go would delete. The row leaves the screen first, then [onDelete] runs (the caller offers Undo).
 */
@Composable
private fun SwipeToDelete(onDelete: () -> Unit, content: @Composable () -> Unit) {
    val state = rememberSwipeToDismissBoxState(positionalThreshold = { it * 0.4f })
    LaunchedEffect(state.currentValue) {
        if (state.currentValue == SwipeToDismissBoxValue.EndToStart) onDelete()
    }
    SwipeToDismissBox(
        state, enableDismissFromStartToEnd = false,
        backgroundContent = {
            val pulling = state.dismissDirection == SwipeToDismissBoxValue.EndToStart
            val armed = state.targetValue == SwipeToDismissBoxValue.EndToStart
            val tint by animateColorAsState(if (armed) Red else Red.copy(alpha = 0.16f), Motion.micro(), label = "swipeTint")
            // The bin swells while pulling and pops once armed.
            val size by animateFloatAsState(if (armed) 1.25f else 0.85f, Motion.bouncy(), label = "swipeBin")
            if (pulling) Box(Modifier.fillMaxSize().clip(RoundedCornerShape(14.dp)).background(tint), contentAlignment = Alignment.CenterEnd) {
                Icon(
                    Icons.Outlined.Delete, tr("Delete", "Xóa"), Modifier.padding(end = 20.dp).graphicsLayer { scaleX = size; scaleY = size },
                    tint = if (armed) Color.White else Red,
                )
            }
        },
    ) {
        // Opaque, so the red only shows in the strip the row has moved away from.
        Box(Modifier.background(MaterialTheme.colorScheme.surface)) { content() }
    }
}
