package com.example.data

import android.graphics.Bitmap
import android.util.Log
import com.example.model.AiCaptureAnalysisResult
import com.example.model.AiChatMessage
import com.example.model.AiCommandType
import com.example.model.AiDetectedItem
import com.example.model.AiRoutingDestination
import com.example.model.DoseSlotState
import com.example.model.OwnerScope
import com.example.model.PendingAiAction
import com.example.model.Pilgrim
import com.example.model.QafilahCopy
import com.example.model.QafilahTime
import com.example.model.ReportType
import com.example.model.SupervisorWorkspace
import com.google.firebase.Firebase
import com.google.firebase.ai.GenerativeModel
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.Content
import com.google.firebase.ai.type.QuotaExceededException
import com.google.firebase.ai.type.RequestTimeoutException
import com.google.firebase.ai.type.Schema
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
import org.json.JSONObject
import java.util.UUID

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

data class StructuredAssistantResponse(
    val replyText: String,
    val pendingAction: PendingAiAction? = null
)

class AiAssistantRepository {

    private val systemPrompt = content {
        text(
            """
            أنت "مساعد قافلة" — المساعد التنفيذي الذكي لمشرف بعثة الحج (نظام حج التمتع).
            دورك مساعدة المشرف عملياً ولوجستياً وطبياً وإرشادياً، والتحكم السريع بجميع أقسام التطبيق.
            قواعدك الأساسية:
            1. التزم دائماً ببيانات القافلة الحقيقية المرفقة في سياق الطلب (استخدم المعرّفات الحقيقية id عند توفرها) ولا تخترع أسماء حجاج أو غرفاً أو أدوية غير موجودة.
            2. عند السؤال عن الحالات الحرجة أو التنبيهات، ابدأ بتنبيهات المشرف المفتوحة، ثم المتأخرين عن المجموعة، ثم الجرعات الفائتة (missed)، ثم المستحقة (due)، ثم حالات الرعاية الخاصة وكبار السن.
            3. تنفذ أوامر التصفح والبحث والتقارير فوراً داخل التطبيق دون انتظار موافقة:
               - فتح شاشة (NAVIGATE):
                 * dashboard (الرئيسية)، mashaaer_map (خريطة تتبع المواقع في المشاعر)، pharmacy (الصيدلية والمخزون والجرعات)، ai_capture (التصوير والتحليل الذكي)، ai_audio (التحليل الصوتي وتفكيك الملاحظات)، supplies_archive (العهدة والأرشيف)، alerts (التنبيهات والطوارئ)، linking (مركز الربط وQR)، instructions (التعليمات والتعميم)، rituals (المناسك)، caravan / pilgrims (قائمة الحجاج)، groups (المجموعات)، trip (جدول الرحلة)، reports (مركز التقارير والإحصائيات)، reports_export (تصدير PDF/CSV)، settings (الإعدادات والمظهر والوضع الداكن وحجم الخط)، join (انضمام حاج)، أو `pilgrim:<id>` لفتح ملف حاج معين مباشرة.
               - البحث والتصفية والترتيب في الحجاج (SEARCH_PILGRIMS): استخدم searchQuery أو pilgrimFilter (ALL, DELAYED, CARE, OVER60, MALE, FEMALE, UNASSIGNED) أو pilgrimSort (NAME, ROOM, GROUP, HEALTH).
               - تجهيز وفتح التقارير الاحترافية (CREATE_REPORT): حدد reportType المناسب (CAMPAIGN, PILGRIMS_LIST, PILGRIM, GROUP, DOSES, RITUALS, INSTRUCTIONS, LINKING) ومعه pilgrimId عند طلب تقرير حاج، أو groupId لتقرير مجموعة، أو pilgrimFilter لتقرير مجموعة فرعية مثل المتأخرين DELAYED أو الرعاية CARE أو كبار السن OVER60.
               في replyText، اذكر بوضوح أنه تم تنفيذ الطلب أو فتح الشاشة أو التقرير المطلوب مباشرة.
            4. أوامر التعديل والإنشاء والإرسال السريعة:
               - UPDATE_PILGRIM (تعديل بيانات حاج موجود فوراً: الغرفة roomNo، السرير bedNo، الفندق hotelName، الهاتف phone، العمر age، الجنس gender، الاسم الجديد newFullName، الحالة الصحية healthStatus، الأمراض conditions، العادات habits، الالتزامات commitments، الملاحظات notes، جهة الطوارئ egyptContactName/egyptContactPhone، نقل المجموعة groupId/groupName، أو التأخر delayFlagged — مرّر فقط الحقول التي طلب المشرف تعديلها).
               - ADD_PILGRIM (إضافة حاج جديد)
               - UPDATE_HEALTH (تغيير الحالة الصحية فقط مع تنبيه: healthy / chronic / needs_care)
               - EMERGENCY_HEALTH (إطلاق نداء طوارئ صحي عاجل لحاج تدهورت حالته الصحية)
               - FLAG_DELAY (تسجيل تأخر حاج عن المجموعة delayFlagged=true أو تأكيد انتظامه delayFlagged=false)
               - ASSIGN_GROUP (نقل حاج لمجموعة)
               - ADD_GROUP (إنشاء مجموعة جديدة)
               - CONFIRM_DOSE (تأكيد جرعة دواء)
               - SEND_INSTRUCTION (إرسال تعميم/تعليمات)
               - ADD_MOVEMENT (إضافة تحرك لجدول الرحلة)
               - GENERATE_PLAN (توليد خطة مناسك التمتع)
               - TOGGLE_RITUAL (تحديث إنجاز منسك)
               - ROTATE_CODE (توليد رمز تحقق 6 أرقام جديد لحاج)
               في replyText لأي أمر تعديل، اذكر التغيير المقترح بدقة ووضوح.
            5. إذا كان السؤال للاستفسار أو الفتوى أو التلخيص فقط دون تنفيذ إجراء، اجعل commandType = NONE.
            6. في المسائل الفقهية لحج التمتع، قدّم إرشادات عملية مرتبة مع التذكير بالرجوع لدار الإفتاء أو طبيب البعثة للحالات الطارئة.
            """.trimIndent()
        )
    }

