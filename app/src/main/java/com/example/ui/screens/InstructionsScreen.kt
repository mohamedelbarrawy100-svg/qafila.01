package com.example.ui.screens

import androidx.activity.compose.BackHandler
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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.core.FieldVoiceMicButton
import com.example.core.VoiceInputButton
import com.example.core.appendSpokenText
import com.example.model.QafilahTime
import com.example.model.ReportType
import com.example.model.SupervisorWorkspace
import com.example.model.TargetType
import com.example.ui.components.QafilahCard
import com.example.ui.components.ReportExportIconButton
import com.example.ui.components.SectionHeaderRow
import com.example.ui.components.StatusBadge
import com.example.ui.components.SubScreenTopBar
import com.example.viewmodel.AiTaskState

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun InstructionsScreen(
    workspace: SupervisorWorkspace,
    initialDraftText: String,
    aiDraftState: AiTaskState,
    isBusy: Boolean,
    onBack: () -> Unit,
    onClearInitialDraft: () -> Unit,
    onPolishWithAi: (topicPrompt: String, targetLabel: String, urgent: Boolean, onReady: (String) -> Unit) -> Unit,
    onSendInstruction: (body: String, targetType: String, targetId: String, urgent: Boolean) -> Unit,
    onDeleteInstruction: (String) -> Unit,
    onOpenReport: (ReportType) -> Unit,
    onToast: (String) -> Unit
) {
    BackHandler(onBack = onBack)

    var body by remember { mutableStateOf("") }
    var targetType by remember { mutableStateOf("all") }
    var targetId by remember { mutableStateOf("") }
    var urgent by remember { mutableStateOf(false) }

    LaunchedEffect(initialDraftText) {
        if (initialDraftText.isNotBlank()) {
            body = initialDraftText
            onClearInitialDraft()
        }
    }

    val groupMap = remember(workspace.groups) { workspace.groups.associateBy { it.id } }
    val pilgrimMap = remember(workspace.pilgrims) { workspace.pilgrims.associateBy { it.id } }

    val targetLabel = when (targetType) {
        "group" -> groupMap[targetId]?.name ?: "مجموعة"
        "pilgrim" -> pilgrimMap[targetId]?.fullName ?: "حاج"
        else -> "جميع الحجاج"
    }

    Column(modifier = Modifier.fillMaxSize()) {
        SubScreenTopBar(
            title = "التعليمات والتنبيهات",
            subtitle = "إملاء صوتي وصياغة ذكية وإرسال فوري",
            onBack = onBack,
            actions = {
                ReportExportIconButton(
                    onClick = { onOpenReport(ReportType.INSTRUCTIONS) },
                    testTagName = "instructions_report_button"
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
                item {
                    QafilahCard {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text("إرسال تعليمات جديدة", style = MaterialTheme.typography.titleMedium)
                            VoiceInputButton(
                                onTextResult = { spoken ->
                                    body = if (body.isBlank()) spoken else "${body.trim()} $spoken"
                                },
                                onError = onToast,
                                testTagName = "instruction_voice_button"
                            )
                        }
                        Spacer(Modifier.height(8.dp))
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            TargetType.entries.forEach { t ->
                                FilterChip(
                                    selected = targetType == t.wireValue,
                                    onClick = {
                                        targetType = t.wireValue
                                        targetId = when (t.wireValue) {
                                            "group" -> workspace.groups.firstOrNull()?.id ?: ""
                                            "pilgrim" -> workspace.pilgrims.firstOrNull()?.id ?: ""
                                            else -> ""
                                        }
                                    },
                                    label = { Text(t.arabicLabel) }
                                )
                            }
                        }

                        if (targetType == "group" && workspace.groups.isNotEmpty()) {
                            Spacer(Modifier.height(6.dp))
                            FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                workspace.groups.forEach { g ->
                                    FilterChip(
                                        selected = targetId == g.id,
                                        onClick = { targetId = g.id },
                                        label = { Text(g.name) }
                                    )
                                }
                            }
                        } else if (targetType == "pilgrim" && workspace.pilgrims.isNotEmpty()) {
                            Spacer(Modifier.height(6.dp))
                            FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                workspace.pilgrims.take(12).forEach { p ->
                                    FilterChip(
                                        selected = targetId == p.id,
                                        onClick = { targetId = p.id },
                                        label = { Text(p.fullName) }
                                    )
                                }
                            }
                        }

                        Spacer(Modifier.height(8.dp))
                        OutlinedTextField(
                            value = body,
                            onValueChange = { body = it },
                            label = { Text("نص الرسالة أو الفكرة (اكتب أو استخدم الميكروفون)") },
                            trailingIcon = {
                                FieldVoiceMicButton(
                                    onAppendText = { spoken -> body = appendSpokenText(body, spoken) },
                                    onError = onToast,
                                    testTagName = "instruction_field_voice_button"
                                )
                            },
                            minLines = 3,
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("instruction_body_input")
                        )

                        Spacer(Modifier.height(8.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text("تعميم عاجل (يظهر بلون التنبيه)", style = MaterialTheme.typography.bodyMedium)
                            Switch(checked = urgent, onCheckedChange = { urgent = it })
                        }

                        if (aiDraftState is AiTaskState.Error) {
                            Spacer(Modifier.height(6.dp))
                            Text(
                                aiDraftState.message,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.error
                            )
                        }

                        Spacer(Modifier.height(10.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            OutlinedButton(
                                onClick = {
                                    val seed = body.ifBlank { "تذكير بالالتزام بموعد التجمع وشرب المياه وحمل بطاقة القافلة" }
                                    onPolishWithAi(seed, targetLabel, urgent) { drafted ->
                                        body = drafted
                                    }
                                },
                                enabled = aiDraftState !is AiTaskState.Loading,
                                modifier = Modifier.weight(1f).height(48.dp)
                            ) {
                                if (aiDraftState is AiTaskState.Loading) {
                                    CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp)
                                } else {
                                    Icon(Icons.Default.AutoAwesome, contentDescription = null, modifier = Modifier.size(16.dp))
                                }
                                Spacer(Modifier.width(4.dp))
                                Text("صياغة ذكية")
                            }
                            Button(
                                onClick = {
                                    val msg = body
                                    body = ""
                                    onSendInstruction(msg, targetType, targetId, urgent)
                                },
                                enabled = body.isNotBlank() && !isBusy,
                                modifier = Modifier
                                    .weight(1f)
                                    .height(48.dp)
                                    .testTag("send_instruction_button")
                            ) {
                                Icon(Icons.AutoMirrored.Filled.Send, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(4.dp))
                                Text("إرسال")
                            }
                        }
                    }
                }

                item {
                    SectionHeaderRow("التعليمات المرسلة (${QafilahTime.toArabicDigits(workspace.instructions.size)})")
                }

                if (workspace.instructions.isEmpty()) {
                    item {
                        QafilahCard {
                            Text(
                                "لم تُرسل أي تعليمات بعد.",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                } else {
                    items(workspace.instructions, key = { it.id }) { instr ->
                        val targetCount = when (instr.targetType) {
                            "group" -> workspace.pilgrims.count { it.groupId == instr.targetId }
                            "pilgrim" -> 1
                            else -> workspace.pilgrims.size
                        }
                        val readCount = workspace.instructionReads.count { it.instructionId == instr.id }
                        val targetName = when (instr.targetType) {
                            "group" -> groupMap[instr.targetId]?.name ?: "مجموعة"
                            "pilgrim" -> pilgrimMap[instr.targetId]?.fullName ?: "حاج"
                            else -> "جميع الحجاج"
                        }

                        QafilahCard(
                            containerColor = if (instr.urgent) MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.7f) else MaterialTheme.colorScheme.surface
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.Top
                            ) {
                                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    if (instr.urgent) {
                                        StatusBadge(
                                            label = "عاجل",
                                            containerColor = MaterialTheme.colorScheme.error,
                                            contentColor = MaterialTheme.colorScheme.onError
                                        )
                                    }
                                    StatusBadge(label = targetName)
                                    StatusBadge(
                                        label = "قرأها ${QafilahTime.toArabicDigits(readCount)} من ${QafilahTime.toArabicDigits(targetCount)}"
                                    )
                                }
                                IconButton(
                                    onClick = { onDeleteInstruction(instr.id) },
                                    modifier = Modifier.size(48.dp)
                                ) {
                                    Icon(Icons.Default.Delete, contentDescription = "حذف التعليمات", tint = MaterialTheme.colorScheme.error)
                                }
                            }
                            Spacer(Modifier.height(6.dp))
                            Text(instr.body, style = MaterialTheme.typography.bodyLarge)
                        }
                    }
                }
                item { Spacer(Modifier.height(72.dp)) }
            }
        }
    }
}
