package com.example.viewmodel

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.data.AiAssistantRepository
import com.example.model.AiChatMessage
import com.example.model.Pilgrim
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

class AssistantViewModel(
    private val aiRepo: AiAssistantRepository = AiAssistantRepository()
) : ViewModel() {

    private val _messages = MutableStateFlow(
        listOf(
            AiChatMessage(
                id = "welcome",
                isUser = false,
                text = "السلام عليكم ورحمة الله وبركاته.\nأنا مساعدك الشخصي لإدارة قافلة الحج — أطلع لحظياً على بيانات الحجاج، الجرعات الدوائية، المجموعات، وتحركات المناسك.\nاسألني عن حالات المتابعة اليوم، أو اطلب مني صياغة تعميم جاهز للحجاج."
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

    fun clearChatError() {
        _chatError.value = null
    }

    fun sendChatPrompt(workspace: SupervisorWorkspace, rawPrompt: String) {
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
                val finalReply = aiRepo.streamAssistantReply(
                    workspace = workspace,
                    history = historySnapshot,
                    userQuestion = cleanPrompt,
                    onChunk = { accumulated ->
                        _messages.value = _messages.value.map { msg ->
                            if (msg.id == assistantMsgId) {
                                msg.copy(text = accumulated, isStreaming = true)
                            } else msg
                        }
                    }
                )
                if (finalReply.isBlank()) {
                    _messages.value = _messages.value.filterNot { it.id == assistantMsgId }
                    _chatError.value = "لم يُرجع المساعد رداً، يرجى المحاولة مرة أخرى."
                } else {
                    _messages.value = _messages.value.map { msg ->
                        if (msg.id == assistantMsgId) {
                            msg.copy(text = finalReply, isStreaming = false)
                        } else msg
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

    companion object {
        val Factory: ViewModelProvider.Factory = viewModelFactory {
            initializer {
                AssistantViewModel(AiAssistantRepository())
            }
        }
    }
}