    private val commandSchema = Schema.obj(
        properties = mapOf(
            "commandType" to Schema.enumeration(
                values = listOf(
                    "NONE",
                    "NAVIGATE",
                    "SEARCH_PILGRIMS",
                    "ADD_PILGRIM",
                    "UPDATE_PILGRIM",
                    "UPDATE_HEALTH",
                    "EMERGENCY_HEALTH",
                    "FLAG_DELAY",
                    "ASSIGN_GROUP",
                    "ADD_GROUP",
                    "CONFIRM_DOSE",
                    "SEND_INSTRUCTION",
                    "ADD_MOVEMENT",
                    "GENERATE_PLAN",
                    "TOGGLE_RITUAL",
                    "ROTATE_CODE",
                    "CREATE_REPORT"
                ),
                description = "نوع الأمر التنفيذي أو NONE"
            ),
            "summaryArabic" to Schema.string("وصف عربي مختصر للإجراء داخل بطاقة التنفيذ"),
            "targetScreen" to Schema.string("dashboard, mashaaer_map, pharmacy, ai_capture, ai_audio, supplies_archive, caravan, groups, pilgrims, trip, rituals, alerts, instructions, linking, join, reports, reports_export, settings, أو pilgrim:<id>"),
            "searchQuery" to Schema.string("كلمة بحث في أسماء الحجاج أو الغرف أو الأكواد"),
            "pilgrimFilter" to Schema.string("ALL, DELAYED, CARE, OVER60, MALE, FEMALE, UNASSIGNED"),
            "pilgrimSort" to Schema.string("NAME, ROOM, GROUP, HEALTH"),
            "pilgrimName" to Schema.string("اسم الحاج الحالي المراد تعديله أو فتحه"),
            "pilgrimId" to Schema.string("معرّف الحاج الحقيقي من القائمة"),
            "newFullName" to Schema.string("الاسم الجديد للحاج فقط عند طلب تغيير الاسم"),
            "gender" to Schema.string("male أو female فقط عند التعديل أو الإضافة"),
            "age" to Schema.integer("العمر الجديد فقط عند التعديل أو الإضافة"),
            "phone" to Schema.string("رقم الهاتف الجديد"),
            "roomNo" to Schema.string("رقم الغرفة الجديد"),
            "bedNo" to Schema.string("رقم السرير الجديد"),
            "hotelName" to Schema.string("اسم الفندق الجديد للحاج"),
            "healthStatus" to Schema.string("healthy أو chronic أو needs_care"),
            "conditions" to Schema.string("الأمراض أو التاريخ الصحي"),
            "habits" to Schema.string("العادات الصحية أو اليومية"),
            "commitments" to Schema.string("الالتزامات أو الاحتياجات الخاصة"),
            "notes" to Schema.string("ملاحظات المشرف الإضافية"),
            "egyptContactName" to Schema.string("اسم جهة اتصال الطوارئ"),
            "egyptContactPhone" to Schema.string("هاتف جهة اتصال الطوارئ"),
            "delayFlagged" to Schema.boolean("true لتسجيل تأخر الحاج، false لتأكيد انتظامه"),
            "groupName" to Schema.string("اسم المجموعة"),
            "groupId" to Schema.string("معرّف المجموعة الحقيقي"),
            "groupMeetingPoint" to Schema.string("نقطة تجمع المجموعة الجديدة"),
            "medicationId" to Schema.string("معرّف الدواء الحقيقي"),
            "medName" to Schema.string("اسم الدواء"),
            "timeLabel" to Schema.string("HH:MM"),
            "instructionBody" to Schema.string("نص التعميم الكامل أو سبب التأخر"),
            "urgent" to Schema.boolean("عاجل أم لا"),
            "movementTitle" to Schema.string("عنوان التحرك"),
            "movementKind" to Schema.string("umrah, tawaf, sai, gathering, transfer, mina, arafah, muzdalifah, jamarat, rest, other"),
            "movementDay" to Schema.string("YYYY-MM-DD"),
            "movementPlace" to Schema.string("المكان"),
            "arafahDate" to Schema.string("YYYY-MM-DD"),
            "ritualKey" to Schema.string("مفتاح المنسك من القائمة"),
            "ritualCompleted" to Schema.boolean("مكتمل أم لا"),
            "reportType" to Schema.string("CAMPAIGN, PILGRIMS_LIST, PILGRIM, GROUP, DOSES, RITUALS, INSTRUCTIONS, LINKING")
        ),
        optionalProperties = listOf(
            "targetScreen", "searchQuery", "pilgrimFilter", "pilgrimSort",
            "pilgrimName", "pilgrimId", "newFullName", "gender", "age", "phone",
            "roomNo", "bedNo", "hotelName", "healthStatus", "conditions", "habits",
            "commitments", "notes", "egyptContactName", "egyptContactPhone",
            "delayFlagged", "groupName", "groupId",
            "groupMeetingPoint", "medicationId", "medName",
            "timeLabel", "instructionBody", "urgent", "movementTitle", "movementKind",
            "movementDay", "movementPlace", "arafahDate", "ritualKey", "ritualCompleted",
            "reportType"
        )
    )

    private val chatResponseSchema = Schema.obj(
        properties = mapOf(
            "replyText" to Schema.string("الرد العربي المفصل للمشرف"),
            "command" to commandSchema
        )
    )

    private fun buildStructuredChatModel(modelName: String, level: ThinkingLevel): GenerativeModel =
        Firebase.ai.generativeModel(
            modelName = modelName,
            generationConfig = generationConfig {
                responseMimeType = "application/json"
                responseSchema = chatResponseSchema
                maxOutputTokens = 4096
                thinkingConfig = thinkingConfig {
                    thinkingLevel = level
                }
            },
            systemInstruction = systemPrompt
        )

    private fun buildPlainTextModel(modelName: String, level: ThinkingLevel): GenerativeModel =
        Firebase.ai.generativeModel(
            modelName = modelName,
            generationConfig = generationConfig {
                maxOutputTokens = 2048
                thinkingConfig = thinkingConfig {
                    thinkingLevel = level
                }
            },
            systemInstruction = systemPrompt
        )

    private val primaryChatModel by lazy {
        buildStructuredChatModel(modelName = "gemini-4-hydrogen", level = ThinkingLevel.LOW)
    }

    private val fallbackChatModel by lazy {
        buildStructuredChatModel(modelName = "gemini-3.5-flash-lite", level = ThinkingLevel.MINIMAL)
    }

