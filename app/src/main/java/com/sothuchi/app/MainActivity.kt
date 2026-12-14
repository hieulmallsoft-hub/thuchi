package com.sothuchi.app

import com.sothuchi.app.ui.LocalHideAmounts
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.runtime.setValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.animation.core.animateFloatAsState
import com.sothuchi.app.ui.components.SavedBurst
import android.content.Intent
import android.os.Bundle
import android.os.SystemClock
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.biometric.BiometricManager.Authenticators.BIOMETRIC_WEAK
import androidx.biometric.BiometricManager.Authenticators.DEVICE_CREDENTIAL
import androidx.biometric.BiometricManager
import androidx.biometric.BiometricPrompt
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.layout.*
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalView
import androidx.core.view.WindowCompat
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.PieChart
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.automirrored.outlined.ReceiptLong
import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.draw.clip
import androidx.activity.SystemBarStyle
import com.sothuchi.app.ui.components.bounceClick
import com.sothuchi.app.ui.theme.LocalDark
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import androidx.fragment.app.FragmentActivity
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.Lifecycle
import androidx.navigation.NavBackStackEntry
import androidx.navigation.NavHostController
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.sothuchi.app.data.TxnType
import com.sothuchi.app.ui.LocalVi
import com.sothuchi.app.ui.screens.*
import com.sothuchi.app.ui.theme.AppTheme
import com.sothuchi.app.ui.tr
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.launch
import java.time.YearMonth

private object R_ {
    const val HOME = "home"
    const val HISTORY = "history"
    const val STATS = "stats"
    const val SETTINGS = "settings"
    const val ADD = "add"
    /** One category's entries, opened from Reports: a child screen with a back button, not a tab. */
    const val DETAIL = "detail"
    const val WALLETS = "wallets"
    const val BUDGETS = "budgets"
    const val CATEGORIES = "categories"
    val TABS = setOf(HOME, HISTORY, STATS, SETTINGS)
}

/** A FragmentActivity because the fingerprint prompt needs one. */
class MainActivity : FragmentActivity() {

    companion object {
        const val EXTRA_ADD = "add"
        /** Lock again after the app has been in the background this long. */
        private const val RELOCK_AFTER_MS = 60_000L
        private const val KEY_LOCKED = "locked"
        private const val KEY_SAVED_AT = "savedAt"
    }

