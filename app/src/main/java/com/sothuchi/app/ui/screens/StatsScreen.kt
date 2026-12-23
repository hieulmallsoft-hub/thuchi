package com.sothuchi.app.ui.screens

import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.ui.input.pointer.pointerInput
import com.sothuchi.app.domain.Achievement
import com.sothuchi.app.domain.daysWithEntries
import com.sothuchi.app.domain.savingOf
import com.sothuchi.app.domain.treeStage
import com.sothuchi.app.ui.fx.AchievementBadge
import com.sothuchi.app.ui.fx.FinancialTree
import com.sothuchi.app.ui.fx.PageFlip
import com.sothuchi.app.ui.fx.PawCalendar
import com.sothuchi.app.ui.fx.SavingsJar
import com.sothuchi.app.ui.fx.achievementText
import com.sothuchi.app.ui.motion.LocalReduceMotion
import com.sothuchi.app.ui.MASKED
import com.sothuchi.app.ui.LocalHideAmounts
import androidx.compose.animation.core.tween
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.Animatable
import com.sothuchi.app.ui.motion.Motion
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.sothuchi.app.data.Snapshot
import com.sothuchi.app.data.TxnType
import com.sothuchi.app.domain.byCategory
import com.sothuchi.app.domain.dailyTotals
import com.sothuchi.app.domain.formatCompact
import com.sothuchi.app.domain.percentChange
import com.sothuchi.app.domain.summary
import com.sothuchi.app.ui.LocalVi
import com.sothuchi.app.ui.components.*
import com.sothuchi.app.ui.money
import com.sothuchi.app.ui.theme.Green
import com.sothuchi.app.ui.theme.calm
import com.sothuchi.app.ui.theme.Red
import com.sothuchi.app.ui.theme.typeColor
import com.sothuchi.app.ui.tr
import java.time.LocalDate
import java.time.YearMonth

/** Where the money went in a month: by category, by day, and against previous months. */
@Composable
fun StatsScreen(data: Snapshot, unlocked: Set<String> = emptySet(), onCategory: (categoryId: Long?, month: YearMonth) -> Unit) {
    val vi = LocalVi.current
    val cur = com.sothuchi.app.ui.LocalCurrency.current
    val dec = com.sothuchi.app.domain.fractionDigits(cur)
    var ym by rememberSaveable { mutableStateOf(YearMonth.now()) }
    var type by rememberSaveable { mutableStateOf(TxnType.EXPENSE) }
    // The entrance of the cards plays once; turning to another month only turns the page.
    val first = remember { ym }
    var flipped by remember { mutableStateOf(false) }
    LaunchedEffect(ym) { if (ym != first) flipped = true }
    var drag by remember { mutableStateOf(0f) }

    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 20.dp).padding(bottom = 24.dp)
            .pointerInput(Unit) {
                detectHorizontalDragGestures(
                    onDragStart = { drag = 0f },
                    onDragEnd = {
                        // Swipe left for the next month, right for the one before.
                        if (drag < -120f) ym = ym.plusMonths(1) else if (drag > 120f) ym = ym.minusMonths(1)
                        drag = 0f
                    },
                    onDragCancel = { drag = 0f },
                ) { _, amount -> drag += amount }
            },
    ) {
        ScreenTitle(tr("Reports", "Thống kê")) { MonthSwitcher(ym, { ym = it }) }
        PillToggle(listOf(TxnType.EXPENSE to tr("Spending", "Chi tiêu"), TxnType.INCOME to tr("Income", "Thu nhập")), type, { type = it })
        Spacer(Modifier.height(16.dp))
        CompositionLocalProvider(LocalReduceMotion provides (LocalReduceMotion.current || flipped)) {
            PageFlip(ym, { from, to -> to > from }) { m -> StatsMonth(data, m, type, onCategory) }
        }
        Spacer(Modifier.height(14.dp))
        SectionCard {
            SectionTitle(tr("Badges", "Huy hiệu"))
            Row(horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                Achievement.entries.forEach { a ->
                    Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.weight(1f)) {
                        AchievementBadge(a, a.id in unlocked)
                        Text(achievementText(a).title, style = MaterialTheme.typography.labelSmall, textAlign = androidx.compose.ui.text.style.TextAlign.Center, modifier = Modifier.padding(top = 4.dp))
                    }
                }
            }
        }
        Spacer(Modifier.height(14.dp))
        BannerAdCard()
    }
}