    private val primaryTextModel by lazy {
        buildPlainTextModel(modelName = "gemini-4-hydrogen", level = ThinkingLevel.LOW)
    }

    private val fallbackTextModel by lazy {
        buildPlainTextModel(modelName = "gemini-3.5-flash-lite", level = ThinkingLevel.MINIMAL)
    }

    private val captureSystemPrompt = content {
        text(
            """
            أنت محلل ذكاء اصطناعي خبير في الفرز والعدّ والتفكيك والتصنيف لإدارة بعثة حج وعمرة ("قافلة").
            مهمتك عند استلام صورة أو تسجيل صوتي من المشرف:
            1. التعرّف بدقة على كل دواء أو مستلزم أو جهاز طبي أو غرض أو وثيقة أو طلب/تعليمات.
            2. فرز وعدّ الوحدات الفردية بدقة متناهية (إذا ظهرت ٣ علب بانادول + جهاز ضغط + ٢ شريط فيتامين، أخرج كل صنف في عنصر منفصل بعدده الحقيقي).
            3. تفكيك أي محتوى أو أمر صوتي مركّب إلى أجزاء مستقلة ليُوزّع كل جزء في قسمه المناسب داخل التطبيق:
               - PHARMACY_INVENTORY: دواء يضاف إلى مخزون صيدلية البعثة.
               - PILGRIM_MEDICATION: دواء يُدرج في جدول جرعات حاج محدد (مع suggestedDose و suggestedTimes).
               - DISPENSE_TO_PILGRIM: دواء يُصرف فوراً لحاج محدد.
               - SUPERVISOR_SUPPLY: عهدة أو جهاز أو مستلزم لوجستي يخص المشرف/القافلة ويُضاف لمخزن العهدة.
               - PILGRIM_BELONGING_NOTE: متعلقات، حقيبة، جهاز خاص، جواز/بطاقة أو أمانة تخص حاجاً محدداً.
               - SUPERVISOR_INSTRUCTION: توجيه أو تنبيه أو تعليمات يُنشر في قسم التعليمات.
               - ARCHIVE_ONLY: سجل يُكتفى بأرشفته دون تعديل المخازن.
            4. ميّز دائماً بين ما يخص المشرف/القافلة (supervisor) وما يخص حاجاً محدداً (pilgrim) وطابق اسم الحاج ومعرّفه من سياق القافلة المرفق متى ذُكر.
            5. عند تحليل الصوت، اكتب التفريغ النصي العربي الدقيق في transcript. أخرج البيانات باللغة العربية الواضحة وبحسب المخطط المطلوب فقط.
            """.trimIndent()
        )
    }

    private val detectedItemSchema = Schema.obj(
        properties = mapOf(
            "itemName" to Schema.string("اسم الصنف الدوائي أو العهدة أو التوجيه"),
            "itemKind" to Schema.enumeration(
                values = listOf("medication", "supply", "instruction"),
                description = "نوع العنصر المفكك"
            ),
            "category" to Schema.string("للدواء: chronic, painkiller, antibiotic, respiratory, digestive, vitamins, other. وللمستلزمات: medical_device, mobility, pilgrim_belonging, documents, camp_logistics, hydration, safety, other"),
            "specs" to Schema.string("التركيز أو المواصفات المختصرة مثل 500mg أو النوع/المقاس"),
            "unitLabel" to Schema.string("وحدة العدّ بالعربية مثل علبة، شريط، قرص، قطعة، كرسي، حقيبة، زجاجة"),
            "medUnit" to Schema.enumeration(
                values = listOf("tablet", "capsule", "strip", "box", "bottle", "inhaler", "ampoule", "sachet"),
                description = "وحدة الدواء القياسية"
            ),
            "quantity" to Schema.integer("عدد الوحدات المعدودة أو المذكورة (١ فأكثر)"),
            "expiryDate" to Schema.string("تاريخ الصلاحية YYYY-MM-DD إن ظهر أو فارغ"),
            "ownerScope" to Schema.enumeration(
                values = listOf("supervisor", "pilgrim"),
                description = "الجهة المالكة: المشرف/القافلة أو حاج محدد"
            ),
            "matchedPilgrimId" to Schema.string("معرّف الحاج الحقيقي من القائمة المرفقة أو فارغ"),
            "matchedPilgrimName" to Schema.string("اسم الحاج المقترح أو فارغ"),
            "destination" to Schema.enumeration(
                values = listOf(
                    "PHARMACY_INVENTORY",
                    "PILGRIM_MEDICATION",
                    "DISPENSE_TO_PILGRIM",
                    "SUPERVISOR_SUPPLY",
                    "PILGRIM_BELONGING_NOTE",
                    "SUPERVISOR_INSTRUCTION",
                    "ARCHIVE_ONLY"
                ),
                description = "القسم المستهدف داخل البرنامج"
            ),
            "suggestedDose" to Schema.string("الجرعة اليومية المقترحة عند إضافته لجدول حاج"),
            "suggestedTimes" to Schema.array(
                items = Schema.string(),
                description = "مواعيد بصيغة HH:MM مثل 08:00"
            ),
            "storageLocation" to Schema.string("موقع الحفظ مثل صيدلية القافلة أو غرفة ٢٠٢"),
            "notes" to Schema.string("تفاصيل إضافية مختصرة")
        ),
        optionalProperties = listOf(
            "specs", "medUnit", "expiryDate", "matchedPilgrimId", "matchedPilgrimName",
            "suggestedDose", "suggestedTimes", "storageLocation", "notes"
        )
    )

    private val aiCaptureAnalysisSchema = Schema.obj(
        properties = mapOf(
            "title" to Schema.string("عنوان موجز لما تم التقاطه أو تسجيله"),
            "captureSummary" to Schema.string("ملخص واضح للأصناف المفروزة والوحدات المعدودة وتوزيعها"),
            "transcript" to Schema.string("النص المفرّغ من التسجيل الصوتي أو فارغ للصورة"),
            "detectedItems" to Schema.array(
                items = detectedItemSchema,
                description = "قائمة العناصر المفككة والجاهزة للتوزيع والأرشفة"
            )
        ),
        optionalProperties = listOf("transcript")
    )

