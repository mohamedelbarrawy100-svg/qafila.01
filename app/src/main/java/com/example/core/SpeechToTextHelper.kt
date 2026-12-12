package com.example.core

import android.Manifest
import android.app.Activity
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Bundle
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.GraphicEq
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.scale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

@Stable
class SpeechCaptureController internal constructor(
    private val isListeningProvider: () -> Boolean,
    private val partialTextProvider: () -> String,
    private val finalTextProvider: () -> String,
    private val errorProvider: () -> String?,
    private val elapsedSecondsProvider: () -> Int,
    private val onStart: () -> Unit,
    private val onStop: () -> Unit,
    private val onReset: () -> Unit
) {
    val isListening: Boolean get() = isListeningProvider()
    val partialText: String get() = partialTextProvider()
    val finalText: String get() = finalTextProvider()
    val errorMessage: String? get() = errorProvider()
    val elapsedSeconds: Int get() = elapsedSecondsProvider()

    fun startOrToggle() {
        if (isListening) onStop() else onStart()
    }

    fun start() = onStart()
    fun stop() = onStop()
    fun reset() = onReset()
}

@Composable
fun rememberSpeechCaptureController(
    continuous: Boolean = false,
    onFinalResult: (String) -> Unit = {},
    onPartialResult: (String) -> Unit = {},
    onError: (String) -> Unit = {}
): SpeechCaptureController {
    val context = LocalContext.current
    val coroutineScope = rememberCoroutineScope()
    val latestContinuous by rememberUpdatedState(continuous)
    val latestOnFinal by rememberUpdatedState(onFinalResult)
    val latestOnPartial by rememberUpdatedState(onPartialResult)
    val latestOnError by rememberUpdatedState(onError)

    var isListening by remember { mutableStateOf(false) }
    var userStopped by remember { mutableStateOf(false) }
    var partialText by remember { mutableStateOf("") }
    var finalText by remember { mutableStateOf("") }
    var errorMessage by remember { mutableStateOf<String?>(null) }
    var elapsedSeconds by remember { mutableIntStateOf(0) }
    var silentRetryCount by remember { mutableIntStateOf(0) }

    LaunchedEffect(isListening) {
        if (isListening) {
            while (isListening) {
                delay(1000L)
                if (isListening) {
                    elapsedSeconds += 1
                }
            }
        }
    }

    val recognizer = remember(context) {
        if (SpeechRecognizer.isRecognitionAvailable(context)) {
            runCatching { SpeechRecognizer.createSpeechRecognizer(context) }.getOrNull()
        } else {
            null
        }
    }

    fun buildSpeechIntent(): Intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
        putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
        putExtra(RecognizerIntent.EXTRA_LANGUAGE, "ar-EG")
        putExtra(RecognizerIntent.EXTRA_LANGUAGE_PREFERENCE, "ar-SA")
        putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, true)
        putExtra(RecognizerIntent.EXTRA_MAX_RESULTS, 1)
        // Extended silence & minimum speech windows so Arabic dictation handles natural pauses
        putExtra(RecognizerIntent.EXTRA_SPEECH_INPUT_COMPLETE_SILENCE_LENGTH_MILLIS, 7500L)
        putExtra(RecognizerIntent.EXTRA_SPEECH_INPUT_POSSIBLY_COMPLETE_SILENCE_LENGTH_MILLIS, 5000L)
        putExtra(RecognizerIntent.EXTRA_SPEECH_INPUT_MINIMUM_LENGTH_MILLIS, 20000L)
    }

    val intentFallbackLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartActivityForResult()
    ) { result ->
        isListening = false
        if (result.resultCode == Activity.RESULT_OK) {
            val matches = result.data?.getStringArrayListExtra(RecognizerIntent.EXTRA_RESULTS)
            val text = matches?.firstOrNull().orEmpty().trim()
            if (text.isNotBlank()) {
                partialText = text
                finalText = text
                errorMessage = null
                latestOnFinal(text)
            } else {
                val msg = "لم يتم التعرف على كلام واضح."
                errorMessage = msg
                latestOnError(msg)
            }
        }
    }

    fun launchSystemSpeechDialog() {
        val intent = buildSpeechIntent().apply {
            putExtra(RecognizerIntent.EXTRA_PROMPT, "تحدث الآن بالعربية...")
        }
        runCatching {
            errorMessage = null
            isListening = true
            intentFallbackLauncher.launch(intent)
        }.onFailure {
            isListening = false
            val msg = "خدمة التعرف الصوتي غير متوفرة على هذا الجهاز، يمكنك الكتابة مباشرة."
            errorMessage = msg
            latestOnError(msg)
        }
    }

    fun startRecognizerCycle() {
        val rec = recognizer ?: return
        runCatching {
            rec.startListening(buildSpeechIntent())
        }.onFailure {
            isListening = false
            launchSystemSpeechDialog()
        }
    }

    fun beginListeningNow() {
        userStopped = false
        silentRetryCount = 0
        elapsedSeconds = 0
        errorMessage = null
        partialText = ""
        if (recognizer == null) {
            launchSystemSpeechDialog()
            return
        }
        isListening = true
        startRecognizerCycle()
    }

    fun stopListeningNow() {
        userStopped = true
        isListening = false
        runCatching { recognizer?.stopListening() }
    }

    DisposableEffect(recognizer) {
        if (recognizer != null) {
            recognizer.setRecognitionListener(object : RecognitionListener {
                override fun onReadyForSpeech(params: Bundle?) {
                    if (!userStopped) {
                        isListening = true
                        errorMessage = null
                    }
                }

                override fun onBeginningOfSpeech() {
                    silentRetryCount = 0
                }
                override fun onRmsChanged(rmsdB: Float) {}
                override fun onBufferReceived(buffer: ByteArray?) {}
                override fun onEndOfSpeech() {}
                override fun onEvent(eventType: Int, params: Bundle?) {}

                override fun onError(error: Int) {
                    val canContinue = latestContinuous &&
                        !userStopped &&
                        (error == SpeechRecognizer.ERROR_NO_MATCH || error == SpeechRecognizer.ERROR_SPEECH_TIMEOUT) &&
                        silentRetryCount < 8

                    if (canContinue) {
                        silentRetryCount += 1
                        coroutineScope.launch {
                            delay(240L)
                            if (!userStopped && isListening) {
                                startRecognizerCycle()
                            }
                        }
                        return
                    }

                    isListening = false
                    val msg = when (error) {
                        SpeechRecognizer.ERROR_NO_MATCH -> "لم يُلتقط كلام واضح، حاول التحدث بوضوح مجدداً."
                        SpeechRecognizer.ERROR_SPEECH_TIMEOUT -> "انتهى وقت الاستماع دون التقاط صوت."
                        SpeechRecognizer.ERROR_AUDIO -> "تعذر تسجيل الصوت من الميكروفون."
                        SpeechRecognizer.ERROR_INSUFFICIENT_PERMISSIONS -> "يرجى السماح بصلاحية الميكروفون."
                        SpeechRecognizer.ERROR_NETWORK, SpeechRecognizer.ERROR_NETWORK_TIMEOUT ->
                            "تحقق من الاتصال بالإنترنت للتعرف الصوتي."
                        else -> "تعذر التعرف على الصوت، يمكنك المحاولة مجدداً أو الكتابة."
                    }
                    errorMessage = msg
                    latestOnError(msg)
                }

                override fun onResults(results: Bundle?) {
                    val matches = results?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
                    val text = matches?.firstOrNull().orEmpty().trim()
                    if (text.isNotBlank()) {
                        silentRetryCount = 0
                        partialText = ""
                        finalText = text
                        errorMessage = null
                        latestOnFinal(text)
                    } else if (!latestContinuous) {
                        val msg = "لم يُلتقط نص واضح."
                        errorMessage = msg
                        latestOnError(msg)
                    }

                    if (latestContinuous && !userStopped) {
                        coroutineScope.launch {
                            delay(220L)
                            if (!userStopped && isListening) {
                                startRecognizerCycle()
                            }
                        }
                    } else {
                        isListening = false
                    }
                }

                override fun onPartialResults(partialResults: Bundle?) {
                    val matches = partialResults?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
                    val text = matches?.firstOrNull().orEmpty().trim()
                    if (text.isNotBlank()) {
                        partialText = text
                        latestOnPartial(text)
                    }
                }
            })
        }
        onDispose {
            runCatching { recognizer?.destroy() }
        }
    }

    val permissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) {
            beginListeningNow()
        } else {
            val msg = "يرجى السماح بصلاحية الميكروفون لتحويل الكلام إلى نص."
            errorMessage = msg
            latestOnError(msg)
        }
    }

    fun requestPermissionAndStart() {
        val hasPermission = ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.RECORD_AUDIO
        ) == PackageManager.PERMISSION_GRANTED
        if (hasPermission) {
            beginListeningNow()
        } else {
            permissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
        }
    }

    return remember(recognizer) {
        SpeechCaptureController(
            isListeningProvider = { isListening },
            partialTextProvider = { partialText },
            finalTextProvider = { finalText },
            errorProvider = { errorMessage },
            elapsedSecondsProvider = { elapsedSeconds },
            onStart = { requestPermissionAndStart() },
            onStop = { stopListeningNow() },
            onReset = {
                stopListeningNow()
                elapsedSeconds = 0
                partialText = ""
                finalText = ""
                errorMessage = null
            }
        )
    }
}

