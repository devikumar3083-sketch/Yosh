package com.example.ui

import android.app.Application
import android.net.Uri
import android.util.Log
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.ai.ComicAiService
import com.example.data.ComicRepository
import com.example.model.ComicIssue
import com.example.model.ComicPanel
import com.example.model.ComicStyle
import com.example.model.ComicTone
import com.example.model.SourceAttachment
import com.example.util.ComicExporter
import com.example.util.SourceFileReader
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

private const val TAG = "ComicStudioVM"

sealed interface StudioGenerationState {
    data object Idle : StudioGenerationState
    data object WritingScript : StudioGenerationState
    data class Error(val message: String) : StudioGenerationState
}

data class StudioUiState(
    val attachment: SourceAttachment? = null,
    val isReadingFile: Boolean = false,
    val fileError: String? = null,
    val selectedStyle: ComicStyle = ComicStyle.CLASSIC_INK,
    val selectedTone: ComicTone = ComicTone.BALANCED,
    val panelCount: Int = 4,
    val creativeDirection: String = "",
    val generationState: StudioGenerationState = StudioGenerationState.Idle
)

data class ReaderActivityState(
    val generatingPanelIds: Set<Long> = emptySet(),
    val isBatchInking: Boolean = false,
    val batchStatusText: String? = null,
    val isExporting: Boolean = false
)

sealed interface UiEvent {
    data class OpenComic(val comicId: Long) : UiEvent
    data class ShowMessage(val message: String) : UiEvent
}

class ComicStudioViewModel(application: Application) : AndroidViewModel(application) {
    private val repository = ComicRepository(application)
    private val aiService = ComicAiService()

    private val _studioState = MutableStateFlow(StudioUiState())
    val studioState: StateFlow<StudioUiState> = _studioState.asStateFlow()

    private val _readerActivity = MutableStateFlow(ReaderActivityState())
    val readerActivity: StateFlow<ReaderActivityState> = _readerActivity.asStateFlow()

    private val _events = MutableSharedFlow<UiEvent>()
    val events: SharedFlow<UiEvent> = _events.asSharedFlow()

    val comics: StateFlow<List<ComicIssue>> = repository.observeAllComics()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    private val _searchQuery = MutableStateFlow("")
    val searchQuery: StateFlow<String> = _searchQuery.asStateFlow()

    private val _styleFilter = MutableStateFlow<ComicStyle?>(null)
    val styleFilter: StateFlow<ComicStyle?> = _styleFilter.asStateFlow()

    private var batchInkJob: Job? = null

    fun observeComic(comicId: Long) = repository.observeComic(comicId)

    fun onFilePicked(uri: Uri) {
        viewModelScope.launch {
            _studioState.update { it.copy(isReadingFile = true, fileError = null) }
            SourceFileReader.readUri(getApplication(), uri)
                .onSuccess { attachment ->
                    _studioState.update {
                        it.copy(
                            attachment = attachment,
                            isReadingFile = false,
                            fileError = null,
                            generationState = StudioGenerationState.Idle
                        )
                    }
                }
                .onFailure { error ->
                    Log.e(TAG, "Failed to read selected file", error)
                    _studioState.update {
                        it.copy(
                            isReadingFile = false,
                            fileError = error.localizedMessage ?: "Unable to read the selected file."
                        )
                    }
                }
        }
    }

    fun onNotesSubmitted(text: String) {
        if (text.isBlank()) {
            _studioState.update { it.copy(fileError = "Please enter some notes or story text first.") }
            return
        }
        val attachment = SourceFileReader.fromPastedText(text)
        _studioState.update {
            it.copy(
                attachment = attachment,
                fileError = null,
                generationState = StudioGenerationState.Idle
            )
        }
    }

    fun clearAttachment() {
        _studioState.update {
            it.copy(attachment = null, fileError = null, generationState = StudioGenerationState.Idle)
        }
    }

    fun selectStyle(style: ComicStyle) {
        _studioState.update { it.copy(selectedStyle = style) }
    }

    fun selectTone(tone: ComicTone) {
        _studioState.update { it.copy(selectedTone = tone) }
    }

    fun selectPanelCount(count: Int) {
        _studioState.update { it.copy(panelCount = count) }
    }

    fun updateCreativeDirection(text: String) {
        _studioState.update { it.copy(creativeDirection = text) }
    }

    fun dismissStudioError() {
        _studioState.update { it.copy(generationState = StudioGenerationState.Idle) }
    }

