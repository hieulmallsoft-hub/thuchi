package com.sothuchi.app.ui.screens

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.sothuchi.app.data.Snapshot
import com.sothuchi.app.data.Txn
import com.sothuchi.app.data.TxnType
import com.sothuchi.app.domain.balances
import com.sothuchi.app.domain.budgetStatuses
import com.sothuchi.app.domain.byCategory
import com.sothuchi.app.domain.formatCompact
import com.sothuchi.app.domain.formatMoney
import com.sothuchi.app.domain.percentChange
import com.sothuchi.app.domain.summary
import androidx.compose.material.icons.filled.*
import androidx.compose.material.icons.outlined.Category
import androidx.compose.material.icons.outlined.Visibility
import androidx.compose.material.icons.outlined.VisibilityOff
import com.sothuchi.app.ui.theme.*
import com.sothuchi.app.ui.LocalVi
import com.sothuchi.app.ui.components.*
import com.sothuchi.app.ui.money
import com.sothuchi.app.ui.tr
import java.time.LocalDate
import java.time.LocalTime
import java.time.YearMonth

/** "Thứ Hai, 14 tháng 12" / "Monday, December 14". */
private fun longDate(d: LocalDate, vi: Boolean): String =
    if (vi) {
        val wd = listOf("Thứ Hai", "Thứ Ba", "Thứ Tư", "Thứ Năm", "Thứ Sáu", "Thứ Bảy", "Chủ Nhật")[d.dayOfWeek.value - 1]
        "$wd, ${d.dayOfMonth} tháng ${d.monthValue}"
    } else d.format(java.time.format.DateTimeFormatter.ofPattern("EEEE, MMMM d", java.util.Locale.ENGLISH))

