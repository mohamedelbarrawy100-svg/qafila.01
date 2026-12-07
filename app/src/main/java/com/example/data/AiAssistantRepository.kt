package com.example.data

import android.util.Log
import com.example.model.AiChatMessage
import com.example.model.DoseSlotState
import com.example.model.Pilgrim
import com.example.model.QafilahCopy
import com.example.model.QafilahTime
import com.example.model.SupervisorWorkspace
import com.google.firebase.Firebase
import com.google.firebase.ai.GenerativeModel
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.Content
import com.google.firebase.ai.type.QuotaExceededException
import com.google.firebase.ai.type.RequestTimeoutException
import com.google.firebase.ai.type.ServerException
import com.google.firebase.ai.type.ThinkingLevel
import com.google.firebase.ai.type.content
import com.google.firebase.ai.type.generationConfig
import com.google.firebase.ai.type.thinkingConfig
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withTimeout

private const val TAG = "AiAssistantRepo"
private const val PRIMARY_TIMEOUT_MS = 25_000L
private const val FALLBACK_TIMEOUT_MS = 35_000L

private val TRANSIENT_HTTP_STATUS_REGEX = Regex("\\b(?:429|503|504)\\b")
private val NON_TRANSIENT_HTTP_STATUS_REGEX = Regex("\\b(?:400|401|403)\\b")
private val TRANSIENT_PHRASES = listOf(
    "unavailable",
    "overloaded",
    "high demand",
    "resource exhausted",
    "resource_exhausted",
    "quota",
    "rate limit",
    "too many requests",
    "deadline exceeded"
)

class AiAssistantRepository {

    private val systemPrompt = content {
        text(
            """
            أنت "مساعد قافلة" — المساعد الشخصي الذكي لمشرف بعثة الحج (نظام حج التمتع).
            دورك مساعدة المشرف عملياً ولوجستياً وطبياً وإرشادياً بالعربية الواضحة الدافئة والمختصرة.
            قواعدك الأساسية:
            1. التزم دائماً ببيانات القافلة الحقيقية المرفقة في سياق الطلب ولا تخترع أسماء حجاج أو غرفاً أو أدوية غير موجودة.
            2. عند السؤال عن الحالات الحرجة أو الأدوية، رتّب الأولوية بدءاً من الجرعات الفائتة (missed)، ثم المستحقة الآن (due)، ثم الحالات التي تحتاج رعاية خاصة (needs_care) أو فوق سن ٦٥.
            3. عند صياغة تعميمات أو تعليمات للحجاج، اكتبها بصيغة محترمة، دافئة، واضحة وسهلة القراءة لكبار السن، ومناسبة للإرسال المباشر.
            4. في المسائل الفقهية واللوجستية لحج التمتع، قدّم إرشادات عملية مرتبة (مثل التوقيت، التجمع، شرب الماء، الكراسي المتحركة) مع التذكير عند الحاجة بالرجوع لفتوى دار الإفتاء أو طبيب البعثة للحالات الطارئة.
            """.trimIndent()
        )
    }

    private fun buildModel(modelName: String, level: ThinkingLevel): GenerativeModel =
        Firebase.ai.generativeModel(
            modelName = modelName,
            generationConfig = generationConfig {
                thinkingConfig = thinkingConfig {
                    thinkingLevel = level
                }
            },
            systemInstruction = systemPrompt
        )

    private val primaryModel by lazy {
        buildModel(modelName = "gemini-4-hydrogen", level = ThinkingLevel.LOW)
    }

    private val fallbackModel by lazy {
        buildModel(modelName = "gemini-3.5-flash-lite", level = ThinkingLevel.MINIMAL)
    }

    private fun isTransientAiFailure(e: Exception): Boolean {
        if (e is RequestTimeoutException || e is QuotaExceededException) return true
        if (e is ServerException) {
            val message = e.message.orEmpty().lowercase()
            if ("app check" in message || NON_TRANSIENT_HTTP_STATUS_REGEX.containsMatchIn(message)) {
                return false
            }
            return TRANSIENT_HTTP_STATUS_REGEX.containsMatchIn(message) ||
                TRANSIENT_PHRASES.any { it in message }
        }
        return false
    }

