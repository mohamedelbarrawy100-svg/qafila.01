package com.example.ui.components

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Call
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.PictureAsPdf
import androidx.compose.material.icons.filled.Print
import androidx.compose.material.icons.filled.QrCode2
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.runtime.CompositionLocalProvider
import com.example.core.PdfReportEngine
import com.example.core.QrCodeCanvas
import com.example.model.DoseSlotItem
import com.example.model.DoseSlotState
import com.example.model.QafilahTime
import com.example.model.ReportType
import com.example.model.SupervisorWorkspace
import com.example.ui.theme.QafilahTheme

fun dialPhone(context: Context, phone: String) {
    val clean = phone.trim()
    if (clean.isBlank()) return
    val intent = Intent(Intent.ACTION_DIAL, Uri.parse("tel:$clean"))
    runCatching { context.startActivity(intent) }
}

fun copyToClipboard(context: Context, label: String, text: String) {
    val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
    cm.setPrimaryClip(ClipData.newPlainText(label, text))
}

fun shareText(context: Context, text: String, chooserTitle: String = "مشاركة") {
    val send = Intent(Intent.ACTION_SEND).apply {
        type = "text/plain"
        putExtra(Intent.EXTRA_TEXT, text)
    }
    runCatching { context.startActivity(Intent.createChooser(send, chooserTitle)) }
}

@Composable
fun HaramainScreenBackdrop(
    modifier: Modifier = Modifier,
    content: @Composable BoxScope.() -> Unit
) {
    val bgTop = MaterialTheme.colorScheme.background
    val bgMid = QafilahTheme.extraColors.beigeCanvasDeep
    val primaryLine = MaterialTheme.colorScheme.primary.copy(alpha = 0.055f)
    val goldLine = MaterialTheme.colorScheme.secondary.copy(alpha = 0.065f)

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(
                brush = Brush.verticalGradient(
                    colors = listOf(bgTop, bgMid.copy(alpha = 0.6f), bgTop)
                )
            )
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val strokeThin = Stroke(width = 1.2.dp.toPx())
            // Subtle Haramain octagonal star (Rub el Hizb) architectural motif in top corner
            val topSize = size.minDimension * 0.42f
            val topCenter = Offset(x = size.width * 0.14f, y = size.height * 0.11f)
            drawOctagonalStar(
                center = topCenter,
                squareSide = topSize,
                color = primaryLine,
                stroke = strokeThin
            )

            // Balanced complementary motif near lower opposite corner
            val bottomSize = size.minDimension * 0.52f
            val bottomCenter = Offset(x = size.width * 0.88f, y = size.height * 0.84f)
            drawOctagonalStar(
                center = bottomCenter,
                squareSide = bottomSize,
                color = goldLine,
                stroke = strokeThin
            )
        }
        content()
    }
}

private fun androidx.compose.ui.graphics.drawscope.DrawScope.drawOctagonalStar(
    center: Offset,
    squareSide: Float,
    color: Color,
    stroke: Stroke
) {
    val topLeft = Offset(center.x - squareSide / 2f, center.y - squareSide / 2f)
    val rectSize = Size(squareSide, squareSide)
    drawRect(color = color, topLeft = topLeft, size = rectSize, style = stroke)
    rotate(degrees = 45f, pivot = center) {
        drawRect(color = color, topLeft = topLeft, size = rectSize, style = stroke)
    }
    drawCircle(color = color, radius = squareSide * 0.34f, center = center, style = stroke)
}

