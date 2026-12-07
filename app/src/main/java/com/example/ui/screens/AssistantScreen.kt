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
import androidx.compose.material.icons.filled.Campaign
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material3.AssistChip
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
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
import com.example.model.AiChatMessage
import com.example.model.QafilahTime
import com.example.model.SupervisorWorkspace
import com.example.ui.components.QafilahCard
import com.example.ui.components.StatusBadge
import com.example.ui.components.copyToClipboard

private data class QuickPromptItem(
    val label: String,
    val prompt: String
)

private val QUICK_PROMPTS = listOf(
    QuickPromptItem(
        label = "ملخص اليوم والتنبيهات",
        prompt = "اعطني ملخصاً تنفيذياً سريعاً لحالة القافلة اليوم، وأهم الجرعات أو الحالات التي تحتاج تدخلي الفوري الآن."
    ),
    QuickPromptItem(
        label = "الحالات الصحية الحرجة",
        prompt = "رتّب لي الحجاج ذوي الرعاية الخاصة أو كبار السن حسب الأولوية مع خطة متابعة عملية لهم اليوم."
    ),
    QuickPromptItem(
        label = "تعميم شرب الماء والحر",
        prompt = "اكتب تعميماً دافئاً وواضحاً لجميع الحجاج للوقاية من الإجهاد الحراري والالتزام بمواعيد الأدوية قبل الخروج للحرم."
    ),
    QuickPromptItem(
        label = "خطة عمرة المجموعات",
        prompt = "راجع توزيع المجموعات ومواعيد العمرة المسجلة واقترح عليّ ترتيبات تجمع مريحة لتفادي الزحام."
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
            // Header bar with live context badge
            Surface(
                color = MaterialTheme.colorScheme.surface,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.6f))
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
                                    .padding(8.dp)
                                    .size(20.dp)
                            )
                        }
                        Column {
                            Text("المساعد الشخصي للمشرف", style = MaterialTheme.typography.titleLarge)
                            Text(
                                text = "متصل ببيانات ${QafilahTime.toArabicDigits(workspace.pilgrims.size)} حاج و${
                                    QafilahTime.toArabicDigits(workspace.groups.size)
                                } مجموعات",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                    IconButton(
                        onClick = onResetChat,
                        enabled = !isStreaming,
                        modifier = Modifier.size(48.dp)
                    ) {
                        Icon(Icons.Default.DeleteOutline, contentDescription = "بدء محادثة جديدة")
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
                                            "جاري مراجعة بيانات القافلة...",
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
                                if (!msg.isUser && !msg.isStreaming && msg.id != "welcome" && msg.text.isNotBlank()) {
                                    Spacer(Modifier.height(8.dp))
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
                                            Text("إرسال كتعليمات")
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

            // Input bar
            Surface(
                color = MaterialTheme.colorScheme.surface,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedTextField(
                        value = input,
                        onValueChange = { input = it },
                        placeholder = { Text("اسأل المساعد عن حجاجك أو اطلب صياغة إشعار...") },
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
