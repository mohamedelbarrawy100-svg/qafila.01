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
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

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
    val conditions: String = "",
    val habits: String = "",
    val commitments: String = "",
    val groupId: String = "",
    val notes: String = "",
    val demo: Boolean = false,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    val genderEnum: Gender get() = Gender.fromWire(gender)
    val healthEnum: HealthStatus get() = HealthStatus.fromWire(healthStatus)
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
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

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

data class SupervisorWorkspace(
    val campaign: Campaign = Campaign(),
    val groups: List<Group> = emptyList(),
    val pilgrims: List<Pilgrim> = emptyList(),
    val medications: List<Medication> = emptyList(),
    val doseLogs: List<DoseLog> = emptyList(),
    val movements: List<Movement> = emptyList(),
    val instructions: List<Instruction> = emptyList(),
    val instructionReads: List<InstructionRead> = emptyList()
) {
    val hasDemoData: Boolean
        get() = pilgrims.any { it.demo } || movements.any { it.demo } || instructions.any { it.demo }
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
    MALE("رجال"),
    FEMALE("سيدات"),
    OVER60("فوق ٦٠"),
    CARE("متابعة طبية"),
    UNASSIGNED("بدون مجموعة")
}

data class AiChatMessage(
    val id: String,
    val isUser: Boolean,
    val text: String,
    val isStreaming: Boolean = false
)
