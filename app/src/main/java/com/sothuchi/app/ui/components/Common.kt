package com.sothuchi.app.ui.components

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.ChevronLeft
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Search
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.layout.layout
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.sothuchi.app.data.Category
import com.sothuchi.app.data.Txn
import com.sothuchi.app.data.TxnType
import com.sothuchi.app.data.Wallet
import com.sothuchi.app.ui.LocalVi
import com.sothuchi.app.ui.money
import com.sothuchi.app.ui.mascot.CatMascot
import com.sothuchi.app.ui.mascot.CatMood
import com.sothuchi.app.ui.monthLabel
import com.sothuchi.app.ui.theme.LocalDark
import com.sothuchi.app.ui.theme.typeColor
import com.sothuchi.app.ui.tr
import java.time.YearMonth

/**
 * Flat card with a hairline edge, the same in light and dark.
 * Put it before clickable/background so the edge and the clip apply to them.
 */
@Composable
fun Modifier.softCard(shape: Shape = MaterialTheme.shapes.large): Modifier =
    this.clip(shape).background(MaterialTheme.colorScheme.surface).border(1.dp, MaterialTheme.colorScheme.outlineVariant, shape)

/**
 * Lets content spill past its parent's padding by [horizontal] on each side and [vertical] top and bottom, while
 * taking only the parent's space in the layout. Used for horizontal card rows: full-bleed scrolling, with room for
 * the cards' shadows, without changing the spacing around the row.
 */
fun Modifier.bleed(horizontal: Dp = 0.dp, vertical: Dp = 0.dp): Modifier = layout { measurable, constraints ->
    val h = horizontal.roundToPx()
    val v = vertical.roundToPx()
    val wide = constraints.copy(
        minWidth = constraints.minWidth + 2 * h,
        maxWidth = if (constraints.hasBoundedWidth) constraints.maxWidth + 2 * h else constraints.maxWidth,
    )
    val p = measurable.measure(wide)
    val width = (p.width - 2 * h).coerceAtLeast(0)
    val height = (p.height - 2 * v).coerceAtLeast(0)
    layout(width, height) { p.place(-h, -v) }
}

/** An emoji on a soft circle, tinted with [color] (a wallet's or category's) when given. */
@Composable
fun IconBubble(icon: String, size: Dp = 40.dp, color: Long? = null) {
    val bg = if (color == null) MaterialTheme.colorScheme.surfaceVariant else Color(color).copy(alpha = 0.16f)
    Box(Modifier.size(size).clip(CircleShape).background(bg), contentAlignment = Alignment.Center) {
        if (com.sothuchi.app.data.PhotoStore.isImageIcon(icon)) {
            // A category with its own picture (taken or chosen from the gallery); a missing file shows a plain mark.
            val context = androidx.compose.ui.platform.LocalContext.current
            val photo by rememberPhoto(com.sothuchi.app.data.PhotoStore.iconFile(context, icon), 192)
            val img = photo
            if (img != null) androidx.compose.foundation.Image(img, null, Modifier.fillMaxSize(), contentScale = androidx.compose.ui.layout.ContentScale.Crop)
            else Text("🖼️", fontSize = (size.value * 0.46f).sp)
        } else Text(icon, fontSize = (size.value * 0.46f).sp)
    }
}

/** An icon as text: the emoji itself, or a small picture mark where a category has its own photo (for places that can only show text). */
fun String.glyph(): String = if (com.sothuchi.app.data.PhotoStore.isImageIcon(this)) "🖼️" else this

