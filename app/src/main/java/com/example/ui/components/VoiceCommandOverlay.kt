package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.model.AiCommandType
import com.example.model.HealthStatus
import com.example.model.PendingAiAction
import com.example.model.Pilgrim
import com.example.ui.theme.QafilahTheme
import com.example.viewmodel.VoiceCommandOverlayState

@Composable
fun VoiceCommandQuickOverlay(
    state: VoiceCommandOverlayState,
    onConfirm: () -> Unit,
    onCancel: () -> Unit,
    onOpenInAssistant: () -> Unit,
    onDismissError: () -> Unit,
    modifier: Modifier = Modifier
) {
    when (state) {
        VoiceCommandOverlayState.Idle -> Unit

        is VoiceCommandOverlayState.Processing -> {
            Surface(
                shape = RoundedCornerShape(18.dp),
                color = MaterialTheme.colorScheme.surface,
                border = BorderStroke(1.5.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.55f)),
                shadowElevation = 6.dp,
                modifier = modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 12.dp)
                    .testTag("voice_processing_banner")
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(22.dp),
                        strokeWidth = 2.5.dp
                    )
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "جاري تنفيذ الأمر الصوتي فوراً...",
                            style = MaterialTheme.typography.titleSmall,
                            color = MaterialTheme.colorScheme.primary
                        )
                        Text(
                            text = state.partialReply.ifBlank { state.spokenText },
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    Icon(
                        imageVector = Icons.Default.Mic,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }
        }

        is VoiceCommandOverlayState.NeedsConfirmation -> {
            val changeLines = buildVoiceActionChangeLines(
                action = state.action,
                matchedPilgrim = state.matchedPilgrim,
                matchedGroupName = state.matchedGroupName
            )
            AlertDialog(
                onDismissRequest = onCancel,
                icon = {
                    Icon(
                        imageVector = if (state.action.commandType == AiCommandType.UPDATE_PILGRIM) {
                            Icons.Default.Edit
                        } else {
                            Icons.Default.AutoAwesome
                        },
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary
                    )
                },
                title = {
                    Text(
                        text = state.action.summaryArabic,
                        style = MaterialTheme.typography.titleLarge
                    )
                },
                text = {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .verticalScroll(rememberScrollState()),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = QafilahTheme.extraColors.beigePanel,
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
                        ) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(10.dp),
                                verticalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Text(
                                    text = "الأمر الصوتي:",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                Text(
                                    text = state.spokenText,
                                    style = MaterialTheme.typography.bodyMedium,
                                    fontWeight = FontWeight.Medium
                                )
                            }
                        }

                        if (state.matchedPilgrim != null) {
                            StatusBadge(
                                label = "الحاج المطابق: ${state.matchedPilgrim.fullName}",
                                containerColor = MaterialTheme.colorScheme.primaryContainer,
                                contentColor = MaterialTheme.colorScheme.primary
                            )
                        }

                        if (changeLines.isNotEmpty()) {
                            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                changeLines.forEach { line ->
                                    Surface(
                                        shape = RoundedCornerShape(10.dp),
                                        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.65f)
                                    ) {
                                        Text(
                                            text = line,
                                            style = MaterialTheme.typography.bodySmall,
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .padding(horizontal = 10.dp, vertical = 7.dp)
                                        )
                                    }
                                }
                            }
                        } else if (state.replyText.isNotBlank()) {
                            Text(
                                text = state.replyText,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }

                        TextButton(
                            onClick = onOpenInAssistant,
                            modifier = Modifier
                                .align(Alignment.End)
                                .testTag("voice_overlay_open_assistant_button")
                        ) {
                            Text("عرض التفاصيل في المساعد")
                        }
                    }
                },
                confirmButton = {
                    Button(
                        onClick = onConfirm,
                        modifier = Modifier
                            .height(48.dp)
                            .testTag("voice_overlay_confirm_button")
                    ) {
                        Icon(Icons.Default.CheckCircle, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("تأكيد وتنفيذ")
                    }
                },
                dismissButton = {
                    OutlinedButton(
                        onClick = onCancel,
                        modifier = Modifier
                            .height(48.dp)
                            .testTag("voice_overlay_cancel_button")
                    ) {
                        Text("إلغاء")
                    }
                }
            )
        }

        is VoiceCommandOverlayState.Error -> {
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = MaterialTheme.colorScheme.errorContainer,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.error.copy(alpha = 0.45f)),
                shadowElevation = 4.dp,
                modifier = modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 12.dp)
                    .testTag("voice_error_banner")
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        text = state.message,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onErrorContainer,
                        modifier = Modifier.weight(1f)
                    )
                    IconButton(
                        onClick = onDismissError,
                        modifier = Modifier.size(48.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.Close,
                            contentDescription = "إغلاق",
                            tint = MaterialTheme.colorScheme.onErrorContainer
                        )
                    }
                }
            }
        }
    }
}

