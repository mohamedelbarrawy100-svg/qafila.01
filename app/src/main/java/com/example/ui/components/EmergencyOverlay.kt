package com.example.ui.components

import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Call
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.HealthAndSafety
import androidx.compose.material.icons.filled.LocalHospital
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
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
import androidx.compose.ui.draw.scale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.core.FieldVoiceMicButton
import com.example.core.appendSpokenText
import com.example.model.Pilgrim
import com.example.model.QafilahTime
import com.example.model.SupervisorAlert
import java.text.SimpleDateFormat
import java.util.Locale

@Composable
fun SupervisorEmergencyAlertDialog(
    alert: SupervisorAlert,
    pilgrim: Pilgrim?,
    totalOpenEmergencies: Int,
    onCallPilgrim: (String) -> Unit,
    onCallEmergencyContact: (String) -> Unit,
    onOpenPilgrimDetail: (String) -> Unit,
    onResolveAlert: (String) -> Unit,
    onKeepAndMinimize: (String) -> Unit
) {
    val pulseTransition = rememberInfiniteTransition(label = "emergency_dialog_pulse")
    val pulseScale by pulseTransition.animateFloat(
        initialValue = 0.96f,
        targetValue = 1.12f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 550),
            repeatMode = RepeatMode.Reverse
        ),
        label = "emergency_icon_scale"
    )
    val borderAlpha by pulseTransition.animateFloat(
        initialValue = 0.5f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 600),
            repeatMode = RepeatMode.Reverse
        ),
        label = "emergency_border_alpha"
    )

    val formattedTime = remember(alert.createdAt) {
        alert.createdAt?.toDate()?.let { date ->
            SimpleDateFormat("HH:mm", Locale("ar")).format(date)
        }.orEmpty()
    }
    val displayName = pilgrim?.fullName?.ifBlank { alert.pilgrimName } ?: alert.pilgrimName.ifBlank { "حاج مسجل" }
    val roomText = pilgrim?.roomNo?.ifBlank { alert.roomNo } ?: alert.roomNo
    val hotelText = pilgrim?.hotelName.orEmpty()
    val groupText = alert.groupName

    Dialog(
        onDismissRequest = { onKeepAndMinimize(alert.id) },
        properties = DialogProperties(
            dismissOnBackPress = true,
            dismissOnClickOutside = false,
            usePlatformDefaultWidth = false
        )
    ) {
        Surface(
            modifier = Modifier
                .padding(16.dp)
                .widthIn(max = 520.dp)
                .fillMaxWidth()
                .testTag("supervisor_emergency_dialog"),
            shape = RoundedCornerShape(22.dp),
            color = MaterialTheme.colorScheme.surface,
            border = BorderStroke(2.dp, MaterialTheme.colorScheme.error.copy(alpha = borderAlpha)),
            tonalElevation = 6.dp
        ) {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState())
            ) {
                // High-contrast crimson emergency header banner
                Surface(
                    color = MaterialTheme.colorScheme.error,
                    shape = RoundedCornerShape(topStart = 20.dp, topEnd = 20.dp)
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(44.dp)
                                .scale(pulseScale)
                                .background(
                                    color = MaterialTheme.colorScheme.onError.copy(alpha = 0.18f),
                                    shape = CircleShape
                                ),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Default.LocalHospital,
                                contentDescription = "نداء طوارئ صحي",
                                tint = MaterialTheme.colorScheme.onError,
                                modifier = Modifier.size(24.dp)
                            )
                        }
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "نداء طوارئ صحي عاجل",
                                style = MaterialTheme.typography.titleLarge,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onError
                            )
                            Text(
                                text = if (formattedTime.isNotBlank()) "ورد الآن • الساعة $formattedTime" else "مطلوب تدخل ومباشرة فورية",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onError.copy(alpha = 0.92f)
                            )
                        }
                        if (totalOpenEmergencies > 1) {
                            StatusBadge(
                                label = "${QafilahTime.toArabicDigits(totalOpenEmergencies)} نداءات",
                                containerColor = MaterialTheme.colorScheme.onError.copy(alpha = 0.2f),
                                contentColor = MaterialTheme.colorScheme.onError
                            )
                        }
                    }
                }

                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    // Pilgrim identification & location card
                    Surface(
                        shape = MaterialTheme.shapes.medium,
                        color = MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.55f),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.error.copy(alpha = 0.35f))
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(12.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = displayName,
                                    style = MaterialTheme.typography.titleLarge,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.onSurface,
                                    modifier = Modifier.weight(1f)
                                )
                                if (!pilgrim?.refCode.isNullOrBlank()) {
                                    StatusBadge(
                                        label = pilgrim!!.refCode,
                                        containerColor = MaterialTheme.colorScheme.surface,
                                        contentColor = MaterialTheme.colorScheme.primary
                                    )
                                }
                            }

                            val metaParts = buildList {
                                if (pilgrim != null) {
                                    add("${pilgrim.genderEnum.arabicLabel} • ${QafilahTime.toArabicDigits(pilgrim.age.toInt())} سنة")
                                }
                                if (groupText.isNotBlank()) add(groupText)
                                if (hotelText.isNotBlank()) add(hotelText)
                                if (roomText.isNotBlank()) add("غرفة $roomText")
                                if (!pilgrim?.bedNo.isNullOrBlank()) add("سرير ${pilgrim!!.bedNo}")
                            }
                            if (metaParts.isNotEmpty()) {
                                Text(
                                    text = metaParts.joinToString(" • "),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }

                            if (!pilgrim?.conditions.isNullOrBlank()) {
                                HorizontalDivider(color = MaterialTheme.colorScheme.error.copy(alpha = 0.25f))
                                Row(
                                    verticalAlignment = Alignment.Top,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.Warning,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.error,
                                        modifier = Modifier.size(16.dp).padding(top = 2.dp)
                                    )
                                    Text(
                                        text = "الأمراض والتاريخ الصحي: ${pilgrim!!.conditions}",
                                        style = MaterialTheme.typography.bodyMedium,
                                        fontWeight = FontWeight.SemiBold,
                                        color = MaterialTheme.colorScheme.error
                                    )
                                }
                            }
                        }
                    }

                    // Alert title and full clinical/SOS message
                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text(
                            text = alert.title,
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.error
                        )
                        Text(
                            text = alert.message,
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }

                    // Direct Phone Action Row
                    val pilgrimPhone = pilgrim?.phone.orEmpty()
                    val familyPhone = pilgrim?.egyptContactPhone.orEmpty()
                    if (pilgrimPhone.isNotBlank() || familyPhone.isNotBlank()) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            if (pilgrimPhone.isNotBlank()) {
                                Button(
                                    onClick = { onCallPilgrim(pilgrimPhone) },
                                    colors = ButtonDefaults.buttonColors(
                                        containerColor = MaterialTheme.colorScheme.error,
                                        contentColor = MaterialTheme.colorScheme.onError
                                    ),
                                    modifier = Modifier
                                        .weight(1f)
                                        .heightIn(min = 48.dp)
                                        .testTag("emergency_call_pilgrim_button")
                                ) {
                                    Icon(Icons.Default.Call, contentDescription = null, modifier = Modifier.size(18.dp))
                                    Spacer(Modifier.width(6.dp))
                                    Text("اتصال بالحاج")
                                }
                            }
                            if (familyPhone.isNotBlank()) {
                                OutlinedButton(
                                    onClick = { onCallEmergencyContact(familyPhone) },
                                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.error),
                                    colors = ButtonDefaults.outlinedButtonColors(
                                        contentColor = MaterialTheme.colorScheme.error
                                    ),
                                    modifier = Modifier
                                        .weight(1f)
                                        .heightIn(min = 48.dp)
                                        .testTag("emergency_call_family_button")
                                ) {
                                    Icon(Icons.Default.Call, contentDescription = null, modifier = Modifier.size(18.dp))
                                    Spacer(Modifier.width(6.dp))
                                    Text("اتصال بالأهل")
                                }
                            }
                        }
                    }

                    // Supervisor Handling Row
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        if (alert.pilgrimId.isNotBlank()) {
                            OutlinedButton(
                                onClick = { onOpenPilgrimDetail(alert.pilgrimId) },
                                modifier = Modifier
                                    .weight(1f)
                                    .heightIn(min = 48.dp)
                                    .testTag("emergency_open_pilgrim_button")
                            ) {
                                Icon(Icons.Default.Person, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("الملف الطبي")
                            }
                        }
                        Button(
                            onClick = { onResolveAlert(alert.id) },
                            colors = ButtonDefaults.buttonColors(
                                containerColor = MaterialTheme.colorScheme.primary,
                                contentColor = MaterialTheme.colorScheme.onPrimary
                            ),
                            modifier = Modifier
                                .weight(1f)
                                .heightIn(min = 48.dp)
                                .testTag("emergency_resolve_button")
                        ) {
                            Icon(Icons.Default.CheckCircle, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("تمت المباشرة")
                        }
                    }

                    TextButton(
                        onClick = { onKeepAndMinimize(alert.id) },
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 48.dp)
                            .testTag("emergency_minimize_button")
                    ) {
                        Text("إبقاء النداء في الشريط العلوي ومتابعة التصفح")
                    }
                }
            }
        }
    }
}

