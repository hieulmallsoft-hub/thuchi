package com.sothuchi.app

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.sothuchi.app.data.ThemePref
import com.sothuchi.app.ui.mascot.CatMascot
import com.sothuchi.app.ui.mascot.CatMood
import com.sothuchi.app.ui.mascot.mascotClock
import com.sothuchi.app.ui.theme.AppTheme
import kotlinx.coroutines.delay

/**
 * Debug builds only: every mood side by side, replaying, to check the drawing and the movement.
 * adb shell am start -n com.sothuchi.app/.MascotGalleryActivity
 */
class MascotGalleryActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            AppTheme(ThemePref.SYSTEM) {
                Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
                    Column(Modifier.safeDrawingPadding().padding(12.dp)) {
                        CatMood.entries.chunked(2).forEach { row ->
                            Row(Modifier.fillMaxWidth()) {
                                row.forEach { mood -> Sample(mood, Modifier.weight(1f)) }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun Sample(mood: CatMood, modifier: Modifier) {
    var start by remember { mutableLongStateOf(mascotClock()) }
    LaunchedEffect(mood) {
        while (mood.durationMs != null) {
            delay(mood.durationMs + 600)
            start = mascotClock()
        }
    }
    Column(modifier, horizontalAlignment = Alignment.CenterHorizontally) {
        CatMascot(mood, Modifier.width(160.dp), startedAt = start)
        Text(mood.name, style = MaterialTheme.typography.titleSmall)
        Spacer(Modifier.height(8.dp))
    }
}
