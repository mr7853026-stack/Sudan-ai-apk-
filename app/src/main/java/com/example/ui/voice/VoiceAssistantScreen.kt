package com.example.ui.voice

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Bundle
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.core.i18n.LocalSudanStrings
import com.example.ui.theme.SudanGold
import com.example.ui.viewmodel.VoiceAssistantViewModel
import com.example.ui.viewmodel.VoiceSessionPhase
import java.util.Locale

@Composable
fun VoiceAssistantScreen(
    viewModel: VoiceAssistantViewModel,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val strings = LocalSudanStrings.current

    val phase by viewModel.phase.collectAsStateWithLifecycle()
    val transcript by viewModel.spokenTranscript.collectAsStateWithLifecycle()
    val aiResponse by viewModel.aiResponse.collectAsStateWithLifecycle()
    val errorMessage by viewModel.errorMessage.collectAsStateWithLifecycle()

    var voiceLangTag by rememberSaveable { mutableStateOf("ar-SA") }
    var hasAudioPermission by remember {
        mutableStateOf(
            ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) ==
                PackageManager.PERMISSION_GRANTED
        )
    }

    val permissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        hasAudioPermission = granted
    }

    var ttsReady by remember { mutableStateOf(false) }
    val tts = remember {
        var instance: TextToSpeech? = null
        instance = TextToSpeech(context) { status ->
            if (status == TextToSpeech.SUCCESS) {
                ttsReady = true
            }
        }
        instance
    }

    LaunchedEffect(ttsReady, voiceLangTag) {
        if (ttsReady) {
            val locale = if (voiceLangTag.startsWith("ar")) Locale("ar", "SA") else Locale.US
            tts.language = locale
            tts.setOnUtteranceProgressListener(object : UtteranceProgressListener() {
                override fun onStart(utteranceId: String?) {}
                override fun onDone(utteranceId: String?) {
                    viewModel.onSpeakingFinished()
                }
                @Deprecated("Deprecated in Java")
                override fun onError(utteranceId: String?) {
                    viewModel.onSpeakingFinished()
                }
            })
        }
    }

    val recognizerAvailable = remember { SpeechRecognizer.isRecognitionAvailable(context) }
    val speechRecognizer = remember {
        if (recognizerAvailable) SpeechRecognizer.createSpeechRecognizer(context) else null
    }

    DisposableEffect(Unit) {
        onDispose {
            speechRecognizer?.destroy()
            tts.stop()
            tts.shutdown()
        }
    }

    fun startVoiceListening() {
        val recognizer = speechRecognizer ?: run {
            viewModel.onListeningError(strings.sttUnavailable)
            return
        }
        tts.stop()
        recognizer.setRecognitionListener(object : RecognitionListener {
            override fun onReadyForSpeech(params: Bundle?) {
                viewModel.onListeningStarted()
            }
            override fun onBeginningOfSpeech() {}
            override fun onRmsChanged(rmsdB: Float) {}
            override fun onBufferReceived(buffer: ByteArray?) {}
            override fun onEndOfSpeech() {}
            override fun onError(error: Int) {
                viewModel.onListeningError("Speech recognition error ($error)")
            }
            override fun onResults(results: Bundle?) {
                val matches = results?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
                val text = matches?.firstOrNull().orEmpty()
                viewModel.processVoiceTranscript(text, voiceLangTag) { reply ->
                    if (ttsReady) {
                        tts.speak(reply, TextToSpeech.QUEUE_FLUSH, null, "sudan_ai_tts")
                    } else {
                        viewModel.onSpeakingFinished()
                    }
                }
            }
            override fun onPartialResults(partialResults: Bundle?) {}
            override fun onEvent(eventType: Int, params: Bundle?) {}
        })

        val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
            putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
            putExtra(RecognizerIntent.EXTRA_LANGUAGE, voiceLangTag)
            putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, false)
        }
        viewModel.onListeningStarted()
        recognizer.startListening(intent)
    }

    val pulseTransition = rememberInfiniteTransition(label = "voice_orb")
    val pulseScale by pulseTransition.animateFloat(
        initialValue = 0.85f,
        targetValue = 1.15f,
        animationSpec = infiniteRepeatable(
            animation = tween(
                durationMillis = if (phase == VoiceSessionPhase.LISTENING || phase == VoiceSessionPhase.SPEAKING) 700 else 1800,
                easing = FastOutSlowInEasing
            ),
            repeatMode = RepeatMode.Reverse
        ),
        label = "orb_scale"
    )

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .verticalScroll(rememberScrollState())
            .padding(20.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(18.dp)
    ) {
        Text(
            text = strings.voiceTitle,
            style = MaterialTheme.typography.headlineSmall,
            textAlign = TextAlign.Center
        )
        Text(
            text = strings.voiceSubtitle,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center
        )

        // Voice Language Selector
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            FilterChip(
                selected = voiceLangTag == "ar-SA",
                onClick = { voiceLangTag = "ar-SA" },
                label = { Text(strings.voiceLangArabic) }
            )
            FilterChip(
                selected = voiceLangTag == "en-US",
                onClick = { voiceLangTag = "en-US" },
                label = { Text(strings.voiceLangEnglish) }
            )
        }

        Spacer(Modifier.height(8.dp))

        // Futuristic Pulsing Neural Voice Orb
        val primaryColor = MaterialTheme.colorScheme.primary
        Box(
            modifier = Modifier.size(190.dp),
            contentAlignment = Alignment.Center
        ) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                val baseRadius = (size.minDimension / 2f) * 0.65f * pulseScale
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(
                            primaryColor.copy(alpha = 0.42f),
                            SudanGold.copy(alpha = 0.14f),
                            primaryColor.copy(alpha = 0.0f)
                        )
                    ),
                    radius = baseRadius * 1.35f
                )
                drawCircle(
                    color = primaryColor.copy(alpha = 0.7f),
                    radius = baseRadius,
                    style = Stroke(width = 3.dp.toPx())
                )
            }

            Surface(
                onClick = {
                    if (!hasAudioPermission) {
                        permissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
                    } else if (phase == VoiceSessionPhase.LISTENING) {
                        speechRecognizer?.stopListening()
                        viewModel.resetToIdle()
                    } else if (phase == VoiceSessionPhase.SPEAKING) {
                        tts.stop()
                        viewModel.resetToIdle()
                    } else {
                        startVoiceListening()
                    }
                },
                shape = CircleShape,
                color = if (phase == VoiceSessionPhase.LISTENING) SudanGold else MaterialTheme.colorScheme.primary,
                modifier = Modifier
                    .size(96.dp)
                    .testTag("voice_orb_button")
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = if (phase == VoiceSessionPhase.LISTENING || phase == VoiceSessionPhase.SPEAKING) {
                            Icons.Rounded.Stop
                        } else {
                            Icons.Rounded.Mic
                        },
                        contentDescription = strings.tapToSpeak,
                        tint = MaterialTheme.colorScheme.onPrimary,
                        modifier = Modifier.size(40.dp)
                    )
                }
            }
        }

        val statusLabel = when (phase) {
            VoiceSessionPhase.IDLE -> strings.tapToSpeak
            VoiceSessionPhase.LISTENING -> strings.listeningNow
            VoiceSessionPhase.THINKING -> strings.thinkingNow
            VoiceSessionPhase.SPEAKING -> strings.speakingNow
            VoiceSessionPhase.ERROR -> errorMessage ?: "Error"
        }
        Text(
            text = statusLabel,
            style = MaterialTheme.typography.titleMedium,
            color = if (phase == VoiceSessionPhase.ERROR) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary,
            fontWeight = FontWeight.Bold,
            textAlign = TextAlign.Center
        )

        if (!hasAudioPermission) {
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = MaterialTheme.colorScheme.surfaceVariant,
                border = BorderStroke(1.dp, SudanGold)
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text(
                        text = strings.micPermissionRequired,
                        style = MaterialTheme.typography.bodyMedium,
                        textAlign = TextAlign.Center
                    )
                    Button(
                        onClick = { permissionLauncher.launch(Manifest.permission.RECORD_AUDIO) }
                    ) {
                        Text(strings.grantMicPermission)
                    }
                }
            }
        }

        if (phase == VoiceSessionPhase.SPEAKING) {
            OutlinedButton(
                onClick = {
                    tts.stop()
                    viewModel.resetToIdle()
                }
            ) {
                Icon(Icons.Rounded.Stop, contentDescription = null)
                Spacer(Modifier.width(6.dp))
                Text(strings.stopSpeaking)
            }
        }

        if (transcript.isNotBlank()) {
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(16.dp),
                color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.5f),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.5f))
            ) {
                Text(
                    text = transcript,
                    style = MaterialTheme.typography.bodyLarge,
                    modifier = Modifier.padding(14.dp)
                )
            }
        }

        if (aiResponse.isNotBlank()) {
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(16.dp),
                color = MaterialTheme.colorScheme.surface,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
            ) {
                Text(
                    text = aiResponse,
                    style = MaterialTheme.typography.bodyLarge,
                    modifier = Modifier.padding(14.dp)
                )
            }
        }
    }
}
