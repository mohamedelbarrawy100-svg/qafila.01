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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Call
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.DoneAll
import androidx.compose.material.icons.filled.HealthAndSafety
import androidx.compose.material.icons.filled.Inventory2
import androidx.compose.material.icons.filled.LocalPharmacy
import androidx.compose.material.icons.filled.MedicalServices
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.core.DoseNotificationHelper
import com.example.model.AlertSeverity
import com.example.model.DoseSlotState
import com.example.model.QafilahCopy
import com.example.model.QafilahTime
import com.example.model.ReportType
import com.example.model.SupervisorAlert
import com.example.model.SupervisorAlertType
import com.example.model.SupervisorWorkspace
import androidx.compose.material.icons.filled.LocalHospital
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.IconButton
import com.example.model.Pilgrim
import com.example.ui.components.DoseSlotCard
import com.example.ui.components.QafilahCard
import com.example.ui.components.ReportExportIconButton
import com.example.ui.components.SectionHeaderRow
import com.example.ui.components.StatusBadge
import com.example.ui.components.SubScreenTopBar
import com.example.ui.components.TriggerHealthEmergencyDialog
import com.example.ui.components.dialPhone
import java.text.SimpleDateFormat
import java.util.Locale

private enum class AlertTabFilter(val label: String) {
    ALL("الكل"),
    EMERGENCY("نداءات الطوارئ"),
    HEALTH("الحالة الصحية"),
    DELAY("التأخر عن المجموعة"),
    DOSES("الأدوية")
}

