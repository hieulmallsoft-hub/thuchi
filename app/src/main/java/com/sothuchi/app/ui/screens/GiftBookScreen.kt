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
import androidx.compose.foundation.background
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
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

private val GiveColor = Color(0xFFD9573F)
private val GetColor = Color(0xFF2E8B57)

private fun eventEmoji(e: GiftEvent) = when (e) {
    GiftEvent.WEDDING -> "💒"
    GiftEvent.FUNERAL -> "🕯️"
    GiftEvent.BABY -> "👶"
    GiftEvent.HOUSE -> "🏠"
    GiftEvent.BIRTHDAY -> "🎂"
    GiftEvent.OTHER -> "🎁"
}

/** The gift book: who was given to and who gave to me, for weddings, funerals and other occasions. Not part of the balances. */
@OptIn(androidx.compose.foundation.layout.ExperimentalLayoutApi::class, ExperimentalMaterial3Api::class)
@Composable
fun GiftBookScreen(gifts: List<Gift>, currency: String, onSave: (Gift) -> Unit, onDelete: (Gift) -> Unit, onBack: () -> Unit) {
    val vi = LocalVi.current
    // null: closed. A Gift with id 0 is a new one, with the same fields as an old one is an edit.
    var form by remember { mutableStateOf<Gift?>(null) }
    var adding by remember { mutableStateOf(false) }
    // Which gifts to list: all, only what I gave, or only what I received.
    var show by remember { mutableStateOf<Boolean?>(null) }
    var onlyEvent by remember { mutableStateOf<GiftEvent?>(null) }

    val shown = remember(gifts, show, onlyEvent) { gifts.filter { (show == null || it.given == show) && (onlyEvent == null || it.event == onlyEvent) } }
    val byPerson = remember(shown) {
        val latest = giftPeople(shown)
        shown.groupBy { it.person.trim().lowercase() }.values.sortedBy { group -> latest.indexOfFirst { it.equals(group.first().person.trim(), ignoreCase = true) } }
    }
    // Totals in the app's own money (gifts in another currency are listed but not added in).
    val inMain = gifts.filter { it.currency.isBlank() || it.currency == currency }
    val gaveTotal = inMain.filter { it.given }.sumOf { it.amount }
    val gotTotal = inMain.filter { !it.given }.sumOf { it.amount }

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
                    Text(tr("Gifts in your life", "Tiền mừng của bạn"), style = MaterialTheme.typography.titleMedium)
                    Text(
                        tr("Who you gave to, who gave to you. Not counted in your wallets.", "Mình mừng ai, ai mừng mình. Không tính vào số dư ví."),
                        style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Spacer(Modifier.height(12.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        GiftTotal(Modifier.weight(1f), "↑", tr("I gave", "Mình đã mừng"), moneyIn(gaveTotal, currency), GiveColor)
                        GiftTotal(Modifier.weight(1f), "↓", tr("I received", "Được mừng"), moneyIn(gotTotal, currency), GetColor)
                    }
                }
            }
            if (gifts.isNotEmpty()) {
                item {
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            FilterChip(selected = show == null, onClick = { show = null }, label = { Text(tr("All", "Tất cả")) })
                            FilterChip(selected = show == true, onClick = { show = true }, label = { Text(tr("I gave", "Mình mừng")) })
                            FilterChip(selected = show == false, onClick = { show = false }, label = { Text(tr("I received", "Được mừng")) })
                        }
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            GiftEvent.values().forEach { e ->
                                FilterChip(selected = onlyEvent == e, onClick = { onlyEvent = if (onlyEvent == e) null else e }, label = { Text(eventEmoji(e) + " " + eventName(e, vi)) })
                            }
                        }
                    }
                }
            }
            if (gifts.isEmpty()) item {
                EmptyState("🎁", tr("No gifts yet. Tap \"Record a gift\" after the next wedding or funeral.", "Chưa có ghi chép nào. Bấm \"Ghi mừng\" sau đám cưới hoặc đám hiếu tiếp theo."))
            } else if (byPerson.isEmpty()) item {
                Text(tr("Nothing matches this filter.", "Không có ghi chép nào khớp bộ lọc."), style = MaterialTheme.typography.bodyMedium, modifier = Modifier.padding(8.dp))
            }
            items(byPerson, key = { it.first().person.trim().lowercase() }) { group ->
                val sorted = group.sortedWith(compareByDescending<Gift> { it.date }.thenByDescending { it.createdAt })
                // The latest thing between us was them giving: time to give back.
                val owe = sorted.firstOrNull()?.takeIf { !it.given }
                val name = group.first().person.trim()
                SectionCard(padding = 14.dp) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Box(
                            Modifier.size(42.dp).clip(CircleShape).background(MaterialTheme.colorScheme.primary.copy(alpha = 0.14f)),
                            contentAlignment = Alignment.Center,
                        ) { Text(name.take(1).uppercase(), style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.Bold) }
                        Spacer(Modifier.width(12.dp))
                        Column(Modifier.weight(1f)) {
                            Text(name, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis)
                            Text(
                                tr("${group.size} times", "${group.size} lần"),
                                style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                    if (owe != null) {
                        Spacer(Modifier.height(8.dp))
                        Text(
                            "💌 " + tr("Time to give back: they gave ", "Nên đáp lễ: họ đã mừng ") + moneyIn(owe.amount, owe.currency),
                            style = MaterialTheme.typography.labelLarge, color = GiveColor,
                            modifier = Modifier.clip(RoundedCornerShape(50)).background(GiveColor.copy(alpha = 0.10f)).padding(horizontal = 12.dp, vertical = 6.dp),
                        )
                    }
                    Spacer(Modifier.height(4.dp))
                    sorted.forEach { g ->
                        Row(
                            Modifier.fillMaxWidth().clip(MaterialTheme.shapes.small).clickable { form = g }.padding(vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            IconBubble(eventEmoji(g.event), 38.dp)
                            Spacer(Modifier.width(12.dp))
                            Column(Modifier.weight(1f)) {
                                Text(eventName(g.event, vi), style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Medium)
                                Text(
                                    (if (g.given) tr("I gave", "Mình mừng") else tr("Received", "Được mừng")) + " · " + dayLabel(g.date, vi) +
                                        (if (g.note.isNotBlank()) " · " + g.note else ""),
                                    style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1, overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis,
                                )
                            }
                            Text(
                                (if (g.given) "↑ " else "↓ ") + moneyIn(g.amount, g.currency),
                                style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold, color = if (g.given) GiveColor else GetColor,
                            )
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
private fun GiftTotal(modifier: Modifier, arrow: String, label: String, value: String, color: Color) {
    Column(modifier.clip(MaterialTheme.shapes.medium).background(color.copy(alpha = 0.10f)).padding(12.dp)) {
        Text("$arrow $label", style = MaterialTheme.typography.labelMedium, color = color, fontWeight = FontWeight.SemiBold)
        Text(value, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, maxLines = 1)
    }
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

    ModalBottomSheet(onDismissRequest = onDismiss, sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true), containerColor = MaterialTheme.colorScheme.surface) {
        Column(
            Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).imePadding().navigationBarsPadding().padding(horizontal = 20.dp).padding(bottom = 16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Text(if (existing == null) tr("Record a gift", "Ghi mừng") else tr("Edit", "Sửa"), style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
            PillToggle(listOf(true to tr("I gave", "Mình mừng"), false to tr("I received", "Được mừng")), given, { given = it })
            OutlinedTextField(
                value = name, onValueChange = { name = it },
                label = { Text(tr("Who?", "Của ai?")) }, singleLine = true, modifier = Modifier.fillMaxWidth(),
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
                    other?.let { g ->
                        Text(
                            (if (given) tr("They gave you last time: ", "Lần trước họ mừng bạn: ") else tr("You gave them last time: ", "Lần trước bạn mừng họ: ")) +
                                moneyIn(g.amount, g.currency) + " · " + eventName(g.event, vi),
                            style = MaterialTheme.typography.bodySmall,
                        )
                        TextButton(onClick = { amount = g.amount }) { Text(tr("Give the same amount", "Mừng lại bằng số này")) }
                    }
                    last?.let { g ->
                        Text(
                            (if (given) tr("Last time you gave: ", "Lần trước bạn mừng: ") else tr("Last time they gave: ", "Lần trước họ mừng: ")) +
                                moneyIn(g.amount, g.currency) + " · " + eventName(g.event, vi),
                            style = MaterialTheme.typography.bodySmall,
                        )
                    }
                }
            }
            Text(tr("Occasion", "Dịp"), style = MaterialTheme.typography.labelLarge)
            FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                GiftEvent.values().forEach { e ->
                    FilterChip(selected = event == e, onClick = { event = e }, label = { Text(eventEmoji(e) + " " + eventName(e, vi)) })
                }
            }
            MoneyField(amount, { amount = it }, tr("Amount", "Số tiền"), Modifier.fillMaxWidth())
            // The sums people usually give.
            if (currency == "VND") {
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    listOf(100_000L, 200_000L, 300_000L, 500_000L, 1_000_000L, 2_000_000L).forEach { v ->
                        AssistChip(onClick = { amount = v }, label = { Text(moneyIn(v, currency)) })
                    }
                }
            }
            TextButton(onClick = { showDate = true }) { Text("📅  " + dayLabel(date, vi)) }
            OutlinedTextField(
                value = note, onValueChange = { note = it },
                label = { Text(tr("Note", "Ghi chú")) }, modifier = Modifier.fillMaxWidth(),
            )
            Button(
                enabled = canSave, modifier = Modifier.fillMaxWidth().height(52.dp),
                onClick = {
                    onSave(Gift(
                        id = existing?.id ?: 0, person = name.trim(), given = given, amount = amount,
                        currency = existing?.currency?.ifBlank { currency } ?: currency, event = event, date = date,
                        note = note.trim(), createdAt = existing?.createdAt ?: System.currentTimeMillis(),
                    ))
                    onDismiss()
                },
            ) { Text(tr("Save", "Lưu")) }
            if (existing != null) {
                TextButton(onClick = { onDelete(existing); onDismiss() }, modifier = Modifier.align(Alignment.CenterHorizontally)) {
                    Text(tr("Delete", "Xóa"), color = MaterialTheme.colorScheme.error)
                }
            }
        }
    }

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