@Composable
fun ReportExportIconButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    testTagName: String = "export_report_button"
) {
    Surface(
        shape = RoundedCornerShape(10.dp),
        color = QafilahTheme.extraColors.sacredGoldContainer,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
        modifier = modifier
    ) {
        IconButton(
            onClick = onClick,
            modifier = Modifier
                .size(48.dp)
                .testTag(testTagName)
        ) {
            Icon(
                imageVector = Icons.Default.PictureAsPdf,
                contentDescription = "تقارير PDF والطباعة",
                tint = QafilahTheme.extraColors.sacredGold,
                modifier = Modifier.size(18.dp)
            )
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ReportBuilderDialog(
    workspace: SupervisorWorkspace,
    initialType: ReportType,
    initialPilgrimId: String? = null,
    initialGroupId: String? = null,
    initialFilteredPilgrimIds: List<String>? = null,
    initialFilterSummary: String? = null,
    onDismiss: () -> Unit,
    onMessage: (String) -> Unit
) {
    val context = LocalContext.current
    var selectedType by remember(initialType) { mutableStateOf(initialType) }
    var selectedPilgrimId by remember(initialPilgrimId) {
        mutableStateOf(initialPilgrimId ?: workspace.pilgrims.firstOrNull()?.id.orEmpty())
    }
    var selectedGroupId by remember(initialGroupId) {
        mutableStateOf(initialGroupId ?: workspace.groups.firstOrNull()?.id.orEmpty())
    }
    val hasFilteredSubset = !initialFilteredPilgrimIds.isNullOrEmpty() &&
        initialFilteredPilgrimIds.size < workspace.pilgrims.size
    var useFilteredSubset by remember(initialFilteredPilgrimIds) {
        mutableStateOf(!initialFilteredPilgrimIds.isNullOrEmpty())
    }

    val activePilgrimIds = if (selectedType == ReportType.PILGRIMS_LIST && useFilteredSubset) {
        initialFilteredPilgrimIds
    } else {
        null
    }
    val activeFilterSummary = if (selectedType == ReportType.PILGRIMS_LIST && useFilteredSubset) {
        initialFilterSummary
    } else if (selectedType == ReportType.PILGRIMS_LIST) {
        "جميع حجاج القافلة"
    } else {
        null
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(Icons.Default.PictureAsPdf, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                Text("استخراج تقرير PDF للمسؤولين", style = MaterialTheme.typography.titleLarge)
            }
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text(
                    "اختر نوع التقرير المطلوب طباعته أو مشاركته بصيغة PDF:",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    ReportType.entries.forEach { rt ->
                        val isSelected = selectedType == rt
                        Surface(
                            onClick = { selectedType = rt },
                            shape = RoundedCornerShape(12.dp),
                            color = if (isSelected) MaterialTheme.colorScheme.primaryContainer else QafilahTheme.extraColors.beigePanel,
                            border = BorderStroke(
                                width = if (isSelected) 1.5.dp else 1.dp,
                                color = if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline
                            )
                        ) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 12.dp, vertical = 10.dp)
                            ) {
                                Text(
                                    text = rt.arabicLabel,
                                    style = MaterialTheme.typography.titleSmall,
                                    color = if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface
                                )
                                Text(
                                    text = rt.subtitle,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                }

                if (selectedType == ReportType.PILGRIMS_LIST && workspace.pilgrims.isNotEmpty()) {
                    Text("نطاق قائمة الحجاج:", style = MaterialTheme.typography.labelLarge)
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        if (!initialFilteredPilgrimIds.isNullOrEmpty()) {
                            FilterChip(
                                selected = useFilteredSubset,
                                onClick = { useFilteredSubset = true },
                                label = {
                                    Text(
                                        if (hasFilteredSubset) {
                                            "القائمة المصفّاة (${QafilahTime.toArabicDigits(initialFilteredPilgrimIds.size)})"
                                        } else {
                                            "القائمة بالترتيب الحالي (${QafilahTime.toArabicDigits(initialFilteredPilgrimIds.size)})"
                                        }
                                    )
                                }
                            )
                        }
                        FilterChip(
                            selected = !useFilteredSubset,
                            onClick = { useFilteredSubset = false },
                            label = {
                                Text("جميع الحجاج (${QafilahTime.toArabicDigits(workspace.pilgrims.size)})")
                            }
                        )
                    }
                }

                if (selectedType == ReportType.PILGRIM && workspace.pilgrims.isNotEmpty()) {
                    Text("اختر الحاج:", style = MaterialTheme.typography.labelLarge)
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        workspace.pilgrims.forEach { p ->
                            FilterChip(
                                selected = selectedPilgrimId == p.id,
                                onClick = { selectedPilgrimId = p.id },
                                label = { Text(p.fullName) }
                            )
                        }
                    }
                }

                if (selectedType == ReportType.GROUP && workspace.groups.isNotEmpty()) {
                    Text("اختر المجموعة:", style = MaterialTheme.typography.labelLarge)
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        workspace.groups.forEach { g ->
                            FilterChip(
                                selected = selectedGroupId == g.id,
                                onClick = { selectedGroupId = g.id },
                                label = { Text(g.name) }
                            )
                        }
                    }
                }
            }
        },
        confirmButton = {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedButton(
                    onClick = {
                        runCatching {
                            PdfReportEngine.printReport(
                                context = context,
                                workspace = workspace,
                                reportType = selectedType,
                                pilgrimId = selectedPilgrimId.ifBlank { null },
                                groupId = selectedGroupId.ifBlank { null },
                                filteredPilgrimIds = activePilgrimIds,
                                filterSummary = activeFilterSummary
                            )
                        }.onFailure {
                            onMessage(it.localizedMessage ?: "تعذر فتح نافذة الطباعة.")
                        }
                        onDismiss()
                    },
                    modifier = Modifier
                        .height(48.dp)
                        .testTag("report_print_button")
                ) {
                    Icon(Icons.Default.Print, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("طباعة")
                }
                Button(
                    onClick = {
                        runCatching {
                            PdfReportEngine.shareReportPdf(
                                context = context,
                                workspace = workspace,
                                reportType = selectedType,
                                pilgrimId = selectedPilgrimId.ifBlank { null },
                                groupId = selectedGroupId.ifBlank { null },
                                filteredPilgrimIds = activePilgrimIds,
                                filterSummary = activeFilterSummary
                            )
                        }.onFailure {
                            onMessage(it.localizedMessage ?: "تعذر إنشاء أو مشاركة التقرير.")
                        }
                        onDismiss()
                    },
                    modifier = Modifier
                        .height(48.dp)
                        .testTag("report_share_pdf_button")
                ) {
                    Icon(Icons.Default.Share, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("مشاركة PDF")
                }
            }
        },
        dismissButton = {
            TextButton(
                onClick = onDismiss,
                modifier = Modifier.height(48.dp)
            ) { Text("إغلاق") }
        }
    )
}