@Composable
fun HomeScreen(
    data: Snapshot,
    hideAmounts: Boolean,
    onToggleHide: () -> Unit,
    onOpenTxn: (Txn) -> Unit,
    onSeeHistory: () -> Unit,
    onSeeStats: () -> Unit,
    onWallets: () -> Unit,
    onBudgets: () -> Unit,
    onCategories: () -> Unit,
    onNew: (TxnType) -> Unit,
) {
    val vi = LocalVi.current
    val ym = YearMonth.now()
    val bal = balances(data.wallets, data.txns)
    val total = data.wallets.filter { !it.archived }.sumOf { bal[it.id] ?: 0 }
    val month = summary(data.txns, ym)
    val cats = data.categories.associateBy { it.id }
    val wallets = data.wallets.associateBy { it.id }
    val fmt = { v: Long -> formatMoney(v, vi) }

    LazyColumn(
        Modifier.fillMaxSize(),
        contentPadding = PaddingValues(bottom = 24.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        // Greeting, then the balance as the one big thing on the page.
        item {
            Column(Modifier.padding(horizontal = 20.dp)) {
                Row(Modifier.appear(0).padding(top = 14.dp), verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        val hour = LocalTime.now().hour
                        Text(
                            when {
                                hour < 11 -> tr("Good morning", "Chào buổi sáng")
                                hour < 14 -> tr("Good afternoon", "Chào buổi trưa")
                                hour < 18 -> tr("Good afternoon", "Chào buổi chiều")
                                else -> tr("Good evening", "Chào buổi tối")
                            },
                            style = MaterialTheme.typography.titleMedium,
                        )
                        Text(longDate(LocalDate.now(), vi), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    IconButton(onClick = onToggleHide, Modifier.size(42.dp).softCard(CircleShape)) {
                        AnimatedContent(hideAmounts, transitionSpec = { (scaleIn() + fadeIn()) togetherWith (scaleOut() + fadeOut()) }, label = "eye") { h ->
                            Icon(
                                if (h) Icons.Outlined.VisibilityOff else Icons.Outlined.Visibility,
                                tr("Show or hide amounts", "Ẩn hoặc hiện số tiền"), Modifier.size(20.dp),
                            )
                        }
                    }
                }
                Column(Modifier.appear(1).fillMaxWidth().padding(top = 30.dp, bottom = 24.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(tr("Total balance", "Tổng số dư"), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    AnimatedAmount(total, fmt, style = MoneyDisplay, hidden = hideAmounts)
                    // Same stretch of last month (1st to today's date), so mid-month isn't compared with a whole month.
                    val today = LocalDate.now()
                    val prevSoFar = data.txns.filter {
                        it.type == TxnType.EXPENSE && YearMonth.from(it.date) == ym.minusMonths(1) && it.date.dayOfMonth <= today.dayOfMonth
                    }.sumOf { it.amount }
                    val change = percentChange(month.expense, prevSoFar)
                    if (change != null && !hideAmounts) {
                        Text(
                            (if (change > 0) tr("Spending up ", "Chi tiêu tăng ") else tr("Spending down ", "Chi tiêu giảm ")) +
                                "${kotlin.math.abs(change)}%" + tr(" vs last month", " so với cùng kỳ"),
                            style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
                Row(Modifier.appear(2)) {
                    QuickAction(Icons.Default.Remove, tr("Expense", "Chi tiền"), filled = true) { onNew(TxnType.EXPENSE) }
                    QuickAction(Icons.Default.Add, tr("Income", "Thu tiền")) { onNew(TxnType.INCOME) }
                    QuickAction(Icons.Default.SwapHoriz, tr("Transfer", "Chuyển ví")) { onNew(TxnType.TRANSFER) }
                    QuickAction(Icons.Outlined.Category, tr("Categories", "Danh mục"), onClick = onCategories)
                }
            }
        }

        // This month, in and out
        item {
            Row(Modifier.padding(horizontal = 20.dp).padding(top = 8.dp).appear(3).fillMaxWidth().softCard().height(IntrinsicSize.Min)) {
                FlowStat(tr("Income this month", "Thu tháng này"), month.income, Green, hideAmounts, Modifier.weight(1f))
                VerticalDivider(Modifier.padding(vertical = 14.dp), color = MaterialTheme.colorScheme.outlineVariant)
                FlowStat(tr("Spent this month", "Chi tháng này"), month.expense, MaterialTheme.colorScheme.onSurface, hideAmounts, Modifier.weight(1f))
            }
        }

        // Wallets, one quiet list
        item {
            SectionCard(Modifier.padding(horizontal = 20.dp).appear(4), padding = 16.dp) {
                SectionTitle(tr("Wallets", "Ví của bạn"), tr("Manage", "Quản lý"), onWallets)
                data.wallets.filter { !it.archived }.forEach { w ->
                    Row(
                        Modifier.fillMaxWidth().clip(MaterialTheme.shapes.small).clickable(onClick = onWallets).padding(vertical = 9.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        IconBubble(w.icon, 38.dp)
                        Spacer(Modifier.width(14.dp))
                        Text(w.name, style = MaterialTheme.typography.bodyLarge, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f))
                        Spacer(Modifier.width(8.dp))
                        AnimatedAmount(bal[w.id] ?: 0, fmt, style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.SemiBold, hidden = hideAmounts)
                    }
                }
            }
        }

        // Recent
        item {
            SectionCard(Modifier.padding(horizontal = 20.dp).appear(6), padding = 14.dp) {
                Box(Modifier.padding(start = 4.dp, top = 4.dp)) {
                    SectionTitle(tr("Recent", "Gần đây"), if (data.txns.isEmpty()) null else tr("See all", "Xem tất cả"), onSeeHistory)
                }
                if (data.txns.isEmpty()) {
                    EmptyState("✍️", tr("Tap + to record your first expense. It only takes a few seconds.", "Bấm + để ghi khoản chi đầu tiên. Chỉ mất vài giây thôi."))
                } else data.txns.take(6).forEachIndexed { i, t ->
                    Box(Modifier.appear(7 + i, distance = 16f)) { TxnRow(t, cats, wallets, hideAmounts) { onOpenTxn(t) } }
                }
            }
        }

        // Spending breakdown
        item {
            val shares = byCategory(data.txns, data.categories, ym, TxnType.EXPENSE)
            SectionCard(Modifier.padding(horizontal = 20.dp).appear(5)) {
                SectionTitle(tr("Spending this month", "Chi tiêu tháng này"), tr("Details", "Chi tiết"), onSeeStats)
                if (shares.isEmpty()) {
                    EmptyState("🧾", tr("No spending recorded this month yet.", "Tháng này chưa có khoản chi nào."))
                } else Row(verticalAlignment = Alignment.CenterVertically) {
                    DonutChart(
                        shares.map { calm(it.category?.color ?: 0xFF868E96) to it.total.toFloat() },
                        size = 124.dp, thickness = 14.dp,
                    ) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Text(tr("Spent", "Đã chi"), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            AnimatedAmount(month.expense, { formatCompact(it, vi) }, style = MaterialTheme.typography.titleMedium, hidden = hideAmounts)
                        }
                    }
                    Spacer(Modifier.width(20.dp))
                    Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        shares.take(4).forEach { s ->
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Box(Modifier.size(8.dp).clip(CircleShape).background(calm(s.category?.color ?: 0xFF868E96)))
                                Spacer(Modifier.width(10.dp))
                                Text(s.category?.name ?: "?", style = MaterialTheme.typography.bodySmall, modifier = Modifier.weight(1f), maxLines = 1, overflow = TextOverflow.Ellipsis)
                                Text("${(s.fraction * 100).toInt()}%", style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.SemiBold)
                            }
                        }
                    }
                }
            }
        }

        // Budgets
        item {
            val statuses = budgetStatuses(data.budgets, data.categories, data.txns, ym)
            SectionCard(Modifier.padding(horizontal = 20.dp).appear(5)) {
                SectionTitle(tr("Budgets", "Ngân sách"), if (statuses.isEmpty()) null else tr("All", "Tất cả"), onBudgets)
                if (statuses.isEmpty()) {
                    Row(
                        Modifier.fillMaxWidth().clip(MaterialTheme.shapes.small).clickable(onClick = onBudgets).padding(vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Box(Modifier.size(44.dp).clip(MaterialTheme.shapes.small).background(MaterialTheme.colorScheme.surfaceVariant), contentAlignment = Alignment.Center) {
                            Text("🎯", fontSize = 20.sp)
                        }
                        Spacer(Modifier.width(14.dp))
                        Text(
                            tr("Set a monthly limit and see how much is left.", "Đặt hạn mức mỗi tháng để biết còn tiêu được bao nhiêu."),
                            style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.weight(1f),
                        )
                        Spacer(Modifier.width(8.dp))
                        Icon(Icons.Default.Add, tr("Set", "Đặt"))
                    }
                } else statuses.take(3).forEach { s ->
                    Column(Modifier.padding(vertical = 8.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(s.category.icon, fontSize = 18.sp)
                            Spacer(Modifier.width(10.dp))
                            Text(s.category.name, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Medium, modifier = Modifier.weight(1f), maxLines = 1)
                            Text(
                                if (hideAmounts) "••••••" else if (s.over) tr("Over ", "Vượt ") + money(-s.left) else tr("Left ", "Còn ") + money(s.left),
                                style = MaterialTheme.typography.bodySmall,
                                color = if (s.over) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        Spacer(Modifier.height(8.dp))
                        Meter(s.fraction, calm(s.category.color))
                    }
                }
            }
        }
    }
}

/** One half of the "this month" card: a caption and its amount. */
@Composable
private fun FlowStat(label: String, amount: Long, color: Color, hidden: Boolean, modifier: Modifier = Modifier) {
    val vi = LocalVi.current
    Column(modifier.padding(16.dp)) {
        Text(label, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Spacer(Modifier.height(4.dp))
        AnimatedAmount(amount, { formatMoney(it, vi) }, style = MaterialTheme.typography.titleMedium, hidden = hidden, color = color)
    }
}

/** A round button with its name underneath. Only the most used one is filled. */
@Composable
private fun RowScope.QuickAction(icon: ImageVector, label: String, filled: Boolean = false, onClick: () -> Unit) {
    Column(
        Modifier.weight(1f).bounceClick(shape = MaterialTheme.shapes.medium, onClick = onClick).padding(vertical = 4.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Box(
            Modifier.size(56.dp).then(
                if (filled) Modifier.clip(CircleShape).background(MaterialTheme.colorScheme.primary) else Modifier.softCard(CircleShape),
            ),
            contentAlignment = Alignment.Center,
        ) { Icon(icon, null, Modifier.size(24.dp), tint = if (filled) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface) }
        Spacer(Modifier.height(8.dp))
        Text(label, style = MaterialTheme.typography.labelMedium, maxLines = 2, textAlign = TextAlign.Center, overflow = TextOverflow.Ellipsis)
    }
}
