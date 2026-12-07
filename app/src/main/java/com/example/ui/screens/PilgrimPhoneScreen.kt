package com.example.ui.screens

import android.Manifest
import android.os.Build
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.material.icons.automirrored.filled.ExitToApp
import androidx.compose.material.icons.automirrored.filled.Logout
import androidx.compose.material.icons.filled.Badge
import androidx.compose.material.icons.filled.Call
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.DirectionsBus
import androidx.compose.material.icons.filled.Hotel
import androidx.compose.material.icons.filled.Mosque
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material.icons.filled.QrCode2
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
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
import androidx.compose.ui.unit.dp
import com.example.core.DoseNotificationHelper
import com.example.model.DoseSlotState
import com.example.model.MovementKind
import com.example.model.PhoneBundle
import com.example.model.QafilahCopy
import com.example.model.QafilahTime
import com.example.ui.components.DoseSlotCard
import com.example.ui.components.QafilahCard
import com.example.ui.components.QrPlateDialog
import com.example.ui.components.SectionHeaderRow
import com.example.ui.components.StatusBadge
import com.example.ui.components.SubScreenTopBar
import com.example.ui.components.dialPhone

@Composable
fun PilgrimPhoneScreen(
    bundle: PhoneBundle,
    onBackFromPreview: (() -> Unit)? = null,
    onConfirmDose: (medicationId: String, timeLabel: String) -> Unit,
    onUndoDose: (logId: String) -> Unit,
    onMarkInstructionRead: (instructionId: String) -> Unit,
    onLeavePilgrimMode: (() -> Unit)? = null,
    onSignOut: (() -> Unit)? = null,
    onToast: (String) -> Unit
) {
    if (onBackFromPreview != null) {
        BackHandler(onBack = onBackFromPreview)
    }

    val context = LocalContext.current
    val today = QafilahTime.todayRiyadh()
    val pilgrim = bundle.pilgrim

    var hasNotifPerm by remember {
        mutableStateOf(DoseNotificationHelper.hasNotificationPermission(context))
    }
    val notifLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        hasNotifPerm = granted
        if (granted) {
            DoseNotificationHelper.showReminderNotification(
                context = context,
                notificationId = 1001,
                title = "تذكير قافلة مفعّل",
                body = "سيصلك تنبيه بمواعيد الأدوية وتعليمات المشرف بإذن الله."
            )
            onToast("تم تفعيل إشعارات التذكير")
        } else {
            onToast("تم رفض إذن الإشعارات، يمكنك تفعيله لاحقاً من إعدادات الهاتف")
        }
    }

    val slots = remember(bundle, today) {
        QafilahCopy.buildPilgrimDoseSlots(
            pilgrimId = pilgrim.id,
            meds = bundle.meds,
            todayLogs = bundle.todayLogs,
            today = today
        )
    }
    val todayMoves = remember(bundle.movements, today) {
        bundle.movements.filter { it.day >= today }.sortedWith(compareBy({ it.day }, { it.timeLabel }))
    }

    var showPassportDetails by remember { mutableStateOf(false) }
    var showQr by remember { mutableStateOf(false) }

    Column(modifier = Modifier.fillMaxSize()) {
        if (bundle.isPreview && onBackFromPreview != null) {
            SubScreenTopBar(
                title = "معاينة شاشة الحاج",
                subtitle = pilgrim.fullName,
                onBack = onBackFromPreview
            )
        }

        Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
            LazyColumn(
                modifier = Modifier
                    .widthIn(max = 680.dp)
                    .fillMaxSize(),
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                // Warm Greeting & Hotel Room Card
                item {
                    QafilahCard(containerColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.7f)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.Top
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "السلام عليكم يا ${QafilahCopy.greetingName(pilgrim.fullName, pilgrim.gender)}",
                                    style = MaterialTheme.typography.headlineMedium,
                                    color = MaterialTheme.colorScheme.primary
                                )
                                Spacer(Modifier.height(4.dp))
                                Text(
                                    text = "${bundle.campaign.title.ifBlank { "القافلة" }} • ${QafilahTime.formatArabicDate(today)}",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onPrimaryContainer
                                )
                            }
                            if (!bundle.isPreview && onSignOut != null) {
                                IconButton(onClick = onSignOut, modifier = Modifier.size(48.dp)) {
                                    Icon(Icons.AutoMirrored.Filled.Logout, contentDescription = "تسجيل الخروج")
                                }
                            }
                        }

                        Spacer(Modifier.height(10.dp))
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(Icons.Default.Hotel, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                            Text(
                                text = "فندق: ${pilgrim.hotelName.ifBlank { bundle.campaign.hotelName.ifBlank { "—" } }} | غرفة ${pilgrim.roomNo.ifBlank { "—" }} • سرير ${pilgrim.bedNo.ifBlank { "—" }}",
                                style = MaterialTheme.typography.titleMedium
                            )
                        }
                    }
                }

                // Notifications Permission / Reminder Banner
                if (!bundle.isPreview && !hasNotifPerm && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                    item {
                        QafilahCard {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text("تفعيل تنبيهات الأدوية", style = MaterialTheme.typography.titleSmall)
                                    Text(
                                        "اسمح بالإشعارات ليصلك تنبيه الجرعات والتعليمات العاجلة.",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                Spacer(Modifier.width(8.dp))
                                Button(
                                    onClick = { notifLauncher.launch(Manifest.permission.POST_NOTIFICATIONS) },
                                    modifier = Modifier.height(48.dp)
                                ) {
                                    Icon(Icons.Default.NotificationsActive, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.width(4.dp))
                                    Text("تفعيل")
                                }
                            }
                        }
                    }
                } else {
                    val activeAlert = slots.firstOrNull { it.state == DoseSlotState.MISSED || it.state == DoseSlotState.DUE }
                    if (activeAlert != null && hasNotifPerm && !bundle.isPreview) {
                        item {
                            OutlinedButton(
                                onClick = {
                                    DoseNotificationHelper.showReminderNotification(
                                        context = context,
                                        notificationId = activeAlert.medicationId.hashCode(),
                                        title = "موعد دواء: ${activeAlert.medName}",
                                        body = "${activeAlert.dose} — الساعة ${QafilahTime.formatArabic12h(activeAlert.timeLabel)}"
                                    )
                                },
                                modifier = Modifier.fillMaxWidth().height(48.dp)
                            ) {
                                Icon(Icons.Default.NotificationsActive, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("إرسال إشعار تذكير الآن للدواء المستحق")
                            }
                        }
                    }
                }

                // Medications Today
                item {
                    SectionHeaderRow("أدوية اليوم (${QafilahTime.toArabicDigits(slots.size)})")
                }
                if (slots.isEmpty()) {
                    item {
                        QafilahCard {
                            Text(
                                "لا توجد أدوية مجدولة اليوم، عافاك الله.",
                                style = MaterialTheme.typography.bodyLarge,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                } else {
                    items(slots, key = { "${it.medicationId}_${it.timeLabel}" }) { slot ->
                        DoseSlotCard(
                            slot = slot,
                            showPilgrimName = false,
                            onConfirm = { onConfirmDose(slot.medicationId, slot.timeLabel) },
                            onUndo = { slot.log?.let { onUndoDose(it.id) } }
                        )
                    }
                }

                // Umrah Group Card
                item {
                    QafilahCard {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Icon(Icons.Default.Mosque, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                            Text("المجموعة والعمرة", style = MaterialTheme.typography.titleMedium)
                        }
                        Spacer(Modifier.height(6.dp))
                        Text(
                            text = bundle.groupName.ifBlank { "لم تُحدد المجموعة بعد" },
                            style = MaterialTheme.typography.titleLarge,
                            color = MaterialTheme.colorScheme.primary
                        )
                        if (bundle.umrahDate.isNotBlank()) {
                            Text(
                                text = "موعد العمرة: ${QafilahTime.formatArabicDate(bundle.umrahDate)} ${
                                    if (bundle.umrahTime.isNotBlank()) "— ${QafilahTime.formatArabic12h(bundle.umrahTime)}" else ""
                                }",
                                style = MaterialTheme.typography.bodyMedium
                            )
                        }
                        if (bundle.umrahMeetingPoint.isNotBlank()) {
                            Text(
                                text = "نقطة التجمع: ${bundle.umrahMeetingPoint}",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }

                // Next Movements
                if (todayMoves.isNotEmpty()) {
                    item { SectionHeaderRow("التحركات القادمة") }
                    items(todayMoves.take(5), key = { it.id }) { mv ->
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
                                    Icon(Icons.Default.DirectionsBus, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                                    Column {
                                        Text(mv.title, style = MaterialTheme.typography.titleMedium)
                                        Text(
                                            "${QafilahTime.formatArabicShortDate(mv.day)} • ${MovementKind.fromWire(mv.kind).arabicLabel} • ${mv.place}",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                }
                                if (mv.timeLabel.isNotBlank()) {
                                    StatusBadge(label = QafilahTime.formatArabic12h(mv.timeLabel))
                                }
                            }
                        }
                    }
                }

                // Instructions
                if (bundle.instructions.isNotEmpty()) {
                    item { SectionHeaderRow("تعليمات المشرف") }
                    items(bundle.instructions.take(6), key = { it.id }) { ins ->
                        val isRead = ins.id in bundle.readInstructionIds
                        QafilahCard(
                            containerColor = if (ins.urgent) MaterialTheme.colorScheme.errorContainer else MaterialTheme.colorScheme.surface
                        ) {
                            if (ins.urgent) {
                                StatusBadge(
                                    label = "تنبيه عاجل",
                                    containerColor = MaterialTheme.colorScheme.error,
                                    contentColor = MaterialTheme.colorScheme.onError
                                )
                                Spacer(Modifier.height(6.dp))
                            }
                            Text(ins.body, style = MaterialTheme.typography.bodyLarge)
                            Spacer(Modifier.height(8.dp))
                            if (!isRead) {
                                OutlinedButton(
                                    onClick = { onMarkInstructionRead(ins.id) },
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(48.dp)
                                        .testTag("mark_read_${ins.id}")
                                ) {
                                    Icon(Icons.Default.CheckCircle, contentDescription = null, modifier = Modifier.size(18.dp))
                                    Spacer(Modifier.width(6.dp))
                                    Text("تم الاطلاع")
                                }
                            } else {
                                Text(
                                    "✓ تم تأكيد القراءة",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.primary
                                )
                            }
                        }
                    }
                }

                // Health / Commitments Reminder
                if (pilgrim.conditions.isNotBlank() || pilgrim.commitments.isNotBlank()) {
                    item {
                        QafilahCard {
                            Text("تنبيهاتي الصحية والالتزامات", style = MaterialTheme.typography.titleMedium)
                            Spacer(Modifier.height(6.dp))
                            if (pilgrim.conditions.isNotBlank()) {
                                Text("الحالة: ${pilgrim.conditions}", style = MaterialTheme.typography.bodyMedium)
                            }
                            if (pilgrim.commitments.isNotBlank()) {
                                Text("التزامات: ${pilgrim.commitments}", style = MaterialTheme.typography.bodyMedium)
                            }
                        }
                    }
                }

                // My Identity & Emergency Calls Card
                item {
                    QafilahCard {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(Icons.Default.Badge, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                            Text("بياناتي وأرقام الطوارئ", style = MaterialTheme.typography.titleMedium)
                        }
                        Spacer(Modifier.height(8.dp))
                        Text("كود القافلة: ${pilgrim.refCode}", style = MaterialTheme.typography.bodyMedium)
                        Spacer(Modifier.height(10.dp))

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            if (bundle.campaign.supervisorPhone.isNotBlank()) {
                                Button(
                                    onClick = { dialPhone(context, bundle.campaign.supervisorPhone) },
                                    modifier = Modifier.weight(1f).height(48.dp)
                                ) {
                                    Icon(Icons.Default.Call, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.width(4.dp))
                                    Text("اتصال بالمشرف")
                                }
                            }
                            if (pilgrim.egyptContactPhone.isNotBlank()) {
                                OutlinedButton(
                                    onClick = { dialPhone(context, pilgrim.egyptContactPhone) },
                                    modifier = Modifier.weight(1f).height(48.dp)
                                ) {
                                    Icon(Icons.Default.Call, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.width(4.dp))
                                    Text("الأهل في مصر")
                                }
                            }
                        }

                        Spacer(Modifier.height(8.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            OutlinedButton(
                                onClick = { showPassportDetails = !showPassportDetails },
                                modifier = Modifier.weight(1f).height(48.dp)
                            ) {
                                Text(if (showPassportDetails) "إخفاء الجواز" else "عرض الجواز والتأشيرة")
                            }
                            OutlinedButton(
                                onClick = { showQr = true },
                                modifier = Modifier.height(48.dp)
                            ) {
                                Icon(Icons.Default.QrCode2, contentDescription = "عرض رمز QR")
                                Spacer(Modifier.width(4.dp))
                                Text("QR")
                            }
                        }

                        if (showPassportDetails) {
                            Spacer(Modifier.height(8.dp))
                            Text("رقم الجواز: ${pilgrim.passportNo.ifBlank { "—" }}", style = MaterialTheme.typography.bodyMedium)
                            Text("رقم التأشيرة: ${pilgrim.visaNo.ifBlank { "—" }}", style = MaterialTheme.typography.bodyMedium)
                        }
                    }
                }

                if (!bundle.isPreview && onLeavePilgrimMode != null) {
                    item {
                        TextButton(
                            onClick = onLeavePilgrimMode,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Icon(Icons.AutoMirrored.Filled.ExitToApp, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("فك ربط هذا الهاتف عن الحاج")
                        }
                    }
                }

                item { Spacer(Modifier.height(16.dp)) }
            }
        }
    }

    if (showQr) {
        val qrText = pilgrim.qrPayload.ifBlank {
            "QAFILAH|${pilgrim.refCode}|${pilgrim.fullName}|${pilgrim.passportNo}"
        }
        QrPlateDialog(
            title = pilgrim.fullName,
            subtitle = "${pilgrim.refCode} • ${bundle.campaign.hotelName}",
            payload = qrText,
            onDismiss = { showQr = false }
        )
    }
}