/** Large page title used at the top of each tab. On a narrow screen [trailing] moves under it instead of cutting it. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ScreenTitle(text: String, modifier: Modifier = Modifier, leading: (@Composable () -> Unit)? = null, trailing: @Composable RowScope.() -> Unit = {}) {
    FlowRow(
        modifier.fillMaxWidth().padding(top = 12.dp, bottom = 12.dp),
        horizontalArrangement = Arrangement.SpaceBetween, verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Row(Modifier.align(Alignment.CenterVertically), verticalAlignment = Alignment.CenterVertically) {
            if (leading != null) {
                leading()
                Spacer(Modifier.width(12.dp))
            }
            Text(text, style = MaterialTheme.typography.headlineSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
        Row(Modifier.align(Alignment.CenterVertically), verticalAlignment = Alignment.CenterVertically) { trailing() }
    }
}

/** ‹ Tháng 12/2026 › in a quiet pill. Tapping the month jumps back to the current one. */
@Composable
fun MonthSwitcher(ym: YearMonth, onChange: (YearMonth) -> Unit, modifier: Modifier = Modifier) {
    val vi = LocalVi.current
    Row(
        modifier.clip(CircleShape).background(MaterialTheme.colorScheme.surfaceVariant).padding(horizontal = 2.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        IconButton(onClick = { onChange(ym.minusMonths(1)) }, Modifier.size(40.dp)) {
            Icon(Icons.Default.ChevronLeft, tr("Previous month", "Tháng trước"), Modifier.size(20.dp))
        }
        AnimatedContent(
            ym,
            transitionSpec = {
                val dir = if (targetState > initialState) 1 else -1
                (slideInHorizontally { w -> dir * w / 2 } + fadeIn()) togetherWith (slideOutHorizontally { w -> -dir * w / 2 } + fadeOut())
            },
            label = "month",
        ) { m ->
            Text(
                monthLabel(m, vi), style = MaterialTheme.typography.titleSmall,
                modifier = Modifier.clip(CircleShape).clickable { onChange(YearMonth.now()) }.padding(horizontal = 8.dp, vertical = 6.dp),
            )
        }
        IconButton(onClick = { onChange(ym.plusMonths(1)) }, Modifier.size(40.dp), enabled = ym < YearMonth.now()) {
            Icon(Icons.Default.ChevronRight, tr("Next month", "Tháng sau"), Modifier.size(20.dp))
        }
    }
}

@Composable
fun SectionCard(modifier: Modifier = Modifier, padding: Dp = 18.dp, content: @Composable ColumnScope.() -> Unit) {
    Column(modifier.fillMaxWidth().softCard().padding(padding), content = content)
}

/** The headline card at the top of a screen: the same surface, with more room around it. */
@Composable
fun HeroCard(modifier: Modifier = Modifier, content: @Composable ColumnScope.() -> Unit) {
    Column(modifier.fillMaxWidth().softCard().padding(20.dp), content = content)
}

/** Section heading with an optional quiet action on the right ("See all ›"). */
@Composable
fun SectionTitle(text: String, action: String? = null, onAction: () -> Unit = {}) {
    Row(Modifier.fillMaxWidth().padding(bottom = 10.dp), verticalAlignment = Alignment.CenterVertically) {
        Text(text, style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f))
        if (action != null) {
            Row(
                Modifier.clip(CircleShape).clickable(onClick = onAction).padding(start = 10.dp, end = 4.dp, top = 4.dp, bottom = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(action, style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Icon(Icons.Default.ChevronRight, null, Modifier.size(18.dp), tint = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    }
}

/** Small grey caption above a group of rows. */
@Composable
fun Caption(text: String, modifier: Modifier = Modifier) {
    Text(
        text.uppercase(), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
        fontWeight = FontWeight.Medium, modifier = modifier,
    )
}

/** One transaction in a list: category (or transfer) icon, what and where, and the amount. */
@Composable
fun TxnRow(t: Txn, categories: Map<Long, Category>, wallets: Map<Long, Wallet>, hidden: Boolean = false, onClick: () -> Unit) {
    val cat = t.categoryId?.let { categories[it] }
    val wallet = wallets[t.walletId]
    val title: String
    val icon: String
    if (t.type == TxnType.TRANSFER) {
        title = tr("Transfer", "Chuyển tiền"); icon = "🔁"
    } else {
        title = cat?.name ?: tr("Uncategorized", "Chưa phân loại"); icon = cat?.icon ?: "❔"
    }
    val sub = buildString {
        append(wallet?.name ?: "?")
        if (t.type == TxnType.TRANSFER) append(" → ").append(t.toWalletId?.let { wallets[it]?.name } ?: "?")
        if (t.note.isNotBlank()) append(" · ").append(t.note)
    }
    Row(
        Modifier.fillMaxWidth().clip(MaterialTheme.shapes.small).clickable(onClick = onClick).padding(vertical = 10.dp, horizontal = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        IconBubble(icon, 42.dp, if (t.type == TxnType.TRANSFER) null else cat?.color)
        Spacer(Modifier.width(14.dp))
        Column(Modifier.weight(1f)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(title, style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.Medium, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f, fill = false))
                // A paperclip when a photo of the bill is attached.
                if (t.createdAt in com.sothuchi.app.data.PhotoStore.keys) Text("  📎", fontSize = 13.sp)
            }
            Spacer(Modifier.height(2.dp))
            Text(sub, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
        Spacer(Modifier.width(8.dp))
        AmountText(t.type, t.amount, hidden = hidden)
    }
}

/** Income stands out in green with "+"; spending is plain ink with "−", transfers grey. */
@Composable
fun AmountText(type: TxnType, amount: Long, style: androidx.compose.ui.text.TextStyle = MaterialTheme.typography.bodyLarge, hidden: Boolean = false) {
    val v = when (type) { TxnType.EXPENSE -> -amount; TxnType.INCOME -> amount; TxnType.TRANSFER -> amount }
    Text(
        if (hidden) "•••" else if (type == TxnType.TRANSFER) money(amount) else money(v, signed = true),
        style = style, fontWeight = FontWeight.SemiBold, maxLines = 1,
        color = when (type) {
            TxnType.INCOME -> typeColor(type)
            TxnType.EXPENSE -> MaterialTheme.colorScheme.onSurface
            TxnType.TRANSFER -> MaterialTheme.colorScheme.onSurfaceVariant
        },
    )
}

@Composable
fun EmptyState(icon: String, text: String, modifier: Modifier = Modifier, cat: Boolean = true, yarn: Boolean = false) {
    Column(modifier.fillMaxWidth().padding(vertical = 28.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        // Nothing here yet, so the cat naps; [icon] is used where a second sleeping cat would be too many.
        if (cat && yarn) com.sothuchi.app.ui.fx.CatYarn()
        else if (cat) CatMascot(CatMood.SLEEP, Modifier.width(128.dp))
        else Box(Modifier.size(72.dp).clip(CircleShape).background(MaterialTheme.colorScheme.surfaceVariant), contentAlignment = Alignment.Center) {
            FloatingEmoji(icon, 32.sp)
        }
        Spacer(Modifier.height(14.dp))
        Text(
            text, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center, modifier = Modifier.padding(horizontal = 24.dp),
        )
    }
}

/** Round white back button. */
@Composable
fun BackButton(onClick: () -> Unit, modifier: Modifier = Modifier) {
    IconButton(onClick = onClick, modifier = modifier.size(40.dp).clip(CircleShape).background(MaterialTheme.colorScheme.surface)) {
        Icon(Icons.AutoMirrored.Filled.ArrowBack, tr("Back", "Quay lại"), Modifier.size(20.dp))
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun BackTopBar(title: String, onBack: () -> Unit, actions: @Composable RowScope.() -> Unit = {}) {
    CenterAlignedTopAppBar(
        title = { Text(title, style = MaterialTheme.typography.titleMedium) },
        navigationIcon = {
            BackButton(onBack, Modifier.padding(start = 8.dp))
        },
        actions = actions,
        colors = TopAppBarDefaults.centerAlignedTopAppBarColors(containerColor = MaterialTheme.colorScheme.background),
    )
}

/** Thin rounded progress bar; turns red past 100 %. */
@Composable
fun Meter(
    fraction: Float, color: Color, modifier: Modifier = Modifier, height: Dp = 8.dp,
    track: Color = MaterialTheme.colorScheme.surfaceVariant, overColor: Color = MaterialTheme.colorScheme.error,
) {
    val over = fraction > 1f
    val shown = remember { Animatable(0f) }
    LaunchedEffect(fraction) { shown.animateTo(fraction.coerceIn(0f, 1f), tween(900, easing = FastOutSlowInEasing)) }
    val barColor by animateColorAsState(if (over) overColor else color, label = "meter")
    Box(modifier.fillMaxWidth().height(height).clip(CircleShape).background(track)) {
        Box(Modifier.fillMaxHeight().fillMaxWidth(shown.value).clip(CircleShape).background(barColor))
    }
}

/**
 * Segmented control in the iOS style: a grey track with a white thumb that slides to the chosen option.
 * [tint] colours the chosen label (e.g. red for Expense).
 */
@Composable
fun <T> PillToggle(
    options: List<Pair<T, String>>,
    selected: T,
    onSelect: (T) -> Unit,
    modifier: Modifier = Modifier,
    tint: (T) -> Color = { Color.Unspecified },
) {
    val density = LocalDensity.current
    var size by remember { androidx.compose.runtime.mutableStateOf(IntSize.Zero) }
    val index = options.indexOfFirst { it.first == selected }.coerceAtLeast(0)
    val slot = with(density) { (size.width / options.size.coerceAtLeast(1)).toDp() }
    val thumbX by animateDpAsState(slot * index, spring(dampingRatio = 0.8f, stiffness = Spring.StiffnessMediumLow), label = "thumb")
    val dark = LocalDark.current
    Box(
        modifier.fillMaxWidth().height(44.dp).clip(CircleShape).background(MaterialTheme.colorScheme.surfaceVariant)
            .padding(4.dp).onSizeChanged { size = it },
    ) {
        if (size.width > 0) Box(
            Modifier.offset(x = thumbX).width(slot).fillMaxHeight()
                .then(if (dark) Modifier.clip(CircleShape).background(MaterialTheme.colorScheme.surfaceContainerHighest) else Modifier.softCard(CircleShape)),
        )
        Row(Modifier.fillMaxSize()) {
            options.forEach { (v, label) ->
                val sel = v == selected
                val c by animateColorAsState(
                    if (sel) tint(v).takeIf { it != Color.Unspecified } ?: MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant,
                    label = "pillText",
                )
                Box(
                    Modifier.weight(1f).fillMaxHeight().clip(CircleShape).clickable { onSelect(v) },
                    contentAlignment = Alignment.Center,
                ) { Text(label, style = MaterialTheme.typography.labelLarge, fontWeight = if (sel) FontWeight.SemiBold else FontWeight.Medium, color = c, maxLines = 1) }
            }
        }
    }
}

/** Filter / choice pill: brand colour when chosen, grey otherwise. */
@Composable
fun ChoicePill(label: String, selected: Boolean, modifier: Modifier = Modifier, trailing: (@Composable () -> Unit)? = null, onClick: () -> Unit) {
    val bg by animateColorAsState(if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surface, label = "pill")
    val fg by animateColorAsState(if (selected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface, label = "pillText")
    Row(
        modifier.clip(CircleShape).background(bg)
            .then(if (selected) Modifier else Modifier.border(1.dp, MaterialTheme.colorScheme.outlineVariant, CircleShape))
            .clickable(onClick = onClick).padding(horizontal = 14.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(label, style = MaterialTheme.typography.labelLarge, color = fg, maxLines = 1)
        if (trailing != null) {
            Spacer(Modifier.width(4.dp))
            CompositionLocalProvider(LocalContentColor provides fg) { trailing() }
        }
    }
}

/** Search box: white, rounded, no outline. */
@Composable
fun SearchField(value: String, onChange: (String) -> Unit, placeholder: String, modifier: Modifier = Modifier) {
    TextField(
        value, onChange, modifier.fillMaxWidth().softCard(CircleShape),
        placeholder = { Text(placeholder, maxLines = 1, overflow = TextOverflow.Ellipsis) },
        leadingIcon = { Icon(Icons.Default.Search, null, tint = MaterialTheme.colorScheme.onSurfaceVariant) },
        trailingIcon = {
            if (value.isNotEmpty()) IconButton(onClick = { onChange("") }) { Icon(Icons.Default.Close, tr("Clear", "Xóa"), Modifier.size(18.dp)) }
        },
        singleLine = true, shape = CircleShape,
        colors = TextFieldDefaults.colors(
            focusedContainerColor = MaterialTheme.colorScheme.surface, unfocusedContainerColor = MaterialTheme.colorScheme.surface,
            focusedIndicatorColor = Color.Transparent, unfocusedIndicatorColor = Color.Transparent,
            unfocusedPlaceholderColor = MaterialTheme.colorScheme.onSurfaceVariant,
        ),
    )
}

/** Emoji choices for wallets and categories. */
val IconChoices = listOf(
    "💵", "🏦", "💳", "👛", "🐷", "📈", "🪙", "💰", "🍜", "🍚", "🥤", "☕", "🍺", "🛒", "🛵", "🚗", "⛽", "🚌", "✈️", "🏠",
    "💡", "💧", "📱", "🌐", "🛍️", "👕", "💄", "🎬", "🎮", "🎵", "💊", "🏥", "📚", "🎓", "🧸", "🐶", "🎁", "💒", "🧧", "💼",
    "🎉", "🏪", "🔧", "🧾", "🏋️", "⚽", "💇", "🧹", "📦", "❤️",
)

val ColorChoices = listOf(
    0xFF12B886, 0xFF20C997, 0xFF4CAF50, 0xFF1C7ED6, 0xFF2196F3, 0xFF00ACC1, 0xFF4C6EF5, 0xFF7E57C2, 0xFFAB47BC, 0xFFEC407A,
    0xFFD81B60, 0xFFF03E3E, 0xFFFF7043, 0xFFFF8A3D, 0xFFFFC107, 0xFF8D6E63, 0xFF78909C, 0xFF495057,
)