    private suspend fun <T> runWithFallback(block: suspend (GenerativeModel) -> T): T {
        try {
            return withTimeout(PRIMARY_TIMEOUT_MS) { block(primaryModel) }
        } catch (e: TimeoutCancellationException) {
            currentCoroutineContext().ensureActive()
            Log.w(TAG, "Primary AI timed out after ${PRIMARY_TIMEOUT_MS}ms; falling back", e)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            if (!isTransientAiFailure(e)) throw e
            Log.w(TAG, "Primary AI transient failure; falling back", e)
        }
        return withTimeout(FALLBACK_TIMEOUT_MS) { block(fallbackModel) }
    }

    fun buildWorkspaceContext(workspace: SupervisorWorkspace): String {
        val today = QafilahTime.todayRiyadh()
        val nowMins = QafilahTime.nowMinutesRiyadh()
        val slots = QafilahCopy.buildDoseSlots(workspace, today, nowMins)
        val missed = slots.filter { it.state == DoseSlotState.MISSED }
        val due = slots.filter { it.state == DoseSlotState.DUE }
        val upcoming = slots.filter { it.state == DoseSlotState.UPCOMING && kotlin.math.abs(it.minutesDelta) <= 180 }

        val groupMap = workspace.groups.associateBy { it.id }
        val careList = workspace.pilgrims.filter { it.healthStatus == "needs_care" || it.age >= 70 }
        val todayMoves = workspace.movements.filter { it.day == today }.sortedBy { it.timeLabel }
        val urgentInstr = workspace.instructions.filter { it.urgent }.take(5)

        return buildString {
            appendLine("=== لقطة حية لحالة القافلة الآن ($today بتوقيت مكة ${QafilahTime.formatArabic12h("%02d:%02d".format(nowMins / 60, nowMins % 60))}) ===")
            appendLine("اسم الحملة: ${workspace.campaign.title} | الفندق: ${workspace.campaign.hotelName.ifBlank { "غير محدد" }} | المشرف: ${workspace.campaign.supervisorName.ifBlank { "المشرف" }}")
            appendLine("مدة الرحلة: ${workspace.campaign.days} يوم | ${QafilahTime.tripDayLabel(workspace.campaign.startDate, workspace.campaign.days, today)}")
            if (workspace.campaign.arafahDate.isNotBlank()) {
                appendLine("تاريخ عرفة المحدد: ${workspace.campaign.arafahDate}")
            }
            appendLine("إجمالي الحجاج: ${workspace.pilgrims.size} (رجال: ${workspace.pilgrims.count { it.gender == "male" }}، سيدات: ${workspace.pilgrims.count { it.gender == "female" }}، فوق ٦٠: ${workspace.pilgrims.count { it.age >= 60 }}، رعاية خاصة: ${workspace.pilgrims.count { it.healthStatus == "needs_care" }})")
            appendLine("المجموعات (${workspace.groups.size}):")
            workspace.groups.forEach { g ->
                val count = workspace.pilgrims.count { it.groupId == g.id }
                appendLine("- ${g.name}: $count حاج | عمرة: ${g.umrahDate.ifBlank { "غير مجدولة" }} ${g.umrahTime} | نقطة التجمع: ${g.meetingPoint}")
            }
            appendLine("جرعات فائتة غير مؤكدة (${missed.size}):")
            missed.take(12).forEach {
                appendLine("- ${it.pilgrimName} (غرفة ${it.roomNo.ifBlank { "-" }}, هاتف ${it.pilgrimPhone}): ${it.medName} ${it.dose} الساعة ${it.timeLabel}")
            }
            appendLine("جرعات مستحقة الآن (${due.size}):")
            due.take(12).forEach {
                appendLine("- ${it.pilgrimName} (غرفة ${it.roomNo.ifBlank { "-" }}): ${it.medName} ${it.dose} الساعة ${it.timeLabel}")
            }
            appendLine("جرعات قادمة خلال ٣ ساعات: ${upcoming.size}")
            appendLine("حجاج أولوية الرعاية أو فوق ٧٠ (${careList.size}):")
            careList.take(15).forEach { p ->
                val gName = groupMap[p.groupId]?.name ?: "بدون مجموعة"
                appendLine("- ${p.fullName} (${p.age} سنة، $gName، غرفة ${p.roomNo}): ${p.conditions.ifBlank { p.healthEnum.arabicLabel }} | ملاحظات: ${p.commitments.ifBlank { p.notes }}")
            }
            appendLine("تحركات اليوم (${todayMoves.size}):")
            todayMoves.forEach { m ->
                appendLine("- ${m.timeLabel.ifBlank { "--:--" }} ${m.title} في ${m.place} (${m.notes})")
            }
            if (urgentInstr.isNotEmpty()) {
                appendLine("أحدث التعليمات العاجلة:")
                urgentInstr.forEach { appendLine("- ${it.body}") }
            }
        }
    }