    private fun buildCaptureAnalysisModel(modelName: String, level: ThinkingLevel): GenerativeModel =
        Firebase.ai.generativeModel(
            modelName = modelName,
            generationConfig = generationConfig {
                responseMimeType = "application/json"
                responseSchema = aiCaptureAnalysisSchema
                maxOutputTokens = 8192
                thinkingConfig = thinkingConfig {
                    thinkingLevel = level
                }
            },
            systemInstruction = captureSystemPrompt
        )

    private val primaryCaptureModel by lazy {
        buildCaptureAnalysisModel(modelName = "gemini-4-hydrogen", level = ThinkingLevel.LOW)
    }

    private val fallbackCaptureModel by lazy {
        buildCaptureAnalysisModel(modelName = "gemini-3.5-flash-lite", level = ThinkingLevel.MINIMAL)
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

    private suspend fun <T> runWithFallback(
        primary: GenerativeModel,
        fallback: GenerativeModel,
        block: suspend (GenerativeModel) -> T
    ): T {
        try {
            return withTimeout(PRIMARY_TIMEOUT_MS) { block(primary) }
        } catch (e: TimeoutCancellationException) {
            currentCoroutineContext().ensureActive()
            Log.w(TAG, "Primary AI timed out after ${PRIMARY_TIMEOUT_MS}ms; falling back", e)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            if (!isTransientAiFailure(e)) throw e
            Log.w(TAG, "Primary AI transient failure; falling back", e)
        }
        return withTimeout(FALLBACK_TIMEOUT_MS) { block(fallback) }
    }

    fun buildWorkspaceContext(workspace: SupervisorWorkspace): String {
        val today = QafilahTime.todayRiyadh()
        val nowMins = QafilahTime.nowMinutesRiyadh()
        val slots = QafilahCopy.buildDoseSlots(workspace, today, nowMins)
        val missed = slots.filter { it.state == DoseSlotState.MISSED }
        val due = slots.filter { it.state == DoseSlotState.DUE }
        val upcoming = slots.filter { it.state == DoseSlotState.UPCOMING && kotlin.math.abs(it.minutesDelta) <= 180 }

        val groupMap = workspace.groups.associateBy { it.id }
        val ritualMap = workspace.ritualSteps.associateBy { it.stepKey }

        return buildString {
            appendLine("=== لقطة حية لحالة القافلة ($today بتوقيت مكة ${QafilahTime.formatArabic12h("%02d:%02d".format(nowMins / 60, nowMins % 60))}) ===")
            appendLine("الحملة: ${workspace.campaign.title} | الفندق: ${workspace.campaign.hotelName.ifBlank { "غير محدد" }} | المشرف: ${workspace.campaign.supervisorName.ifBlank { "المشرف" }}")
            appendLine("مدة الرحلة: ${workspace.campaign.days} يوم | ${QafilahTime.tripDayLabel(workspace.campaign.startDate, workspace.campaign.days, today)}")
            if (workspace.campaign.arafahDate.isNotBlank()) {
                appendLine("تاريخ عرفة: ${workspace.campaign.arafahDate}")
            }
            val openAlerts = workspace.alerts.filter { !it.resolved }
            val delayedCount = workspace.pilgrims.count { it.delayStatus == "delayed" }
            appendLine("إجمالي الحجاج: ${workspace.pilgrims.size} (رعاية خاصة: ${workspace.pilgrims.count { it.healthStatus == "needs_care" }} | متأخرون عن المجموعة: $delayedCount)")
            if (openAlerts.isNotEmpty()) {
                appendLine("تنبيهات المشرف المفتوحة (${openAlerts.size}):")
                openAlerts.take(15).forEach { a ->
                    appendLine("- [${a.alertType}] ${a.title}: ${a.message}")
                }
            }
            appendLine("المجموعات (${workspace.groups.size}):")
            workspace.groups.forEach { g ->
                val count = workspace.pilgrims.count { it.groupId == g.id }
                appendLine("- [id=${g.id}] ${g.name}: $count حاج | عمرة: ${g.umrahDate.ifBlank { "غير مجدولة" }} ${g.umrahTime} | التجمع: ${g.meetingPoint}")
            }
            appendLine("الحجاج (${workspace.pilgrims.size}):")
            workspace.pilgrims.take(120).forEach { p ->
                val gName = groupMap[p.groupId]?.name ?: "بدون مجموعة"
                val delayTag = if (p.delayStatus == "delayed") " | متأخر" else ""
                appendLine("- [id=${p.id}] ${p.fullName} | غ:${p.roomNo.ifBlank { "-" }} | س:${p.bedNo.ifBlank { "-" }} | ه:${p.phone.ifBlank { "-" }} | ${p.age}س | ${p.healthEnum.arabicLabel}$delayTag | $gName")
            }
            appendLine("جرعات فائتة (${missed.size}):")
            missed.take(15).forEach {
                appendLine("- [pilgrimId=${it.pilgrimId}, medId=${it.medicationId}, time=${it.timeLabel}] ${it.pilgrimName}: ${it.medName} ${it.dose} الساعة ${it.timeLabel}")
            }
            appendLine("جرعات مستحقة الآن (${due.size}):")
            due.take(15).forEach {
                appendLine("- [pilgrimId=${it.pilgrimId}, medId=${it.medicationId}, time=${it.timeLabel}] ${it.pilgrimName}: ${it.medName} ${it.dose} الساعة ${it.timeLabel}")
            }
            appendLine("جرعات قادمة خلال ٣ ساعات: ${upcoming.size}")
            val lowInv = workspace.medInventory.filter { it.isOutOfStock || it.isLowStock }
            appendLine("مخزون الصيدلية (${workspace.medInventory.size} صنف | منخفض/نافد: ${lowInv.size} | عمليات صرف مسجلة: ${workspace.dispenseLogs.size}):")
            workspace.medInventory.take(20).forEach { inv ->
                val flag = when {
                    inv.isOutOfStock -> " [نفد]"
                    inv.isLowStock -> " [منخفض]"
                    else -> ""
                }
                appendLine("- ${inv.name} ${inv.strength}: ${inv.quantity} ${inv.unitEnum.arabicLabel}$flag")
            }
            if (workspace.dispenseLogs.isNotEmpty()) {
                appendLine("آخر عمليات صرف الأدوية:")
                workspace.dispenseLogs.take(8).forEach { log ->
                    appendLine("- ${log.day}: صرف ${log.quantityDispensed} ${log.unitEnum.arabicLabel} من ${log.medicationName} لـ ${log.pilgrimName}")
                }
            }
            appendLine("مفاتيح مناسك التمتع وحالتها:")
            QafilahCopy.HAJJ_RITUALS_GUIDE.forEach { step ->
                val done = ritualMap[step.key]?.completed == true
                appendLine("- [ritualKey=${step.key}] ${step.title}: ${if (done) "مكتمل" else "غير مكتمل"}")
            }
            val todayMoves = workspace.movements.filter { it.day == today }.sortedBy { it.timeLabel }
            appendLine("تحركات اليوم (${todayMoves.size}):")
            todayMoves.forEach { m ->
                appendLine("- ${m.timeLabel.ifBlank { "--:--" }} ${m.title} في ${m.place}")
            }
            val activeSupSupplies = workspace.supplyItems.count { it.ownerScope == "supervisor" && !it.isArchived }
            val activePilgrimSupplies = workspace.supplyItems.count { it.ownerScope == "pilgrim" && !it.isArchived }
            appendLine("العهدة ومتعلقات الحجاج والأرشيف: عهدة المشرف النشطة=$activeSupSupplies | متعلقات الحجاج=$activePilgrimSupplies | سجلات أرشيف AI=${workspace.aiCaptureArchives.size}")
        }
    }

    suspend fun streamAssistantReply(
        workspace: SupervisorWorkspace,
        history: List<AiChatMessage>,
        userQuestion: String,
        onPartialReplyText: (String) -> Unit
    ): StructuredAssistantResponse {
        val contextBlock = buildWorkspaceContext(workspace)
        val sdkHistory: List<Content> = history
            .filter { it.text.isNotBlank() && !it.isStreaming }
            .takeLast(8)
            .map { msg ->
                content(if (msg.isUser) "user" else "model") {
                    text(msg.text)
                }
            }

        val enrichedUserPrompt = """
            $contextBlock

            طلب المشرف الآن:
            $userQuestion
        """.trimIndent()

        val rawJson = runWithFallback(primaryChatModel, fallbackChatModel) { model ->
            val chat = model.startChat(history = sdkHistory)
            val buffer = StringBuilder()
            chat.sendMessageStream(enrichedUserPrompt).collect { chunk ->
                val delta = chunk.text
                if (!delta.isNullOrEmpty()) {
                    buffer.append(delta)
                    extractPartialReplyField(buffer.toString())?.let { partial ->
                        if (partial.isNotBlank()) onPartialReplyText(partial)
                    }
                }
            }
            buffer.toString().trim()
        }

        return parseStructuredResponse(rawJson)
    }

    suspend fun streamVoiceCommandReply(
        workspace: SupervisorWorkspace,
        spokenCommand: String,
        onPartialReplyText: (String) -> Unit
    ): StructuredAssistantResponse {
        val contextBlock = buildWorkspaceContext(workspace)
        val enrichedPrompt = """
            $contextBlock

            أمر صوتي سريع من المشرف (نفّذ التصفح أو التقارير أو تعديل بيانات الحجاج بدقة):
            $spokenCommand
        """.trimIndent()

        // Use ultra-low-latency flash-lite first for quick voice commands, with primaryChatModel failover
        val rawJson = try {
            withTimeout(15_000L) {
                val buffer = StringBuilder()
                fallbackChatModel.generateContentStream(enrichedPrompt).collect { chunk ->
                    val delta = chunk.text
                    if (!delta.isNullOrEmpty()) {
                        buffer.append(delta)
                        extractPartialReplyField(buffer.toString())?.let { partial ->
                            if (partial.isNotBlank()) onPartialReplyText(partial)
                        }
                    }
                }
                buffer.toString().trim()
            }
        } catch (e: TimeoutCancellationException) {
            currentCoroutineContext().ensureActive()
            Log.w(TAG, "Fast voice command timed out; failing over to primary model", e)
            withTimeout(25_000L) {
                val buffer = StringBuilder()
                primaryChatModel.generateContentStream(enrichedPrompt).collect { chunk ->
                    val delta = chunk.text
                    if (!delta.isNullOrEmpty()) {
                        buffer.append(delta)
                        extractPartialReplyField(buffer.toString())?.let { partial ->
                            if (partial.isNotBlank()) onPartialReplyText(partial)
                        }
                    }
                }
                buffer.toString().trim()
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            if (!isTransientAiFailure(e)) throw e
            Log.w(TAG, "Fast voice command hit transient error; failing over to primary model", e)
            withTimeout(25_000L) {
                val buffer = StringBuilder()
                primaryChatModel.generateContentStream(enrichedPrompt).collect { chunk ->
                    val delta = chunk.text
                    if (!delta.isNullOrEmpty()) {
                        buffer.append(delta)
                        extractPartialReplyField(buffer.toString())?.let { partial ->
                            if (partial.isNotBlank()) onPartialReplyText(partial)
                        }
                    }
                }
                buffer.toString().trim()
            }
        }

        return parseStructuredResponse(rawJson)
    }

    private fun extractPartialReplyField(jsonSoFar: String): String? {
        val keyIdx = jsonSoFar.indexOf("\"replyText\"")
        if (keyIdx < 0) return null
        val colonIdx = jsonSoFar.indexOf(':', keyIdx + 11)
        if (colonIdx < 0) return null
        val quoteStart = jsonSoFar.indexOf('"', colonIdx + 1)
        if (quoteStart < 0) return null

        val sb = StringBuilder()
        var i = quoteStart + 1
        while (i < jsonSoFar.length) {
            val ch = jsonSoFar[i]
            if (ch == '\\' && i + 1 < jsonSoFar.length) {
                when (val next = jsonSoFar[i + 1]) {
                    'n' -> sb.append('\n')
                    't' -> sb.append('\t')
                    '"' -> sb.append('"')
                    '\\' -> sb.append('\\')
                    else -> sb.append(next)
                }
                i += 2
            } else if (ch == '"') {
                break
            } else {
                sb.append(ch)
                i++
            }
        }
        return sb.toString()
    }

    private fun parseStructuredResponse(rawJson: String): StructuredAssistantResponse {
        if (rawJson.isBlank()) {
            return StructuredAssistantResponse(replyText = "")
        }
        return try {
            val root = JSONObject(rawJson)
            val replyText = root.optString("replyText", "").trim()
            val cmdObj = root.optJSONObject("command")
            val typeStr = cmdObj?.optString("commandType", "NONE")?.uppercase()?.trim() ?: "NONE"
            val cmdType = runCatching { AiCommandType.valueOf(typeStr) }.getOrDefault(AiCommandType.NONE)

            val pendingAction = if (cmdObj != null && cmdType != AiCommandType.NONE) {
                val reportStr = cmdObj.optString("reportType", "CAMPAIGN").uppercase().trim()
                val reportType = runCatching { ReportType.valueOf(reportStr) }.getOrDefault(ReportType.CAMPAIGN)
                val rawAge = cmdObj.optLong("age", -1L)
                val rawGender = cmdObj.optString("gender", "").trim()
                val rawHealth = cmdObj.optString("healthStatus", "").trim()
                val hasAge = cmdObj.has("age") && !cmdObj.isNull("age") && rawAge > 0L
                val hasGender = cmdObj.has("gender") && rawGender.isNotBlank()
                val hasHealth = cmdObj.has("healthStatus") && rawHealth.isNotBlank()
                val hasDelay = cmdObj.has("delayFlagged") && !cmdObj.isNull("delayFlagged")

                PendingAiAction(
                    id = UUID.randomUUID().toString(),
                    commandType = cmdType,
                    summaryArabic = cmdObj.optString("summaryArabic", "").ifBlank { defaultCommandSummary(cmdType) },
                    targetScreen = cmdObj.optString("targetScreen", ""),
                    searchQuery = cmdObj.optString("searchQuery", ""),
                    pilgrimFilter = cmdObj.optString("pilgrimFilter", ""),
                    pilgrimSort = cmdObj.optString("pilgrimSort", ""),
                    pilgrimName = cmdObj.optString("pilgrimName", ""),
                    pilgrimId = cmdObj.optString("pilgrimId", ""),
                    newFullName = cmdObj.optString("newFullName", ""),
                    gender = rawGender.ifBlank { "male" },
                    age = if (rawAge > 0L) rawAge else 60L,
                    phone = cmdObj.optString("phone", ""),
                    roomNo = cmdObj.optString("roomNo", ""),
                    bedNo = cmdObj.optString("bedNo", ""),
                    hotelName = cmdObj.optString("hotelName", ""),
                    healthStatus = rawHealth.ifBlank { "healthy" },
                    conditions = cmdObj.optString("conditions", ""),
                    habits = cmdObj.optString("habits", ""),
                    commitments = cmdObj.optString("commitments", ""),
                    notes = cmdObj.optString("notes", ""),
                    egyptContactName = cmdObj.optString("egyptContactName", ""),
                    egyptContactPhone = cmdObj.optString("egyptContactPhone", ""),
                    hasAgeUpdate = hasAge,
                    hasGenderUpdate = hasGender,
                    hasHealthUpdate = hasHealth,
                    hasDelayUpdate = hasDelay,
                    delayFlagged = cmdObj.optBoolean("delayFlagged", true),
                    groupName = cmdObj.optString("groupName", ""),
                    groupId = cmdObj.optString("groupId", ""),
                    groupMeetingPoint = cmdObj.optString("groupMeetingPoint", ""),
                    medicationId = cmdObj.optString("medicationId", ""),
                    medName = cmdObj.optString("medName", ""),
                    timeLabel = cmdObj.optString("timeLabel", ""),
                    instructionBody = cmdObj.optString("instructionBody", ""),
                    urgent = cmdObj.optBoolean("urgent", false),
                    movementTitle = cmdObj.optString("movementTitle", ""),
                    movementKind = cmdObj.optString("movementKind", "gathering").ifBlank { "gathering" },
                    movementDay = cmdObj.optString("movementDay", ""),
                    movementPlace = cmdObj.optString("movementPlace", ""),
                    arafahDate = cmdObj.optString("arafahDate", ""),
                    ritualKey = cmdObj.optString("ritualKey", ""),
                    ritualCompleted = cmdObj.optBoolean("ritualCompleted", true),
                    reportType = reportType
                )
            } else {
                null
            }

            StructuredAssistantResponse(
                replyText = replyText.ifBlank { pendingAction?.summaryArabic ?: rawJson },
                pendingAction = pendingAction
            )
        } catch (e: Exception) {
            Log.w(TAG, "Failed to parse structured JSON; returning plain fallback", e)
            StructuredAssistantResponse(replyText = rawJson)
        }
    }

    private fun defaultCommandSummary(type: AiCommandType): String = when (type) {
        AiCommandType.NAVIGATE -> "الانتقال إلى القسم المطلوب"
        AiCommandType.SEARCH_PILGRIMS -> "تصفية وبحث في قائمة الحجاج"
        AiCommandType.ADD_PILGRIM -> "إضافة ملف حاج جديد للقافلة"
        AiCommandType.UPDATE_PILGRIM -> "تحديث بيانات الحاج"
        AiCommandType.UPDATE_HEALTH -> "تحديث الحالة الصحية وإصدار تنبيه"
        AiCommandType.EMERGENCY_HEALTH -> "إطلاق نداء طوارئ صحي عاجل للمتابعة الفورية"
        AiCommandType.FLAG_DELAY -> "تحديث حالة التأخر عن المجموعة وإصدار تنبيه"
        AiCommandType.ASSIGN_GROUP -> "تعيين الحاج لمجموعة"
        AiCommandType.ADD_GROUP -> "إضافة مجموعة جديدة للقافلة"
        AiCommandType.CONFIRM_DOSE -> "تأكيد أخذ جرعة دوائية"
        AiCommandType.SEND_INSTRUCTION -> "إرسال تعميم/تعليمات للحجاج"
        AiCommandType.ADD_MOVEMENT -> "إضافة تحرك جديد لجدول الرحلة"
        AiCommandType.GENERATE_PLAN -> "توليد جدول مناسك حج التمتع"
        AiCommandType.TOGGLE_RITUAL -> "تحديث حالة إنجاز منسك"
        AiCommandType.ROTATE_CODE -> "توليد رمز تحقق ٦ أرقام جديد للحاج"
        AiCommandType.CREATE_REPORT -> "تجهيز وفتح مركز التقارير الاحترافية"
        AiCommandType.NONE -> ""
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
            أعد نص الرسالة فقط جاهزاً للإرسال في ٣ إلى ٥ أسطر بحد أقصى، بدون مقدمات أو تنسيق JSON.
        """.trimIndent()

        return runWithFallback(primaryTextModel, fallbackTextModel) { model ->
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
            لخّص ملف الحاج التالي للمشرف في ٣ نقاط عملية مركزة للمتابعة الميدانية (نص عربي مباشر بدون JSON):
            - الاسم: ${pilgrim.fullName} (${pilgrim.age} سنة، ${pilgrim.genderEnum.arabicLabel})
            - المجموعة: $groupName | الغرفة: ${pilgrim.roomNo.ifBlank { "غير محدد" }}
            - الحالة الصحية: ${pilgrim.healthEnum.arabicLabel}
            - الأمراض/التفاصيل: ${pilgrim.conditions.ifBlank { "لا يوجد" }}
            - العادات: ${pilgrim.habits.ifBlank { "لا يوجد" }}
            - الالتزامات/الاحتياجات الخاصة: ${pilgrim.commitments.ifBlank { "لا يوجد" }}
            - ملاحظات المشرف: ${pilgrim.notes.ifBlank { "لا يوجد" }}
            - الأدوية: ${if (meds.isEmpty()) "لا توجد أدوية مسجلة" else meds.joinToString("؛ ") { "${it.name} (${it.dose}) في ${it.times.joinToString(",")}" }}
        """.trimIndent()

        return runWithFallback(primaryTextModel, fallbackTextModel) { model ->
            val buffer = StringBuilder()
            model.generateContentStream(prompt).collect { chunk ->
                val delta = chunk.text
                if (!delta.isNullOrEmpty()) buffer.append(delta)
            }
            buffer.toString().trim()
        }
    }

    suspend fun analyzeCapturedImage(
        workspace: SupervisorWorkspace,
        bitmap: Bitmap,
        preselectedPilgrim: Pilgrim? = null,
        extraHint: String = ""
    ): AiCaptureAnalysisResult {
        val promptText = buildCaptureUserPrompt(
            workspace = workspace,
            captureMode = "image",
            preselectedPilgrim = preselectedPilgrim,
            extraHint = extraHint
        )
        val inputContent = content {
            image(bitmap)
            text(promptText)
        }
        val rawJson = runWithFallback(primaryCaptureModel, fallbackCaptureModel) { model ->
            val buffer = StringBuilder()
            model.generateContentStream(inputContent).collect { chunk ->
                val delta = chunk.text
                if (!delta.isNullOrEmpty()) buffer.append(delta)
            }
            buffer.toString().trim()
        }
        return parseCaptureAnalysisJson(
            rawJson = rawJson,
            captureMode = "image",
            workspace = workspace,
            preselectedPilgrim = preselectedPilgrim
        )
    }

    suspend fun analyzeRecordedAudio(
        workspace: SupervisorWorkspace,
        audioBytes: ByteArray,
        mimeType: String = "audio/mp4",
        preselectedPilgrim: Pilgrim? = null,
        extraHint: String = ""
    ): AiCaptureAnalysisResult {
        require(audioBytes.isNotEmpty()) { "التسجيل الصوتي فارغ." }
        require(audioBytes.size <= 18 * 1024 * 1024) { "حجم التسجيل الصوتي يتجاوز الحد المسموح." }
        val promptText = buildCaptureUserPrompt(
            workspace = workspace,
            captureMode = "audio",
            preselectedPilgrim = preselectedPilgrim,
            extraHint = extraHint
        )
        val inputContent = content {
            inlineData(audioBytes, mimeType)
            text(promptText)
        }
        val rawJson = runWithFallback(primaryCaptureModel, fallbackCaptureModel) { model ->
            val buffer = StringBuilder()
            model.generateContentStream(inputContent).collect { chunk ->
                val delta = chunk.text
                if (!delta.isNullOrEmpty()) buffer.append(delta)
            }
            buffer.toString().trim()
        }
        return parseCaptureAnalysisJson(
            rawJson = rawJson,
            captureMode = "audio",
            workspace = workspace,
            preselectedPilgrim = preselectedPilgrim
        )
    }

    private fun buildCaptureUserPrompt(
        workspace: SupervisorWorkspace,
        captureMode: String,
        preselectedPilgrim: Pilgrim?,
        extraHint: String
    ): String = buildString {
        appendLine("الحملة: ${workspace.campaign.title} | الفندق: ${workspace.campaign.hotelName.ifBlank { "غير محدد" }}")
        appendLine("قائمة حجاج القافلة المتاحين للمطابقة (${workspace.pilgrims.size}):")
        workspace.pilgrims.take(60).forEach { p ->
            appendLine("- [id=${p.id}] ${p.fullName} (غرفة ${p.roomNo.ifBlank { "-" }} | ${p.healthEnum.arabicLabel})")
        }
        appendLine("الأدوية الموجودة حالياً في الصيدلية (${workspace.medInventory.size}):")
        workspace.medInventory.take(30).forEach { inv ->
            appendLine("- ${inv.name} ${inv.strength} (${inv.quantity} ${inv.unitEnum.arabicLabel})")
        }
        if (preselectedPilgrim != null) {
            appendLine("تنبيه السياق: المشرف يلتقط هذا المحتوى وهو داخل ملف الحاج [${preselectedPilgrim.fullName}] (id=${preselectedPilgrim.id}, غرفة=${preselectedPilgrim.roomNo}). اجعل ownerScope = pilgrim واربطه بهذا الحاج ما لم يظهر غرض عام للقافلة.")
        }
        if (extraHint.isNotBlank()) {
            appendLine("توضيح إضافي من المشرف: ${extraHint.trim()}")
        }
        if (captureMode == "image") {
            appendLine("حلّل الصورة المرفقة الآن: تعرّف على كل دواء أو مستلزم أو غرض، افحص الكميات الظاهرة بدقة، افصل كل صنف عن غيره، وحدد هل يخص المشرف/القافلة أم حاجاً، ووزّعه على القسم الأنسب.")
        } else {
            appendLine("استمع إلى التسجيل الصوتي المرفق وفرّغه حرفياً في transcript، ثم فكّك كل ما ذكره المتحدث إلى أصناف/أدوية/عهد/توجيهات مستقلة بأعدادها الصحيحة، وحدد هل تخص المشرف أم حاجاً، ووجّه كل جزء لقسمه الصحيح.")
        }
    }

    private fun parseCaptureAnalysisJson(
        rawJson: String,
        captureMode: String,
        workspace: SupervisorWorkspace,
        preselectedPilgrim: Pilgrim?
    ): AiCaptureAnalysisResult {
        if (rawJson.isBlank()) {
            throw IllegalStateException("لم يُرجع نموذج الذكاء الاصطناعي نتائج قابلة للعرض.")
        }
        val root = JSONObject(rawJson)
        val title = root.optString("title", "").trim()
            .ifBlank { if (captureMode == "image") "فحص ذكي بالصورة" else "تفكيك تسجيل صوتي ذكي" }
        val summary = root.optString("captureSummary", "").trim()
        val transcript = root.optString("transcript", "").trim()
        val itemsArr = root.optJSONArray("detectedItems")
        val detectedItems = buildList {
            if (itemsArr != null) {
                for (i in 0 until itemsArr.length()) {
                    val obj = itemsArr.optJSONObject(i) ?: continue
                    val itemName = obj.optString("itemName", "").trim()
                    if (itemName.isBlank()) continue
                    val rawKind = obj.optString("itemKind", "supply").trim().lowercase()
                    val itemKind = if (rawKind in listOf("medication", "supply", "instruction")) rawKind else "supply"
                    val rawOwner = obj.optString("ownerScope", "supervisor").trim().lowercase()
                    val rawPilgrimId = obj.optString("matchedPilgrimId", "").trim()
                    val rawPilgrimName = obj.optString("matchedPilgrimName", "").trim()
                    val matchedPilgrim = resolvePilgrimMatch(
                        workspace = workspace,
                        idHint = rawPilgrimId,
                        nameHint = rawPilgrimName,
                        fallback = if (rawOwner == "pilgrim") preselectedPilgrim else null
                    ) ?: if (preselectedPilgrim != null && rawOwner != "supervisor") preselectedPilgrim else null

                    val resolvedScope = when {
                        matchedPilgrim != null -> OwnerScope.PILGRIM
                        rawOwner == "pilgrim" -> OwnerScope.PILGRIM
                        else -> OwnerScope.SUPERVISOR
                    }
                    val parsedDest = AiRoutingDestination.fromWire(obj.optString("destination", ""))
                    val finalDest = coerceDestination(parsedDest, itemKind, resolvedScope, matchedPilgrim != null)
                    val timesArr = obj.optJSONArray("suggestedTimes")
                    val parsedTimes = buildList {
                        if (timesArr != null) {
                            for (t in 0 until timesArr.length()) {
                                QafilahTime.normalizeTimeLabel(timesArr.optString(t, ""))?.let { add(it) }
                            }
                        }
                    }.distinct().ifEmpty { listOf("08:00") }

                    val rawMedUnit = obj.optString("medUnit", "box").trim().lowercase()
                    val validMedUnit = if (rawMedUnit in listOf("tablet", "capsule", "strip", "box", "bottle", "inhaler", "ampoule", "sachet")) rawMedUnit else "box"
                    val qty = obj.optLong("quantity", 1L).coerceIn(1L, 10000L)

                    add(
                        AiDetectedItem(
                            id = UUID.randomUUID().toString(),
                            selected = true,
                            itemName = itemName.take(80),
                            itemKind = itemKind,
                            category = obj.optString("category", "other").trim().lowercase().ifBlank { "other" },
                            specs = obj.optString("specs", "").trim().take(120),
                            unitLabel = obj.optString("unitLabel", "قطعة").trim().ifBlank { "قطعة" }.take(24),
                            medUnit = validMedUnit,
                            quantity = qty,
                            expiryDate = obj.optString("expiryDate", "").trim().takeIf { it.length == 10 }.orEmpty(),
                            ownerScope = resolvedScope,
                            matchedPilgrimId = matchedPilgrim?.id.orEmpty(),
                            matchedPilgrimName = matchedPilgrim?.fullName ?: rawPilgrimName.take(80),
                            destination = finalDest,
                            suggestedDose = obj.optString("suggestedDose", "").trim().take(40),
                            suggestedTimes = parsedTimes,
                            storageLocation = obj.optString("storageLocation", "").trim().take(80),
                            notes = obj.optString("notes", "").trim().take(350)
                        )
                    )
                }
            }
        }
        return AiCaptureAnalysisResult(
            captureMode = captureMode,
            title = title.take(100),
            captureSummary = summary.ifBlank {
                "تم رصد ${QafilahTime.toArabicDigits(detectedItems.size)} صنف بإجمالي ${QafilahTime.toArabicDigits(detectedItems.sumOf { it.quantity }.toInt())} وحدة."
            }.take(800),
            transcript = transcript.take(2000),
            detectedItems = detectedItems
        )
    }

    private fun resolvePilgrimMatch(
        workspace: SupervisorWorkspace,
        idHint: String,
        nameHint: String,
        fallback: Pilgrim?
    ): Pilgrim? {
        if (idHint.isNotBlank()) {
            workspace.pilgrims.firstOrNull { it.id == idHint }?.let { return it }
        }
        if (nameHint.isNotBlank()) {
            val clean = nameHint.trim()
            workspace.pilgrims.firstOrNull {
                it.fullName.equals(clean, ignoreCase = true) ||
                    it.fullName.contains(clean, ignoreCase = true) ||
                    clean.contains(it.fullName, ignoreCase = true)
            }?.let { return it }
        }
        return fallback
    }

    private fun coerceDestination(
        dest: AiRoutingDestination,
        itemKind: String,
        scope: OwnerScope,
        hasPilgrim: Boolean
    ): AiRoutingDestination {
        return when {
            dest == AiRoutingDestination.PILGRIM_MEDICATION && !hasPilgrim -> AiRoutingDestination.PHARMACY_INVENTORY
            dest == AiRoutingDestination.DISPENSE_TO_PILGRIM && !hasPilgrim -> AiRoutingDestination.PHARMACY_INVENTORY
            dest == AiRoutingDestination.PILGRIM_BELONGING_NOTE && scope == OwnerScope.SUPERVISOR && !hasPilgrim ->
                AiRoutingDestination.SUPERVISOR_SUPPLY
            itemKind == "instruction" && dest == AiRoutingDestination.SUPERVISOR_SUPPLY ->
                AiRoutingDestination.SUPERVISOR_INSTRUCTION
            else -> dest
        }
    }
}
