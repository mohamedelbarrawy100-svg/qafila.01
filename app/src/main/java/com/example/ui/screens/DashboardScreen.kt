package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Logout
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material.icons.filled.Campaign
import androidx.compose.material.icons.filled.DeleteSweep
import androidx.compose.material.icons.filled.DirectionsBus
import androidx.compose.material.icons.filled.Groups
import androidx.compose.material.icons.filled.HealthAndSafety
import androidx.compose.material.icons.filled.Inventory2
import androidx.compose.material.icons.filled.Map
import androidx.compose.material.icons.filled.MedicalServices
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.Mosque
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material.icons.filled.People
import androidx.compose.material.icons.filled.PersonAdd
import androidx.compose.material.icons.filled.PictureAsPdf
import androidx.compose.material.icons.filled.QrCodeScanner
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.model.DoseSlotState
import com.example.model.MovementKind
import com.example.model.QafilahCopy
import com.example.model.QafilahTime
import com.example.model.ReportType
import com.example.model.SupervisorWorkspace
import com.example.ui.components.DoseSlotCard
import com.example.ui.components.QafilahCard
import com.example.ui.components.ReportExportIconButton
import com.example.ui.components.SectionHeaderRow
import com.example.ui.components.StatMetricTile
import com.example.ui.components.StatusBadge
import com.example.ui.components.dialPhone
import com.example.ui.theme.QafilahTheme

private enum class DockTone { PRIMARY_HERO, GREEN, SAND_GOLD, ALERT }

private data class QuickDockAction(
    val label: String,
    val icon: ImageVector,
    val badge: String? = null,
    val tone: DockTone = DockTone.GREEN,
    val testTag: String,
    val onClick: () -> Unit
)

