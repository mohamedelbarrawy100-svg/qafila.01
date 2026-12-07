package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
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
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Call
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.LinkOff
import androidx.compose.material.icons.filled.PhoneAndroid
import androidx.compose.material.icons.filled.QrCode2
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Verified
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.model.HealthStatus
import com.example.model.Medication
import com.example.model.Pilgrim
import com.example.model.QafilahCopy
import com.example.model.QafilahTime
import com.example.model.SupervisorWorkspace
import com.example.ui.components.ConfirmDangerDialog
import com.example.ui.components.DoseSlotCard
import com.example.ui.components.QafilahCard
import com.example.ui.components.QrPlateDialog
import com.example.ui.components.SectionHeaderRow
import com.example.ui.components.StatusBadge
import com.example.ui.components.SubScreenTopBar
import com.example.ui.components.copyToClipboard
import com.example.ui.components.dialPhone
import com.example.ui.components.shareText
import com.example.ui.theme.QafilahTheme
import com.example.viewmodel.AiTaskState

@Composable
fun PilgrimDetailScreen(
    pilgrimId: String,
    workspace: SupervisorWorkspace,
    aiBriefState: AiTaskState,
    onBack: () -> Unit,
    onEditPilgrim: (String) -> Unit,
    onOpenPhonePreview: (String) -> Unit,
    onSummarizeWithAi: (Pilgrim) -> Unit,
    onRotateCode: (Pilgrim) -> Unit,
    onUnlinkDevice: (Pilgrim) -> Unit,
    onKeepDemo: (String) -> Unit,
    onDeletePilgrim: (Pilgrim) -> Unit,
    onSaveMedication: (existing: Medication?, pilgrimId: String, name: String, dose: String, times: List<String>, notes: String, active: Boolean) -> Unit,
    onDeleteMedication: (Medication) -> Unit,
    onConfirmDose: (pilgrimId: String, linkedUserId: String, medId: String, timeLabel: String) -> Unit,
    onUndoDose: (logId: String) -> Unit,
    onToast: (String) -> Unit
) {
    BackHandler(onBack = onBack)

    val context = LocalContext.current
    val pilgrim = workspace.pilgrims.firstOrNull { it.id == pilgrimId }
    if (pilgrim == null) {
        Column(modifier = Modifier.fillMaxSize()) {
            SubScreenTopBar(title = "ملف الحاج", onBack = onBack)
            Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Text("لم يتم العثور على ملف الحاج.", style = MaterialTheme.typography.bodyLarge)
            }
        }
        return
    }

    val group = workspace.groups.firstOrNull { it.id == pilgrim.groupId }
    val meds = remember(workspace.medications, pilgrimId) {
        workspace.medications.filter { it.pilgrimId == pilgrimId }
    }
    val today = QafilahTime.todayRiyadh()
    val todayLogs = remember(workspace.doseLogs, pilgrimId, today) {
        workspace.doseLogs.filter { it.pilgrimId == pilgrimId && it.day == today }
    }
    val slots = remember(meds, todayLogs, today) {
        QafilahCopy.buildPilgrimDoseSlots(
            pilgrimId = pilgrimId,
            meds = meds.filter { it.active }.map {
                com.example.model.InboxMed(it.id, it.name, it.dose, it.times, it.notes)
            },
            todayLogs = todayLogs,
            today = today
        )
    }

    var showQr by remember { mutableStateOf(false) }
    var showDeleteConfirm by remember { mutableStateOf(false) }
    var editingMed by remember { mutableStateOf<Medication?>(null) }
    var showMedEditor by remember { mutableStateOf(false) }

    Column(modifier = Modifier.fillMaxSize()) {
        SubScreenTopBar(
            title = pilgrim.fullName,
            subtitle = "${pilgrim.refCode} • ${group?.name ?: "بدون مجموعة"}",
            onBack = onBack,
            actions = {
                IconButton(
                    onClick = { onOpenPhonePreview(pilgrim.id) },
                    modifier = Modifier.size(48.dp)
                ) {
                    Icon(Icons.Default.PhoneAndroid, contentDescription = "معاينة شاشة الحاج")
                }
                IconButton(
                    onClick = { onEditPilgrim(pilgrim.id) },
                    modifier = Modifier
                        .size(48.dp)
                        .testTag("edit_pilgrim_button")
                ) {
                    Icon(Icons.Default.Edit, contentDescription = "تعديل البيانات")
                }
            }
        )

        Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
            LazyColumn(
                modifier = Modifier
                    .widthIn(max = 840.dp)
                    .fillMaxSize(),
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                // Quick Actions Card
                item {
                    QafilahCard {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Button(
                                onClick = { onOpenPhonePreview(pilgrim.id) },
                                modifier = Modifier
                                    .weight(1f)
                                    .height(48.dp)
                                    .testTag("preview_pilgrim_phone_button")
                            ) {
                                Icon(Icons.Default.PhoneAndroid, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("شاشة الحاج")
                            }
                            OutlinedButton(
                                onClick = { showQr = true },
                                modifier = Modifier.height(48.dp)
                            ) {
                                Icon(Icons.Default.QrCode2, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("QR")
                            }
                        }
                        if (pilgrim.demo) {
                            Spacer(Modifier.height(10.dp))
                            OutlinedButton(
                                onClick = { onKeepDemo(pilgrim.id) },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(48.dp)
                            ) {
                                Icon(Icons.Default.Verified, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("تثبيت هذا الحاج ضمن القافلة الحقيقية")
                            }
                        }
                    }
                }

                // AI Care Briefing Card
                item {
                    QafilahCard(
                        containerColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.7f),
                        borderColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.3f)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Icon(Icons.Default.AutoAwesome, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                                Text("ملخص المساعد الذكي للحاج", style = MaterialTheme.typography.titleMedium)
                            }
                            TextButton(
                                onClick = { onSummarizeWithAi(pilgrim) },
                                enabled = aiBriefState !is AiTaskState.Loading
                            ) {
                                Text(if (aiBriefState is AiTaskState.Success) "تحديث" else "تحليل الآن")
                            }
                        }
                        when (aiBriefState) {
                            AiTaskState.Idle -> Text(
                                "اضغط «تحليل الآن» للحصول على ٣ نقاط عملية لمتابعة الحاج ميدانياً.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            AiTaskState.Loading -> Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp)
                                Text("جاري قراءة الملف الطبي والأدوية...", style = MaterialTheme.typography.bodySmall)
                            }
                            is AiTaskState.Success -> Text(
                                aiBriefState.text,
                                style = MaterialTheme.typography.bodyMedium
                            )
                            is AiTaskState.Error -> Text(
                                aiBriefState.message,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.error
                            )
                        }
                    }
                }

                // Access Code & Device Link Card
                item {
                    QafilahCard {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text("رمز دخول الحاج", style = MaterialTheme.typography.titleMedium)
                            StatusBadge(
                                label = if (pilgrim.linkedUserId.isNotBlank()) "جهاز مربوط" else "غير مربوط بعد",
                                containerColor = if (pilgrim.linkedUserId.isNotBlank()) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceVariant,
                                contentColor = if (pilgrim.linkedUserId.isNotBlank()) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Spacer(Modifier.height(8.dp))
                        Text(
                            text = QafilahCopy.spacedCode(pilgrim.accessCode),
                            style = MaterialTheme.typography.displaySmall,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.primary
                        )
                        Spacer(Modifier.height(10.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            OutlinedButton(
                                onClick = {
                                    copyToClipboard(context, "رمز الدخول", pilgrim.accessCode)
                                    onToast("تم نسخ الرمز")
                                },
                                modifier = Modifier.weight(1f).height(48.dp)
                            ) {
                                Icon(Icons.Default.ContentCopy, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(4.dp))
                                Text("نسخ")
                            }
                            OutlinedButton(
                                onClick = {
                                    val msg = """
                                        السلام عليكم ${QafilahCopy.greetingName(pilgrim.fullName, pilgrim.gender)}
                                        تم تجهيز بطاقتك في تطبيق قافلة لحملة «${workspace.campaign.title}».
                                        رمز الدخول الخاص بك: ${pilgrim.accessCode}
                                        افتح التطبيق واختر «أنا حاج» ثم أدخل الرمز.
                                    """.trimIndent()
                                    shareText(context, msg, "دعوة حاج لتطبيق قافلة")
                                },
                                modifier = Modifier.weight(1f).height(48.dp)
                            ) {
                                Icon(Icons.Default.Share, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(4.dp))
                                Text("إرسال")
                            }
                        }
                        Spacer(Modifier.height(8.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            TextButton(
                                onClick = { onRotateCode(pilgrim) },
                                modifier = Modifier.weight(1f)
                            ) {
                                Icon(Icons.Default.Refresh, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(4.dp))
                                Text("تجديد الرمز")
                            }
                            if (pilgrim.linkedUserId.isNotBlank()) {
                                TextButton(
                                    onClick = { onUnlinkDevice(pilgrim) },
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Icon(Icons.Default.LinkOff, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.width(4.dp))
                                    Text("فصل الهاتف")
                                }
                            }
                        }
                    }
                }

                // Contact & Housing Dossier
                item {
                    QafilahCard {
                        Text("السكن والتواصل", style = MaterialTheme.typography.titleMedium)
                        Spacer(Modifier.height(8.dp))
                        InfoLine("الفندق", pilgrim.hotelName.ifBlank { workspace.campaign.hotelName.ifBlank { "—" } })
                        InfoLine("الغرفة والسرير", "غرفة ${pilgrim.roomNo.ifBlank { "—" }} • سرير ${pilgrim.bedNo.ifBlank { "—" }}")
                        InfoLine("السن والنوع", "${QafilahTime.toArabicDigits(pilgrim.age.toInt())} سنة • ${pilgrim.genderEnum.arabicLabel}")
                        InfoLine("جواز / تأشيرة", "${pilgrim.passportNo.ifBlank { "—" }} / ${pilgrim.visaNo.ifBlank { "—" }}")
                        InfoLine("العنوان", "${pilgrim.country} — ${pilgrim.address.ifBlank { "—" }}")
                        Spacer(Modifier.height(8.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            if (pilgrim.phone.isNotBlank()) {
                                OutlinedButton(
                                    onClick = { dialPhone(context, pilgrim.phone) },
                                    modifier = Modifier.weight(1f).height(48.dp)
                                ) {
                                    Icon(Icons.Default.Call, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.width(4.dp))
                                    Text("اتصال بالحاج")
                                }
                            }
                            if (pilgrim.egyptContactPhone.isNotBlank()) {
                                OutlinedButton(
                                    onClick = { dialPhone(context, pilgrim.egyptContactPhone) },
                                    modifier = Modifier.weight(1f).height(48.dp)
                                ) {
                                    Icon(Icons.Default.Call, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.width(4.dp))
                                    Text("أهل الحاج")
                                }
                            }
                        }
                    }
                }

                // Health & Notes Card
                item {
                    val (bg, fg) = when (pilgrim.healthEnum) {
                        HealthStatus.NEEDS_CARE -> MaterialTheme.colorScheme.errorContainer to MaterialTheme.colorScheme.error
                        HealthStatus.CHRONIC -> QafilahTheme.extraColors.warningContainer to QafilahTheme.extraColors.onWarning
                        HealthStatus.HEALTHY -> QafilahTheme.extraColors.successContainer to QafilahTheme.extraColors.onSuccess
                    }
                    QafilahCard {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text("الحالة الصحية والملاحظات", style = MaterialTheme.typography.titleMedium)
                            StatusBadge(pilgrim.healthEnum.arabicLabel, bg, fg)
                        }
                        Spacer(Modifier.height(8.dp))
                        InfoLine("الأمراض", pilgrim.conditions.ifBlank { "لا توجد أمراض مسجلة" })
                        InfoLine("العادات", pilgrim.habits.ifBlank { "—" })
                        InfoLine("الالتزامات", pilgrim.commitments.ifBlank { "—" })
                        InfoLine("ملاحظات المشرف", pilgrim.notes.ifBlank { "—" })
                    }
                }

                // Medications & Today's Schedule
                item {
                    SectionHeaderRow(
                        title = "الأدوية وجرعات اليوم",
                        trailing = {
                            OutlinedButton(
                                onClick = {
                                    editingMed = null
                                    showMedEditor = true
                                },
                                modifier = Modifier.testTag("add_medication_button")
                            ) {
                                Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(4.dp))
                                Text("إضافة دواء")
                            }
                        }
                    )
                }

                if (meds.isEmpty()) {
                    item {
                        QafilahCard {
                            Text(
                                "لا توجد أدوية مسجلة لهذا الحاج.",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                } else {
                    items(meds, key = { it.id }) { med ->
                        QafilahCard {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = "${med.name} ${if (med.dose.isNotBlank()) "— ${med.dose}" else ""}",
                                        style = MaterialTheme.typography.titleMedium
                                    )
                                    Text(
                                        text = "المواعيد: ${med.times.joinToString(" • ") { QafilahTime.formatArabic12h(it) }}",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                    if (!med.active) {
                                        Text("متوقف مؤقتاً", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.error)
                                    }
                                }
                                Row {
                                    IconButton(
                                        onClick = {
                                            editingMed = med
                                            showMedEditor = true
                                        },
                                        modifier = Modifier.size(48.dp)
                                    ) {
                                        Icon(Icons.Default.Edit, contentDescription = "تعديل الدواء")
                                    }
                                    IconButton(
                                        onClick = { onDeleteMedication(med) },
                                        modifier = Modifier.size(48.dp)
                                    ) {
                                        Icon(Icons.Default.Delete, contentDescription = "حذف الدواء", tint = MaterialTheme.colorScheme.error)
                                    }
                                }
                            }
                        }
                    }

                    items(slots, key = { "${it.medicationId}_${it.timeLabel}" }) { slot ->
                        DoseSlotCard(
                            slot = slot,
                            showPilgrimName = false,
                            onConfirm = {
                                onConfirmDose(pilgrim.id, pilgrim.linkedUserId, slot.medicationId, slot.timeLabel)
                            },
                            onUndo = {
                                slot.log?.let { onUndoDose(it.id) }
                            }
                        )
                    }
                }

                // Delete Pilgrim Button
                item {
                    Spacer(Modifier.height(6.dp))
                    OutlinedButton(
                        onClick = { showDeleteConfirm = true },
                        colors = ButtonDefaults.outlinedButtonColors(contentColor = MaterialTheme.colorScheme.error),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                    ) {
                        Icon(Icons.Default.Delete, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("حذف ملف الحاج نهائياً")
                    }
                    Spacer(Modifier.height(20.dp))
                }
            }
        }
    }

    if (showQr) {
        val qrText = pilgrim.qrPayload.ifBlank {
            "QAFILAH|${pilgrim.refCode}|${pilgrim.fullName}|${pilgrim.passportNo}"
        }
        QrPlateDialog(
            title = pilgrim.fullName,
            subtitle = "${pilgrim.refCode} • فندق ${pilgrim.hotelName.ifBlank { workspace.campaign.hotelName }}",
            payload = qrText,
            onDismiss = { showQr = false }
        )
    }

    if (showDeleteConfirm) {
        ConfirmDangerDialog(
            title = "حذف ملف الحاج",
            message = "سيتم حذف بيانات «${pilgrim.fullName}» وأدويته ورمز دخوله بشكل نهائي.",
            onConfirm = {
                showDeleteConfirm = false
                onDeletePilgrim(pilgrim)
            },
            onDismiss = { showDeleteConfirm = false }
        )
    }

    if (showMedEditor) {
        MedEditorDialog(
            existing = editingMed,
            onDismiss = { showMedEditor = false },
            onSave = { name, dose, times, notes, active ->
                showMedEditor = false
                onSaveMedication(editingMed, pilgrim.id, name, dose, times, notes, active)
            }
        )
    }
}

@Composable
private fun InfoLine(label: String, value: String) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 3.dp),
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(label, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Spacer(Modifier.width(12.dp))
        Text(value, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurface)
    }
}

