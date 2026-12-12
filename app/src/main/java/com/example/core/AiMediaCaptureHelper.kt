package com.example.core

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Matrix
import android.media.ExifInterface
import android.media.MediaPlayer
import android.media.MediaRecorder
import android.net.Uri
import android.os.Build
import android.util.Log
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.core.content.ContextCompat
import androidx.core.content.FileProvider
import com.example.BuildConfig
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream
import java.io.File
import kotlin.math.max

private const val TAG = "AiMediaCapture"
private const val MAX_AI_AUDIO_SECONDS = 180

@Stable
class AiAudioRecorderController internal constructor(
    private val isRecordingProvider: () -> Boolean,
    private val isPlayingProvider: () -> Boolean,
    private val elapsedSecondsProvider: () -> Int,
    private val amplitudeProvider: () -> Float,
    private val audioBytesProvider: () -> ByteArray?,
    private val errorProvider: () -> String?,
    private val onStart: () -> Unit,
    private val onStop: () -> Unit,
    private val onTogglePlayback: () -> Unit,
    private val onClear: () -> Unit
) {
    val isRecording: Boolean get() = isRecordingProvider()
    val isPlaying: Boolean get() = isPlayingProvider()
    val elapsedSeconds: Int get() = elapsedSecondsProvider()
    val amplitude: Float get() = amplitudeProvider()
    val audioBytes: ByteArray? get() = audioBytesProvider()
    val hasRecordedAudio: Boolean get() = (audioBytesProvider()?.isNotEmpty() == true)
    val errorMessage: String? get() = errorProvider()

    fun toggleRecording() {
        if (isRecording) onStop() else onStart()
    }

    fun start() = onStart()
    fun stop() = onStop()
    fun togglePlayback() = onTogglePlayback()
    fun clear() = onClear()
}

@Composable
fun rememberAiAudioRecorderController(
    onAudioReady: (audioBytes: ByteArray, durationSec: Int) -> Unit = { _, _ -> },
    onError: (String) -> Unit = {}
): AiAudioRecorderController {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val latestOnReady by rememberUpdatedState(onAudioReady)
    val latestOnError by rememberUpdatedState(onError)

    var isRecording by remember { mutableStateOf(false) }
    var isPlaying by remember { mutableStateOf(false) }
    var elapsedSeconds by remember { mutableIntStateOf(0) }
    var amplitude by remember { mutableFloatStateOf(0f) }
    var audioBytes by remember { mutableStateOf<ByteArray?>(null) }
    var errorMessage by remember { mutableStateOf<String?>(null) }

    var recorderRef by remember { mutableStateOf<MediaRecorder?>(null) }
    var playerRef by remember { mutableStateOf<MediaPlayer?>(null) }
    var activeFileRef by remember { mutableStateOf<File?>(null) }

    fun stopPlaybackOnly() {
        runCatching {
            playerRef?.stop()
        }
        runCatching {
            playerRef?.release()
        }
        playerRef = null
        isPlaying = false
    }

    fun finishRecordingInternal(notifyReady: Boolean) {
        val rec = recorderRef
        recorderRef = null
        isRecording = false
        amplitude = 0f

        if (rec != null) {
            runCatching { rec.stop() }.onFailure { Log.w(TAG, "MediaRecorder stop warning", it) }
            runCatching { rec.release() }
        }

        val file = activeFileRef
        if (notifyReady && file != null && file.exists()) {
            val capturedDuration = elapsedSeconds
            scope.launch {
                val bytes = withContext(Dispatchers.IO) {
                    runCatching { file.readBytes() }.getOrNull()
                }
                if (bytes != null && bytes.isNotEmpty()) {
                    audioBytes = bytes
                    errorMessage = null
                    latestOnReady(bytes, capturedDuration)
                } else {
                    val msg = "تعذر قراءة التسجيل الصوتي، حاول التسجيل مجدداً."
                    errorMessage = msg
                    latestOnError(msg)
                }
            }
        }
    }

    // Timer & amplitude meter loop while recording
    LaunchedEffect(isRecording) {
        if (isRecording) {
            var msAccum = 0L
            while (isRecording) {
                delay(90L)
                msAccum += 90L
                val rawAmp = runCatching { recorderRef?.maxAmplitude ?: 0 }.getOrDefault(0)
                amplitude = (rawAmp / 18_000f).coerceIn(0.05f, 1f)
                if (msAccum >= 1000L) {
                    msAccum -= 1000L
                    elapsedSeconds += 1
                    if (elapsedSeconds >= MAX_AI_AUDIO_SECONDS) {
                        finishRecordingInternal(notifyReady = true)
                    }
                }
            }
        }
    }

    fun beginRecordingNow() {
        stopPlaybackOnly()
        errorMessage = null
        audioBytes = null
        elapsedSeconds = 0
        amplitude = 0.08f

        val dir = File(context.cacheDir, "ai_captures").apply { mkdirs() }
        val outFile = File(dir, "voice_${System.currentTimeMillis()}.m4a")
        activeFileRef = outFile

        val recorder = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            MediaRecorder(context)
        } else {
            @Suppress("DEPRECATION")
            MediaRecorder()
        }

        runCatching {
            recorder.apply {
                setAudioSource(MediaRecorder.AudioSource.MIC)
                setOutputFormat(MediaRecorder.OutputFormat.MPEG_4)
                setAudioEncoder(MediaRecorder.AudioEncoder.AAC)
                setAudioSamplingRate(44_100)
                setAudioEncodingBitRate(64_000)
                setAudioChannels(1)
                setOutputFile(outFile.absolutePath)
                prepare()
                start()
            }
            recorderRef = recorder
            isRecording = true
        }.onFailure { err ->
            Log.e(TAG, "Failed to start MediaRecorder", err)
            runCatching { recorder.release() }
            recorderRef = null
            isRecording = false
            val msg = "تعذر بدء التسجيل الصوتي على هذا الجهاز."
            errorMessage = msg
            latestOnError(msg)
        }
    }

    val permissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) {
            beginRecordingNow()
        } else {
            val msg = "يرجى السماح بصلاحية الميكروفون لتسجيل الصوت وتحليله بالذكاء الاصطناعي."
            errorMessage = msg
            latestOnError(msg)
        }
    }

    fun startWithPermissionCheck() {
        val granted = ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.RECORD_AUDIO
        ) == PackageManager.PERMISSION_GRANTED
        if (granted) {
            beginRecordingNow()
        } else {
            permissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
        }
    }

    fun togglePlaybackInternal() {
        if (isRecording) return
        if (isPlaying) {
            stopPlaybackOnly()
            return
        }
        val file = activeFileRef
        if (file == null || !file.exists()) return
        runCatching {
            val mp = MediaPlayer().apply {
                setDataSource(file.absolutePath)
                prepare()
                setOnCompletionListener {
                    isPlaying = false
                    runCatching { release() }
                    playerRef = null
                }
                start()
            }
            playerRef = mp
            isPlaying = true
        }.onFailure {
            stopPlaybackOnly()
            latestOnError("تعذر تشغيل التسجيل الصوتي.")
        }
    }

    DisposableEffect(Unit) {
        onDispose {
            stopPlaybackOnly()
            runCatching { recorderRef?.stop() }
            runCatching { recorderRef?.release() }
            recorderRef = null
            isRecording = false
        }
    }

    return remember {
        AiAudioRecorderController(
            isRecordingProvider = { isRecording },
            isPlayingProvider = { isPlaying },
            elapsedSecondsProvider = { elapsedSeconds },
            amplitudeProvider = { amplitude },
            audioBytesProvider = { audioBytes },
            errorProvider = { errorMessage },
            onStart = { startWithPermissionCheck() },
            onStop = { finishRecordingInternal(notifyReady = true) },
            onTogglePlayback = { togglePlaybackInternal() },
            onClear = {
                stopPlaybackOnly()
                if (isRecording) finishRecordingInternal(notifyReady = false)
                audioBytes = null
                elapsedSeconds = 0
                amplitude = 0f
                errorMessage = null
                runCatching { activeFileRef?.delete() }
                activeFileRef = null
            }
        )
    }
}

