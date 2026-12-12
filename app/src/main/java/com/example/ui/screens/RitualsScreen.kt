package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AutoFixHigh
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.EditNote
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.Mosque
import androidx.compose.material.icons.filled.RadioButtonUnchecked
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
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
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.core.FieldVoiceMicButton
import com.example.core.appendSpokenText
import com.example.model.MovementKind
import com.example.model.QafilahCopy
import com.example.model.QafilahTime
import com.example.model.ReportType
import com.example.model.RitualGuideStep
import com.example.model.SupervisorWorkspace
import com.example.ui.components.QafilahCard
import com.example.ui.components.ReportExportIconButton
import com.example.ui.components.SectionHeaderRow
import com.example.ui.components.StatusBadge
import com.example.ui.theme.QafilahTheme

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun RitualsScreen(
    workspace: SupervisorWorkspace,
    isBusy: Boolean,
    onToggleRitualStep: (stepKey: String, completed: Boolean, notes: String) -> Unit,
    onGeneratePlan: (arafahDate: String, hotelName: String) -> Unit,
    onAddMovement: (title: String, kind: String, day: String, timeLabel: String, place: String, groupId: String, notes: String) -> Unit,
    onDeleteMovement: (moveId: String) -> Unit,
    onOpenReport: (ReportType) -> Unit,
    onVoiceError: (String) -> Unit = {}
) {
    var selectedSection by rememberSaveable { mutableIntStateOf(0) } // 0 = دليل المناسك, 1 = التحركات والخطة
    var expandedKeys by remember { mutableStateOf(setOf("umrah_ihram", "arafah_wuquf")) }
    var noteEditingStep by remember { mutableStateOf<RitualGuideStep?>(null) }

    var arafahDate by remember(workspace.campaign.id, workspace.campaign.arafahDate) {
        mutableStateOf(workspace.campaign.arafahDate.ifBlank { QafilahTime.addDays(QafilahTime.todayRiyadh(), 7) })
    }
    var showAddMove by remember { mutableStateOf(false) }

    val progressMap = remember(workspace.ritualSteps) {
        workspace.ritualSteps.associateBy { it.stepKey }
    }
    val completedCount = remember(progressMap) {
        QafilahCopy.HAJJ_RITUALS_GUIDE.count { progressMap[it.key]?.completed == true }
    }
    val totalSteps = QafilahCopy.HAJJ_RITUALS_GUIDE.size
    val groupMap = remember(workspace.groups) { workspace.groups.associateBy { it.id } }

    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
        Column(
            modifier = Modifier
                .widthIn(max = 840.dp)
                .fillMaxSize()
        ) {
            // Header
            Surface(
                color = MaterialTheme.colorScheme.surface,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 12.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            modifier = Modifier.weight(1f)
                        ) {
                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = MaterialTheme.colorScheme.primaryContainer
                            ) {
                                Icon(
                                    Icons.Default.Mosque,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.padding(8.dp).size(22.dp)
                                )
                            }
                            Column {
                                Text("مناسك حج التمتع", style = MaterialTheme.typography.titleLarge)
                                Text(
                                    "أُنجز ${QafilahTime.toArabicDigits(completedCount)} من ${QafilahTime.toArabicDigits(totalSteps)} مناسك",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.primary
                                )
                            }
                        }
                        ReportExportIconButton(
                            onClick = { onOpenReport(ReportType.RITUALS) },
                            testTagName = "rituals_report_button"
                        )
                    }

                    LinearProgressIndicator(
                        progress = { if (totalSteps == 0) 0f else completedCount.toFloat() / totalSteps.toFloat() },
                        modifier = Modifier.fillMaxWidth().height(6.dp),
                        color = MaterialTheme.colorScheme.primary,
                        trackColor = QafilahTheme.extraColors.beigePanel
                    )

                    val segColors = SegmentedButtonDefaults.colors(
                        activeContainerColor = MaterialTheme.colorScheme.primary,
                        activeContentColor = MaterialTheme.colorScheme.onPrimary,
                        inactiveContainerColor = QafilahTheme.extraColors.beigePanel,
                        inactiveContentColor = MaterialTheme.colorScheme.onSurfaceVariant,
                        activeBorderColor = MaterialTheme.colorScheme.primary,
                        inactiveBorderColor = MaterialTheme.colorScheme.outline
                    )
                    SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                        SegmentedButton(
                            selected = selectedSection == 0,
                            onClick = { selectedSection = 0 },
                            shape = SegmentedButtonDefaults.itemShape(index = 0, count = 2),
                            colors = segColors,
                            modifier = Modifier.testTag("rituals_tab_guide")
                        ) {
                            Text("دليل المناسك (${QafilahTime.toArabicDigits(totalSteps)})")
                        }
                        SegmentedButton(
                            selected = selectedSection == 1,
                            onClick = { selectedSection = 1 },
                            shape = SegmentedButtonDefaults.itemShape(index = 1, count = 2),
                            colors = segColors,
                            modifier = Modifier.testTag("rituals_tab_movements")
                        ) {
                            Text("التحركات (${QafilahTime.toArabicDigits(workspace.movements.size)})")
                        }
                    }
                }
            }

            if (selectedSection == 0) {
                LazyColumn(
                    modifier = Modifier.weight(1f),
                    contentPadding = PaddingValues(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    items(QafilahCopy.HAJJ_RITUALS_GUIDE, key = { it.key }) { step ->
                        val prog = progressMap[step.key]
                        val isDone = prog?.completed == true
                        val isExpanded = step.key in expandedKeys

                        QafilahCard(
                            containerColor = if (isDone) {
                                QafilahTheme.extraColors.successContainer.copy(alpha = 0.55f)
                            } else {
                                MaterialTheme.colorScheme.surface
                            },
                            borderColor = if (isDone) {
                                MaterialTheme.colorScheme.primary.copy(alpha = 0.45f)
                            } else {
                                MaterialTheme.colorScheme.outline
                            },
                            onClick = {
                                expandedKeys = if (isExpanded) expandedKeys - step.key else expandedKeys + step.key
                            },
                            modifier = Modifier.testTag("ritual_card_${step.key}")
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                IconButton(
                                    onClick = {
                                        onToggleRitualStep(step.key, !isDone, prog?.notes.orEmpty())
                                    },
                                    modifier = Modifier
                                        .size(48.dp)
                                        .testTag("ritual_toggle_${step.key}")
                                ) {
                                    Icon(
                                        imageVector = if (isDone) Icons.Default.CheckCircle else Icons.Default.RadioButtonUnchecked,
                                        contentDescription = if (isDone) "تم إنجاز المنسك" else "تحديد كمكتمل",
                                        tint = if (isDone) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }

                                Column(modifier = Modifier.weight(1f)) {
                                    Row(
                                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        StatusBadge(
                                            label = step.ruling,
                                            containerColor = QafilahTheme.extraColors.beigePanel,
                                            contentColor = MaterialTheme.colorScheme.primary
                                        )
                                        Text(
                                            step.stageTitle,
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                    Spacer(Modifier.height(4.dp))
                                    Text(step.title, style = MaterialTheme.typography.titleMedium)
                                    Text(
                                        step.timing,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }

                                Icon(
                                    imageVector = if (isExpanded) Icons.Default.ExpandLess else Icons.Default.ExpandMore,
                                    contentDescription = if (isExpanded) "طي التفاصيل" else "عرض التفاصيل",
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }

                            if (!prog?.notes.isNullOrBlank()) {
                                Spacer(Modifier.height(6.dp))
                                Surface(
                                    shape = RoundedCornerShape(10.dp),
                                    color = QafilahTheme.extraColors.beigePanel
                                ) {
                                    Text(
                                        text = "ملاحظة المشرف: ${prog?.notes}",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurface,
                                        modifier = Modifier.fillMaxWidth().padding(10.dp)
                                    )
                                }
                            }

                            if (isExpanded) {
                                Spacer(Modifier.height(10.dp))
                                Text(step.description, style = MaterialTheme.typography.bodyMedium)
                                Spacer(Modifier.height(8.dp))
                                Surface(
                                    shape = RoundedCornerShape(12.dp),
                                    color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.65f)
                                ) {
                                    Column(modifier = Modifier.fillMaxWidth().padding(10.dp)) {
                                        Text(
                                            "الدعاء والتلبية",
                                            style = MaterialTheme.typography.labelMedium,
                                            color = MaterialTheme.colorScheme.primary
                                        )
                                        Spacer(Modifier.height(2.dp))
                                        Text(step.dua, style = MaterialTheme.typography.bodyMedium)
                                    }
                                }
                                Spacer(Modifier.height(8.dp))
                                Surface(
                                    shape = RoundedCornerShape(12.dp),
                                    color = QafilahTheme.extraColors.beigePanel
                                ) {
                                    Column(modifier = Modifier.fillMaxWidth().padding(10.dp)) {
                                        Text(
                                            "توجيه ميداني للمشرف",
                                            style = MaterialTheme.typography.labelMedium,
                                            color = QafilahTheme.extraColors.onWarning
                                        )
                                        Spacer(Modifier.height(2.dp))
                                        Text(step.supervisorTip, style = MaterialTheme.typography.bodySmall)
                                    }
                                }
                                Spacer(Modifier.height(8.dp))
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    OutlinedButton(
                                        onClick = { noteEditingStep = step },
                                        modifier = Modifier.weight(1f).height(48.dp)
                                    ) {
                                        Icon(Icons.Default.EditNote, contentDescription = null, modifier = Modifier.size(18.dp))
                                        Spacer(Modifier.width(4.dp))
                                        Text("ملاحظة المشرف")
                                    }
                                    Button(
                                        onClick = { onToggleRitualStep(step.key, !isDone, prog?.notes.orEmpty()) },
                                        modifier = Modifier.weight(1f).height(48.dp)
                                    ) {
                                        Text(if (isDone) "تم الإنجاز ✓" else "اعتماد الإنجاز")
                                    }
                                }
                            }
                        }
                    }
                    item { Spacer(Modifier.height(16.dp)) }
                }
            } else {
                LazyColumn(
                    modifier = Modifier.weight(1f),
                    contentPadding = PaddingValues(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    item {
                        QafilahCard(containerColor = QafilahTheme.extraColors.beigePanel) {
                            Text("توليد جدول تحركات حج التمتع", style = MaterialTheme.typography.titleMedium)
                            Text(
                                "أدخل تاريخ وقفة عرفة لتوليد جدول التروية وعرفة ومزدلفة والجمرات والإفاضة والوداع.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Spacer(Modifier.height(8.dp))
                            OutlinedTextField(
                                value = arafahDate,
                                onValueChange = { arafahDate = it },
                                label = { Text("تاريخ يوم عرفة (YYYY-MM-DD)") },
                                singleLine = true,
                                modifier = Modifier.fillMaxWidth()
                            )
                            Spacer(Modifier.height(10.dp))
                            Button(
                                onClick = { onGeneratePlan(arafahDate, workspace.campaign.hotelName) },
                                enabled = arafahDate.trim().length == 10 && !isBusy,
                                modifier = Modifier.fillMaxWidth().height(48.dp).testTag("generate_plan_button")
                            ) {
                                Icon(Icons.Default.AutoFixHigh, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("توليد / تحديث خطة التمتع")
                            }
                        }
                    }

                    item {
                        SectionHeaderRow(
                            title = "جدول التحركات (${QafilahTime.toArabicDigits(workspace.movements.size)})",
                            trailing = {
                                OutlinedButton(
                                    onClick = { showAddMove = true },
                                    modifier = Modifier.testTag("add_movement_button")
                                ) {
                                    Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.width(4.dp))
                                    Text("تحرك")
                                }
                            }
                        )
                    }

                    if (workspace.movements.isEmpty()) {
                        item {
                            QafilahCard {
                                Text(
                                    "لا توجد تحركات مسجلة بعد. اضغط «تحرك» أو استخدم التوليد التلقائي.",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    } else {
                        items(workspace.movements, key = { it.id }) { mv ->
                            val grpName = if (mv.groupId.isBlank()) "كل القافلة" else (groupMap[mv.groupId]?.name ?: "مجموعة")
                            QafilahCard {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.Top
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                            StatusBadge(label = mv.kindEnum.arabicLabel)
                                            StatusBadge(label = grpName)
                                        }
                                        Spacer(Modifier.height(6.dp))
                                        Text(mv.title, style = MaterialTheme.typography.titleMedium)
                                        Text(
                                            "${QafilahTime.formatArabicDate(mv.day)} ${
                                                if (mv.timeLabel.isNotBlank()) "• ${QafilahTime.formatArabic12h(mv.timeLabel)}" else ""
                                            } • ${mv.place.ifBlank { "—" }}",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                        if (mv.notes.isNotBlank()) {
                                            Spacer(Modifier.height(4.dp))
                                            Text(mv.notes, style = MaterialTheme.typography.bodySmall)
                                        }
                                    }
                                    IconButton(
                                        onClick = { onDeleteMovement(mv.id) },
                                        modifier = Modifier.size(48.dp)
                                    ) {
                                        Icon(Icons.Default.Delete, contentDescription = "حذف التحرك", tint = MaterialTheme.colorScheme.error)
                                    }
                                }
                            }
                        }
                    }
                    item { Spacer(Modifier.height(72.dp)) }
                }
            }
        }
    }

    noteEditingStep?.let { step ->
        val current = progressMap[step.key]
        var noteText by remember(step.key) { mutableStateOf(current?.notes.orEmpty()) }
        AlertDialog(
            onDismissRequest = { noteEditingStep = null },
            title = { Text("ملاحظة المشرف — ${step.title}") },
            text = {
                OutlinedTextField(
                    value = noteText,
                    onValueChange = { noteText = it },
                    label = { Text("تفاصيل التنفيذ أو الملاحظات الميدانية") },
                    trailingIcon = {
                        FieldVoiceMicButton(
                            onAppendText = { spoken -> noteText = appendSpokenText(noteText, spoken) },
                            onError = onVoiceError,
                            testTagName = "ritual_note_voice_button"
                        )
                    },
                    minLines = 3,
                    modifier = Modifier.fillMaxWidth()
                )
            },
            confirmButton = {
                Button(onClick = {
                    noteEditingStep = null
                    onToggleRitualStep(step.key, current?.completed ?: false, noteText)
                }) {
                    Text("حفظ الملاحظة")
                }
            },
            dismissButton = {
                TextButton(onClick = { noteEditingStep = null }) { Text("إلغاء") }
            }
        )
    }

    if (showAddMove) {
        var mvTitle by remember { mutableStateOf("") }
        var mvKind by remember { mutableStateOf("gathering") }
        var mvDay by remember { mutableStateOf(QafilahTime.todayRiyadh()) }
        var mvTime by remember { mutableStateOf("09:00") }
        var mvPlace by remember { mutableStateOf(workspace.campaign.hotelName) }
        var mvNotes by remember { mutableStateOf("") }

        AlertDialog(
            onDismissRequest = { showAddMove = false },
            title = { Text("إضافة تحرك جديد") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = mvTitle,
                        onValueChange = { mvTitle = it },
                        label = { Text("عنوان التحرك *") },
                        trailingIcon = {
                            FieldVoiceMicButton(
                                onAppendText = { spoken -> mvTitle = appendSpokenText(mvTitle, spoken) },
                                onError = onVoiceError
                            )
                        },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        MovementKind.entries.take(6).forEach { k ->
                            FilterChip(
                                selected = mvKind == k.wireValue,
                                onClick = { mvKind = k.wireValue },
                                label = { Text(k.arabicLabel, style = MaterialTheme.typography.labelSmall) }
                            )
                        }
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(
                            value = mvDay,
                            onValueChange = { mvDay = it },
                            label = { Text("التاريخ") },
                            singleLine = true,
                            modifier = Modifier.weight(1.4f)
                        )
                        OutlinedTextField(
                            value = mvTime,
                            onValueChange = { mvTime = it },
                            label = { Text("الوقت") },
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                    }
                    OutlinedTextField(
                        value = mvPlace,
                        onValueChange = { mvPlace = it },
                        label = { Text("المكان") },
                        trailingIcon = {
                            FieldVoiceMicButton(
                                onAppendText = { spoken -> mvPlace = appendSpokenText(mvPlace, spoken) },
                                onError = onVoiceError
                            )
                        },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = mvNotes,
                        onValueChange = { mvNotes = it },
                        label = { Text("ملاحظات") },
                        trailingIcon = {
                            FieldVoiceMicButton(
                                onAppendText = { spoken -> mvNotes = appendSpokenText(mvNotes, spoken) },
                                onError = onVoiceError
                            )
                        },
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        showAddMove = false
                        onAddMovement(mvTitle, mvKind, mvDay, mvTime, mvPlace, "", mvNotes)
                    },
                    enabled = mvTitle.isNotBlank()
                ) {
                    Text("إضافة")
                }
            },
            dismissButton = {
                TextButton(onClick = { showAddMove = false }) { Text("إلغاء") }
            }
        )
    }
}
