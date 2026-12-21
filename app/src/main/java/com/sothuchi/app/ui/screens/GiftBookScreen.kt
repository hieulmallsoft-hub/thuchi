package com.sothuchi.app.ui.screens

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.clickable
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.sothuchi.app.data.Gift
import com.sothuchi.app.data.GiftEvent
import com.sothuchi.app.domain.giftHint
import com.sothuchi.app.domain.giftPeople
import com.sothuchi.app.ui.LocalVi
import com.sothuchi.app.ui.components.*
import com.sothuchi.app.ui.dayLabel
import com.sothuchi.app.ui.moneyIn
import com.sothuchi.app.ui.tr
import java.time.LocalDate
import java.time.ZoneId

/** The gift book: who was given to and who gave to me, for weddings, funerals and other occasions. Not part of the balances. */
@OptIn(androidx.compose.foundation.layout.ExperimentalLayoutApi::class, ExperimentalMaterial3Api::class)
@Composable
fun GiftBookScreen(gifts: List<Gift>, currency: String, onSave: (Gift) -> Unit, onDelete: (Gift) -> Unit, onBack: () -> Unit) {
    val vi = LocalVi.current
    // null: closed. A Gift with id 0 is a new one, with the same fields as an old one is an edit.
    var form by remember { mutableStateOf<Gift?>(null) }
    var adding by remember { mutableStateOf(false) }
    val byPerson = remember(gifts) {
        val latest = giftPeople(gifts)
        gifts.groupBy { it.person.trim().lowercase() }.values.sortedBy { group -> latest.indexOfFirst { it.equals(group.first().person.trim(), ignoreCase = true) } }
    }

    Scaffold(
        topBar = { BackTopBar(tr("Gift book", "Sổ mừng"), onBack) },
        floatingActionButton = {
            ExtendedFloatingActionButton(
                onClick = { adding = true },
                icon = { Icon(Icons.Default.Add, null) },
                text = { Text(tr("Record a gift", "Ghi mừng")) },
                containerColor = MaterialTheme.colorScheme.primary, contentColor = MaterialTheme.colorScheme.onPrimary,
                shape = CircleShape,
            )
        },
        containerColor = MaterialTheme.colorScheme.background,
    ) { pad ->
        LazyColumn(Modifier.padding(pad), contentPadding = PaddingValues(20.dp, 4.dp, 20.dp, 110.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            item {
                HeroCard {
                    Text(tr("Who gave what, and when", "Ai mừng gì, lúc nào"), style = MaterialTheme.typography.titleLarge)
                    Spacer(Modifier.height(4.dp))
                    Text(
                        tr("Keep the amounts you gave and received. When it's time to give back, the last amount is right here.",
                            "Ghi số tiền mình đã mừng và đã nhận. Đến lúc đáp lễ, số lần trước hiện ngay ở đây."),
                        style = MaterialTheme.typography.bodyMedium,
                    )
                }
            }
            if (byPerson.isEmpty()) item {
                Text(
                    tr("No gifts yet. Tap \"Record a gift\" after the next wedding or funeral.", "Chưa có ghi chép nào. Bấm \"Ghi mừng\" sau đám cưới hoặc đám hiếu tiếp theo."),
                    style = MaterialTheme.typography.bodyMedium, modifier = Modifier.padding(horizontal = 8.dp, vertical = 12.dp),
                )
            }
            items(byPerson, key = { it.first().person.trim().lowercase() }) { group ->
                SectionCard(padding = 14.dp) {
                    Text(group.first().person.trim(), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                    group.forEach { g ->
                        Row(
                            Modifier.fillMaxWidth().clickable { form = g }.padding(vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Column(Modifier.weight(1f)) {
                                Text(
                                    (if (g.given) tr("I gave", "Mình mừng") else tr("Received", "Được mừng")) + " · " + eventName(g.event, vi),
                                    style = MaterialTheme.typography.bodyMedium,
                                )
                                Text(dayLabel(g.date, vi), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                            Text(moneyIn(g.amount, g.currency), style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold)
                        }
                    }
                }
            }
        }
    }

    if (adding) GiftForm(null, gifts, currency, onSave, onDelete, onDismiss = { adding = false })
    form?.let { GiftForm(it, gifts, currency, onSave, onDelete, onDismiss = { form = null }) }
}

@Composable
private fun eventName(e: GiftEvent, vi: Boolean): String = when (e) {
    GiftEvent.WEDDING -> tr("Wedding", "Đám cưới")
    GiftEvent.FUNERAL -> tr("Funeral", "Đám hiếu")
    GiftEvent.BABY -> tr("New baby", "Sinh con")
    GiftEvent.HOUSE -> tr("New home", "Tân gia")
    GiftEvent.BIRTHDAY -> tr("Birthday", "Sinh nhật")
    GiftEvent.OTHER -> tr("Other", "Khác")
}

/** Form for one gift. [existing] is null for a new one; editing keeps its id, currency and creation time. */
@OptIn(androidx.compose.foundation.layout.ExperimentalLayoutApi::class, ExperimentalMaterial3Api::class)
@Composable
private fun GiftForm(
    existing: Gift?, gifts: List<Gift>, currency: String,
    onSave: (Gift) -> Unit, onDelete: (Gift) -> Unit, onDismiss: () -> Unit,
) {
    val vi = LocalVi.current
    var given by remember { mutableStateOf(existing?.given ?: true) }
    var name by remember { mutableStateOf(existing?.person.orEmpty()) }
    var amount by remember { mutableStateOf(existing?.amount ?: 0L) }
    var event by remember { mutableStateOf(existing?.event ?: GiftEvent.WEDDING) }
    var date by remember { mutableStateOf(existing?.date ?: LocalDate.now()) }
    var note by remember { mutableStateOf(existing?.note.orEmpty()) }
    var showDate by remember { mutableStateOf(false) }

    val hint = remember(name, gifts) { giftHint(name, gifts) }
    val suggestions = remember(gifts) { giftPeople(gifts) }.filter { it.isNotBlank() && !it.equals(name.trim(), ignoreCase = true) }.take(6)
    val canSave = name.isNotBlank() && amount > 0

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (existing == null) tr("Record a gift", "Ghi mừng") else tr("Edit", "Sửa")) },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(selected = given, onClick = { given = true }, label = { Text(tr("I gave", "Mình mừng")) })
                    FilterChip(selected = !given, onClick = { given = false }, label = { Text(tr("I received", "Được mừng")) })
                }
                OutlinedTextField(
                    value = name, onValueChange = { name = it },
                    label = { Text(tr("Name", "Tên người")) }, singleLine = true, modifier = Modifier.fillMaxWidth(),
                )
                if (suggestions.isNotEmpty() && name.isBlank()) {
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        suggestions.forEach { s -> AssistChip(onClick = { name = s }, label = { Text(s) }) }
                    }
                }
                val last = if (given) hint.lastGiven else hint.lastReceived
                val other = if (given) hint.lastReceived else hint.lastGiven
                if (name.isNotBlank() && (last != null || other != null)) {
                    SectionCard(padding = 12.dp) {
                        last?.let { g ->
                            Text(
                                tr("Last time you gave", "Lần trước bạn mừng") + ": " + moneyIn(g.amount, g.currency) + " · " + eventName(g.event, vi),
                                style = MaterialTheme.typography.bodySmall,
                            )
                            TextButton(onClick = { amount = g.amount }) { Text(tr("Use this amount", "Dùng số này")) }
                        }
                        other?.let { g ->
                            Text(
                                (if (given) tr("They gave you", "Người ấy mừng bạn") else tr("You gave them", "Bạn đã mừng người ấy")) + ": " +
                                    moneyIn(g.amount, g.currency) + " · " + eventName(g.event, vi),
                                style = MaterialTheme.typography.bodySmall,
                            )
                        }
                    }
                }
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    GiftEvent.values().forEach { e ->
                        FilterChip(selected = event == e, onClick = { event = e }, label = { Text(eventName(e, vi)) })
                    }
                }
                MoneyField(amount, { amount = it }, tr("Amount", "Số tiền"), Modifier.fillMaxWidth())
                TextButton(onClick = { showDate = true }) { Text(dayLabel(date, vi)) }
                OutlinedTextField(
                    value = note, onValueChange = { note = it },
                    label = { Text(tr("Note", "Ghi chú")) }, modifier = Modifier.fillMaxWidth(),
                )
                if (existing != null) {
                    TextButton(onClick = { onDelete(existing); onDismiss() }) { Text(tr("Delete", "Xóa"), color = MaterialTheme.colorScheme.error) }
                }
            }
        },
        confirmButton = {
            TextButton(enabled = canSave, onClick = {
                onSave(Gift(
                    id = existing?.id ?: 0, person = name.trim(), given = given, amount = amount,
                    currency = existing?.currency?.ifBlank { currency } ?: currency, event = event, date = date,
                    note = note.trim(), createdAt = existing?.createdAt ?: System.currentTimeMillis(),
                ))
                onDismiss()
            }) { Text(tr("Save", "Lưu")) }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text(tr("Cancel", "Hủy")) } },
    )

    if (showDate) {
        val state = rememberDatePickerState(initialSelectedDateMillis = date.atStartOfDay(ZoneId.of("UTC")).toInstant().toEpochMilli())
        DatePickerDialog(
            onDismissRequest = { showDate = false },
            confirmButton = {
                TextButton(onClick = {
                    state.selectedDateMillis?.let { date = java.time.Instant.ofEpochMilli(it).atZone(ZoneId.of("UTC")).toLocalDate() }
                    showDate = false
                }) { Text(tr("OK", "Chọn")) }
            },
        ) { DatePicker(state) }
    }
}