    suspend fun streamAssistantReply(
        workspace: SupervisorWorkspace,
        history: List<AiChatMessage>,
        userQuestion: String,
        onChunk: (String) -> Unit
    ): String {
        val contextBlock = buildWorkspaceContext(workspace)
        val sdkHistory: List<Content> = history
            .filter { it.text.isNotBlank() && !it.isStreaming }
            .takeLast(10)
            .map { msg ->
                content(if (msg.isUser) "user" else "model") {
                    text(msg.text)
                }
            }

        val enrichedUserPrompt = """
            $contextBlock

            سؤال أو طلب المشرف الآن:
            $userQuestion
        """.trimIndent()

        return runWithFallback { model ->
            val chat = model.startChat(history = sdkHistory)
            val buffer = StringBuilder()
            chat.sendMessageStream(enrichedUserPrompt).collect { chunk ->
                val delta = chunk.text
                if (!delta.isNullOrEmpty()) {
                    buffer.append(delta)
                    onChunk(buffer.toString())
                }
            }
            buffer.toString().trim()
        }
    }

    suspend fun draftInstruction(
        workspace: SupervisorWorkspace,
        topicPrompt: String,
        targetLabel: String,
        urgent: Boolean
    ): String {
        val prompt = """
            بناءً على بيانات الحملة (${workspace.campaign.title} - فندق ${workspace.campaign.hotelName}):
            اكتب نص تعليمات جاهزاً ومباشراً لإرساله للحجاج إلى: "$targetLabel".
            ${if (urgent) "الرسالة عاجلة وتحتاج تنبيهاً واضحاً في بدايتها." else ""}
            المطلوب من المشرف: $topicPrompt
            أعد نص الرسالة فقط جاهزاً للإرسال في ٣ إلى ٥ أسطر بحد أقصى، بدون مقدمات أو شروحات جانبية.
        """.trimIndent()

        return runWithFallback { model ->
            val buffer = StringBuilder()
            model.generateContentStream(prompt).collect { chunk ->
                val delta = chunk.text
                if (!delta.isNullOrEmpty()) buffer.append(delta)
            }
            buffer.toString().trim()
        }
    }

    suspend fun summarizePilgrimCare(
        workspace: SupervisorWorkspace,
        pilgrim: Pilgrim
    ): String {
        val meds = workspace.medications.filter { it.pilgrimId == pilgrim.id }
        val groupName = workspace.groups.firstOrNull { it.id == pilgrim.groupId }?.name ?: "بدون مجموعة"
        val prompt = """
            لخّص ملف الحاج التالي للمشرف في ٣ نقاط عملية مركزة للمتابعة الميدانية:
            - الاسم: ${pilgrim.fullName} (${pilgrim.age} سنة، ${pilgrim.genderEnum.arabicLabel})
            - المجموعة: $groupName | الغرفة: ${pilgrim.roomNo.ifBlank { "غير محدد" }}
            - الحالة الصحية: ${pilgrim.healthEnum.arabicLabel}
            - الأمراض/التفاصيل: ${pilgrim.conditions.ifBlank { "لا يوجد" }}
            - العادات: ${pilgrim.habits.ifBlank { "لا يوجد" }}
            - الالتزامات/الاحتياجات الخاصة: ${pilgrim.commitments.ifBlank { "لا يوجد" }}
            - ملاحظات المشرف: ${pilgrim.notes.ifBlank { "لا يوجد" }}
            - الأدوية: ${if (meds.isEmpty()) "لا توجد أدوية مسجلة" else meds.joinToString("؛ ") { "${it.name} (${it.dose}) في ${it.times.joinToString(",")}" }}
        """.trimIndent()

        return runWithFallback { model ->
            val buffer = StringBuilder()
            model.generateContentStream(prompt).collect { chunk ->
                val delta = chunk.text
                if (!delta.isNullOrEmpty()) buffer.append(delta)
            }
            buffer.toString().trim()
        }
    }
}