@Composable
fun QafilahCard(
    modifier: Modifier = Modifier,
    containerColor: Color = MaterialTheme.colorScheme.surface,
    borderColor: Color = MaterialTheme.colorScheme.outline,
    onClick: (() -> Unit)? = null,
    content: @Composable ColumnScope.() -> Unit
) {
    val shape = MaterialTheme.shapes.medium
    val border = BorderStroke(1.dp, borderColor)
    val colors = CardDefaults.cardColors(containerColor = containerColor)
    val elevation = CardDefaults.cardElevation(defaultElevation = 1.dp)
    if (onClick != null) {
        Card(
            onClick = onClick,
            modifier = modifier.fillMaxWidth(),
            shape = shape,
            border = border,
            colors = colors,
            elevation = elevation
        ) {
            Column(modifier = Modifier.padding(14.dp), content = content)
        }
    } else {
        Card(
            modifier = modifier.fillMaxWidth(),
            shape = shape,
            border = border,
            colors = colors,
            elevation = elevation
        ) {
            Column(modifier = Modifier.padding(14.dp), content = content)
        }
    }
}

@Composable
fun StatusBadge(
    label: String,
    containerColor: Color = MaterialTheme.colorScheme.surfaceVariant,
    contentColor: Color = MaterialTheme.colorScheme.onSurfaceVariant,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(999.dp),
        color = containerColor
    ) {
        Text(
            text = label,
            color = contentColor,
            style = MaterialTheme.typography.labelMedium,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.padding(horizontal = 9.dp, vertical = 3.dp)
        )
    }
}