@Composable
fun AlertsScreen(
    workspace: SupervisorWorkspace,
    onBack: () -> Unit,
    onOpenPilgrimDetail: (String) -> Unit,
    onOpenPharmacy: () -> Unit = {},
    onConfirmDose: (pilgrimId: String, linkedUserId: String, medId: String, timeLabel: String) -> Unit,
    onUndoDose: (logId: String) -> Unit,
    onResolveAlert: (alertId: String) -> Unit,
    onResolveAllAlerts: (List<String>) -> Unit,
    onTriggerEmergency: (Pilgrim, String) -> Unit = { _, _ -> },
    onOpenReport: (ReportType) -> Unit
) {
    BackHandler(onBack = onBack)

    val context = LocalContext.current
    val today = QafilahTime.todayRiyadh()
    val slots = remember(workspace, today) { QafilahCopy.buildDoseSlots(workspace, today) }
    val missed = remember(slots) { slots.filter { it.state == DoseSlotState.MISSED } }
    val due = remember(slots) { slots.filter { it.state == DoseSlotState.DUE } }
    val pilgrimMap = remember(workspace.pilgrims) { workspace.pilgrims.associateBy { it.id } }

    var selectedFilter by remember { mutableStateOf(AlertTabFilter.ALL) }
    var showResolved by remember { mutableStateOf(false) }
    var showTriggerEmergency by remember { mutableStateOf(false) }
    var hasNotifPerm by remember { mutableStateOf(DoseNotificationHelper.hasNotificationPermission(context)) }

    val notifPermLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        hasNotifPerm = granted
    }

    val openAlerts = remember(workspace.alerts) {
        workspace.alerts
            .filter { !it.resolved }
            .sortedWith(compareByDescending<SupervisorAlert> { it.isEmergencyHealthAlert }.thenByDescending { it.severity == "high" })
    }
    val resolvedAlerts = remember(workspace.alerts) { workspace.alerts.filter { it.resolved } }

    val visibleOpenAlerts = remember(openAlerts, selectedFilter) {
        when (selectedFilter) {
            AlertTabFilter.ALL -> openAlerts
            AlertTabFilter.EMERGENCY -> openAlerts.filter { it.isEmergencyHealthAlert }
            AlertTabFilter.HEALTH -> openAlerts.filter {
                it.alertTypeEnum == SupervisorAlertType.HEALTH_CHANGE ||
                    it.alertTypeEnum == SupervisorAlertType.HEALTH_EMERGENCY
            }
            AlertTabFilter.DELAY -> openAlerts.filter { it.alertTypeEnum == SupervisorAlertType.GROUP_DELAY }
            AlertTabFilter.DOSES -> openAlerts.filter { it.alertTypeEnum == SupervisorAlertType.LOW_STOCK }
        }
    }

    val showDoses = selectedFilter == AlertTabFilter.ALL || selectedFilter == AlertTabFilter.DOSES
    val totalActiveCount = openAlerts.size + missed.size + due.size

    Column(modifier = Modifier.fillMaxSize()) {
        SubScreenTopBar(
            title = "مركز التنبيهات الحية",
            subtitle = "مفتوحة: ${QafilahTime.toArabicDigits(totalActiveCount)} • صحة وتأخر: ${QafilahTime.toArabicDigits(openAlerts.size)} • أدوية: ${QafilahTime.toArabicDigits(missed.size + due.size)}",
            onBack = onBack,
            actions = {
                IconButton(
                    onClick = { showTriggerEmergency = true },
                    modifier = Modifier
                        .size(48.dp)
                        .testTag("alerts_trigger_emergency_button")
                ) {
                    Icon(
                        imageVector = Icons.Default.LocalHospital,
                        contentDescription = "إطلاق نداء طوارئ",
                        tint = MaterialTheme.colorScheme.error,
                        modifier = Modifier.size(20.dp)
                    )
                }
                ReportExportIconButton(
                    onClick = { onOpenReport(ReportType.DOSES) },
                    testTagName = "alerts_report_button"
                )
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
                if (!hasNotifPerm && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                    item {
                        QafilahCard(borderColor = MaterialTheme.colorScheme.secondary) {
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
                                        Icons.Default.NotificationsActive,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.secondary,
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Spacer(Modifier.width(8.dp))
                                    Column {
                                        Text(
                                            "تفعيل إشعارات النظام الفورية",
                                            style = MaterialTheme.typography.titleSmall,
                                            fontWeight = FontWeight.Bold
                                        )
                                        Text(
                                            "اسمح بالإشعارات لتصلك تنبيهات تغيّر الحالة الصحية والتأخر فوراً.",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                }
                                Spacer(Modifier.width(8.dp))
                                Button(
                                    onClick = { notifPermLauncher.launch(Manifest.permission.POST_NOTIFICATIONS) },
                                    modifier = Modifier.testTag("enable_push_notifications_button")
                                ) {
                                    Text("تفعيل")
                                }
                            }
                        }
                    }
                }

                item {
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        items(AlertTabFilter.entries) { tab ->
                            val badge = when (tab) {
                                AlertTabFilter.ALL -> totalActiveCount
                                AlertTabFilter.EMERGENCY -> openAlerts.count { it.isEmergencyHealthAlert }
                                AlertTabFilter.HEALTH -> openAlerts.count {
                                    it.alertTypeEnum == SupervisorAlertType.HEALTH_CHANGE ||
                                        it.alertTypeEnum == SupervisorAlertType.HEALTH_EMERGENCY
                                }
                                AlertTabFilter.DELAY -> openAlerts.count { it.alertTypeEnum == SupervisorAlertType.GROUP_DELAY }
                                AlertTabFilter.DOSES -> missed.size + due.size + openAlerts.count { it.alertTypeEnum == SupervisorAlertType.LOW_STOCK }
                            }
                            FilterChip(
                                selected = selectedFilter == tab,
                                onClick = { selectedFilter = tab },
                                label = { Text("${tab.label} (${QafilahTime.toArabicDigits(badge)})") },
                                modifier = Modifier.testTag("alert_filter_${tab.name.lowercase()}")
                            )
                        }
                    }
                }

                if (visibleOpenAlerts.isNotEmpty()) {
                    item {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            SectionHeaderRow("تنبيهات المشرف الفورية (${QafilahTime.toArabicDigits(visibleOpenAlerts.size)})")
                            if (visibleOpenAlerts.size > 1) {
                                TextButton(
                                    onClick = { onResolveAllAlerts(visibleOpenAlerts.map { it.id }) },
                                    modifier = Modifier.testTag("resolve_all_alerts_button")
                                ) {
                                    Icon(Icons.Default.DoneAll, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.width(4.dp))
                                    Text("إغلاق الكل")
                                }
                            }
                        }
                    }

                    items(visibleOpenAlerts, key = { "sa_${it.id}" }) { alert ->
                        val isLowStock = alert.alertTypeEnum == SupervisorAlertType.LOW_STOCK
                        val p = if (isLowStock) null else pilgrimMap[alert.pilgrimId]
                        SupervisorAlertCard(
                            alert = alert,
                            pilgrimConditions = p?.conditions.orEmpty(),
                            onResolve = { onResolveAlert(alert.id) },
                            onCallPilgrim = { p?.phone?.let { dialPhone(context, it) } },
                            hasPhone = !isLowStock && !p?.phone.isNullOrBlank(),
                            onOpenTarget = {
                                if (isLowStock) onOpenPharmacy() else onOpenPilgrimDetail(alert.pilgrimId)
                            }
                        )
                    }
                }

                if (showDoses) {
                    if (missed.isNotEmpty()) {
                        item { SectionHeaderRow("جرعات متأخرة / فائتة (${QafilahTime.toArabicDigits(missed.size)})") }
                        items(missed, key = { "m_${it.pilgrimId}_${it.medicationId}_${it.timeLabel}" }) { slot ->
                            val p = pilgrimMap[slot.pilgrimId]
                            DoseSlotCard(
                                slot = slot,
                                showPilgrimName = true,
                                onConfirm = { onConfirmDose(slot.pilgrimId, p?.linkedUserId.orEmpty(), slot.medicationId, slot.timeLabel) },
                                onUndo = { slot.log?.let { onUndoDose(it.id) } },
                                onCallPilgrim = { dialPhone(context, slot.pilgrimPhone) },
                                onOpenPilgrim = { onOpenPilgrimDetail(slot.pilgrimId) }
                            )
                        }
                    }

                    if (due.isNotEmpty()) {
                        item { SectionHeaderRow("جرعات مستحقة الآن (${QafilahTime.toArabicDigits(due.size)})") }
                        items(due, key = { "d_${it.pilgrimId}_${it.medicationId}_${it.timeLabel}" }) { slot ->
                            val p = pilgrimMap[slot.pilgrimId]
                            DoseSlotCard(
                                slot = slot,
                                showPilgrimName = true,
                                onConfirm = { onConfirmDose(slot.pilgrimId, p?.linkedUserId.orEmpty(), slot.medicationId, slot.timeLabel) },
                                onUndo = { slot.log?.let { onUndoDose(it.id) } },
                                onCallPilgrim = { dialPhone(context, slot.pilgrimPhone) },
                                onOpenPilgrim = { onOpenPilgrimDetail(slot.pilgrimId) }
                            )
                        }
                    }
                }

                val isVisibleEmpty = visibleOpenAlerts.isEmpty() && (!showDoses || (missed.isEmpty() && due.isEmpty()))
                if (isVisibleEmpty) {
                    item {
                        QafilahCard {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(
                                    Icons.Default.CheckCircle,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(20.dp)
                                )
                                Spacer(Modifier.width(8.dp))
                                Text(
                                    "لا توجد تنبيهات نشطة في هذا القسم حالياً.",
                                    style = MaterialTheme.typography.titleMedium,
                                    color = MaterialTheme.colorScheme.primary
                                )
                            }
                            Spacer(Modifier.height(4.dp))
                            Text(
                                "عند تغيّر الحالة الصحية لأي حاج أو تسجيل تأخره عن المجموعة أو اقتراب موعد جرعة دواء سيصل إشعار فوري هنا.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }

                if (resolvedAlerts.isNotEmpty()) {
                    item {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            SectionHeaderRow("سجل التنبيهات المعالجة (${QafilahTime.toArabicDigits(resolvedAlerts.size)})")
                            TextButton(
                                onClick = { showResolved = !showResolved },
                                modifier = Modifier.testTag("toggle_resolved_alerts_button")
                            ) {
                                Text(if (showResolved) "إخفاء" else "عرض")
                            }
                        }
                    }
                    if (showResolved) {
                        items(resolvedAlerts.take(25), key = { "res_${it.id}" }) { alert ->
                            val isLowStock = alert.alertTypeEnum == SupervisorAlertType.LOW_STOCK
                            val p = if (isLowStock) null else pilgrimMap[alert.pilgrimId]
                            SupervisorAlertCard(
                                alert = alert,
                                pilgrimConditions = p?.conditions.orEmpty(),
                                onResolve = null,
                                onCallPilgrim = { p?.phone?.let { dialPhone(context, it) } },
                                hasPhone = !isLowStock && !p?.phone.isNullOrBlank(),
                                onOpenTarget = {
                                    if (isLowStock) onOpenPharmacy() else onOpenPilgrimDetail(alert.pilgrimId)
                                }
                            )
                        }
                    }
                }

                item { Spacer(Modifier.height(72.dp)) }
            }
        }
    }

    if (showTriggerEmergency) {
        TriggerHealthEmergencyDialog(
            pilgrims = workspace.pilgrims,
            fixedPilgrim = null,
            onDismiss = { showTriggerEmergency = false },
            onConfirm = { pilgrim, reason ->
                showTriggerEmergency = false
                onTriggerEmergency(pilgrim, reason)
            }
        )
    }
}