    private val vm: AppViewModel by viewModels()
    private var locked by mutableStateOf(false)
    private var backgroundedAt = 0L
    private val openAdd = MutableStateFlow(false)

    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)
        // Rotating or switching theme recreates the activity: keep the unlocked state instead of asking again.
        // A restore long after the save (the process was killed in the background) locks again.
        val savedAt = savedInstanceState?.getLong(KEY_SAVED_AT, 0L) ?: 0L
        val now = SystemClock.elapsedRealtime()
        val recent = savedAt in 1..now && now - savedAt <= RELOCK_AFTER_MS
        locked = vm.settings.value.lockOn && !(recent && savedInstanceState?.getBoolean(KEY_LOCKED, true) == false)
        if (savedInstanceState == null) handle(intent)
        setContent {
            val settings by vm.settings.collectAsStateWithLifecycle()
            CompositionLocalProvider(LocalVi provides settings.vi, LocalHideAmounts provides settings.hideAmounts) {
                AppTheme(settings.theme) {
                    // Status and navigation bar icons follow the app's theme, not only the phone's.
                    val dark = LocalDark.current
                    LaunchedEffect(dark) {
                        val style = if (dark) SystemBarStyle.dark(android.graphics.Color.TRANSPARENT)
                        else SystemBarStyle.light(android.graphics.Color.TRANSPARENT, android.graphics.Color.TRANSPARENT)
                        enableEdgeToEdge(statusBarStyle = style, navigationBarStyle = style)
                    }
                    // Holds the app's screens while the lock covers them, so a half-typed entry is still there afterwards.
                    val kept = rememberSaveableStateHolder()
                    if (!(locked && settings.lockOn)) kept.SaveableStateProvider("app") { App() }
                    else if (settings.pinHash.isEmpty()) {
                        // A lock turned on before the app had its own PIN: it relies on the phone's. If the phone
                        // no longer has one, there is nothing to ask for, so don't trap the user outside.
                        if (canUseSystemLock()) LockScreen { unlock() } else SideEffect { locked = false }
                    } else {
                        val system = canUseSystemLock()
                        PinLockScreen(
                            settings.pinHash,
                            onUnlocked = { locked = false },
                            onSystem = if (system) ({ unlock() }) else null,
                            // Proving who you are with the phone's lock turns the app lock off, to set a new PIN.
                            onForgot = if (system) ({ unlock { vm.updateSettings { it.copy(lockOn = false, pinHash = "") } } }) else null,
                        )
                    }
                }
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        handle(intent)
    }

    private fun handle(intent: Intent?) {
        if (intent?.getBooleanExtra(EXTRA_ADD, false) == true) {
            openAdd.value = true
            intent.removeExtra(EXTRA_ADD)
        }
    }

    override fun onSaveInstanceState(outState: Bundle) {
        super.onSaveInstanceState(outState)
        outState.putBoolean(KEY_LOCKED, locked)
        outState.putLong(KEY_SAVED_AT, SystemClock.elapsedRealtime())
    }

    override fun onStop() {
        super.onStop()
        backgroundedAt = SystemClock.elapsedRealtime()
    }

    override fun onStart() {
        super.onStart()
        if (vm.settings.value.lockOn && backgroundedAt > 0 && SystemClock.elapsedRealtime() - backgroundedAt > RELOCK_AFTER_MS) locked = true
    }

    private fun canUseSystemLock() =
        BiometricManager.from(this).canAuthenticate(BIOMETRIC_WEAK or DEVICE_CREDENTIAL) == BiometricManager.BIOMETRIC_SUCCESS

    /** The phone's own unlock prompt. */
    private fun unlock(then: () -> Unit = {}) {
        val vi = vm.settings.value.vi
        val prompt = BiometricPrompt(this, ContextCompat.getMainExecutor(this), object : BiometricPrompt.AuthenticationCallback() {
            override fun onAuthenticationSucceeded(result: BiometricPrompt.AuthenticationResult) { then(); locked = false }
        })
        prompt.authenticate(
            BiometricPrompt.PromptInfo.Builder()
                .setTitle(if (vi) "Mở khóa Sổ Thu Chi" else "Unlock Money Note")
                .setAllowedAuthenticators(BIOMETRIC_WEAK or DEVICE_CREDENTIAL)
                .build(),
        )
    }

    @Composable
    private fun LockScreen(onUnlock: () -> Unit) {
        LaunchedEffect(Unit) { onUnlock() }
        Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
            Column(Modifier.fillMaxSize(), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
                val pulse by rememberInfiniteTransition(label = "lock").animateFloat(
                    1f, 1.12f, infiniteRepeatable(tween(900, easing = FastOutSlowInEasing), RepeatMode.Reverse), label = "pulse",
                )
                Text("🔒", fontSize = 56.sp, modifier = Modifier.graphicsLayer { scaleX = pulse; scaleY = pulse })
                Spacer(Modifier.height(12.dp))
                Text(tr("Money Note is locked", "Sổ Thu Chi đang khóa"), style = MaterialTheme.typography.titleMedium)
                Spacer(Modifier.height(20.dp))
                Button(onClick = onUnlock) { Icon(Icons.Default.Fingerprint, null); Spacer(Modifier.width(8.dp)); Text(tr("Unlock", "Mở khóa")) }
            }
        }
    }

    @Composable
    private fun App() {
        val nav = rememberNavController()
        val data by vm.data.collectAsStateWithLifecycle()
        val settings by vm.settings.collectAsStateWithLifecycle()
        val snack = remember { SnackbarHostState() }
        val scope = rememberCoroutineScope()
        val entry by nav.currentBackStackEntryAsState()
        val route = entry?.destination?.route?.substringBefore('?')
        val add by openAdd.collectAsStateWithLifecycle()

        var saves by rememberSaveable { mutableIntStateOf(0) }
        val msgDeleted = tr("Entry deleted", "Đã xóa ghi chép")
        val msgUndo = tr("Undo", "Hoàn tác")

        // The app theme can differ from the phone's, so set the status bar icons to match the page.
        val dark = LocalDark.current
        val view = LocalView.current
        LaunchedEffect(dark) {
            WindowCompat.getInsetsController(window, view).isAppearanceLightStatusBars = !dark
        }

        Scaffold(
            contentWindowInsets = WindowInsets(0),
            // Off the tabs there is no bottom bar to sit on, so clear the gesture area (and the add button on list screens).
            snackbarHost = {
                SnackbarHost(snack, if (route in R_.TABS) Modifier else Modifier.navigationBarsPadding().padding(bottom = if (route == R_.WALLETS || route == R_.CATEGORIES || route == R_.BUDGETS) 84.dp else 0.dp))
            },
            bottomBar = {
                AnimatedVisibility(route in R_.TABS, enter = slideInVertically { it } + fadeIn(), exit = slideOutVertically { it } + fadeOut()) {
                    BottomBar(nav, route) { nav.open(R_.ADD) }
                }
            },
            containerColor = MaterialTheme.colorScheme.background,
        ) { bars ->
            // The tab screens stop above the bottom bar, so their last rows can be scrolled into view.
            val tab = Modifier.statusBarsPadding().padding(bottom = bars.calculateBottomPadding())
            val snapshot = data
            if (snapshot == null) {
                Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) { CircularProgressIndicator() }
                return@Scaffold
            }
            NavHost(
                // No padding for the bottom bar: it floats, and lists scroll underneath it (each tab leaves room at its end).
                nav, R_.HOME, Modifier.fillMaxSize(),
                // Tabs cross-fade with a slight zoom; detail screens slide in from the right; a new entry rises from below.
                enterTransition = {
                    when {
                        isTab(targetState) && isTab(initialState) -> fadeIn(tween(260, delayMillis = 60)) + scaleIn(tween(260, delayMillis = 60), initialScale = 0.96f)
                        target(targetState) == R_.ADD -> slideInVertically(tween(320, easing = FastOutSlowInEasing)) { it / 4 } + fadeIn(tween(220))
                        else -> slideInHorizontally(tween(320, easing = FastOutSlowInEasing)) { it / 3 } + fadeIn(tween(220))
                    }
                },
                exitTransition = {
                    if (isTab(targetState) && isTab(initialState)) fadeOut(tween(120))
                    else fadeOut(tween(200)) + scaleOut(tween(300), targetScale = 0.97f)
                },
                popEnterTransition = { fadeIn(tween(250)) + scaleIn(tween(300), initialScale = 0.97f) },
                popExitTransition = {
                    when {
                        target(initialState) == R_.ADD -> slideOutVertically(tween(260)) { it / 4 } + fadeOut(tween(200))
                        isTab(initialState) -> fadeOut(tween(150))
                        else -> slideOutHorizontally(tween(260)) { it / 3 } + fadeOut(tween(200))
                    }
                },
            ) {
                composable(R_.HOME) { e ->
                    Box(tab) { HomeScreen(
                        snapshot, settings.hideAmounts, onToggleHide = { vm.updateSettings { it.copy(hideAmounts = !it.hideAmounts) } },
                        onOpenTxn = { nav.open("${R_.ADD}?id=${it.id}") },
                        onSeeHistory = { nav.tab(R_.HISTORY) }, onSeeStats = { nav.tab(R_.STATS) },
                        onWallets = { nav.open(R_.WALLETS) }, onBudgets = { nav.open(R_.BUDGETS) },
                        onCategories = { nav.open(R_.CATEGORIES) },
                        onNew = { nav.open("${R_.ADD}?type=$it") },
                    ) }
                }
                composable(R_.HISTORY) {
                    Box(tab) {
                        HistoryScreen(snapshot, onOpenTxn = { nav.open("${R_.ADD}?id=${it.id}") })
                    }
                }
                composable(
                    "${R_.DETAIL}?month={month}&cat={cat}",
                    listOf(navArgument("month") { type = NavType.StringType; nullable = true }, navArgument("cat") { type = NavType.LongType; defaultValue = -1L }),
                ) { e ->
                    Box(Modifier.statusBarsPadding()) {
                        HistoryScreen(
                            snapshot,
                            initialMonth = e.arguments?.getString("month")?.let { runCatching { YearMonth.parse(it) }.getOrNull() },
                            initialCategory = e.arguments?.getLong("cat")?.takeIf { it >= 0 },
                            onBack = { nav.back(e) },
                            onOpenTxn = { nav.open("${R_.ADD}?id=${it.id}") },
                        )
                    }
                }
                composable(R_.STATS) {
                    Box(tab) {
                        StatsScreen(snapshot) { cat, month -> nav.open("${R_.DETAIL}?month=$month&cat=${cat ?: -1}") }
                    }
                }
                composable(R_.SETTINGS) {
                    Box(tab) {
                        SettingsScreen(
                            settings, snack,
                            SettingsActions(
                                update = vm::updateSettings, backupJson = vm::backupJson, csv = vm::csv,
                                restore = vm::restore, deleteAll = vm::deleteAll,
                                openWallets = { nav.open(R_.WALLETS) }, openCategories = { nav.open(R_.CATEGORIES) },
                                openBudgets = { nav.open(R_.BUDGETS) },
                            ),
                        )
                    }
                }
                composable(
                    "${R_.ADD}?id={id}&type={type}",
                    listOf(navArgument("id") { type = NavType.LongType; defaultValue = -1L }, navArgument("type") { type = NavType.StringType; defaultValue = TxnType.EXPENSE.name }),
                ) { e ->
                    val id = e.arguments?.getLong("id") ?: -1L
                    val editing = remember(id) { snapshot.txns.firstOrNull { it.id == id } }
                    AddTxnScreen(
                        snapshot, editing,
                        startType = runCatching { TxnType.valueOf(e.arguments?.getString("type")!!) }.getOrDefault(TxnType.EXPENSE),
                        onSave = { if (e.onTop()) { vm.saveTxn(it); saves++; nav.popBackStack() } },
                        onDelete = { t ->
                            if (e.onTop()) {
                                vm.deleteTxn(t); nav.popBackStack()
                                scope.launch { if (snack.showSnackbar(msgDeleted, msgUndo, duration = SnackbarDuration.Long) == SnackbarResult.ActionPerformed) vm.saveTxn(t) }
                            }
                        },
                        onManageCategories = { nav.open("${R_.CATEGORIES}?type=$it") },
                        onAddCategory = vm::saveCategory,
                        onBack = { nav.back(e) },
                    )
                }
                composable(R_.WALLETS) { e ->
                    WalletsScreen(snapshot, snack, vm::saveWallet, vm::removeWallet, onTransfer = { nav.open("${R_.ADD}?type=${TxnType.TRANSFER}") }, onBack = { nav.back(e) })
                }
                composable(R_.BUDGETS) { e -> BudgetsScreen(snapshot, vm::setBudget) { nav.back(e) } }
                composable(
                    "${R_.CATEGORIES}?type={type}",
                    listOf(navArgument("type") { type = NavType.StringType; defaultValue = TxnType.EXPENSE.name }),
                ) { e ->
                    val start = runCatching { TxnType.valueOf(e.arguments?.getString("type")!!) }.getOrDefault(TxnType.EXPENSE)
                    CategoriesScreen(snapshot, snack, start, vm::saveCategory, vm::removeCategory) { nav.back(e) }
                }
            }
            SavedBurst(saves)
            // A tapped reminder asks for the new-entry screen. Here, not higher up: on a cold start the data is still
            // loading there and navigating before NavHost exists crashes.
            LaunchedEffect(add) { if (add) { openAdd.value = false; nav.open(R_.ADD) } }
        }
    }

    /**
     * Flat bar: two tabs, the "+" in the middle (the app's main action), two tabs.
     * The selected tab is in full ink, the rest grey.
     */
    @Composable
    private fun BottomBar(nav: NavHostController, route: String?, onAdd: () -> Unit) {
        data class Tab(val route: String, val icon: ImageVector, val label: String)
        val tabs = listOf(
            Tab(R_.HOME, Icons.Outlined.Home, tr("Overview", "Tổng quan")),
            Tab(R_.HISTORY, Icons.AutoMirrored.Outlined.ReceiptLong, tr("History", "Lịch sử")),
            Tab(R_.STATS, Icons.Outlined.PieChart, tr("Reports", "Thống kê")),
            Tab(R_.SETTINGS, Icons.Outlined.Settings, tr("Settings", "Cài đặt")),
        )
        Column(Modifier.fillMaxWidth().background(MaterialTheme.colorScheme.surface)) {
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
            Row(
                Modifier.fillMaxWidth().navigationBarsPadding().height(66.dp).padding(horizontal = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                @Composable
                fun TabItem(t: Tab, m: Modifier) {
                    val sel = route == t.route
                    val color by animateColorAsState(
                        if (sel) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant, label = "tab",
                    )
                    Column(
                        m.fillMaxHeight().clip(RoundedCornerShape(20.dp)).clickable { nav.tab(t.route) },
                        horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center,
                    ) {
                        // The icon pops when its tab is picked.
                        val pop by animateFloatAsState(if (sel) 1.08f else 1f, spring(dampingRatio = 0.35f, stiffness = Spring.StiffnessMediumLow), label = "pop")
                        Box(Modifier.padding(vertical = 3.dp)) {
                            Icon(t.icon, null, tint = color, modifier = Modifier.size(24.dp).graphicsLayer { scaleX = pop; scaleY = pop })
                        }
                        Spacer(Modifier.height(2.dp))
                        Text(t.label, fontSize = 11.sp, color = color, fontWeight = if (sel) FontWeight.SemiBold else FontWeight.Medium, maxLines = 1)
                    }
                }
                TabItem(tabs[0], Modifier.weight(1f))
                TabItem(tabs[1], Modifier.weight(1f))
                Box(Modifier.weight(1f), contentAlignment = Alignment.Center) {
                    // Spins a quarter turn when the bar appears, like it's ready to add.
                    val spin = remember { Animatable(-90f) }
                    LaunchedEffect(Unit) { spin.animateTo(0f, spring(dampingRatio = 0.5f, stiffness = Spring.StiffnessLow)) }
                    Box(
                        Modifier.size(50.dp).bounceClick(shape = CircleShape, onClick = onAdd)
                            .background(MaterialTheme.colorScheme.primary),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            Icons.Default.Add, tr("New entry", "Ghi chép mới"), tint = MaterialTheme.colorScheme.onPrimary,
                            modifier = Modifier.size(26.dp).graphicsLayer { rotationZ = spin.value },
                        )
                    }
                }
                TabItem(tabs[2], Modifier.weight(1f))
                TabItem(tabs[3], Modifier.weight(1f))
            }
        }
    }

    /** False once this screen has started to leave: a second tap then must not act again. */
    private fun NavBackStackEntry.onTop() = lifecycle.currentState == Lifecycle.State.RESUMED

    private fun NavHostController.back(from: NavBackStackEntry) { if (from.onTop()) popBackStack() }

    /** Tapping twice quickly opens the screen once. */
    private fun NavHostController.open(route: String) = navigate(route) { launchSingleTop = true }

    private fun target(e: NavBackStackEntry) = e.destination.route?.substringBefore('?')
    private fun isTab(e: NavBackStackEntry) = target(e) in R_.TABS

    /**
     * Switch tabs without piling up screens: back from any tab goes to Overview. Overview itself is just
     * "close everything above it": restoring a saved state for it would bring back the tab you just left,
     * because popUpTo(HOME) saves that tab under Overview's key.
     */
    private fun NavHostController.tab(route: String) {
        if (route == R_.HOME) { popBackStack(R_.HOME, inclusive = false); return }
        navigate(route) {
            popUpTo(R_.HOME) { saveState = true }
            launchSingleTop = true
            restoreState = true
        }
    }
}
