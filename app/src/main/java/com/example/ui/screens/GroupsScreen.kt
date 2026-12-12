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
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Groups
import androidx.compose.material.icons.filled.PictureAsPdf
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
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
import com.example.model.Group
import com.example.model.QafilahTime
import com.example.model.SupervisorWorkspace
import com.example.ui.components.ConfirmDangerDialog
import com.example.ui.components.QafilahCard
import com.example.ui.components.SectionHeaderRow
import com.example.ui.components.StatusBadge
import com.example.ui.theme.QafilahTheme

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun GroupsScreen(
    workspace: SupervisorWorkspace,
    onAddGroup: (name: String, meetingPoint: String, currentCount: Int) -> Unit,
    onUpdateGroup: (groupId: String, name: String, umrahDate: String, umrahTime: String, meetingPoint: String, notes: String) -> Unit,
    onDeleteGroup: (groupId: String) -> Unit,
    onOpenPilgrimDetail: (String) -> Unit,
    onExportGroupReport: (groupId: String) -> Unit = {},
    onVoiceError: (String) -> Unit = {}
) {
    var showAddDialog by remember { mutableStateOf(false) }
    var editingGroup by remember { mutableStateOf<Group?>(null) }
    var deletingGroup by remember { mutableStateOf<Group?>(null) }

    val unassigned = remember(workspace.pilgrims) {
        workspace.pilgrims.filter { it.groupId.isBlank() }
    }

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
                    Text(
                        "المجموعات والعمرة (${QafilahTime.toArabicDigits(workspace.groups.size)} / ٨)",
                        style = MaterialTheme.typography.headlineMedium
                    )
                    OutlinedButton(
                        onClick = { showAddDialog = true },
                        enabled = workspace.groups.size < 8,
                        modifier = Modifier.testTag("add_group_button")
                    ) {
                        Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("مجموعة")
                    }
                }
            }

            items(workspace.groups, key = { it.id }) { group ->
                val members = workspace.pilgrims.filter { it.groupId == group.id }
                QafilahCard {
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
                            Icon(Icons.Default.Groups, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                            Column {
                                Text(group.name, style = MaterialTheme.typography.titleLarge)
                                Text(
                                    "${QafilahTime.toArabicDigits(members.size)} حاج • التجمع: ${group.meetingPoint.ifBlank { "لوبي الفندق" }}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                        Row {
                            IconButton(
                                onClick = { onExportGroupReport(group.id) },
                                modifier = Modifier
                                    .size(48.dp)
                                    .testTag("export_group_pdf_${group.id}")
                            ) {
                                Icon(
                                    Icons.Default.PictureAsPdf,
                                    contentDescription = "تصدير تقرير المجموعة PDF",
                                    tint = MaterialTheme.colorScheme.primary
                                )
                            }
                            IconButton(
                                onClick = { editingGroup = group },
                                modifier = Modifier.size(48.dp)
                            ) {
                                Icon(Icons.Default.Edit, contentDescription = "تعديل المجموعة")
                            }
                            IconButton(
                                onClick = { deletingGroup = group },
                                modifier = Modifier.size(48.dp)
                            ) {
                                Icon(Icons.Default.Delete, contentDescription = "حذف المجموعة", tint = MaterialTheme.colorScheme.error)
                            }
                        }
                    }

                    Spacer(Modifier.height(8.dp))
                    if (group.umrahDate.isNotBlank()) {
                        StatusBadge(
                            label = "العمرة: ${QafilahTime.formatArabicDate(group.umrahDate)} ${
                                if (group.umrahTime.isNotBlank()) "— ${QafilahTime.formatArabic12h(group.umrahTime)}" else ""
                            }",
                            containerColor = MaterialTheme.colorScheme.primaryContainer,
                            contentColor = MaterialTheme.colorScheme.primary
                        )
                    } else {
                        StatusBadge(
                            label = "لم يُحدد موعد العمرة بعد",
                            containerColor = QafilahTheme.extraColors.warningContainer,
                            contentColor = QafilahTheme.extraColors.onWarning
                        )
                    }
                    if (group.notes.isNotBlank()) {
                        Spacer(Modifier.height(6.dp))
                        Text(group.notes, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }

                    if (members.isNotEmpty()) {
                        Spacer(Modifier.height(10.dp))
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            members.forEach { p ->
                                AssistChip(
                                    onClick = { onOpenPilgrimDetail(p.id) },
                                    label = { Text(p.fullName, style = MaterialTheme.typography.labelMedium) }
                                )
                            }
                        }
                    }
                }
            }

            if (unassigned.isNotEmpty()) {
                item {
                    SectionHeaderRow(title = "حجاج بدون مجموعة (${QafilahTime.toArabicDigits(unassigned.size)})")
                }
                item {
                    QafilahCard {
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            unassigned.forEach { p ->
                                AssistChip(
                                    onClick = { onOpenPilgrimDetail(p.id) },
                                    label = { Text(p.fullName) }
                                )
                            }
                        }
                    }
                }
            }

            item { Spacer(Modifier.height(72.dp)) }
        }
    }

    if (showAddDialog) {
        var name by remember { mutableStateOf("") }
        var meeting by remember { mutableStateOf("لوبي الفندق") }
        AlertDialog(
            onDismissRequest = { showAddDialog = false },
            title = { Text("إضافة مجموعة جديدة") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedTextField(
                        value = name,
                        onValueChange = { name = it },
                        label = { Text("اسم المجموعة") },
                        trailingIcon = {
                            FieldVoiceMicButton(
                                onAppendText = { spoken -> name = appendSpokenText(name, spoken) },
                                onError = onVoiceError
                            )
                        },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = meeting,
                        onValueChange = { meeting = it },
                        label = { Text("نقطة التجمع") },
                        trailingIcon = {
                            FieldVoiceMicButton(
                                onAppendText = { spoken -> meeting = appendSpokenText(meeting, spoken) },
                                onError = onVoiceError
                            )
                        },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        showAddDialog = false
                        onAddGroup(name, meeting, workspace.groups.size)
                    },
                    enabled = name.isNotBlank()
                ) {
                    Text("إضافة")
                }
            },
            dismissButton = {
                TextButton(onClick = { showAddDialog = false }) { Text("إلغاء") }
            }
        )
    }

    editingGroup?.let { grp ->
        var name by remember(grp.id) { mutableStateOf(grp.name) }
        var umrahDate by remember(grp.id) { mutableStateOf(grp.umrahDate.ifBlank { QafilahTime.todayRiyadh() }) }
        var umrahTime by remember(grp.id) { mutableStateOf(grp.umrahTime.ifBlank { "08:30" }) }
        var meetingPoint by remember(grp.id) { mutableStateOf(grp.meetingPoint) }
        var notes by remember(grp.id) { mutableStateOf(grp.notes) }

        AlertDialog(
            onDismissRequest = { editingGroup = null },
            title = { Text("تعديل ${grp.name}") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = name,
                        onValueChange = { name = it },
                        label = { Text("اسم المجموعة") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = umrahDate,
                        onValueChange = { umrahDate = it },
                        label = { Text("تاريخ العمرة (YYYY-MM-DD)") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = umrahTime,
                        onValueChange = { umrahTime = it },
                        label = { Text("ساعة التجمع (HH:MM)") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = meetingPoint,
                        onValueChange = { meetingPoint = it },
                        label = { Text("نقطة التجمع") },
                        trailingIcon = {
                            FieldVoiceMicButton(
                                onAppendText = { spoken -> meetingPoint = appendSpokenText(meetingPoint, spoken) },
                                onError = onVoiceError
                            )
                        },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = notes,
                        onValueChange = { notes = it },
                        label = { Text("ملاحظات المجموعة") },
                        trailingIcon = {
                            FieldVoiceMicButton(
                                onAppendText = { spoken -> notes = appendSpokenText(notes, spoken) },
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
                        editingGroup = null
                        onUpdateGroup(grp.id, name, umrahDate, umrahTime, meetingPoint, notes)
                    },
                    enabled = name.isNotBlank()
                ) {
                    Text("حفظ")
                }
            },
            dismissButton = {
                TextButton(onClick = { editingGroup = null }) { Text("إلغاء") }
            }
        )
    }

    deletingGroup?.let { grp ->
        ConfirmDangerDialog(
            title = "حذف ${grp.name}",
            message = "سيتم حذف المجموعة وإرجاع أعضائها إلى قائمة «بدون مجموعة» دون حذف أي حاج.",
            onConfirm = {
                deletingGroup = null
                onDeleteGroup(grp.id)
            },
            onDismiss = { deletingGroup = null }
        )
    }
}
