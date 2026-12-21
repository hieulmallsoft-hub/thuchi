package com.sothuchi.app

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.sothuchi.app.data.ThemePref
import com.sothuchi.app.domain.Achievement
import com.sothuchi.app.domain.TreeStage
import com.sothuchi.app.ui.LocalVi
import com.sothuchi.app.ui.fx.AchievementBadge
import com.sothuchi.app.ui.fx.AchievementUnlock
import com.sothuchi.app.ui.fx.CatPeek
import com.sothuchi.app.ui.fx.CatRunner
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.platform.testTag
import com.sothuchi.app.ui.fx.ScratchReveal
import com.sothuchi.app.ui.fx.CatYarn
import com.sothuchi.app.ui.fx.FinancialTree
import com.sothuchi.app.ui.fx.FloatingDecor
import com.sothuchi.app.ui.fx.PageFlip
import com.sothuchi.app.ui.fx.PawCalendar
import com.sothuchi.app.ui.components.PawSwipe
import com.sothuchi.app.ui.components.SaveFx
import com.sothuchi.app.ui.components.SaveKind
import com.sothuchi.app.ui.fx.SavingsJar
import com.sothuchi.app.ui.fx.WalletOpening
import com.sothuchi.app.ui.motion.LocalReduceMotion
import com.sothuchi.app.ui.motion.rememberReduceMotion
import com.sothuchi.app.ui.theme.AppTheme
import java.time.YearMonth

/**
 * Debug builds only: each of the motion pieces on one page, driven by plain parameters (no entries are created
 * and nothing is stored), to look at their movement.
 * adb shell am start -n com.sothuchi.app/.FxGalleryActivity
 */
class FxGalleryActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            CompositionLocalProvider(LocalVi provides true, LocalReduceMotion provides rememberReduceMotion()) {
                AppTheme(ThemePref.LIGHT) {
                    Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) { Gallery() }
                }
            }
        }
    }
}

@Composable
private fun Gallery() {
    var stage by remember { mutableStateOf(TreeStage.SMALL) }
    var open by remember { mutableStateOf(false) }
    var month by remember { mutableStateOf(YearMonth.of(2026, 12)) }
    var saved by remember { mutableIntStateOf(0) }
    var kind by remember { mutableStateOf(SaveKind.COIN) }
    var paws by remember { mutableIntStateOf(0) }
    var unlocking by remember { mutableStateOf<Achievement?>(null) }
    val jarRate = listOf(0f, 0.18f, 0.42f, 0.7f)[saved % 4]

    Box(Modifier.fillMaxSize()) {
        Box(Modifier.fillMaxSize()) { FloatingDecor(Modifier.fillMaxSize(), seed = 5, count = 14) }
        Column(Modifier.safeDrawingPadding().verticalScroll(rememberScrollState()).padding(16.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
            Title("00b Mèo che mắt khi nhập mật khẩu")
            run {
                var pw by androidx.compose.runtime.remember { androidx.compose.runtime.mutableStateOf("") }
                var covering by androidx.compose.runtime.remember { androidx.compose.runtime.mutableStateOf(false) }
                val cover = androidx.compose.animation.core.animateFloatAsState(
                    if (covering) 1f else 0f, androidx.compose.animation.core.spring(dampingRatio = 0.7f, stiffness = 380f), label = "c",
                )
                com.sothuchi.app.ui.mascot.CatMascot(
                    com.sothuchi.app.ui.mascot.CatMood.IDLE, Modifier.align(Alignment.CenterHorizontally).width(140.dp),
                    adjust = { it.copy(cover = cover.value) },
                )
                androidx.compose.material3.OutlinedTextField(
                    pw, { pw = it }, Modifier.fillMaxWidth().testTag("pw").onFocusChanged { covering = it.isFocused },
                    label = { androidx.compose.material3.Text("Mật khẩu") },
                    visualTransformation = androidx.compose.ui.text.input.PasswordVisualTransformation(),
                )
            }
            Title("00a Mèo cào tường → màn login")
            ScratchReveal(Modifier.fillMaxWidth()) {
                Column(Modifier.fillMaxWidth().padding(8.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    androidx.compose.material3.OutlinedTextField("", {}, Modifier.fillMaxWidth(), label = { androidx.compose.material3.Text("Email") })
                    androidx.compose.material3.OutlinedTextField("", {}, Modifier.fillMaxWidth(), label = { androidx.compose.material3.Text("Mật khẩu") })
                    androidx.compose.material3.Button({}, Modifier.fillMaxWidth()) { androidx.compose.material3.Text("Đăng nhập") }
                }
            }
            Title("00 Cat Runner (đang tải)")
            CatRunner(Modifier.align(Alignment.CenterHorizontally), width = 200.dp)
            Title("01 Cat Yarn")
            CatYarn()
            Title("02 Cat Peek (lên sau 3,5 giây)")
            Box(Modifier.fillMaxWidth().height(84.dp)) { CatPeek(Modifier.align(Alignment.BottomCenter), firstAfterMs = 1500L, everyMs = 6000L) }
            Title("05 Hũ tiết kiệm + 06 Cây")
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.Bottom) {
                SavingsJar(saved = if (jarRate == 0f) 0 else 1_000_000L * (saved % 4), rate = jarRate, memoryKey = "gallery")
                FinancialTree(stage)
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Button({ saved++ }) { Text("Hũ +") }
                Button({ stage = TreeStage.entries[(stage.ordinal + 1) % TreeStage.entries.size] }) { Text(stage.name) }
            }
            Title("07 Lịch dấu chân + 10 Page flip")
            PageFlip(month, { a, b -> b > a }) { m ->
                PawCalendar(m, (1..m.lengthOfMonth()).filter { (it * 7 + m.monthValue) % 3 != 0 }.toSet(), Modifier.fillMaxWidth())
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Button({ month = month.minusMonths(1) }) { Text("‹") }
                Button({ month = month.plusMonths(1) }) { Text("›") }
            }
            Title("08 Ví mở ra")
            WalletOpening(open, { open = !open })
            Title("12 Huy hiệu")
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Achievement.entries.forEachIndexed { i, a -> AchievementBadge(a, unlocked = i != 2) }
                Button({ unlocking = Achievement.WEEK_STREAK }) { Text("Mở khóa") }
            }
            Title("Phần thưởng sau khi lưu / Cat Paw")
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Button({ kind = SaveKind.COIN; saved++ ; paws += 0 }) { Text("Thu") }
                Button({ kind = SaveKind.RECEIPT; saved++ }) { Text("Chi") }
                Button({ paws++ }) { Text("Paw") }
            }
            Spacer(Modifier.height(160.dp))
        }
        SaveFx(saved, kind, toBalance = true)
        PawSwipe(paws)
        AchievementUnlock(unlocking, onDone = { unlocking = null })
    }
}

@Composable
private fun Title(text: String) {
    Text(text, style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary, modifier = Modifier.width(320.dp))
}
