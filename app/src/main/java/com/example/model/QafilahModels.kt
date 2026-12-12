package com.example.model

import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp

enum class Gender(val wireValue: String, val arabicLabel: String) {
    MALE("male", "رجل"),
    FEMALE("female", "سيدة");

    companion object {
        fun fromWire(value: String?): Gender =
            entries.firstOrNull { it.wireValue == value } ?: MALE
    }
}

enum class HealthStatus(val wireValue: String, val arabicLabel: String) {
    HEALTHY("healthy", "سليم"),
    CHRONIC("chronic", "مرض مزمن"),
    NEEDS_CARE("needs_care", "رعاية خاصة");

    companion object {
        fun fromWire(value: String?): HealthStatus =
            entries.firstOrNull { it.wireValue == value } ?: HEALTHY
    }
}

enum class DelayStatus(val wireValue: String, val arabicLabel: String) {
    ON_TIME("on_time", "منتظم مع المجموعة"),
    DELAYED("delayed", "متأخر عن المجموعة");

    companion object {
        fun fromWire(value: String?): DelayStatus =
            entries.firstOrNull { it.wireValue == value } ?: ON_TIME
    }
}

enum class SupervisorAlertType(val wireValue: String, val arabicLabel: String) {
    HEALTH_EMERGENCY("health_emergency", "نداء طوارئ صحي"),
    HEALTH_CHANGE("health_change", "تغيّر الحالة الصحية"),
    GROUP_DELAY("group_delay", "تأخر عن المجموعة"),
    LOW_STOCK("low_stock", "انخفاض مخزون الدواء");

    companion object {
        fun fromWire(value: String?): SupervisorAlertType =
            entries.firstOrNull { it.wireValue == value } ?: HEALTH_CHANGE
    }
}

enum class MedCategory(val wireValue: String, val arabicLabel: String) {
    CHRONIC("chronic", "أمراض مزمنة"),
    PAINKILLER("painkiller", "مسكن وخافض"),
    ANTIBIOTIC("antibiotic", "مضاد حيوي"),
    RESPIRATORY("respiratory", "جهاز تنفسي"),
    DIGESTIVE("digestive", "جهاز هضمي"),
    VITAMINS("vitamins", "فيتامينات وأملاح"),
    OTHER("other", "أخرى");

    companion object {
        fun fromWire(value: String?): MedCategory =
            entries.firstOrNull { it.wireValue == value } ?: OTHER
    }
}

enum class MedUnit(val wireValue: String, val arabicLabel: String) {
    TABLET("tablet", "قرص"),
    CAPSULE("capsule", "كبسولة"),
    STRIP("strip", "شريط"),
    BOX("box", "علبة"),
    BOTTLE("bottle", "زجاجة"),
    INHALER("inhaler", "بخاخ"),
    AMPOULE("ampoule", "أمبول"),
    SACHET("sachet", "كيس");

    companion object {
        fun fromWire(value: String?): MedUnit =
            entries.firstOrNull { it.wireValue == value } ?: TABLET
    }
}

enum class AlertSeverity(val wireValue: String, val arabicLabel: String) {
    HIGH("high", "عاجل"),
    MEDIUM("medium", "متابعة");

    companion object {
        fun fromWire(value: String?): AlertSeverity =
            entries.firstOrNull { it.wireValue == value } ?: HIGH
    }
}

enum class TargetType(val wireValue: String, val arabicLabel: String) {
    ALL("all", "جميع الحجاج"),
    GROUP("group", "مجموعة محددة"),
    PILGRIM("pilgrim", "حاج محدد");

    companion object {
        fun fromWire(value: String?): TargetType =
            entries.firstOrNull { it.wireValue == value } ?: ALL
    }
}

enum class DoseSlotState {
    TAKEN,
    DUE,
    MISSED,
    UPCOMING
}