fun buildVoiceActionChangeLines(
    action: PendingAiAction,
    matchedPilgrim: Pilgrim? = null,
    matchedGroupName: String = ""
): List<String> {
    val lines = mutableListOf<String>()
    if (action.newFullName.isNotBlank()) {
        val old = matchedPilgrim?.fullName?.ifBlank { "—" } ?: "—"
        lines += "الاسم: $old ← ${action.newFullName}"
    }
    if (action.roomNo.isNotBlank()) {
        val old = matchedPilgrim?.roomNo?.ifBlank { "—" } ?: "—"
        lines += "الغرفة: $old ← ${action.roomNo}"
    }
    if (action.bedNo.isNotBlank()) {
        val old = matchedPilgrim?.bedNo?.ifBlank { "—" } ?: "—"
        lines += "السرير: $old ← ${action.bedNo}"
    }
    if (action.hotelName.isNotBlank()) {
        val old = matchedPilgrim?.hotelName?.ifBlank { "—" } ?: "—"
        lines += "الفندق: $old ← ${action.hotelName}"
    }
    if (action.phone.isNotBlank()) {
        val old = matchedPilgrim?.phone?.ifBlank { "—" } ?: "—"
        lines += "الهاتف: $old ← ${action.phone}"
    }
    if (action.hasAgeUpdate) {
        val old = matchedPilgrim?.age?.toString() ?: "—"
        lines += "العمر: $old ← ${action.age}"
    }
    if (action.hasHealthUpdate || action.commandType == AiCommandType.UPDATE_HEALTH) {
        val newLabel = HealthStatus.fromWire(action.healthStatus).arabicLabel
        val oldLabel = matchedPilgrim?.healthEnum?.arabicLabel ?: "—"
        lines += "الحالة الصحية: $oldLabel ← $newLabel"
    }
    if (action.hasDelayUpdate || action.commandType == AiCommandType.FLAG_DELAY) {
        lines += if (action.delayFlagged) "حالة المجموعة: تسجيل تأخر عن المجموعة" else "حالة المجموعة: تأكيد الانتظام"
    }
    if (matchedGroupName.isNotBlank() || action.groupName.isNotBlank()) {
        lines += "المجموعة: ${matchedGroupName.ifBlank { action.groupName }}"
    }
    if (action.conditions.isNotBlank()) lines += "الأمراض/التاريخ: ${action.conditions}"
    if (action.habits.isNotBlank()) lines += "العادات: ${action.habits}"
    if (action.commitments.isNotBlank()) lines += "الالتزامات: ${action.commitments}"
    if (action.notes.isNotBlank()) lines += "الملاحظات: ${action.notes}"
    if (action.egyptContactName.isNotBlank() || action.egyptContactPhone.isNotBlank()) {
        lines += "جهة الطوارئ: ${action.egyptContactName} ${action.egyptContactPhone}".trim()
    }
    if (action.medName.isNotBlank()) lines += "الدواء: ${action.medName}"
    if (action.instructionBody.isNotBlank()) lines += "النص: ${action.instructionBody}"
    if (action.movementTitle.isNotBlank()) lines += "التحرك: ${action.movementTitle}"
    return lines
}
