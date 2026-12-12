package com.example.ui.screens

import androidx.activity.compose.BackHandler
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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Call
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.HealthAndSafety
import androidx.compose.material.icons.filled.Inventory2
import androidx.compose.material.icons.filled.LinkOff
import androidx.compose.material.icons.filled.LocalPharmacy
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.Medication
import androidx.compose.material.icons.filled.PhoneAndroid
import androidx.compose.material.icons.filled.QrCode2
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Verified
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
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
import com.example.core.FieldVoiceMicButton
import com.example.core.QrCodeCanvas
import com.example.core.appendSpokenText
import com.example.model.HealthStatus
import com.example.model.Medication
import com.example.model.MedicationInventoryItem
import com.example.model.Pilgrim
import com.example.model.QafilahCopy
import com.example.model.QafilahTime
import com.example.model.ReportType
import com.example.model.SupervisorWorkspace
import com.example.model.SupplyCategory
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.heightIn
import androidx.compose.material.icons.filled.LocalHospital
import com.example.ui.components.ConfirmDangerDialog
import com.example.ui.components.DoseSlotCard
import com.example.ui.components.QafilahCard
import com.example.ui.components.QrPlateDialog
import com.example.ui.components.ReportExportIconButton
import com.example.ui.components.SectionHeaderRow
import com.example.ui.components.StatusBadge
import com.example.ui.components.SubScreenTopBar
import com.example.ui.components.TriggerHealthEmergencyDialog
import com.example.ui.components.copyToClipboard
import com.example.ui.components.dialPhone
import com.example.ui.components.shareText
import com.example.ui.theme.QafilahTheme
import com.example.viewmodel.AiTaskState