enum class MovementKind(val wireValue: String, val arabicLabel: String) {
    UMRAH("umrah", "عمرة"),
    TAWAF("tawaf", "طواف"),
    SAI("sai", "سعي"),
    GATHERING("gathering", "تجمع"),
    TRANSFER("transfer", "انتقال"),
    MINA("mina", "منى"),
    ARAFAH("arafah", "عرفة"),
    MUZDALIFAH("muzdalifah", "مزدلفة"),
    JAMARAT("jamarat", "جمرات"),
    REST("rest", "استراحة"),
    OTHER("other", "أخرى");

    companion object {
        fun fromWire(value: String?): MovementKind =
            entries.firstOrNull { it.wireValue == value } ?: OTHER
    }
}

enum class SupplyCategory(val wireValue: String, val arabicLabel: String) {
    MEDICAL_DEVICE("medical_device", "أجهزة طبية ومستلزمات"),
    MOBILITY("mobility", "كراسي متحركة وتنقل"),
    PILGRIM_BELONGING("pilgrim_belonging", "أمتعة وحقائب الحجاج"),
    DOCUMENTS("documents", "جوازات وبطاقات ووثائق"),
    CAMP_LOGISTICS("camp_logistics", "لوجستيات ومستلزمات المخيم"),
    HYDRATION("hydration", "مياه وتغذية ومظلات"),
    SAFETY("safety", "سلامة وإسعافات"),
    OTHER("other", "مستلزمات أخرى");

    companion object {
        fun fromWire(value: String?): SupplyCategory =
            entries.firstOrNull { it.wireValue == value?.lowercase()?.trim() } ?: OTHER
    }
}

enum class OwnerScope(val wireValue: String, val arabicLabel: String) {
    SUPERVISOR("supervisor", "عهدة المشرف والقافلة"),
    PILGRIM("pilgrim", "خاص بحاج"),
    MIXED("mixed", "مشترك (المشرف والحجاج)");

    companion object {
        fun fromWire(value: String?): OwnerScope =
            entries.firstOrNull { it.wireValue == value?.lowercase()?.trim() } ?: SUPERVISOR
    }
}

enum class SupplyStatus(val wireValue: String, val arabicLabel: String) {
    ACTIVE("active", "نشط بالمخزن"),
    ARCHIVED("archived", "مؤرشف");

    companion object {
        fun fromWire(value: String?): SupplyStatus =
            entries.firstOrNull { it.wireValue == value?.lowercase()?.trim() } ?: ACTIVE
    }
}

enum class AiRoutingDestination(val wireValue: String, val arabicLabel: String) {
    PHARMACY_INVENTORY("PHARMACY_INVENTORY", "مخزون الصيدلية"),
    PILGRIM_MEDICATION("PILGRIM_MEDICATION", "جدول أدوية الحاج"),
    DISPENSE_TO_PILGRIM("DISPENSE_TO_PILGRIM", "صرف دواء لحاج"),
    SUPERVISOR_SUPPLY("SUPERVISOR_SUPPLY", "مخزن وعهدة المشرف"),
    PILGRIM_BELONGING_NOTE("PILGRIM_BELONGING_NOTE", "متعلقات ووثائق الحاج"),
    SUPERVISOR_INSTRUCTION("SUPERVISOR_INSTRUCTION", "توجيه/تنبيه للقافلة"),
    ARCHIVE_ONLY("ARCHIVE_ONLY", "أرشفة في السجل فقط");

    companion object {
        fun fromWire(value: String?): AiRoutingDestination =
            entries.firstOrNull { it.wireValue == value?.uppercase()?.trim() } ?: SUPERVISOR_SUPPLY
    }
}