@Composable
fun StatMetricTile(
    value: String,
    label: String,
    icon: ImageVector,
    tint: Color = MaterialTheme.colorScheme.primary,
    tintBg: Color = MaterialTheme.colorScheme.primaryContainer,
    onClick: (() -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    QafilahCard(
        modifier = modifier,
        containerColor = MaterialTheme.colorScheme.surface,
        onClick = onClick
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Surface(
                shape = RoundedCornerShape(9.dp),
                color = tintBg
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = label,
                    tint = tint,
                    modifier = Modifier
                        .padding(7.dp)
                        .size(17.dp)
                )
            }
            Text(
                text = value,
                style = MaterialTheme.typography.headlineMedium,
                color = MaterialTheme.colorScheme.onSurface,
                fontWeight = FontWeight.Bold
            )
        }
        Spacer(Modifier.height(8.dp))
        Text(
            text = label,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
fun SectionHeaderRow(
    title: String,
    trailing: (@Composable () -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = title,
            style = MaterialTheme.typography.titleLarge,
            color = MaterialTheme.colorScheme.onBackground
        )
        if (trailing != null) trailing()
    }
}

@Composable
fun SubScreenTopBar(
    title: String,
    subtitle: String? = null,
    onBack: () -> Unit,
    actions: (@Composable () -> Unit)? = null
) {
    Surface(
        color = MaterialTheme.colorScheme.surface,
        tonalElevation = 0.dp,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 8.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(
                onClick = onBack,
                modifier = Modifier
                    .size(48.dp)
                    .testTag("back_button")
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                    contentDescription = "رجوع",
                    tint = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.size(20.dp)
                )
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleLarge,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                if (!subtitle.isNullOrBlank()) {
                    Text(
                        text = subtitle,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
            if (actions != null) actions()
        }
    }
}

@Composable
fun DoseSlotCard(
    slot: DoseSlotItem,
    showPilgrimName: Boolean,
    onConfirm: () -> Unit,
    onUndo: () -> Unit,
    onCallPilgrim: (() -> Unit)? = null,
    onOpenPilgrim: (() -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    val isMissed = slot.state == DoseSlotState.MISSED
    val isDue = slot.state == DoseSlotState.DUE
    val isTaken = slot.state == DoseSlotState.TAKEN

    val cardBg = when (slot.state) {
        DoseSlotState.MISSED -> MaterialTheme.colorScheme.errorContainer
        DoseSlotState.DUE -> QafilahTheme.extraColors.warningContainer
        DoseSlotState.TAKEN -> QafilahTheme.extraColors.successContainer.copy(alpha = 0.7f)
        DoseSlotState.UPCOMING -> MaterialTheme.colorScheme.surface
    }
    val badgeLabel = when (slot.state) {
        DoseSlotState.MISSED -> "متأخرة (${QafilahTime.formatRelativeMinutes(slot.minutesDelta)})"
        DoseSlotState.DUE -> "مستحقة الآن"
        DoseSlotState.TAKEN -> "تم التأكيد"
        DoseSlotState.UPCOMING -> QafilahTime.formatRelativeMinutes(slot.minutesDelta)
    }
    val badgeBg = when (slot.state) {
        DoseSlotState.MISSED -> MaterialTheme.colorScheme.error
        DoseSlotState.DUE -> MaterialTheme.colorScheme.secondary
        DoseSlotState.TAKEN -> MaterialTheme.colorScheme.primary
        DoseSlotState.UPCOMING -> MaterialTheme.colorScheme.surfaceVariant
    }
    val badgeFg = when (slot.state) {
        DoseSlotState.UPCOMING -> MaterialTheme.colorScheme.onSurfaceVariant
        else -> Color.White
    }

    QafilahCard(
        modifier = modifier,
        containerColor = cardBg,
        borderColor = if (isMissed) MaterialTheme.colorScheme.error.copy(alpha = 0.4f) else MaterialTheme.colorScheme.outline,
        onClick = onOpenPilgrim
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                if (showPilgrimName && slot.pilgrimName.isNotBlank()) {
                    Text(
                        text = slot.pilgrimName,
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }
                Text(
                    text = "${slot.medName} ${if (slot.dose.isNotBlank()) "— ${slot.dose}" else ""}",
                    style = if (showPilgrimName) MaterialTheme.typography.bodyMedium else MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface
                )
                val timeArabic = QafilahTime.formatArabic12h(slot.timeLabel)
                val roomText = if (showPilgrimName && slot.roomNo.isNotBlank()) " • غرفة ${slot.roomNo}" else ""
                Text(
                    text = "الموعد: $timeArabic$roomText",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                if (slot.notes.isNotBlank()) {
                    Text(
                        text = slot.notes,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
            Spacer(Modifier.width(8.dp))
            StatusBadge(label = badgeLabel, containerColor = badgeBg, contentColor = badgeFg)
        }
        Spacer(Modifier.height(10.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            if (!isTaken) {
                Button(
                    onClick = onConfirm,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = if (isMissed) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary
                    ),
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                        .testTag("confirm_dose_${slot.pilgrimId}_${slot.medicationId}_${slot.timeLabel}")
                ) {
                    Icon(Icons.Default.CheckCircle, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(6.dp))
                    Text(if (isDue || isMissed) "أخذت العلاج الآن" else "تأكيد مسبق")
                }
            } else {
                OutlinedButton(
                    onClick = onUndo,
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                        .testTag("undo_dose_${slot.pilgrimId}_${slot.medicationId}_${slot.timeLabel}")
                ) {
                    Icon(Icons.Default.Refresh, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("تراجع عن التأكيد")
                }
            }
            if (onCallPilgrim != null && slot.pilgrimPhone.isNotBlank()) {
                OutlinedButton(
                    onClick = onCallPilgrim,
                    modifier = Modifier.height(48.dp)
                ) {
                    Icon(Icons.Default.Call, contentDescription = "اتصال", modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("اتصال")
                }
            }
        }
    }
}

@Composable
fun QrPlateDialog(
    title: String,
    subtitle: String,
    payload: String,
    onDismiss: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Icon(Icons.Default.QrCode2, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                Text(title, style = MaterialTheme.typography.titleLarge)
            }
        },
        text = {
            Column(
                modifier = Modifier.fillMaxWidth(),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text(subtitle, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                QrCodeCanvas(
                    payload = payload,
                    modifier = Modifier.size(220.dp)
                )
                Text(
                    text = payload,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) {
                Text("إغلاق")
            }
        }
    )
}

@Composable
fun ConfirmDangerDialog(
    title: String,
    message: String,
    confirmText: String = "تأكيد الحذف",
    onConfirm: () -> Unit,
    onDismiss: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title, style = MaterialTheme.typography.titleLarge) },
        text = { Text(message, style = MaterialTheme.typography.bodyMedium) },
        confirmButton = {
            Button(
                onClick = onConfirm,
                colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error)
            ) {
                Text(confirmText)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("إلغاء")
            }
        }
    )
}

@Composable
fun VerificationCodeBoxesRow(
    code: String,
    modifier: Modifier = Modifier,
    highlightFilled: Boolean = true
) {
    val digits = code.filter { it.isDigit() }.take(6)
    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
        Row(
            modifier = modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(6.dp, Alignment.CenterHorizontally),
            verticalAlignment = Alignment.CenterVertically
        ) {
            for (index in 0 until 6) {
                if (index == 3) {
                    Spacer(Modifier.width(4.dp))
                }
                val char = digits.getOrNull(index)
                val isFilled = char != null
                val isNext = index == digits.length
                Surface(
                    modifier = Modifier.size(width = 44.dp, height = 54.dp),
                    shape = RoundedCornerShape(12.dp),
                    color = when {
                        isFilled && highlightFilled -> MaterialTheme.colorScheme.primaryContainer
                        isFilled -> QafilahTheme.extraColors.beigePanel
                        else -> MaterialTheme.colorScheme.surface
                    },
                    border = BorderStroke(
                        width = if (isNext || isFilled) 1.5.dp else 1.dp,
                        color = when {
                            isNext -> MaterialTheme.colorScheme.primary
                            isFilled -> MaterialTheme.colorScheme.primary.copy(alpha = 0.6f)
                            else -> MaterialTheme.colorScheme.outline
                        }
                    )
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Text(
                            text = char?.toString() ?: "•",
                            style = MaterialTheme.typography.headlineSmall,
                            fontWeight = FontWeight.Bold,
                            color = if (isFilled) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.45f),
                            textAlign = TextAlign.Center
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun VerificationCodeOtpInput(
    code: String,
    onCodeChange: (String) -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    testTagName: String = "join_code_input"
) {
    val cleanCode = code.filter { it.isDigit() }.take(6)
    val focusRequester = remember { FocusRequester() }
    BasicTextField(
        value = cleanCode,
        onValueChange = { raw ->
            onCodeChange(raw.filter { it.isDigit() }.take(6))
        },
        enabled = enabled,
        singleLine = true,
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
        modifier = modifier
            .fillMaxWidth()
            .focusRequester(focusRequester)
            .clickable(enabled = enabled) {
                runCatching { focusRequester.requestFocus() }
            }
            .testTag(testTagName),
        decorationBox = { innerTextField ->
            Column(
                modifier = Modifier.fillMaxWidth(),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Box(modifier = Modifier.size(1.dp).alpha(0f)) {
                    innerTextField()
                }
                VerificationCodeBoxesRow(code = cleanCode)
                Text(
                    text = if (cleanCode.length == 6) {
                        "تم اكتمال رمز التحقق من ٦ أرقام"
                    } else {
                        "اضغط هنا لإدخال الأرقام الستة (${cleanCode.length}/6)"
                    },
                    style = MaterialTheme.typography.labelMedium,
                    color = if (cleanCode.length == 6) {
                        MaterialTheme.colorScheme.primary
                    } else {
                        MaterialTheme.colorScheme.onSurfaceVariant
                    }
                )
            }
        }
    )
}

