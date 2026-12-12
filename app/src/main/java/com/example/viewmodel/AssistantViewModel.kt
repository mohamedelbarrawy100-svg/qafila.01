package com.example.viewmodel

import android.graphics.Bitmap
import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.data.AiAssistantRepository
import com.example.model.ActionExecutionStatus
import com.example.model.AiCaptureAnalysisResult
import com.example.model.AiChatMessage
import com.example.model.AiCommandType
import com.example.model.Group
import com.example.model.HealthStatus
import com.example.model.PendingAiAction
import com.example.model.Pilgrim
import com.example.model.PilgrimFilter
import com.example.model.PilgrimSort
import com.example.model.QafilahCopy
import com.example.model.QafilahTime
import com.example.model.ReportType
import com.example.model.SupervisorWorkspace
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import java.util.UUID

private const val TAG = "AssistantViewModel"

sealed interface AiTaskState {
    data object Idle : AiTaskState
    data object Loading : AiTaskState
    data class Success(val text: String) : AiTaskState
    data class Error(val message: String) : AiTaskState
}

sealed interface AiCaptureUiState {
    data object Idle : AiCaptureUiState
    data class Analyzing(val captureMode: String) : AiCaptureUiState
    data class Ready(val result: AiCaptureAnalysisResult) : AiCaptureUiState
    data class Error(val message: String) : AiCaptureUiState
}

sealed interface VoiceCommandOverlayState {
    data object Idle : VoiceCommandOverlayState
    data class Processing(val spokenText: String, val partialReply: String = "") : VoiceCommandOverlayState
    data class NeedsConfirmation(
        val messageId: String,
        val spokenText: String,
        val action: PendingAiAction,
        val replyText: String,
        val matchedPilgrim: Pilgrim? = null,
        val matchedGroupName: String = ""
    ) : VoiceCommandOverlayState
    data class Error(val message: String) : VoiceCommandOverlayState
}

data class AiCommandCallbacks(
    val mainVm: QafilahViewModel,
    val onNavigate: (String) -> Unit,
    val onApplyPilgrimSearch: (query: String?, filter: PilgrimFilter?, sort: PilgrimSort?) -> Unit,
    val onOpenReport: (
        type: ReportType,
        pilgrimId: String?,
        groupId: String?,
        filteredIds: List<String>?,
        filterSummary: String?
    ) -> Unit
)

