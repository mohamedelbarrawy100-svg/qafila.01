package com.example.viewmodel

import android.content.Context
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.data.QafilahRepository
import com.example.model.AiCaptureArchive
import com.example.model.AiDetectedItem
import com.example.model.InboxInstruction
import com.example.model.InboxMed
import com.example.model.InboxMovement
import com.example.model.MashaaerZone
import com.example.model.Medication
import com.example.model.MedicationDispenseLog
import com.example.model.MedicationInventoryItem
import com.example.model.PhoneBundle
import com.example.model.Pilgrim
import com.example.model.PilgrimFilter
import com.example.model.PilgrimLink
import com.example.model.PilgrimSort
import com.example.model.QafilahCopy
import com.example.model.QafilahTime
import com.example.model.SupervisorWorkspace
import com.example.model.SupplyItem
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

sealed interface UiStreamState<out T> {
    data object Loading : UiStreamState<Nothing>
    data class Success<T>(val data: T) : UiStreamState<T>
    data class Error(val message: String) : UiStreamState<Nothing>
}

sealed interface RoleRoute {
    data object Loading : RoleRoute
    data object Supervisor : RoleRoute
    data class LinkedPilgrim(val link: PilgrimLink) : RoleRoute
    data class Error(val message: String) : RoleRoute
}

