package com.example.ui.screens

import androidx.compose.foundation.Image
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Logout
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Campaign
import androidx.compose.material.icons.filled.DeleteSweep
import androidx.compose.material.icons.filled.DirectionsBus
import androidx.compose.material.icons.filled.GroupAdd
import androidx.compose.material.icons.filled.Groups
import androidx.compose.material.icons.filled.HealthAndSafety
import androidx.compose.material.icons.filled.MedicalServices
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material.icons.filled.People
import androidx.compose.material.icons.filled.PersonAdd
import androidx.compose.material.icons.filled.PhoneAndroid
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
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
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.model.DoseSlotState
import com.example.model.MovementKind
import com.example.model.QafilahCopy
import com.example.model.QafilahTime
import com.example.model.SupervisorWorkspace
import com.example.ui.components.DoseSlotCard
import com.example.ui.components.QafilahCard
import com.example.ui.components.SectionHeaderRow
import com.example.ui.components.StatMetricTile
import com.example.ui.components.StatusBadge
import com.example.ui.components.dialPhone
import com.example.ui.theme.QafilahTheme

@Composable
fun DashboardScreen(
    workspace: SupervisorWorkspace,
    supervisorUid: String,
    isBusy: Boolean,
    onOpenAssistant: () -> Unit,
    onOpenAlerts: () -> Unit,
    onOpenInstructions: () -> Unit,
    onOpenJoinPilgrim: () -> Unit,
    onOpenPilgrims: () -> Unit,
    onOpenNewPilgrim: () -> Unit,
    onOpenPilgrimDetail: (String) -> Unit,
    onOpenGroups: () -> Unit,
    onOpenTrip: () -> Unit,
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
    val unassignedCount = workspace.pilgrims.count { it.groupId.isBlank() }
    val alertCount = missed.size + due.size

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
            // Top Campaign Banner Card
            item {
                QafilahCard {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.Top
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = workspace.campaign.title.ifBlank { "قافلتي" },
                                style = MaterialTheme.typography.headlineLarge,
                                color = MaterialTheme.colorScheme.primary
                            )
                            Text(
                                text = "${QafilahTime.formatArabicDate(today)} • ${
                                    QafilahTime.tripDayLabel(workspace.campaign.startDate, workspace.campaign.days, today)
                                }",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            if (workspace.campaign.hotelName.isNotBlank()) {
                                Text(
                                    text = "الفندق: ${workspace.campaign.hotelName}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                        IconButton(
                            onClick = onSignOut,
                            modifier = Modifier
                                .size(48.dp)
                                .testTag("sign_out_button")
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.Logout,
                                contentDescription = "تسجيل الخروج",
                                tint = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }

                    if (workspace.pilgrims.isNotEmpty()) {
                        Spacer(Modifier.height(10.dp))
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            StatusBadge("${QafilahTime.toArabicDigits(menCount)} رجل")
                            StatusBadge("${QafilahTime.toArabicDigits(womenCount)} سيدة")
                            StatusBadge("${QafilahTime.toArabicDigits(over60Count)} فوق ٦٠")
                            if (unassignedCount > 0) {
                                StatusBadge(
                                    label = "${QafilahTime.toArabicDigits(unassignedCount)} بلا مجموعة",
                                    containerColor = QafilahTheme.extraColors.warningContainer,
                                    contentColor = QafilahTheme.extraColors.onWarning
                                )
                            }
                        }
                    }
                }
            }

            // AI Personal Assistant Highlight Card
            item {
                QafilahCard(
                    containerColor = MaterialTheme.colorScheme.primaryContainer,
                    borderColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.35f),
                    onClick = onOpenAssistant,
                    modifier = Modifier.testTag("dashboard_ai_assistant_card")
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = MaterialTheme.colorScheme.primary
                        ) {
                            Icon(
                                imageVector = Icons.Default.AutoAwesome,
                                contentDescription = "المساعد الشخصي الذكي",
                                tint = MaterialTheme.colorScheme.onPrimary,
                                modifier = Modifier
                                    .padding(10.dp)
                                    .size(24.dp)
                            )
                        }
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "المساعد الشخصي للمشرف",
                                style = MaterialTheme.typography.titleLarge,
                                color = MaterialTheme.colorScheme.onPrimaryContainer
                            )
                            Text(
                                text = "تحليل الحالات الحرجة، ملخص اليوم، وصياغة تعميمات الحجاج بالذكاء الاصطناعي.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.85f)
                            )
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

            // 4 Core Stat Tiles (2x2 Grid)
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
                            label = "تنبيهات الأدوية",
                            icon = Icons.Default.NotificationsActive,
                            tint = if (alertCount > 0) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary,
                            tintBg = if (alertCount > 0) MaterialTheme.colorScheme.errorContainer else MaterialTheme.colorScheme.primaryContainer,
                            onClick = onOpenAlerts,
                            modifier = Modifier.weight(1f)
                        )
                        StatMetricTile(
                            value = QafilahTime.toArabicDigits(upcoming3h.size),
                            label = "جرعات خلال ٣ ساعات",
                            icon = Icons.Default.Schedule,
                            onClick = onOpenAlerts,
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            }

            // Quick Actions Row
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedButton(
                        onClick = onOpenInstructions,
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .testTag("quick_instructions_button")
                    ) {
                        Icon(Icons.Default.Campaign, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("التعليمات (${QafilahTime.toArabicDigits(workspace.instructions.size)})")
                    }
                    OutlinedButton(
                        onClick = onOpenJoinPilgrim,
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .testTag("quick_join_pilgrim_button")
                    ) {
                        Icon(Icons.Default.PhoneAndroid, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("أنا حاج (ربط)")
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
                    items = (missed + due).take(6),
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
                            upcoming3h.take(5).forEach { slot ->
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
                                    StatusBadge(label = QafilahTime.formatRelativeMinutes(slot.minutesDelta))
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
                            workspace.groups.forEach { grp ->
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
                                    StatusBadge(label = "${QafilahTime.toArabicDigits(count)} حاج")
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
                        TextButton(onClick = onOpenTrip) { Text("جدول الرحلة") }
                    }
                )
            }
            item {
                if (todayMoves.isEmpty()) {
                    QafilahCard(onClick = onOpenTrip) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Icon(Icons.Default.DirectionsBus, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                            Text(
                                "لا توجد تحركات مسجلة لليوم. اضغط لفتح جدول الرحلة وتوليد خطة التمتع.",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                } else {
                    QafilahCard {
                        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            todayMoves.forEach { move ->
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
                                        StatusBadge(label = QafilahTime.formatArabic12h(move.timeLabel))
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
                        containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f)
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

            item { Spacer(Modifier.height(16.dp)) }
        }
    }
}
