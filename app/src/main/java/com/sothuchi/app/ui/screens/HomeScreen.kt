package com.sothuchi.app.ui.screens

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.res.painterResource
import androidx.compose.material.icons.outlined.AccountBalanceWallet
import androidx.compose.material.icons.outlined.GridView
import com.sothuchi.app.R
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.ui.graphics.graphicsLayer
import com.sothuchi.app.ui.fx.FloatingDecor
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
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
import com.sothuchi.app.ui.motion.Motion
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.runtime.State
import androidx.compose.runtime.MutableState
import androidx.compose.animation.core.animateFloatAsState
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
import androidx.compose.material.icons.outlined.Visibility
import androidx.compose.material.icons.outlined.VisibilityOff
import com.sothuchi.app.ui.theme.*
import com.sothuchi.app.ui.LocalVi
import com.sothuchi.app.ui.components.*
import com.sothuchi.app.ui.mascot.CatMascot
import com.sothuchi.app.ui.mascot.CatMood
import com.sothuchi.app.ui.mascot.MascotDirector
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.sothuchi.app.ui.money
import com.sothuchi.app.ui.tr
import java.time.LocalDate
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.mutableIntStateOf
import java.time.LocalTime
import java.time.YearMonth

/** "Thứ Hai, 14 tháng 12" / "Monday, December 14". */
private fun longDate(d: LocalDate, vi: Boolean): String =
    if (vi) {
        val wd = listOf("Thứ Hai", "Thứ Ba", "Thứ Tư", "Thứ Năm", "Thứ Sáu", "Thứ Bảy", "Chủ Nhật")[d.dayOfWeek.value - 1]
        "$wd, ${d.dayOfMonth} tháng ${d.monthValue}"
    } else {
        val loc = com.sothuchi.app.l10n.L10n.locale
        if (com.sothuchi.app.l10n.L10n.code == "en") d.format(java.time.format.DateTimeFormatter.ofPattern("EEEE, MMMM d", loc))
        else d.format(java.time.format.DateTimeFormatter.ofLocalizedDate(java.time.format.FormatStyle.FULL).withLocale(loc))
    }