object AiImageCaptureHelper {

    fun createTempCaptureUri(context: Context): Pair<Uri, File> {
        val dir = File(context.cacheDir, "ai_captures").apply { mkdirs() }
        val file = File(dir, "capture_${System.currentTimeMillis()}.jpg")
        val uri = FileProvider.getUriForFile(
            context,
            "${BuildConfig.APPLICATION_ID}.fileprovider",
            file
        )
        return uri to file
    }

    suspend fun loadAndDownscaleBitmap(
        context: Context,
        uri: Uri,
        maxDimension: Int = 1440
    ): Bitmap? = withContext(Dispatchers.IO) {
        runCatching {
            val boundsOpts = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            context.contentResolver.openInputStream(uri)?.use { stream ->
                BitmapFactory.decodeStream(stream, null, boundsOpts)
            }
            val origW = boundsOpts.outWidth
            val origH = boundsOpts.outHeight
            if (origW <= 0 || origH <= 0) return@withContext null

            var sampleSize = 1
            while (max(origW / sampleSize, origH / sampleSize) > maxDimension * 2) {
                sampleSize *= 2
            }

            val decodeOpts = BitmapFactory.Options().apply { inSampleSize = sampleSize }
            val decoded = context.contentResolver.openInputStream(uri)?.use { stream ->
                BitmapFactory.decodeStream(stream, null, decodeOpts)
            } ?: return@withContext null

            val rotation = readExifRotationDegrees(context, uri)
            val rotated = if (rotation != 0f) {
                val matrix = Matrix().apply { postRotate(rotation) }
                Bitmap.createBitmap(decoded, 0, 0, decoded.width, decoded.height, matrix, true).also {
                    if (it != decoded) decoded.recycle()
                }
            } else {
                decoded
            }

            val maxSide = max(rotated.width, rotated.height)
            if (maxSide <= maxDimension) {
                rotated
            } else {
                val scale = maxDimension.toFloat() / maxSide.toFloat()
                val targetW = (rotated.width * scale).toInt().coerceAtLeast(1)
                val targetH = (rotated.height * scale).toInt().coerceAtLeast(1)
                Bitmap.createScaledBitmap(rotated, targetW, targetH, true).also {
                    if (it != rotated) rotated.recycle()
                }
            }
        }.onFailure {
            Log.e(TAG, "Failed to decode captured image", it)
        }.getOrNull()
    }

    private fun readExifRotationDegrees(context: Context, uri: Uri): Float = runCatching {
        context.contentResolver.openInputStream(uri)?.use { stream ->
            val exif = ExifInterface(stream)
            when (exif.getAttributeInt(ExifInterface.TAG_ORIENTATION, ExifInterface.ORIENTATION_NORMAL)) {
                ExifInterface.ORIENTATION_ROTATE_90 -> 90f
                ExifInterface.ORIENTATION_ROTATE_180 -> 180f
                ExifInterface.ORIENTATION_ROTATE_270 -> 270f
                else -> 0f
            }
        } ?: 0f
    }.getOrDefault(0f)

    fun bitmapByteSizeEstimate(bitmap: Bitmap): Int {
        val out = ByteArrayOutputStream()
        bitmap.compress(Bitmap.CompressFormat.JPEG, 82, out)
        return out.size()
    }
}