@Composable
private fun StatsMonth(data: Snapshot, ym: YearMonth, type: TxnType, onCategory: (categoryId: Long?, month: YearMonth) -> Unit) {
    val vi = LocalVi.current
    val cur = com.sothuchi.app.ui.LocalCurrency.current
    val dec = com.sothuchi.app.domain.fractionDigits(cur)
    val shares = byCategory(data.txns, data.categories, ym, type)
    val sum = summary(data.txns, ym)
    val total = if (type == TxnType.EXPENSE) sum.expense else sum.income
    // For the current month compare with the same days of last month; past months compare whole months.
    val cutoff = if (ym == YearMonth.now()) LocalDate.now().dayOfMonth else 31
    val prevTotal = data.txns.filter { it.type == type && YearMonth.from(it.date) == ym.minusMonths(1) && it.date.dayOfMonth <= cutoff }.sumOf { it.amount }
    val change = percentChange(total, prevTotal)
    Column {
        HeroCard(Modifier.appear(0)) {
            Text(tr("Net this month", "Chênh lệch tháng"), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            AnimatedAmount(
                sum.net, { com.sothuchi.app.domain.formatMoney(it, vi, signed = true, code = cur) },
                style = MaterialTheme.typography.headlineMedium,
            )
            Spacer(Modifier.height(14.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                listOf(
                    tr("Income", "Thu nhập") to sum.income,
                    tr("Spending", "Chi tiêu") to sum.expense,
                ).forEach { (label, value) ->
                    Column(Modifier.weight(1f).clip(MaterialTheme.shapes.medium).background(MaterialTheme.colorScheme.surfaceVariant).padding(12.dp)) {
                        Text(label, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Text(money(value), style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                    }
                }
            }
        }
        Spacer(Modifier.height(14.dp))

        SectionCard(Modifier.appear(1)) {
            if (shares.isEmpty()) {
                EmptyState("📊", tr("Nothing recorded for this month.", "Tháng này chưa có dữ liệu."))
            } else {
                Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
                    DonutChart(shares.map { calm(it.category?.color ?: 0xFF868E96) to it.total.toFloat() }, size = 184.dp, thickness = 16.dp) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Text(if (type == TxnType.EXPENSE) tr("Spent", "Đã chi") else tr("Earned", "Đã thu"), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            AnimatedAmount(total, { formatCompact(it, vi, dec) }, fontWeight = FontWeight.Bold, fontSize = 22.sp)
                            change?.let {
                                val up = it > 0
                                // More spending is bad news, more income good news.
                                val good = if (type == TxnType.EXPENSE) !up else up
                                Text(
                                    (if (up) "▲ " else if (it < 0) "▼ " else "") + "${kotlin.math.abs(it)}%",
                                    style = MaterialTheme.typography.labelMedium, color = if (it == 0) MaterialTheme.colorScheme.onSurfaceVariant else if (good) Green else Red,
                                )
                            }
                        }
                    }
                }
                change?.let {
                    Text(
                        if (ym == YearMonth.now()) tr("vs same days last month", "so với cùng kỳ tháng trước") else tr("vs last month", "so với tháng trước"), style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.align(Alignment.CenterHorizontally).padding(top = 4.dp),
                    )
                }
                Spacer(Modifier.height(12.dp))
                shares.forEachIndexed { i, s ->
                    Row(
                        Modifier.appear(i, distance = 18f).fillMaxWidth().clip(MaterialTheme.shapes.medium).clickable { onCategory(s.category?.id, ym) }.padding(vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        IconBubble(s.category?.icon ?: "❔", 36.dp, s.category?.color)
                        Spacer(Modifier.width(10.dp))
                        Column(Modifier.weight(1f)) {
                            Row {
                                Text(s.category?.name ?: tr("Uncategorized", "Chưa phân loại"), style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f), maxLines = 1, overflow = TextOverflow.Ellipsis)
                                Text(money(s.total), style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold)
                            }
                            Spacer(Modifier.height(4.dp))
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Meter(s.fraction, calm(s.category?.color ?: 0xFF868E96), Modifier.weight(1f))
                                Text(" ${(s.fraction * 100).let { if (it < 1 && it > 0) "<1" else it.toInt().toString() }}%", style = MaterialTheme.typography.labelSmall, modifier = Modifier.width(44.dp))
                            }
                        }
                    }
                }
            }
        }
        Spacer(Modifier.height(14.dp))

        SectionCard(Modifier.appear(2)) {
            val days = dailyTotals(data.txns, ym, type)
            val today = LocalDate.now()
            val elapsed = if (ym == YearMonth.from(today)) today.dayOfMonth else ym.lengthOfMonth()
            SectionTitle(tr("By day", "Theo ngày"))
            DailyBars(days, typeColor(type), highlight = if (ym == YearMonth.from(today)) today.dayOfMonth - 1 else -1)
            Spacer(Modifier.height(8.dp))
            Text(
                tr("Average per day: ", "Trung bình mỗi ngày: ") + money(if (elapsed > 0) total / elapsed else 0),
                style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        Spacer(Modifier.height(14.dp))

        SectionCard(Modifier.appear(3)) {
            SectionTitle(tr("Last 6 months", "6 tháng gần nhất"))
            val months = (5 downTo 0).map { ym.minusMonths(it.toLong()) }
            MonthlyBars(months.map { m -> summary(data.txns, m).let { it.income to it.expense } }, months.map { when { vi -> "T${it.monthValue}"; com.sothuchi.app.l10n.L10n.code == "en" -> it.month.name.take(3).lowercase().replaceFirstChar(Char::uppercase); else -> it.month.getDisplayName(java.time.format.TextStyle.SHORT, com.sothuchi.app.l10n.L10n.locale) } })
            Row(Modifier.padding(top = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.size(10.dp).clip(CircleShape).background(Green)); Text("  " + tr("Income", "Thu"), style = MaterialTheme.typography.labelSmall)
                Spacer(Modifier.width(16.dp))
                Box(Modifier.size(10.dp).clip(CircleShape).background(Red)); Text("  " + tr("Spending", "Chi"), style = MaterialTheme.typography.labelSmall)
            }
        }
        Spacer(Modifier.height(14.dp))

        // Kept share of the month's income, from the entries themselves (no savings goal in the app).
        SectionCard(Modifier.appear(4)) {
            val kept = savingOf(data.txns, ym)
            SectionTitle(tr("Kept this month", "Tiết kiệm được"))
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.Bottom) {
                SavingsJar(kept.saved, kept.rate, memoryKey = "stats-" + ym)
                FinancialTree(treeStage(kept.rate))
            }
            Spacer(Modifier.height(8.dp))
            Text(
                if (kept.income <= 0) tr("No income recorded yet, so nothing to keep.", "Chưa ghi khoản thu nào nên chưa có gì để dành.")
                else tr("Kept ", "Dành được ") + money(kept.saved) + " (" + (kept.rate * 100).toInt() + "%)",
                style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        Spacer(Modifier.height(14.dp))

        SectionCard(Modifier.appear(5)) {
            SectionTitle(tr("Days with entries", "Ngày có ghi chép"))
            PawCalendar(ym, daysWithEntries(data.txns, ym), Modifier.fillMaxWidth())
        }
    }
}

/** Income and spending side by side for each month. */
@Composable
private fun MonthlyBars(values: List<Pair<Long, Long>>, labels: List<String>) {
    val vi = LocalVi.current
    val cur = com.sothuchi.app.ui.LocalCurrency.current
    val dec = com.sothuchi.app.domain.fractionDigits(cur)
    val max = values.maxOfOrNull { maxOf(it.first, it.second) }?.coerceAtLeast(1) ?: 1
    val labelColor = MaterialTheme.colorScheme.onSurfaceVariant
    // 0, not the 1 used to avoid dividing by zero, when there is nothing yet.
    Text(if (LocalHideAmounts.current) MASKED else formatCompact(values.maxOfOrNull { maxOf(it.first, it.second) } ?: 0, vi, dec), fontSize = 11.sp, color = labelColor)
    // Bars grow from the baseline, one month after the other.
    val grow = remember { Animatable(0f) }
    LaunchedEffect(values) { grow.snapTo(0f); grow.animateTo(1f, tween(Motion.CELEBRATION, easing = FastOutSlowInEasing)) }
    Canvas(Modifier.fillMaxWidth().height(130.dp)) {
        val slot = size.width / values.size
        val bw = slot * 0.26f
        values.forEachIndexed { i, (inc, exp) ->
            val x = i * slot + slot / 2
            val step = (grow.value * 2f - i.toFloat() / values.size).coerceIn(0f, 1f)
            val hi = inc.toFloat() / max * size.height * step
            val he = exp.toFloat() / max * size.height * step
            if (inc > 0) drawRoundRect(Green, Offset(x - bw - 2, size.height - hi), Size(bw, hi), CornerRadius(bw / 3))
            if (exp > 0) drawRoundRect(Red, Offset(x + 2, size.height - he), Size(bw, he), CornerRadius(bw / 3))
        }
    }
    Row(Modifier.fillMaxWidth().padding(top = 4.dp)) {
        labels.forEach { Text(it, fontSize = 11.sp, color = labelColor, modifier = Modifier.weight(1f), textAlign = androidx.compose.ui.text.style.TextAlign.Center) }
    }
}
