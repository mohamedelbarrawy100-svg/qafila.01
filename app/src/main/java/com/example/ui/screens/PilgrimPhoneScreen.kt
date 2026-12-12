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
import androidx.compose.material.icons.filled.Settings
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
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.filled.LocalHospital
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.MyLocation
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.OutlinedTextField
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.text.font.FontWeight
import com.example.core.DoseNotificationHelper
import com.example.core.FieldVoiceMicButton
import com.example.core.LocationHelper
import com.example.core.appendSpokenText
import com.example.model.MashaaerZone
import kotlinx.coroutines.launch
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

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun PilgrimPhoneScreen(
    bundle: PhoneBundle,
    isBusy: Boolean = false,
    onBackFromPreview: (() -> Unit)? = null,
    onConfirmDose: (medicationId: String, timeLabel: String) -> Unit,
    onUndoDose: (logId: String) -> Unit,
    onMarkInstructionRead: (instructionId: String) -> Unit,
    onSendEmergencyDistress: ((reason: String, onSent: () -> Unit) -> Unit)? = null,
    onUpdateMyLocation: ((zone: MashaaerZone, lat: Double, lng: Double, note: String, source: String) -> Unit)? = null,
    onLeavePilgrimMode: (() -> Unit)? = null,
    onOpenSettings: (() -> Unit)? = null,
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

    val scope = rememberCoroutineScope()
    var showPassportDetails by remember { mutableStateOf(false) }
    var showQr by remember { mutableStateOf(false) }
    var showSosDialog by remember { mutableStateOf(false) }
    var sosSent by remember { mutableStateOf(false) }
    var sosReason by remember { mutableStateOf("") }
    var capturingGps by remember { mutableStateOf(false) }
    var myLocationNote by remember(pilgrim.id, pilgrim.locationNote) {
        mutableStateOf(pilgrim.locationNote)
    }

    fun sendGpsLocationNow() {
        val cb = onUpdateMyLocation ?: return
        scope.launch {
            capturingGps = true
            val sample = LocationHelper.fetchCurrentDeviceLocation(context)
            capturingGps = false
            if (sample != null) {
                cb(
                    sample.nearestZone,
                    sample.latitude,
                    sample.longitude,
                    myLocationNote.trim(),
                    "gps"
                )
            } else {
                onToast("تعذر التقاط إشارة GPS الآن — اختر المشعر القريب منك بالأسفل")
            }
        }
    }

    val gpsPermLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) { results ->
        if (results.values.any { it }) {
            sendGpsLocationNow()
        } else {
            onToast("لم يتم السماح بالموقع — يمكنك تحديد المشعر يدوياً للمشرف")
        }
    }

    Column(modifier = Modifier.fillMaxSize()) {
        if (bundle.isPreview && onBackFromPreview != null) {
            SubScreenTopBar(
                title = "معاينة شاشة الحاج",
                subtitle = pilgrim.fullName,
                onBack = onBackFromPreview,
                actions = {
                    if (onOpenSettings != null) {
                        IconButton(
                            onClick = onOpenSettings,
                            modifier = Modifier
                                .size(48.dp)
                                .testTag("pilgrim_preview_settings_button")
                        ) {
                            Icon(
                                imageVector = Icons.Default.Settings,
                                contentDescription = "الإعدادات"
                            )
                        }
                    }
                }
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
                // Warm Deep Haramain Green Greeting & Hotel Room Card
                item {
                    QafilahCard(
                        containerColor = com.example.ui.theme.QafilahTheme.extraColors.deepGreenBanner,
                        borderColor = com.example.ui.theme.QafilahTheme.extraColors.deepGreenBanner
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.Top
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "السلام عليكم يا ${QafilahCopy.greetingName(pilgrim.fullName, pilgrim.gender)}",
                                    style = MaterialTheme.typography.headlineMedium,
                                    color = androidx.compose.ui.graphics.Color.White
                                )
                                Spacer(Modifier.height(4.dp))
                                Text(
                                    text = "${bundle.campaign.title.ifBlank { "القافلة" }} • ${QafilahTime.formatArabicDate(today)}",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = androidx.compose.ui.graphics.Color(0xFFEBE1CD)
                                )
                            }
                            if (!bundle.isPreview) {
                                Row(
                                    horizontalArrangement = Arrangement.spacedBy(2.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    if (onOpenSettings != null) {
                                        IconButton(
                                            onClick = onOpenSettings,
                                            modifier = Modifier
                                                .size(48.dp)
                                                .testTag("pilgrim_settings_button")
                                        ) {
                                            Icon(
                                                imageVector = Icons.Default.Settings,
                                                contentDescription = "الإعدادات والتخصيص",
                                                tint = androidx.compose.ui.graphics.Color.White
                                            )
                                        }
                                    }
                                    if (onSignOut != null) {
                                        IconButton(onClick = onSignOut, modifier = Modifier.size(48.dp)) {
                                            Icon(
                                                Icons.AutoMirrored.Filled.Logout,
                                                contentDescription = "تسجيل الخروج",
                                                tint = androidx.compose.ui.graphics.Color.White
                                            )
                                        }
                                    }
                                }
                            }
                        }

                        Spacer(Modifier.height(10.dp))
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(
                                Icons.Default.Hotel,
                                contentDescription = null,
                                tint = androidx.compose.ui.graphics.Color(0xFFF4ECDA),
                                modifier = Modifier.size(18.dp)
                            )
                            Text(
                                text = "فندق: ${pilgrim.hotelName.ifBlank { bundle.campaign.hotelName.ifBlank { "—" } }} | غرفة ${pilgrim.roomNo.ifBlank { "—" }} • سرير ${pilgrim.bedNo.ifBlank { "—" }}",
                                style = MaterialTheme.typography.titleMedium,
                                color = androidx.compose.ui.graphics.Color.White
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

                // Urgent Medical SOS Card for immediate distress call to supervisor
                if (onSendEmergencyDistress != null) {
                    item {
                        QafilahCard(
                            containerColor = MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.72f),
                            borderColor = MaterialTheme.colorScheme.error.copy(alpha = 0.55f)
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Default.LocalHospital,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.error,
                                    modifier = Modifier.size(20.dp)
                                )
                                Text(
                                    text = "نداء استغاثة وطوارئ صحية للمشرف",
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.error
                                )
                            }
                            Spacer(Modifier.height(6.dp))
                            Text(
                                text = if (sosSent) {
                                    "تم إرسال نداء الاستغاثة العاجل إلى مشرف القافلة، ابقَ في مكانك وسيتم التواصل معك فوراً."
                                } else {
                                    "إذا شعرت بتعب شديد أو دوخة أو طارئ صحي، اضغط لإرسال تنبيه فوري وعاجل للمشرف."
                                },
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Spacer(Modifier.height(10.dp))
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Button(
                                    onClick = { showSosDialog = true },
                                    enabled = !isBusy,
                                    colors = ButtonDefaults.buttonColors(
                                        containerColor = MaterialTheme.colorScheme.error,
                                        contentColor = MaterialTheme.colorScheme.onError
                                    ),
                                    modifier = Modifier
                                        .weight(1f)
                                        .heightIn(min = 48.dp)
                                        .testTag("pilgrim_sos_button")
                                ) {
                                    Icon(Icons.Default.Warning, contentDescription = null, modifier = Modifier.size(18.dp))
                                    Spacer(Modifier.width(6.dp))
                                    Text(if (sosSent) "إعادة إرسال استغاثة SOS" else "إرسال نداء طوارئ SOS")
                                }
                                if (bundle.campaign.supervisorPhone.isNotBlank()) {
                                    OutlinedButton(
                                        onClick = { dialPhone(context, bundle.campaign.supervisorPhone) },
                                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.error),
                                        colors = ButtonDefaults.outlinedButtonColors(contentColor = MaterialTheme.colorScheme.error),
                                        modifier = Modifier
                                            .heightIn(min = 48.dp)
                                            .testTag("pilgrim_sos_call_button")
                                    ) {
                                        Icon(Icons.Default.Call, contentDescription = "اتصال بالمشرف", modifier = Modifier.size(18.dp))
                                    }
                                }
                            }
                        }
                    }
                }

                // My Holy Sites Location Check-in Card
                if (onUpdateMyLocation != null) {
                    item {
                        val currentZone = pilgrim.effectiveZone(null)
                        QafilahCard {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Default.LocationOn,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(20.dp)
                                )
                                Text("موقعي في المشاعر المقدسة", style = MaterialTheme.typography.titleMedium)
                            }
                            Spacer(Modifier.height(4.dp))
                            Text(
                                text = "المسجل للمشرف: ${currentZone.arabicLabel}${if (pilgrim.locationNote.isNotBlank()) " • ${pilgrim.locationNote}" else ""}",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Spacer(Modifier.height(8.dp))
                            Button(
                                onClick = {
                                    if (LocationHelper.hasLocationPermission(context)) {
                                        sendGpsLocationNow()
                                    } else {
                                        gpsPermLauncher.launch(
                                            arrayOf(
                                                Manifest.permission.ACCESS_FINE_LOCATION,
                                                Manifest.permission.ACCESS_COARSE_LOCATION
                                            )
                                        )
                                    }
                                },
                                enabled = !isBusy && !capturingGps,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .heightIn(min = 48.dp)
                                    .testTag("pilgrim_share_gps_button")
                            ) {
                                if (capturingGps) {
                                    CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp)
                                    Spacer(Modifier.width(8.dp))
                                    Text("جاري تحديد موقعك...")
                                } else {
                                    Icon(Icons.Default.MyLocation, contentDescription = null, modifier = Modifier.size(18.dp))
                                    Spacer(Modifier.width(6.dp))
                                    Text("إرسال موقعي الحالي للمشرف بـ GPS")
                                }
                            }
                            Spacer(Modifier.height(8.dp))
                            OutlinedTextField(
                                value = myLocationNote,
                                onValueChange = { myLocationNote = it },
                                label = { Text("علامة قريبة أو رقم الخيمة / البوابة (اختياري)") },
                                singleLine = true,
                                modifier = Modifier.fillMaxWidth()
                            )
                            Spacer(Modifier.height(6.dp))
                            FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                listOf(
                                    MashaaerZone.HARAM,
                                    MashaaerZone.HOTEL,
                                    MashaaerZone.MINA,
                                    MashaaerZone.JAMARAT,
                                    MashaaerZone.MUZDALIFAH,
                                    MashaaerZone.ARAFAT
                                ).forEach { z ->
                                    FilterChip(
                                        selected = currentZone == z,
                                        onClick = {
                                            onUpdateMyLocation(
                                                z,
                                                z.centerLat,
                                                z.centerLng,
                                                myLocationNote.trim(),
                                                "manual"
                                            )
                                        },
                                        label = { Text(z.shortLabel) },
                                        modifier = Modifier.testTag("pilgrim_checkin_${z.wireValue}")
                                    )
                                }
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
                                    Icon(
                                        Icons.Default.DirectionsBus,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.secondary,
                                        modifier = Modifier.size(18.dp)
                                    )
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
                            Icon(
                                Icons.Default.Badge,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.secondary,
                                modifier = Modifier.size(18.dp)
                            )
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

    if (showSosDialog && onSendEmergencyDistress != null) {
        val quickSymptoms = remember {
            listOf(
                "إجهاد حراري أو دوخة",
                "ضيق تنفس / ألم صدر",
                "اضطراب السكر أو الضغط",
                "سقوط أو إصابة",
                "تدهور صحي مفاجئ — أحتاج طبيباً"
            )
        }
        AlertDialog(
            onDismissRequest = { showSosDialog = false },
            title = {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(Icons.Default.LocalHospital, contentDescription = null, tint = MaterialTheme.colorScheme.error)
                    Text(
                        "تأكيد نداء الطوارئ للمشرف",
                        style = MaterialTheme.typography.titleLarge,
                        color = MaterialTheme.colorScheme.error
                    )
                }
            },
            text = {
                Column(
                    modifier = Modifier.verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text("اختر الأعراض أو سبب الاستغاثة:", style = MaterialTheme.typography.labelLarge)
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        quickSymptoms.forEach { symptom ->
                            FilterChip(
                                selected = sosReason == symptom,
                                onClick = { sosReason = symptom },
                                label = { Text(symptom) }
                            )
                        }
                    }
                    OutlinedTextField(
                        value = sosReason,
                        onValueChange = { sosReason = it },
                        label = { Text("ماذا تشعر به أو أين موقعك؟") },
                        trailingIcon = {
                            FieldVoiceMicButton(
                                onAppendText = { spoken -> sosReason = appendSpokenText(sosReason, spoken) },
                                onError = onToast,
                                testTagName = "pilgrim_sos_voice_button"
                            )
                        },
                        minLines = 2,
                        maxLines = 4,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("pilgrim_sos_reason_input")
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        val finalReason = sosReason.trim().ifBlank { "أحتاج إلى مساعدة طبية عاجلة الآن" }
                        showSosDialog = false
                        onSendEmergencyDistress(finalReason) {
                            sosSent = true
                        }
                    },
                    enabled = !isBusy,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.error,
                        contentColor = MaterialTheme.colorScheme.onError
                    ),
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .testTag("pilgrim_sos_confirm_button")
                ) {
                    Text("إرسال الاستغاثة الآن")
                }
            },
            dismissButton = {
                TextButton(
                    onClick = { showSosDialog = false },
                    modifier = Modifier.heightIn(min = 48.dp)
                ) {
                    Text("إلغاء")
                }
            }
        )
    }
}