    fun createComic() {
        val state = _studioState.value
        val attachment = state.attachment
        if (attachment == null) {
            _studioState.update { it.copy(fileError = "Please upload a file, pick a photo, or paste text first.") }
            return
        }
        if (state.generationState is StudioGenerationState.WritingScript) return

        viewModelScope.launch {
            _studioState.update { it.copy(generationState = StudioGenerationState.WritingScript, fileError = null) }
            try {
                val draftIssue = aiService.generateComicScript(
                    attachment = attachment,
                    style = state.selectedStyle,
                    tone = state.selectedTone,
                    panelCount = state.panelCount,
                    creativeDirection = state.creativeDirection.trim()
                )
                val savedId = repository.saveNewComic(draftIssue)
                _studioState.update { it.copy(generationState = StudioGenerationState.Idle) }
                _events.emit(UiEvent.OpenComic(savedId))
                // Immediately begin illustrating the newly created comic panels in the background.
                inkRemainingPanels(savedId)
            } catch (e: TimeoutCancellationException) {
                Log.e(TAG, "Comic script generation timed out", e)
                _studioState.update {
                    it.copy(
                        generationState = StudioGenerationState.Error(
                            "Script generation timed out. Please try again with a shorter file or fewer panels."
                        )
                    )
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Comic script generation failed", e)
                _studioState.update {
                    it.copy(
                        generationState = StudioGenerationState.Error(
                            e.localizedMessage ?: "Could not create comic script. Please try again."
                        )
                    )
                }
            }
        }
    }

    fun inkRemainingPanels(comicId: Long) {
        if (batchInkJob?.isActive == true) return
        batchInkJob = viewModelScope.launch {
            val issue = repository.getComic(comicId) ?: return@launch
            val pending = issue.panels.filter { it.imagePath.isNullOrBlank() }
            if (pending.isEmpty()) return@launch

            _readerActivity.update {
                it.copy(
                    isBatchInking = true,
                    batchStatusText = "Inking 1 of ${pending.size} panels (may take 30–60s each)…"
                )
            }
            var successCount = 0
            try {
                pending.forEachIndexed { idx, panel ->
                    _readerActivity.update {
                        it.copy(
                            generatingPanelIds = it.generatingPanelIds + panel.id,
                            batchStatusText = "Inking panel ${panel.panelNumber} (${idx + 1}/${pending.size})…"
                        )
                    }
                    val ok = generateSinglePanelInternal(issue, panel)
                    if (ok) successCount++
                    _readerActivity.update {
                        it.copy(generatingPanelIds = it.generatingPanelIds - panel.id)
                    }
                }
                if (successCount > 0) {
                    _events.emit(UiEvent.ShowMessage("Inked $successCount of ${pending.size} panels."))
                }
            } finally {
                _readerActivity.update {
                    it.copy(isBatchInking = false, batchStatusText = null)
                }
            }
        }
    }

    fun regeneratePanelArt(comicId: Long, panel: ComicPanel) {
        if (panel.id in _readerActivity.value.generatingPanelIds) return
        viewModelScope.launch {
            val issue = repository.getComic(comicId) ?: return@launch
            _readerActivity.update { it.copy(generatingPanelIds = it.generatingPanelIds + panel.id) }
            try {
                val ok = generateSinglePanelInternal(issue, panel)
                if (ok) {
                    _events.emit(UiEvent.ShowMessage("Panel ${panel.panelNumber} artwork updated."))
                }
            } finally {
                _readerActivity.update { it.copy(generatingPanelIds = it.generatingPanelIds - panel.id) }
            }
        }
    }

    private suspend fun generateSinglePanelInternal(issue: ComicIssue, panel: ComicPanel): Boolean {
        return try {
            val bitmap = aiService.generatePanelArt(issue, panel)
            repository.savePanelBitmap(issue.id, panel.id, panel.panelNumber, bitmap)
            true
        } catch (e: TimeoutCancellationException) {
            Log.e(TAG, "Panel ${panel.panelNumber} artwork timed out", e)
            repository.setPanelArtError(panel.id, "Artwork generation timed out after 60 seconds.")
            false
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(TAG, "Panel ${panel.panelNumber} artwork failed", e)
            repository.setPanelArtError(
                panel.id,
                e.localizedMessage ?: "Artwork generation failed."
            )
            false
        }
    }

    fun savePanelEdits(panel: ComicPanel, regenerateAfter: Boolean) {
        viewModelScope.launch {
            repository.updatePanelText(panel)
            _events.emit(UiEvent.ShowMessage("Panel ${panel.panelNumber} saved."))
            if (regenerateAfter) {
                regeneratePanelArt(panel.comicId, panel)
            }
        }
    }

    fun shareComicPage(issue: ComicIssue) {
        if (_readerActivity.value.isExporting) return
        viewModelScope.launch {
            _readerActivity.update { it.copy(isExporting = true) }
            ComicExporter.exportComicPageAndShare(getApplication(), issue)
                .onFailure { err ->
                    Log.e(TAG, "Comic export failed", err)
                    _events.emit(UiEvent.ShowMessage(err.localizedMessage ?: "Could not export comic page."))
                }
            _readerActivity.update { it.copy(isExporting = false) }
        }
    }

    fun shareComicScript(issue: ComicIssue) {
        runCatching {
            ComicExporter.shareScriptAsText(getApplication(), issue)
        }.onFailure { err ->
            Log.e(TAG, "Script share failed", err)
            viewModelScope.launch {
                _events.emit(UiEvent.ShowMessage("Could not open share menu."))
            }
        }
    }

    fun updateSearchQuery(query: String) {
        _searchQuery.value = query
    }

    fun selectStyleFilter(style: ComicStyle?) {
        _styleFilter.value = style
    }

    fun deleteComic(comicId: Long) {
        viewModelScope.launch {
            repository.deleteComic(comicId)
            _events.emit(UiEvent.ShowMessage("Issue deleted."))
        }
    }
}
