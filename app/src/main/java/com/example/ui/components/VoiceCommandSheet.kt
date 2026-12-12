package com.example.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.AllInclusive
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.GraphicEq
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FloatingActionButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.core.AppSettingsStore
import com.example.core.appendSpokenText
import com.example.core.rememberAiAudioRecorderController
import com.example.core.rememberSpeechCaptureController
import com.example.model.QafilahTime
import com.example.ui.theme.QafilahTheme

private val VOICE_COMMAND_EXAMPLES = listOf(
    "افتح صفحة التقارير والإحصائيات",
    "استخرج تقرير الحجاج المتأخرين PDF",
    "افتح خريطة المشاعر المقدسة",
    "عدّل غرفة الحاج عبد الرحمن إلى ٣٠٥",
    "غيّر هاتف الحاج محمد علي واكتب ملاحظة أنه بحاجة لكرسي متحرك",
    "سجّل تأخر الحاج إبراهيم عن المجموعة",
    "افتح إدارة وصرف الأدوية والمخزون",
    "افتح الإعدادات والألوان"
)

@Composable
fun FloatingVoiceCommandButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    ExtendedFloatingActionButton(
        onClick = onClick,
        icon = {
            Icon(
                imageVector = Icons.Default.Mic,
                contentDescription = "أمر صوتي أو إملاء",
                modifier = Modifier.size(18.dp)
            )
        },
        text = {
            Text(
                text = "أمر صوتي",
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.SemiBold
            )
        },
        containerColor = MaterialTheme.colorScheme.primary,
        contentColor = MaterialTheme.colorScheme.onPrimary,
        elevation = FloatingActionButtonDefaults.elevation(defaultElevation = 4.dp),
        modifier = modifier.testTag("global_voice_command_fab")
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun GlobalVoiceCommandSheet(
    onDismiss: () -> Unit,
    onExecuteInAssistant: (String) -> Unit,
    onAnalyzeVoiceAudio: ((ByteArray) -> Unit)? = null,
    onOpenAiCamera: (() -> Unit)? = null,
    onToast: (String) -> Unit
) {
    val context = LocalContext.current
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var sheetMode by remember { mutableIntStateOf(0) } // 0 = Speech Dictation, 1 = AI Audio Capture
    var committedTranscript by remember { mutableStateOf("") }
    var livePartial by remember { mutableStateOf("") }
    var continuousMode by remember { mutableStateOf(true) }
    var localError by remember { mutableStateOf<String?>(null) }
    val appSettings by AppSettingsStore.settings.collectAsStateWithLifecycle()

    val combinedTranscript = remember(committedTranscript, livePartial) {
        appendSpokenText(committedTranscript, livePartial)
    }

    val controller = rememberSpeechCaptureController(
        continuous = continuousMode,
        onFinalResult = { spoken ->
            committedTranscript = appendSpokenText(committedTranscript, spoken)
            livePartial = ""
            localError = null
        },
        onPartialResult = { partial ->
            localError = null
            livePartial = partial
        },
        onError = { msg ->
            livePartial = ""
            localError = msg
        }
    )

    val aiAudioRecorder = rememberAiAudioRecorderController(
        onError = { msg -> localError = msg }
    )

    LaunchedEffect(Unit) {
        controller.start()
    }

    val pulseTransition = rememberInfiniteTransition(label = "sheet_mic_pulse")
    val outerPulse by pulseTransition.animateFloat(
        initialValue = 1f,
        targetValue = if (controller.isListening || aiAudioRecorder.isRecording) 1.2f else 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(650),
            repeatMode = RepeatMode.Reverse
        ),
        label = "outer_pulse"
    )

    val activeElapsed = if (sheetMode == 1) aiAudioRecorder.elapsedSeconds else controller.elapsedSeconds
    val mins = activeElapsed / 60
    val secs = activeElapsed % 60
    val timerText = remember(activeElapsed) {
        val mStr = QafilahTime.toArabicDigits(mins).padStart(2, '٠')
        val sStr = QafilahTime.toArabicDigits(secs).padStart(2, '٠')
        "$mStr:$sStr"
    }

    ModalBottomSheet(
        onDismissRequest = {
            controller.stop()
            if (aiAudioRecorder.isRecording) aiAudioRecorder.stop()
            if (aiAudioRecorder.isPlaying) aiAudioRecorder.togglePlayback()
            onDismiss()
        },
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.surface,
        shape = RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp)
                .padding(bottom = 16.dp)
                .navigationBarsPadding(),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = MaterialTheme.colorScheme.primaryContainer
                    ) {
                        Icon(
                            imageVector = Icons.Default.AutoAwesome,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier
                                .padding(7.dp)
                                .size(18.dp)
                        )
                    }
                    Column {
                        Text("الأوامر الصوتية والإملاء الممتد", style = MaterialTheme.typography.titleMedium)
                        Text(
                            text = if (controller.isListening) {
                                "جاري الاستماع (${timerText}) — تحدث بحرية"
                            } else {
                                "تحدث بأمرك أو عدّل النص ثم نفّذه بالمساعد"
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = if (controller.isListening) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    if (onOpenAiCamera != null) {
                        IconButton(
                            onClick = {
                                controller.stop()
                                if (aiAudioRecorder.isRecording) aiAudioRecorder.stop()
                                if (aiAudioRecorder.isPlaying) aiAudioRecorder.togglePlayback()
                                onOpenAiCamera()
                            },
                            modifier = Modifier.size(48.dp).testTag("voice_sheet_camera_shortcut")
                        ) {
                            Icon(
                                Icons.Default.CameraAlt,
                                contentDescription = "عدسة التصوير الذكي",
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                    }
                    IconButton(
                        onClick = {
                            controller.stop()
                            if (aiAudioRecorder.isRecording) aiAudioRecorder.stop()
                            if (aiAudioRecorder.isPlaying) aiAudioRecorder.togglePlayback()
                            onDismiss()
                        },
                        modifier = Modifier.size(48.dp)
                    ) {
                        Icon(Icons.Default.Close, contentDescription = "إغلاق", modifier = Modifier.size(20.dp))
                    }
                }
            }

            if (onAnalyzeVoiceAudio != null) {
                SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                    SegmentedButton(
                        selected = sheetMode == 0,
                        onClick = {
                            if (aiAudioRecorder.isRecording) aiAudioRecorder.stop()
                            if (aiAudioRecorder.isPlaying) aiAudioRecorder.togglePlayback()
                            sheetMode = 0
                        },
                        shape = SegmentedButtonDefaults.itemShape(index = 0, count = 2),
                        modifier = Modifier.testTag("voice_sheet_mode_dictation")
                    ) {
                        Text("أمر وإملاء نصي")
                    }
                    SegmentedButton(
                        selected = sheetMode == 1,
                        onClick = {
                            controller.stop()
                            sheetMode = 1
                        },
                        shape = SegmentedButtonDefaults.itemShape(index = 1, count = 2),
                        modifier = Modifier.testTag("voice_sheet_mode_ai_audio")
                    ) {
                        Text("تسجيل ذكي AI (تفكيك)")
                    }
                }
            }

            if (sheetMode == 0) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    FilterChip(
                        selected = continuousMode,
                        onClick = { continuousMode = !continuousMode },
                        label = { Text(if (continuousMode) "إملاء متواصل" else "مقطع واحد") },
                        leadingIcon = {
                            Icon(
                                Icons.Default.AllInclusive,
                                contentDescription = null,
                                modifier = Modifier.size(16.dp)
                            )
                        },
                        modifier = Modifier.testTag("voice_continuous_toggle")
                    )

                    FilterChip(
                        selected = appSettings.voiceAutoExecuteEdits,
                        onClick = {
                            AppSettingsStore.setVoiceAutoExecuteEdits(!appSettings.voiceAutoExecuteEdits)
                        },
                        label = {
                            Text(
                                if (appSettings.voiceAutoExecuteEdits) "تعديل الحجاج: تنفيذ فوري"
                                else "تعديل الحجاج: تأكيد سريع"
                            )
                        },
                        leadingIcon = {
                            Icon(
                                Icons.Default.AutoAwesome,
                                contentDescription = null,
                                modifier = Modifier.size(16.dp)
                            )
                        },
                        modifier = Modifier.testTag("voice_auto_edits_toggle")
                    )

                    if (controller.isListening || controller.elapsedSeconds > 0) {
                        StatusBadge(
                            label = "المدة $timerText",
                            containerColor = MaterialTheme.colorScheme.primaryContainer,
                            contentColor = MaterialTheme.colorScheme.primary
                        )
                    }
                }
            } else {
                Text(
                    text = "سجّل ملاحظتك الصوتية كاملة (الأدوية، العهدة، الأعداد، الحجاج) ليحللها الذكاء الاصطناعي ويفككها ويوزعها على الأقسام.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            if (sheetMode == 0) {
                // Center Mic Visualizer & Tap Target
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 2.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Box(
                        modifier = Modifier
                            .size(84.dp)
                            .scale(outerPulse)
                            .background(
                                color = if (controller.isListening) {
                                    MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.5f)
                                } else {
                                    MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f)
                                },
                                shape = CircleShape
                            )
                    )
                    Surface(
                        onClick = { controller.startOrToggle() },
                        shape = CircleShape,
                        color = if (controller.isListening) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary,
                        contentColor = if (controller.isListening) MaterialTheme.colorScheme.onError else MaterialTheme.colorScheme.onPrimary,
                        modifier = Modifier
                            .size(64.dp)
                            .testTag("voice_sheet_mic_toggle")
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = if (controller.isListening) Icons.Default.Stop else Icons.Default.Mic,
                                contentDescription = if (controller.isListening) "إيقاف الاستماع" else "ابدأ التحدث",
                                modifier = Modifier.size(24.dp)
                            )
                        }
                    }
                }

                // Live editable transcript box
                OutlinedTextField(
                    value = combinedTranscript,
                    onValueChange = {
                        committedTranscript = it
                        livePartial = ""
                    },
                    label = { Text("النص المحوّل من الصوت") },
                    placeholder = { Text("تحدث بجمل متعددة، وسيُجمع كلامك تلقائياً دون انقطاع...") },
                    minLines = 3,
                    maxLines = 5,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("voice_sheet_transcript_input")
                )

                AnimatedVisibility(visible = !localError.isNullOrBlank()) {
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = QafilahTheme.extraColors.beigePanel,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = localError.orEmpty(),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(10.dp)
                        )
                    }
                }

                // Suggested spoken commands
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(
                        text = "أمثلة أوامر سريعة (اضغط للاختيار):",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        VOICE_COMMAND_EXAMPLES.forEach { sample ->
                            AssistChip(
                                onClick = {
                                    committedTranscript = sample
                                    livePartial = ""
                                    localError = null
                                },
                                label = { Text(sample, style = MaterialTheme.typography.labelSmall) }
                            )
                        }
                    }
                }

                // Action Buttons
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedButton(
                        onClick = {
                            committedTranscript = ""
                            livePartial = ""
                            localError = null
                            controller.start()
                        },
                        modifier = Modifier.height(48.dp)
                    ) {
                        Icon(Icons.Default.Refresh, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("جديد")
                    }

                    OutlinedButton(
                        onClick = {
                            copyToClipboard(context, "أمر صوتي", combinedTranscript)
                            onToast("تم نسخ النص الصوتي")
                        },
                        enabled = combinedTranscript.isNotBlank(),
                        modifier = Modifier.height(48.dp)
                    ) {
                        Icon(Icons.Default.ContentCopy, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("نسخ")
                    }

                    Button(
                        onClick = {
                            val finalCmd = combinedTranscript.trim()
                            if (finalCmd.isNotBlank()) {
                                controller.stop()
                                onExecuteInAssistant(finalCmd)
                            }
                        },
                        enabled = combinedTranscript.isNotBlank(),
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .testTag("voice_sheet_execute_button")
                    ) {
                        Icon(Icons.AutoMirrored.Filled.Send, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("تنفيذ بالمساعد")
                    }
                }
            } else {
                // AI Audio Recording Mode
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Box(
                            modifier = Modifier
                                .size(86.dp)
                                .scale(outerPulse)
                                .background(
                                    color = if (aiAudioRecorder.isRecording) {
                                        MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.5f)
                                    } else {
                                        MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f)
                                    },
                                    shape = CircleShape
                                )
                        )
                        Surface(
                            onClick = { aiAudioRecorder.toggleRecording() },
                            shape = CircleShape,
                            color = if (aiAudioRecorder.isRecording) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary,
                            contentColor = if (aiAudioRecorder.isRecording) MaterialTheme.colorScheme.onError else MaterialTheme.colorScheme.onPrimary,
                            modifier = Modifier
                                .size(66.dp)
                                .testTag("voice_sheet_ai_record_toggle")
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    imageVector = if (aiAudioRecorder.isRecording) Icons.Default.Stop else Icons.Default.GraphicEq,
                                    contentDescription = if (aiAudioRecorder.isRecording) "إيقاف التسجيل" else "بدء التسجيل الصوتي الذكي",
                                    modifier = Modifier.size(26.dp)
                                )
                            }
                        }
                    }

                    Text(
                        text = when {
                            aiAudioRecorder.isRecording -> "جاري تسجيل الصوت للذكاء الاصطناعي ($timerText)"
                            aiAudioRecorder.hasRecordedAudio -> "تم تسجيل المقطع ($timerText)"
                            else -> "اضغط لبدء تسجيل صوتي حتى ٣ دقائق"
                        },
                        style = MaterialTheme.typography.titleSmall,
                        color = if (aiAudioRecorder.isRecording) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurface
                    )

                    if (aiAudioRecorder.isRecording) {
                        LinearProgressIndicator(
                            progress = { aiAudioRecorder.amplitude.coerceIn(0.05f, 1f) },
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(6.dp)
                                .clip(RoundedCornerShape(999.dp))
                        )
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        OutlinedButton(
                            onClick = { aiAudioRecorder.togglePlayback() },
                            enabled = !aiAudioRecorder.isRecording && aiAudioRecorder.hasRecordedAudio,
                            modifier = Modifier.height(48.dp)
                        ) {
                            Icon(
                                imageVector = if (aiAudioRecorder.isPlaying) Icons.Default.Pause else Icons.Default.PlayArrow,
                                contentDescription = null,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(Modifier.width(4.dp))
                            Text(if (aiAudioRecorder.isPlaying) "إيقاف" else "استماع")
                        }

                        Button(
                            onClick = {
                                if (aiAudioRecorder.isPlaying) aiAudioRecorder.togglePlayback()
                                val bytes = aiAudioRecorder.audioBytes
                                if (bytes != null && bytes.isNotEmpty()) {
                                    onAnalyzeVoiceAudio?.invoke(bytes)
                                } else {
                                    onToast("يرجى تسجيل مقطع صوتي أولاً.")
                                }
                            },
                            enabled = !aiAudioRecorder.isRecording && aiAudioRecorder.hasRecordedAudio,
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                                .testTag("voice_sheet_ai_analyze_button")
                        ) {
                            Icon(Icons.Default.AutoAwesome, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("تحليل وتفكيك وتوزيع")
                        }
                    }
                }
            }
        }
    }
}
