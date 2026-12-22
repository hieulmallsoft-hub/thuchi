package com.sothuchi.app

import com.sothuchi.app.ui.LocalHideAmounts
import androidx.activity.compose.BackHandler
import androidx.compose.animation.ExperimentalSharedTransitionApi
import androidx.compose.animation.SharedTransitionLayout
import androidx.compose.animation.AnimatedContentScope
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.ui.unit.IntOffset
import kotlin.math.roundToInt
import androidx.compose.animation.core.LinearOutSlowInEasing
import androidx.compose.ui.layout.onSizeChanged
import com.sothuchi.app.ui.components.AddFan
import androidx.compose.ui.platform.LocalContext
import com.sothuchi.app.data.AchievementStore
import com.sothuchi.app.data.Wallpaper
import com.sothuchi.app.domain.Achievement
import com.sothuchi.app.domain.earned
import com.sothuchi.app.ui.voice.VoiceScreen
import com.sothuchi.app.ui.voice.VoiceAdDialog
import com.sothuchi.app.ui.fx.AchievementUnlock
import com.sothuchi.app.ui.fx.CatPeek
import com.sothuchi.app.ui.fx.CatLoading
import com.sothuchi.app.ui.fx.CatBusyPill
import com.sothuchi.app.ui.fx.PawTapFx
import com.sothuchi.app.ui.components.PawSwipe
import com.sothuchi.app.ui.components.SaveFx
import com.sothuchi.app.ui.components.SaveKind
import com.sothuchi.app.ui.motion.LocalReduceMotion
import com.sothuchi.app.ui.motion.Motion
import com.sothuchi.app.ui.motion.rememberReduceMotion
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.runtime.setValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.animation.core.animateFloatAsState
import com.sothuchi.app.ui.components.SavedBurst
import androidx.compose.foundation.Image
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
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
import androidx.compose.ui.platform.LocalDensity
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
import com.sothuchi.app.domain.toBase
import com.sothuchi.app.ui.LocalVi
import com.sothuchi.app.ui.screens.*
import com.sothuchi.app.ui.theme.AppTheme
import com.sothuchi.app.ui.tr
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.launch
import java.time.YearMonth

/** How far the add button stands above the bottom bar; content scrolls under that strip. */
private val BUTTON_RISE = 18.dp

