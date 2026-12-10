package com.apollo9921.doclensai.presentation

import android.app.Activity
import android.content.Intent
import android.net.Uri
import androidx.activity.compose.ManagedActivityResultLauncher
import androidx.activity.result.ActivityResult
import androidx.activity.result.IntentSenderRequest
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.apollo9921.doclensai.domain.model.DocumentItem
import com.apollo9921.doclensai.domain.useCase.ExtractPDFUseCase
import com.apollo9921.doclensai.domain.useCase.GetDocumentsUseCase
import com.apollo9921.doclensai.domain.useCase.StartScanUseCase
import com.apollo9921.doclensai.domain.useCase.UploadDocumentUseCase
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import org.json.JSONObject
class DocLensViewModel(
    private val getDocumentsUseCase: GetDocumentsUseCase,
    private val uploadDocumentUseCase: UploadDocumentUseCase,
    private val startScanUseCase: StartScanUseCase,
    private val extractPDFUseCase: ExtractPDFUseCase
) : ViewModel() {
    private val _uiState = MutableStateFlow(DocLensUiState())
    val uiState: StateFlow<DocLensUiState> = _uiState.asStateFlow()

    data class SourceInfo(
        val title: String,
        val merchant: String?,
        val purchaseDate: String?,
        val score: Double,
    )

    data class ChatMessage(
        val id: Long,
        val isUser: Boolean,
        val text: String,
        val sources: List<SourceInfo> = emptyList(),
    )

    data class DocLensUiState(
        val isUploading: Boolean = false,
        val uploadStatus: String? = null,
        val isStreaming: Boolean = false,
        val messages: List<ChatMessage> = emptyList(),
        val documents: List<DocumentItem> = emptyList(),
        val selectedCategory: String? = null,
        val isLoadingDocuments: Boolean = false,
        val errorMessage: String? = null,
    )

    init {
        loadDocuments()
    }

    fun selectCategory(category: String?) {
        val nextCategory = if (_uiState.value.selectedCategory == category) null else category
        _uiState.update { it.copy(selectedCategory = nextCategory) }
        loadDocuments(nextCategory)
    }

    fun loadDocuments(category: String? = _uiState.value.selectedCategory) {
        viewModelScope.launch {
            _uiState.update { it.copy(isLoadingDocuments = true) }
            getDocumentsUseCase.invoke(category).fold(
                onSuccess = { docs ->
                    _uiState.update {
                        it.copy(
                            isLoadingDocuments = false,
                            documents = docs,
                            errorMessage = null,
                        )
                    }
                },
                onFailure = { err ->
                    _uiState.update {
                        it.copy(
                            isLoadingDocuments = false,
                            errorMessage = err.message ?: "Falha ao carregar documentos",
                        )
                    }
                },
            )
        }
    }

    fun uploadScannedDocument(uri: Uri) {
        viewModelScope.launch {
            _uiState.update {
                it.copy(
                    isUploading = true,
                    uploadStatus = "A enviar e extrair...",
                    errorMessage = null
                )
            }

            val result = uploadDocumentUseCase.invoke(uri)
            result.fold(
                onSuccess = { json ->
                    val title = runCatching {
                        JSONObject(json).optJSONObject("metadata")?.optString("title")
                    }.getOrNull().orEmpty().ifBlank { "Documento" }

                    _uiState.update {
                        it.copy(
                            isUploading = false,
                            uploadStatus = "Guardado e indexado: $title",
                        )
                    }
                },
                onFailure = { err ->
                    _uiState.update {
                        it.copy(
                            isUploading = false,
                            uploadStatus = null,
                            errorMessage = err.message ?: "Falha no upload",
                        )
                    }
                },
            )
        }
    }

    fun startScanDocument(activity: Activity, scanLauncher: ManagedActivityResultLauncher<IntentSenderRequest, ActivityResult>) {
        viewModelScope.launch {
            startScanUseCase.invoke(activity, scanLauncher)
        }
    }

    fun extractPdfUri(data: Intent?) {
        if (data == null) return

        viewModelScope.launch {
            val uri = extractPDFUseCase.invoke(data)
            if (uri != Uri.EMPTY) {
                uploadScannedDocument(uri)
            } else {
                _uiState.update { it.copy(errorMessage = "Não foi possível extrair o PDF") }
            }
        }
    }

    /*fun sendQuestion(question: String, category: String? = null) {
        val trimmed = question.trim()
        if (trimmed.isEmpty() || _uiState.value.isStreaming) return

        val userMsgId = nextId++
        val assistantMsgId = nextId++

        _uiState.update { state ->
            state.copy(
                isStreaming = true,
                errorMessage = null,
                messages = state.messages +
                        ChatMessage(id = userMsgId, isUser = true, text = trimmed) +
                        ChatMessage(id = assistantMsgId, isUser = false, text = ""),
            )
        }

        viewModelScope.launch {
            sseClient.streamChat(question = trimmed, category = category).collect { event ->
                when (event) {
                    is ChatStreamEvent.Token -> {
                        _uiState.update { state ->
                            state.copy(
                                messages = state.messages.map { msg ->
                                    if (msg.id == assistantMsgId) {
                                        msg.copy(text = msg.text + event.text)
                                    } else {
                                        msg
                                    }
                                },
                            )
                        }
                    }

                    is ChatStreamEvent.Sources -> {
                        val parsed = parseSources(event.rawJson)
                        _uiState.update { state ->
                            state.copy(
                                messages = state.messages.map { msg ->
                                    if (msg.id == assistantMsgId) msg.copy(sources = parsed) else msg
                                },
                            )
                        }
                    }

                    is ChatStreamEvent.Done -> {
                        _uiState.update { it.copy(isStreaming = false) }
                    }

                    is ChatStreamEvent.Error -> {
                        _uiState.update {
                            it.copy(
                                isStreaming = false,
                                errorMessage = event.message,
                            )
                        }
                    }
                }
            }
            _uiState.update { it.copy(isStreaming = false) }
        }
    }

    private fun parseSources(rawJson: String): List<SourceInfo> {
        return runCatching {
            val arr: JSONArray = JSONObject(rawJson).optJSONArray("sources") ?: return emptyList()
            buildList {
                for (i in 0 until arr.length()) {
                    val obj = arr.optJSONObject(i) ?: continue
                    add(
                        SourceInfo(
                            title = obj.optString("title", "Documento"),
                            merchant = obj.optString("merchant")
                                .takeIf { it.isNotBlank() && it != "null" },
                            purchaseDate = obj.optString("purchase_date")
                                .takeIf { it.isNotBlank() && it != "null" },
                            score = obj.optDouble("score", 0.0),
                        ),
                    )
                }
            }
        }.getOrDefault(emptyList())
    }*/
}