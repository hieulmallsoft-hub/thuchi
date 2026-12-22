package com.sothuchi.app.ui.screens

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import com.sothuchi.app.ui.components.appear
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material3.*
import com.sothuchi.app.ui.components.softCard
import androidx.compose.foundation.clickable
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.sothuchi.app.data.Category
import com.sothuchi.app.data.Snapshot
import com.sothuchi.app.data.TxnType
import com.sothuchi.app.domain.BudgetStatus
import com.sothuchi.app.domain.budgetStatuses
import com.sothuchi.app.ui.LocalVi
import com.sothuchi.app.ui.components.*
import com.sothuchi.app.ui.money
import com.sothuchi.app.ui.monthLabel
import com.sothuchi.app.ui.theme.Green
import com.sothuchi.app.ui.theme.calm
import com.sothuchi.app.ui.tr
import java.time.LocalDate
import java.time.YearMonth

/** Monthly spending limits per category, and how this month is going against them. */
@Composable
fun BudgetsScreen(data: Snapshot, onSet: (categoryId: Long, limit: Long) -> Unit, onBack: () -> Unit) {
    val vi = LocalVi.current
    val ym = YearMonth.now()
    val statuses = budgetStatuses(data.budgets, data.categories, data.txns, ym)
    var editing by remember { mutableStateOf<Category?>(null) }
    var adding by remember { mutableStateOf(false) }
    val daysLeft = ym.lengthOfMonth() - LocalDate.now().dayOfMonth + 1

    Scaffold(
        topBar = { BackTopBar(tr("Budgets", "Ngân sách"), onBack) },
        floatingActionButton = {
            ExtendedFloatingActionButton(onClick = { adding = true }, icon = { Icon(Icons.Default.Add, tr("New budget", "Thêm ngân sách")) }, text = { Text(tr("New budget", "Thêm ngân sách")) }, containerColor = MaterialTheme.colorScheme.primary, contentColor = MaterialTheme.colorScheme.onPrimary, shape = androidx.compose.foundation.shape.CircleShape)
        },
        containerColor = MaterialTheme.colorScheme.background,
    ) { pad ->
        LazyColumn(Modifier.padding(pad), contentPadding = PaddingValues(20.dp, 4.dp, 20.dp, 110.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            item {
                val limit = statuses.sumOf { it.limit }
                val spent = statuses.sumOf { it.spent }
                HeroCard {
                    Text(monthLabel(ym, vi), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    if (statuses.isEmpty()) {
                        Spacer(Modifier.height(8.dp))
                        Text(tr("No budgets yet", "Chưa có ngân sách"), style = MaterialTheme.typography.titleLarge)
                        Spacer(Modifier.height(4.dp))
                        Text(tr("Add one for the categories you want to keep an eye on.", "Thêm cho những danh mục bạn muốn kiểm soát."), style = MaterialTheme.typography.bodyMedium)
                        Spacer(Modifier.height(12.dp))
                        Button(onClick = { adding = true }) {
                            Icon(Icons.Default.Add, null); Spacer(Modifier.width(6.dp)); Text(tr("New budget", "Thêm ngân sách"))
                        }
                    } else {
                        Text(money(spent) + " / " + money(limit), style = MaterialTheme.typography.titleLarge)
                        Spacer(Modifier.height(10.dp))
                        Meter(if (limit > 0) spent.toFloat() / limit else 0f, MaterialTheme.colorScheme.primary)
                        Spacer(Modifier.height(10.dp))
                        val left = limit - spent
                        Text(
                            if (left >= 0) tr("You can still spend ", "Còn được tiêu ") + money(left) + tr(" · about ", " · khoảng ") + money(left / daysLeft) + tr("/day", "/ngày")
                            else tr("Over budget by ", "Đã vượt ") + money(-left),
                            style = MaterialTheme.typography.bodySmall,
                        )
                    }
                }
            }
            itemsIndexed(statuses, key = { _, s -> s.category.id }) { i, s -> Box(Modifier.appear(i + 1).animateItem()) { BudgetRow(s) { editing = s.category } } }
        }
    }

    if (adding) {
        val free = data.categories.filter { c -> c.type == TxnType.EXPENSE && !c.archived && data.budgets.none { it.categoryId == c.id } }
        BudgetDialog(null, free, 0, onDismiss = { adding = false }) { id, limit -> onSet(id, limit); adding = false }
    }
    editing?.let { c ->
        BudgetDialog(c, listOf(c), data.budgets.firstOrNull { it.categoryId == c.id }?.monthlyLimit ?: 0, onDismiss = { editing = null }) { id, limit ->
            onSet(id, limit); editing = null
        }
    }
}

@Composable
private fun BudgetRow(s: BudgetStatus, onClick: () -> Unit) {
    Column(Modifier.fillMaxWidth().softCard(MaterialTheme.shapes.medium).clickable(onClick = onClick)) {
        Column(Modifier.padding(14.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                IconBubble(s.category.icon, 38.dp, s.category.color)
                Spacer(Modifier.width(12.dp))
                Column(Modifier.weight(1f)) {
                    Text(s.category.name, fontWeight = FontWeight.Medium)
                    Text(money(s.spent) + " / " + money(s.limit), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                Text(
                    if (s.over) tr("Over ", "Vượt ") + money(-s.left) else tr("Left ", "Còn ") + money(s.left),
                    style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold,
                    color = if (s.over) MaterialTheme.colorScheme.error else if (s.fraction > 0.85f) com.sothuchi.app.ui.theme.Amber else Green,
                )
            }
            Spacer(Modifier.height(10.dp))
            Meter(s.fraction, calm(s.category.color))
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun BudgetDialog(
    category: Category?,
    choices: List<Category>,
    current: Long,
    onDismiss: () -> Unit,
    onSave: (Long, Long) -> Unit,
) {
    var picked by remember { mutableStateOf(category ?: choices.firstOrNull()) }
    var limit by remember { mutableStateOf(current) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (category == null) tr("New budget", "Thêm ngân sách") else category.icon.glyph() + " " + category.name) },
        text = {
            Column {
                if (choices.isEmpty()) {
                    Text(tr("Every spending category already has a budget.", "Mọi danh mục chi đã có ngân sách."))
                    return@Column
                }
                // Every category on screen at once: a closed drop-down was easy to miss.
                if (category == null) {
                    Text(tr("Category", "Danh mục"), style = MaterialTheme.typography.labelLarge)
                    Spacer(Modifier.height(6.dp))
                    FlowRow(
                        Modifier.heightIn(max = 260.dp).verticalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        choices.forEach { c -> ChoicePill("${c.icon.glyph()} ${c.name}", picked?.id == c.id) { picked = c } }
                    }
                }
                Spacer(Modifier.height(10.dp))
                MoneyField(limit, { limit = it }, tr("Limit per month", "Hạn mức mỗi tháng"), Modifier.fillMaxWidth())
            }
        },
        confirmButton = {
            TextButton(enabled = picked != null && limit > 0, onClick = { picked?.let { onSave(it.id, limit) } }) { Text(tr("Save", "Lưu")) }
        },
        dismissButton = {
            Row {
                if (category != null) TextButton(onClick = { onSave(category.id, 0) }) { Text(tr("Remove", "Bỏ"), color = MaterialTheme.colorScheme.error) }
                TextButton(onClick = onDismiss) { Text(tr("Cancel", "Hủy")) }
            }
        },
    )
}
