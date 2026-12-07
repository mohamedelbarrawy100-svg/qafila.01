package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.example.model.DoseSlotState
import com.example.model.QafilahCopy
import com.example.model.QafilahTime
import com.example.model.SupervisorWorkspace
import com.example.ui.components.DoseSlotCard
import com.example.ui.components.QafilahCard
import com.example.ui.components.SectionHeaderRow
import com.example.ui.components.SubScreenTopBar
import com.example.ui.components.dialPhone

@Composable
fun AlertsScreen(
    workspace: SupervisorWorkspace,
    onBack: () -> Unit,
    onOpenPilgrimDetail: (String) -> Unit,
    onConfirmDose: (pilgrimId: String, linkedUserId: String, medId: String, timeLabel: String) -> Unit,
    onUndoDose: (logId: String) -> Unit
) {
    BackHandler(onBack = onBack)

    val context = LocalContext.current
    val today = QafilahTime.todayRiyadh()
    val slots = remember(workspace, today) { QafilahCopy.buildDoseSlots(workspace, today) }
    val missed = remember(slots) { slots.filter { it.state == DoseSlotState.MISSED } }
    val due = remember(slots) { slots.filter { it.state == DoseSlotState.DUE } }
    val pilgrimMap = remember(workspace.pilgrims) { workspace.pilgrims.associateBy { it.id } }

    Column(modifier = Modifier.fillMaxSize()) {
        SubScreenTopBar(
            title = "تنبيهات الأدوية",
            subtitle = "فائتة: ${QafilahTime.toArabicDigits(missed.size)} • مستحقة الآن: ${QafilahTime.toArabicDigits(due.size)}",
            onBack = onBack
        )

        Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
            LazyColumn(
                modifier = Modifier
                    .widthIn(max = 840.dp)
                    .fillMaxSize(),
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                if (missed.isEmpty() && due.isEmpty()) {
                    item {
                        QafilahCard {
                            Text(
                                "الحمد لله — لا توجد أي جرعات فائتة أو متأخرة حالياً.",
                                style = MaterialTheme.typography.titleMedium,
                                color = MaterialTheme.colorScheme.primary
                            )
                            Spacer(Modifier.height(4.dp))
                            Text(
                                "تظهر هنا الجرعات قبل موعدها بـ ٢٠ دقيقة أو بعد تأخرها بـ ٣٥ دقيقة تلقائياً.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                } else {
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
            }
        }
    }
}
