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
import androidx.compose.material3.ButtonDefaults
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
fun VoiceScreen(onHeard: (String) -> Unit, onTyping: () -> Unit, onBack: () -> Unit) {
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
    var recognizer by remember { mutableStateOf<SpeechRecognizer?>(null) }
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

    DisposableEffect(session, granted, available) {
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
                val said = results?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)?.firstOrNull()
                if (!said.isNullOrBlank()) heard(said)
                else { phase = Phase.FAILED; failure = msgNoMatch }
            }
            override fun onPartialResults(partialResults: Bundle?) {
                partial = partialResults?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)?.firstOrNull().orEmpty()
            }
            override fun onEvent(eventType: Int, params: Bundle?) {}
        })
        partial = ""
        phase = Phase.LISTENING
        rec.startListening(
            Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH)
                .putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
                .putExtra(RecognizerIntent.EXTRA_LANGUAGE, L10n.locale.toLanguageTag())
                .putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, true)
                .putExtra(RecognizerIntent.EXTRA_MAX_RESULTS, 1),
        )
        recognizer = rec
        onDispose {
            recognizer = null
            rec.stopListening()
            rec.destroy()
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
                tr("Listening…", "Đang nghe…"),
                style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.SemiBold,
            )
            Surface(
                shape = RoundedCornerShape(20.dp),
                color = MaterialTheme.colorScheme.surface,
                modifier = Modifier.padding(horizontal = 24.dp, vertical = 12.dp).fillMaxWidth().height(96.dp),
            ) {
                Box(Modifier.padding(16.dp), contentAlignment = Alignment.Center) {
                    Text(
                        partial.ifBlank { tr("Speak now", "Cứ nói đi") },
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
                    onClick = { recognizer?.stopListening() },
                    shape = RoundedCornerShape(50),
                    modifier = Modifier.weight(1f),
                ) { Text(tr("Done", "Xong")) }
            }
        }
    }
}