@Composable
private fun SupervisorAlertCard(
    alert: SupervisorAlert,
    pilgrimConditions: String = "",
    onResolve: (() -> Unit)?,
    onCallPilgrim: () -> Unit,
    hasPhone: Boolean,
    onOpenTarget: () -> Unit
) {
    val isEmergency = alert.isEmergencyHealthAlert
    val isUrgent = !alert.resolved && alert.severityEnum == AlertSeverity.HIGH
    val isLowStock = alert.alertTypeEnum == SupervisorAlertType.LOW_STOCK
    val isDelay = alert.alertTypeEnum == SupervisorAlertType.GROUP_DELAY
    val accent = when {
        alert.resolved -> MaterialTheme.colorScheme.outline
        isUrgent || isEmergency -> MaterialTheme.colorScheme.error
        else -> MaterialTheme.colorScheme.secondary
    }
    val typeIcon = when {
        isEmergency -> Icons.Default.LocalHospital
        isLowStock -> Icons.Default.Inventory2
        isDelay -> Icons.Default.Schedule
        else -> Icons.Default.HealthAndSafety
    }
    val formattedTime = remember(alert.createdAt) {
        alert.createdAt?.toDate()?.let { date ->
            SimpleDateFormat("HH:mm", Locale("ar")).format(date)
        }.orEmpty()
    }

    QafilahCard(
        containerColor = if (isEmergency) MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.45f) else MaterialTheme.colorScheme.surface,
        borderColor = when {
            alert.resolved -> MaterialTheme.colorScheme.outline.copy(alpha = 0.78f)
            isEmergency -> MaterialTheme.colorScheme.error
            else -> accent.copy(alpha = 0.55f)
        }
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.weight(1f)
            ) {
                Surface(
                    shape = MaterialTheme.shapes.small,
                    color = accent.copy(alpha = 0.14f)
                ) {
                    Icon(
                        imageVector = typeIcon,
                        contentDescription = null,
                        tint = accent,
                        modifier = Modifier
                            .padding(6.dp)
                            .size(18.dp)
                    )
                }
                Spacer(Modifier.width(8.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        alert.title,
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold
                    )
                    if (formattedTime.isNotBlank() || alert.groupName.isNotBlank() || alert.roomNo.isNotBlank()) {
                        val meta = listOfNotNull(
                            alert.groupName.takeIf { it.isNotBlank() },
                            alert.roomNo.takeIf { it.isNotBlank() }?.let { "غرفة $it" },
                            formattedTime.takeIf { it.isNotBlank() }?.let { "الساعة $it" }
                        ).joinToString(" • ")
                        Text(
                            meta,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
            StatusBadge(
                label = if (alert.resolved) "تمت المعالجة" else alert.alertTypeEnum.arabicLabel,
                containerColor = accent.copy(alpha = 0.14f),
                contentColor = accent
            )
        }

        Spacer(Modifier.height(8.dp))
        Text(
            alert.message,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurface
        )
        if (isEmergency && pilgrimConditions.isNotBlank()) {
            Spacer(Modifier.height(6.dp))
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Icon(
                    imageVector = Icons.Default.Warning,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.error,
                    modifier = Modifier.size(14.dp)
                )
                Text(
                    text = "التاريخ المرضي: $pilgrimConditions",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.error
                )
            }
        }

        Spacer(Modifier.height(10.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            if (onResolve != null && !alert.resolved) {
                Button(
                    onClick = onResolve,
                    colors = if (isEmergency) {
                        ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.primary)
                    } else {
                        ButtonDefaults.buttonColors()
                    },
                    modifier = Modifier.testTag("resolve_alert_${alert.id}")
                ) {
                    Icon(Icons.Default.CheckCircle, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("تم التعامل")
                }
            }
            if (hasPhone) {
                OutlinedButton(
                    onClick = onCallPilgrim,
                    modifier = Modifier.testTag("call_alert_${alert.id}")
                ) {
                    Icon(Icons.Default.Call, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("اتصال")
                }
            }
            OutlinedButton(
                onClick = onOpenTarget,
                modifier = Modifier.testTag("open_pilgrim_alert_${alert.id}")
            ) {
                Icon(
                    imageVector = if (isLowStock) Icons.Default.LocalPharmacy else Icons.Default.Person,
                    contentDescription = null,
                    modifier = Modifier.size(16.dp)
                )
                Spacer(Modifier.width(4.dp))
                Text(if (isLowStock) "الصيدلية" else "الملف")
            }
        }
    }
}
