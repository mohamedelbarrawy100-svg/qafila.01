package com.example.ui.screens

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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AutoFixHigh
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Save
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.core.FieldVoiceMicButton
import com.example.core.appendSpokenText
import com.example.model.MovementKind
import com.example.model.QafilahTime
import com.example.model.SupervisorWorkspace
import com.example.ui.components.QafilahCard
import com.example.ui.components.ReportExportIconButton
import com.example.ui.components.SectionHeaderRow
import com.example.ui.components.StatusBadge

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun TripScreen(
    workspace: SupervisorWorkspace,
    isBusy: Boolean,
    onSaveCampaign: (
        title: String,
        startDate: String,
        days: Long,
        hotelName: String,
        supervisorName: String,
        supervisorPhone: String,
        notes: String,
        arafahDate: String
    ) -> Unit,
    onGeneratePlan: (arafahDate: String, hotelName: String) -> Unit,
    onAddMovement: (title: String, kind: String, day: String, timeLabel: String, place: String, groupId: String, notes: String) -> Unit,
    onDeleteMovement: (moveId: String) -> Unit,
    onExportTripReport: () -> Unit = {},
    onVoiceError: (String) -> Unit = {}
) {
    val camp = workspace.campaign
    var title by remember(camp.id, camp.title) { mutableStateOf(camp.title) }
    var startDate by remember(camp.id, camp.startDate) { mutableStateOf(camp.startDate.ifBlank { QafilahTime.todayRiyadh() }) }
    var days by remember(camp.id, camp.days) { mutableStateOf(if (camp.days == 32L) 32L else 30L) }
    var hotelName by remember(camp.id, camp.hotelName) { mutableStateOf(camp.hotelName) }
    var supName by remember(camp.id, camp.supervisorName) { mutableStateOf(camp.supervisorName) }
    var supPhone by remember(camp.id, camp.supervisorPhone) { mutableStateOf(camp.supervisorPhone) }
    var notes by remember(camp.id, camp.notes) { mutableStateOf(camp.notes) }
    var arafahDate by remember(camp.id, camp.arafahDate) {
        mutableStateOf(camp.arafahDate.ifBlank { QafilahTime.addDays(QafilahTime.todayRiyadh(), 7) })
    }
    var showAddMove by remember { mutableStateOf(false) }

    val groupMap = remember(workspace.groups) { workspace.groups.associateBy { it.id } }

    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
        LazyColumn(
            modifier = Modifier
                .widthIn(max = 840.dp)
                .fillMaxSize(),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("الرحلة وخطة المناسك", style = MaterialTheme.typography.headlineMedium)
                    ReportExportIconButton(
                        onClick = onExportTripReport,
                        testTagName = "trip_report_button"
                    )
                }
            }

            // Campaign settings card
            item {
                QafilahCard {
                    Text("إعدادات القافلة", style = MaterialTheme.typography.titleMedium)
                    Spacer(Modifier.height(8.dp))
                    OutlinedTextField(
                        value = title,
                        onValueChange = { title = it },
                        label = { Text("اسم القافلة / الحملة") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Spacer(Modifier.height(8.dp))
                    OutlinedTextField(
                        value = hotelName,
                        onValueChange = { hotelName = it },
                        label = { Text("فندق الإقامة بمكة") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Spacer(Modifier.height(8.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        OutlinedTextField(
                            value = startDate,
                            onValueChange = { startDate = it },
                            label = { Text("بداية الرحلة (YYYY-MM-DD)") },
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                    }
                    Spacer(Modifier.height(8.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        FilterChip(
                            selected = days == 30L,
                            onClick = { days = 30L },
                            label = { Text("برنامج ٣٠ يوماً") }
                        )
                        FilterChip(
                            selected = days == 32L,
                            onClick = { days = 32L },
                            label = { Text("برنامج ٣٢ يوماً") }
                        )
                    }
                    Spacer(Modifier.height(8.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        OutlinedTextField(
                            value = supName,
                            onValueChange = { supName = it },
                            label = { Text("اسم المشرف") },
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                        OutlinedTextField(
                            value = supPhone,
                            onValueChange = { supPhone = it },
                            label = { Text("هاتف المشرف") },
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                    }
                    Spacer(Modifier.height(8.dp))
                    OutlinedTextField(
                        value = notes,
                        onValueChange = { notes = it },
                        label = { Text("ملاحظات عامة للبعثة") },
                        trailingIcon = {
                            FieldVoiceMicButton(
                                onAppendText = { spoken -> notes = appendSpokenText(notes, spoken) },
                                onError = onVoiceError,
                                testTagName = "trip_notes_voice_button"
                            )
                        },
                        modifier = Modifier.fillMaxWidth()
                    )
                    Spacer(Modifier.height(10.dp))
                    Button(
                        onClick = {
                            onSaveCampaign(title, startDate, days, hotelName, supName, supPhone, notes, arafahDate)
                        },
                        enabled = !isBusy,
                        modifier = Modifier.fillMaxWidth().height(48.dp)
                    ) {
                        Icon(Icons.Default.Save, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("حفظ إعدادات الحملة")
                    }
                }
            }

            // Tamattu' Ritual Generator Card
            item {
                QafilahCard(containerColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f)) {
                    Text("توليد جدول مناسك حج التمتع", style = MaterialTheme.typography.titleMedium)
                    Text(
                        "أدخل تاريخ وقفة عرفة ليتم توليد جدول التروية وعرفة ومزدلفة والجمرات والإفاضة والوداع تلقائياً.",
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
                        onClick = { onGeneratePlan(arafahDate, hotelName) },
                        enabled = arafahDate.trim().length == 10 && !isBusy,
                        modifier = Modifier.fillMaxWidth().height(48.dp).testTag("generate_plan_button")
                    ) {
                        Icon(Icons.Default.AutoFixHigh, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("توليد / تحديث مناسك التمتع")
                    }
                }
            }

            // Movements Timeline Header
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
                            "لا توجد تحركات بعد. أضف تحركاً يدوياً أو اضغط «توليد مناسك التمتع».",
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

    if (showAddMove) {
        var mvTitle by remember { mutableStateOf("") }
        var mvKind by remember { mutableStateOf("gathering") }
        var mvDay by remember { mutableStateOf(QafilahTime.todayRiyadh()) }
        var mvTime by remember { mutableStateOf("09:00") }
        var mvPlace by remember { mutableStateOf(hotelName) }
        var mvGroupId by remember { mutableStateOf("") }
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
                        onAddMovement(mvTitle, mvKind, mvDay, mvTime, mvPlace, mvGroupId, mvNotes)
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