enum class MashaaerZone(
    val wireValue: String,
    val arabicLabel: String,
    val shortLabel: String,
    val centerLat: Double,
    val centerLng: Double
) {
    HOTEL("hotel", "فندق الإقامة — مكة", "الفندق", 21.4178, 39.8260),
    HARAM("haram", "المسجد الحرام والكعبة", "الحرام", 21.4225, 39.8262),
    JAMARAT("jamarat", "جسر الجمرات", "الجمرات", 21.4207, 39.8732),
    MINA("mina", "مخيمات مشعر منى", "منى", 21.4133, 39.8933),
    MUZDALIFAH("muzdalifah", "مشعر مزدلفة", "مزدلفة", 21.3924, 39.9369),
    ARAFAT("arafat", "صعيد عرفات", "عرفات", 21.3549, 39.9841),
    MADINAH("madinah", "المدينة المنورة", "المدينة", 24.4672, 39.6112);

    companion object {
        fun fromWire(value: String?): MashaaerZone? =
            entries.firstOrNull { it.wireValue == value?.lowercase()?.trim() }
    }
}

@Keep
@IgnoreExtraProperties
data class Campaign(
    @DocumentId val id: String = "",
    val userId: String = "",
    val title: String = "قافلتي",
    val startDate: String = "",
    val days: Long = 30L,
    val hotelName: String = "",
    val supervisorName: String = "",
    val supervisorPhone: String = "",
    val notes: String = "",
    val arafahDate: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class Group(
    @DocumentId val id: String = "",
    val userId: String = "",
    val name: String = "",
    val umrahDate: String = "",
    val umrahTime: String = "",
    val meetingPoint: String = "لوبي الفندق",
    val notes: String = "",
    val sortOrder: Long = 0L,
    val locationZone: String = "hotel",
    val latitude: Double = 21.4178,
    val longitude: Double = 39.8260,
    val locationNote: String = "",
    val locationUpdatedAtMillis: Long = 0L,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    val zoneEnum: MashaaerZone get() = MashaaerZone.fromWire(locationZone) ?: MashaaerZone.HOTEL
}

@Keep
@IgnoreExtraProperties
data class Pilgrim(
    @DocumentId val id: String = "",
    val userId: String = "",
    val linkedUserId: String = "",
    val refCode: String = "",
    val accessCode: String = "",
    val fullName: String = "",
    val gender: String = "male",
    val age: Long = 60L,
    val phone: String = "",
    val passportNo: String = "",
    val visaNo: String = "",
    val qrPayload: String = "",
    val address: String = "",
    val country: String = "مصر",
    val hotelName: String = "",
    val roomNo: String = "",
    val bedNo: String = "",
    val egyptContactName: String = "",
    val egyptContactPhone: String = "",
    val healthStatus: String = "healthy",
    val delayStatus: String = "on_time",
    val delayNote: String = "",
    val conditions: String = "",
    val habits: String = "",
    val commitments: String = "",
    val groupId: String = "",
    val notes: String = "",
    val locationZone: String = "",
    val latitude: Double = 0.0,
    val longitude: Double = 0.0,
    val locationNote: String = "",
    val locationSource: String = "manual",
    val locationUpdatedAtMillis: Long = 0L,
    val demo: Boolean = false,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    val genderEnum: Gender get() = Gender.fromWire(gender)
    val healthEnum: HealthStatus get() = HealthStatus.fromWire(healthStatus)
    val delayEnum: DelayStatus get() = DelayStatus.fromWire(delayStatus)
    val hasExplicitGps: Boolean get() = locationSource == "gps" && latitude != 0.0 && longitude != 0.0

    fun effectiveZone(group: Group?): MashaaerZone =
        MashaaerZone.fromWire(locationZone) ?: group?.zoneEnum ?: MashaaerZone.HOTEL

    fun effectiveCoordinates(group: Group?): Pair<Double, Double> {
        if (latitude != 0.0 && longitude != 0.0) return latitude to longitude
        val explicitZone = MashaaerZone.fromWire(locationZone)
        if (explicitZone != null) return explicitZone.centerLat to explicitZone.centerLng
        if (group != null && group.latitude != 0.0 && group.longitude != 0.0) {
            return group.latitude to group.longitude
        }
        val fallback = group?.zoneEnum ?: MashaaerZone.HOTEL
        return fallback.centerLat to fallback.centerLng
    }

    fun effectiveLocationNote(group: Group?): String =
        locationNote.ifBlank { group?.locationNote.orEmpty() }
}

@Keep
@IgnoreExtraProperties
data class Medication(
    @DocumentId val id: String = "",
    val userId: String = "",
    val pilgrimId: String = "",
    val name: String = "",
    val dose: String = "",
    val times: List<String> = emptyList(),
    val notes: String = "",
    val active: Boolean = true,
    val stockItemId: String = "",
    val unitsPerDose: Long = 1L,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class MedicationInventoryItem(
    @DocumentId val id: String = "",
    val userId: String = "",
    val name: String = "",
    val category: String = "chronic",
    val strength: String = "",
    val unit: String = "tablet",
    val quantity: Long = 0L,
    val lowThreshold: Long = 10L,
    val expiryDate: String = "",
    val notes: String = "",
    val demo: Boolean = false,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    val categoryEnum: MedCategory get() = MedCategory.fromWire(category)
    val unitEnum: MedUnit get() = MedUnit.fromWire(unit)
    val isOutOfStock: Boolean get() = quantity <= 0L
    val isLowStock: Boolean get() = quantity in 1L..lowThreshold
}

@Keep
@IgnoreExtraProperties
data class MedicationDispenseLog(
    @DocumentId val id: String = "",
    val userId: String = "",
    val stockItemId: String = "",
    val medicationName: String = "",
    val pilgrimId: String = "",
    val pilgrimName: String = "",
    val quantityDispensed: Long = 1L,
    val unit: String = "tablet",
    val reason: String = "",
    val dispensedBy: String = "supervisor",
    val day: String = "",
    val demo: Boolean = false,
    @ServerTimestamp val dispensedAt: Timestamp? = null
) {
    val unitEnum: MedUnit get() = MedUnit.fromWire(unit)
}

@Keep
@IgnoreExtraProperties
data class DoseLog(
    @DocumentId val id: String = "",
    val supervisorUserId: String = "",
    val pilgrimId: String = "",
    val linkedUserId: String = "",
    val medicationId: String = "",
    val day: String = "",
    val timeLabel: String = "",
    val confirmedBy: String = "supervisor",
    @ServerTimestamp val confirmedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class Movement(
    @DocumentId val id: String = "",
    val userId: String = "",
    val title: String = "",
    val kind: String = "gathering",
    val day: String = "",
    val timeLabel: String = "",
    val place: String = "",
    val groupId: String = "",
    val notes: String = "",
    val source: String = "manual",
    val demo: Boolean = false,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    val kindEnum: MovementKind get() = MovementKind.fromWire(kind)
}

@Keep
@IgnoreExtraProperties
data class Instruction(
    @DocumentId val id: String = "",
    val userId: String = "",
    val body: String = "",
    val targetType: String = "all",
    val targetId: String = "",
    val urgent: Boolean = false,
    val demo: Boolean = false,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    val targetTypeEnum: TargetType get() = TargetType.fromWire(targetType)
}

@Keep
@IgnoreExtraProperties
data class InstructionRead(
    @DocumentId val id: String = "",
    val supervisorUserId: String = "",
    val instructionId: String = "",
    val pilgrimId: String = "",
    val linkedUserId: String = "",
    @ServerTimestamp val readAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class RitualStepProgress(
    @DocumentId val id: String = "",
    val userId: String = "",
    val stepKey: String = "",
    val completed: Boolean = false,
    val notes: String = "",
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class SupervisorAlert(
    @DocumentId val id: String = "",
    val userId: String = "",
    val alertType: String = "health_change",
    val pilgrimId: String = "",
    val pilgrimName: String = "",
    val roomNo: String = "",
    val groupId: String = "",
    val groupName: String = "",
    val title: String = "",
    val message: String = "",
    val severity: String = "high",
    val resolved: Boolean = false,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    val alertTypeEnum: SupervisorAlertType get() = SupervisorAlertType.fromWire(alertType)
    val severityEnum: AlertSeverity get() = AlertSeverity.fromWire(severity)
    val isEmergencyHealthAlert: Boolean
        get() = !resolved && (alertType == "health_emergency" || (alertType == "health_change" && severity == "high"))
}

@Keep
@IgnoreExtraProperties
data class AccessCode(
    @DocumentId val code: String = "",
    val supervisorUid: String = "",
    val pilgrimId: String = "",
    val linkedUserId: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class PilgrimLink(
    @DocumentId val pilgrimUserUid: String = "",
    val supervisorUid: String = "",
    val pilgrimId: String = "",
    val accessCode: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class InboxMed(
    val id: String = "",
    val name: String = "",
    val dose: String = "",
    val times: List<String> = emptyList(),
    val notes: String = ""
)

@Keep
@IgnoreExtraProperties
data class InboxMovement(
    val id: String = "",
    val title: String = "",
    val kind: String = "",
    val day: String = "",
    val timeLabel: String = "",
    val place: String = "",
    val notes: String = ""
)

@Keep
@IgnoreExtraProperties
data class InboxInstruction(
    val id: String = "",
    val body: String = "",
    val urgent: Boolean = false,
    val targetType: String = "all",
    val createdAtMillis: Long = 0L
)

@Keep
@IgnoreExtraProperties
data class PilgrimInbox(
    @DocumentId val id: String = "",
    val userId: String = "",
    val pilgrimId: String = "",
    val linkedUserId: String = "",
    val groupName: String = "",
    val umrahDate: String = "",
    val umrahTime: String = "",
    val umrahMeetingPoint: String = "",
    val meds: List<Map<String, Any>> = emptyList(),
    val movements: List<Map<String, Any>> = emptyList(),
    val instructions: List<Map<String, Any>> = emptyList(),
    @ServerTimestamp val updatedAt: Timestamp? = null
)

data class DoseSlotItem(
    val pilgrimId: String,
    val pilgrimName: String,
    val pilgrimPhone: String,
    val roomNo: String,
    val medicationId: String,
    val medName: String,
    val dose: String,
    val notes: String,
    val timeLabel: String,
    val state: DoseSlotState,
    val minutesDelta: Int,
    val log: DoseLog? = null
)

@Keep
@IgnoreExtraProperties
data class SupplyItem(
    @DocumentId val id: String = "",
    val userId: String = "",
    val name: String = "",
    val category: String = "other",
    val specs: String = "",
    val unitLabel: String = "قطعة",
    val quantity: Long = 1L,
    val ownerScope: String = "supervisor",
    val pilgrimId: String = "",
    val pilgrimName: String = "",
    val storageLocation: String = "",
    val status: String = "active",
    val source: String = "manual",
    val notes: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    val categoryEnum: SupplyCategory get() = SupplyCategory.fromWire(category)
    val ownerScopeEnum: OwnerScope get() = OwnerScope.fromWire(ownerScope)
    val statusEnum: SupplyStatus get() = SupplyStatus.fromWire(status)
    val isArchived: Boolean get() = status == "archived"
}

@Keep
@IgnoreExtraProperties
data class AiCaptureArchive(
    @DocumentId val id: String = "",
    val userId: String = "",
    val captureMode: String = "image",
    val title: String = "",
    val summary: String = "",
    val transcript: String = "",
    val ownerScope: String = "supervisor",
    val pilgrimId: String = "",
    val pilgrimName: String = "",
    val totalItems: Long = 0L,
    val totalUnits: Long = 0L,
    val itemsSummary: String = "",
    val routedSections: List<String> = emptyList(),
    val archivedOnly: Boolean = false,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    val ownerScopeEnum: OwnerScope get() = OwnerScope.fromWire(ownerScope)
}

data class AiDetectedItem(
    val id: String,
    val selected: Boolean = true,
    val itemName: String,
    val itemKind: String = "item", // medication | supply | instruction
    val category: String = "other",
    val specs: String = "",
    val unitLabel: String = "قطعة",
    val medUnit: String = "box",
    val quantity: Long = 1L,
    val expiryDate: String = "",
    val ownerScope: OwnerScope = OwnerScope.SUPERVISOR,
    val matchedPilgrimId: String = "",
    val matchedPilgrimName: String = "",
    val destination: AiRoutingDestination = AiRoutingDestination.SUPERVISOR_SUPPLY,
    val suggestedDose: String = "",
    val suggestedTimes: List<String> = listOf("08:00"),
    val storageLocation: String = "",
    val notes: String = ""
)

data class AiCaptureAnalysisResult(
    val captureMode: String, // "image" | "audio"
    val title: String,
    val captureSummary: String,
    val transcript: String = "",
    val detectedItems: List<AiDetectedItem> = emptyList()
)

data class SupervisorWorkspace(
    val campaign: Campaign = Campaign(),
    val groups: List<Group> = emptyList(),
    val pilgrims: List<Pilgrim> = emptyList(),
    val medications: List<Medication> = emptyList(),
    val medInventory: List<MedicationInventoryItem> = emptyList(),
    val dispenseLogs: List<MedicationDispenseLog> = emptyList(),
    val doseLogs: List<DoseLog> = emptyList(),
    val movements: List<Movement> = emptyList(),
    val instructions: List<Instruction> = emptyList(),
    val instructionReads: List<InstructionRead> = emptyList(),
    val ritualSteps: List<RitualStepProgress> = emptyList(),
    val alerts: List<SupervisorAlert> = emptyList(),
    val supplyItems: List<SupplyItem> = emptyList(),
    val aiCaptureArchives: List<AiCaptureArchive> = emptyList()
) {
    val hasDemoData: Boolean
        get() = pilgrims.any { it.demo } ||
            movements.any { it.demo } ||
            instructions.any { it.demo } ||
            medInventory.any { it.demo } ||
            dispenseLogs.any { it.demo }
}

data class PhoneBundle(
    val campaign: Campaign = Campaign(),
    val pilgrim: Pilgrim = Pilgrim(),
    val groupName: String = "",
    val umrahDate: String = "",
    val umrahTime: String = "",
    val umrahMeetingPoint: String = "",
    val meds: List<InboxMed> = emptyList(),
    val movements: List<InboxMovement> = emptyList(),
    val instructions: List<InboxInstruction> = emptyList(),
    val todayLogs: List<DoseLog> = emptyList(),
    val readInstructionIds: Set<String> = emptySet(),
    val isPreview: Boolean = false
)

enum class PilgrimSort(val label: String) {
    NAME("الاسم"),
    ROOM("الغرفة"),
    GROUP("المجموعة"),
    HEALTH("الحالة الصحية")
}

enum class PilgrimFilter(val label: String) {
    ALL("الكل"),
    DELAYED("متأخرون"),
    CARE("متابعة طبية"),
    OVER60("فوق ٦٠"),
    MALE("رجال"),
    FEMALE("سيدات"),
    UNASSIGNED("بدون مجموعة")
}

data class RitualGuideStep(
    val key: String,
    val stageTitle: String,
    val title: String,
    val ruling: String,
    val timing: String,
    val description: String,
    val dua: String,
    val supervisorTip: String
)

enum class ReportType(val arabicLabel: String, val subtitle: String) {
    CAMPAIGN("تقرير القافلة الشامل", "ملخص كامل للحجاج والمجموعات والأدوية والمناسك"),
    PILGRIMS_LIST("كشف قائمة الحجاج", "تصدير القائمة كاملة أو حسب التصفية والبحث الحالي"),
    PILGRIM("تقرير حالة حاج مفرد", "ملف طبي وسكني وجرعات حاج محدد"),
    GROUP("تقرير مجموعة محددة", "أعضاء المجموعة وموعد العمرة والحالات الصحية"),
    DOSES("تقرير الأدوية والمخزون", "الجرعات اليومية ومخزون الصيدلية وحركة الصرف للحجاج"),
    RITUALS("تقرير المناسك والتحركات", "تقدم مناسك حج التمتع وجدول التحركات"),
    INSTRUCTIONS("تقرير التعليمات ونسب القراءة", "التعميمات المرسلة ومتابعة اطلاع الحجاج"),
    LINKING("تقرير الربط ورموز التحقق", "حالة ربط هواتف الحجاج وأكواد ٦ أرقام")
}

data class ReportOptions(
    val includeContactAndHousing: Boolean = true,
    val includeMedicalDetails: Boolean = true,
    val includeMedications: Boolean = true,
    val includeGroupAndDelays: Boolean = true
)

enum class AiCommandType {
    NONE,
    NAVIGATE,
    SEARCH_PILGRIMS,
    ADD_PILGRIM,
    UPDATE_PILGRIM,
    UPDATE_HEALTH,
    EMERGENCY_HEALTH,
    FLAG_DELAY,
    ASSIGN_GROUP,
    ADD_GROUP,
    CONFIRM_DOSE,
    SEND_INSTRUCTION,
    ADD_MOVEMENT,
    GENERATE_PLAN,
    TOGGLE_RITUAL,
    ROTATE_CODE,
    CREATE_REPORT
}

data class PendingAiAction(
    val id: String,
    val commandType: AiCommandType,
    val summaryArabic: String,
    val targetScreen: String = "",
    val searchQuery: String = "",
    val pilgrimFilter: String = "",
    val pilgrimSort: String = "",
    val pilgrimName: String = "",
    val pilgrimId: String = "",
    val newFullName: String = "",
    val gender: String = "male",
    val age: Long = 60L,
    val phone: String = "",
    val roomNo: String = "",
    val bedNo: String = "",
    val hotelName: String = "",
    val healthStatus: String = "healthy",
    val conditions: String = "",
    val habits: String = "",
    val commitments: String = "",
    val notes: String = "",
    val egyptContactName: String = "",
    val egyptContactPhone: String = "",
    val hasAgeUpdate: Boolean = false,
    val hasGenderUpdate: Boolean = false,
    val hasHealthUpdate: Boolean = false,
    val hasDelayUpdate: Boolean = false,
    val delayFlagged: Boolean = true,
    val groupName: String = "",
    val groupId: String = "",
    val groupMeetingPoint: String = "",
    val medicationId: String = "",
    val medName: String = "",
    val timeLabel: String = "",
    val instructionBody: String = "",
    val urgent: Boolean = false,
    val movementTitle: String = "",
    val movementKind: String = "gathering",
    val movementDay: String = "",
    val movementPlace: String = "",
    val arafahDate: String = "",
    val ritualKey: String = "",
    val ritualCompleted: Boolean = true,
    val reportType: ReportType = ReportType.CAMPAIGN,
    val status: ActionExecutionStatus = ActionExecutionStatus.PENDING
) {
    val isReadOnlyImmediate: Boolean
        get() = commandType == AiCommandType.NAVIGATE ||
            commandType == AiCommandType.SEARCH_PILGRIMS ||
            commandType == AiCommandType.CREATE_REPORT
}

enum class ActionExecutionStatus {
    PENDING,
    EXECUTED,
    CANCELLED
}

data class AiChatMessage(
    val id: String,
    val isUser: Boolean,
    val text: String,
    val isStreaming: Boolean = false,
    val pendingAction: PendingAiAction? = null
)