@Composable
fun PersistentEmergencyTopBanner(
    emergencies: List<SupervisorAlert>,
    pilgrimsById: Map<String, Pilgrim>,
    onOpenEmergency: (String) -> Unit,
    onCallPilgrim: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    if (emergencies.isEmpty()) return
    val topAlert = emergencies.first()
    val pilgrim = pilgrimsById[topAlert.pilgrimId]
    val phone = pilgrim?.phone.orEmpty()

    Surface(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 12.dp, vertical = 6.dp)
            .testTag("persistent_emergency_banner"),
        shape = MaterialTheme.shapes.medium,
        color = MaterialTheme.colorScheme.errorContainer,
        border = BorderStroke(1.5.dp, MaterialTheme.colorScheme.error),
        onClick = { onOpenEmergency(topAlert.id) }
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Surface(
                shape = CircleShape,
                color = MaterialTheme.colorScheme.error
            ) {
                Icon(
                    imageVector = Icons.Default.NotificationsActive,
                    contentDescription = "طوارئ نشطة",
                    tint = MaterialTheme.colorScheme.onError,
                    modifier = Modifier
                        .padding(7.dp)
                        .size(18.dp)
                )
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = if (emergencies.size > 1) {
                        "${QafilahTime.toArabicDigits(emergencies.size)} نداءات طوارئ صحية مفتوحة"
                    } else {
                        "نداء طوارئ صحي عاجل"
                    },
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.error,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                val room = pilgrim?.roomNo?.ifBlank { topAlert.roomNo } ?: topAlert.roomNo
                val subtitle = buildString {
                    append(pilgrim?.fullName?.ifBlank { topAlert.pilgrimName } ?: topAlert.pilgrimName)
                    if (room.isNotBlank()) append(" • غرفة $room")
                }
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            if (phone.isNotBlank()) {
                OutlinedButton(
                    onClick = { onCallPilgrim(phone) },
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.error),
                    colors = ButtonDefaults.outlinedButtonColors(contentColor = MaterialTheme.colorScheme.error),
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .testTag("emergency_banner_call_button")
                ) {
                    Icon(Icons.Default.Call, contentDescription = "اتصال", modifier = Modifier.size(16.dp))
                }
            }
            Button(
                onClick = { onOpenEmergency(topAlert.id) },
                colors = ButtonDefaults.buttonColors(
                    containerColor = MaterialTheme.colorScheme.error,
                    contentColor = MaterialTheme.colorScheme.onError
                ),
                modifier = Modifier
                    .heightIn(min = 48.dp)
                    .testTag("emergency_banner_open_button")
            ) {
                Text("عرض")
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun TriggerHealthEmergencyDialog(
    pilgrims: List<Pilgrim>,
    fixedPilgrim: Pilgrim? = null,
    onDismiss: () -> Unit,
    onConfirm: (Pilgrim, String) -> Unit,
    onVoiceError: (String) -> Unit = {}
) {
    var selectedPilgrim by remember(fixedPilgrim, pilgrims) {
        mutableStateOf(fixedPilgrim ?: pilgrims.firstOrNull())
    }
    var reason by remember { mutableStateOf("") }

    val quickSymptoms = remember {
        listOf(
            "تدهور صحي مفاجئ ومجهد",
            "ضيق تنفس أو ألم بالصدر",
            "ارتفاع أو هبوط حاد بالضغط/السكر",
            "إغماء أو سقوط وإصابة",
            "حمى وإعياء شديد — مطلوب طبيب"
        )
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(
                    imageVector = Icons.Default.HealthAndSafety,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.error
                )
                Text(
                    text = "إطلاق نداء طوارئ صحي عاجل",
                    style = MaterialTheme.typography.titleLarge,
                    color = MaterialTheme.colorScheme.error
                )
            }
        },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                if (fixedPilgrim != null) {
                    Text(
                        text = "الحاج: ${fixedPilgrim.fullName}${if (fixedPilgrim.roomNo.isNotBlank()) " • غرفة ${fixedPilgrim.roomNo}" else ""}",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold
                    )
                } else {
                    Text(
                        text = "اختر الحاج:",
                        style = MaterialTheme.typography.labelLarge
                    )
                    if (pilgrims.isEmpty()) {
                        Text(
                            text = "لا يوجد حجاج مسجلون حالياً.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.error
                        )
                    } else {
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            pilgrims.take(12).forEach { p ->
                                FilterChip(
                                    selected = selectedPilgrim?.id == p.id,
                                    onClick = { selectedPilgrim = p },
                                    label = { Text(p.fullName) }
                                )
                            }
                        }
                    }
                }

                Text(
                    text = "الأعراض أو سبب الطوارئ:",
                    style = MaterialTheme.typography.labelLarge
                )
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    quickSymptoms.forEach { symptom ->
                        FilterChip(
                            selected = reason == symptom,
                            onClick = { reason = symptom },
                            label = { Text(symptom) }
                        )
                    }
                }

                OutlinedTextField(
                    value = reason,
                    onValueChange = { reason = it },
                    label = { Text("تفاصيل الحالة أو الموقع الحالي") },
                    placeholder = { Text("اكتب أو أملِ بالصوت وصف الحالة...") },
                    trailingIcon = {
                        FieldVoiceMicButton(
                            onAppendText = { spoken -> reason = appendSpokenText(reason, spoken) },
                            onError = onVoiceError,
                            testTagName = "emergency_reason_voice"
                        )
                    },
                    minLines = 2,
                    maxLines = 4,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("emergency_reason_input")
                )

                Text(
                    text = "سيتم تحويل حالة الحاج فوراً إلى «رعاية خاصة» وإرسال نداء طوارئ عاجل بصوت وتنبيه فوري.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val target = selectedPilgrim ?: return@Button
                    val finalReason = reason.trim().ifBlank { "تدهور صحي مفاجئ يستلزم التدخل الطبي الفوري" }
                    onConfirm(target, finalReason)
                },
                enabled = selectedPilgrim != null,
                colors = ButtonDefaults.buttonColors(
                    containerColor = MaterialTheme.colorScheme.error,
                    contentColor = MaterialTheme.colorScheme.onError
                ),
                modifier = Modifier
                    .heightIn(min = 48.dp)
                    .testTag("confirm_trigger_emergency_button")
            ) {
                Text("إطلاق النداء العاجل")
            }
        },
        dismissButton = {
            TextButton(
                onClick = onDismiss,
                modifier = Modifier.heightIn(min = 48.dp)
            ) {
                Text("إلغاء")
            }
        }
    )
}
