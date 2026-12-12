package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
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
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material.icons.filled.Campaign
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.TaskAlt
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.core.VoiceInputButton
import com.example.model.ActionExecutionStatus
import com.example.model.AiChatMessage
import com.example.model.PendingAiAction
import com.example.model.QafilahTime
import com.example.model.ReportType
import com.example.model.SupervisorWorkspace
import com.example.ui.components.QafilahCard
import com.example.ui.components.ReportExportIconButton
import com.example.ui.components.StatusBadge
import com.example.ui.components.buildVoiceActionChangeLines
import com.example.ui.components.copyToClipboard
import com.example.ui.theme.QafilahTheme

private data class QuickPromptItem(
    val label: String,
    val prompt: String
)

private val QUICK_PROMPTS = listOf(
    QuickPromptItem(
        label = "ملخص اليوم",
        prompt = "اعطني ملخصاً تنفيذياً لحالة القافلة الآن، وأهم التنبيهات أو الحالات التي تحتاج متابعة."
    ),
    QuickPromptItem(
        label = "صفحة التقارير",
        prompt = "افتح صفحة التقارير والإحصائيات الآن."
    ),
    QuickPromptItem(
        label = "تقرير المتأخرين",
        prompt = "استخرج لي تقرير الحجاج المتأخرين عن المجموعة PDF."
    ),
    QuickPromptItem(
        label = "الحجاج المتأخرون",
        prompt = "اعرض لي الحجاج المتأخرين عن المجموعة الآن في قائمة الحجاج."
    ),
    QuickPromptItem(
        label = "خريطة المشاعر",
        prompt = "افتح خريطة المشاعر لتتبع أماكن الحجاج والمجموعات."
    ),
    QuickPromptItem(
        label = "تعميم للكل",
        prompt = "أرسل تعميماً دافئاً لجميع الحجاج يذكرهم بشرب الماء وحمل بطاقة القافلة قبل الخروج للحرم."
    ),
    QuickPromptItem(
        label = "الحالات الحرجة",
        prompt = "ابحث عن حجاج الرعاية الخاصة ورتبهم حسب الحالة الصحية."
    )
)