class AssistantViewModel(
    private val aiRepo: AiAssistantRepository = AiAssistantRepository()
) : ViewModel() {

    private val _messages = MutableStateFlow(
        listOf(
            AiChatMessage(
                id = "welcome",
                isUser = false,
                text = "السلام عليكم ورحمة الله وبركاته.\nأنا مساعدك التنفيذي لإدارة قافلة الحج — أنفّذ أوامر التصفح والتقارير فوراً، وأتيح لك تعديل بيانات الحجاج وتحديث حالاتهم بالأوامر الصوتية بسرعة.\nاكتب أو اضغط الميكروفون للتحدث بصوتك مباشرة."
            )
        )
    )
    val messages: StateFlow<List<AiChatMessage>> = _messages.asStateFlow()

    private val _isStreaming = MutableStateFlow(false)
    val isStreaming: StateFlow<Boolean> = _isStreaming.asStateFlow()

    private val _chatError = MutableStateFlow<String?>(null)
    val chatError: StateFlow<String?> = _chatError.asStateFlow()

    private val _draftState = MutableStateFlow<AiTaskState>(AiTaskState.Idle)
    val draftState: StateFlow<AiTaskState> = _draftState.asStateFlow()

    private val _pilgrimBriefStates = MutableStateFlow<Map<String, AiTaskState>>(emptyMap())
    val pilgrimBriefStates: StateFlow<Map<String, AiTaskState>> = _pilgrimBriefStates.asStateFlow()

    private val _aiCaptureState = MutableStateFlow<AiCaptureUiState>(AiCaptureUiState.Idle)
    val aiCaptureState: StateFlow<AiCaptureUiState> = _aiCaptureState.asStateFlow()

    private val _voiceOverlayState = MutableStateFlow<VoiceCommandOverlayState>(VoiceCommandOverlayState.Idle)
    val voiceOverlayState: StateFlow<VoiceCommandOverlayState> = _voiceOverlayState.asStateFlow()

    fun clearChatError() {
        _chatError.value = null
    }

    fun dismissVoiceOverlay() {
        _voiceOverlayState.value = VoiceCommandOverlayState.Idle
    }

    fun sendChatPrompt(
        workspace: SupervisorWorkspace,
        rawPrompt: String,
        callbacks: AiCommandCallbacks? = null
    ) {
        val cleanPrompt = rawPrompt.trim()
        if (cleanPrompt.isBlank() || _isStreaming.value) return

        val historySnapshot = _messages.value.filter { it.id != "welcome" }
        val userMsg = AiChatMessage(
            id = UUID.randomUUID().toString(),
            isUser = true,
            text = cleanPrompt
        )
        val assistantMsgId = UUID.randomUUID().toString()
        val placeholderMsg = AiChatMessage(
            id = assistantMsgId,
            isUser = false,
            text = "",
            isStreaming = true
        )

        _chatError.value = null
        _isStreaming.value = true
        _messages.value = _messages.value + userMsg + placeholderMsg

        viewModelScope.launch {
            try {
                val structured = aiRepo.streamAssistantReply(
                    workspace = workspace,
                    history = historySnapshot,
                    userQuestion = cleanPrompt,
                    onPartialReplyText = { partialText ->
                        _messages.value = _messages.value.map { msg ->
                            if (msg.id == assistantMsgId) {
                                msg.copy(text = partialText, isStreaming = true)
                            } else msg
                        }
                    }
                )
                if (structured.replyText.isBlank() && structured.pendingAction == null) {
                    _messages.value = _messages.value.filterNot { it.id == assistantMsgId }
                    _chatError.value = "لم يُرجع المساعد رداً، يرجى المحاولة مرة أخرى."
                } else {
                    val action = structured.pendingAction
                    _messages.value = _messages.value.map { msg ->
                        if (msg.id == assistantMsgId) {
                            msg.copy(
                                text = structured.replyText,
                                isStreaming = false,
                                pendingAction = action
                            )
                        } else msg
                    }
                    if (action != null && action.isReadOnlyImmediate && callbacks != null) {
                        val executed = executeActionInternal(
                            action = action,
                            workspace = workspace,
                            fallbackText = structured.replyText,
                            callbacks = callbacks
                        )
                        if (executed) {
                            updateActionStatus(assistantMsgId, ActionExecutionStatus.EXECUTED)
                        }
                    }
                }
            } catch (e: TimeoutCancellationException) {
                Log.e(TAG, "Chat timed out", e)
                _messages.value = _messages.value.filterNot { it.id == assistantMsgId && it.text.isBlank() }
                    .map { if (it.id == assistantMsgId) it.copy(isStreaming = false) else it }
                _chatError.value = "انتهت مهلة الاتصال بالمساعد الذكي. يرجى المحاولة مرة أخرى."
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Chat generation failed", e)
                _messages.value = _messages.value.filterNot { it.id == assistantMsgId && it.text.isBlank() }
                    .map { if (it.id == assistantMsgId) it.copy(isStreaming = false) else it }
                _chatError.value = e.localizedMessage ?: "تعذر الحصول على رد من المساعد الذكي."
            } finally {
                _isStreaming.value = false
            }
        }
    }

    fun runVoiceCommand(
        workspace: SupervisorWorkspace,
        rawSpokenCommand: String,
        autoExecuteEdits: Boolean,
        callbacks: AiCommandCallbacks
    ) {
        val cleanCommand = rawSpokenCommand.trim()
        if (cleanCommand.isBlank() || _isStreaming.value) return

        val userMsg = AiChatMessage(
            id = UUID.randomUUID().toString(),
            isUser = true,
            text = cleanCommand
        )
        val assistantMsgId = UUID.randomUUID().toString()
        val placeholderMsg = AiChatMessage(
            id = assistantMsgId,
            isUser = false,
            text = "",
            isStreaming = true
        )

        _chatError.value = null
        _isStreaming.value = true
        _voiceOverlayState.value = VoiceCommandOverlayState.Processing(spokenText = cleanCommand)
        _messages.value = _messages.value + userMsg + placeholderMsg

        viewModelScope.launch {
            try {
                val structured = aiRepo.streamVoiceCommandReply(
                    workspace = workspace,
                    spokenCommand = cleanCommand,
                    onPartialReplyText = { partialText ->
                        _voiceOverlayState.value = VoiceCommandOverlayState.Processing(
                            spokenText = cleanCommand,
                            partialReply = partialText
                        )
                        _messages.value = _messages.value.map { msg ->
                            if (msg.id == assistantMsgId) {
                                msg.copy(text = partialText, isStreaming = true)
                            } else msg
                        }
                    }
                )

                if (structured.replyText.isBlank() && structured.pendingAction == null) {
                    _messages.value = _messages.value.filterNot { it.id == assistantMsgId }
                    _voiceOverlayState.value = VoiceCommandOverlayState.Error("لم يُرجع المساعد أمراً واضحاً، حاول مجدداً.")
                    return@launch
                }

                val action = structured.pendingAction
                _messages.value = _messages.value.map { msg ->
                    if (msg.id == assistantMsgId) {
                        msg.copy(
                            text = structured.replyText,
                            isStreaming = false,
                            pendingAction = action
                        )
                    } else msg
                }

                when {
                    action == null || action.commandType == AiCommandType.NONE -> {
                        _voiceOverlayState.value = VoiceCommandOverlayState.Idle
                        callbacks.onNavigate("assistant")
                    }
                    action.isReadOnlyImmediate || autoExecuteEdits -> {
                        val executed = executeActionInternal(
                            action = action,
                            workspace = workspace,
                            fallbackText = structured.replyText,
                            callbacks = callbacks
                        )
                        if (executed) {
                            updateActionStatus(assistantMsgId, ActionExecutionStatus.EXECUTED)
                            _voiceOverlayState.value = VoiceCommandOverlayState.Idle
                        } else {
                            // e.g., pilgrim name wasn't matched cleanly — let user inspect in overlay or chat
                            _voiceOverlayState.value = VoiceCommandOverlayState.NeedsConfirmation(
                                messageId = assistantMsgId,
                                spokenText = cleanCommand,
                                action = action,
                                replyText = structured.replyText,
                                matchedPilgrim = findBestPilgrim(workspace, action.pilgrimId, action.pilgrimName),
                                matchedGroupName = findBestGroup(workspace, action.groupId, action.groupName)?.name.orEmpty()
                            )
                        }
                    }
                    else -> {
                        _voiceOverlayState.value = VoiceCommandOverlayState.NeedsConfirmation(
                            messageId = assistantMsgId,
                            spokenText = cleanCommand,
                            action = action,
                            replyText = structured.replyText,
                            matchedPilgrim = findBestPilgrim(workspace, action.pilgrimId, action.pilgrimName),
                            matchedGroupName = findBestGroup(workspace, action.groupId, action.groupName)?.name.orEmpty()
                        )
                    }
                }
            } catch (e: TimeoutCancellationException) {
                Log.e(TAG, "Voice command timed out", e)
                _messages.value = _messages.value.filterNot { it.id == assistantMsgId && it.text.isBlank() }
                    .map { if (it.id == assistantMsgId) it.copy(isStreaming = false) else it }
                _voiceOverlayState.value = VoiceCommandOverlayState.Error("انتهت مهلة تنفيذ الأمر الصوتي، حاول مرة أخرى.")
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Voice command failed", e)
                _messages.value = _messages.value.filterNot { it.id == assistantMsgId && it.text.isBlank() }
                    .map { if (it.id == assistantMsgId) it.copy(isStreaming = false) else it }
                _voiceOverlayState.value = VoiceCommandOverlayState.Error(
                    e.localizedMessage ?: "تعذر تنفيذ الأمر الصوتي."
                )
            } finally {
                _isStreaming.value = false
            }
        }
    }

    fun confirmVoiceOverlayAction(
        workspace: SupervisorWorkspace,
        callbacks: AiCommandCallbacks
    ) {
        val state = _voiceOverlayState.value as? VoiceCommandOverlayState.NeedsConfirmation ?: return
        val executed = executeActionInternal(
            action = state.action,
            workspace = workspace,
            fallbackText = state.replyText,
            callbacks = callbacks
        )
        if (executed) {
            updateActionStatus(state.messageId, ActionExecutionStatus.EXECUTED)
            _voiceOverlayState.value = VoiceCommandOverlayState.Idle
        }
    }

    fun cancelVoiceOverlayAction() {
        val state = _voiceOverlayState.value as? VoiceCommandOverlayState.NeedsConfirmation
        if (state != null) {
            updateActionStatus(state.messageId, ActionExecutionStatus.CANCELLED)
        }
        _voiceOverlayState.value = VoiceCommandOverlayState.Idle
    }

    fun openVoiceOverlayInAssistant(callbacks: AiCommandCallbacks) {
        _voiceOverlayState.value = VoiceCommandOverlayState.Idle
        callbacks.onNavigate("assistant")
    }

    fun executePendingAction(
        messageId: String,
        workspace: SupervisorWorkspace,
        callbacks: AiCommandCallbacks
    ) {
        val msg = _messages.value.firstOrNull { it.id == messageId } ?: return
        val action = msg.pendingAction ?: return
        if (action.status != ActionExecutionStatus.PENDING) return

        val executed = executeActionInternal(
            action = action,
            workspace = workspace,
            fallbackText = msg.text,
            callbacks = callbacks
        )
        if (executed) {
            updateActionStatus(messageId, ActionExecutionStatus.EXECUTED)
        }
    }

    private fun executeActionInternal(
        action: PendingAiAction,
        workspace: SupervisorWorkspace,
        fallbackText: String,
        callbacks: AiCommandCallbacks
    ): Boolean {
        val mainVm = callbacks.mainVm
        val resolvedPilgrim = findBestPilgrim(workspace, action.pilgrimId, action.pilgrimName)
        val resolvedGroup = findBestGroup(workspace, action.groupId, action.groupName)
        val resolvedGroupName = resolvedPilgrim?.let { p ->
            workspace.groups.firstOrNull { it.id == p.groupId }?.name
        }.orEmpty()

        when (action.commandType) {
            AiCommandType.NAVIGATE -> {
                val target = action.targetScreen.trim().lowercase()
                if (target.isNotBlank()) callbacks.onNavigate(target)
                mainVm.setStatusMessage("تم الانتقال إلى القسم المطلوب")
            }

            AiCommandType.SEARCH_PILGRIMS -> {
                val parsedFilter = action.pilgrimFilter.trim().uppercase()
                    .takeIf { it.isNotBlank() }
                    ?.let { runCatching { PilgrimFilter.valueOf(it) }.getOrNull() }
                val parsedSort = action.pilgrimSort.trim().uppercase()
                    .takeIf { it.isNotBlank() }
                    ?.let { runCatching { PilgrimSort.valueOf(it) }.getOrNull() }
                val q = action.searchQuery.trim().ifBlank { action.pilgrimName.trim() }.takeIf { it.isNotBlank() }
                callbacks.onApplyPilgrimSearch(q, parsedFilter, parsedSort)
                callbacks.onNavigate("pilgrims")
                mainVm.setStatusMessage("تم تطبيق البحث والتصفية في قائمة الحجاج")
            }

            AiCommandType.ADD_PILGRIM -> {
                val name = action.pilgrimName.trim()
                if (name.isBlank()) {
                    mainVm.setStatusMessage("يرجى تحديد اسم الحاج لإضافته.")
                    return false
                }
                mainVm.savePilgrim(
                    existing = null,
                    existingCount = workspace.pilgrims.size,
                    fullName = name,
                    gender = if (action.gender == "female") "female" else "male",
                    age = action.age.coerceIn(1L, 115L),
                    phone = action.phone,
                    passportNo = "",
                    visaNo = "",
                    qrPayload = "",
                    address = "",
                    country = "مصر",
                    hotelName = action.hotelName.trim().ifBlank { workspace.campaign.hotelName },
                    roomNo = action.roomNo,
                    bedNo = action.bedNo,
                    egyptContactName = action.egyptContactName,
                    egyptContactPhone = action.egyptContactPhone,
                    healthStatus = HealthStatus.fromWire(action.healthStatus).wireValue,
                    conditions = action.conditions,
                    habits = action.habits,
                    commitments = action.commitments,
                    groupId = resolvedGroup?.id.orEmpty(),
                    notes = action.notes.ifBlank { "أُضيف بأمر المساعد الشخصي" }
                ) { newId ->
                    callbacks.onNavigate("pilgrim:$newId")
                }
            }

            AiCommandType.UPDATE_PILGRIM -> {
                val p = resolvedPilgrim
                if (p == null) {
                    mainVm.setStatusMessage("تعذر مطابقة الحاج المطلوب تعديله، تأكد من الاسم.")
                    return false
                }
                val updatedName = action.newFullName.trim().ifBlank { p.fullName }
                val updatedGender = if (action.hasGenderUpdate) {
                    if (action.gender == "female") "female" else "male"
                } else p.gender
                val updatedAge = if (action.hasAgeUpdate) {
                    action.age.coerceIn(1L, 115L)
                } else p.age
                val updatedPhone = action.phone.trim().ifBlank { p.phone }
                val updatedHotel = action.hotelName.trim().ifBlank { p.hotelName }
                val updatedRoom = action.roomNo.trim().ifBlank { p.roomNo }
                val updatedBed = action.bedNo.trim().ifBlank { p.bedNo }
                val updatedEgyptName = action.egyptContactName.trim().ifBlank { p.egyptContactName }
                val updatedEgyptPhone = action.egyptContactPhone.trim().ifBlank { p.egyptContactPhone }
                val updatedHealth = if (action.hasHealthUpdate) {
                    HealthStatus.fromWire(action.healthStatus).wireValue
                } else p.healthStatus
                val updatedConditions = action.conditions.trim().ifBlank { p.conditions }
                val updatedHabits = action.habits.trim().ifBlank { p.habits }
                val updatedCommitments = action.commitments.trim().ifBlank { p.commitments }
                val updatedNotes = action.notes.trim().ifBlank { p.notes }
                val updatedGroupId = resolvedGroup?.id ?: p.groupId

                mainVm.savePilgrim(
                    existing = p,
                    existingCount = workspace.pilgrims.size,
                    fullName = updatedName,
                    gender = updatedGender,
                    age = updatedAge,
                    phone = updatedPhone,
                    passportNo = p.passportNo,
                    visaNo = p.visaNo,
                    qrPayload = p.qrPayload,
                    address = p.address,
                    country = p.country,
                    hotelName = updatedHotel,
                    roomNo = updatedRoom,
                    bedNo = updatedBed,
                    egyptContactName = updatedEgyptName,
                    egyptContactPhone = updatedEgyptPhone,
                    healthStatus = updatedHealth,
                    conditions = updatedConditions,
                    habits = updatedHabits,
                    commitments = updatedCommitments,
                    groupId = updatedGroupId,
                    notes = updatedNotes
                ) {
                    if (action.hasDelayUpdate) {
                        val nextGroupName = workspace.groups.firstOrNull { it.id == updatedGroupId }?.name.orEmpty()
                        mainVm.updatePilgrimDelayStatus(
                            pilgrim = p.copy(fullName = updatedName, groupId = updatedGroupId),
                            delayed = action.delayFlagged,
                            groupName = nextGroupName,
                            note = action.instructionBody.trim().ifBlank { action.summaryArabic }
                        )
                    }
                    mainVm.setStatusMessage("تم تحديث بيانات «$updatedName» بنجاح")
                }
            }

            AiCommandType.UPDATE_HEALTH -> {
                val p = resolvedPilgrim
                if (p == null) {
                    mainVm.setStatusMessage("تعذر مطابقة الحاج، تأكد من الاسم.")
                    return false
                }
                val nextStatus = HealthStatus.fromWire(action.healthStatus).wireValue
                mainVm.updatePilgrimHealthStatus(p, nextStatus, resolvedGroupName)
            }

            AiCommandType.EMERGENCY_HEALTH -> {
                val p = resolvedPilgrim
                if (p == null) {
                    mainVm.setStatusMessage("تعذر مطابقة الحاج، تأكد من الاسم.")
                    return false
                }
                val reason = action.instructionBody.trim().ifBlank { action.summaryArabic }
                mainVm.triggerHealthEmergency(p, reason, resolvedGroupName)
            }

            AiCommandType.FLAG_DELAY -> {
                val p = resolvedPilgrim
                if (p == null) {
                    mainVm.setStatusMessage("تعذر مطابقة الحاج، تأكد من الاسم.")
                    return false
                }
                val note = action.instructionBody.trim().ifBlank { action.summaryArabic }
                mainVm.updatePilgrimDelayStatus(p, action.delayFlagged, resolvedGroupName, note)
            }

            AiCommandType.ASSIGN_GROUP -> {
                val p = resolvedPilgrim
                val g = resolvedGroup
                if (p == null || g == null) {
                    mainVm.setStatusMessage("تعذر مطابقة الحاج أو المجموعة، تأكد من الاسم.")
                    return false
                }
                mainVm.assignPilgrimGroup(p.id, g.id)
            }

            AiCommandType.ADD_GROUP -> {
                val name = action.groupName.trim()
                if (name.isBlank()) {
                    mainVm.setStatusMessage("يرجى تحديد اسم المجموعة المراد إنشاؤها.")
                    return false
                }
                mainVm.addGroup(
                    name = name,
                    meetingPoint = action.groupMeetingPoint.trim().ifBlank { "لوبي الفندق" },
                    currentCount = workspace.groups.size
                )
            }

            AiCommandType.CONFIRM_DOSE -> {
                val slots = QafilahCopy.buildDoseSlots(workspace)
                val matchedSlot = slots.firstOrNull { s ->
                    (action.pilgrimId.isNotBlank() && s.pilgrimId == action.pilgrimId &&
                        (action.medicationId.isBlank() || s.medicationId == action.medicationId)) ||
                        (action.pilgrimName.isNotBlank() &&
                            normalizeArabic(s.pilgrimName).contains(normalizeArabic(action.pilgrimName)) &&
                            (action.medName.isBlank() || normalizeArabic(s.medName).contains(normalizeArabic(action.medName))))
                }
                if (matchedSlot == null) {
                    mainVm.setStatusMessage("لم يتم العثور على الجرعة المطلوبة في جدول اليوم.")
                    return false
                }
                val p = workspace.pilgrims.firstOrNull { it.id == matchedSlot.pilgrimId }
                mainVm.confirmDose(
                    supervisorUid = mainVm.currentUserId,
                    pilgrimId = matchedSlot.pilgrimId,
                    linkedUserId = p?.linkedUserId.orEmpty(),
                    medicationId = matchedSlot.medicationId,
                    timeLabel = action.timeLabel.ifBlank { matchedSlot.timeLabel },
                    confirmedBy = "supervisor"
                )
            }

            AiCommandType.SEND_INSTRUCTION -> {
                val body = action.instructionBody.trim().ifBlank { fallbackText.take(400) }
                val targetType = when {
                    resolvedPilgrim != null -> "pilgrim"
                    resolvedGroup != null -> "group"
                    else -> "all"
                }
                val targetId = when (targetType) {
                    "pilgrim" -> resolvedPilgrim?.id.orEmpty()
                    "group" -> resolvedGroup?.id.orEmpty()
                    else -> ""
                }
                mainVm.sendInstruction(body, targetType, targetId, action.urgent)
            }

            AiCommandType.ADD_MOVEMENT -> {
                val title = action.movementTitle.trim().ifBlank { action.summaryArabic }
                val day = action.movementDay.trim().takeIf { it.length == 10 } ?: QafilahTime.todayRiyadh()
                val time = QafilahTime.normalizeTimeLabel(action.timeLabel) ?: "09:00"
                val place = action.movementPlace.trim().ifBlank { workspace.campaign.hotelName.ifBlank { "لوبي الفندق" } }
                mainVm.addMovement(
                    title = title,
                    kind = action.movementKind.ifBlank { "gathering" },
                    day = day,
                    timeLabel = time,
                    place = place,
                    groupId = resolvedGroup?.id.orEmpty(),
                    notes = ""
                )
            }

            AiCommandType.GENERATE_PLAN -> {
                val arafah = action.arafahDate.trim().takeIf { it.length == 10 }
                    ?: workspace.campaign.arafahDate.takeIf { it.length == 10 }
                    ?: QafilahTime.addDays(QafilahTime.todayRiyadh(), 7)
                mainVm.generateTamattuPlan(arafah, workspace.campaign.hotelName)
            }

            AiCommandType.TOGGLE_RITUAL -> {
                val key = action.ritualKey.trim().ifBlank {
                    QafilahCopy.HAJJ_RITUALS_GUIDE.firstOrNull {
                        it.title.contains(action.summaryArabic) || action.summaryArabic.contains(it.title)
                    }?.key.orEmpty()
                }
                if (key.isBlank()) {
                    mainVm.setStatusMessage("لم يتم تحديد المنسك بدقة.")
                    return false
                }
                val existingNote = workspace.ritualSteps.firstOrNull { it.stepKey == key }?.notes.orEmpty()
                mainVm.saveRitualStep(key, action.ritualCompleted, existingNote)
            }

            AiCommandType.ROTATE_CODE -> {
                val p = resolvedPilgrim
                if (p == null) {
                    mainVm.setStatusMessage("تعذر مطابقة الحاج لتجديد الرمز.")
                    return false
                }
                mainVm.rotateAccessCode(p)
            }

            AiCommandType.CREATE_REPORT -> {
                val filterEnum = action.pilgrimFilter.trim().uppercase()
                    .takeIf { it.isNotBlank() && it != "ALL" }
                    ?.let { runCatching { PilgrimFilter.valueOf(it) }.getOrNull() }
                var filteredIds: List<String>? = null
                var filterSummary: String? = null
                if (action.reportType == ReportType.PILGRIMS_LIST && filterEnum != null) {
                    val subset = workspace.pilgrims.filter { p ->
                        when (filterEnum) {
                            PilgrimFilter.DELAYED -> p.delayStatus == "delayed"
                            PilgrimFilter.CARE -> p.healthStatus == "needs_care" || p.healthStatus == "chronic"
                            PilgrimFilter.OVER60 -> p.age >= 60L
                            PilgrimFilter.MALE -> p.gender == "male"
                            PilgrimFilter.FEMALE -> p.gender == "female"
                            PilgrimFilter.UNASSIGNED -> p.groupId.isBlank()
                            PilgrimFilter.ALL -> true
                        }
                    }
                    if (subset.isNotEmpty()) {
                        filteredIds = subset.map { it.id }
                        filterSummary = filterEnum.label
                    }
                }
                callbacks.onOpenReport(
                    action.reportType,
                    resolvedPilgrim?.id,
                    resolvedGroup?.id,
                    filteredIds,
                    filterSummary
                )
                mainVm.setStatusMessage("تم فتح تقرير: ${action.reportType.arabicLabel}")
            }

            AiCommandType.NONE -> return false
        }

        return true
    }

    private fun findBestPilgrim(
        workspace: SupervisorWorkspace,
        pilgrimId: String,
        pilgrimName: String
    ): Pilgrim? {
        if (pilgrimId.isNotBlank()) {
            workspace.pilgrims.firstOrNull { it.id == pilgrimId }?.let { return it }
        }
        val query = normalizeArabic(pilgrimName)
        if (query.isBlank()) return null
        val collapsedQuery = query.replace(" ", "")

        // 1. Exact normalized match
        workspace.pilgrims.firstOrNull {
            val norm = normalizeArabic(it.fullName)
            norm == query || norm.replace(" ", "") == collapsedQuery
        }?.let { return it }

        // 2. Contains normalized match
        workspace.pilgrims.firstOrNull {
            val norm = normalizeArabic(it.fullName)
            norm.contains(query) || norm.replace(" ", "").contains(collapsedQuery)
        }?.let { return it }

        // 3. Token overlap match
        val tokens = query.split(" ").filter { it.length >= 2 }
        if (tokens.isNotEmpty()) {
            workspace.pilgrims.firstOrNull { p ->
                val norm = normalizeArabic(p.fullName)
                tokens.all { token -> norm.contains(token) }
            }?.let { return it }
        }

        return null
    }

    private fun findBestGroup(
        workspace: SupervisorWorkspace,
        groupId: String,
        groupName: String
    ): Group? {
        if (groupId.isNotBlank()) {
            workspace.groups.firstOrNull { it.id == groupId }?.let { return it }
        }
        val query = normalizeArabic(groupName)
        if (query.isBlank()) return null
        return workspace.groups.firstOrNull {
            val norm = normalizeArabic(it.name)
            norm == query || norm.contains(query) || query.contains(norm)
        }
    }

    private fun normalizeArabic(raw: String): String {
        val cleaned = raw.trim()
            .replace(Regex("[\\u064B-\\u065F\\u0670]"), "") // Strip Tashkeel
            .replace('أ', 'ا')
            .replace('إ', 'ا')
            .replace('آ', 'ا')
            .replace('ى', 'ي')
            .replace('ة', 'ه')
            .replace('ؤ', 'و')
            .replace('ئ', 'ي')
            .replace(Regex("\\s+"), " ")
            .lowercase()
        val prefixes = listOf("الحاج ", "الحاجه ", "العم ", "الاستاذ ", "الشيخ ", "الدكتور ", "د ")
        var result = cleaned
        for (prefix in prefixes) {
            if (result.startsWith(prefix)) {
                result = result.removePrefix(prefix).trim()
            }
        }
        return result
    }

    fun cancelPendingAction(messageId: String) {
        updateActionStatus(messageId, ActionExecutionStatus.CANCELLED)
    }

    private fun updateActionStatus(messageId: String, newStatus: ActionExecutionStatus) {
        _messages.value = _messages.value.map { m ->
            if (m.id == messageId && m.pendingAction != null) {
                m.copy(pendingAction = m.pendingAction.copy(status = newStatus))
            } else m
        }
    }

    fun resetChat() {
        if (_isStreaming.value) return
        _chatError.value = null
        _messages.value = _messages.value.take(1)
    }

    fun draftInstruction(
        workspace: SupervisorWorkspace,
        topicPrompt: String,
        targetLabel: String,
        urgent: Boolean,
        onDraftReady: (String) -> Unit
    ) {
        if (topicPrompt.isBlank()) return
        _draftState.value = AiTaskState.Loading
        viewModelScope.launch {
            try {
                val result = aiRepo.draftInstruction(workspace, topicPrompt, targetLabel, urgent)
                if (result.isBlank()) {
                    _draftState.value = AiTaskState.Error("لم يتم توليد نص، حاول كتابة فكرة أوضح.")
                } else {
                    _draftState.value = AiTaskState.Success(result)
                    onDraftReady(result)
                }
            } catch (e: TimeoutCancellationException) {
                Log.e(TAG, "Draft timed out", e)
                _draftState.value = AiTaskState.Error("انتهت مهلة التوليد، حاول مرة أخرى.")
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Draft failed", e)
                _draftState.value = AiTaskState.Error(e.localizedMessage ?: "تعذر صياغة التعليمات.")
            }
        }
    }

    fun clearDraftState() {
        _draftState.value = AiTaskState.Idle
    }

    fun summarizePilgrim(workspace: SupervisorWorkspace, pilgrim: Pilgrim) {
        _pilgrimBriefStates.value = _pilgrimBriefStates.value + (pilgrim.id to AiTaskState.Loading)
        viewModelScope.launch {
            try {
                val summary = aiRepo.summarizePilgrimCare(workspace, pilgrim)
                val state = if (summary.isBlank()) {
                    AiTaskState.Error("تعذر توليد الملخص حالياً.")
                } else {
                    AiTaskState.Success(summary)
                }
                _pilgrimBriefStates.value = _pilgrimBriefStates.value + (pilgrim.id to state)
            } catch (e: TimeoutCancellationException) {
                Log.e(TAG, "Pilgrim brief timed out", e)
                _pilgrimBriefStates.value = _pilgrimBriefStates.value +
                    (pilgrim.id to AiTaskState.Error("انتهت مهلة التحليل، حاول مرة أخرى."))
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Pilgrim brief failed", e)
                _pilgrimBriefStates.value = _pilgrimBriefStates.value +
                    (pilgrim.id to AiTaskState.Error(e.localizedMessage ?: "تعذر تحليل حالة الحاج."))
            }
        }
    }

    fun analyzeCapturedImage(
        workspace: SupervisorWorkspace,
        bitmap: Bitmap,
        preselectedPilgrim: Pilgrim? = null,
        extraHint: String = ""
    ) {
        _aiCaptureState.value = AiCaptureUiState.Analyzing("image")
        viewModelScope.launch {
            try {
                val result = aiRepo.analyzeCapturedImage(
                    workspace = workspace,
                    bitmap = bitmap,
                    preselectedPilgrim = preselectedPilgrim,
                    extraHint = extraHint
                )
                _aiCaptureState.value = if (result.detectedItems.isEmpty()) {
                    AiCaptureUiState.Error("لم يتم التعرف على أصناف أو وحدات واضحة في الصورة، جرّب صورة أقرب وبإضاءة أفضل.")
                } else {
                    AiCaptureUiState.Ready(result)
                }
            } catch (e: TimeoutCancellationException) {
                Log.e(TAG, "Image capture analysis timed out", e)
                _aiCaptureState.value = AiCaptureUiState.Error("انتهت مهلة تحليل الصورة بالذكاء الاصطناعي. حاول مرة أخرى.")
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Image capture analysis failed", e)
                _aiCaptureState.value = AiCaptureUiState.Error(
                    e.localizedMessage ?: "تعذر تحليل الصورة بالذكاء الاصطناعي."
                )
            }
        }
    }

    fun analyzeRecordedAudio(
        workspace: SupervisorWorkspace,
        audioBytes: ByteArray,
        mimeType: String = "audio/mp4",
        preselectedPilgrim: Pilgrim? = null,
        extraHint: String = ""
    ) {
        _aiCaptureState.value = AiCaptureUiState.Analyzing("audio")
        viewModelScope.launch {
            try {
                val result = aiRepo.analyzeRecordedAudio(
                    workspace = workspace,
                    audioBytes = audioBytes,
                    mimeType = mimeType,
                    preselectedPilgrim = preselectedPilgrim,
                    extraHint = extraHint
                )
                _aiCaptureState.value = if (result.detectedItems.isEmpty() && result.transcript.isBlank()) {
                    AiCaptureUiState.Error("لم يتم التقاط حديث أو أصناف واضحة في التسجيل الصوتي.")
                } else {
                    AiCaptureUiState.Ready(result)
                }
            } catch (e: TimeoutCancellationException) {
                Log.e(TAG, "Audio capture analysis timed out", e)
                _aiCaptureState.value = AiCaptureUiState.Error("انتهت مهلة تحليل الصوت بالذكاء الاصطناعي. حاول مرة أخرى.")
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Audio capture analysis failed", e)
                _aiCaptureState.value = AiCaptureUiState.Error(
                    e.localizedMessage ?: "تعذر تحليل التسجيل الصوتي بالذكاء الاصطناعي."
                )
            }
        }
    }

    fun updateCaptureResult(transform: (AiCaptureAnalysisResult) -> AiCaptureAnalysisResult) {
        val current = _aiCaptureState.value
        if (current is AiCaptureUiState.Ready) {
            _aiCaptureState.value = AiCaptureUiState.Ready(transform(current.result))
        }
    }

    fun clearAiCaptureState() {
        _aiCaptureState.value = AiCaptureUiState.Idle
    }

    companion object {
        val Factory: ViewModelProvider.Factory = viewModelFactory {
            initializer {
                AssistantViewModel(AiAssistantRepository())
            }
        }
    }
}