@OptIn(ExperimentalLayoutApi::class)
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
    onUpdateHealthStatus: (Pilgrim, String) -> Unit = { _, _ -> },
    onUpdateDelayStatus: (Pilgrim, Boolean, String) -> Unit = { _, _, _ -> },
    onTriggerEmergency: (Pilgrim, String) -> Unit = { _, _ -> },
    onSaveMedication: (existing: Medication?, pilgrimId: String, name: String, dose: String, times: List<String>, notes: String, active: Boolean, stockItemId: String, unitsPerDose: Long) -> Unit,
    onDeleteMedication: (Medication) -> Unit,
    onDispenseFromStock: (stockItem: MedicationInventoryItem, pilgrim: Pilgrim, quantity: Long, reason: String) -> Unit = { _, _, _, _ -> },
    onDispenseCustom: (pilgrim: Pilgrim, medicationName: String, quantity: Long, unit: String, reason: String) -> Unit = { _, _, _, _, _ -> },
    onOpenPharmacy: () -> Unit = {},
    onOpenAiCaptureForPilgrim: (String) -> Unit = {},
    onOpenSuppliesArchive: () -> Unit = {},
    onOpenOnMap: (String) -> Unit = {},
    onConfirmDose: (pilgrimId: String, linkedUserId: String, medId: String, timeLabel: String) -> Unit,
    onUndoDose: (logId: String) -> Unit,
    onOpenReport: (ReportType, String) -> Unit,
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

    val pilgrimDispenses = remember(workspace.dispenseLogs, pilgrimId) {
        workspace.dispenseLogs.filter { it.pilgrimId == pilgrimId }
    }
    val pilgrimSupplies = remember(workspace.supplyItems, pilgrimId) {
        workspace.supplyItems.filter { it.pilgrimId == pilgrimId && !it.isArchived }
    }

    var showQr by remember { mutableStateOf(false) }
    var showDeleteConfirm by remember { mutableStateOf(false) }
    var editingMed by remember { mutableStateOf<Medication?>(null) }
    var showMedEditor by remember { mutableStateOf(false) }
    var showDispenseDialog by remember { mutableStateOf(false) }
    var showTriggerEmergency by remember { mutableStateOf(false) }

    Column(modifier = Modifier.fillMaxSize()) {
        SubScreenTopBar(
            title = pilgrim.fullName,
            subtitle = "${pilgrim.refCode} • ${group?.name ?: "بدون مجموعة"}",
            onBack = onBack,
            actions = {
                ReportExportIconButton(
                    onClick = { onOpenReport(ReportType.PILGRIM, pilgrim.id) },
                    testTagName = "pilgrim_report_button"
                )
                IconButton(
                    onClick = { onOpenPhonePreview(pilgrim.id) },
                    modifier = Modifier.size(48.dp)
                ) {
                    Icon(Icons.Default.PhoneAndroid, contentDescription = "معاينة شاشة الحاج", modifier = Modifier.size(18.dp))
                }
                IconButton(
                    onClick = { onEditPilgrim(pilgrim.id) },
                    modifier = Modifier
                        .size(48.dp)
                        .testTag("edit_pilgrim_button")
                ) {
                    Icon(Icons.Default.Edit, contentDescription = "تعديل البيانات", modifier = Modifier.size(18.dp))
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
                        Spacer(Modifier.height(8.dp))
                        OutlinedButton(
                            onClick = { onOpenAiCaptureForPilgrim(pilgrim.id) },
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(48.dp)
                                .testTag("pilgrim_ai_capture_button")
                        ) {
                            Icon(Icons.Default.CameraAlt, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("فحص أدوية أو متعلقات الحاج بالعدسة والصوت AI")
                        }
                        Spacer(Modifier.height(8.dp))
                        val currentZone = pilgrim.effectiveZone(group)
                        OutlinedButton(
                            onClick = { onOpenOnMap(pilgrim.id) },
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(48.dp)
                                .testTag("pilgrim_open_map_button")
                        ) {
                            Icon(Icons.Default.LocationOn, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("الموقع على خريطة المشاعر: ${currentZone.shortLabel}")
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

                // 1-Tap Field Health & Group Delay Controls Card
                item {
                    val isDelayed = pilgrim.delayStatus == "delayed"
                    var delayNote by remember(pilgrim.id, pilgrim.delayNote) { mutableStateOf(pilgrim.delayNote) }
                    QafilahCard(
                        borderColor = if (isDelayed) {
                            MaterialTheme.colorScheme.error.copy(alpha = 0.55f)
                        } else {
                            MaterialTheme.colorScheme.outline
                        }
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Icon(
                                    Icons.Default.HealthAndSafety,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(18.dp)
                                )
                                Text("التحكم الفوري بالحالة الصحية والتأخر", style = MaterialTheme.typography.titleMedium)
                            }
                            StatusBadge(
                                label = pilgrim.delayEnum.arabicLabel,
                                containerColor = if (isDelayed) {
                                    MaterialTheme.colorScheme.errorContainer
                                } else {
                                    QafilahTheme.extraColors.successContainer
                                },
                                contentColor = if (isDelayed) {
                                    MaterialTheme.colorScheme.error
                                } else {
                                    QafilahTheme.extraColors.onSuccess
                                }
                            )
                        }
                        Spacer(Modifier.height(8.dp))
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            HealthStatus.entries.forEach { st ->
                                val selected = pilgrim.healthEnum == st
                                FilterChip(
                                    selected = selected,
                                    onClick = {
                                        if (!selected) {
                                            onUpdateHealthStatus(pilgrim, st.wireValue)
                                        }
                                    },
                                    label = { Text(st.arabicLabel) },
                                    modifier = Modifier.testTag("quick_health_${st.wireValue}")
                                )
                            }
                        }
                        Spacer(Modifier.height(8.dp))
                        OutlinedButton(
                            onClick = { showTriggerEmergency = true },
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.error),
                            colors = ButtonDefaults.outlinedButtonColors(
                                contentColor = MaterialTheme.colorScheme.error
                            ),
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 48.dp)
                                .testTag("pilgrim_trigger_emergency_button")
                        ) {
                            Icon(Icons.Default.LocalHospital, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("إطلاق نداء طوارئ صحي عاجل")
                        }
                        Spacer(Modifier.height(10.dp))
                        HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.5f))
                        Spacer(Modifier.height(10.dp))
                        OutlinedTextField(
                            value = delayNote,
                            onValueChange = { delayNote = it },
                            label = { Text("سبب التأخر أو موقع الحاج (اختياري)") },
                            trailingIcon = {
                                FieldVoiceMicButton(
                                    onAppendText = { spoken -> delayNote = appendSpokenText(delayNote, spoken) },
                                    onError = onToast,
                                    testTagName = "pilgrim_delay_note_voice"
                                )
                            },
                            singleLine = true,
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("pilgrim_delay_note_input")
                        )
                        Spacer(Modifier.height(8.dp))
                        Button(
                            onClick = { onUpdateDelayStatus(pilgrim, !isDelayed, delayNote) },
                            colors = ButtonDefaults.buttonColors(
                                containerColor = if (isDelayed) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.error
                            ),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(48.dp)
                                .testTag("pilgrim_toggle_delay_button")
                        ) {
                            Icon(
                                imageVector = if (isDelayed) Icons.Default.CheckCircle else Icons.Default.Schedule,
                                contentDescription = null,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(Modifier.width(6.dp))
                            Text(if (isDelayed) "تأكيد الانتظام مع المجموعة" else "تسجيل تأخر وإرسال تنبيه فوري")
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
                                Icon(
                                    Icons.Default.AutoAwesome,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(18.dp)
                                )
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

                // Access Code & Instant QR Device Link Card
                item {
                    QafilahCard {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text("الربط الفوري بهاتف الحاج", style = MaterialTheme.typography.titleMedium)
                            StatusBadge(
                                label = if (pilgrim.linkedUserId.isNotBlank()) "جهاز مربوط" else "غير مربوط بعد",
                                containerColor = if (pilgrim.linkedUserId.isNotBlank()) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceVariant,
                                contentColor = if (pilgrim.linkedUserId.isNotBlank()) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Spacer(Modifier.height(10.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            if (pilgrim.accessCode.isNotBlank()) {
                                QrCodeCanvas(
                                    payload = "QAFILAH_JOIN:${pilgrim.accessCode}",
                                    modifier = Modifier.size(108.dp),
                                    description = "رمز QR لربط هاتف الحاج"
                                )
                            }
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = QafilahCopy.spacedCode(pilgrim.accessCode),
                                    style = MaterialTheme.typography.headlineLarge,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.primary
                                )
                                Text(
                                    "يمسح الحاج رمز QR من شاشة «ربط هاتف الحاج» أو يدخل الأرقام الستة.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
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
                                        افتح التطبيق واختر «أنا حاج» ثم امسح QR أو أدخل الرمز.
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
                            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                OutlinedButton(
                                    onClick = { showDispenseDialog = true },
                                    modifier = Modifier.testTag("pilgrim_dispense_med_button")
                                ) {
                                    Icon(Icons.Default.LocalPharmacy, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.width(4.dp))
                                    Text("صرف")
                                }
                                OutlinedButton(
                                    onClick = {
                                        editingMed = null
                                        showMedEditor = true
                                    },
                                    modifier = Modifier.testTag("add_medication_button")
                                ) {
                                    Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.width(4.dp))
                                    Text("إضافة")
                                }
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
                                        Icon(Icons.Default.Edit, contentDescription = "تعديل الدواء", modifier = Modifier.size(18.dp))
                                    }
                                    IconButton(
                                        onClick = { onDeleteMedication(med) },
                                        modifier = Modifier.size(48.dp)
                                    ) {
                                        Icon(Icons.Default.Delete, contentDescription = "حذف الدواء", tint = MaterialTheme.colorScheme.error, modifier = Modifier.size(18.dp))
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

                // Pharmacy Dispensing History for this Pilgrim
                if (pilgrimDispenses.isNotEmpty()) {
                    item {
                        SectionHeaderRow(
                            title = "الأدوية المصروفة للحاج (${QafilahTime.toArabicDigits(pilgrimDispenses.size)})",
                            trailing = {
                                TextButton(onClick = onOpenPharmacy) {
                                    Text("الصيدلية")
                                }
                            }
                        )
                    }
                    items(pilgrimDispenses.take(10), key = { "pdisp_${it.id}" }) { log ->
                        QafilahCard {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Icon(
                                        Icons.Default.Medication,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Spacer(Modifier.width(8.dp))
                                    Column {
                                        Text(log.medicationName, style = MaterialTheme.typography.titleSmall)
                                        val meta = buildList {
                                            if (log.day.isNotBlank()) add(QafilahTime.formatArabicShortDate(log.day))
                                            if (log.reason.isNotBlank()) add(log.reason)
                                        }.joinToString(" • ")
                                        if (meta.isNotBlank()) {
                                            Text(
                                                meta,
                                                style = MaterialTheme.typography.bodySmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                        }
                                    }
                                }
                                StatusBadge(
                                    label = "${QafilahTime.toArabicDigits(log.quantityDispensed.toInt())} ${log.unitEnum.arabicLabel}",
                                    containerColor = MaterialTheme.colorScheme.primaryContainer,
                                    contentColor = MaterialTheme.colorScheme.primary
                                )
                            }
                        }
                    }
                }

                // Pilgrim Belongings & Custody Section
                item {
                    SectionHeaderRow(
                        title = "متعلقات وعهدة الحاج (${QafilahTime.toArabicDigits(pilgrimSupplies.size)})",
                        trailing = {
                            TextButton(onClick = onOpenSuppliesArchive) {
                                Text("سجل العهدة")
                            }
                        }
                    )
                }
                if (pilgrimSupplies.isEmpty()) {
                    item {
                        QafilahCard {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        "لا توجد متعلقات أو أجهزة مسجلة لهذا الحاج بعد",
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                    Text(
                                        "يمكنك تصوير الحقيبة أو البطاقة أو تسجيل ملاحظة صوتية لتفكيكها وتوزيعها تلقائياً.",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                Spacer(Modifier.width(8.dp))
                                OutlinedButton(
                                    onClick = { onOpenAiCaptureForPilgrim(pilgrim.id) },
                                    modifier = Modifier.height(48.dp)
                                ) {
                                    Icon(Icons.Default.CameraAlt, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.width(4.dp))
                                    Text("فحص AI")
                                }
                            }
                        }
                    }
                } else {
                    items(pilgrimSupplies, key = { "supply_${it.id}" }) { item ->
                        QafilahCard {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Row(
                                    modifier = Modifier.weight(1f),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Icon(
                                        Icons.Default.Inventory2,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.size(20.dp)
                                    )
                                    Spacer(Modifier.width(8.dp))
                                    Column {
                                        Text(item.name, style = MaterialTheme.typography.titleSmall)
                                        val catLabel = SupplyCategory.fromWire(item.category).arabicLabel
                                        val details = buildList {
                                            add(catLabel)
                                            if (item.specs.isNotBlank()) add(item.specs)
                                            if (item.storageLocation.isNotBlank()) add(item.storageLocation)
                                        }.joinToString(" • ")
                                        if (details.isNotBlank()) {
                                            Text(
                                                details,
                                                style = MaterialTheme.typography.bodySmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                        }
                                    }
                                }
                                StatusBadge(
                                    label = "${QafilahTime.toArabicDigits(item.quantity.toInt())} ${item.unitLabel.ifBlank { "قطعة" }}",
                                    containerColor = MaterialTheme.colorScheme.primaryContainer,
                                    contentColor = MaterialTheme.colorScheme.primary
                                )
                            }
                        }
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
                    Spacer(Modifier.height(72.dp))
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
            inventory = workspace.medInventory,
            onDismiss = { showMedEditor = false },
            onSave = { name, dose, times, notes, active, stockItemId ->
                showMedEditor = false
                onSaveMedication(
                    editingMed,
                    pilgrim.id,
                    name,
                    dose,
                    times,
                    notes,
                    active,
                    stockItemId,
                    editingMed?.unitsPerDose ?: 1L
                )
            }
        )
    }

    if (showDispenseDialog) {
        DispenseMedicationDialog(
            pilgrims = listOf(pilgrim),
            inventory = workspace.medInventory,
            preselectedStock = null,
            preselectedPilgrim = pilgrim,
            onDismiss = { showDispenseDialog = false },
            onToast = onToast,
            onDispenseStock = { stockItem, p, qty, reason ->
                showDispenseDialog = false
                onDispenseFromStock(stockItem, p, qty, reason)
            },
            onDispenseCustom = { p, medName, qty, unit, reason ->
                showDispenseDialog = false
                onDispenseCustom(p, medName, qty, unit, reason)
            }
        )
    }

    if (showTriggerEmergency) {
        TriggerHealthEmergencyDialog(
            pilgrims = listOf(pilgrim),
            fixedPilgrim = pilgrim,
            onDismiss = { showTriggerEmergency = false },
            onConfirm = { p, reason ->
                showTriggerEmergency = false
                onTriggerEmergency(p, reason)
            },
            onVoiceError = onToast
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
    inventory: List<MedicationInventoryItem>,
    onDismiss: () -> Unit,
    onSave: (name: String, dose: String, times: List<String>, notes: String, active: Boolean, stockItemId: String) -> Unit
) {
    var name by remember { mutableStateOf(existing?.name ?: "") }
    var dose by remember { mutableStateOf(existing?.dose ?: "") }
    var timesCsv by remember { mutableStateOf(existing?.times?.joinToString(", ") ?: "08:00, 20:00") }
    var notes by remember { mutableStateOf(existing?.notes ?: "") }
    var active by remember { mutableStateOf(existing?.active ?: true) }
    var selectedStockId by remember { mutableStateOf(existing?.stockItemId ?: "") }

    val parsedTimes = QafilahTime.parseTimesList(timesCsv)

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (existing == null) "إضافة دواء" else "تعديل الدواء") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                if (inventory.isNotEmpty()) {
                    Text("ربط بصنف من الصيدلية (اختياري):", style = MaterialTheme.typography.labelMedium)
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        FilterChip(
                            selected = selectedStockId.isBlank(),
                            onClick = { selectedStockId = "" },
                            label = { Text("دواء خاص بالحاج") }
                        )
                        inventory.forEach { st ->
                            FilterChip(
                                selected = selectedStockId == st.id,
                                onClick = {
                                    selectedStockId = st.id
                                    if (name.isBlank()) {
                                        name = if (st.strength.isNotBlank()) "${st.name} ${st.strength}" else st.name
                                    }
                                    if (dose.isBlank()) {
                                        dose = "${st.unitEnum.arabicLabel} واحد"
                                    }
                                },
                                label = { Text(st.name) }
                            )
                        }
                    }
                }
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
                onClick = { onSave(name, dose, parsedTimes, notes, active, selectedStockId) },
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