@Composable
fun AssistantScreen(
    workspace: SupervisorWorkspace,
    messages: List<AiChatMessage>,
    isStreaming: Boolean,
    errorMessage: String?,
    onSendPrompt: (String) -> Unit,
    onResetChat: () -> Unit,
    onSendAsInstruction: (String) -> Unit,
    onConfirmAction: (String) -> Unit,
    onCancelAction: (String) -> Unit,
    onOpenAiCapture: (String) -> Unit = {},
    onOpenReport: (ReportType) -> Unit,
    onToast: (String) -> Unit
) {
    val context = LocalContext.current
    var input by rememberSaveable { mutableStateOf("") }
    val listState = rememberLazyListState()

    LaunchedEffect(messages.size, messages.lastOrNull()?.text?.length) {
        if (messages.isNotEmpty()) {
            listState.animateScrollToItem(messages.lastIndex)
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .imePadding(),
        contentAlignment = Alignment.TopCenter
    ) {
        Column(
            modifier = Modifier
                .widthIn(max = 840.dp)
                .fillMaxSize()
        ) {
            // Header bar with live context badge + PDF report button
            Surface(
                color = MaterialTheme.colorScheme.surface,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 10.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = MaterialTheme.colorScheme.primaryContainer
                        ) {
                            Icon(
                                imageVector = Icons.Default.AutoAwesome,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier
                                    .padding(7.dp)
                                    .size(18.dp)
                            )
                        }
                        Column {
                            Text("المساعد الشخصي للمشرف", style = MaterialTheme.typography.titleLarge)
                            Text(
                                text = "تحكم فوري ومتابعة شاملة • ${QafilahTime.toArabicDigits(workspace.pilgrims.size)} حاج",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(4.dp), verticalAlignment = Alignment.CenterVertically) {
                        IconButton(
                            onClick = { onOpenAiCapture("image") },
                            modifier = Modifier
                                .size(48.dp)
                                .testTag("assistant_ai_capture_button")
                        ) {
                            Icon(
                                imageVector = Icons.Default.CameraAlt,
                                contentDescription = "تصوير وصوت بالذكاء الاصطناعي",
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                        ReportExportIconButton(
                            onClick = { onOpenReport(ReportType.CAMPAIGN) },
                            testTagName = "assistant_report_button"
                        )
                        IconButton(
                            onClick = onResetChat,
                            enabled = !isStreaming,
                            modifier = Modifier.size(48.dp)
                        ) {
                            Icon(Icons.Default.DeleteOutline, contentDescription = "بدء محادثة جديدة", modifier = Modifier.size(19.dp))
                        }
                    }
                }
            }

            // Quick prompts strip
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState())
                    .padding(horizontal = 12.dp, vertical = 8.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                QUICK_PROMPTS.forEach { qp ->
                    AssistChip(
                        onClick = { if (!isStreaming) onSendPrompt(qp.prompt) },
                        label = { Text(qp.label, style = MaterialTheme.typography.labelMedium) }
                    )
                }
            }

            // Chat list
            LazyColumn(
                state = listState,
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth(),
                contentPadding = PaddingValues(horizontal = 14.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                items(messages, key = { it.id }) { msg ->
                    val alignEnd = msg.isUser
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = if (alignEnd) Arrangement.End else Arrangement.Start
                    ) {
                        Surface(
                            shape = RoundedCornerShape(
                                topStart = 18.dp,
                                topEnd = 18.dp,
                                bottomStart = if (alignEnd) 18.dp else 4.dp,
                                bottomEnd = if (alignEnd) 4.dp else 18.dp
                            ),
                            color = if (msg.isUser) {
                                MaterialTheme.colorScheme.primary
                            } else {
                                MaterialTheme.colorScheme.surface
                            },
                            border = if (msg.isUser) null else BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                            modifier = Modifier.widthIn(max = 560.dp)
                        ) {
                            Column(modifier = Modifier.padding(14.dp)) {
                                if (msg.isStreaming && msg.text.isBlank()) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp)
                                        Text(
                                            "جاري مراجعة القافلة وتجهيز الأمر...",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                } else {
                                    Text(
                                        text = msg.text,
                                        style = MaterialTheme.typography.bodyLarge,
                                        color = if (msg.isUser) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface
                                    )
                                }

                                // Supervisor Confirmation Card for AI Commands
                                val pending = msg.pendingAction
                                if (!msg.isUser && !msg.isStreaming && pending != null) {
                                    Spacer(Modifier.height(10.dp))
                                    PendingAiActionCard(
                                        action = pending,
                                        onConfirm = { onConfirmAction(msg.id) },
                                        onCancel = { onCancelAction(msg.id) }
                                    )
                                }

                                if (!msg.isUser && !msg.isStreaming && msg.id != "welcome" && msg.text.isNotBlank()) {
                                    Spacer(Modifier.height(6.dp))
                                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                        TextButton(
                                            onClick = {
                                                copyToClipboard(context, "رد المساعد", msg.text)
                                                onToast("تم نسخ النص")
                                            }
                                        ) {
                                            Icon(Icons.Default.ContentCopy, contentDescription = null, modifier = Modifier.size(16.dp))
                                            Spacer(Modifier.width(4.dp))
                                            Text("نسخ")
                                        }
                                        TextButton(
                                            onClick = { onSendAsInstruction(msg.text) }
                                        ) {
                                            Icon(Icons.Default.Campaign, contentDescription = null, modifier = Modifier.size(16.dp))
                                            Spacer(Modifier.width(4.dp))
                                            Text("تعميم")
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                if (!errorMessage.isNullOrBlank()) {
                    item {
                        QafilahCard(
                            containerColor = MaterialTheme.colorScheme.errorContainer,
                            borderColor = MaterialTheme.colorScheme.error.copy(alpha = 0.4f)
                        ) {
                            Text(
                                text = errorMessage,
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onErrorContainer
                            )
                        }
                    }
                }
            }

            // Input bar with Arabic Voice-to-Text
            Surface(
                color = MaterialTheme.colorScheme.surface,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 10.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    VoiceInputButton(
                        enabled = !isStreaming,
                        onTextResult = { spoken ->
                            input = if (input.isBlank()) spoken else "${input.trim()} $spoken"
                        },
                        onError = onToast,
                        testTagName = "assistant_voice_button"
                    )
                    OutlinedTextField(
                        value = input,
                        onValueChange = { input = it },
                        placeholder = { Text("اكتب أو تحدّث بأمرك للمساعد...") },
                        maxLines = 3,
                        modifier = Modifier
                            .weight(1f)
                            .testTag("assistant_input")
                    )
                    FilledIconButton(
                        onClick = {
                            val q = input
                            input = ""
                            onSendPrompt(q)
                        },
                        enabled = input.isNotBlank() && !isStreaming,
                        modifier = Modifier
                            .size(48.dp)
                            .testTag("assistant_send_button")
                    ) {
                        Icon(Icons.AutoMirrored.Filled.Send, contentDescription = "إرسال")
                    }
                }
            }
        }
    }
}

@Composable
private fun PendingAiActionCard(
    action: PendingAiAction,
    onConfirm: () -> Unit,
    onCancel: () -> Unit
) {
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = QafilahTheme.extraColors.beigePanel,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.45f)),
        modifier = Modifier.fillMaxWidth().testTag("ai_confirmation_card_${action.id}")
    ) {
        Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    Icon(
                        Icons.Default.TaskAlt,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(17.dp)
                    )
                    Text(
                        text = if (action.isReadOnlyImmediate) "إجراء سريع بالبرنامج" else "أمر جاهز بموافقة المشرف",
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.primary
                    )
                }
                when (action.status) {
                    ActionExecutionStatus.EXECUTED -> StatusBadge(
                        label = if (action.isReadOnlyImmediate) "تم التنفيذ الفوري ✓" else "تم التنفيذ ✓",
                        containerColor = MaterialTheme.colorScheme.primaryContainer,
                        contentColor = MaterialTheme.colorScheme.primary
                    )
                    ActionExecutionStatus.CANCELLED -> StatusBadge(
                        label = "تم الإلغاء",
                        containerColor = MaterialTheme.colorScheme.surfaceVariant,
                        contentColor = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    ActionExecutionStatus.PENDING -> {}
                }
            }

            Text(
                text = action.summaryArabic,
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.onSurface
            )

            val changeDetails = buildVoiceActionChangeLines(action)
            val details = buildList {
                if (action.pilgrimName.isNotBlank()) add("الحاج: ${action.pilgrimName}")
                if (action.searchQuery.isNotBlank()) add("بحث: ${action.searchQuery}")
                if (action.pilgrimFilter.isNotBlank()) add("تصفية: ${action.pilgrimFilter}")
                if (action.arafahDate.isNotBlank()) add("عرفة: ${action.arafahDate}")
                addAll(changeDetails)
            }.distinct().joinToString(" • ")

            if (details.isNotBlank()) {
                Text(
                    text = details,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            if (action.status == ActionExecutionStatus.PENDING) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Button(
                        onClick = onConfirm,
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .testTag("ai_confirm_action_button")
                    ) {
                        Icon(Icons.Default.CheckCircle, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("تأكيد التنفيذ")
                    }
                    OutlinedButton(
                        onClick = onCancel,
                        modifier = Modifier
                            .height(48.dp)
                            .testTag("ai_cancel_action_button")
                    ) {
                        Icon(Icons.Default.Close, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("إلغاء")
                    }
                }
            }
        }
    }
}
