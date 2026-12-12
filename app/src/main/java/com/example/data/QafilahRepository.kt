package com.example.data

import android.content.Context
import com.example.R
import com.example.core.OperationType
import com.example.core.handleFirestoreError
import com.example.model.AccessCode
import com.example.model.AiCaptureArchive
import com.example.model.AiDetectedItem
import com.example.model.AiRoutingDestination
import com.example.model.Campaign
import com.example.model.DoseLog
import com.example.model.Group
import com.example.model.HealthStatus
import com.example.model.InboxInstruction
import com.example.model.InboxMed
import com.example.model.InboxMovement
import com.example.model.Instruction
import com.example.model.InstructionRead
import com.example.model.MashaaerZone
import com.example.model.MedCategory
import com.example.model.MedUnit
import com.example.model.Medication
import com.example.model.MedicationDispenseLog
import com.example.model.MedicationInventoryItem
import com.example.model.Movement
import com.example.model.OwnerScope
import com.example.model.PhoneBundle
import com.example.model.Pilgrim
import com.example.model.PilgrimInbox
import com.example.model.PilgrimLink
import com.example.model.QafilahCopy
import com.example.model.QafilahTime
import com.example.model.RitualStepProgress
import com.example.model.SupervisorAlert
import com.example.model.SupervisorWorkspace
import com.example.model.SupplyCategory
import com.example.model.SupplyItem
import com.example.model.SupplyStatus
import com.google.firebase.Firebase
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.MetadataChanges
import com.google.firebase.firestore.Query
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await
import java.security.SecureRandom