@Composable
fun VoiceInputButton(
    onTextResult: (String) -> Unit,
    onError: (String) -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    onPartialResult: (String) -> Unit = {},
    testTagName: String = "voice_input_button"
) {
    val controller = rememberSpeechCaptureController(
        continuous = true,
        onFinalResult = onTextResult,
        onPartialResult = onPartialResult,
        onError = onError
    )

    val pulseTransition = rememberInfiniteTransition(label = "mic_pulse")
    val pulseScale by pulseTransition.animateFloat(
        initialValue = 1f,
        targetValue = if (controller.isListening) 1.12f else 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(550),
            repeatMode = RepeatMode.Reverse
        ),
        label = "pulse_scale"
    )

    Surface(
        shape = CircleShape,
        color = if (controller.isListening) {
            MaterialTheme.colorScheme.errorContainer
        } else {
            MaterialTheme.colorScheme.primaryContainer
        },
        modifier = modifier.scale(if (controller.isListening) pulseScale else 1f)
    ) {
        IconButton(
            onClick = { controller.startOrToggle() },
            enabled = enabled,
            modifier = Modifier
                .size(48.dp)
                .testTag(testTagName)
        ) {
            Icon(
                imageVector = if (controller.isListening) Icons.Default.GraphicEq else Icons.Default.Mic,
                contentDescription = if (controller.isListening) "إيقاف الإملاء الصوتي" else "تحويل الكلام إلى نص",
                tint = if (controller.isListening) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(19.dp)
            )
        }
    }
}