@Composable
fun HomeScreen(
    data: Snapshot,
    mascot: MascotDirector,
    hideAmounts: Boolean,
    onToggleHide: () -> Unit,
    onOpenTxn: (Txn) -> Unit,
    onSeeHistory: () -> Unit,
    onSeeStats: () -> Unit,
    onWallets: () -> Unit,
    onBudgets: () -> Unit,
    onCategories: () -> Unit,
    onNew: (TxnType) -> Unit,
    /** Where the cat's remark sends the person: budgets or reports. */
    onCoach: (com.sothuchi.app.ui.mascot.CoachTarget) -> Unit = {},
    /** Marks the balance card so it can glide into the Wallets screen's total. */
    balanceModifier: Modifier = Modifier,
) {
    val vi = LocalVi.current
    val cur = com.sothuchi.app.ui.LocalCurrency.current
    val dec = com.sothuchi.app.domain.fractionDigits(cur)
    val ym = YearMonth.now()
    val bal = balances(data.wallets, data.txns)
    // Each wallet shows its own money; the total above is everything in the main currency.
    val stored = data.raw ?: data
    val ownBal = com.sothuchi.app.domain.nativeBalances(stored)
    val ownCur = stored.wallets.associate { it.id to it.currency.ifBlank { cur } }
    val total = data.wallets.filter { !it.archived }.sumOf { bal[it.id] ?: 0 }
    val month = summary(data.txns, ym)
    val cats = data.categories.associateBy { it.id }
    val wallets = data.wallets.associateBy { it.id }
    val fmt = { v: Long -> formatMoney(v, vi, code = cur) }
    val today = LocalDate.now()
    val coachContext = androidx.compose.ui.platform.LocalContext.current
    val coachStore = remember { com.sothuchi.app.data.CoachStore(coachContext) }
    var coachTick by remember { mutableIntStateOf(0) }
    val coachCard = remember(data, coachTick, cur) {
        com.sothuchi.app.ui.mascot.coachTip(data, today, com.sothuchi.app.l10n.L10n.code, cur) { coachStore.canOffer(it, today) }
    }
    // Shown once: recording it makes it count for today and for its week.
    LaunchedEffect(coachCard?.key) { coachCard?.let { coachStore.record(today, it.key) } }

    // The cat glances toward a finger on the screen and looks ahead again when it lifts. The touch is only
    // watched (never taken), so scrolling and tapping behave as before.
    val look = remember { mutableStateOf(Offset.Zero) }
    val catCentre = remember { mutableStateOf(Offset.Zero) }
    var origin by remember { mutableStateOf(Offset.Zero) }
    val reach = with(LocalDensity.current) { 220.dp.toPx() }
    val listState = rememberLazyListState()
    // How far the page has scrolled while the header is still in view; the layers behind move at their own pace.
    val scrolled = remember(listState) { { if (listState.firstVisibleItemIndex == 0) listState.firstVisibleItemScrollOffset.toFloat() else 0f } }
    LazyColumn(
        state = listState,
        modifier = Modifier.fillMaxSize()
            .onGloballyPositioned { origin = it.positionInRoot() }
            .pointerInput(reach) {
                awaitPointerEventScope {
                    while (true) {
                        val event = awaitPointerEvent(PointerEventPass.Initial)
                        val finger = event.changes.firstOrNull { it.pressed }?.position
                        val glance = if (finger == null) Offset.Zero else {
                            val d = (origin + finger - catCentre.value) / reach
                            val len = d.getDistance()
                            val v = if (len > 1f) d / len else d
                            // Steps of a tenth: no need to redraw for a finger's tiny wobble.
                            Offset(Math.round(v.x * 10f) / 10f, Math.round(v.y * 10f) / 10f)
                        }
                        if (glance != look.value) look.value = glance
                    }
                }
            },
        contentPadding = PaddingValues(bottom = 24.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        // Greeting with the cats, then the balance as the one big thing on the page.
        item {
            Column(Modifier.padding(horizontal = 20.dp)) {
                val today = LocalDate.now()
                // Same stretch of last month (1st to today's date), so mid-month isn't compared with a whole month.
                val prevSoFar = data.txns.filter {
                    it.type == TxnType.EXPENSE && YearMonth.from(it.date) == ym.minusMonths(1) && it.date.dayOfMonth <= today.dayOfMonth
                }.sumOf { it.amount }
                CatHeader(mascot, total, percentChange(month.expense, prevSoFar), hideAmounts, fmt, onToggleHide, balanceModifier, look, catCentre, scrolled)
                Spacer(Modifier.height(14.dp))
                Row(Modifier.appear(2).height(IntrinsicSize.Min), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    BigAction(Icons.Outlined.AccountBalanceWallet, tr("Add expense", "Ghi chi tiêu"), Color(0xFFE66F5E), Modifier.weight(1f)) { onNew(TxnType.EXPENSE) }
                    BigAction(Icons.Default.AddCircle, tr("Add income", "Ghi thu tiền"), Color(0xFF7FA568), Modifier.weight(1f)) { onNew(TxnType.INCOME) }
                    Column(Modifier.width(92.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        SmallAction(Icons.Default.SwapHoriz, tr("Transfer", "Chuyển ví"), Color(0xFFE09A3E), Modifier.weight(1f)) { onNew(TxnType.TRANSFER) }
                        SmallAction(Icons.Outlined.GridView, tr("Categories", "Danh mục"), Color(0xFF9A78B8), Modifier.weight(1f), onCategories)
                    }
                }
            }
        }

        // The cat's remark of the day, if it has one: a concrete step, and it can be hidden.
        coachCard?.let { t ->
            item {
                SectionCard(Modifier.padding(horizontal = 20.dp), padding = 14.dp) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        com.sothuchi.app.ui.mascot.CatMascot(t.mood, Modifier.width(64.dp))
                        Spacer(Modifier.width(10.dp))
                        Column(Modifier.weight(1f)) {
                            Text(t.text, style = MaterialTheme.typography.bodyMedium)
                            TextButton(onClick = { onCoach(t.target) }, contentPadding = PaddingValues(0.dp)) { Text(t.action) }
                        }
                        IconButton(onClick = { coachStore.dismiss(today, t.key); coachTick++ }) {
                            Icon(Icons.Default.Close, contentDescription = tr("Hide", "Ẩn"))
                        }
                    }
                }
            }
        }

        // This month, in and out. Side by side only while both amounts fit in full, else one under the other.
        item {
            BoxWithConstraints(Modifier.padding(horizontal = 20.dp).appear(3).fillMaxWidth().softCard()) {
                val income: @Composable (Modifier) -> Unit = {
                    FlowStat(tr("Income this month", "Thu tháng này"), month.income, Icons.Default.ArrowUpward, Green, hideAmounts, it)
                }
                val spent: @Composable (Modifier) -> Unit = {
                    FlowStat(tr("Spent this month", "Chi tháng này"), month.expense, Icons.Default.ArrowDownward, Red, hideAmounts, it)
                }
                val line = MaterialTheme.colorScheme.outlineVariant
                if (maxWidth / LocalDensity.current.fontScale >= 320.dp) Row(Modifier.height(IntrinsicSize.Min)) {
                    income(Modifier.weight(1f))
                    VerticalDivider(Modifier.padding(vertical = 14.dp), color = line)
                    spent(Modifier.weight(1f))
                } else Column {
                    income(Modifier.fillMaxWidth())
                    HorizontalDivider(Modifier.padding(horizontal = 14.dp), color = line)
                    spent(Modifier.fillMaxWidth())
                }
            }
        }

        // Wallets as tiles, two to a row
        item {
            SectionCard(Modifier.padding(horizontal = 20.dp).appear(4), padding = 16.dp) {
                SectionTitle(tr("Wallets", "Ví của bạn"), tr("Manage", "Quản lý"), onWallets)
                data.wallets.filter { !it.archived }.chunked(2).forEach { pair ->
                    Row(Modifier.fillMaxWidth().padding(top = 8.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        pair.forEach { w ->
                            Column(
                                Modifier.weight(1f).clip(MaterialTheme.shapes.medium).clickable(onClick = onWallets)
                                    .background(Color(w.color).copy(alpha = if (LocalDark.current) 0.25f else 0.14f))
                                    .padding(14.dp),
                            ) {
                                Text(w.icon, fontSize = 22.sp)
                                Spacer(Modifier.height(6.dp))
                                Text(w.name, style = MaterialTheme.typography.bodyMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                AnimatedAmount(ownBal[w.id] ?: 0, { v: Long -> formatMoney(v, vi, code = ownCur[w.id] ?: cur) }, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold, hidden = hideAmounts, memoryKey = "wallet${w.id}")
                            }
                        }
                        if (pair.size == 1) Spacer(Modifier.weight(1f))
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
                    EmptyState("✍️", tr("Tap + to record your first expense. It only takes a few seconds.", "Bấm + để ghi khoản chi đầu tiên. Chỉ mất vài giây thôi."), yarn = true)
                } else Box(Modifier.appear(7, distance = 16f)) {
                    DayTimeline(data.txns.take(12), cats, wallets, hideAmounts, onOpenTxn)
                }
            }
        }

        // Spending breakdown
        item {
            val shares = byCategory(data.txns, data.categories, ym, TxnType.EXPENSE)
            SectionCard(Modifier.padding(horizontal = 20.dp).appear(5)) {
                SectionTitle(tr("Spending this month", "Chi tiêu tháng này"), tr("Details", "Chi tiết"), onSeeStats)
                if (shares.isEmpty()) {
                    EmptyState("🧾", tr("No spending recorded this month yet.", "Tháng này chưa có khoản chi nào."), cat = false)
                } else Row(verticalAlignment = Alignment.CenterVertically) {
                    DonutChart(
                        shares.map { calm(it.category?.color ?: 0xFF868E96) to it.total.toFloat() },
                        size = 124.dp, thickness = 14.dp,
                    ) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Text(tr("Spent", "Đã chi"), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            AnimatedAmount(month.expense, { formatCompact(it, vi, dec) }, style = MaterialTheme.typography.titleMedium, hidden = hideAmounts, memoryKey = "donutSpent")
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
                            Text(s.category.icon.glyph(), fontSize = 18.sp)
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

/**
 * The top of the page: greeting, a cat waving from behind the balance card and another dozing on its edge.
 * The cats are decoration only, and shrink on narrow screens to stay clear of the greeting.
 */
@Composable
private fun CatHeader(
    mascot: MascotDirector, total: Long, change: Int?, hidden: Boolean, fmt: (Long) -> String, onToggleHide: () -> Unit, balanceModifier: Modifier = Modifier,
    look: State<Offset>, catCentre: MutableState<Offset>, scrolled: () -> Float,
) {
    val vi = LocalVi.current
    val cur = com.sothuchi.app.ui.LocalCurrency.current
    val dec = com.sothuchi.app.domain.fractionDigits(cur)
    // What the cat is reacting to, if anything; looked up again whenever something new happens.
    val changes by mascot.changes.collectAsStateWithLifecycle()
    val playing = remember(changes) { mascot.take() }
    val dark = LocalDark.current
    // Eased, so the eyes glide to where the finger is instead of snapping.
    val lookX = animateFloatAsState(look.value.x, Motion.micro(), label = "lookX")
    val lookY = animateFloatAsState(look.value.y, Motion.micro(), label = "lookY")
    BoxWithConstraints(Modifier.fillMaxWidth().appear(0)) {
        val wave = (maxWidth - 245.dp).coerceIn(84.dp, 128.dp)
        var greetingHeight by remember { mutableStateOf(0.dp) }
        val density = LocalDensity.current
        val cardTop = maxOf(122.dp, 14.dp + greetingHeight + wave * 0.42f + 4.dp)

        // Soft clouds behind the card.
        val cloud = if (dark) Color(0x14FFB4A6) else Color(0xFFFFE4DC)
        // Layers at different depths: sparkles drift fastest, clouds a little, the cat least (parallax).
        FloatingDecor(Modifier.matchParentSize().graphicsLayer { translationY = scrolled() * 0.7f }, seed = 3, count = 6)
        Canvas(Modifier.fillMaxWidth().height(cardTop + 40.dp).offset(y = 14.dp).graphicsLayer { translationY = scrolled() * 0.45f }) {
            fun puff(x: Float, y: Float, r: Float) = drawCircle(cloud, r.dp.toPx(), Offset(x * size.width, y.dp.toPx()))
            puff(0.06f, 112f, 30f); puff(0.16f, 122f, 36f)
            puff(0.84f, 116f, 34f); puff(0.95f, 106f, 28f)
        }

        // Its lower body sits behind the card. The drawing has head room above the cat for jumps.
        CatMascot(
            playing?.mood ?: CatMood.IDLE,
            Modifier.align(Alignment.TopEnd).padding(end = 34.dp).offset(y = cardTop - wave * 1.04f).width(wave * 1.14f).graphicsLayer { translationY = scrolled() * 0.2f }
                .onGloballyPositioned { catCentre.value = it.positionInRoot() + Offset(it.size.width * 0.5f, it.size.height * 0.4f) },
            gentle = playing?.gentle == true, startedAt = playing?.startedAt,
            look = { Offset(lookX.value, lookY.value) },
        )

        Row(Modifier.padding(top = 14.dp), verticalAlignment = Alignment.Top) {
            Column(Modifier.weight(1f).padding(end = wave + 8.dp).onSizeChanged { greetingHeight = with(density) { it.height.toDp() } }) {
                val hour = LocalTime.now().hour
                Text(
                    when {
                        hour < 11 -> tr("Good morning", "Chào buổi sáng")
                        hour < 14 -> tr("Good afternoon", "Chào buổi trưa")
                        hour < 18 -> tr("Good afternoon", "Chào buổi chiều")
                        else -> tr("Good evening", "Chào buổi tối")
                    } + "! 👋",
                    style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.ExtraBold,
                )
                Text(longDate(LocalDate.now(), vi), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            IconButton(onClick = onToggleHide, Modifier.size(42.dp).softCard(CircleShape)) {
                AnimatedContent(hidden, transitionSpec = { (scaleIn() + fadeIn()) togetherWith (scaleOut() + fadeOut()) }, label = "eye") { h ->
                    Icon(
                        if (h) Icons.Outlined.VisibilityOff else Icons.Outlined.Visibility,
                        tr("Show or hide amounts", "Ẩn hoặc hiện số tiền"), Modifier.size(20.dp),
                    )
                }
            }
        }

        // The balance card covers the waving cat's lower body.
        Box(
            Modifier.padding(top = cardTop).fillMaxWidth().then(balanceModifier).clip(RoundedCornerShape(30.dp))
                .background(if (dark) Color(0xFF3A2723) else Color(0xFFFDE5DF)),
        ) {
            Image(
                painterResource(R.drawable.paw), null,
                Modifier.align(Alignment.CenterEnd).padding(end = 14.dp, top = 24.dp).size(34.dp).rotate(18f), alpha = 0.55f,
            )
            Column(Modifier.fillMaxWidth().padding(top = 18.dp, bottom = 16.dp, start = 12.dp, end = 12.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                Text(tr("Total balance", "Tổng số dư"), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                AnimatedAmount(total, fmt, style = MoneyDisplay, fontSize = if (fmt(total).length > 14) 32.sp else 42.sp, hidden = hidden, memoryKey = "balance")
                if (change != null && !hidden) {
                    val up = change > 0
                    val tone = if (up) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.tertiary
                    Row(
                        Modifier.clip(CircleShape).background(if (dark || up) tone.copy(alpha = 0.14f) else Color(0xFFE9F6EA)).padding(horizontal = 14.dp, vertical = 5.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Icon(if (up) Icons.Default.ArrowUpward else Icons.Default.ArrowDownward, null, Modifier.size(14.dp), tint = tone)
                        Spacer(Modifier.width(6.dp))
                        Text(
                            (if (up) tr("Spending up ", "Chi tiêu tăng ") else tr("Spending down ", "Chi tiêu giảm ")) +
                                "${kotlin.math.abs(change)}%" + tr(" vs last month", " so với cùng kỳ"),
                            style = MaterialTheme.typography.labelMedium,
                        )
                    }
                }
            }
        }

        Image(
            painterResource(R.drawable.cat_peek), null,
            Modifier.padding(top = (cardTop - wave * 0.42f).coerceAtLeast(0.dp)).offset(x = (-8).dp).width(wave * 0.66f).aspectRatio(228f / 182f),
        )
    }
}

/** One half of the "this month" card: an arrow, a caption and its amount. */
@Composable
private fun FlowStat(label: String, amount: Long, icon: ImageVector, color: Color, hidden: Boolean, modifier: Modifier = Modifier) {
    val vi = LocalVi.current
    val cur = com.sothuchi.app.ui.LocalCurrency.current
    val dec = com.sothuchi.app.domain.fractionDigits(cur)
    Row(modifier.padding(horizontal = 12.dp, vertical = 14.dp), verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.size(30.dp).clip(CircleShape).background(color.copy(alpha = 0.14f)), contentAlignment = Alignment.Center) {
            Icon(icon, null, Modifier.size(17.dp), tint = color)
        }
        Spacer(Modifier.width(8.dp))
        Column {
            Text(label, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            AnimatedAmount(
                amount, { formatMoney(it, vi, code = cur) }, style = MaterialTheme.typography.titleMedium,
                fontSize = if (formatMoney(amount, vi, code = cur).length > 12) 13.sp else 15.sp, fontWeight = FontWeight.ExtraBold, hidden = hidden, color = color, memoryKey = "flow$label",
            )
        }
    }
}

/** A big, solid button for the two things you do most: write an expense or an income. */
@Composable
private fun BigAction(icon: ImageVector, label: String, color: Color, modifier: Modifier, onClick: () -> Unit) {
    Column(
        modifier.fillMaxHeight().bounceClick(shape = MaterialTheme.shapes.medium, onClick = onClick)
            .background(color).heightIn(min = 110.dp).padding(14.dp),
        verticalArrangement = Arrangement.SpaceBetween,
    ) {
        Icon(icon, null, Modifier.size(30.dp), tint = Color.White)
        Text(label, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold, color = Color.White, maxLines = 2)
    }
}

/** A smaller tinted button for the less-used actions. */
@Composable
private fun SmallAction(icon: ImageVector, label: String, color: Color, modifier: Modifier, onClick: () -> Unit) {
    Column(
        modifier.bounceClick(shape = MaterialTheme.shapes.medium, onClick = onClick)
            .background(color.copy(alpha = if (LocalDark.current) 0.22f else 0.13f))
            .padding(horizontal = 8.dp, vertical = 10.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        Icon(icon, null, Modifier.size(22.dp), tint = color)
        Text(label, style = MaterialTheme.typography.labelSmall, maxLines = 2, textAlign = TextAlign.Center, overflow = TextOverflow.Ellipsis)
    }
}