class QafilahRepository(
    private val db: FirebaseFirestore
) {
    constructor(context: Context) : this(
        FirebaseFirestore.getInstance(
            context.applicationContext.getString(R.string.firestore_database_id)
        )
    )

    private val auth = Firebase.auth
    private val random = SecureRandom()

    private fun requireUserId(): String =
        auth.currentUser?.uid
            ?: throw IllegalStateException("يجب تسجيل الدخول بحساب جوجل أولاً.")

    private fun campaignRef(supUid: String) = db.collection("campaigns").document(supUid)
    private fun groupsCol(supUid: String) = campaignRef(supUid).collection("groups")
    private fun pilgrimsCol(supUid: String) = campaignRef(supUid).collection("pilgrims")
    private fun medsCol(supUid: String) = campaignRef(supUid).collection("medications")
    private fun medInventoryCol(supUid: String) = campaignRef(supUid).collection("medInventory")
    private fun dispenseLogsCol(supUid: String) = campaignRef(supUid).collection("dispenseLogs")
    private fun doseLogsCol(supUid: String) = campaignRef(supUid).collection("doseLogs")
    private fun movementsCol(supUid: String) = campaignRef(supUid).collection("movements")
    private fun instructionsCol(supUid: String) = campaignRef(supUid).collection("instructions")
    private fun readsCol(supUid: String) = campaignRef(supUid).collection("instructionReads")
    private fun inboxesCol(supUid: String) = campaignRef(supUid).collection("pilgrimInboxes")
    private fun ritualStepsCol(supUid: String) = campaignRef(supUid).collection("ritualSteps")
    private fun alertsCol(supUid: String) = campaignRef(supUid).collection("alerts")
    private fun supplyItemsCol(supUid: String) = campaignRef(supUid).collection("supplyItems")
    private fun aiCaptureArchivesCol(supUid: String) = campaignRef(supUid).collection("aiCaptureArchives")
    private fun accessCodesCol() = db.collection("accessCodes")
    private fun pilgrimLinksCol() = db.collection("pilgrimLinks")

    private fun <T> Flow<T>.handleListenerError(
        uid: String,
        op: OperationType,
        path: String
    ): Flow<T> = catch { error ->
        val fsErr = generateSequence(error) { it.cause }
            .filterIsInstance<FirebaseFirestoreException>()
            .firstOrNull()
        if (fsErr == null && error is CancellationException) throw error
        val toLog = fsErr ?: (error as? Exception)
        if (toLog != null && auth.currentUser?.uid == uid) {
            handleFirestoreError(toLog, op, path)
        }
        throw error
    }

    fun observePilgrimLink(uid: String): Flow<PilgrimLink?> = flow {
        if (uid.isBlank()) {
            emit(null)
            return@flow
        }
        val path = "pilgrimLinks/$uid"
        emitAll(
            pilgrimLinksCol().document(uid)
                .snapshots(MetadataChanges.EXCLUDE)
                .map { snap ->
                    if (snap.exists()) {
                        snap.toObject(PilgrimLink::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    } else null
                }
                .handleListenerError(uid, OperationType.GET, path)
        )
    }

    fun observeSupervisorWorkspace(supUid: String): Flow<SupervisorWorkspace> = flow {
        if (supUid.isBlank()) {
            emit(SupervisorWorkspace())
            return@flow
        }
        val campaignFlow = campaignRef(supUid).snapshots(MetadataChanges.EXCLUDE)
            .map { snap ->
                snap.toObject(Campaign::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    ?: Campaign(id = supUid, userId = supUid, startDate = QafilahTime.todayRiyadh())
            }
            .handleListenerError(supUid, OperationType.GET, "campaigns/$supUid")

        val groupsFlow = groupsCol(supUid).orderBy("sortOrder", Query.Direction.ASCENDING)
            .snapshots(MetadataChanges.EXCLUDE)
            .map { it.toObjects(Group::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) }
            .handleListenerError(supUid, OperationType.LIST, "campaigns/$supUid/groups")

        val pilgrimsFlow = pilgrimsCol(supUid)
            .snapshots(MetadataChanges.EXCLUDE)
            .map { snap ->
                snap.toObjects(Pilgrim::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    .sortedBy { it.refCode }
            }
            .handleListenerError(supUid, OperationType.LIST, "campaigns/$supUid/pilgrims")

        val medsFlow = medsCol(supUid)
            .snapshots(MetadataChanges.EXCLUDE)
            .map { it.toObjects(Medication::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) }
            .handleListenerError(supUid, OperationType.LIST, "campaigns/$supUid/medications")

        val logsFlow = doseLogsCol(supUid)
            .snapshots(MetadataChanges.EXCLUDE)
            .map { it.toObjects(DoseLog::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) }
            .handleListenerError(supUid, OperationType.LIST, "campaigns/$supUid/doseLogs")

        val movesFlow = movementsCol(supUid)
            .snapshots(MetadataChanges.EXCLUDE)
            .map { snap ->
                snap.toObjects(Movement::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    .sortedWith(compareBy({ it.day }, { it.timeLabel }))
            }
            .handleListenerError(supUid, OperationType.LIST, "campaigns/$supUid/movements")

        val instrFlow = instructionsCol(supUid)
            .snapshots(MetadataChanges.EXCLUDE)
            .map { snap ->
                snap.toObjects(Instruction::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    .sortedByDescending { it.createdAt?.seconds ?: 0L }
            }
            .handleListenerError(supUid, OperationType.LIST, "campaigns/$supUid/instructions")

        val readsFlow = readsCol(supUid)
            .snapshots(MetadataChanges.EXCLUDE)
            .map { it.toObjects(InstructionRead::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) }
            .handleListenerError(supUid, OperationType.LIST, "campaigns/$supUid/instructionReads")

        val ritualFlow = ritualStepsCol(supUid)
            .snapshots(MetadataChanges.EXCLUDE)
            .map { it.toObjects(RitualStepProgress::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) }
            .handleListenerError(supUid, OperationType.LIST, "campaigns/$supUid/ritualSteps")

        val medInventoryFlow = medInventoryCol(supUid)
            .snapshots(MetadataChanges.EXCLUDE)
            .map { snap ->
                snap.toObjects(MedicationInventoryItem::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    .sortedWith(
                        compareBy<MedicationInventoryItem>(
                            { if (it.isOutOfStock) 0 else if (it.isLowStock) 1 else 2 },
                            { it.name }
                        )
                    )
            }
            .handleListenerError(supUid, OperationType.LIST, "campaigns/$supUid/medInventory")

        val dispenseLogsFlow = dispenseLogsCol(supUid)
            .snapshots(MetadataChanges.EXCLUDE)
            .map { snap ->
                snap.toObjects(MedicationDispenseLog::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    .sortedByDescending { it.dispensedAt?.seconds ?: 0L }
            }
            .handleListenerError(supUid, OperationType.LIST, "campaigns/$supUid/dispenseLogs")

        val alertsFlow = alertsCol(supUid)
            .snapshots(MetadataChanges.EXCLUDE)
            .map { snap ->
                snap.toObjects(SupervisorAlert::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    .sortedWith(
                        compareBy<SupervisorAlert> { it.resolved }
                            .thenByDescending { it.createdAt?.seconds ?: 0L }
                    )
            }
            .handleListenerError(supUid, OperationType.LIST, "campaigns/$supUid/alerts")

        val supplyItemsFlow = supplyItemsCol(supUid)
            .snapshots(MetadataChanges.EXCLUDE)
            .map { snap ->
                snap.toObjects(SupplyItem::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    .sortedWith(
                        compareBy<SupplyItem> { it.isArchived }
                            .thenBy { it.ownerScope }
                            .thenByDescending { it.updatedAt?.seconds ?: 0L }
                    )
            }
            .handleListenerError(supUid, OperationType.LIST, "campaigns/$supUid/supplyItems")

        val aiCaptureArchivesFlow = aiCaptureArchivesCol(supUid)
            .snapshots(MetadataChanges.EXCLUDE)
            .map { snap ->
                snap.toObjects(AiCaptureArchive::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    .sortedByDescending { it.createdAt?.seconds ?: 0L }
            }
            .handleListenerError(supUid, OperationType.LIST, "campaigns/$supUid/aiCaptureArchives")

        val baseFlow = combine(campaignFlow, groupsFlow, pilgrimsFlow, medsFlow) { c, g, p, m ->
            SupervisorWorkspace(campaign = c, groups = g, pilgrims = p, medications = m)
        }
        val activityFlow = combine(logsFlow, movesFlow, instrFlow, readsFlow, ritualFlow) { l, mv, ins, r, rit ->
            QuadActivity(l, mv, ins, r, rit)
        }
        val pharmacyAndSuppliesFlow = combine(
            medInventoryFlow,
            dispenseLogsFlow,
            alertsFlow,
            supplyItemsFlow,
            aiCaptureArchivesFlow
        ) { inv, disp, alerts, supplies, archives ->
            SupplyAndPharmacyBundle(inv, disp, alerts, supplies, archives)
        }
        emitAll(
            combine(baseFlow, activityFlow, pharmacyAndSuppliesFlow) { base, act, extra ->
                base.copy(
                    medInventory = extra.inv,
                    dispenseLogs = extra.disp,
                    doseLogs = act.logs,
                    movements = act.moves,
                    instructions = act.instructions,
                    instructionReads = act.reads,
                    ritualSteps = act.rituals,
                    alerts = extra.alerts,
                    supplyItems = extra.supplies,
                    aiCaptureArchives = extra.archives
                )
            }
        )
    }

    private data class QuadActivity(
        val logs: List<DoseLog>,
        val moves: List<Movement>,
        val instructions: List<Instruction>,
        val reads: List<InstructionRead>,
        val rituals: List<RitualStepProgress>
    )

    private data class SupplyAndPharmacyBundle(
        val inv: List<MedicationInventoryItem>,
        val disp: List<MedicationDispenseLog>,
        val alerts: List<SupervisorAlert>,
        val supplies: List<SupplyItem>,
        val archives: List<AiCaptureArchive>
    )

    fun observePilgrimPhoneBundle(
        supervisorUid: String,
        pilgrimId: String,
        pilgrimUid: String
    ): Flow<PhoneBundle> = flow {
        if (supervisorUid.isBlank() || pilgrimId.isBlank() || pilgrimUid.isBlank()) {
            emit(PhoneBundle())
            return@flow
        }
        val campaignFlow = campaignRef(supervisorUid).snapshots(MetadataChanges.EXCLUDE)
            .map { snap ->
                snap.toObject(Campaign::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) ?: Campaign()
            }
            .handleListenerError(pilgrimUid, OperationType.GET, "campaigns/$supervisorUid")

        val pilgrimFlow = pilgrimsCol(supervisorUid).document(pilgrimId).snapshots(MetadataChanges.EXCLUDE)
            .map { snap ->
                snap.toObject(Pilgrim::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) ?: Pilgrim()
            }
            .handleListenerError(pilgrimUid, OperationType.GET, "campaigns/$supervisorUid/pilgrims/$pilgrimId")

        val inboxFlow = inboxesCol(supervisorUid).document(pilgrimId).snapshots(MetadataChanges.EXCLUDE)
            .map { snap ->
                snap.toObject(PilgrimInbox::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) ?: PilgrimInbox()
            }
            .handleListenerError(pilgrimUid, OperationType.GET, "campaigns/$supervisorUid/pilgrimInboxes/$pilgrimId")

        val logsFlow = doseLogsCol(supervisorUid)
            .whereEqualTo("linkedUserId", pilgrimUid)
            .snapshots(MetadataChanges.EXCLUDE)
            .map { it.toObjects(DoseLog::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) }
            .handleListenerError(pilgrimUid, OperationType.LIST, "campaigns/$supervisorUid/doseLogs")

        val readsFlow = readsCol(supervisorUid)
            .whereEqualTo("linkedUserId", pilgrimUid)
            .snapshots(MetadataChanges.EXCLUDE)
            .map { it.toObjects(InstructionRead::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) }
            .handleListenerError(pilgrimUid, OperationType.LIST, "campaigns/$supervisorUid/instructionReads")

        emitAll(
            combine(campaignFlow, pilgrimFlow, inboxFlow, logsFlow, readsFlow) { camp, pil, inbox, logs, reads ->
                val today = QafilahTime.todayRiyadh()
                PhoneBundle(
                    campaign = camp,
                    pilgrim = pil,
                    groupName = inbox.groupName,
                    umrahDate = inbox.umrahDate,
                    umrahTime = inbox.umrahTime,
                    umrahMeetingPoint = inbox.umrahMeetingPoint,
                    meds = inbox.meds.map { map ->
                        @Suppress("UNCHECKED_CAST")
                        InboxMed(
                            id = map["id"] as? String ?: "",
                            name = map["name"] as? String ?: "",
                            dose = map["dose"] as? String ?: "",
                            times = (map["times"] as? List<*>)?.mapNotNull { it as? String } ?: emptyList(),
                            notes = map["notes"] as? String ?: ""
                        )
                    },
                    movements = inbox.movements.map { map ->
                        InboxMovement(
                            id = map["id"] as? String ?: "",
                            title = map["title"] as? String ?: "",
                            kind = map["kind"] as? String ?: "gathering",
                            day = map["day"] as? String ?: "",
                            timeLabel = map["timeLabel"] as? String ?: "",
                            place = map["place"] as? String ?: "",
                            notes = map["notes"] as? String ?: ""
                        )
                    },
                    instructions = inbox.instructions.map { map ->
                        InboxInstruction(
                            id = map["id"] as? String ?: "",
                            body = map["body"] as? String ?: "",
                            urgent = map["urgent"] as? Boolean ?: false,
                            targetType = map["targetType"] as? String ?: "all",
                            createdAtMillis = (map["createdAtMillis"] as? Number)?.toLong() ?: 0L
                        )
                    },
                    todayLogs = logs.filter { it.day == today && it.pilgrimId == pilgrimId },
                    readInstructionIds = reads.filter { it.pilgrimId == pilgrimId }.map { it.instructionId }.toSet(),
                    isPreview = false
                )
            }
        )
    }

    suspend fun ensureCampaignProvisioned(): Result<Unit> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("غير مسجل"))
        return try {
            val campSnap = campaignRef(uid).get().await()
            if (!campSnap.exists()) {
                val today = QafilahTime.todayRiyadh()
                val userName = auth.currentUser?.displayName.orEmpty().take(80)
                val campPayload = mapOf(
                    "userId" to uid,
                    "title" to "قافلتي",
                    "startDate" to today,
                    "days" to 30L,
                    "hotelName" to "فندق أجياد مكة",
                    "supervisorName" to userName,
                    "supervisorPhone" to "",
                    "notes" to "",
                    "arafahDate" to "",
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                campaignRef(uid).set(campPayload).await()
            }
            val groupsSnap = groupsCol(uid).limit(1).get().await()
            if (groupsSnap.isEmpty) {
                val defaults = listOf("المجموعة الأولى", "المجموعة الثانية", "المجموعة الثالثة", "المجموعة الرابعة")
                val batch = db.batch()
                defaults.forEachIndexed { idx, name ->
                    val ref = groupsCol(uid).document()
                    batch.set(
                        ref,
                        mapOf(
                            "userId" to uid,
                            "name" to name,
                            "umrahDate" to "",
                            "umrahTime" to "",
                            "meetingPoint" to "لوبي الفندق",
                            "notes" to "",
                            "sortOrder" to idx.toLong(),
                            "createdAt" to FieldValue.serverTimestamp(),
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    )
                }
                batch.commit().await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, "campaigns/$uid")
            Result.failure(e)
        }
    }

    private suspend fun allocateUniqueAccessCode(): String {
        repeat(25) {
            val candidate = (100000 + random.nextInt(900000)).toString()
            val snap = accessCodesCol().document(candidate).get().await()
            if (!snap.exists()) return candidate
        }
        throw IllegalStateException("تعذر توليد رمز دخول فريد حالياً، حاول مرة أخرى.")
    }

    suspend fun saveCampaign(
        title: String,
        startDate: String,
        days: Long,
        hotelName: String,
        supervisorName: String,
        supervisorPhone: String,
        notes: String,
        arafahDate: String
    ): Result<Unit> {
        var path = "campaigns"
        return try {
            val uid = requireUserId()
            val cleanTitle = title.trim().ifBlank { "قافلتي" }.take(60)
            val validDays = if (days == 32L) 32L else 30L
            val cleanStart = if (startDate.length == 10) startDate else QafilahTime.todayRiyadh()
            val cleanArafah = if (arafahDate.trim().length == 10) arafahDate.trim() else ""
            val docRef = campaignRef(uid)
            path = docRef.path
            docRef.update(
                mapOf(
                    "title" to cleanTitle,
                    "startDate" to cleanStart,
                    "days" to validDays,
                    "hotelName" to hotelName.trim().take(80),
                    "supervisorName" to supervisorName.trim().take(80),
                    "supervisorPhone" to supervisorPhone.trim().take(30),
                    "notes" to notes.trim().take(800),
                    "arafahDate" to cleanArafah,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun addGroup(name: String, meetingPoint: String, currentCount: Int): Result<Unit> {
        var path = "campaigns/groups"
        return try {
            val uid = requireUserId()
            require(currentCount < 8) { "الحد الأقصى هو ٨ مجموعات." }
            val cleanName = name.trim().take(40)
            require(cleanName.isNotBlank()) { "يرجى كتابة اسم المجموعة." }
            val ref = groupsCol(uid).document()
            path = ref.path
            ref.set(
                mapOf(
                    "userId" to uid,
                    "name" to cleanName,
                    "umrahDate" to "",
                    "umrahTime" to "",
                    "meetingPoint" to meetingPoint.trim().ifBlank { "لوبي الفندق" }.take(80),
                    "notes" to "",
                    "sortOrder" to currentCount.toLong(),
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun updateGroup(
        groupId: String,
        name: String,
        umrahDate: String,
        umrahTime: String,
        meetingPoint: String,
        notes: String
    ): Result<Unit> {
        var path = "campaigns/groups/$groupId"
        return try {
            val uid = requireUserId()
            val cleanName = name.trim().take(40)
            require(cleanName.isNotBlank()) { "يرجى كتابة اسم المجموعة." }
            val cleanDate = if (umrahDate.trim().length == 10) umrahDate.trim() else ""
            val cleanTime = QafilahTime.normalizeTimeLabel(umrahTime) ?: ""
            val ref = groupsCol(uid).document(groupId)
            path = ref.path
            ref.update(
                mapOf(
                    "name" to cleanName,
                    "umrahDate" to cleanDate,
                    "umrahTime" to cleanTime,
                    "meetingPoint" to meetingPoint.trim().take(80),
                    "notes" to notes.trim().take(400),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            syncPilgrimInboxes(uid)
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun deleteGroup(groupId: String): Result<Unit> {
        var path = "campaigns/groups/$groupId"
        return try {
            val uid = requireUserId()
            val assigned = pilgrimsCol(uid).whereEqualTo("groupId", groupId).get().await()
            val batch = db.batch()
            assigned.documents.forEach { doc ->
                batch.update(doc.reference, mapOf("groupId" to "", "updatedAt" to FieldValue.serverTimestamp()))
            }
            val groupRef = groupsCol(uid).document(groupId)
            path = groupRef.path
            batch.delete(groupRef)
            batch.commit().await()
            syncPilgrimInboxes(uid)
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    suspend fun savePilgrim(
        existing: Pilgrim?,
        existingCount: Int,
        fullName: String,
        gender: String,
        age: Long,
        phone: String,
        passportNo: String,
        visaNo: String,
        qrPayload: String,
        address: String,
        country: String,
        hotelName: String,
        roomNo: String,
        bedNo: String,
        egyptContactName: String,
        egyptContactPhone: String,
        healthStatus: String,
        conditions: String,
        habits: String,
        commitments: String,
        groupId: String,
        notes: String
    ): Result<String> {
        var path = "campaigns/pilgrims"
        return try {
            val uid = requireUserId()
            val cleanName = fullName.trim().take(80)
            require(cleanName.isNotBlank()) { "يرجى كتابة اسم الحاج بالكامل." }
            val clampedAge = age.coerceIn(0L, 120L)
            val validGender = if (gender == "female") "female" else "male"
            val validHealth = if (healthStatus in listOf("healthy", "chronic", "needs_care")) healthStatus else "healthy"

            if (existing == null) {
                require(existingCount < 200) { "الحد الأقصى هو ٢٠٠ حاج." }
                val docRef = pilgrimsCol(uid).document()
                path = docRef.path
                val nextNum = existingCount + 1
                val refCode = "Q-%03d".format(nextNum)
                val code = allocateUniqueAccessCode()

                val batch = db.batch()
                batch.set(
                    docRef,
                    mapOf(
                        "userId" to uid,
                        "linkedUserId" to "",
                        "refCode" to refCode,
                        "accessCode" to code,
                        "fullName" to cleanName,
                        "gender" to validGender,
                        "age" to clampedAge,
                        "phone" to phone.trim().take(30),
                        "passportNo" to passportNo.trim().take(30),
                        "visaNo" to visaNo.trim().take(40),
                        "qrPayload" to qrPayload.trim().take(500),
                        "address" to address.trim().take(200),
                        "country" to country.trim().ifBlank { "مصر" }.take(40),
                        "hotelName" to hotelName.trim().take(80),
                        "roomNo" to roomNo.trim().take(20),
                        "bedNo" to bedNo.trim().take(20),
                        "egyptContactName" to egyptContactName.trim().take(80),
                        "egyptContactPhone" to egyptContactPhone.trim().take(30),
                        "healthStatus" to validHealth,
                        "delayStatus" to "on_time",
                        "delayNote" to "",
                        "conditions" to conditions.trim().take(500),
                        "habits" to habits.trim().take(500),
                        "commitments" to commitments.trim().take(500),
                        "groupId" to groupId.trim().take(128),
                        "notes" to notes.trim().take(800),
                        "demo" to false,
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
                batch.set(
                    accessCodesCol().document(code),
                    mapOf(
                        "supervisorUid" to uid,
                        "pilgrimId" to docRef.id,
                        "linkedUserId" to "",
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
                batch.commit().await()
                syncPilgrimInboxes(uid, onlyPilgrimIds = setOf(docRef.id))
                Result.success(docRef.id)
            } else {
                val docRef = pilgrimsCol(uid).document(existing.id)
                path = docRef.path
                docRef.update(
                    mapOf(
                        "fullName" to cleanName,
                        "gender" to validGender,
                        "age" to clampedAge,
                        "phone" to phone.trim().take(30),
                        "passportNo" to passportNo.trim().take(30),
                        "visaNo" to visaNo.trim().take(40),
                        "qrPayload" to qrPayload.trim().take(500),
                        "address" to address.trim().take(200),
                        "country" to country.trim().ifBlank { "مصر" }.take(40),
                        "hotelName" to hotelName.trim().take(80),
                        "roomNo" to roomNo.trim().take(20),
                        "bedNo" to bedNo.trim().take(20),
                        "egyptContactName" to egyptContactName.trim().take(80),
                        "egyptContactPhone" to egyptContactPhone.trim().take(30),
                        "healthStatus" to validHealth,
                        "conditions" to conditions.trim().take(500),
                        "habits" to habits.trim().take(500),
                        "commitments" to commitments.trim().take(500),
                        "groupId" to groupId.trim().take(128),
                        "notes" to notes.trim().take(800),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
                if (existing.healthStatus != validHealth) {
                    val prevLabel = HealthStatus.fromWire(existing.healthStatus).arabicLabel
                    val newLabel = HealthStatus.fromWire(validHealth).arabicLabel
                    val groupName = if (groupId.isNotBlank()) {
                        groupsCol(uid).document(groupId).get().await().getString("name").orEmpty()
                    } else ""
                    val deterioratedToCare = validHealth == "needs_care"
                    val escalatedToChronic = existing.healthStatus == "healthy" && validHealth == "chronic"
                    val condNote = if (conditions.trim().isNotBlank()) " — الحالات: ${conditions.trim().take(120)}" else ""
                    writeAlertInternal(
                        uid = uid,
                        alertType = if (deterioratedToCare) "health_emergency" else "health_change",
                        pilgrimId = existing.id,
                        pilgrimName = cleanName,
                        roomNo = roomNo.trim().take(20),
                        groupId = groupId.trim().take(128),
                        groupName = groupName.take(40),
                        title = if (deterioratedToCare) "نداء طوارئ صحي: $cleanName" else "تغيّر الحالة الصحية: $cleanName",
                        message = "تغيّرت حالة الحاج $cleanName من «$prevLabel» إلى «$newLabel»" +
                            (if (roomNo.isNotBlank()) " — غرفة $roomNo" else "") +
                            condNote,
                        severity = if (deterioratedToCare || escalatedToChronic) "high" else "medium"
                    )
                }
                syncPilgrimInboxes(uid, onlyPilgrimIds = setOf(existing.id))
                Result.success(existing.id)
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    suspend fun rotateAccessCode(pilgrim: Pilgrim): Result<String> {
        var path = "campaigns/pilgrims/${pilgrim.id}"
        return try {
            val uid = requireUserId()
            val newCode = allocateUniqueAccessCode()
            val batch = db.batch()
            if (pilgrim.accessCode.isNotBlank()) {
                batch.delete(accessCodesCol().document(pilgrim.accessCode))
            }
            if (pilgrim.linkedUserId.isNotBlank()) {
                batch.delete(pilgrimLinksCol().document(pilgrim.linkedUserId))
            }
            val pRef = pilgrimsCol(uid).document(pilgrim.id)
            path = pRef.path
            batch.update(
                pRef,
                mapOf(
                    "accessCode" to newCode,
                    "linkedUserId" to "",
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )
            batch.set(
                accessCodesCol().document(newCode),
                mapOf(
                    "supervisorUid" to uid,
                    "pilgrimId" to pilgrim.id,
                    "linkedUserId" to "",
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )
            batch.commit().await()
            syncPilgrimInboxes(uid, onlyPilgrimIds = setOf(pilgrim.id))
            Result.success(newCode)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun ensureMissingAccessCodes(pilgrims: List<Pilgrim>): Result<Int> {
        var path = "campaigns/pilgrims"
        return try {
            val uid = requireUserId()
            val missing = pilgrims.filter { it.accessCode.length != 6 || !it.accessCode.all(Char::isDigit) }
            if (missing.isEmpty()) return Result.success(0)

            var generated = 0
            val updatedIds = mutableSetOf<String>()
            for (chunk in missing.chunked(20)) {
                val batch = db.batch()
                for (pilgrim in chunk) {
                    val newCode = allocateUniqueAccessCode()
                    val pRef = pilgrimsCol(uid).document(pilgrim.id)
                    path = pRef.path
                    batch.update(
                        pRef,
                        mapOf(
                            "accessCode" to newCode,
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    )
                    batch.set(
                        accessCodesCol().document(newCode),
                        mapOf(
                            "supervisorUid" to uid,
                            "pilgrimId" to pilgrim.id,
                            "linkedUserId" to pilgrim.linkedUserId,
                            "createdAt" to FieldValue.serverTimestamp(),
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    )
                    updatedIds.add(pilgrim.id)
                    generated++
                }
                batch.commit().await()
            }
            if (updatedIds.isNotEmpty()) {
                syncPilgrimInboxes(uid, onlyPilgrimIds = updatedIds)
            }
            Result.success(generated)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    suspend fun unlinkPilgrimDevice(pilgrim: Pilgrim): Result<Unit> {
        var path = "campaigns/pilgrims/${pilgrim.id}"
        return try {
            val uid = requireUserId()
            val batch = db.batch()
            if (pilgrim.linkedUserId.isNotBlank()) {
                batch.delete(pilgrimLinksCol().document(pilgrim.linkedUserId))
            }
            if (pilgrim.accessCode.isNotBlank()) {
                batch.update(
                    accessCodesCol().document(pilgrim.accessCode),
                    mapOf("linkedUserId" to "", "updatedAt" to FieldValue.serverTimestamp())
                )
            }
            val pRef = pilgrimsCol(uid).document(pilgrim.id)
            path = pRef.path
            batch.update(
                pRef,
                mapOf("linkedUserId" to "", "updatedAt" to FieldValue.serverTimestamp())
            )
            batch.commit().await()
            syncPilgrimInboxes(uid, onlyPilgrimIds = setOf(pilgrim.id))
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun keepDemoPilgrim(pilgrimId: String): Result<Unit> {
        var path = "campaigns/pilgrims/$pilgrimId"
        return try {
            val uid = requireUserId()
            val ref = pilgrimsCol(uid).document(pilgrimId)
            path = ref.path
            ref.update(mapOf("demo" to false, "updatedAt" to FieldValue.serverTimestamp())).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun deletePilgrim(pilgrim: Pilgrim): Result<Unit> {
        var path = "campaigns/pilgrims/${pilgrim.id}"
        return try {
            val uid = requireUserId()
            val meds = medsCol(uid).whereEqualTo("pilgrimId", pilgrim.id).get().await()
            val logs = doseLogsCol(uid).whereEqualTo("pilgrimId", pilgrim.id).get().await()
            val dispenses = dispenseLogsCol(uid).whereEqualTo("pilgrimId", pilgrim.id).get().await()
            val reads = readsCol(uid).whereEqualTo("pilgrimId", pilgrim.id).get().await()
            val alerts = alertsCol(uid).whereEqualTo("pilgrimId", pilgrim.id).get().await()
            val supplies = supplyItemsCol(uid).whereEqualTo("pilgrimId", pilgrim.id).get().await()

            val batch = db.batch()
            meds.documents.forEach { batch.delete(it.reference) }
            logs.documents.forEach { batch.delete(it.reference) }
            dispenses.documents.forEach { batch.delete(it.reference) }
            reads.documents.forEach { batch.delete(it.reference) }
            alerts.documents.forEach { batch.delete(it.reference) }
            supplies.documents.forEach { batch.delete(it.reference) }
            batch.delete(inboxesCol(uid).document(pilgrim.id))
            if (pilgrim.accessCode.isNotBlank()) {
                batch.delete(accessCodesCol().document(pilgrim.accessCode))
            }
            if (pilgrim.linkedUserId.isNotBlank()) {
                batch.delete(pilgrimLinksCol().document(pilgrim.linkedUserId))
            }
            val pRef = pilgrimsCol(uid).document(pilgrim.id)
            path = pRef.path
            batch.delete(pRef)
            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    suspend fun saveMedication(
        existing: Medication?,
        pilgrimId: String,
        name: String,
        dose: String,
        times: List<String>,
        notes: String,
        active: Boolean,
        stockItemId: String = "",
        unitsPerDose: Long = 1L
    ): Result<Unit> {
        var path = "campaigns/medications"
        return try {
            val uid = requireUserId()
            val cleanName = name.trim().take(80)
            require(cleanName.isNotBlank()) { "يرجى كتابة اسم الدواء." }
            val cleanTimes = times.mapNotNull { QafilahTime.normalizeTimeLabel(it) }.distinct().sorted().take(12)
            require(cleanTimes.isNotEmpty()) { "يرجى تحديد موعد واحد على الأقل (مثل 08:00)." }
            val cleanStockId = stockItemId.trim().take(128)
            val cleanUnitsPerDose = unitsPerDose.coerceIn(1L, 100L)

            if (existing == null) {
                val ref = medsCol(uid).document()
                path = ref.path
                ref.set(
                    mapOf(
                        "userId" to uid,
                        "pilgrimId" to pilgrimId,
                        "name" to cleanName,
                        "dose" to dose.trim().take(40),
                        "times" to cleanTimes,
                        "notes" to notes.trim().take(300),
                        "active" to active,
                        "stockItemId" to cleanStockId,
                        "unitsPerDose" to cleanUnitsPerDose,
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            } else {
                val ref = medsCol(uid).document(existing.id)
                path = ref.path
                ref.update(
                    mapOf(
                        "name" to cleanName,
                        "dose" to dose.trim().take(40),
                        "times" to cleanTimes,
                        "notes" to notes.trim().take(300),
                        "active" to active,
                        "stockItemId" to cleanStockId,
                        "unitsPerDose" to cleanUnitsPerDose,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            }
            syncPilgrimInboxes(uid, onlyPilgrimIds = setOf(pilgrimId))
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    suspend fun deleteMedication(med: Medication): Result<Unit> {
        var path = "campaigns/medications/${med.id}"
        return try {
            val uid = requireUserId()
            val ref = medsCol(uid).document(med.id)
            path = ref.path
            ref.delete().await()
            syncPilgrimInboxes(uid, onlyPilgrimIds = setOf(med.pilgrimId))
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    suspend fun saveInventoryItem(
        existing: MedicationInventoryItem?,
        name: String,
        category: String,
        strength: String,
        unit: String,
        quantity: Long,
        lowThreshold: Long,
        expiryDate: String,
        notes: String
    ): Result<Unit> {
        var path = "campaigns/medInventory"
        return try {
            val uid = requireUserId()
            val cleanName = name.trim().take(80)
            require(cleanName.isNotBlank()) { "يرجى كتابة اسم الصنف الدوائي." }
            val validCategory = MedCategory.fromWire(category).wireValue
            val validUnit = MedUnit.fromWire(unit).wireValue
            val clampedQty = quantity.coerceIn(0L, 100000L)
            val clampedThreshold = lowThreshold.coerceIn(0L, 10000L)
            val cleanExpiry = if (expiryDate.trim().length == 10) expiryDate.trim() else ""

            val itemId: String
            if (existing == null) {
                val ref = medInventoryCol(uid).document()
                path = ref.path
                itemId = ref.id
                ref.set(
                    mapOf(
                        "userId" to uid,
                        "name" to cleanName,
                        "category" to validCategory,
                        "strength" to strength.trim().take(40),
                        "unit" to validUnit,
                        "quantity" to clampedQty,
                        "lowThreshold" to clampedThreshold,
                        "expiryDate" to cleanExpiry,
                        "notes" to notes.trim().take(400),
                        "demo" to false,
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
                if (clampedQty <= clampedThreshold) {
                    emitLowStockAlert(uid, itemId, cleanName, clampedQty, MedUnit.fromWire(validUnit).arabicLabel)
                }
            } else {
                val ref = medInventoryCol(uid).document(existing.id)
                path = ref.path
                itemId = existing.id
                ref.update(
                    mapOf(
                        "name" to cleanName,
                        "category" to validCategory,
                        "strength" to strength.trim().take(40),
                        "unit" to validUnit,
                        "quantity" to clampedQty,
                        "lowThreshold" to clampedThreshold,
                        "expiryDate" to cleanExpiry,
                        "notes" to notes.trim().take(400),
                        "demo" to existing.demo,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
                if (clampedQty <= clampedThreshold && (existing.quantity > existing.lowThreshold || clampedQty == 0L)) {
                    emitLowStockAlert(uid, itemId, cleanName, clampedQty, MedUnit.fromWire(validUnit).arabicLabel)
                }
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    suspend fun adjustInventoryQuantity(item: MedicationInventoryItem, delta: Long): Result<Unit> {
        var path = "campaigns/medInventory/${item.id}"
        return try {
            val uid = requireUserId()
            val ref = medInventoryCol(uid).document(item.id)
            path = ref.path
            val snap = ref.get().await()
            val currentQty = snap.getLong("quantity") ?: item.quantity
            val newQty = (currentQty + delta).coerceIn(0L, 100000L)
            ref.update(
                mapOf(
                    "quantity" to newQty,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            if (delta < 0L && newQty <= item.lowThreshold) {
                emitLowStockAlert(uid, item.id, item.name, newQty, item.unitEnum.arabicLabel)
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun deleteInventoryItem(item: MedicationInventoryItem): Result<Unit> {
        var path = "campaigns/medInventory/${item.id}"
        return try {
            val uid = requireUserId()
            val ref = medInventoryCol(uid).document(item.id)
            path = ref.path
            ref.delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    suspend fun dispenseMedication(
        stockItem: MedicationInventoryItem,
        pilgrim: Pilgrim,
        quantity: Long,
        reason: String
    ): Result<Unit> {
        var path = "campaigns/medInventory/${stockItem.id}"
        return try {
            val uid = requireUserId()
            require(quantity in 1L..10000L) { "يرجى تحديد كمية صرف صحيحة." }
            val stockRef = medInventoryCol(uid).document(stockItem.id)
            val snap = stockRef.get().await()
            require(snap.exists()) { "الصنف الدوائي غير موجود في المخزون." }
            val currentQty = snap.getLong("quantity") ?: stockItem.quantity
            require(currentQty >= quantity) {
                "الكمية المتاحة في الصيدلية (${QafilahTime.toArabicDigits(currentQty.toInt())}) لا تكفي لصرف ${QafilahTime.toArabicDigits(quantity.toInt())}."
            }
            val newQty = (currentQty - quantity).coerceIn(0L, 100000L)
            val today = QafilahTime.todayRiyadh()
            val logRef = dispenseLogsCol(uid).document()
            path = logRef.path

            val batch = db.batch()
            batch.update(
                stockRef,
                mapOf(
                    "quantity" to newQty,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )
            batch.set(
                logRef,
                mapOf(
                    "userId" to uid,
                    "stockItemId" to stockItem.id,
                    "medicationName" to stockItem.name.trim().ifBlank { "دواء" }.take(80),
                    "pilgrimId" to pilgrim.id,
                    "pilgrimName" to pilgrim.fullName.trim().ifBlank { "حاج" }.take(80),
                    "quantityDispensed" to quantity,
                    "unit" to stockItem.unit.trim().ifBlank { "tablet" }.take(20),
                    "reason" to reason.trim().take(300),
                    "dispensedBy" to "supervisor",
                    "day" to today,
                    "demo" to false,
                    "dispensedAt" to FieldValue.serverTimestamp()
                )
            )
            if (newQty <= stockItem.lowThreshold) {
                val alertRef = alertsCol(uid).document()
                val unitLabel = stockItem.unitEnum.arabicLabel
                val isZero = newQty == 0L
                batch.set(
                    alertRef,
                    mapOf(
                        "userId" to uid,
                        "alertType" to "low_stock",
                        "pilgrimId" to stockItem.id,
                        "pilgrimName" to "صيدلية القافلة",
                        "roomNo" to "",
                        "groupId" to "",
                        "groupName" to "",
                        "title" to if (isZero) "نفاد رصيد الدواء: ${stockItem.name}" else "انخفاض مخزون الدواء: ${stockItem.name}",
                        "message" to if (isZero) {
                            "نفد رصيد «${stockItem.name}» من صيدلية القافلة بعد آخر عملية صرف لـ ${pilgrim.fullName}."
                        } else {
                            "الرصيد المتبقي من «${stockItem.name}» هو ${QafilahTime.toArabicDigits(newQty.toInt())} $unitLabel (الحد الأدنى ${QafilahTime.toArabicDigits(stockItem.lowThreshold.toInt())})."
                        },
                        "severity" to if (isZero) "high" else "medium",
                        "resolved" to false,
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
            }
            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    suspend fun dispenseCustomMedication(
        pilgrim: Pilgrim,
        medicationName: String,
        quantity: Long,
        unit: String,
        reason: String
    ): Result<Unit> {
        var path = "campaigns/dispenseLogs"
        return try {
            val uid = requireUserId()
            val cleanName = medicationName.trim().take(80)
            require(cleanName.isNotBlank()) { "يرجى كتابة اسم الدواء المصروف." }
            val clampedQty = quantity.coerceIn(1L, 10000L)
            val validUnit = MedUnit.fromWire(unit).wireValue
            val ref = dispenseLogsCol(uid).document()
            path = ref.path
            ref.set(
                mapOf(
                    "userId" to uid,
                    "stockItemId" to "",
                    "medicationName" to cleanName,
                    "pilgrimId" to pilgrim.id,
                    "pilgrimName" to pilgrim.fullName.trim().ifBlank { "حاج" }.take(80),
                    "quantityDispensed" to clampedQty,
                    "unit" to validUnit,
                    "reason" to reason.trim().take(300),
                    "dispensedBy" to "supervisor",
                    "day" to QafilahTime.todayRiyadh(),
                    "demo" to false,
                    "dispensedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun deleteDispenseLog(log: MedicationDispenseLog, restoreToStock: Boolean): Result<Unit> {
        var path = "campaigns/dispenseLogs/${log.id}"
        return try {
            val uid = requireUserId()
            val logRef = dispenseLogsCol(uid).document(log.id)
            path = logRef.path
            val batch = db.batch()
            if (restoreToStock && log.stockItemId.isNotBlank()) {
                val stockSnap = medInventoryCol(uid).document(log.stockItemId).get().await()
                if (stockSnap.exists()) {
                    val currentQty = stockSnap.getLong("quantity") ?: 0L
                    val restoredQty = (currentQty + log.quantityDispensed).coerceIn(0L, 100000L)
                    batch.update(
                        stockSnap.reference,
                        mapOf(
                            "quantity" to restoredQty,
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    )
                }
            }
            batch.delete(logRef)
            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    private suspend fun emitLowStockAlert(
        uid: String,
        stockItemId: String,
        medName: String,
        remainingQty: Long,
        unitLabel: String
    ) {
        val isZero = remainingQty <= 0L
        writeAlertInternal(
            uid = uid,
            alertType = "low_stock",
            pilgrimId = stockItemId,
            pilgrimName = "صيدلية القافلة",
            roomNo = "",
            groupId = "",
            groupName = "",
            title = if (isZero) "نفاد رصيد الدواء: $medName" else "انخفاض مخزون الدواء: $medName",
            message = if (isZero) {
                "نفد رصيد «$medName» من صيدلية القافلة، يرجى إعادة التوريد."
            } else {
                "الكمية المتبقية من «$medName» هي ${QafilahTime.toArabicDigits(remainingQty.toInt())} $unitLabel."
            },
            severity = if (isZero) "high" else "medium"
        )
    }

    suspend fun confirmDose(
        supervisorUid: String,
        pilgrimId: String,
        linkedUserId: String,
        medicationId: String,
        timeLabel: String,
        confirmedBy: String
    ): Result<Unit> {
        val today = QafilahTime.todayRiyadh()
        val sanitizedTime = timeLabel.replace(":", "")
        val logId = "${pilgrimId}_${medicationId}_${today}_${sanitizedTime}"
        var path = "campaigns/$supervisorUid/doseLogs/$logId"
        return try {
            requireUserId()
            val ref = doseLogsCol(supervisorUid).document(logId)
            path = ref.path
            ref.set(
                mapOf(
                    "supervisorUserId" to supervisorUid,
                    "pilgrimId" to pilgrimId,
                    "linkedUserId" to linkedUserId,
                    "medicationId" to medicationId,
                    "day" to today,
                    "timeLabel" to timeLabel,
                    "confirmedBy" to (if (confirmedBy == "pilgrim") "pilgrim" else "supervisor"),
                    "confirmedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun undoDose(supervisorUid: String, logId: String): Result<Unit> {
        var path = "campaigns/$supervisorUid/doseLogs/$logId"
        return try {
            requireUserId()
            val ref = doseLogsCol(supervisorUid).document(logId)
            path = ref.path
            ref.delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    suspend fun addMovement(
        title: String,
        kind: String,
        day: String,
        timeLabel: String,
        place: String,
        groupId: String,
        notes: String
    ): Result<Unit> {
        var path = "campaigns/movements"
        return try {
            val uid = requireUserId()
            val cleanTitle = title.trim().take(80)
            require(cleanTitle.isNotBlank()) { "يرجى كتابة عنوان التحرك." }
            val cleanDay = if (day.trim().length == 10) day.trim() else QafilahTime.todayRiyadh()
            val cleanTime = QafilahTime.normalizeTimeLabel(timeLabel) ?: ""
            val ref = movementsCol(uid).document()
            path = ref.path
            ref.set(
                mapOf(
                    "userId" to uid,
                    "title" to cleanTitle,
                    "kind" to kind.ifBlank { "gathering" }.take(20),
                    "day" to cleanDay,
                    "timeLabel" to cleanTime,
                    "place" to place.trim().take(80),
                    "groupId" to groupId.trim().take(128),
                    "notes" to notes.trim().take(400),
                    "source" to "manual",
                    "demo" to false,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            syncPilgrimInboxes(uid)
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun deleteMovement(moveId: String): Result<Unit> {
        var path = "campaigns/movements/$moveId"
        return try {
            val uid = requireUserId()
            val ref = movementsCol(uid).document(moveId)
            path = ref.path
            ref.delete().await()
            syncPilgrimInboxes(uid)
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    suspend fun generateTamattuPlan(arafahDate: String, hotelName: String): Result<Unit> {
        var path = "campaigns/movements"
        return try {
            val uid = requireUserId()
            require(arafahDate.trim().length == 10) { "يرجى إدخال تاريخ يوم عرفة بصيغة YYYY-MM-DD." }
            val cleanArafah = arafahDate.trim()
            val existingTemplates = movementsCol(uid).whereEqualTo("source", "template").get().await()
            val batch = db.batch()
            existingTemplates.documents.forEach { batch.delete(it.reference) }

            batch.update(
                campaignRef(uid),
                mapOf("arafahDate" to cleanArafah, "updatedAt" to FieldValue.serverTimestamp())
            )
            QafilahCopy.TAMATTU_PLAN.forEach { item ->
                val day = QafilahTime.addDays(cleanArafah, item.offsetDays)
                val place = if (item.place == "المخيم" && hotelName.isNotBlank()) hotelName else item.place
                val ref = movementsCol(uid).document()
                batch.set(
                    ref,
                    mapOf(
                        "userId" to uid,
                        "title" to item.title,
                        "kind" to item.kind.wireValue,
                        "day" to day,
                        "timeLabel" to item.timeLabel,
                        "place" to place.take(80),
                        "groupId" to "",
                        "notes" to item.notes,
                        "source" to "template",
                        "demo" to false,
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
            }
            batch.commit().await()
            syncPilgrimInboxes(uid)
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    suspend fun sendInstruction(
        body: String,
        targetType: String,
        targetId: String,
        urgent: Boolean
    ): Result<Unit> {
        var path = "campaigns/instructions"
        return try {
            val uid = requireUserId()
            val cleanBody = body.trim().take(800)
            require(cleanBody.isNotBlank()) { "يرجى كتابة نص التعليمات." }
            val validTarget = if (targetType in listOf("all", "group", "pilgrim")) targetType else "all"
            val ref = instructionsCol(uid).document()
            path = ref.path
            ref.set(
                mapOf(
                    "userId" to uid,
                    "body" to cleanBody,
                    "targetType" to validTarget,
                    "targetId" to if (validTarget == "all") "" else targetId.trim().take(128),
                    "urgent" to urgent,
                    "demo" to false,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            syncPilgrimInboxes(uid)
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun deleteInstruction(instructionId: String): Result<Unit> {
        var path = "campaigns/instructions/$instructionId"
        return try {
            val uid = requireUserId()
            val reads = readsCol(uid).whereEqualTo("instructionId", instructionId).get().await()
            val batch = db.batch()
            reads.documents.forEach { batch.delete(it.reference) }
            val ref = instructionsCol(uid).document(instructionId)
            path = ref.path
            batch.delete(ref)
            batch.commit().await()
            syncPilgrimInboxes(uid)
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    suspend fun markInstructionRead(
        supervisorUid: String,
        instructionId: String,
        pilgrimId: String,
        linkedUserId: String
    ): Result<Unit> {
        val readId = "${instructionId}_${pilgrimId}"
        var path = "campaigns/$supervisorUid/instructionReads/$readId"
        return try {
            requireUserId()
            val ref = readsCol(supervisorUid).document(readId)
            path = ref.path
            ref.set(
                mapOf(
                    "supervisorUserId" to supervisorUid,
                    "instructionId" to instructionId,
                    "pilgrimId" to pilgrimId,
                    "linkedUserId" to linkedUserId,
                    "readAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun claimAccessCode(codeInput: String): Result<Unit> {
        val code = codeInput.filter { it.isDigit() }
        var path = "accessCodes/$code"
        return try {
            val uid = requireUserId()
            require(code.length == 6) { "يرجى إدخال رمز الدخول المكون من ٦ أرقام." }
            val codeSnap = accessCodesCol().document(code).get().await()
            if (!codeSnap.exists()) {
                return Result.failure(IllegalArgumentException("رمز الدخول غير صحيح أو غير موجود."))
            }
            val ac = codeSnap.toObject(AccessCode::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                ?: return Result.failure(IllegalArgumentException("تعذر قراءة بيانات الرمز."))
            if (ac.supervisorUid == uid) {
                return Result.failure(
                    IllegalStateException("هذا الحساب هو حساب المشرف لهذه القافلة. للمعاينة اختر الحاج واضغط «شاشة الحاج»، أو سجّل الدخول على هاتف الحاج بحساب جوجل آخر.")
                )
            }
            if (ac.linkedUserId.isNotBlank() && ac.linkedUserId != uid) {
                return Result.failure(IllegalStateException("هذا الرمز مستخدم بالفعل على جهاز آخر. اطلب من المشرف تجديد الرمز."))
            }

            val batch = db.batch()
            val linkRef = pilgrimLinksCol().document(uid)
            path = linkRef.path
            batch.set(
                linkRef,
                mapOf(
                    "supervisorUid" to ac.supervisorUid,
                    "pilgrimId" to ac.pilgrimId,
                    "accessCode" to code,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )
            batch.update(
                accessCodesCol().document(code),
                mapOf(
                    "linkedUserId" to uid,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )
            batch.update(
                pilgrimsCol(ac.supervisorUid).document(ac.pilgrimId),
                mapOf(
                    "linkedUserId" to uid,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )
            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    suspend fun leavePilgrimMode(): Result<Unit> {
        val uid = auth.currentUser?.uid ?: return Result.success(Unit)
        var path = "pilgrimLinks/$uid"
        return try {
            val ref = pilgrimLinksCol().document(uid)
            path = ref.path
            ref.delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    suspend fun loadDemoData(): Result<Unit> {
        var path = "campaigns/demo"
        return try {
            val uid = requireUserId()
            ensureCampaignProvisioned()
            val groups = groupsCol(uid).orderBy("sortOrder", Query.Direction.ASCENDING).get().await()
                .toObjects(Group::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
            val existingPilgrims = pilgrimsCol(uid).get().await()
            val startCount = existingPilgrims.size()
            val today = QafilahTime.todayRiyadh()
            val hotel = campaignRef(uid).get().await().getString("hotelName").orEmpty().ifBlank { "فندق أجياد مكة" }

            // Update group Umrah schedules & realistic Mashaaer zones
            val demoGroupZones = listOf(
                Triple(MashaaerZone.MINA, "مربع ١٤ — طريق الملك فهد", 0L),
                Triple(MashaaerZone.HARAM, "بوابة الملك عبد العزيز", 1L),
                Triple(MashaaerZone.JAMARAT, "الدور الأرضي — مدخل منى", 2L),
                Triple(MashaaerZone.ARAFAT, "جوار مسجد نمرة — مربع ٧", 3L)
            )
            val nowMs = System.currentTimeMillis()
            val batch = db.batch()
            groups.forEachIndexed { idx, g ->
                val (z, zNote, _) = demoGroupZones.getOrElse(idx) { Triple(MashaaerZone.HOTEL, "لوبي $hotel", idx.toLong()) }
                val groupUpdate = mutableMapOf<String, Any>(
                    "locationZone" to z.wireValue,
                    "latitude" to z.centerLat,
                    "longitude" to z.centerLng,
                    "locationNote" to zNote,
                    "locationUpdatedAtMillis" to nowMs,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                if (g.umrahDate.isBlank()) {
                    val umrahDay = QafilahTime.addDays(today, (idx / 2).toLong())
                    val umrahTime = if (idx % 2 == 0) "08:30" else "21:00"
                    groupUpdate["umrahDate"] = umrahDay
                    groupUpdate["umrahTime"] = umrahTime
                    groupUpdate["meetingPoint"] = "لوبي $hotel"
                }
                batch.update(groupsCol(uid).document(g.id), groupUpdate)
            }

            val seededPilgrims = mutableListOf<Pair<String, String>>()
            val demoPilgrimZones = listOf(
                MashaaerZone.MINA to "مخيم ١٤ — خيمة ٢",
                MashaaerZone.MINA to "العيادة الميدانية بمنى",
                MashaaerZone.HARAM to "صحن المطاف — الدور الأرضي",
                MashaaerZone.HARAM to "المسعى — الصفا",
                MashaaerZone.JAMARAT to "ساحة الجمرات الغربية",
                MashaaerZone.MUZDALIFAH to "محطة المشعر الحرام",
                MashaaerZone.ARAFAT to "مخيم ٧ — صعيد عرفات",
                MashaaerZone.ARAFAT to "قرب جبل الرحمة",
                MashaaerZone.HOTEL to "غرفة الاستراحة بالفندق",
                MashaaerZone.MINA to "طريق المشاة — منى"
            )
            QafilahCopy.DEMO_PILGRIMS.forEachIndexed { idx, seed ->
                val pRef = pilgrimsCol(uid).document()
                path = pRef.path
                seededPilgrims.add(pRef.id to seed.fullName)
                val code = allocateUniqueAccessCode()
                val refCode = "Q-%03d".format(startCount + idx + 1)
                val gid = groups.getOrNull(seed.groupIndex)?.id.orEmpty()
                val (pZone, pLocNote) = demoPilgrimZones.getOrElse(idx) { MashaaerZone.HOTEL to "" }
                val latOffset = ((idx % 3) - 1) * 0.0022
                val lngOffset = (((idx + 1) % 3) - 1) * 0.0026
                batch.set(
                    pRef,
                    mapOf(
                        "userId" to uid,
                        "linkedUserId" to "",
                        "refCode" to refCode,
                        "accessCode" to code,
                        "fullName" to seed.fullName,
                        "gender" to seed.gender,
                        "age" to seed.age,
                        "phone" to seed.phone,
                        "passportNo" to seed.passportNo,
                        "visaNo" to "V-2026-${101 + idx}",
                        "qrPayload" to "NUSUK:$refCode:${seed.passportNo}",
                        "address" to seed.address,
                        "country" to "مصر",
                        "hotelName" to hotel,
                        "roomNo" to seed.roomNo,
                        "bedNo" to seed.bedNo,
                        "egyptContactName" to seed.egyptContactName,
                        "egyptContactPhone" to seed.egyptContactPhone,
                        "healthStatus" to seed.healthStatus,
                        "delayStatus" to if (idx == 4) "delayed" else "on_time",
                        "delayNote" to if (idx == 4) "متوقف قرب جسر الجمرات للاستراحة" else "",
                        "conditions" to seed.conditions,
                        "habits" to seed.habits,
                        "commitments" to seed.commitments,
                        "groupId" to gid,
                        "notes" to seed.notes,
                        "locationZone" to pZone.wireValue,
                        "latitude" to (pZone.centerLat + latOffset),
                        "longitude" to (pZone.centerLng + lngOffset),
                        "locationNote" to pLocNote,
                        "locationSource" to if (idx % 2 == 0) "gps" else "manual",
                        "locationUpdatedAtMillis" to (nowMs - idx * 90_000L),
                        "demo" to true,
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
                batch.set(
                    accessCodesCol().document(code),
                    mapOf(
                        "supervisorUid" to uid,
                        "pilgrimId" to pRef.id,
                        "linkedUserId" to "",
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
                seed.meds.forEach { (medName, dose, times) ->
                    val mRef = medsCol(uid).document()
                    batch.set(
                        mRef,
                        mapOf(
                            "userId" to uid,
                            "pilgrimId" to pRef.id,
                            "name" to medName,
                            "dose" to dose,
                            "times" to times,
                            "notes" to "",
                            "active" to true,
                            "createdAt" to FieldValue.serverTimestamp(),
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    )
                }
            }

            // Demo pharmacy stock & sample dispenses
            val seededStocks = mutableListOf<Pair<String, QafilahCopy.DemoStockSeed>>()
            QafilahCopy.DEMO_PHARMACY_STOCK.forEach { stockSeed ->
                val sRef = medInventoryCol(uid).document()
                seededStocks.add(sRef.id to stockSeed)
                batch.set(
                    sRef,
                    mapOf(
                        "userId" to uid,
                        "name" to stockSeed.name,
                        "category" to stockSeed.category,
                        "strength" to stockSeed.strength,
                        "unit" to stockSeed.unit,
                        "quantity" to stockSeed.quantity,
                        "lowThreshold" to stockSeed.lowThreshold,
                        "expiryDate" to "",
                        "notes" to stockSeed.notes,
                        "demo" to true,
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
            }
            if (seededPilgrims.size >= 2 && seededStocks.size >= 6) {
                val (p1Id, p1Name) = seededPilgrims[0]
                val (s1Id, s1Seed) = seededStocks[2] // بنادول إكسترا
                batch.set(
                    dispenseLogsCol(uid).document(),
                    mapOf(
                        "userId" to uid,
                        "stockItemId" to s1Id,
                        "medicationName" to s1Seed.name,
                        "pilgrimId" to p1Id,
                        "pilgrimName" to p1Name,
                        "quantityDispensed" to 1L,
                        "unit" to s1Seed.unit,
                        "reason" to "صرف مسكن للصداع بعد الوصول",
                        "dispensedBy" to "supervisor",
                        "day" to today,
                        "demo" to true,
                        "dispensedAt" to FieldValue.serverTimestamp()
                    )
                )
                val (p2Id, p2Name) = seededPilgrims[1]
                val (s2Id, s2Seed) = seededStocks[5] // محلول معالجة الجفاف
                batch.set(
                    dispenseLogsCol(uid).document(),
                    mapOf(
                        "userId" to uid,
                        "stockItemId" to s2Id,
                        "medicationName" to s2Seed.name,
                        "pilgrimId" to p2Id,
                        "pilgrimName" to p2Name,
                        "quantityDispensed" to 2L,
                        "unit" to s2Seed.unit,
                        "reason" to "وقاية من الإجهاد الحراري",
                        "dispensedBy" to "supervisor",
                        "day" to today,
                        "demo" to true,
                        "dispensedAt" to FieldValue.serverTimestamp()
                    )
                )
            }

            // Demo movements for today & tomorrow
            val demoMoves = listOf(
                Triple("تجمع الإحرام لعمرة التمتع", "umrah", "08:00"),
                Triple("جلسة إرشادية لمناسك الحج", "gathering", "16:30"),
                Triple("جولة تفقدية لغرف كبار السن", "rest", "20:00")
            )
            demoMoves.forEach { (title, kind, time) ->
                val mvRef = movementsCol(uid).document()
                batch.set(
                    mvRef,
                    mapOf(
                        "userId" to uid,
                        "title" to title,
                        "kind" to kind,
                        "day" to today,
                        "timeLabel" to time,
                        "place" to "لوبي $hotel",
                        "groupId" to "",
                        "notes" to "يرجى اصطحاب بطاقة القافلة وزجاجة المياه",
                        "source" to "manual",
                        "demo" to true,
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
            }

            // Demo instructions
            val demoInstr = listOf(
                Pair("تنبيه مهم: يرجى الالتزام بشرب المياه باستمرار وحمل المظلة الشمسية عند الخروج للصلاة.", true),
                Pair("موعد الإفطار الجماعي في المطعم بالدور الأرضي الساعة ٧:٣٠ صباحاً يومياً.", false)
            )
            demoInstr.forEach { (body, urgent) ->
                val iRef = instructionsCol(uid).document()
                batch.set(
                    iRef,
                    mapOf(
                        "userId" to uid,
                        "body" to body,
                        "targetType" to "all",
                        "targetId" to "",
                        "urgent" to urgent,
                        "demo" to true,
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
            }

            batch.commit().await()
            syncPilgrimInboxes(uid)
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    suspend fun clearDemoData(): Result<Unit> {
        var path = "campaigns/clearDemo"
        return try {
            val uid = requireUserId()
            val demoPilgrims = pilgrimsCol(uid).whereEqualTo("demo", true).get().await()
                .toObjects(Pilgrim::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
            val demoMoves = movementsCol(uid).whereEqualTo("demo", true).get().await()
            val demoInstr = instructionsCol(uid).whereEqualTo("demo", true).get().await()
            val demoStocks = medInventoryCol(uid).whereEqualTo("demo", true).get().await()
            val demoDispenses = dispenseLogsCol(uid).whereEqualTo("demo", true).get().await()

            val refsToDelete = mutableListOf<com.google.firebase.firestore.DocumentReference>()
            demoMoves.documents.forEach { refsToDelete.add(it.reference) }
            demoInstr.documents.forEach { refsToDelete.add(it.reference) }
            demoStocks.documents.forEach { refsToDelete.add(it.reference) }
            demoDispenses.documents.forEach { refsToDelete.add(it.reference) }

            for (p in demoPilgrims) {
                val meds = medsCol(uid).whereEqualTo("pilgrimId", p.id).get().await()
                val logs = doseLogsCol(uid).whereEqualTo("pilgrimId", p.id).get().await()
                val dispenses = dispenseLogsCol(uid).whereEqualTo("pilgrimId", p.id).get().await()
                val reads = readsCol(uid).whereEqualTo("pilgrimId", p.id).get().await()
                val alerts = alertsCol(uid).whereEqualTo("pilgrimId", p.id).get().await()
                meds.documents.forEach { refsToDelete.add(it.reference) }
                logs.documents.forEach { refsToDelete.add(it.reference) }
                dispenses.documents.forEach { refsToDelete.add(it.reference) }
                reads.documents.forEach { refsToDelete.add(it.reference) }
                alerts.documents.forEach { refsToDelete.add(it.reference) }
                refsToDelete.add(inboxesCol(uid).document(p.id))
                if (p.accessCode.isNotBlank()) refsToDelete.add(accessCodesCol().document(p.accessCode))
                if (p.linkedUserId.isNotBlank()) refsToDelete.add(pilgrimLinksCol().document(p.linkedUserId))
                refsToDelete.add(pilgrimsCol(uid).document(p.id))
            }

            refsToDelete.distinctBy { it.path }.chunked(380).forEach { chunk ->
                val batch = db.batch()
                chunk.forEach { batch.delete(it) }
                batch.commit().await()
            }
            syncPilgrimInboxes(uid)
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    suspend fun syncPilgrimInboxes(
        supUid: String,
        onlyPilgrimIds: Set<String>? = null
    ) {
        try {
            val groups = groupsCol(supUid).get().await()
                .toObjects(Group::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                .associateBy { it.id }
            val pilgrims = pilgrimsCol(supUid).get().await()
                .toObjects(Pilgrim::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                .filter { onlyPilgrimIds == null || it.id in onlyPilgrimIds }
            if (pilgrims.isEmpty()) return

            val meds = medsCol(supUid).get().await()
                .toObjects(Medication::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                .filter { it.active }
                .groupBy { it.pilgrimId }

            val moves = movementsCol(supUid).get().await()
                .toObjects(Movement::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                .sortedWith(compareBy({ it.day }, { it.timeLabel }))

            val instructions = instructionsCol(supUid).get().await()
                .toObjects(Instruction::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                .sortedByDescending { it.createdAt?.seconds ?: 0L }

            pilgrims.chunked(300).forEach { chunk ->
                val batch = db.batch()
                chunk.forEach { pilgrim ->
                    val grp = groups[pilgrim.groupId]
                    val pMeds = (meds[pilgrim.id] ?: emptyList()).take(40).map { m ->
                        mapOf(
                            "id" to m.id,
                            "name" to m.name,
                            "dose" to m.dose,
                            "times" to m.times,
                            "notes" to m.notes
                        )
                    }
                    val pMoves = moves.filter { it.groupId.isBlank() || it.groupId == pilgrim.groupId }
                        .take(80)
                        .map { mv ->
                            mapOf(
                                "id" to mv.id,
                                "title" to mv.title,
                                "kind" to mv.kind,
                                "day" to mv.day,
                                "timeLabel" to mv.timeLabel,
                                "place" to mv.place,
                                "notes" to mv.notes
                            )
                        }
                    val pInstr = instructions.filter { ins ->
                        when (ins.targetType) {
                            "all" -> true
                            "group" -> ins.targetId == pilgrim.groupId && pilgrim.groupId.isNotBlank()
                            "pilgrim" -> ins.targetId == pilgrim.id
                            else -> false
                        }
                    }.take(40).map { ins ->
                        mapOf(
                            "id" to ins.id,
                            "body" to ins.body,
                            "urgent" to ins.urgent,
                            "targetType" to ins.targetType,
                            "createdAtMillis" to (ins.createdAt?.toDate()?.time ?: 0L)
                        )
                    }

                    batch.set(
                        inboxesCol(supUid).document(pilgrim.id),
                        mapOf(
                            "userId" to supUid,
                            "pilgrimId" to pilgrim.id,
                            "linkedUserId" to pilgrim.linkedUserId,
                            "groupName" to (grp?.name ?: ""),
                            "umrahDate" to (grp?.umrahDate ?: ""),
                            "umrahTime" to (grp?.umrahTime ?: ""),
                            "umrahMeetingPoint" to (grp?.meetingPoint ?: ""),
                            "meds" to pMeds,
                            "movements" to pMoves,
                            "instructions" to pInstr,
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    )
                }
                batch.commit().await()
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, "campaigns/$supUid/pilgrimInboxes")
        }
    }

    suspend fun saveRitualStep(stepKey: String, completed: Boolean, notes: String): Result<Unit> {
        var path = "campaigns/ritualSteps/$stepKey"
        return try {
            val uid = requireUserId()
            val ref = ritualStepsCol(uid).document(stepKey)
            path = ref.path
            ref.set(
                mapOf(
                    "userId" to uid,
                    "stepKey" to stepKey,
                    "completed" to completed,
                    "notes" to notes.trim().take(600),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    suspend fun assignPilgrimGroup(pilgrimId: String, groupId: String): Result<Unit> {
        var path = "campaigns/pilgrims/$pilgrimId"
        return try {
            val uid = requireUserId()
            val ref = pilgrimsCol(uid).document(pilgrimId)
            path = ref.path
            ref.update(
                mapOf(
                    "groupId" to groupId.trim().take(128),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            syncPilgrimInboxes(uid, onlyPilgrimIds = setOf(pilgrimId))
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    private suspend fun writeAlertInternal(
        uid: String,
        alertType: String,
        pilgrimId: String,
        pilgrimName: String,
        roomNo: String,
        groupId: String,
        groupName: String,
        title: String,
        message: String,
        severity: String
    ) {
        val alertRef = alertsCol(uid).document()
        val validType = when (alertType) {
            "group_delay", "health_change", "health_emergency", "low_stock" -> alertType
            else -> "health_change"
        }
        alertRef.set(
            mapOf(
                "userId" to uid,
                "alertType" to validType,
                "pilgrimId" to pilgrimId,
                "pilgrimName" to pilgrimName.trim().ifBlank { "حاج" }.take(80),
                "roomNo" to roomNo.trim().take(20),
                "groupId" to groupId.trim().take(128),
                "groupName" to groupName.trim().take(40),
                "title" to title.trim().ifBlank { "تنبيه متابعة" }.take(100),
                "message" to message.trim().ifBlank { "يرجى متابعة حالة الحاج" }.take(400),
                "severity" to if (severity == "medium") "medium" else "high",
                "resolved" to false,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
        ).await()
    }

    suspend fun updatePilgrimHealthStatus(
        pilgrim: Pilgrim,
        newStatus: String,
        groupName: String = ""
    ): Result<Unit> {
        val validHealth = if (newStatus in listOf("healthy", "chronic", "needs_care")) newStatus else "healthy"
        if (pilgrim.healthStatus == validHealth) return Result.success(Unit)
        var path = "campaigns/pilgrims/${pilgrim.id}"
        return try {
            val uid = requireUserId()
            val ref = pilgrimsCol(uid).document(pilgrim.id)
            path = ref.path
            ref.update(
                mapOf(
                    "healthStatus" to validHealth,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            val prevLabel = HealthStatus.fromWire(pilgrim.healthStatus).arabicLabel
            val newLabel = HealthStatus.fromWire(validHealth).arabicLabel
            val deterioratedToCare = validHealth == "needs_care"
            val escalatedToChronic = pilgrim.healthStatus == "healthy" && validHealth == "chronic"
            val condNote = if (pilgrim.conditions.isNotBlank()) " — الحالات: ${pilgrim.conditions.take(120)}" else ""
            writeAlertInternal(
                uid = uid,
                alertType = if (deterioratedToCare) "health_emergency" else "health_change",
                pilgrimId = pilgrim.id,
                pilgrimName = pilgrim.fullName,
                roomNo = pilgrim.roomNo,
                groupId = pilgrim.groupId,
                groupName = groupName,
                title = if (deterioratedToCare) "نداء طوارئ صحي: ${pilgrim.fullName}" else "تغيّر الحالة الصحية: ${pilgrim.fullName}",
                message = "تغيّرت الحالة الصحية للحاج ${pilgrim.fullName} من «$prevLabel» إلى «$newLabel»" +
                    (if (pilgrim.roomNo.isNotBlank()) " (غرفة ${pilgrim.roomNo})" else "") +
                    condNote,
                severity = if (deterioratedToCare || escalatedToChronic) "high" else "medium"
            )
            syncPilgrimInboxes(uid, onlyPilgrimIds = setOf(pilgrim.id))
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun triggerSupervisorHealthEmergency(
        pilgrim: Pilgrim,
        reason: String,
        groupName: String = ""
    ): Result<Unit> {
        var path = "campaigns/alerts"
        return try {
            val uid = requireUserId()
            val cleanReason = reason.trim().ifBlank { "تدهور مفاجئ في الحالة الصحية ويحتاج تدخلاً فورياً" }.take(240)
            if (pilgrim.healthStatus != "needs_care") {
                val pRef = pilgrimsCol(uid).document(pilgrim.id)
                path = pRef.path
                pRef.update(
                    mapOf(
                        "healthStatus" to "needs_care",
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            }
            val condNote = if (pilgrim.conditions.isNotBlank()) " • أمراض مزمنة: ${pilgrim.conditions.take(100)}" else ""
            val roomNote = if (pilgrim.roomNo.isNotBlank()) " • غرفة ${pilgrim.roomNo}" else ""
            writeAlertInternal(
                uid = uid,
                alertType = "health_emergency",
                pilgrimId = pilgrim.id,
                pilgrimName = pilgrim.fullName,
                roomNo = pilgrim.roomNo,
                groupId = pilgrim.groupId,
                groupName = groupName,
                title = "نداء طوارئ صحي عاجل: ${pilgrim.fullName}",
                message = "$cleanReason$roomNote$condNote".take(400),
                severity = "high"
            )
            syncPilgrimInboxes(uid, onlyPilgrimIds = setOf(pilgrim.id))
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    suspend fun sendPilgrimEmergencyDistress(
        supervisorUid: String,
        pilgrim: Pilgrim,
        groupName: String,
        symptomReason: String
    ): Result<Unit> {
        var path = "campaigns/$supervisorUid/alerts"
        return try {
            requireUserId()
            val cleanSymptom = symptomReason.trim().ifBlank { "استغاثة صحية فورية — أحتاج مساعدة المشرف الآن" }.take(240)
            val alertRef = alertsCol(supervisorUid).document()
            val pilgrimRef = pilgrimsCol(supervisorUid).document(pilgrim.id)
            path = alertRef.path

            val roomText = if (pilgrim.roomNo.isNotBlank()) " — غرفة ${pilgrim.roomNo}" else ""
            val condText = if (pilgrim.conditions.isNotBlank()) " (حالات: ${pilgrim.conditions.take(100)})" else ""

            val batch = db.batch()
            batch.set(
                alertRef,
                mapOf(
                    "userId" to supervisorUid,
                    "alertType" to "health_emergency",
                    "pilgrimId" to pilgrim.id,
                    "pilgrimName" to pilgrim.fullName.trim().ifBlank { "حاج" }.take(80),
                    "roomNo" to pilgrim.roomNo.trim().take(20),
                    "groupId" to pilgrim.groupId.trim().take(128),
                    "groupName" to groupName.trim().take(40),
                    "title" to "نداء استغاثة من الحاج: ${pilgrim.fullName}".take(100),
                    "message" to "$cleanSymptom$roomText$condText".take(400),
                    "severity" to "high",
                    "resolved" to false,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )
            batch.update(
                pilgrimRef,
                mapOf(
                    "healthStatus" to "needs_care",
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )
            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    suspend fun updatePilgrimDelayStatus(
        pilgrim: Pilgrim,
        delayed: Boolean,
        groupName: String = "",
        note: String = ""
    ): Result<Unit> {
        var path = "campaigns/pilgrims/${pilgrim.id}"
        return try {
            val uid = requireUserId()
            val cleanNote = note.trim().take(300)
            val wireDelay = if (delayed) "delayed" else "on_time"
            val ref = pilgrimsCol(uid).document(pilgrim.id)
            path = ref.path
            ref.update(
                mapOf(
                    "delayStatus" to wireDelay,
                    "delayNote" to if (delayed) cleanNote else "",
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            if (delayed) {
                val grpText = if (groupName.isNotBlank()) " عن $groupName" else " عن المجموعة"
                val noteText = if (cleanNote.isNotBlank()) " — $cleanNote" else ""
                writeAlertInternal(
                    uid = uid,
                    alertType = "group_delay",
                    pilgrimId = pilgrim.id,
                    pilgrimName = pilgrim.fullName,
                    roomNo = pilgrim.roomNo,
                    groupId = pilgrim.groupId,
                    groupName = groupName,
                    title = "تأخر عن المجموعة: ${pilgrim.fullName}",
                    message = "الحاج ${pilgrim.fullName} متأخر$grpText$noteText",
                    severity = "high"
                )
            } else {
                val openDelayAlerts = alertsCol(uid)
                    .whereEqualTo("pilgrimId", pilgrim.id)
                    .get()
                    .await()
                    .documents
                    .filter { it.getString("alertType") == "group_delay" && it.getBoolean("resolved") != true }
                if (openDelayAlerts.isNotEmpty()) {
                    val batch = db.batch()
                    openDelayAlerts.forEach { doc ->
                        batch.update(
                            doc.reference,
                            mapOf("resolved" to true, "updatedAt" to FieldValue.serverTimestamp())
                        )
                    }
                    batch.commit().await()
                }
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun updatePilgrimLocation(
        supervisorUid: String,
        pilgrimId: String,
        zone: MashaaerZone,
        latitude: Double,
        longitude: Double,
        note: String,
        source: String = "manual"
    ): Result<Unit> {
        var path = "campaigns/$supervisorUid/pilgrims/$pilgrimId"
        return try {
            requireUserId()
            val ref = pilgrimsCol(supervisorUid).document(pilgrimId)
            path = ref.path
            val validSource = if (source in listOf("manual", "gps", "group")) source else "manual"
            val clampedLat = latitude.coerceIn(-90.0, 90.0)
            val clampedLng = longitude.coerceIn(-180.0, 180.0)
            ref.update(
                mapOf(
                    "locationZone" to zone.wireValue,
                    "latitude" to clampedLat,
                    "longitude" to clampedLng,
                    "locationNote" to note.trim().take(200),
                    "locationSource" to validSource,
                    "locationUpdatedAtMillis" to System.currentTimeMillis(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun updateGroupLocation(
        groupId: String,
        zone: MashaaerZone,
        latitude: Double,
        longitude: Double,
        note: String,
        syncGroupMembers: Boolean = true
    ): Result<Unit> {
        var path = "campaigns/groups/$groupId"
        return try {
            val uid = requireUserId()
            val nowMs = System.currentTimeMillis()
            val cleanNote = note.trim().take(200)
            val clampedLat = latitude.coerceIn(-90.0, 90.0)
            val clampedLng = longitude.coerceIn(-180.0, 180.0)
            val groupRef = groupsCol(uid).document(groupId)
            path = groupRef.path

            val batch = db.batch()
            batch.update(
                groupRef,
                mapOf(
                    "locationZone" to zone.wireValue,
                    "latitude" to clampedLat,
                    "longitude" to clampedLng,
                    "locationNote" to cleanNote,
                    "locationUpdatedAtMillis" to nowMs,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )
            if (syncGroupMembers) {
                val members = pilgrimsCol(uid).whereEqualTo("groupId", groupId).get().await()
                members.documents.forEach { doc ->
                    batch.update(
                        doc.reference,
                        mapOf(
                            "locationZone" to zone.wireValue,
                            "latitude" to clampedLat,
                            "longitude" to clampedLng,
                            "locationNote" to cleanNote,
                            "locationSource" to "group",
                            "locationUpdatedAtMillis" to nowMs,
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    )
                }
            }
            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun resolveSupervisorAlert(alertId: String, resolved: Boolean = true): Result<Unit> {
        var path = "campaigns/alerts/$alertId"
        return try {
            val uid = requireUserId()
            val ref = alertsCol(uid).document(alertId)
            path = ref.path
            ref.update(
                mapOf(
                    "resolved" to resolved,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun resolveAllSupervisorAlerts(alertIds: List<String>): Result<Unit> {
        if (alertIds.isEmpty()) return Result.success(Unit)
        var path = "campaigns/alerts"
        return try {
            val uid = requireUserId()
            alertIds.chunked(300).forEach { chunk ->
                val batch = db.batch()
                chunk.forEach { alertId ->
                    val ref = alertsCol(uid).document(alertId)
                    path = ref.path
                    batch.update(
                        ref,
                        mapOf("resolved" to true, "updatedAt" to FieldValue.serverTimestamp())
                    )
                }
                batch.commit().await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun saveSupplyItem(
        existing: SupplyItem?,
        name: String,
        category: String,
        specs: String,
        unitLabel: String,
        quantity: Long,
        ownerScope: String,
        pilgrimId: String,
        pilgrimName: String,
        storageLocation: String,
        status: String = "active",
        source: String = "manual",
        notes: String = ""
    ): Result<Unit> {
        var path = "campaigns/supplyItems"
        return try {
            val uid = requireUserId()
            val cleanName = name.trim().take(80)
            require(cleanName.isNotBlank()) { "يرجى كتابة اسم الصنف أو العهدة." }
            val validCat = SupplyCategory.fromWire(category).wireValue
            val validScope = if (ownerScope == "pilgrim" && pilgrimId.isNotBlank()) "pilgrim" else "supervisor"
            val cleanPilgrimId = if (validScope == "pilgrim") pilgrimId.trim().take(128) else ""
            val cleanPilgrimName = if (validScope == "pilgrim") pilgrimName.trim().take(80) else ""
            val cleanUnit = unitLabel.trim().ifBlank { "قطعة" }.take(24)
            val clampedQty = quantity.coerceIn(0L, 100000L)
            val validStatus = if (status == "archived") "archived" else "active"
            val validSource = if (source in listOf("manual", "ai_camera", "ai_voice")) source else "manual"

            if (existing == null) {
                val ref = supplyItemsCol(uid).document()
                path = ref.path
                ref.set(
                    mapOf(
                        "userId" to uid,
                        "name" to cleanName,
                        "category" to validCat,
                        "specs" to specs.trim().take(120),
                        "unitLabel" to cleanUnit,
                        "quantity" to clampedQty,
                        "ownerScope" to validScope,
                        "pilgrimId" to cleanPilgrimId,
                        "pilgrimName" to cleanPilgrimName,
                        "storageLocation" to storageLocation.trim().take(80),
                        "status" to validStatus,
                        "source" to validSource,
                        "notes" to notes.trim().take(400),
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            } else {
                val ref = supplyItemsCol(uid).document(existing.id)
                path = ref.path
                ref.update(
                    mapOf(
                        "name" to cleanName,
                        "category" to validCat,
                        "specs" to specs.trim().take(120),
                        "unitLabel" to cleanUnit,
                        "quantity" to clampedQty,
                        "ownerScope" to validScope,
                        "pilgrimId" to cleanPilgrimId,
                        "pilgrimName" to cleanPilgrimName,
                        "storageLocation" to storageLocation.trim().take(80),
                        "status" to validStatus,
                        "notes" to notes.trim().take(400),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    suspend fun adjustSupplyQuantity(item: SupplyItem, delta: Long): Result<Unit> {
        var path = "campaigns/supplyItems/${item.id}"
        return try {
            val uid = requireUserId()
            val ref = supplyItemsCol(uid).document(item.id)
            path = ref.path
            val snap = ref.get().await()
            val currentQty = snap.getLong("quantity") ?: item.quantity
            val newQty = (currentQty + delta).coerceIn(0L, 100000L)
            ref.update(
                mapOf(
                    "quantity" to newQty,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun toggleSupplyArchiveStatus(item: SupplyItem): Result<Unit> {
        var path = "campaigns/supplyItems/${item.id}"
        return try {
            val uid = requireUserId()
            val ref = supplyItemsCol(uid).document(item.id)
            path = ref.path
            val nextStatus = if (item.isArchived) SupplyStatus.ACTIVE.wireValue else SupplyStatus.ARCHIVED.wireValue
            ref.update(
                mapOf(
                    "status" to nextStatus,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun deleteSupplyItem(item: SupplyItem): Result<Unit> {
        var path = "campaigns/supplyItems/${item.id}"
        return try {
            val uid = requireUserId()
            val ref = supplyItemsCol(uid).document(item.id)
            path = ref.path
            ref.delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    suspend fun deleteAiCaptureArchive(archive: AiCaptureArchive): Result<Unit> {
        var path = "campaigns/aiCaptureArchives/${archive.id}"
        return try {
            val uid = requireUserId()
            val ref = aiCaptureArchivesCol(uid).document(archive.id)
            path = ref.path
            ref.delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    suspend fun distributeAiCaptureResults(
        captureMode: String,
        title: String,
        summary: String,
        transcript: String,
        items: List<AiDetectedItem>,
        archiveOnly: Boolean,
        pilgrims: List<Pilgrim>,
        existingInventory: List<MedicationInventoryItem>
    ): Result<Int> {
        var path = "campaigns/aiCaptureArchives"
        return try {
            val uid = requireUserId()
            val selectedItems = items.filter { it.selected && it.itemName.isNotBlank() }
            require(selectedItems.isNotEmpty()) { "يرجى تحديد صنف واحد على الأقل للتوزيع أو الأرشفة." }

            val validMode = if (captureMode == "audio") "audio" else "image"
            val itemSource = if (validMode == "audio") "ai_voice" else "ai_camera"
            val today = QafilahTime.todayRiyadh()
            val pilgrimMap = pilgrims.associateBy { it.id }
            val syncedPilgrimIds = mutableSetOf<String>()
            var syncAllInboxes = false

            val batch = db.batch()
            val routedLabels = linkedSetOf<String>()
            val invQuantityUpdates = mutableMapOf<String, Long>()
            val existingInvByName = existingInventory.associateBy { it.name.trim().lowercase() }

            if (!archiveOnly) {
                for (item in selectedItems) {
                    val cleanName = item.itemName.trim().take(80)
                    val qty = item.quantity.coerceIn(1L, 10000L)
                    val matchedPilgrim = item.matchedPilgrimId.takeIf { it.isNotBlank() }?.let { pilgrimMap[it] }
                    val dest = if (
                        matchedPilgrim == null &&
                        item.destination in listOf(
                            AiRoutingDestination.PILGRIM_MEDICATION,
                            AiRoutingDestination.DISPENSE_TO_PILGRIM,
                            AiRoutingDestination.PILGRIM_BELONGING_NOTE
                        )
                    ) {
                        if (item.itemKind == "medication") AiRoutingDestination.PHARMACY_INVENTORY
                        else AiRoutingDestination.SUPERVISOR_SUPPLY
                    } else {
                        item.destination
                    }

                    routedLabels.add(dest.arabicLabel)

                    when (dest) {
                        AiRoutingDestination.PHARMACY_INVENTORY -> {
                            val existingMatch = existingInvByName[cleanName.lowercase()]
                            if (existingMatch != null) {
                                val baseQty = invQuantityUpdates[existingMatch.id] ?: existingMatch.quantity
                                val updatedQty = (baseQty + qty).coerceIn(0L, 100000L)
                                invQuantityUpdates[existingMatch.id] = updatedQty
                                batch.update(
                                    medInventoryCol(uid).document(existingMatch.id),
                                    mapOf(
                                        "quantity" to updatedQty,
                                        "updatedAt" to FieldValue.serverTimestamp()
                                    )
                                )
                            } else {
                                val invRef = medInventoryCol(uid).document()
                                path = invRef.path
                                val validCat = MedCategory.fromWire(item.category).wireValue
                                val validUnit = MedUnit.fromWire(item.medUnit).wireValue
                                batch.set(
                                    invRef,
                                    mapOf(
                                        "userId" to uid,
                                        "name" to cleanName,
                                        "category" to validCat,
                                        "strength" to item.specs.trim().take(40),
                                        "unit" to validUnit,
                                        "quantity" to qty,
                                        "lowThreshold" to 5L,
                                        "expiryDate" to (item.expiryDate.trim().takeIf { it.length == 10 }.orEmpty()),
                                        "notes" to item.notes.trim().take(400),
                                        "demo" to false,
                                        "createdAt" to FieldValue.serverTimestamp(),
                                        "updatedAt" to FieldValue.serverTimestamp()
                                    )
                                )
                            }
                        }

                        AiRoutingDestination.PILGRIM_MEDICATION -> {
                            val p = matchedPilgrim!!
                            val medRef = medsCol(uid).document()
                            path = medRef.path
                            val cleanTimes = item.suggestedTimes
                                .mapNotNull { QafilahTime.normalizeTimeLabel(it) }
                                .distinct()
                                .ifEmpty { listOf("08:00") }
                                .take(12)
                            batch.set(
                                medRef,
                                mapOf(
                                    "userId" to uid,
                                    "pilgrimId" to p.id,
                                    "name" to cleanName,
                                    "dose" to item.suggestedDose.trim().ifBlank {
                                        item.specs.trim().ifBlank { "${QafilahTime.toArabicDigits(qty.toInt())} ${item.unitLabel}" }
                                    }.take(40),
                                    "times" to cleanTimes,
                                    "notes" to item.notes.trim().take(300),
                                    "active" to true,
                                    "stockItemId" to "",
                                    "unitsPerDose" to 1L,
                                    "createdAt" to FieldValue.serverTimestamp(),
                                    "updatedAt" to FieldValue.serverTimestamp()
                                )
                            )
                            syncedPilgrimIds.add(p.id)
                        }

                        AiRoutingDestination.DISPENSE_TO_PILGRIM -> {
                            val p = matchedPilgrim!!
                            val existingMatch = existingInvByName[cleanName.lowercase()]
                            val baseQty = existingMatch?.let { invQuantityUpdates[it.id] ?: it.quantity } ?: 0L
                            val canDeductFromStock = existingMatch != null && baseQty >= qty
                            if (canDeductFromStock && existingMatch != null) {
                                val nextQty = (baseQty - qty).coerceIn(0L, 100000L)
                                invQuantityUpdates[existingMatch.id] = nextQty
                                batch.update(
                                    medInventoryCol(uid).document(existingMatch.id),
                                    mapOf(
                                        "quantity" to nextQty,
                                        "updatedAt" to FieldValue.serverTimestamp()
                                    )
                                )
                            }
                            val logRef = dispenseLogsCol(uid).document()
                            path = logRef.path
                            batch.set(
                                logRef,
                                mapOf(
                                    "userId" to uid,
                                    "stockItemId" to if (canDeductFromStock && existingMatch != null) existingMatch.id else "",
                                    "medicationName" to cleanName,
                                    "pilgrimId" to p.id,
                                    "pilgrimName" to p.fullName.trim().ifBlank { "حاج" }.take(80),
                                    "quantityDispensed" to qty,
                                    "unit" to MedUnit.fromWire(item.medUnit).wireValue,
                                    "reason" to item.notes.trim().ifBlank { "صرف مباشر عبر التحليل الذكي" }.take(300),
                                    "dispensedBy" to "supervisor",
                                    "day" to today,
                                    "demo" to false,
                                    "dispensedAt" to FieldValue.serverTimestamp()
                                )
                            )
                        }

                        AiRoutingDestination.SUPERVISOR_SUPPLY -> {
                            val supRef = supplyItemsCol(uid).document()
                            path = supRef.path
                            batch.set(
                                supRef,
                                mapOf(
                                    "userId" to uid,
                                    "name" to cleanName,
                                    "category" to SupplyCategory.fromWire(item.category).wireValue,
                                    "specs" to item.specs.trim().take(120),
                                    "unitLabel" to item.unitLabel.trim().ifBlank { "قطعة" }.take(24),
                                    "quantity" to qty,
                                    "ownerScope" to "supervisor",
                                    "pilgrimId" to "",
                                    "pilgrimName" to "",
                                    "storageLocation" to item.storageLocation.trim().take(80),
                                    "status" to "active",
                                    "source" to itemSource,
                                    "notes" to item.notes.trim().take(400),
                                    "createdAt" to FieldValue.serverTimestamp(),
                                    "updatedAt" to FieldValue.serverTimestamp()
                                )
                            )
                        }

                        AiRoutingDestination.PILGRIM_BELONGING_NOTE -> {
                            val p = matchedPilgrim!!
                            val supRef = supplyItemsCol(uid).document()
                            path = supRef.path
                            batch.set(
                                supRef,
                                mapOf(
                                    "userId" to uid,
                                    "name" to cleanName,
                                    "category" to SupplyCategory.fromWire(
                                        if (item.category == "other") "pilgrim_belonging" else item.category
                                    ).wireValue,
                                    "specs" to item.specs.trim().take(120),
                                    "unitLabel" to item.unitLabel.trim().ifBlank { "قطعة" }.take(24),
                                    "quantity" to qty,
                                    "ownerScope" to "pilgrim",
                                    "pilgrimId" to p.id,
                                    "pilgrimName" to p.fullName.trim().take(80),
                                    "storageLocation" to item.storageLocation.trim().ifBlank {
                                        if (p.roomNo.isNotBlank()) "غرفة ${p.roomNo}" else ""
                                    }.take(80),
                                    "status" to "active",
                                    "source" to itemSource,
                                    "notes" to item.notes.trim().take(400),
                                    "createdAt" to FieldValue.serverTimestamp(),
                                    "updatedAt" to FieldValue.serverTimestamp()
                                )
                            )
                        }

                        AiRoutingDestination.SUPERVISOR_INSTRUCTION -> {
                            val insRef = instructionsCol(uid).document()
                            path = insRef.path
                            val bodyText = buildString {
                                append(cleanName)
                                if (item.notes.isNotBlank()) {
                                    append(" — ")
                                    append(item.notes.trim())
                                }
                            }.take(800)
                            batch.set(
                                insRef,
                                mapOf(
                                    "userId" to uid,
                                    "body" to bodyText,
                                    "targetType" to if (matchedPilgrim != null) "pilgrim" else "all",
                                    "targetId" to (matchedPilgrim?.id ?: ""),
                                    "urgent" to false,
                                    "demo" to false,
                                    "createdAt" to FieldValue.serverTimestamp(),
                                    "updatedAt" to FieldValue.serverTimestamp()
                                )
                            )
                            if (matchedPilgrim != null) {
                                syncedPilgrimIds.add(matchedPilgrim.id)
                            } else {
                                syncAllInboxes = true
                            }
                        }

                        AiRoutingDestination.ARCHIVE_ONLY -> {
                            // Captured directly inside the archive record below
                        }
                    }
                }
            } else {
                routedLabels.add(AiRoutingDestination.ARCHIVE_ONLY.arabicLabel)
            }

            val scopeSet = selectedItems.map { item ->
                if (item.matchedPilgrimId.isNotBlank() && item.ownerScope == OwnerScope.PILGRIM) "pilgrim" else "supervisor"
            }.toSet()
            val archiveScope = when {
                scopeSet.size > 1 -> "mixed"
                scopeSet.firstOrNull() == "pilgrim" -> "pilgrim"
                else -> "supervisor"
            }
            val singlePilgrimIds = selectedItems.mapNotNull { it.matchedPilgrimId.takeIf { id -> id.isNotBlank() } }.distinct()
            val archivePilgrim = if (singlePilgrimIds.size == 1 && archiveScope == "pilgrim") {
                pilgrimMap[singlePilgrimIds.first()]
            } else null

            val totalUnits = selectedItems.sumOf { it.quantity }.coerceIn(0L, 100000L)
            val itemsSummaryText = selectedItems.joinToString("\n") { item ->
                val targetLabel = if (archiveOnly) AiRoutingDestination.ARCHIVE_ONLY.arabicLabel else item.destination.arabicLabel
                val ownerTag = if (item.matchedPilgrimName.isNotBlank() && item.ownerScope == OwnerScope.PILGRIM) {
                    " [${item.matchedPilgrimName}]"
                } else {
                    ""
                }
                "• ${item.itemName} (${QafilahTime.toArabicDigits(item.quantity.toInt())} ${item.unitLabel})$ownerTag ← $targetLabel"
            }.take(2000)

            val archiveRef = aiCaptureArchivesCol(uid).document()
            path = archiveRef.path
            batch.set(
                archiveRef,
                mapOf(
                    "userId" to uid,
                    "captureMode" to validMode,
                    "title" to title.trim().ifBlank { "أرشيف تحليل ذكي" }.take(100),
                    "summary" to summary.trim().take(800),
                    "transcript" to transcript.trim().take(2000),
                    "ownerScope" to archiveScope,
                    "pilgrimId" to (archivePilgrim?.id ?: ""),
                    "pilgrimName" to (archivePilgrim?.fullName?.take(80) ?: ""),
                    "totalItems" to selectedItems.size.toLong().coerceIn(0L, 500L),
                    "totalUnits" to totalUnits,
                    "itemsSummary" to itemsSummaryText,
                    "routedSections" to routedLabels.take(20),
                    "archivedOnly" to archiveOnly,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )

            batch.commit().await()

            if (syncAllInboxes) {
                syncPilgrimInboxes(uid)
            } else if (syncedPilgrimIds.isNotEmpty()) {
                syncPilgrimInboxes(uid, onlyPilgrimIds = syncedPilgrimIds)
            }

            Result.success(selectedItems.size)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }
}
