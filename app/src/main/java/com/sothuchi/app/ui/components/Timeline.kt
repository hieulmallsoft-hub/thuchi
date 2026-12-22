package com.sothuchi.app.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.sothuchi.app.data.Category
import com.sothuchi.app.data.Txn
import com.sothuchi.app.data.TxnType
import com.sothuchi.app.data.Wallet
import com.sothuchi.app.l10n.L10n
import com.sothuchi.app.ui.money
import com.sothuchi.app.ui.theme.calm
import com.sothuchi.app.ui.tr
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter

/**
 * Recent entries as a timeline: one header per day (with that day's net), then each entry with its time on the left
 * and a soft, category-coloured bubble on the right. Newest day first.
 */
@Composable
fun DayTimeline(
    txns: List<Txn>,
    categories: Map<Long, Category>,
    wallets: Map<Long, Wallet>,
    hidden: Boolean,
    onOpen: (Txn) -> Unit,
) {
    val byDay = txns.groupBy { it.date }.toSortedMap(compareByDescending<LocalDate> { it })
    Column {
        byDay.forEach { (day, list) ->
            TimelineDay(day, list, categories, wallets, hidden, onOpen = onOpen)
            Spacer(Modifier.height(10.dp))
        }
    }
}

/**
 * One day of the timeline: its header, then each entry. [wrap] lets a screen add behaviour to each row (such as
 * swipe to delete) without the row knowing about it.
 */
@Composable
fun TimelineDay(
    day: LocalDate,
    list: List<Txn>,
    categories: Map<Long, Category>,
    wallets: Map<Long, Wallet>,
    hidden: Boolean,
    onOpen: (Txn) -> Unit,
    wrap: (@Composable (Txn, @Composable () -> Unit) -> Unit)? = null,
) {
    DayHeader(day, list, hidden)
    list.forEach { t ->
        val row: @Composable () -> Unit = { TimelineRow(t, categories, wallets, hidden) { onOpen(t) } }
        if (wrap == null) row() else wrap(t, row)
    }
}

@Composable
fun DayHeader(day: LocalDate, list: List<Txn>, hidden: Boolean) {
    // Transfers move money between wallets, so they do not count toward the day's net.
    val income = list.filter { it.type == TxnType.INCOME }.sumOf { it.amount }
    val expense = list.filter { it.type == TxnType.EXPENSE }.sumOf { it.amount }
    Row(
        Modifier.fillMaxWidth().padding(top = 8.dp, bottom = 4.dp, start = 4.dp, end = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            day.format(DateTimeFormatter.ofPattern("d MMM · EEE", L10n.locale)),
            style = MaterialTheme.typography.labelLarge,
            fontWeight = FontWeight.SemiBold,
            color = MaterialTheme.colorScheme.onSurface,
            modifier = Modifier.weight(1f),
        )
        Text(
            if (hidden) "•••" else "+${money(income)}  −${money(expense)}",
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

@Composable
private fun TimelineRow(
    t: Txn,
    categories: Map<Long, Category>,
    wallets: Map<Long, Wallet>,
    hidden: Boolean,
    onClick: () -> Unit,
) {
    val cat = t.categoryId?.let { categories[it] }
    val isTransfer = t.type == TxnType.TRANSFER
    val title = if (isTransfer) tr("Transfer", "Chuyển tiền") else cat?.name ?: tr("Uncategorized", "Chưa phân loại")
    val icon = if (isTransfer) "🔁" else cat?.icon ?: "❔"
    val tint = if (isTransfer) 0xFF9AA0A6 else cat?.color ?: 0xFF868E96
    val sub = wallets[t.walletId]?.name ?: "?"
    val time = Instant.ofEpochMilli(t.createdAt).atZone(ZoneId.systemDefault()).toLocalTime()
        .format(DateTimeFormatter.ofPattern("HH:mm"))

    Row(
        Modifier.fillMaxWidth().padding(vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            time,
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.width(44.dp),
        )
        Row(
            Modifier
                .weight(1f)
                .clip(RoundedCornerShape(22.dp))
                .background(calm(tint).copy(alpha = 0.22f))
                .clickable(onClick = onClick)
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(icon, fontSize = 22.sp)
            Spacer(Modifier.width(10.dp))
            Column(Modifier.weight(1f)) {
                Text(
                    title,
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.Medium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    if (t.note.isNotBlank()) "$sub · ${t.note}" else sub,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            Spacer(Modifier.width(8.dp))
            AmountText(t.type, t.amount, hidden = hidden)
        }
    }
}