@Composable
fun DashboardScreen(
    workspace: SupervisorWorkspace,
    supervisorUid: String,
    isBusy: Boolean,
    onOpenVoiceCommand: () -> Unit = {},
    onOpenAiCapture: (String) -> Unit = {},
    onOpenSuppliesArchive: () -> Unit = {},
    onOpenAssistant: () -> Unit,
    onOpenAlerts: () -> Unit,
    onOpenInstructions: () -> Unit,
    onOpenJoinPilgrim: () -> Unit,
    onOpenPilgrims: () -> Unit,
    onOpenNewPilgrim: () -> Unit,
    onOpenPilgrimDetail: (String) -> Unit,
    onOpenGroups: () -> Unit,
    onOpenPharmacy: () -> Unit = {},
    onOpenMashaaerMap: () -> Unit = {},
    onOpenRituals: () -> Unit,
    onOpenReport: (ReportType) -> Unit,
    onOpenSettings: () -> Unit = {},
    onConfirmDose: (pilgrimId: String, linkedUserId: String, medId: String, timeLabel: String) -> Unit,
    onUndoDose: (logId: String) -> Unit,
    onLoadDemo: () -> Unit,
    onClearDemo: () -> Unit,
    onSignOut: () -> Unit
) {
    val context = LocalContext.current
    val today = QafilahTime.todayRiyadh()
    val nowMin = QafilahTime.nowMinutesRiyadh()

    val slots = remember(workspace, today, nowMin) {
        QafilahCopy.buildDoseSlots(workspace, today, nowMin)
    }
    val missed = remember(slots) { slots.filter { it.state == DoseSlotState.MISSED } }
    val due = remember(slots) { slots.filter { it.state == DoseSlotState.DUE } }
    val upcoming3h = remember(slots) {
        slots.filter {
            it.state == DoseSlotState.UPCOMING && kotlin.math.abs(it.minutesDelta) <= QafilahTime.UPCOMING_HORIZON_MIN
        }.sortedBy { it.timeLabel }
    }
    val todayMoves = remember(workspace.movements, today) {
        workspace.movements.filter { it.day == today }.sortedBy { it.timeLabel }
    }
    val pilgrimMap = remember(workspace.pilgrims) { workspace.pilgrims.associateBy { it.id } }

    val menCount = workspace.pilgrims.count { it.gender == "male" }
    val womenCount = workspace.pilgrims.count { it.gender == "female" }
    val over60Count = workspace.pilgrims.count { it.age >= 60 }
    val careCount = workspace.pilgrims.count { it.healthStatus == "needs_care" }
    val delayedCount = workspace.pilgrims.count { it.delayStatus == "delayed" }
    val openSupervisorAlerts = remember(workspace.alerts) { workspace.alerts.filter { !it.resolved } }
    val alertCount = openSupervisorAlerts.size + missed.size + due.size
    val ritualsDoneCount = remember(workspace.ritualSteps) {
        val map = workspace.ritualSteps.associateBy { it.stepKey }
        QafilahCopy.HAJJ_RITUALS_GUIDE.count { map[it.key]?.completed == true }
    }

    val lowStockCount = remember(workspace.medInventory) {
        workspace.medInventory.count { it.isOutOfStock || it.isLowStock }
    }
    val pharmacyBadgeCount = lowStockCount + missed.size + due.size

    val totalArchiveAndSupplies = workspace.supplyItems.count { !it.isArchived } + workspace.aiCaptureArchives.size

    val quickDockActions = remember(
        workspace.pilgrims.size,
        workspace.instructions.size,
        workspace.medInventory.size,
        pharmacyBadgeCount,
        totalArchiveAndSupplies,
        alertCount,
        ritualsDoneCount
    ) {
        listOf(
            QuickDockAction(
                label = "أمر صوتي",
                icon = Icons.Default.Mic,
                tone = DockTone.PRIMARY_HERO,
                testTag = "quick_voice_command_tile",
                onClick = onOpenVoiceCommand
            ),
            QuickDockAction(
                label = "عدسة وصوت AI",
                icon = Icons.Default.CameraAlt,
                tone = DockTone.GREEN,
                testTag = "quick_ai_capture_tile",
                onClick = { onOpenAiCapture("image") }
            ),
            QuickDockAction(
                label = "المساعد",
                icon = Icons.Default.AutoAwesome,
                tone = DockTone.GREEN,
                testTag = "dashboard_ai_assistant_card",
                onClick = onOpenAssistant
            ),
            QuickDockAction(
                label = "خريطة المشاعر",
                icon = Icons.Default.Map,
                tone = DockTone.GREEN,
                testTag = "quick_mashaaer_map_tile",
                onClick = onOpenMashaaerMap
            ),
            QuickDockAction(
                label = "الأدوية",
                icon = Icons.Default.MedicalServices,
                badge = if (pharmacyBadgeCount > 0) QafilahTime.toArabicDigits(pharmacyBadgeCount)
                else if (workspace.medInventory.isNotEmpty()) QafilahTime.toArabicDigits(workspace.medInventory.size)
                else null,
                tone = if (lowStockCount > 0 || missed.isNotEmpty()) DockTone.ALERT else DockTone.GREEN,
                testTag = "quick_pharmacy_tile",
                onClick = onOpenPharmacy
            ),
            QuickDockAction(
                label = "العهدة والأرشيف",
                icon = Icons.Default.Inventory2,
                badge = if (totalArchiveAndSupplies > 0) QafilahTime.toArabicDigits(totalArchiveAndSupplies) else null,
                tone = DockTone.SAND_GOLD,
                testTag = "quick_supplies_archive_tile",
                onClick = onOpenSuppliesArchive
            ),
            QuickDockAction(
                label = "الحجاج",
                icon = Icons.Default.People,
                badge = if (workspace.pilgrims.isNotEmpty()) QafilahTime.toArabicDigits(workspace.pilgrims.size) else null,
                tone = DockTone.GREEN,
                testTag = "quick_pilgrims_tile",
                onClick = onOpenPilgrims
            ),
            QuickDockAction(
                label = "التنبيهات",
                icon = Icons.Default.NotificationsActive,
                badge = if (alertCount > 0) QafilahTime.toArabicDigits(alertCount) else null,
                tone = if (alertCount > 0) DockTone.ALERT else DockTone.SAND_GOLD,
                testTag = "quick_alerts_tile",
                onClick = onOpenAlerts
            ),
            QuickDockAction(
                label = "التعليمات",
                icon = Icons.Default.Campaign,
                badge = if (workspace.instructions.isNotEmpty()) QafilahTime.toArabicDigits(workspace.instructions.size) else null,
                tone = DockTone.SAND_GOLD,
                testTag = "quick_instructions_button",
                onClick = onOpenInstructions
            ),
            QuickDockAction(
                label = "الربط QR",
                icon = Icons.Default.QrCodeScanner,
                tone = DockTone.SAND_GOLD,
                testTag = "quick_join_pilgrim_button",
                onClick = onOpenJoinPilgrim
            ),
            QuickDockAction(
                label = "المناسك",
                icon = Icons.Default.Mosque,
                badge = "${QafilahTime.toArabicDigits(ritualsDoneCount)}/${QafilahTime.toArabicDigits(QafilahCopy.HAJJ_RITUALS_GUIDE.size)}",
                tone = DockTone.GREEN,
                testTag = "quick_rituals_tile",
                onClick = onOpenRituals
            ),
            QuickDockAction(
                label = "تقرير PDF",
                icon = Icons.Default.PictureAsPdf,
                tone = DockTone.SAND_GOLD,
                testTag = "quick_report_tile",
                onClick = { onOpenReport(ReportType.CAMPAIGN) }
            ),
            QuickDockAction(
                label = "الإعدادات",
                icon = Icons.Default.Settings,
                tone = DockTone.GREEN,
                testTag = "quick_settings_tile",
                onClick = onOpenSettings
            )
        )
    }

    Box(
        modifier = Modifier.fillMaxSize(),
        contentAlignment = Alignment.TopCenter
    ) {
        LazyColumn(
            modifier = Modifier
                .widthIn(max = 840.dp)
                .fillMaxSize(),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            // Deep Haramain Green Campaign Hero Card (الأخضر الغامق + الأبيض + البيج)
            item {
                QafilahCard(
                    containerColor = QafilahTheme.extraColors.deepGreenBanner,
                    borderColor = QafilahTheme.extraColors.deepGreenBanner
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.Top
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = workspace.campaign.title.ifBlank { "قافلتي" },
                                style = MaterialTheme.typography.headlineLarge,
                                color = Color.White
                            )
                            Text(
                                text = "${QafilahTime.formatArabicDate(today)} • ${
                                    QafilahTime.tripDayLabel(workspace.campaign.startDate, workspace.campaign.days, today)
                                }",
                                style = MaterialTheme.typography.bodyMedium,
                                color = Color(0xFFEBE1CD)
                            )
                            if (workspace.campaign.hotelName.isNotBlank()) {
                                Text(
                                    text = "الفندق: ${workspace.campaign.hotelName}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = Color(0xFFDCD0B8)
                                )
                            }
                        }
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Surface(
                                shape = RoundedCornerShape(10.dp),
                                color = Color.White.copy(alpha = 0.14f),
                                border = BorderStroke(1.dp, Color.White.copy(alpha = 0.22f))
                            ) {
                                IconButton(
                                    onClick = onOpenSettings,
                                    modifier = Modifier
                                        .size(48.dp)
                                        .testTag("dashboard_settings_button")
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.Settings,
                                        contentDescription = "الإعدادات والتخصيص",
                                        tint = Color.White,
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                            }
                            Surface(
                                shape = RoundedCornerShape(10.dp),
                                color = Color.White.copy(alpha = 0.14f),
                                border = BorderStroke(1.dp, Color.White.copy(alpha = 0.22f))
                            ) {
                                IconButton(
                                    onClick = { onOpenReport(ReportType.CAMPAIGN) },
                                    modifier = Modifier
                                        .size(48.dp)
                                        .testTag("dashboard_report_button")
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.PictureAsPdf,
                                        contentDescription = "تقارير PDF والطباعة",
                                        tint = Color(0xFFF4ECDA),
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                            }
                            Surface(
                                shape = RoundedCornerShape(10.dp),
                                color = Color.White.copy(alpha = 0.14f),
                                border = BorderStroke(1.dp, Color.White.copy(alpha = 0.22f))
                            ) {
                                IconButton(
                                    onClick = onSignOut,
                                    modifier = Modifier
                                        .size(48.dp)
                                        .testTag("sign_out_button")
                                ) {
                                    Icon(
                                        imageVector = Icons.AutoMirrored.Filled.Logout,
                                        contentDescription = "تسجيل الخروج",
                                        tint = Color.White,
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                            }
                        }
                    }

                    if (workspace.pilgrims.isNotEmpty()) {
                        Spacer(Modifier.height(10.dp))
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            StatusBadge(
                                label = "${QafilahTime.toArabicDigits(menCount)} رجل",
                                containerColor = Color.White.copy(alpha = 0.16f),
                                contentColor = Color.White
                            )
                            StatusBadge(
                                label = "${QafilahTime.toArabicDigits(womenCount)} سيدة",
                                containerColor = Color.White.copy(alpha = 0.16f),
                                contentColor = Color.White
                            )
                            StatusBadge(
                                label = "${QafilahTime.toArabicDigits(over60Count)} فوق ٦٠",
                                containerColor = Color(0xFFF4ECDA),
                                contentColor = Color(0xFF073122)
                            )
                        }
                    }
                }
            }

            // Streamlined Quick-Access Strip (شريط الوصول السريع)
            item {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "شريط الوصول السريع",
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onBackground
                        )
                        Text(
                            text = "اسحب للمزيد ←",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        quickDockActions.forEach { action ->
                            QuickAccessTile(action = action)
                        }
                    }
                }
            }

            // Empty Workspace Onboarding Card
            if (workspace.pilgrims.isEmpty()) {
                item {
                    QafilahCard {
                        Image(
                            painter = painterResource(id = R.drawable.img_qafilah_hero),
                            contentDescription = "بدء إعداد قافلة الحج",
                            contentScale = ContentScale.Crop,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(130.dp)
                                .clip(RoundedCornerShape(14.dp))
                        )
                        Spacer(Modifier.height(12.dp))
                        Text(
                            text = "ابدأ بتجهيز قافلتك الآن",
                            style = MaterialTheme.typography.headlineSmall
                        )
                        Spacer(Modifier.height(4.dp))
                        Text(
                            text = "أضف أول حاج يدوياً، أو حمّل ١٠ حجاج تجريبيين بأدويتهم وتحركاتهم لتجربة لوحة المتابعة فوراً.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Spacer(Modifier.height(14.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Button(
                                onClick = onOpenNewPilgrim,
                                modifier = Modifier
                                    .weight(1f)
                                    .height(48.dp)
                                    .testTag("empty_add_pilgrim_button")
                            ) {
                                Icon(Icons.Default.PersonAdd, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("إضافة حاج")
                            }
                            OutlinedButton(
                                onClick = onLoadDemo,
                                enabled = !isBusy,
                                modifier = Modifier
                                    .weight(1f)
                                    .height(48.dp)
                                    .testTag("load_demo_button")
                            ) {
                                Text("بيانات توضيحية")
                            }
                        }
                    }
                }
            }

            // Core Status Metrics (2x2 Unified Cards Grid)
            item {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        StatMetricTile(
                            value = QafilahTime.toArabicDigits(workspace.pilgrims.size),
                            label = "إجمالي الحجاج",
                            icon = Icons.Default.People,
                            onClick = onOpenPilgrims,
                            modifier = Modifier.weight(1f)
                        )
                        StatMetricTile(
                            value = QafilahTime.toArabicDigits(careCount),
                            label = "رعاية خاصة",
                            icon = Icons.Default.HealthAndSafety,
                            tint = QafilahTheme.extraColors.onWarning,
                            tintBg = QafilahTheme.extraColors.warningContainer,
                            onClick = onOpenPilgrims,
                            modifier = Modifier.weight(1f)
                        )
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        StatMetricTile(
                            value = QafilahTime.toArabicDigits(alertCount),
                            label = if (delayedCount > 0) "تنبيهات (${QafilahTime.toArabicDigits(delayedCount)} تأخر)" else "التنبيهات الحية",
                            icon = Icons.Default.NotificationsActive,
                            tint = if (alertCount > 0) MaterialTheme.colorScheme.error else QafilahTheme.extraColors.sacredGold,
                            tintBg = if (alertCount > 0) MaterialTheme.colorScheme.errorContainer else QafilahTheme.extraColors.sacredGoldContainer,
                            onClick = onOpenAlerts,
                            modifier = Modifier.weight(1f)
                        )
                        StatMetricTile(
                            value = "${QafilahTime.toArabicDigits(ritualsDoneCount)}/${QafilahTime.toArabicDigits(QafilahCopy.HAJJ_RITUALS_GUIDE.size)}",
                            label = "مناسك الحج",
                            icon = Icons.Default.Mosque,
                            tint = MaterialTheme.colorScheme.primary,
                            tintBg = MaterialTheme.colorScheme.primaryContainer,
                            onClick = onOpenRituals,
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            }

            if (openSupervisorAlerts.isNotEmpty()) {
                item {
                    val prioritizedAlerts = remember(openSupervisorAlerts) {
                        openSupervisorAlerts.sortedByDescending { it.isEmergencyHealthAlert }
                    }
                    val topAlert = prioritizedAlerts.first()
                    val emergencyCount = prioritizedAlerts.count { it.isEmergencyHealthAlert }
                    val topPilgrim = pilgrimMap[topAlert.pilgrimId]
                    QafilahCard(
                        containerColor = MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.92f),
                        borderColor = MaterialTheme.colorScheme.error.copy(alpha = if (emergencyCount > 0) 0.75f else 0.4f),
                        onClick = onOpenAlerts
                    ) {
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
                                    Icons.Default.NotificationsActive,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.error,
                                    modifier = Modifier.size(20.dp)
                                )
                                Column {
                                    Text(
                                        text = if (emergencyCount > 0) {
                                            "${QafilahTime.toArabicDigits(emergencyCount)} نداء طوارئ صحي عاجل"
                                        } else {
                                            "${QafilahTime.toArabicDigits(openSupervisorAlerts.size)} تنبيه فوري للمشرف"
                                        },
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.Bold,
                                        color = MaterialTheme.colorScheme.error
                                    )
                                    Text(
                                        topAlert.title,
                                        style = MaterialTheme.typography.bodySmall,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    if (topAlert.isEmergencyHealthAlert && !topPilgrim?.conditions.isNullOrBlank()) {
                                        Text(
                                            "التاريخ المرضي: ${topPilgrim!!.conditions}",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.error,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                }
                            }
                            if (topAlert.isEmergencyHealthAlert && !topPilgrim?.phone.isNullOrBlank()) {
                                TextButton(onClick = { dialPhone(context, topPilgrim!!.phone) }) {
                                    Text("اتصال")
                                }
                            }
                            if (topAlert.isEmergencyHealthAlert && topAlert.pilgrimId.isNotBlank()) {
                                TextButton(onClick = { onOpenPilgrimDetail(topAlert.pilgrimId) }) {
                                    Text("الملف")
                                }
                            } else {
                                TextButton(onClick = onOpenAlerts) {
                                    Text("معالجة")
                                }
                            }
                        }
                    }
                }
            }

            // Missed & Due Doses Section
            if (missed.isNotEmpty() || due.isNotEmpty()) {
                item {
                    SectionHeaderRow(
                        title = "جرعات تحتاج متابعة الآن (${QafilahTime.toArabicDigits(alertCount)})",
                        trailing = {
                            TextButton(onClick = onOpenAlerts) {
                                Text("عرض الكل")
                            }
                        }
                    )
                }
                items(
                    items = (missed + due).take(4),
                    key = { "${it.pilgrimId}_${it.medicationId}_${it.timeLabel}" }
                ) { slot ->
                    val pilgrim = pilgrimMap[slot.pilgrimId]
                    DoseSlotCard(
                        slot = slot,
                        showPilgrimName = true,
                        onConfirm = {
                            onConfirmDose(
                                slot.pilgrimId,
                                pilgrim?.linkedUserId.orEmpty(),
                                slot.medicationId,
                                slot.timeLabel
                            )
                        },
                        onUndo = {
                            slot.log?.let { onUndoDose(it.id) }
                        },
                        onCallPilgrim = { dialPhone(context, slot.pilgrimPhone) },
                        onOpenPilgrim = { onOpenPilgrimDetail(slot.pilgrimId) }
                    )
                }
            }

            // Upcoming 3 Hours Medications
            if (upcoming3h.isNotEmpty()) {
                item {
                    SectionHeaderRow(title = "جرعات قادمة خلال ٣ ساعات")
                }
                item {
                    QafilahCard {
                        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            upcoming3h.take(4).forEachIndexed { idx, slot ->
                                if (idx > 0) {
                                    HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.6f))
                                }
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
                                            Icons.Default.MedicalServices,
                                            contentDescription = null,
                                            tint = MaterialTheme.colorScheme.primary,
                                            modifier = Modifier.size(18.dp)
                                        )
                                        Column {
                                            Text(slot.pilgrimName, style = MaterialTheme.typography.titleSmall)
                                            Text(
                                                "${slot.medName} • ${QafilahTime.formatArabic12h(slot.timeLabel)}",
                                                style = MaterialTheme.typography.bodySmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                        }
                                    }
                                    StatusBadge(
                                        label = QafilahTime.formatRelativeMinutes(slot.minutesDelta),
                                        containerColor = QafilahTheme.extraColors.beigePanel,
                                        contentColor = MaterialTheme.colorScheme.onSurface
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // Groups Overview
            if (workspace.groups.isNotEmpty()) {
                item {
                    SectionHeaderRow(
                        title = "المجموعات والعمرة",
                        trailing = {
                            TextButton(onClick = onOpenGroups) { Text("إدارة") }
                        }
                    )
                }
                item {
                    QafilahCard {
                        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            workspace.groups.forEachIndexed { idx, grp ->
                                if (idx > 0) {
                                    HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.6f))
                                }
                                val count = workspace.pilgrims.count { it.groupId == grp.id }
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
                                            Icons.Default.Groups,
                                            contentDescription = null,
                                            tint = MaterialTheme.colorScheme.primary,
                                            modifier = Modifier.size(18.dp)
                                        )
                                        Column {
                                            Text(grp.name, style = MaterialTheme.typography.titleSmall)
                                            val schedule = if (grp.umrahDate.isNotBlank()) {
                                                "العمرة: ${QafilahTime.formatArabicShortDate(grp.umrahDate)} ${
                                                    if (grp.umrahTime.isNotBlank()) QafilahTime.formatArabic12h(grp.umrahTime) else ""
                                                }"
                                            } else {
                                                "لم يُحدد موعد العمرة بعد"
                                            }
                                            Text(
                                                schedule,
                                                style = MaterialTheme.typography.bodySmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                        }
                                    }
                                    StatusBadge(
                                        label = "${QafilahTime.toArabicDigits(count)} حاج",
                                        containerColor = MaterialTheme.colorScheme.primaryContainer,
                                        contentColor = MaterialTheme.colorScheme.primary
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // Today's Movements
            item {
                SectionHeaderRow(
                    title = "تحركات اليوم",
                    trailing = {
                        TextButton(onClick = onOpenRituals) { Text("المناسك والجدول") }
                    }
                )
            }
            item {
                if (todayMoves.isEmpty()) {
                    QafilahCard(
                        containerColor = QafilahTheme.extraColors.beigePanel.copy(alpha = 0.85f),
                        onClick = onOpenRituals
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Icon(Icons.Default.DirectionsBus, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                            Text(
                                "لا توجد تحركات مسجلة لليوم. اضغط لفتح جدول المناسك والتحركات.",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                } else {
                    QafilahCard {
                        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            todayMoves.forEachIndexed { idx, move ->
                                if (idx > 0) {
                                    HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.6f))
                                }
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(move.title, style = MaterialTheme.typography.titleSmall)
                                        Text(
                                            "${move.place.ifBlank { "—" }} • ${MovementKind.fromWire(move.kind).arabicLabel}",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                    if (move.timeLabel.isNotBlank()) {
                                        StatusBadge(
                                            label = QafilahTime.formatArabic12h(move.timeLabel),
                                            containerColor = QafilahTheme.extraColors.beigePanel,
                                            contentColor = MaterialTheme.colorScheme.onSurface
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // Clear Demo Bar if Demo Data Exists
            if (workspace.hasDemoData) {
                item {
                    QafilahCard(
                        containerColor = QafilahTheme.extraColors.beigePanel.copy(alpha = 0.92f)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text("توجد بيانات توضيحية", style = MaterialTheme.typography.titleSmall)
                                Text(
                                    "يمكنك حذفها عند إدخال بيانات قافلتك الحقيقية.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            TextButton(
                                onClick = onClearDemo,
                                enabled = !isBusy,
                                colors = ButtonDefaults.textButtonColors(contentColor = MaterialTheme.colorScheme.error),
                                modifier = Modifier.testTag("clear_demo_button")
                            ) {
                                Icon(Icons.Default.DeleteSweep, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(4.dp))
                                Text("مسح التجريبي")
                            }
                        }
                    }
                }
            }

            item { Spacer(Modifier.height(84.dp)) }
        }
    }
}

@Composable
private fun QuickAccessTile(action: QuickDockAction) {
    val bgColor = when (action.tone) {
        DockTone.PRIMARY_HERO -> MaterialTheme.colorScheme.primary
        DockTone.ALERT -> MaterialTheme.colorScheme.errorContainer
        DockTone.GREEN, DockTone.SAND_GOLD -> MaterialTheme.colorScheme.surface
    }
    val borderColor = when (action.tone) {
        DockTone.PRIMARY_HERO -> MaterialTheme.colorScheme.primary
        DockTone.ALERT -> MaterialTheme.colorScheme.error.copy(alpha = 0.4f)
        DockTone.GREEN, DockTone.SAND_GOLD -> MaterialTheme.colorScheme.outline
    }
    val iconContainer = when (action.tone) {
        DockTone.PRIMARY_HERO -> Color.White.copy(alpha = 0.18f)
        DockTone.ALERT -> MaterialTheme.colorScheme.error.copy(alpha = 0.12f)
        DockTone.GREEN -> MaterialTheme.colorScheme.primaryContainer
        DockTone.SAND_GOLD -> QafilahTheme.extraColors.sacredGoldContainer
    }
    val iconTint = when (action.tone) {
        DockTone.PRIMARY_HERO -> MaterialTheme.colorScheme.onPrimary
        DockTone.ALERT -> MaterialTheme.colorScheme.error
        DockTone.GREEN -> MaterialTheme.colorScheme.primary
        DockTone.SAND_GOLD -> QafilahTheme.extraColors.sacredGold
    }
    val labelColor = when (action.tone) {
        DockTone.PRIMARY_HERO -> MaterialTheme.colorScheme.onPrimary
        DockTone.ALERT -> MaterialTheme.colorScheme.error
        DockTone.GREEN, DockTone.SAND_GOLD -> MaterialTheme.colorScheme.onSurface
    }

    Surface(
        onClick = action.onClick,
        shape = RoundedCornerShape(14.dp),
        color = bgColor,
        border = BorderStroke(1.dp, borderColor),
        tonalElevation = 0.dp,
        shadowElevation = 1.dp,
        modifier = Modifier
            .width(78.dp)
            .testTag(action.testTag)
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 6.dp, vertical = 9.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(5.dp)
        ) {
            Box(contentAlignment = Alignment.TopEnd) {
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = iconContainer
                ) {
                    Icon(
                        imageVector = action.icon,
                        contentDescription = action.label,
                        tint = iconTint,
                        modifier = Modifier
                            .padding(7.dp)
                            .size(17.dp)
                    )
                }
            }
            Text(
                text = action.label,
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.SemiBold,
                color = labelColor,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                textAlign = TextAlign.Center
            )
            if (!action.badge.isNullOrBlank()) {
                Surface(
                    shape = RoundedCornerShape(999.dp),
                    color = when (action.tone) {
                        DockTone.PRIMARY_HERO -> Color.White.copy(alpha = 0.2f)
                        DockTone.ALERT -> MaterialTheme.colorScheme.error
                        DockTone.GREEN -> MaterialTheme.colorScheme.primaryContainer
                        DockTone.SAND_GOLD -> QafilahTheme.extraColors.sacredGoldContainer
                    }
                ) {
                    Text(
                        text = action.badge,
                        style = MaterialTheme.typography.labelSmall,
                        color = when (action.tone) {
                            DockTone.PRIMARY_HERO -> MaterialTheme.colorScheme.onPrimary
                            DockTone.ALERT -> MaterialTheme.colorScheme.onError
                            DockTone.GREEN -> MaterialTheme.colorScheme.primary
                            DockTone.SAND_GOLD -> QafilahTheme.extraColors.sacredGold
                        },
                        maxLines = 1,
                        modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp)
                    )
                }
            } else {
                Spacer(Modifier.height(18.dp))
            }
        }
    }
}