/** The cat's paw sweeps across the screen at most this often. */
private const val PAW_EVERY_MS = 25_000L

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
    const val GIFTS = "gifts"
    const val CATEGORIES = "categories"
    const val ACCOUNT = "account"
    /** Listening for a spoken entry: a full screen with the cat, not a tab. */
    const val VOICE = "voice"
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
        com.google.android.gms.ads.MobileAds.initialize(this)
        // Asks for consent where the law needs it, before any ad is loaded.
        com.sothuchi.app.ads.AdConsent.gather(this) {}
        // Rotating or switching theme recreates the activity: keep the unlocked state instead of asking again.
        // A restore long after the save (the process was killed in the background) locks again.
        val savedAt = savedInstanceState?.getLong(KEY_SAVED_AT, 0L) ?: 0L
        val now = SystemClock.elapsedRealtime()
        val recent = savedAt in 1..now && now - savedAt <= RELOCK_AFTER_MS
        locked = vm.settings.value.lockOn && !(recent && savedInstanceState?.getBoolean(KEY_LOCKED, true) == false)
        if (savedInstanceState == null) handle(intent)
        Wallpaper.load(this)
        setContent {
            val settings by vm.settings.collectAsStateWithLifecycle()
            // Before anything is drawn: dates, separators and symbols follow the language.
            com.sothuchi.app.l10n.L10n.use(settings.lang)
            CompositionLocalProvider(
                LocalVi provides settings.vi, com.sothuchi.app.ui.LocalLang provides settings.lang, com.sothuchi.app.ui.LocalCurrency provides settings.currency, LocalHideAmounts provides settings.hideAmounts, LocalReduceMotion provides rememberReduceMotion(),
            ) {
                AppTheme(settings.theme, wallpaper = com.sothuchi.app.data.Wallpaper.active) {
                    // Behind everything: the chosen wallpaper (nothing when there is none).
                    com.sothuchi.app.ui.components.WallpaperLayer(LocalDark.current)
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
                .setTitle(com.sothuchi.app.l10n.L10n.pick(vm.settings.value.lang, "Unlock Mewney", "Mở khóa Mewney"))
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
                Text(tr("Mewney is locked", "Mewney đang khóa"), style = MaterialTheme.typography.titleMedium)
                Spacer(Modifier.height(20.dp))
                Button(onClick = onUnlock) { Icon(Icons.Default.Fingerprint, null); Spacer(Modifier.width(8.dp)); Text(tr("Unlock", "Mở khóa")) }
            }
        }
    }

    @OptIn(ExperimentalSharedTransitionApi::class)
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
        val sync by vm.sync.state.collectAsStateWithLifecycle()
        val rates by vm.rates.collectAsStateWithLifecycle()

        var saves by rememberSaveable { mutableIntStateOf(0) }
        // What to play for the last save, and where its coins should fly (the balance, when we came from Overview).
        var savedKind by rememberSaveable { mutableStateOf(SaveKind.CHECK.name) }
        var savedToBalance by rememberSaveable { mutableStateOf(false) }
        // The add menu that fans out of the "+" button.
        var fan by remember { mutableStateOf(false) }
        var voiceAd by remember { mutableStateOf(false) }
        val voiceNoAd = tr("No ad is ready right now. Try again in a moment.", "Chưa có quảng cáo lúc này, thử lại sau ít phút nhé.")
        BackHandler(enabled = fan) { fan = false }
        // The paw sweep is a treat, not a habit: only when coming to Overview or Reports from another tab, and
        // at most once every PAW_EVERY_MS.
        var paws by rememberSaveable { mutableIntStateOf(0) }
        var prevRoute by remember { mutableStateOf<String?>(null) }
        var lastPaw by remember { mutableLongStateOf(0L) }
        val calm = LocalReduceMotion.current
        LaunchedEffect(route) {
            fan = false
            val from = prevRoute
            prevRoute = route
            if (!calm && from in R_.TABS && route in R_.TABS && from != route && (route == R_.HOME || route == R_.STATS)) {
                val now = SystemClock.elapsedRealtime()
                if (lastPaw == 0L || now - lastPaw > PAW_EVERY_MS) { lastPaw = now; paws++ }
            }
        }
        // Badges: what the entries reach is compared with what was already unlocked. The first look records
        // silently; only goals reached afterwards are celebrated (one at a time, never over a screen change).
        val context = LocalContext.current
        val achievements = remember { AchievementStore(context) }
        var unlockedIds by remember { mutableStateOf(achievements.unlocked()) }
        var celebrate by remember { mutableStateOf<Achievement?>(null) }
        val txnsNow = data?.txns
        LaunchedEffect(txnsNow) {
            val list = txnsNow ?: return@LaunchedEffect
            val reached = earned(list)
            val fresh = reached.filter { it.id !in achievements.unlocked() }
            val celebrateIt = achievements.started && fresh.isNotEmpty() && !calm
            achievements.record(reached)
            unlockedIds = achievements.unlocked()
            if (celebrateIt && celebrate == null) celebrate = fresh.first()
        }
        // Bill photos whose entry no longer exists are removed once, at the start (never while an entry is being made).
        var pruned by remember { mutableStateOf(false) }
        LaunchedEffect(txnsNow) {
            val list = txnsNow ?: return@LaunchedEffect
            if (pruned) return@LaunchedEffect
            pruned = true
            kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) { com.sothuchi.app.data.PhotoStore.prune(context, list.map { it.createdAt }.toSet()) }
        }
        var pawTaps by remember { mutableIntStateOf(0) }
        LaunchedEffect(fan) { if (fan && !calm) pawTaps++ }
        val msgDeleted = tr("Entry deleted", "Đã xóa ghi chép")
        val msgUndo = tr("Undo", "Hoàn tác")
        // Deleting always offers Undo, from the edit screen and from a swipe in History.
        val deleteWithUndo: (com.sothuchi.app.data.Txn) -> Unit = { t ->
            // The list shows amounts in the main currency; undo must bring back what was stored.
            val t = data?.txns?.firstOrNull { it.id == t.id } ?: t
            vm.deleteTxn(t)
            scope.launch {
                snack.currentSnackbarData?.dismiss()
                if (snack.showSnackbar(msgDeleted, msgUndo, duration = SnackbarDuration.Long) == SnackbarResult.ActionPerformed) vm.saveTxn(t)
            }
        }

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
                    BottomBar(nav, route, fan) { fan = !fan }
                }
            },
            containerColor = MaterialTheme.colorScheme.background,
        ) { bars ->
            // The tab screens stop above the bottom bar, so their last rows can be scrolled into view.
            val tab = Modifier.statusBarsPadding().padding(bottom = (bars.calculateBottomPadding() - BUTTON_RISE).coerceAtLeast(0.dp))
            val snapshot = remember(data, rates, settings.currency) { data?.toBase(settings.currency, rates) }
            if (snapshot == null) {
                Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) { CatLoading(message = tr("Loading…", "Đang tải…")) }
                return@Scaffold
            }
            SharedTransitionLayout {
            // The balance card on Overview and the total on Wallets are one shape that moves between the two screens.
            @Composable
            fun AnimatedContentScope.sharedBalance(): Modifier = with(this@SharedTransitionLayout) {
                Modifier.sharedBounds(rememberSharedContentState("balance"), this@sharedBalance, boundsTransform = { _, _ -> Motion.settle() })
            }
            NavHost(
                // No padding for the bottom bar: it floats, and lists scroll underneath it (each tab leaves room at its end).
                nav, R_.HOME, Modifier.fillMaxSize(),
                // Tabs fade through (the old one fades, then the new one fades in with a slight zoom); detail screens
                // slide in softly from the right while the old one drifts left; a new entry rises from the bottom like a
                // sheet while the screen under it recedes. Going back runs the same moves in reverse, which is what
                // the system's back gesture scrubs through.
                // With a wallpaper the screens are see-through, so every change is a plain fade instead of a slide.
                enterTransition = {
                    if (Wallpaper.active) fadeIn(tween(Motion.STANDARD, Motion.FADE_OUT)) else when {
                        isTab(targetState) && isTab(initialState) ->
                            fadeIn(tween(Motion.STANDARD - Motion.FADE_OUT, Motion.FADE_OUT, Motion.Decelerate)) +
                                scaleIn(tween(Motion.STANDARD - Motion.FADE_OUT, Motion.FADE_OUT, Motion.Decelerate), initialScale = 0.96f)
                        target(targetState) == R_.ADD -> slideInVertically(Motion.standard(Motion.SHEET)) { it }
                        else -> slideInHorizontally(Motion.standard()) { it / 4 } + fadeIn(Motion.standard(Motion.STANDARD - 60))
                    }
                },
                exitTransition = {
                    if (Wallpaper.active) fadeOut(tween(Motion.FADE_OUT)) else when {
                        isTab(targetState) && isTab(initialState) -> fadeOut(tween(Motion.FADE_OUT, easing = Motion.Accelerate))
                        target(targetState) == R_.ADD -> fadeOut(Motion.leave(Motion.SHEET), targetAlpha = 0.5f) + scaleOut(Motion.leave(Motion.SHEET), targetScale = 0.95f)
                        else -> slideOutHorizontally(Motion.leave()) { -it / 6 } + fadeOut(Motion.leave(), targetAlpha = 0.4f)
                    }
                },
                popEnterTransition = {
                    if (Wallpaper.active) fadeIn(tween(Motion.STANDARD, Motion.FADE_OUT)) else when {
                        isTab(targetState) && isTab(initialState) ->
                            fadeIn(tween(Motion.STANDARD - Motion.FADE_OUT, Motion.FADE_OUT, Motion.Decelerate)) +
                                scaleIn(tween(Motion.STANDARD - Motion.FADE_OUT, Motion.FADE_OUT, Motion.Decelerate), initialScale = 0.96f)
                        target(initialState) == R_.ADD -> fadeIn(Motion.standard(Motion.SHEET)) + scaleIn(Motion.standard(Motion.SHEET), initialScale = 0.95f)
                        else -> slideInHorizontally(Motion.standard()) { -it / 6 } + fadeIn(Motion.standard())
                    }
                },
                popExitTransition = {
                    if (Wallpaper.active) fadeOut(tween(Motion.FADE_OUT)) else when {
                        isTab(targetState) && isTab(initialState) -> fadeOut(tween(Motion.FADE_OUT, easing = Motion.Accelerate))
                        target(initialState) == R_.ADD -> slideOutVertically(Motion.leave(Motion.SHEET)) { it }
                        else -> slideOutHorizontally(Motion.leave()) { it / 4 } + fadeOut(Motion.leave())
                    }
                },
            ) {
                composable(R_.HOME) { e ->
                    Box(tab) { HomeScreen(
                        snapshot, vm.mascot, settings.hideAmounts, onToggleHide = { vm.updateSettings { it.copy(hideAmounts = !it.hideAmounts) } },
                        onOpenTxn = { nav.open("${R_.ADD}?id=${it.id}") },
                        onSeeHistory = { nav.tab(R_.HISTORY) }, onSeeStats = { nav.tab(R_.STATS) },
                        onWallets = { nav.open(R_.WALLETS) }, onBudgets = { nav.open(R_.BUDGETS) },
                        onCoach = { if (it == com.sothuchi.app.ui.mascot.CoachTarget.BUDGETS) nav.open(R_.BUDGETS) else nav.tab(R_.STATS) },
                        onCategories = { nav.open(R_.CATEGORIES) },
                        onNew = { nav.open("${R_.ADD}?type=$it") },
                        balanceModifier = sharedBalance(),
                    ) }
                }
                composable(R_.HISTORY) {
                    Box(tab) {
                        HistoryScreen(snapshot, onOpenTxn = { nav.open("${R_.ADD}?id=${it.id}") }, onDelete = deleteWithUndo)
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
                            onDelete = deleteWithUndo,
                        )
                    }
                }
                composable(R_.STATS) {
                    Box(tab) {
                        StatsScreen(snapshot, unlockedIds) { cat, month -> nav.open("${R_.DETAIL}?month=$month&cat=${cat ?: -1}") }
                    }
                }
                composable(R_.SETTINGS) {
                    Box(tab) {
                        SettingsScreen(
                            settings, snack, sync,
                            SettingsActions(
                                update = vm::updateSettings, backupJson = vm::backupJson, csv = vm::csv,
                                restore = vm::restore, deleteAll = vm::deleteAll,
                                openWallets = { nav.open(R_.WALLETS) }, openCategories = { nav.open(R_.CATEGORIES) },
                                openBudgets = { nav.open(R_.BUDGETS) }, openGifts = { nav.open(R_.GIFTS) }, openAccount = { nav.open(R_.ACCOUNT) },
                                adChoices = if (com.sothuchi.app.ads.AdConsent.privacyOptionsRequired(this@MainActivity)) ({ com.sothuchi.app.ads.AdConsent.showPrivacyOptions(this@MainActivity) }) else null,
                                openPrivacyPolicy = {
                                    startActivity(android.content.Intent(android.content.Intent.ACTION_VIEW, android.net.Uri.parse(com.sothuchi.app.ui.screens.PRIVACY_POLICY_URL)))
                                },
                                switchCurrency = vm::switchCurrency, undoConversion = vm::undoConversion,
                                relabel = vm::relabelDefaults,
                            ),
                        )
                        // A cat looks over the edge of the bar now and then (not while animations are off).
                        CatPeek(Modifier.align(Alignment.BottomEnd).padding(end = 24.dp))
                    }
                }
                composable(
                    "${R_.ADD}?id={id}&type={type}&amount={amount}&cat={cat}&note={note}",
                    listOf(
                        navArgument("id") { type = NavType.LongType; defaultValue = -1L },
                        navArgument("type") { type = NavType.StringType; defaultValue = TxnType.EXPENSE.name },
                        navArgument("amount") { type = NavType.LongType; defaultValue = 0L },
                        navArgument("cat") { type = NavType.LongType; defaultValue = -1L },
                        navArgument("note") { type = NavType.StringType; defaultValue = "" },
                    ),
                ) { e ->
                    val id = e.arguments?.getLong("id") ?: -1L
                    // The form works in each wallet's own money, so it reads the data as stored.
                    val stored = snapshot.raw ?: snapshot
                    val editing = remember(id) { stored.txns.firstOrNull { it.id == id } }
                    AddTxnScreen(
                        stored, editing, rates = rates,
                        prefillAmount = e.arguments?.getLong("amount") ?: 0L,
                        prefillCategory = e.arguments?.getLong("cat")?.takeIf { it > 0 },
                        prefillNote = e.arguments?.getString("note").orEmpty(),
                        startType = runCatching { TxnType.valueOf(e.arguments?.getString("type")!!) }.getOrDefault(TxnType.EXPENSE),
                        onSave = {
                            if (e.onTop()) {
                                // New income and spending get their own reward; a correction just gets the check mark.
                                savedKind = (if (editing != null) SaveKind.CHECK else when (it.type) {
                                    TxnType.INCOME -> SaveKind.COIN
                                    TxnType.EXPENSE -> SaveKind.RECEIPT
                                    TxnType.TRANSFER -> SaveKind.CHECK
                                }).name
                                savedToBalance = nav.previousBackStackEntry?.destination?.route?.substringBefore('?') == R_.HOME
                                vm.saveTxn(it); saves++; nav.popBackStack()
                            }
                        },
                        onDelete = { t ->
                            if (e.onTop()) {
                                nav.popBackStack(); deleteWithUndo(t)
                            }
                        },
                        onManageCategories = { nav.open("${R_.CATEGORIES}?type=$it") },
                        onAddCategory = vm::saveCategory,
                        onBack = { nav.back(e) },
                    )
                }
                composable(R_.VOICE) { e ->
                    val currencyHere = com.sothuchi.app.ui.LocalCurrency.current
                    val voiceMsgNoSum = tr("Couldn't hear an amount: enter it below", "Chưa nghe rõ số tiền: bạn nhập thêm bên dưới")
                    // Replaces the listening screen, so Back from the form returns to Overview, not to the mic.
                    VoiceScreen(
                        onHeard = { said ->
                            val heard = com.sothuchi.app.domain.parseVoice(said, snapshot.categories, com.sothuchi.app.domain.fractionDigits(currencyHere), currencyHere == "VND")
                            nav.navigate("${R_.ADD}?type=${heard.type.name}&amount=${heard.amount}&cat=${heard.categoryId ?: -1}&note=${android.net.Uri.encode(heard.note)}") {
                                popUpTo(R_.VOICE) { inclusive = true }
                            }
                            if (heard.amount == 0L) scope.launch { snack.currentSnackbarData?.dismiss(); snack.showSnackbar(voiceMsgNoSum) }
                        },
                        onTyping = { nav.navigate(R_.ADD) { popUpTo(R_.VOICE) { inclusive = true } } },
                        onBack = { nav.back(e) },
                        categoryNames = snapshot.categories.filter { !it.archived }.map { it.name },
                    )
                }
                composable(R_.WALLETS) { e ->
                    WalletsScreen(
                        snapshot, snack, vm::saveWallet, vm::removeWallet, onTransfer = { nav.open("${R_.ADD}?type=${TxnType.TRANSFER}") },
                        onBack = { nav.back(e) }, heroModifier = sharedBalance(),
                    )
                }
                composable(R_.ACCOUNT) { e -> AccountScreen(vm.cloud, sync, vm.sync::syncNow, { vm.sync.deleteAccount() }) { nav.back(e) } }
                composable(R_.BUDGETS) { e -> BudgetsScreen(snapshot, vm::setBudget) { nav.back(e) } }
                composable(R_.GIFTS) { e ->
                    GiftBookScreen(
                        snapshot.gifts, settings.currency, vm::saveGift, vm::removeGift,
                        onBack = { nav.back(e) },
                    )
                }
                composable(
                    "${R_.CATEGORIES}?type={type}",
                    listOf(navArgument("type") { type = NavType.StringType; defaultValue = TxnType.EXPENSE.name }),
                ) { e ->
                    val start = runCatching { TxnType.valueOf(e.arguments?.getString("type")!!) }.getOrDefault(TxnType.EXPENSE)
                    CategoriesScreen(snapshot, snack, start, vm::saveCategory, vm::removeCategory) { nav.back(e) }
                }
            }
            }
            Box(Modifier.fillMaxSize().statusBarsPadding().padding(top = 8.dp), contentAlignment = Alignment.TopCenter) {
                CatBusyPill(sync.syncing, tr("Syncing…", "Đang đồng bộ…"))
            }
            PawSwipe(paws)
            PawTapFx(pawTaps, (bars.calculateBottomPadding() - BUTTON_RISE).coerceAtLeast(0.dp))
            AchievementUnlock(celebrate, onDone = { celebrate = null })
            SaveFx(saves, runCatching { SaveKind.valueOf(savedKind) }.getOrDefault(SaveKind.CHECK), savedToBalance)
            AddFan(
                fan, (bars.calculateBottomPadding() - BUTTON_RISE).coerceAtLeast(0.dp), onDismiss = { fan = false },
                onPick = { type -> fan = false; nav.open("${R_.ADD}?type=${type.name}") },
                onVoice = {
                    fan = false
                    // Each account's first uses are free; after that, one ad buys one more.
                    if (vm.voiceQuota.spend(vm.voiceAccount.value)) nav.open(R_.VOICE) else voiceAd = true
                },
            )
            if (voiceAd) VoiceAdDialog(
                onLater = { voiceAd = false },
                onWatch = {
                    voiceAd = false
                    val account = vm.voiceAccount.value
                    // Asks for consent first where the law needs it, then loads the ad only if ads may be requested.
                    com.sothuchi.app.ads.AdConsent.gather(this@MainActivity) {
                        if (!com.sothuchi.app.ads.AdConsent.canRequestAds(this@MainActivity)) {
                            android.widget.Toast.makeText(this@MainActivity, voiceNoAd, android.widget.Toast.LENGTH_SHORT).show()
                        } else com.sothuchi.app.ads.RewardedVoice.load(this@MainActivity) { ready ->
                            if (!ready) {
                                android.widget.Toast.makeText(this@MainActivity, voiceNoAd, android.widget.Toast.LENGTH_SHORT).show()
                            } else {
                                com.sothuchi.app.ads.RewardedVoice.show(
                                    this@MainActivity,
                                    onEarned = {
                                        vm.voiceQuota.addBonus(account)
                                        if (vm.voiceQuota.spend(account)) nav.open(R_.VOICE)
                                    },
                                    onFailed = { android.widget.Toast.makeText(this@MainActivity, voiceNoAd, android.widget.Toast.LENGTH_SHORT).show() },
                                )
                            }
                        }
                    }
                },
            )
            sync.conflict?.let { ConflictDialog(it.phoneEntries, it.accountEntries, vm.sync::keepPhone, vm.sync::keepAccount, vm.sync::later) }
            // A tapped reminder asks for the new-entry screen. Here, not higher up: on a cold start the data is still
            // loading there and navigating before NavHost exists crashes.
            LaunchedEffect(add) { if (add) { openAdd.value = false; nav.open(R_.ADD) } }
        }
    }

    /**
     * Rounded bar: two tabs, the "+" in the middle (the app's main action), two tabs. The pink pill under the
     * selected tab is one shape that slides to the next tab with a little spring. The "+" turns into a cross
     * while its menu is open.
     */
    @Composable
    private fun BottomBar(nav: NavHostController, route: String?, fanOpen: Boolean, onFab: () -> Unit) {
        data class Tab(val route: String, val icon: ImageVector, val label: String, val slot: Int)
        val tabs = listOf(
            Tab(R_.HOME, Icons.Outlined.Home, tr("Overview", "Tổng quan"), 0),
            Tab(R_.HISTORY, Icons.AutoMirrored.Outlined.ReceiptLong, tr("History", "Lịch sử"), 1),
            Tab(R_.STATS, Icons.Outlined.PieChart, tr("Reports", "Thống kê"), 3),
            Tab(R_.SETTINGS, Icons.Outlined.Settings, tr("Settings", "Cài đặt"), 4),
        )
        Box(
            Modifier.fillMaxWidth()
                .padding(top = BUTTON_RISE)
                .shadow(14.dp, RoundedCornerShape(topStart = 30.dp, topEnd = 30.dp), clip = false, spotColor = Color(0x40C07A6A), ambientColor = Color(0x30C07A6A))
                .background(MaterialTheme.colorScheme.surface, RoundedCornerShape(topStart = 30.dp, topEnd = 30.dp)),
        ) {
            BoxWithConstraints(Modifier.fillMaxWidth().navigationBarsPadding().height(74.dp).padding(horizontal = 8.dp)) {
                val slotWidth = maxWidth / 5
                // The pill remembers the last tab, so it stays put while the bar slides away on other screens.
                val current = tabs.firstOrNull { it.route == route }?.slot
                var slot by remember { mutableIntStateOf(current ?: 0) }
                LaunchedEffect(current) { if (current != null) slot = current }
                val pillAt by animateFloatAsState(slot.toFloat(), spring(dampingRatio = 0.72f, stiffness = Spring.StiffnessMediumLow), label = "pillAt")
                Box(
                    Modifier.offset { IntOffset((pillAt * slotWidth.toPx()).roundToInt(), 8.dp.roundToPx()) }
                        .width(slotWidth).height(58.dp).padding(horizontal = 1.dp)
                        .clip(RoundedCornerShape(20.dp)).background(MaterialTheme.colorScheme.primaryContainer),
                )
                Row(Modifier.fillMaxSize(), verticalAlignment = Alignment.CenterVertically) {
                    @Composable
                    fun TabItem(t: Tab, m: Modifier) {
                        val sel = route == t.route
                        val color by animateColorAsState(
                            if (sel) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant, Motion.micro(), label = "tab",
                        )
                        Column(
                            m.padding(horizontal = 1.dp).height(58.dp).clip(RoundedCornerShape(20.dp)).clickable { nav.tab(t.route) },
                            horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center,
                        ) {
                            // The icon pops and lifts a little when its tab is picked, and settles back when it isn't.
                            val pop by animateFloatAsState(if (sel) 1.12f else 1f, Motion.bouncy(), label = "pop")
                            val lift by animateFloatAsState(if (sel) -2f else 0f, Motion.bouncy(), label = "lift")
                            Icon(
                                t.icon, null, tint = color,
                                modifier = Modifier.size(24.dp).graphicsLayer { scaleX = pop; scaleY = pop; translationY = lift * density },
                            )
                            Spacer(Modifier.height(2.dp))
                            Text(
                                t.label, style = MaterialTheme.typography.labelSmall, color = color,
                                fontSize = (11f / maxOf(1f, LocalDensity.current.fontScale / 1.1f)).sp, letterSpacing = 0.sp,
                                fontWeight = if (sel) FontWeight.ExtraBold else FontWeight.SemiBold, maxLines = 1,
                            )
                        }
                    }
                    TabItem(tabs[0], Modifier.weight(1f))
                    TabItem(tabs[1], Modifier.weight(1f))
                    Box(Modifier.weight(1f), contentAlignment = Alignment.Center) {
                        // Spins a quarter turn when the bar appears, like it's ready to add.
                        val spin = remember { Animatable(-90f) }
                        LaunchedEffect(Unit) { spin.animateTo(0f, spring(dampingRatio = 0.5f, stiffness = Spring.StiffnessLow)) }
                        val turn by animateFloatAsState(if (fanOpen) 45f else 0f, Motion.bouncy(), label = "turn")
                        val pat = remember { Animatable(0f) }
                        val patScope = rememberCoroutineScope()
                        Box(Modifier.offset(y = (-14).dp)) {
                            Box(
                                Modifier.size(62.dp).bounceClick(shape = CircleShape, onClick = {
                                    // Runs alongside opening the menu; it never delays it.
                                    patScope.launch {
                                        pat.animateTo(1f, tween(Motion.QUICK - 10))
                                        pat.animateTo(0f, Motion.bouncy())
                                    }
                                    onFab()
                                })
                                    .background(MaterialTheme.colorScheme.surface).padding(4.dp)
                                    .clip(CircleShape).background(MaterialTheme.colorScheme.primary),
                                contentAlignment = Alignment.Center,
                            ) {
                                Icon(
                                    Icons.Default.Add, tr("New entry", "Ghi chép mới"), tint = MaterialTheme.colorScheme.onPrimary,
                                    modifier = Modifier.size(32.dp).graphicsLayer { rotationZ = spin.value + turn },
                                )
                            }
                            Image(
                                painterResource(R.drawable.paw_button), null,
                                Modifier.align(Alignment.TopEnd).offset(x = 9.dp, y = (-8).dp).size(28.dp).graphicsLayer {
                                    rotationZ = 22f - 30f * pat.value
                                    scaleX = 1f + 0.3f * pat.value
                                    scaleY = 1f + 0.3f * pat.value
                                },
                            )
                        }
                    }
                    TabItem(tabs[2], Modifier.weight(1f))
                    TabItem(tabs[3], Modifier.weight(1f))
                }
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
