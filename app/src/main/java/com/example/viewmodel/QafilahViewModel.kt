package com.example.viewmodel

import android.content.Context
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.data.QafilahRepository
import com.example.model.InboxInstruction
import com.example.model.InboxMed
import com.example.model.InboxMovement
import com.example.model.Medication
import com.example.model.PhoneBundle
import com.example.model.Pilgrim
import com.example.model.PilgrimFilter
import com.example.model.PilgrimLink
import com.example.model.PilgrimSort
import com.example.model.QafilahTime
import com.example.model.SupervisorWorkspace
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

    fun rotateAccessCode(pilgrim: Pilgrim) = runAction("تم توليد رمز دخول جديد وإلغاء الربط السابق") {
        repo.rotateAccessCode(pilgrim)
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
        active: Boolean
    ) = runAction(if (existing == null) "تمت إضافة الدواء" else "تم تحديث الدواء") {
        repo.saveMedication(existing, pilgrimId, name, dose, times, notes, active)
    }

    fun deleteMedication(med: Medication) = runAction("تم حذف الدواء") {
        repo.deleteMedication(med)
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