/**
 * Compact 48dp voice dictation button tailored for OutlinedTextField trailingIcon slots.
 */
@Composable
fun FieldVoiceMicButton(
    onAppendText: (String) -> Unit,
    onError: (String) -> Unit = {},
    enabled: Boolean = true,
    testTagName: String = "field_voice_mic_button"
) {
    val controller = rememberSpeechCaptureController(
        continuous = false,
        onFinalResult = onAppendText,
        onError = onError
    )

    val pulseTransition = rememberInfiniteTransition(label = "field_mic_pulse")
    val pulseScale by pulseTransition.animateFloat(
        initialValue = 1f,
        targetValue = if (controller.isListening) 1.14f else 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(500),
            repeatMode = RepeatMode.Reverse
        ),
        label = "field_pulse_scale"
    )

    IconButton(
        onClick = { controller.startOrToggle() },
        enabled = enabled,
        modifier = Modifier
            .size(48.dp)
            .scale(if (controller.isListening) pulseScale else 1f)
            .testTag(testTagName)
    ) {
        Icon(
            imageVector = if (controller.isListening) Icons.Default.GraphicEq else Icons.Default.Mic,
            contentDescription = if (controller.isListening) "إيقاف الإملاء الصوتي" else "إملاء هذا الحقل بالصوت",
            tint = if (controller.isListening) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary,
            modifier = Modifier.size(18.dp)
        )
    }
}

fun appendSpokenText(current: String, spoken: String): String {
    val cleanSpoken = spoken.trim()
    if (cleanSpoken.isBlank()) return current
    val cleanCurrent = current.trimEnd()
    return if (cleanCurrent.isBlank()) cleanSpoken else "$cleanCurrent $cleanSpoken"
}
