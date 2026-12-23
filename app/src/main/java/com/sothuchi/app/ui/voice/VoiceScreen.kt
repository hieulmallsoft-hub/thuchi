package com.sothuchi.app.ui.voice

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Bundle
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import com.sothuchi.app.domain.parseVoice
import com.sothuchi.app.l10n.L10n
import com.sothuchi.app.ui.mascot.CatMascot
import com.sothuchi.app.ui.mascot.CatMood
import com.sothuchi.app.ui.tr

private enum class Phase { LISTENING, FAILED }

/**
 * Full screen for a spoken entry: the cat listens, what is heard shows live, and the first final result goes to
 * [onHeard] (the caller parses it and opens the entry form). [onTyping] opens the form empty.
 */
@Composable
fun VoiceScreen(onHeard: (String) -> Unit, onTyping: () -> Unit, onBack: () -> Unit, categoryNames: List<String> = emptyList()) {
    val context = LocalContext.current
    val available = remember { SpeechRecognizer.isRecognitionAvailable(context) }
    var granted by remember {
        mutableStateOf(ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED)
    }
    var denied by remember { mutableStateOf(false) }
    val askMic = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted = it; denied = !it }
    LaunchedEffect(Unit) { if (!granted) askMic.launch(Manifest.permission.RECORD_AUDIO) }

    var phase by remember { mutableStateOf(Phase.LISTENING) }
    var partial by remember { mutableStateOf("") }
    var level by remember { mutableFloatStateOf(0f) }
    var failure by remember { mutableStateOf("") }
    var session by remember { mutableStateOf(0) }
    // After "Done" the recogniser still needs a moment to finish the sentence and send back the final text.
    // The screen keeps saying it is listening to the person's voice until the answer arrives.
    var finishing by remember { mutableStateOf(false) }
    var recognizer by remember { mutableStateOf<SpeechRecognizer?>(null) }
    // The language the person SPEAKS, which is not always the language of the screens: a phone set to English
    // still hears "ăn phở 50 nghìn" wrongly if it listens for English. Remembered between visits.
    val prefs = remember { context.getSharedPreferences("voice", android.content.Context.MODE_PRIVATE) }
    var spoken by remember { mutableStateOf(prefs.getString("lang", null) ?: if (L10n.code == "vi") "vi-VN" else L10n.locale.toLanguageTag()) }
    val heard by rememberUpdatedState(onHeard)

    val msgNoService = tr("This phone has no speech recognition", "Máy chưa có nhận dạng giọng nói")
    val msgNoMic = tr("Allow the microphone to speak an entry", "Hãy cho phép dùng micro để nói khoản thu chi")
    val msgNetwork = tr("Speech service unreachable. Check the internet and try again", "Không kết nối được dịch vụ nhận giọng nói. Kiểm tra mạng rồi thử lại")
    val msgNoMatch = tr("Didn't catch that. Try again", "Chưa nghe rõ. Thử nói lại nhé")
    val msgBusy = tr("The speech service is busy. Try again in a moment", "Dịch vụ nhận giọng nói đang bận, thử lại sau nhé")
    val msgAudio = tr("The microphone had a problem", "Micro đang gặp lỗi")
    val msgOther = tr("Nothing was heard", "Không nghe được gì")

    if (!available) {
        if (phase != Phase.FAILED || failure != msgNoService) { phase = Phase.FAILED; failure = msgNoService }
    } else if (denied) {
        if (phase != Phase.FAILED || failure != msgNoMic) { phase = Phase.FAILED; failure = msgNoMic }
    }

    DisposableEffect(session, granted, available, spoken) {
        if (!available || !granted) return@DisposableEffect onDispose { }
        val rec = SpeechRecognizer.createSpeechRecognizer(context)
        rec.setRecognitionListener(object : RecognitionListener {
            override fun onReadyForSpeech(params: Bundle?) { phase = Phase.LISTENING }
            override fun onBeginningOfSpeech() {}
            override fun onRmsChanged(rmsdB: Float) { level = ((rmsdB + 2f) / 12f).coerceIn(0f, 1f) }
            override fun onBufferReceived(buffer: ByteArray?) {}
            override fun onEndOfSpeech() { level = 0f }
            override fun onError(error: Int) {
                level = 0f
                finishing = false
                phase = Phase.FAILED
                failure = when (error) {
                    SpeechRecognizer.ERROR_NETWORK, SpeechRecognizer.ERROR_NETWORK_TIMEOUT, SpeechRecognizer.ERROR_SERVER -> msgNetwork
                    SpeechRecognizer.ERROR_NO_MATCH, SpeechRecognizer.ERROR_SPEECH_TIMEOUT -> msgNoMatch
                    SpeechRecognizer.ERROR_RECOGNIZER_BUSY -> msgBusy
                    SpeechRecognizer.ERROR_AUDIO -> msgAudio
                    else -> msgOther
                }
            }
            override fun onResults(results: Bundle?) {
                // The recognizer lists its guesses best first; take the first one that holds a sum (a number heard
                // as a word in one guess and as digits in another), else simply the best.
                val guesses = results?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION).orEmpty().filter { it.isNotBlank() }
                val said = guesses.firstOrNull { parseVoice(it, emptyList()).amount > 0 } ?: guesses.firstOrNull()
                if (!said.isNullOrBlank()) heard(said)
                else { finishing = false; phase = Phase.FAILED; failure = msgNoMatch }
            }
            override fun onPartialResults(partialResults: Bundle?) {
                partial = partialResults?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)?.firstOrNull().orEmpty()
            }
            override fun onEvent(eventType: Int, params: Bundle?) {}
        })
        partial = ""
        finishing = false
        phase = Phase.LISTENING
        rec.startListening(
            Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH)
                .putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
                .putExtra(RecognizerIntent.EXTRA_LANGUAGE, spoken)
                .putExtra(RecognizerIntent.EXTRA_LANGUAGE_PREFERENCE, spoken)
                .putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, true)
                .putExtra(RecognizerIntent.EXTRA_MAX_RESULTS, 5)
                // Words to expect (Android 13+; older versions ignore it): the person's category names and the
                // words of a sum, so "cà phê" is not heard as "cà fê" and "nghìn" not as "nghỉ".
                .putStringArrayListExtra(RecognizerIntent.EXTRA_BIASING_STRINGS, ArrayList(biasWords(spoken, categoryNames))),
        )
        recognizer = rec
        onDispose {
            recognizer = null
            rec.stopListening()
            rec.destroy()
        }
    }

    // Safety net: if the service never answers after "Done", say so instead of waiting for ever.
    LaunchedEffect(finishing) {
        if (finishing) {
            kotlinx.coroutines.delay(12_000)
            if (finishing && phase == Phase.LISTENING) {
                recognizer?.cancel()
                finishing = false
                failure = msgNoMatch
                phase = Phase.FAILED
            }
        }
    }

    val animLevel by animateFloatAsState(level, tween(120), label = "level")
    val pulse by rememberInfiniteTransition(label = "rings").animateFloat(
        0f, 1f, infiniteRepeatable(tween(1800), RepeatMode.Restart), label = "pulse",
    )
    val ring = MaterialTheme.colorScheme.primary

    Column(
        Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background).statusBarsPadding().navigationBarsPadding(),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Row(Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = tr("Back", "Quay lại")) }
            Spacer(Modifier.weight(1f))
        }

        Spacer(Modifier.height(8.dp))
        Text(
            tr("Say an entry", "Nói khoản thu chi"),
            style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold,
        )
        Text(
            tr("e.g. \"lunch 50k\" or \"salary 15 million\"", "ví dụ \"ăn phở 50 nghìn\" hoặc \"lương 15 triệu\""),
            style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center, modifier = Modifier.padding(horizontal = 32.dp, vertical = 4.dp),
        )

        Row(Modifier.padding(top = 8.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            listOf("vi-VN" to "Tiếng Việt", "en-US" to "English").forEach { (tag, label) ->
                FilterChip(
                    selected = spoken.substringBefore('-') == tag.substringBefore('-'),
                    onClick = { if (spoken != tag) { spoken = tag; prefs.edit().putString("lang", tag).apply() } },
                    label = { Text(label) },
                )
            }
        }

        Spacer(Modifier.weight(1f))

        Box(Modifier.size(280.dp), contentAlignment = Alignment.Center) {
            Canvas(Modifier.fillMaxSize()) {
                val base = size.minDimension * 0.36f
                for (k in 0..1) {
                    val f = (pulse + k * 0.5f) % 1f
                    val alpha = (1f - f) * (0.18f + 0.3f * animLevel)
                    drawCircle(color = ring.copy(alpha = alpha), radius = base + f * size.minDimension * 0.16f)
                }
            }
            CatMascot(CatMood.LISTEN, Modifier.width(200.dp))
        }

        Spacer(Modifier.height(12.dp))
        if (phase == Phase.LISTENING) {
            Text(
                tr("Listening to your voice…", "Đang lắng nghe giọng của bạn…"),
                style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.SemiBold,
            )
            Surface(
                shape = RoundedCornerShape(20.dp),
                color = MaterialTheme.colorScheme.surface,
                modifier = Modifier.padding(horizontal = 24.dp, vertical = 12.dp).fillMaxWidth().height(96.dp),
            ) {
                Box(Modifier.padding(16.dp), contentAlignment = Alignment.Center) {
                    Text(
                        partial.ifBlank { if (finishing) "…" else tr("Speak now", "Cứ nói đi") },
                        style = MaterialTheme.typography.titleLarge,
                        color = if (partial.isBlank()) MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.onSurface,
                        textAlign = TextAlign.Center,
                    )
                }
            }
        } else {
            Text(failure, style = MaterialTheme.typography.bodyLarge, textAlign = TextAlign.Center, modifier = Modifier.padding(horizontal = 32.dp))
            Spacer(Modifier.height(12.dp))
            if (available && granted) {
                Button(
                    onClick = { session++ },
                    shape = RoundedCornerShape(50),
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.primary),
                ) { Text(tr("Try again", "Thử lại")) }
            } else if (!granted) {
                Button(
                    onClick = { askMic.launch(Manifest.permission.RECORD_AUDIO) },
                    shape = RoundedCornerShape(50),
                ) { Text(tr("Allow microphone", "Cho phép micro")) }
            }
        }

        Spacer(Modifier.weight(1f))

        Row(Modifier.fillMaxWidth().padding(horizontal = 24.dp, vertical = 12.dp), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            TextButton(onClick = onTyping, modifier = Modifier.weight(1f)) { Text(tr("Type it instead", "Nhập bằng tay")) }
            if (phase == Phase.LISTENING) {
                Button(
                    onClick = { if (!finishing) { finishing = true; recognizer?.stopListening() } },
                    enabled = !finishing,
                    shape = RoundedCornerShape(50),
                    modifier = Modifier.weight(1f),
                ) {
                    if (finishing) CircularProgressIndicator(Modifier.size(20.dp), strokeWidth = 2.dp, color = MaterialTheme.colorScheme.onPrimary)
                    else Text(tr("Done", "Xong"))
                }
            }
        }
    }
}

/** Words the recogniser should lean towards while listening in [lang]: category names plus the words of a sum. */
private fun biasWords(lang: String, categoryNames: List<String>): List<String> {
    val common = if (lang.startsWith("vi")) {
        listOf("nghìn", "ngàn", "triệu", "trăm", "mươi", "rưỡi", "đồng", "ăn phở", "ăn trưa", "ăn sáng", "cà phê", "tiền chợ", "đổ xăng", "tiền nhà", "tiền điện", "lương", "thưởng")
    } else {
        listOf("thousand", "million", "hundred", "lunch", "dinner", "coffee", "groceries", "rent", "salary", "bonus")
    }
    return (categoryNames.filter { it.isNotBlank() } + common).distinct().take(100)
}
