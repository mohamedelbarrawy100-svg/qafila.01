package com.example.data

import android.content.Context
import com.example.R
import com.example.core.OperationType
import com.example.core.handleFirestoreError
import com.example.model.AccessCode
import com.example.model.Campaign
import com.example.model.DoseLog
import com.example.model.Group
import com.example.model.InboxInstruction
import com.example.model.InboxMed
import com.example.model.InboxMovement
import com.example.model.Instruction
import com.example.model.InstructionRead
import com.example.model.Medication
import com.example.model.Movement
import com.example.model.PhoneBundle
import com.example.model.Pilgrim
import com.example.model.PilgrimInbox
import com.example.model.PilgrimLink
import com.example.model.QafilahCopy
import com.example.model.QafilahTime
import com.example.model.SupervisorWorkspace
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
    private fun doseLogsCol(supUid: String) = campaignRef(supUid).collection("doseLogs")
    private fun movementsCol(supUid: String) = campaignRef(supUid).collection("movements")
    private fun instructionsCol(supUid: String) = campaignRef(supUid).collection("instructions")
    private fun readsCol(supUid: String) = campaignRef(supUid).collection("instructionReads")
    private fun inboxesCol(supUid: String) = campaignRef(supUid).collection("pilgrimInboxes")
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

        val baseFlow = combine(campaignFlow, groupsFlow, pilgrimsFlow, medsFlow) { c, g, p, m ->
            SupervisorWorkspace(campaign = c, groups = g, pilgrims = p, medications = m)
        }
        val activityFlow = combine(logsFlow, movesFlow, instrFlow, readsFlow) { l, mv, ins, r ->
            QuadActivity(l, mv, ins, r)
        }
        emitAll(
            combine(baseFlow, activityFlow) { base, act ->
                base.copy(
                    doseLogs = act.logs,
                    movements = act.moves,
                    instructions = act.instructions,
                    instructionReads = act.reads
                )
            }
        )
    }

    private data class QuadActivity(
        val logs: List<DoseLog>,
        val moves: List<Movement>,
        val instructions: List<Instruction>,
        val reads: List<InstructionRead>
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
            val reads = readsCol(uid).whereEqualTo("pilgrimId", pilgrim.id).get().await()

            val batch = db.batch()
            meds.documents.forEach { batch.delete(it.reference) }
            logs.documents.forEach { batch.delete(it.reference) }
            reads.documents.forEach { batch.delete(it.reference) }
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
        active: Boolean
    ): Result<Unit> {
        var path = "campaigns/medications"
        return try {
            val uid = requireUserId()
            val cleanName = name.trim().take(80)
            require(cleanName.isNotBlank()) { "يرجى كتابة اسم الدواء." }
            val cleanTimes = times.mapNotNull { QafilahTime.normalizeTimeLabel(it) }.distinct().sorted().take(12)
            require(cleanTimes.isNotEmpty()) { "يرجى تحديد موعد واحد على الأقل (مثل 08:00)." }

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

            // Update group Umrah schedules if empty
            val batch = db.batch()
            groups.forEachIndexed { idx, g ->
                if (g.umrahDate.isBlank()) {
                    val umrahDay = QafilahTime.addDays(today, (idx / 2).toLong())
                    val umrahTime = if (idx % 2 == 0) "08:30" else "21:00"
                    batch.update(
                        groupsCol(uid).document(g.id),
                        mapOf(
                            "umrahDate" to umrahDay,
                            "umrahTime" to umrahTime,
                            "meetingPoint" to "لوبي $hotel",
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    )
                }
            }

            QafilahCopy.DEMO_PILGRIMS.forEachIndexed { idx, seed ->
                val pRef = pilgrimsCol(uid).document()
                path = pRef.path
                val code = allocateUniqueAccessCode()
                val refCode = "Q-%03d".format(startCount + idx + 1)
                val gid = groups.getOrNull(seed.groupIndex)?.id.orEmpty()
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
                        "conditions" to seed.conditions,
                        "habits" to seed.habits,
                        "commitments" to seed.commitments,
                        "groupId" to gid,
                        "notes" to seed.notes,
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

            val refsToDelete = mutableListOf<com.google.firebase.firestore.DocumentReference>()
            demoMoves.documents.forEach { refsToDelete.add(it.reference) }
            demoInstr.documents.forEach { refsToDelete.add(it.reference) }

            for (p in demoPilgrims) {
                val meds = medsCol(uid).whereEqualTo("pilgrimId", p.id).get().await()
                val logs = doseLogsCol(uid).whereEqualTo("pilgrimId", p.id).get().await()
                val reads = readsCol(uid).whereEqualTo("pilgrimId", p.id).get().await()
                meds.documents.forEach { refsToDelete.add(it.reference) }
                logs.documents.forEach { refsToDelete.add(it.reference) }
                reads.documents.forEach { refsToDelete.add(it.reference) }
                refsToDelete.add(inboxesCol(uid).document(p.id))
                if (p.accessCode.isNotBlank()) refsToDelete.add(accessCodesCol().document(p.accessCode))
                if (p.linkedUserId.isNotBlank()) refsToDelete.add(pilgrimLinksCol().document(p.linkedUserId))
                refsToDelete.add(pilgrimsCol(uid).document(p.id))
            }

            refsToDelete.chunked(380).forEach { chunk ->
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
}