@OptIn(ExperimentalCoroutinesApi::class)
class QafilahViewModel(
    private val repo: QafilahRepository,
    val currentUserId: String
) : ViewModel() {

    private fun <T> Flow<T>.toUiStreamState(fallbackMsg: String): StateFlow<UiStreamState<T>> =
        map<T, UiStreamState<T>> { UiStreamState.Success(it) }
            .catch { error ->
                val fsErr = generateSequence(error) { it.cause }
                    .filterIsInstance<FirebaseFirestoreException>()
                    .firstOrNull()
                if (fsErr == null && error is CancellationException) throw error
                val root = fsErr ?: error
                emit(UiStreamState.Error(root.message ?: fallbackMsg))
            }
            .stateIn(
                scope = viewModelScope,
                started = SharingStarted.WhileSubscribed(5_000L),
                initialValue = UiStreamState.Loading
            )

    val roleRoute: StateFlow<RoleRoute> = repo.observePilgrimLink(currentUserId)
        .map<PilgrimLink?, RoleRoute> { link ->
            if (link == null) RoleRoute.Supervisor else RoleRoute.LinkedPilgrim(link)
        }
        .catch { error ->
            val fsErr = generateSequence(error) { it.cause }
                .filterIsInstance<FirebaseFirestoreException>()
                .firstOrNull()
            if (fsErr == null && error is CancellationException) throw error
            val root = fsErr ?: error
            emit(RoleRoute.Error(root.message ?: "تعذر التحقق من نوع الحساب."))
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5_000L),
            initialValue = RoleRoute.Loading
        )

    val workspaceState: StateFlow<UiStreamState<SupervisorWorkspace>> = roleRoute
        .flatMapLatest { route ->
            when (route) {
                RoleRoute.Supervisor -> repo.observeSupervisorWorkspace(currentUserId)
                else -> flowOf(SupervisorWorkspace())
            }
        }
        .toUiStreamState("تعذر تحميل بيانات القافلة.")

    val pilgrimBundleState: StateFlow<UiStreamState<PhoneBundle>> = roleRoute
        .flatMapLatest { route ->
            when (route) {
                is RoleRoute.LinkedPilgrim -> repo.observePilgrimPhoneBundle(
                    supervisorUid = route.link.supervisorUid,
                    pilgrimId = route.link.pilgrimId,
                    pilgrimUid = currentUserId
                )
                else -> flowOf(PhoneBundle())
            }
        }
        .toUiStreamState("تعذر تحميل صفحة الحاج.")

    private val _searchQuery = MutableStateFlow("")
    val searchQuery: StateFlow<String> = _searchQuery.asStateFlow()

    private val _pilgrimFilter = MutableStateFlow(PilgrimFilter.ALL)
    val pilgrimFilter: StateFlow<PilgrimFilter> = _pilgrimFilter.asStateFlow()

    private val _pilgrimSort = MutableStateFlow(PilgrimSort.NAME)
    val pilgrimSort: StateFlow<PilgrimSort> = _pilgrimSort.asStateFlow()

    private val _statusMessage = MutableStateFlow<String?>(null)
    val statusMessage: StateFlow<String?> = _statusMessage.asStateFlow()

    private val _isBusy = MutableStateFlow(false)
    val isBusy: StateFlow<Boolean> = _isBusy.asStateFlow()

    private var provisioned = false

    fun ensureProvisioned() {
        if (provisioned) return
        provisioned = true
        viewModelScope.launch {
            repo.ensureCampaignProvisioned().onFailure { e ->
                _statusMessage.value = e.localizedMessage ?: "تعذر تهيئة القافلة."
            }
        }
    }

    fun clearStatusMessage() {
        _statusMessage.value = null
    }

    fun setStatusMessage(msg: String) {
        _statusMessage.value = msg
    }

    fun setSearchQuery(q: String) {
        _searchQuery.value = q
    }

    fun setPilgrimFilter(filter: PilgrimFilter) {
        _pilgrimFilter.value = filter
    }

    fun setPilgrimSort(sort: PilgrimSort) {
        _pilgrimSort.value = sort
    }

    fun buildPreviewBundle(pilgrimId: String, workspace: SupervisorWorkspace): PhoneBundle? {
        val pilgrim = workspace.pilgrims.firstOrNull { it.id == pilgrimId } ?: return null
        val grp = workspace.groups.firstOrNull { it.id == pilgrim.groupId }
        val today = QafilahTime.todayRiyadh()
        val pMeds = workspace.medications
            .filter { it.pilgrimId == pilgrimId && it.active }
            .map { InboxMed(it.id, it.name, it.dose, it.times, it.notes) }
        val pMoves = workspace.movements
            .filter { it.groupId.isBlank() || it.groupId == pilgrim.groupId }
            .map { InboxMovement(it.id, it.title, it.kind, it.day, it.timeLabel, it.place, it.notes) }
        val pInstr = workspace.instructions
            .filter { ins ->
                when (ins.targetType) {
                    "all" -> true
                    "group" -> ins.targetId == pilgrim.groupId && pilgrim.groupId.isNotBlank()
                    "pilgrim" -> ins.targetId == pilgrim.id
                    else -> false
                }
            }
            .map {
                InboxInstruction(
                    id = it.id,
                    body = it.body,
                    urgent = it.urgent,
                    targetType = it.targetType,
                    createdAtMillis = it.createdAt?.toDate()?.time ?: 0L
                )
            }
        val todayLogs = workspace.doseLogs.filter { it.day == today && it.pilgrimId == pilgrimId }
        val readIds = workspace.instructionReads.filter { it.pilgrimId == pilgrimId }.map { it.instructionId }.toSet()

        return PhoneBundle(
            campaign = workspace.campaign,
            pilgrim = pilgrim,
            groupName = grp?.name ?: "",
            umrahDate = grp?.umrahDate ?: "",
            umrahTime = grp?.umrahTime ?: "",
            umrahMeetingPoint = grp?.meetingPoint ?: "",
            meds = pMeds,
            movements = pMoves,
            instructions = pInstr,
            todayLogs = todayLogs,
            readInstructionIds = readIds,
            isPreview = true
        )
    }

    private fun runAction(
        successMsg: String? = null,
        block: suspend () -> Result<*>
    ) {
        viewModelScope.launch {
            _isBusy.value = true
            val res = block()
            _isBusy.value = false
            res.onSuccess {
                if (!successMsg.isNullOrBlank()) _statusMessage.value = successMsg
            }.onFailure { e ->
                _statusMessage.value = e.localizedMessage ?: "حدث خطأ أثناء تنفيذ العملية."
            }
        }
    }

    fun loadDemoData() = runAction("تم تحميل ١٠ حجاج تجريبيين مع الأدوية والتحركات") {
        repo.loadDemoData()
    }

    fun clearDemoData() = runAction("تم مسح البيانات التوضيحية") {
        repo.clearDemoData()
    }

    fun saveCampaign(
        title: String,
        startDate: String,
        days: Long,
        hotelName: String,
        supervisorName: String,
        supervisorPhone: String,
        notes: String,
        arafahDate: String
    ) = runAction("تم حفظ بيانات القافلة") {
        repo.saveCampaign(title, startDate, days, hotelName, supervisorName, supervisorPhone, notes, arafahDate)
    }

    fun addGroup(name: String, meetingPoint: String, currentCount: Int) = runAction("تمت إضافة المجموعة") {
        repo.addGroup(name, meetingPoint, currentCount)
    }

    fun updateGroup(
        groupId: String,
        name: String,
        umrahDate: String,
        umrahTime: String,
        meetingPoint: String,
        notes: String
    ) = runAction("تم تحديث بيانات المجموعة") {
        repo.updateGroup(groupId, name, umrahDate, umrahTime, meetingPoint, notes)
    }

    fun deleteGroup(groupId: String) = runAction("تم حذف المجموعة") {
        repo.deleteGroup(groupId)
    }

    fun savePilgrim(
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
        notes: String,
        onSaved: (String) -> Unit
    ) {
        viewModelScope.launch {
            _isBusy.value = true
            val res = repo.savePilgrim(
                existing, existingCount, fullName, gender, age, phone, passportNo, visaNo,
                qrPayload, address, country, hotelName, roomNo, bedNo,
                egyptContactName, egyptContactPhone, healthStatus, conditions,
                habits, commitments, groupId, notes
            )
            _isBusy.value = false
            res.onSuccess { id ->
                _statusMessage.value = if (existing == null) "تمت إضافة الحاج وتوليد رمز الدخول" else "تم حفظ التعديلات"
                onSaved(id)
            }.onFailure { e ->
                _statusMessage.value = e.localizedMessage ?: "تعذر حفظ بيانات الحاج."
            }
        }
    }

    fun rotateAccessCode(pilgrim: Pilgrim, onGenerated: (String) -> Unit = {}) {
        viewModelScope.launch {
            _isBusy.value = true
            val res = repo.rotateAccessCode(pilgrim)
            _isBusy.value = false
            res.onSuccess { newCode ->
                _statusMessage.value = "تم توليد رمز التحقق الجديد (${QafilahCopy.spacedCode(newCode)}) وإلغاء الربط السابق"
                onGenerated(newCode)
            }.onFailure { e ->
                _statusMessage.value = e.localizedMessage ?: "تعذر توليد رمز تحقق جديد."
            }
        }
    }

    fun ensureMissingAccessCodes(pilgrims: List<Pilgrim>) {
        viewModelScope.launch {
            _isBusy.value = true
            val res = repo.ensureMissingAccessCodes(pilgrims)
            _isBusy.value = false
            res.onSuccess { count ->
                _statusMessage.value = if (count > 0) {
                    "تم توليد رموز تحقق من ٦ أرقام لـ ${QafilahTime.toArabicDigits(count)} حاج"
                } else {
                    "جميع الحجاج يملكون رموز تحقق جاهزة من ٦ أرقام"
                }
            }.onFailure { e ->
                _statusMessage.value = e.localizedMessage ?: "تعذر توليد الرموز المفقودة."
            }
        }
    }

    fun unlinkPilgrimDevice(pilgrim: Pilgrim) = runAction("تم فصل الهاتف المرتبط بالحاج") {
        repo.unlinkPilgrimDevice(pilgrim)
    }

    fun keepDemoPilgrim(pilgrimId: String) = runAction("تم تثبيت الحاج ضمن القافلة الدائمة") {
        repo.keepDemoPilgrim(pilgrimId)
    }

    fun deletePilgrim(pilgrim: Pilgrim, onDeleted: () -> Unit) {
        viewModelScope.launch {
            _isBusy.value = true
            val res = repo.deletePilgrim(pilgrim)
            _isBusy.value = false
            res.onSuccess {
                _statusMessage.value = "تم حذف ملف الحاج"
                onDeleted()
            }.onFailure { e ->
                _statusMessage.value = e.localizedMessage ?: "تعذر حذف ملف الحاج."
            }
        }
    }

    fun saveMedication(
        existing: Medication?,
        pilgrimId: String,
        name: String,
        dose: String,
        times: List<String>,
        notes: String,
        active: Boolean,
        stockItemId: String = "",
        unitsPerDose: Long = 1L
    ) = runAction(if (existing == null) "تمت إضافة الدواء" else "تم تحديث الدواء") {
        repo.saveMedication(existing, pilgrimId, name, dose, times, notes, active, stockItemId, unitsPerDose)
    }

    fun deleteMedication(med: Medication) = runAction("تم حذف الدواء") {
        repo.deleteMedication(med)
    }

    fun saveInventoryItem(
        existing: MedicationInventoryItem?,
        name: String,
        category: String,
        strength: String,
        unit: String,
        quantity: Long,
        lowThreshold: Long,
        expiryDate: String,
        notes: String
    ) = runAction(if (existing == null) "تمت إضافة الصنف الدوائي للصيدلية" else "تم تحديث مخزون الدواء") {
        repo.saveInventoryItem(existing, name, category, strength, unit, quantity, lowThreshold, expiryDate, notes)
    }

    fun adjustInventoryQuantity(item: MedicationInventoryItem, delta: Long) =
        runAction(if (delta >= 0) "تمت زيادة الرصيد بالمخزون" else "تم تعديل الرصيد بالمخزون") {
            repo.adjustInventoryQuantity(item, delta)
        }

    fun deleteInventoryItem(item: MedicationInventoryItem) = runAction("تم حذف الصنف من الصيدلية") {
        repo.deleteInventoryItem(item)
    }

    fun dispenseMedication(
        stockItem: MedicationInventoryItem,
        pilgrim: Pilgrim,
        quantity: Long,
        reason: String
    ) = runAction("تم صرف «${stockItem.name}» للحاج ${pilgrim.fullName} وتحديث المخزون") {
        repo.dispenseMedication(stockItem, pilgrim, quantity, reason)
    }

    fun dispenseCustomMedication(
        pilgrim: Pilgrim,
        medicationName: String,
        quantity: Long,
        unit: String,
        reason: String
    ) = runAction("تم تسجيل صرف «$medicationName» للحاج ${pilgrim.fullName}") {
        repo.dispenseCustomMedication(pilgrim, medicationName, quantity, unit, reason)
    }

    fun deleteDispenseLog(log: MedicationDispenseLog, restoreToStock: Boolean) =
        runAction(
            if (restoreToStock && log.stockItemId.isNotBlank()) "تم حذف السجل وإرجاع الكمية لمخزون الصيدلية"
            else "تم حذف سجل الصرف"
        ) {
            repo.deleteDispenseLog(log, restoreToStock)
        }

    fun confirmDose(
        supervisorUid: String,
        pilgrimId: String,
        linkedUserId: String,
        medicationId: String,
        timeLabel: String,
        confirmedBy: String
    ) = runAction("تم تأكيد الجرعة") {
        repo.confirmDose(supervisorUid, pilgrimId, linkedUserId, medicationId, timeLabel, confirmedBy)
    }

    fun undoDose(supervisorUid: String, logId: String) = runAction("تم التراجع عن تأكيد الجرعة") {
        repo.undoDose(supervisorUid, logId)
    }

    fun addMovement(
        title: String,
        kind: String,
        day: String,
        timeLabel: String,
        place: String,
        groupId: String,
        notes: String
    ) = runAction("تمت إضافة التحرك للجدول") {
        repo.addMovement(title, kind, day, timeLabel, place, groupId, notes)
    }

    fun deleteMovement(moveId: String) = runAction("تم حذف التحرك") {
        repo.deleteMovement(moveId)
    }

    fun generateTamattuPlan(arafahDate: String, hotelName: String) =
        runAction("تم توليد جدول مناسك حج التمتع حول يوم عرفة") {
            repo.generateTamattuPlan(arafahDate, hotelName)
        }

    fun sendInstruction(
        body: String,
        targetType: String,
        targetId: String,
        urgent: Boolean
    ) = runAction("تم إرسال التعليمات للحجاج المستهدفين") {
        repo.sendInstruction(body, targetType, targetId, urgent)
    }

    fun deleteInstruction(instructionId: String) = runAction("تم حذف الرسالة") {
        repo.deleteInstruction(instructionId)
    }

    fun markInstructionRead(
        supervisorUid: String,
        instructionId: String,
        pilgrimId: String,
        linkedUserId: String
    ) {
        viewModelScope.launch {
            repo.markInstructionRead(supervisorUid, instructionId, pilgrimId, linkedUserId)
                .onFailure { e ->
                    _statusMessage.value = e.localizedMessage ?: "تعذر تسجيل الاطلاع."
                }
        }
    }

    fun claimAccessCode(code: String, onLinked: () -> Unit = {}) {
        viewModelScope.launch {
            _isBusy.value = true
            val res = repo.claimAccessCode(code)
            _isBusy.value = false
            res.onSuccess {
                _statusMessage.value = "تم ربط حسابك بملف الحاج بنجاح"
                onLinked()
            }.onFailure { e ->
                _statusMessage.value = e.localizedMessage ?: "تعذر الربط بالرمز المدخل."
            }
        }
    }

    fun leavePilgrimMode() = runAction("تم الخروج من وضع الحاج") {
        repo.leavePilgrimMode()
    }

    fun saveRitualStep(stepKey: String, completed: Boolean, notes: String) =
        runAction(if (completed) "تم تسجيل إنجاز المنسك" else "تم تحديث متابعة المنسك") {
            repo.saveRitualStep(stepKey, completed, notes)
        }

    fun assignPilgrimGroup(pilgrimId: String, groupId: String) =
        runAction("تم نقل الحاج إلى المجموعة المحددة") {
            repo.assignPilgrimGroup(pilgrimId, groupId)
        }

    fun updatePilgrimHealthStatus(
        pilgrim: Pilgrim,
        newStatus: String,
        groupName: String = ""
    ) = runAction(
        if (newStatus == "needs_care") "تم تحويل الحالة إلى رعاية خاصة وإطلاق نداء طوارئ فوري"
        else "تم تحديث الحالة الصحية وإصدار تنبيه فوري للمتابعة"
    ) {
        repo.updatePilgrimHealthStatus(pilgrim, newStatus, groupName)
    }

    fun triggerHealthEmergency(
        pilgrim: Pilgrim,
        reason: String,
        groupName: String = ""
    ) = runAction("تم إطلاق نداء طوارئ صحي عاجل للمتابعة الفورية") {
        repo.triggerSupervisorHealthEmergency(pilgrim, reason, groupName)
    }

    fun sendPilgrimEmergencyDistress(
        supervisorUid: String,
        pilgrim: Pilgrim,
        groupName: String,
        reason: String,
        onSent: () -> Unit = {}
    ) {
        viewModelScope.launch {
            _isBusy.value = true
            val res = repo.sendPilgrimEmergencyDistress(supervisorUid, pilgrim, groupName, reason)
            _isBusy.value = false
            res.onSuccess {
                _statusMessage.value = "تم إرسال نداء الطوارئ الفوري إلى المشرف — ابقَ في مكانك"
                onSent()
            }.onFailure { e ->
                _statusMessage.value = e.localizedMessage ?: "تعذر إرسال نداء الطوارئ، اتصل بالمشرف هاتفياً فوراً."
            }
        }
    }

    fun updatePilgrimDelayStatus(
        pilgrim: Pilgrim,
        delayed: Boolean,
        groupName: String = "",
        note: String = ""
    ) = runAction(
        if (delayed) "تم تسجيل تأخر الحاج عن المجموعة وإصدار تنبيه فوري"
        else "تم تحديث حالة الحاج إلى منتظم مع المجموعة"
    ) {
        repo.updatePilgrimDelayStatus(pilgrim, delayed, groupName, note)
    }

    fun updatePilgrimLocation(
        pilgrim: Pilgrim,
        zone: MashaaerZone,
        latitude: Double = zone.centerLat,
        longitude: Double = zone.centerLng,
        note: String = "",
        source: String = "manual"
    ) = runAction("تم تحديث موقع ${pilgrim.fullName} إلى ${zone.shortLabel}") {
        repo.updatePilgrimLocation(
            supervisorUid = currentUserId,
            pilgrimId = pilgrim.id,
            zone = zone,
            latitude = latitude,
            longitude = longitude,
            note = note,
            source = source
        )
    }

    fun updateGroupLocation(
        groupId: String,
        groupName: String,
        zone: MashaaerZone,
        latitude: Double = zone.centerLat,
        longitude: Double = zone.centerLng,
        note: String = "",
        syncGroupMembers: Boolean = true
    ) = runAction("تم تحديث موقع $groupName في ${zone.shortLabel}") {
        repo.updateGroupLocation(
            groupId = groupId,
            zone = zone,
            latitude = latitude,
            longitude = longitude,
            note = note,
            syncGroupMembers = syncGroupMembers
        )
    }

    fun shareLinkedPilgrimLocation(
        supervisorUid: String,
        pilgrimId: String,
        zone: MashaaerZone,
        latitude: Double,
        longitude: Double,
        note: String,
        source: String
    ) = runAction("تم تحديث موقعك على الخريطة عند ${zone.shortLabel}") {
        repo.updatePilgrimLocation(
            supervisorUid = supervisorUid,
            pilgrimId = pilgrimId,
            zone = zone,
            latitude = latitude,
            longitude = longitude,
            note = note,
            source = source
        )
    }

    fun resolveSupervisorAlert(alertId: String, resolved: Boolean = true) =
        runAction(if (resolved) "تم إغلاق التنبيه" else "تمت إعادة فتح التنبيه") {
            repo.resolveSupervisorAlert(alertId, resolved)
        }

    fun resolveAllSupervisorAlerts(alertIds: List<String>) =
        runAction("تمت معالجة جميع التنبيهات المفتوحة") {
            repo.resolveAllSupervisorAlerts(alertIds)
        }

    fun saveSupplyItem(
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
    ) = runAction(if (existing == null) "تم حفظ الصنف في العهدة والمخزن" else "تم تحديث بيانات الصنف") {
        repo.saveSupplyItem(
            existing = existing,
            name = name,
            category = category,
            specs = specs,
            unitLabel = unitLabel,
            quantity = quantity,
            ownerScope = ownerScope,
            pilgrimId = pilgrimId,
            pilgrimName = pilgrimName,
            storageLocation = storageLocation,
            status = status,
            source = source,
            notes = notes
        )
    }

    fun adjustSupplyQuantity(item: SupplyItem, delta: Long) =
        runAction(if (delta >= 0) "تمت زيادة الكمية" else "تم تعديل الكمية") {
            repo.adjustSupplyQuantity(item, delta)
        }

    fun toggleSupplyArchiveStatus(item: SupplyItem) =
        runAction(if (item.isArchived) "تمت استعادة الصنف للمخزن النشط" else "تم نقل الصنف إلى الأرشيف") {
            repo.toggleSupplyArchiveStatus(item)
        }

    fun deleteSupplyItem(item: SupplyItem) =
        runAction("تم حذف الصنف من العهدة") {
            repo.deleteSupplyItem(item)
        }

    fun deleteAiCaptureArchive(archive: AiCaptureArchive) =
        runAction("تم حذف سجل الأرشيف") {
            repo.deleteAiCaptureArchive(archive)
        }

    fun commitAiCaptureDistribution(
        captureMode: String,
        title: String,
        summary: String,
        transcript: String,
        items: List<AiDetectedItem>,
        archiveOnly: Boolean,
        workspace: SupervisorWorkspace,
        onCompleted: (Int) -> Unit = {}
    ) {
        viewModelScope.launch {
            _isBusy.value = true
            val res = repo.distributeAiCaptureResults(
                captureMode = captureMode,
                title = title,
                summary = summary,
                transcript = transcript,
                items = items,
                archiveOnly = archiveOnly,
                pilgrims = workspace.pilgrims,
                existingInventory = workspace.medInventory
            )
            _isBusy.value = false
            res.onSuccess { count ->
                _statusMessage.value = if (archiveOnly) {
                    "تم حفظ السجل (${QafilahTime.toArabicDigits(count)} صنف) في الأرشيف فقط"
                } else {
                    "تم تفكيك وتوزيع ${QafilahTime.toArabicDigits(count)} صنف في أقسامها وأرشفتها بنجاح"
                }
                onCompleted(count)
            }.onFailure { e ->
                _statusMessage.value = e.localizedMessage ?: "تعذر حفظ وتوزيع نتائج التحليل الذكي."
            }
        }
    }

    companion object {
        fun provideFactory(context: Context, currentUserId: String): ViewModelProvider.Factory {
            val db = FirebaseFirestore.getInstance(
                context.applicationContext.getString(com.example.R.string.firestore_database_id)
            )
            val repo = QafilahRepository(db)
            return viewModelFactory {
                initializer {
                    QafilahViewModel(repo, currentUserId)
                }
            }
        }
    }
}