@Composable
private fun MedEditorDialog(
    existing: Medication?,
    onDismiss: () -> Unit,
    onSave: (name: String, dose: String, times: List<String>, notes: String, active: Boolean) -> Unit
) {
    var name by remember { mutableStateOf(existing?.name ?: "") }
    var dose by remember { mutableStateOf(existing?.dose ?: "") }
    var timesCsv by remember { mutableStateOf(existing?.times?.joinToString(", ") ?: "08:00, 20:00") }
    var notes by remember { mutableStateOf(existing?.notes ?: "") }
    var active by remember { mutableStateOf(existing?.active ?: true) }

    val parsedTimes = QafilahTime.parseTimesList(timesCsv)

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (existing == null) "إضافة دواء" else "تعديل الدواء") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text("اسم الدواء") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = dose,
                    onValueChange = { dose = it },
                    label = { Text("الجرعة (مثال: قرص بعد الفطار)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = timesCsv,
                    onValueChange = { timesCsv = it },
                    label = { Text("المواعيد بنظام ٢٤ ساعة (مفصولة بفاصلة)") },
                    placeholder = { Text("08:00, 20:00") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = notes,
                    onValueChange = { notes = it },
                    label = { Text("ملاحظات إضافية") },
                    modifier = Modifier.fillMaxWidth()
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("مفعل في جدول اليوم", style = MaterialTheme.typography.bodyMedium)
                    Switch(checked = active, onCheckedChange = { active = it })
                }
            }
        },
        confirmButton = {
            Button(
                onClick = { onSave(name, dose, parsedTimes, notes, active) },
                enabled = name.isNotBlank() && parsedTimes.isNotEmpty()
            ) {
                Text("حفظ")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("إلغاء") }
        }
    )
}
