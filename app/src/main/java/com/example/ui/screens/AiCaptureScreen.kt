package com.example.ui.screens

import android.Manifest
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Archive
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.CallSplit
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.GraphicEq
import androidx.compose.material.icons.filled.Inventory2
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.PhotoLibrary
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import kotlinx.coroutines.launch
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import com.example.core.AiImageCaptureHelper
import com.example.core.FieldVoiceMicButton
import com.example.core.appendSpokenText
import com.example.core.rememberAiAudioRecorderController
import com.example.model.AiCaptureAnalysisResult
import com.example.model.AiDetectedItem
import com.example.model.AiRoutingDestination
import com.example.model.OwnerScope
import com.example.model.Pilgrim
import com.example.model.QafilahTime
import com.example.model.SupervisorWorkspace
import com.example.ui.components.QafilahCard
import com.example.ui.components.StatusBadge
import com.example.ui.components.SubScreenTopBar
import com.example.ui.theme.QafilahTheme
import com.example.viewmodel.AiCaptureUiState
import java.util.UUID

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun AiCaptureScreen(
    workspace: SupervisorWorkspace,
    captureState: AiCaptureUiState,
    initialMode: String = "image",
    initialPilgrimId: String = "",
    isBusy: Boolean,
    onBack: () -> Unit,
    onAnalyzeImage: (bitmap: Bitmap, preselectedPilgrim: Pilgrim?, extraHint: String) -> Unit,
    onAnalyzeAudio: (bytes: ByteArray, preselectedPilgrim: Pilgrim?, extraHint: String) -> Unit,
    onUpdateResult: ((AiCaptureAnalysisResult) -> AiCaptureAnalysisResult) -> Unit,
    onCommitDistribution: (
        captureMode: String,
        title: String,
        summary: String,
        transcript: String,
        items: List<AiDetectedItem>,
        archiveOnly: Boolean,
        onCompleted: (Int) -> Unit
    ) -> Unit,
    onClearCapture: () -> Unit,
    onOpenArchive: () -> Unit,
    onToast: (String) -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    var selectedTab by rememberSaveable(initialMode) {
        mutableIntStateOf(if (initialMode == "audio") 1 else 0)
    }
    var selectedPilgrimId by rememberSaveable(initialPilgrimId) {
        mutableStateOf(initialPilgrimId)
    }
    val preselectedPilgrim = remember(workspace.pilgrims, selectedPilgrimId) {
        workspace.pilgrims.firstOrNull { it.id == selectedPilgrimId }
    }

    var extraHint by rememberSaveable { mutableStateOf("") }
    var selectedBitmap by remember { mutableStateOf<Bitmap?>(null) }
    var pendingCameraUri by remember { mutableStateOf<Uri?>(null) }
    var editingItem by remember { mutableStateOf<AiDetectedItem?>(null) }

    val audioRecorder = rememberAiAudioRecorderController(
        onError = onToast
    )

    BackHandler {
        if (audioRecorder.isRecording) audioRecorder.stop()
        if (audioRecorder.isPlaying) audioRecorder.togglePlayback()
        onBack()
    }

    val takePictureLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.TakePicture()
    ) { success ->
        val uri = pendingCameraUri
        if (success && uri != null) {
            scope.launch {
                val bmp = AiImageCaptureHelper.loadAndDownscaleBitmap(context, uri)
                if (bmp != null) {
                    selectedBitmap = bmp
                    onClearCapture()
                } else {
                    onToast("تعذر قراءة الصورة الملتقطة.")
                }
            }
        }
    }

    fun launchCameraCapture() {
        runCatching {
            val (uri, _) = AiImageCaptureHelper.createTempCaptureUri(context)
            pendingCameraUri = uri
            takePictureLauncher.launch(uri)
        }.onFailure {
            onToast("تعذر فتح الكاميرا على هذا الجهاز.")
        }
    }

    val cameraPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) {
            launchCameraCapture()
        } else {
            onToast("يلزم إذن الكاميرا لالتقاط صور الأدوية والمستلزمات.")
        }
    }

    val pickPhotoLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            scope.launch {
                val bmp = AiImageCaptureHelper.loadAndDownscaleBitmap(context, uri)
                if (bmp != null) {
                    selectedBitmap = bmp
                    onClearCapture()
                } else {
                    onToast("تعذر تحميل الصورة المختارة.")
                }
            }
        }
    }

    Column(modifier = Modifier.fillMaxSize()) {
        SubScreenTopBar(
            title = "العدسة والصوت الذكي",
            subtitle = "تعرّف وعدّ الوحدات وتفكيكها وتوزيعها بالأقسام",
            onBack = {
                if (audioRecorder.isRecording) audioRecorder.stop()
                if (audioRecorder.isPlaying) audioRecorder.togglePlayback()
                onBack()
            },
            actions = {
                IconButton(
                    onClick = onOpenArchive,
                    modifier = Modifier
                        .size(48.dp)
                        .testTag("ai_capture_open_archive_button")
                ) {
                    Icon(
                        imageVector = Icons.Default.Archive,
                        contentDescription = "العهدة والأرشيف الذكي",
                        tint = MaterialTheme.colorScheme.primary
                    )
                }
            }
        )

        Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
            LazyColumn(
                modifier = Modifier
                    .widthIn(max = 840.dp)
                    .fillMaxSize(),
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                // Scope Selection (Supervisor/Campaign vs Specific Pilgrim)
                item {
                    QafilahCard(containerColor = MaterialTheme.colorScheme.surface) {
                        Text(
                            text = "نطاق الفحص والتوزيع المبدئي",
                            style = MaterialTheme.typography.titleSmall,
                            color = MaterialTheme.colorScheme.primary
                        )
                        Spacer(Modifier.height(6.dp))
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            FilterChip(
                                selected = selectedPilgrimId.isBlank(),
                                onClick = { selectedPilgrimId = "" },
                                label = { Text("فرز تلقائي (المشرف والحجاج)") },
                                modifier = Modifier.testTag("capture_scope_auto_chip")
                            )
                            workspace.pilgrims.forEach { p ->
                                FilterChip(
                                    selected = selectedPilgrimId == p.id,
                                    onClick = { selectedPilgrimId = p.id },
                                    leadingIcon = {
                                        Icon(
                                            Icons.Default.Person,
                                            contentDescription = null,
                                            modifier = Modifier.size(16.dp)
                                        )
                                    },
                                    label = {
                                        Text(
                                            "${p.fullName}${if (p.roomNo.isNotBlank()) " (${p.roomNo})" else ""}",
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                )
                            }
                        }
                    }
                }

                // Capture Mode Switch
                item {
                    SingleChoiceSegmentedButtonRow(
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        SegmentedButton(
                            selected = selectedTab == 0,
                            onClick = {
                                if (audioRecorder.isRecording) audioRecorder.stop()
                                if (audioRecorder.isPlaying) audioRecorder.togglePlayback()
                                selectedTab = 0
                            },
                            shape = SegmentedButtonDefaults.itemShape(index = 0, count = 2),
                            icon = {
                                Icon(
                                    Icons.Default.CameraAlt,
                                    contentDescription = null,
                                    modifier = Modifier.size(18.dp)
                                )
                            },
                            modifier = Modifier.testTag("capture_tab_image")
                        ) {
                            Text("التصوير والصور")
                        }
                        SegmentedButton(
                            selected = selectedTab == 1,
                            onClick = { selectedTab = 1 },
                            shape = SegmentedButtonDefaults.itemShape(index = 1, count = 2),
                            icon = {
                                Icon(
                                    Icons.Default.GraphicEq,
                                    contentDescription = null,
                                    modifier = Modifier.size(18.dp)
                                )
                            },
                            modifier = Modifier.testTag("capture_tab_audio")
                        ) {
                            Text("التسجيل الصوتي AI")
                        }
                    }
                }

                // Input Capture Section
                if (selectedTab == 0) {
                    item {
                        QafilahCard {
                            Text(
                                text = "التقاط صورة الأدوية أو المستلزمات",
                                style = MaterialTheme.typography.titleMedium
                            )
                            Spacer(Modifier.height(4.dp))
                            Text(
                                text = "صوّر علب الأدوية أو الأجهزة أو الأمتعة ليقوم الذكاء الاصطناعي بعدّ الوحدات وتفكيك كل صنف ووضعه في قسمه الصحيح.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Spacer(Modifier.height(12.dp))

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Button(
                                    onClick = {
                                        val granted = ContextCompat.checkSelfPermission(
                                            context,
                                            Manifest.permission.CAMERA
                                        ) == PackageManager.PERMISSION_GRANTED
                                        if (granted) {
                                            launchCameraCapture()
                                        } else {
                                            cameraPermissionLauncher.launch(Manifest.permission.CAMERA)
                                        }
                                    },
                                    enabled = captureState !is AiCaptureUiState.Analyzing,
                                    modifier = Modifier
                                        .weight(1f)
                                        .height(48.dp)
                                        .testTag("ai_capture_camera_button")
                                ) {
                                    Icon(Icons.Default.CameraAlt, contentDescription = null, modifier = Modifier.size(18.dp))
                                    Spacer(Modifier.width(6.dp))
                                    Text("التقاط بالكاميرا")
                                }
                                OutlinedButton(
                                    onClick = {
                                        pickPhotoLauncher.launch(
                                            PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                                        )
                                    },
                                    enabled = captureState !is AiCaptureUiState.Analyzing,
                                    modifier = Modifier
                                        .weight(1f)
                                        .height(48.dp)
                                        .testTag("ai_capture_gallery_button")
                                ) {
                                    Icon(Icons.Default.PhotoLibrary, contentDescription = null, modifier = Modifier.size(18.dp))
                                    Spacer(Modifier.width(6.dp))
                                    Text("من المعرض")
                                }
                            }

                            selectedBitmap?.let { bmp ->
                                Spacer(Modifier.height(12.dp))
                                Image(
                                    bitmap = bmp.asImageBitmap(),
                                    contentDescription = "الصورة المختارة للتحليل",
                                    contentScale = ContentScale.Crop,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(210.dp)
                                        .clip(RoundedCornerShape(14.dp))
                                )
                            }

                            Spacer(Modifier.height(10.dp))
                            OutlinedTextField(
                                value = extraHint,
                                onValueChange = { extraHint = it },
                                label = { Text("توضيح إضافي قبل التحليل (اختياري)") },
                                placeholder = { Text("مثال: هذه أدوية غرفة ٢٠٢ أو عهدة المخيم") },
                                trailingIcon = {
                                    FieldVoiceMicButton(
                                        onAppendText = { spoken -> extraHint = appendSpokenText(extraHint, spoken) },
                                        onError = onToast
                                    )
                                },
                                singleLine = true,
                                modifier = Modifier.fillMaxWidth()
                            )

                            if (selectedBitmap != null) {
                                Spacer(Modifier.height(12.dp))
                                Button(
                                    onClick = {
                                        selectedBitmap?.let {
                                            onAnalyzeImage(it, preselectedPilgrim, extraHint)
                                        }
                                    },
                                    enabled = captureState !is AiCaptureUiState.Analyzing && !isBusy,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(48.dp)
                                        .testTag("ai_analyze_image_button")
                                ) {
                                    Icon(Icons.Default.AutoAwesome, contentDescription = null, modifier = Modifier.size(18.dp))
                                    Spacer(Modifier.width(6.dp))
                                    Text("تحليل وفرز وعدّ الوحدات بالذكاء الاصطناعي")
                                }
                            }
                        }
                    }
                } else {
                    item {
                        QafilahCard {
                            Text(
                                text = "التسجيل الصوتي الذكي وتفكيك الأوامر",
                                style = MaterialTheme.typography.titleMedium
                            )
                            Spacer(Modifier.height(4.dp))
                            Text(
                                text = "سجّل ملاحظة صوتية تتضمن عدة أصناف أو أدوية أو عهد أو تعليمات مع أعدادها، وسيتم تفريغها وتفكيكها وتوزيع كل جزء في قسمه.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Spacer(Modifier.height(14.dp))

                            val mins = audioRecorder.elapsedSeconds / 60
                            val secs = audioRecorder.elapsedSeconds % 60
                            val timerLabel = "${QafilahTime.toArabicDigits(mins).padStart(2, '٠')}:${QafilahTime.toArabicDigits(secs).padStart(2, '٠')}"

                            Surface(
                                shape = RoundedCornerShape(16.dp),
                                color = QafilahTheme.extraColors.beigePanel,
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Column(
                                    modifier = Modifier.padding(16.dp),
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    Surface(
                                        onClick = { audioRecorder.toggleRecording() },
                                        shape = CircleShape,
                                        color = if (audioRecorder.isRecording) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary,
                                        contentColor = if (audioRecorder.isRecording) MaterialTheme.colorScheme.onError else MaterialTheme.colorScheme.onPrimary,
                                        modifier = Modifier
                                            .size(68.dp)
                                            .testTag("ai_audio_record_button")
                                    ) {
                                        Box(contentAlignment = Alignment.Center) {
                                            Icon(
                                                imageVector = if (audioRecorder.isRecording) Icons.Default.Stop else Icons.Default.Mic,
                                                contentDescription = if (audioRecorder.isRecording) "إيقاف التسجيل" else "بدء التسجيل الصوتي",
                                                modifier = Modifier.size(28.dp)
                                            )
                                        }
                                    }

                                    Text(
                                        text = when {
                                            audioRecorder.isRecording -> "جاري التسجيل... ($timerLabel)"
                                            audioRecorder.hasRecordedAudio -> "تم تسجيل المقطع ($timerLabel)"
                                            else -> "اضغط لبدء التسجيل الصوتي (حتى ٣ دقائق)"
                                        },
                                        style = MaterialTheme.typography.titleSmall,
                                        color = if (audioRecorder.isRecording) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurface
                                    )

                                    if (audioRecorder.isRecording) {
                                        LinearProgressIndicator(
                                            progress = { (audioRecorder.amplitude.coerceIn(0.05f, 1f)) },
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .height(6.dp)
                                                .clip(RoundedCornerShape(999.dp))
                                        )
                                    }

                                    if (!audioRecorder.isRecording && audioRecorder.hasRecordedAudio) {
                                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                            OutlinedButton(
                                                onClick = { audioRecorder.togglePlayback() },
                                                modifier = Modifier
                                                    .height(48.dp)
                                                    .testTag("ai_audio_play_button")
                                            ) {
                                                Icon(
                                                    imageVector = if (audioRecorder.isPlaying) Icons.Default.Pause else Icons.Default.PlayArrow,
                                                    contentDescription = null,
                                                    modifier = Modifier.size(18.dp)
                                                )
                                                Spacer(Modifier.width(4.dp))
                                                Text(if (audioRecorder.isPlaying) "إيقاف" else "استماع")
                                            }
                                            OutlinedButton(
                                                onClick = {
                                                    audioRecorder.clear()
                                                    onClearCapture()
                                                },
                                                modifier = Modifier.height(48.dp)
                                            ) {
                                                Icon(Icons.Default.Refresh, contentDescription = null, modifier = Modifier.size(18.dp))
                                                Spacer(Modifier.width(4.dp))
                                                Text("إعادة")
                                            }
                                        }
                                    }
                                }
                            }

                            Spacer(Modifier.height(10.dp))
                            OutlinedTextField(
                                value = extraHint,
                                onValueChange = { extraHint = it },
                                label = { Text("توضيح إضافي قبل التحليل (اختياري)") },
                                placeholder = { Text("مثال: وزّع الأدوية على الصيدلية والعهدة للمشرف") },
                                singleLine = true,
                                modifier = Modifier.fillMaxWidth()
                            )

                            if (!audioRecorder.isRecording && audioRecorder.hasRecordedAudio) {
                                Spacer(Modifier.height(12.dp))
                                Button(
                                    onClick = {
                                        val bytes = audioRecorder.audioBytes
                                        if (bytes == null || bytes.isEmpty()) {
                                            onToast("لم يتم العثور على ملف التسجيل الصوتي.")
                                        } else {
                                            onAnalyzeAudio(bytes, preselectedPilgrim, extraHint)
                                        }
                                    },
                                    enabled = captureState !is AiCaptureUiState.Analyzing && !isBusy,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(48.dp)
                                        .testTag("ai_analyze_audio_button")
                                ) {
                                    Icon(Icons.Default.AutoAwesome, contentDescription = null, modifier = Modifier.size(18.dp))
                                    Spacer(Modifier.width(6.dp))
                                    Text("تحليل وتفكيك الصوت بالذكاء الاصطناعي")
                                }
                            }
                        }
                    }
                }

                // Analyzing State
                if (captureState is AiCaptureUiState.Analyzing) {
                    item {
                        QafilahCard(containerColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.65f)) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                CircularProgressIndicator(modifier = Modifier.size(28.dp), strokeWidth = 3.dp)
                                Column {
                                    Text(
                                        text = if (captureState.captureMode == "image") {
                                            "جاري قراءة الصورة وعدّ الوحدات وفرزها..."
                                        } else {
                                            "جاري تفريغ التسجيل الصوتي وتفكيك عناصره..."
                                        },
                                        style = MaterialTheme.typography.titleSmall,
                                        color = MaterialTheme.colorScheme.primary
                                    )
                                    Text(
                                        "يتم تصنيف كل جزء وتحديد تبعيته للمشرف أو الحجاج تلقائياً.",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                        }
                    }
                }

                // Error State
                if (captureState is AiCaptureUiState.Error) {
                    item {
                        QafilahCard(
                            containerColor = MaterialTheme.colorScheme.errorContainer,
                            borderColor = MaterialTheme.colorScheme.error.copy(alpha = 0.45f)
                        ) {
                            Text(
                                text = captureState.message,
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onErrorContainer
                            )
                        }
                    }
                }

                // Smart Breakdown & Distribution Review Board
                if (captureState is AiCaptureUiState.Ready) {
                    val result = captureState.result
                    val selectedItems = result.detectedItems.filter { it.selected }
                    val totalUnits = selectedItems.sumOf { it.quantity }

                    item {
                        QafilahCard(
                            containerColor = QafilahTheme.extraColors.deepGreenBanner,
                            borderColor = QafilahTheme.extraColors.deepGreenBanner
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = "نتيجة الفرز والتفكيك الذكي",
                                    style = MaterialTheme.typography.titleMedium,
                                    color = Color.White
                                )
                                StatusBadge(
                                    label = if (result.captureMode == "audio") "صوت AI" else "عدسة AI",
                                    containerColor = Color.White.copy(alpha = 0.18f),
                                    contentColor = Color.White
                                )
                            }
                            Spacer(Modifier.height(8.dp))
                            Text(
                                text = result.title,
                                style = MaterialTheme.typography.titleSmall,
                                color = Color(0xFFF4ECDA),
                                fontWeight = FontWeight.Bold
                            )
                            Spacer(Modifier.height(4.dp))
                            Text(
                                text = result.captureSummary,
                                style = MaterialTheme.typography.bodySmall,
                                color = Color.White.copy(alpha = 0.92f)
                            )
                            if (result.transcript.isNotBlank()) {
                                Spacer(Modifier.height(8.dp))
                                Surface(
                                    shape = RoundedCornerShape(10.dp),
                                    color = Color.White.copy(alpha = 0.12f),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Text(
                                        text = "النص المفرّغ: «${result.transcript}»",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = Color(0xFFF5EFE2),
                                        modifier = Modifier.padding(10.dp)
                                    )
                                }
                            }
                            Spacer(Modifier.height(10.dp))
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                StatusBadge(
                                    label = "الأصناف المحددة: ${QafilahTime.toArabicDigits(selectedItems.size)}",
                                    containerColor = Color(0xFFF4ECDA),
                                    contentColor = Color(0xFF073122)
                                )
                                StatusBadge(
                                    label = "إجمالي الوحدات: ${QafilahTime.toArabicDigits(totalUnits.toInt())}",
                                    containerColor = Color.White.copy(alpha = 0.2f),
                                    contentColor = Color.White
                                )
                            }
                        }
                    }

                    item {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "مراجعة وتوجيه كل جزء (${QafilahTime.toArabicDigits(result.detectedItems.size)})",
                                style = MaterialTheme.typography.titleMedium
                            )
                            TextButton(
                                onClick = {
                                    val newItem = AiDetectedItem(
                                        id = UUID.randomUUID().toString(),
                                        itemName = "صنف مضاف يدوياً",
                                        ownerScope = if (preselectedPilgrim != null) OwnerScope.PILGRIM else OwnerScope.SUPERVISOR,
                                        matchedPilgrimId = preselectedPilgrim?.id.orEmpty(),
                                        matchedPilgrimName = preselectedPilgrim?.fullName.orEmpty(),
                                        destination = if (preselectedPilgrim != null) {
                                            AiRoutingDestination.PILGRIM_BELONGING_NOTE
                                        } else {
                                            AiRoutingDestination.SUPERVISOR_SUPPLY
                                        }
                                    )
                                    onUpdateResult { res ->
                                        res.copy(detectedItems = res.detectedItems + newItem)
                                    }
                                    editingItem = newItem
                                }
                            ) {
                                Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(4.dp))
                                Text("إضافة جزء")
                            }
                        }
                    }

                    items(result.detectedItems, key = { it.id }) { item ->
                        DetectedItemReviewCard(
                            item = item,
                            pilgrims = workspace.pilgrims,
                            onToggleSelect = { checked ->
                                onUpdateResult { res ->
                                    res.copy(
                                        detectedItems = res.detectedItems.map {
                                            if (it.id == item.id) it.copy(selected = checked) else it
                                        }
                                    )
                                }
                            },
                            onAdjustQuantity = { delta ->
                                onUpdateResult { res ->
                                    res.copy(
                                        detectedItems = res.detectedItems.map {
                                            if (it.id == item.id) {
                                                it.copy(quantity = (it.quantity + delta).coerceIn(1L, 10000L))
                                            } else it
                                        }
                                    )
                                }
                            },
                            onChangeOwnerScope = { scope ->
                                onUpdateResult { res ->
                                    res.copy(
                                        detectedItems = res.detectedItems.map {
                                            if (it.id != item.id) it
                                            else {
                                                val fallbackPilgrim = if (scope == OwnerScope.PILGRIM) {
                                                    workspace.pilgrims.firstOrNull { p -> p.id == it.matchedPilgrimId }
                                                        ?: preselectedPilgrim
                                                        ?: workspace.pilgrims.firstOrNull()
                                                } else null
                                                val nextDest = if (scope == OwnerScope.SUPERVISOR) {
                                                    when (it.destination) {
                                                        AiRoutingDestination.PILGRIM_MEDICATION,
                                                        AiRoutingDestination.DISPENSE_TO_PILGRIM -> AiRoutingDestination.PHARMACY_INVENTORY
                                                        AiRoutingDestination.PILGRIM_BELONGING_NOTE -> AiRoutingDestination.SUPERVISOR_SUPPLY
                                                        else -> it.destination
                                                    }
                                                } else {
                                                    when (it.destination) {
                                                        AiRoutingDestination.PHARMACY_INVENTORY -> AiRoutingDestination.PILGRIM_MEDICATION
                                                        AiRoutingDestination.SUPERVISOR_SUPPLY -> AiRoutingDestination.PILGRIM_BELONGING_NOTE
                                                        else -> it.destination
                                                    }
                                                }
                                                it.copy(
                                                    ownerScope = scope,
                                                    matchedPilgrimId = fallbackPilgrim?.id.orEmpty(),
                                                    matchedPilgrimName = fallbackPilgrim?.fullName.orEmpty(),
                                                    destination = nextDest
                                                )
                                            }
                                        }
                                    )
                                }
                            },
                            onSelectPilgrim = { pilgrim ->
                                onUpdateResult { res ->
                                    res.copy(
                                        detectedItems = res.detectedItems.map {
                                            if (it.id == item.id) {
                                                it.copy(
                                                    ownerScope = OwnerScope.PILGRIM,
                                                    matchedPilgrimId = pilgrim.id,
                                                    matchedPilgrimName = pilgrim.fullName
                                                )
                                            } else it
                                        }
                                    )
                                }
                            },
                            onSelectDestination = { dest ->
                                onUpdateResult { res ->
                                    res.copy(
                                        detectedItems = res.detectedItems.map {
                                            if (it.id == item.id) {
                                                val needsPilgrim = dest in listOf(
                                                    AiRoutingDestination.PILGRIM_MEDICATION,
                                                    AiRoutingDestination.DISPENSE_TO_PILGRIM,
                                                    AiRoutingDestination.PILGRIM_BELONGING_NOTE
                                                )
                                                val fallbackPilgrim = if (needsPilgrim && it.matchedPilgrimId.isBlank()) {
                                                    preselectedPilgrim ?: workspace.pilgrims.firstOrNull()
                                                } else null
                                                it.copy(
                                                    destination = dest,
                                                    ownerScope = if (needsPilgrim) OwnerScope.PILGRIM else it.ownerScope,
                                                    matchedPilgrimId = fallbackPilgrim?.id ?: it.matchedPilgrimId,
                                                    matchedPilgrimName = fallbackPilgrim?.fullName ?: it.matchedPilgrimName
                                                )
                                            } else it
                                        }
                                    )
                                }
                            },
                            onSplitItem = {
                                if (item.quantity > 1L) {
                                    val half = (item.quantity / 2L).coerceAtLeast(1L)
                                    val rest = (item.quantity - half).coerceAtLeast(1L)
                                    val clone = item.copy(
                                        id = UUID.randomUUID().toString(),
                                        quantity = rest,
                                        notes = if (item.notes.isBlank()) "جزء مفكك" else "${item.notes} (جزء مفكك)"
                                    )
                                    onUpdateResult { res ->
                                        res.copy(
                                            detectedItems = res.detectedItems.flatMap {
                                                if (it.id == item.id) listOf(it.copy(quantity = half), clone)
                                                else listOf(it)
                                            }
                                        )
                                    }
                                    onToast("تم تفكيك «${item.itemName}» إلى جزأين لتوزيع مستقل")
                                }
                            },
                            onEdit = { editingItem = item },
                            onRemove = {
                                onUpdateResult { res ->
                                    res.copy(detectedItems = res.detectedItems.filterNot { it.id == item.id })
                                }
                            }
                        )
                    }

                    // Action Buttons: Distribute All vs Archive Only
                    item {
                        QafilahCard(containerColor = QafilahTheme.extraColors.beigePanel) {
                            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                Button(
                                    onClick = {
                                        onCommitDistribution(
                                            result.captureMode,
                                            result.title,
                                            result.captureSummary,
                                            result.transcript,
                                            result.detectedItems,
                                            false
                                        ) {
                                            selectedBitmap = null
                                            audioRecorder.clear()
                                            onClearCapture()
                                        }
                                    },
                                    enabled = selectedItems.isNotEmpty() && !isBusy,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(50.dp)
                                        .testTag("ai_distribute_all_button")
                                ) {
                                    Icon(Icons.Default.CheckCircle, contentDescription = null, modifier = Modifier.size(18.dp))
                                    Spacer(Modifier.width(6.dp))
                                    Text("توزيع الكل في الأقسام + أرشفة")
                                }

                                OutlinedButton(
                                    onClick = {
                                        onCommitDistribution(
                                            result.captureMode,
                                            result.title,
                                            result.captureSummary,
                                            result.transcript,
                                            result.detectedItems,
                                            true
                                        ) {
                                            selectedBitmap = null
                                            audioRecorder.clear()
                                            onClearCapture()
                                        }
                                    },
                                    enabled = selectedItems.isNotEmpty() && !isBusy,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(48.dp)
                                        .testTag("ai_archive_only_button")
                                ) {
                                    Icon(Icons.Default.Archive, contentDescription = null, modifier = Modifier.size(18.dp))
                                    Spacer(Modifier.width(6.dp))
                                    Text("حفظ في الأرشيف فقط")
                                }
                            }
                        }
                    }
                }

                item { Spacer(Modifier.height(84.dp)) }
            }
        }
    }

    editingItem?.let { current ->
        EditDetectedItemDialog(
            item = current,
            onDismiss = { editingItem = null },
            onSave = { updated ->
                onUpdateResult { res ->
                    res.copy(
                        detectedItems = res.detectedItems.map {
                            if (it.id == updated.id) updated else it
                        }
                    )
                }
                editingItem = null
            }
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun DetectedItemReviewCard(
    item: AiDetectedItem,
    pilgrims: List<Pilgrim>,
    onToggleSelect: (Boolean) -> Unit,
    onAdjustQuantity: (Long) -> Unit,
    onChangeOwnerScope: (OwnerScope) -> Unit,
    onSelectPilgrim: (Pilgrim) -> Unit,
    onSelectDestination: (AiRoutingDestination) -> Unit,
    onSplitItem: () -> Unit,
    onEdit: () -> Unit,
    onRemove: () -> Unit
) {
    val destinationOptions = remember(item.ownerScope) {
        if (item.ownerScope == OwnerScope.PILGRIM) {
            listOf(
                AiRoutingDestination.PILGRIM_MEDICATION,
                AiRoutingDestination.DISPENSE_TO_PILGRIM,
                AiRoutingDestination.PILGRIM_BELONGING_NOTE,
                AiRoutingDestination.SUPERVISOR_INSTRUCTION,
                AiRoutingDestination.ARCHIVE_ONLY
            )
        } else {
            listOf(
                AiRoutingDestination.PHARMACY_INVENTORY,
                AiRoutingDestination.SUPERVISOR_SUPPLY,
                AiRoutingDestination.SUPERVISOR_INSTRUCTION,
                AiRoutingDestination.ARCHIVE_ONLY
            )
        }
    }

    QafilahCard(
        containerColor = if (item.selected) MaterialTheme.colorScheme.surface else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.weight(1f)
            ) {
                Checkbox(
                    checked = item.selected,
                    onCheckedChange = onToggleSelect
                )
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = item.itemName,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )
                    val meta = buildList {
                        if (item.specs.isNotBlank()) add(item.specs)
                        if (item.storageLocation.isNotBlank()) add("المكان: ${item.storageLocation}")
                        if (item.expiryDate.isNotBlank()) add("ينتهي: ${item.expiryDate}")
                    }.joinToString(" • ")
                    if (meta.isNotBlank()) {
                        Text(
                            text = meta,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
            Row {
                if (item.quantity > 1L) {
                    IconButton(onClick = onSplitItem, modifier = Modifier.size(44.dp)) {
                        Icon(
                            Icons.Default.CallSplit,
                            contentDescription = "تفكيك إلى جزأين",
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }
                IconButton(onClick = onEdit, modifier = Modifier.size(44.dp)) {
                    Icon(Icons.Default.Edit, contentDescription = "تعديل الصنف", modifier = Modifier.size(18.dp))
                }
                IconButton(onClick = onRemove, modifier = Modifier.size(44.dp)) {
                    Icon(
                        Icons.Default.Delete,
                        contentDescription = "حذف الصنف",
                        tint = MaterialTheme.colorScheme.error,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }
        }

        Spacer(Modifier.height(8.dp))

        // Unit Counter Row
        Surface(
            shape = RoundedCornerShape(12.dp),
            color = QafilahTheme.extraColors.beigePanel,
            modifier = Modifier.fillMaxWidth()
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "العدد المفروز:",
                    style = MaterialTheme.typography.labelLarge
                )
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    IconButton(
                        onClick = { onAdjustQuantity(-1L) },
                        enabled = item.quantity > 1L,
                        modifier = Modifier.size(40.dp)
                    ) {
                        Icon(Icons.Default.Remove, contentDescription = "إنقاص العدد", modifier = Modifier.size(18.dp))
                    }
                    StatusBadge(
                        label = "${QafilahTime.toArabicDigits(item.quantity.toInt())} ${item.unitLabel}",
                        containerColor = MaterialTheme.colorScheme.primaryContainer,
                        contentColor = MaterialTheme.colorScheme.primary
                    )
                    IconButton(
                        onClick = { onAdjustQuantity(1L) },
                        modifier = Modifier.size(40.dp)
                    ) {
                        Icon(Icons.Default.Add, contentDescription = "زيادة العدد", modifier = Modifier.size(18.dp))
                    }
                }
            }
        }

        Spacer(Modifier.height(10.dp))

        // Scope Toggle (Supervisor vs Pilgrim)
        Text("التبعية:", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Spacer(Modifier.height(4.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            FilterChip(
                selected = item.ownerScope == OwnerScope.SUPERVISOR,
                onClick = { onChangeOwnerScope(OwnerScope.SUPERVISOR) },
                leadingIcon = { Icon(Icons.Default.Inventory2, contentDescription = null, modifier = Modifier.size(16.dp)) },
                label = { Text("المشرف والقافلة") }
            )
            FilterChip(
                selected = item.ownerScope == OwnerScope.PILGRIM,
                onClick = { onChangeOwnerScope(OwnerScope.PILGRIM) },
                leadingIcon = { Icon(Icons.Default.Person, contentDescription = null, modifier = Modifier.size(16.dp)) },
                label = { Text("خاص بحاج") }
            )
        }

        AnimatedVisibility(visible = item.ownerScope == OwnerScope.PILGRIM && pilgrims.isNotEmpty()) {
            Column(modifier = Modifier.padding(top = 6.dp)) {
                Text(
                    text = "تحديد الحاج:",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(Modifier.height(4.dp))
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    pilgrims.forEach { p ->
                        FilterChip(
                            selected = item.matchedPilgrimId == p.id,
                            onClick = { onSelectPilgrim(p) },
                            label = { Text(p.fullName) }
                        )
                    }
                }
            }
        }

        Spacer(Modifier.height(8.dp))
        HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.45f))
        Spacer(Modifier.height(8.dp))

        // Destination Routing Chips
        Text(
            text = "القسم المستهدف داخل البرنامج:",
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Spacer(Modifier.height(4.dp))
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            destinationOptions.forEach { dest ->
                FilterChip(
                    selected = item.destination == dest,
                    onClick = { onSelectDestination(dest) },
                    label = { Text(dest.arabicLabel, style = MaterialTheme.typography.labelSmall) }
                )
            }
        }

        if (item.notes.isNotBlank()) {
            Spacer(Modifier.height(6.dp))
            Text(
                text = "ملاحظة: ${item.notes}",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
private fun EditDetectedItemDialog(
    item: AiDetectedItem,
    onDismiss: () -> Unit,
    onSave: (AiDetectedItem) -> Unit
) {
    var name by remember { mutableStateOf(item.itemName) }
    var specs by remember { mutableStateOf(item.specs) }
    var unitLabel by remember { mutableStateOf(item.unitLabel) }
    var qtyText by remember { mutableStateOf(item.quantity.toString()) }
    var dose by remember { mutableStateOf(item.suggestedDose) }
    var storage by remember { mutableStateOf(item.storageLocation) }
    var notes by remember { mutableStateOf(item.notes) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("تعديل تفاصيل الجزء المفكك") },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text("اسم الصنف أو الغرض") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = specs,
                    onValueChange = { specs = it },
                    label = { Text("التركيز أو المواصفات") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = qtyText,
                        onValueChange = { qtyText = it.filter { ch -> ch.isDigit() } },
                        label = { Text("الكمية") },
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedTextField(
                        value = unitLabel,
                        onValueChange = { unitLabel = it },
                        label = { Text("الوحدة") },
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                }
                if (item.destination == AiRoutingDestination.PILGRIM_MEDICATION) {
                    OutlinedTextField(
                        value = dose,
                        onValueChange = { dose = it },
                        label = { Text("الجرعة المقترحة") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
                OutlinedTextField(
                    value = storage,
                    onValueChange = { storage = it },
                    label = { Text("مكان الحفظ أو الغرفة") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = notes,
                    onValueChange = { notes = it },
                    label = { Text("ملاحظات") },
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val qty = (qtyText.toLongOrNull() ?: 1L).coerceIn(1L, 10000L)
                    onSave(
                        item.copy(
                            itemName = name.trim().ifBlank { item.itemName },
                            specs = specs.trim(),
                            unitLabel = unitLabel.trim().ifBlank { "قطعة" },
                            quantity = qty,
                            suggestedDose = dose.trim(),
                            storageLocation = storage.trim(),
                            notes = notes.trim()
                        )
                    )
                },
                enabled = name.isNotBlank()
            ) {
                Text("حفظ")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("إلغاء") }
        }
    )
}
