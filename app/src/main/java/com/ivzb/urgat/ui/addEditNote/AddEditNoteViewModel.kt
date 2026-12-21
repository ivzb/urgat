package com.ivzb.urgat.ui.addEditNote

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.ivzb.urgat.R
import com.ivzb.urgat.domain.note.CreateNoteUseCase
import com.ivzb.urgat.domain.note.DeleteNoteUseCase
import com.ivzb.urgat.domain.note.GetNoteUseCase
import com.ivzb.urgat.domain.note.UpdateNoteUseCase
import com.ivzb.urgat.ui.components.PreviewMode
import com.ivzb.urgat.util.Assert
import com.ivzb.urgat.util.sanitize
import dagger.assisted.Assisted
import dagger.assisted.AssistedFactory
import dagger.assisted.AssistedInject
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

@HiltViewModel(assistedFactory = AddEditNoteViewModel.Factory::class)
class AddEditNoteViewModel @AssistedInject constructor(
    @Assisted val route: AddEditNoteRoute,
    private val getNoteUseCase: GetNoteUseCase,
    private val createNoteUseCase: CreateNoteUseCase,
    private val updateNoteUseCase: UpdateNoteUseCase,
    private val deleteNoteUseCase: DeleteNoteUseCase,
): ViewModel() {

    private val screenTitleResId: Int = route.titleResId
    private val noteId: String? = route.id

    private val _uiState = MutableStateFlow(
        AddEditNoteUiState(
            screenTitleResId = screenTitleResId,
        )
    )
    val uiState: StateFlow<AddEditNoteUiState> = _uiState.asStateFlow()

    init {
        if (noteId != null) {
            loadNote(noteId)
        }
    }

    fun onIntent(intent: AddEditNoteIntent) {
        when (intent) {
            is AddEditNoteIntent.UpdateContent -> updateContent(intent.value)
            AddEditNoteIntent.SaveNote -> saveNote()
            AddEditNoteIntent.DeleteNote -> deleteNote()
            AddEditNoteIntent.TogglePreviewMode -> togglePreviewMode()
            AddEditNoteIntent.UserMessageShown -> userMessageShown()
        }
    }

    private fun togglePreviewMode() {
        _uiState.update {
            val previewMode = it.previewMode.toggle()

            it.copy(
                previewMode = previewMode,
                screenTitleResId = when {
                    previewMode.isEnabled -> R.string.view_note
                    noteId == null -> R.string.add_note
                    else -> R.string.edit_note
                },
            )
        }
    }

    private fun updateContent(content: String) {
        _uiState.update {
            it.copy(content = content)
        }
    }

    private fun saveNote() {
        val fields = listOf(
            uiState.value.content
        )

        val emptyIndex = fields.indexOfFirst { it.sanitize().isEmpty() }

        if (emptyIndex != -1) {
            _uiState.update {
                it.copy(
                    focusIndex = emptyIndex,
                    userMessage = R.string.empty_note_message
                )
            }

            return
        }

        if (noteId == null) {
            createNewNote()
        } else {
            updateNote()
        }
    }

    private fun createNewNote() = viewModelScope.launch {
        createNoteUseCase(
            content = uiState.value.content.sanitize()
        )

        _uiState.update {
            it.copy(shouldNavigateBack = true)
        }
    }

    private fun updateNote() {
        if (noteId == null) {
            Assert.fail("updateNote() was called but id is null.")

            _uiState.update {
                it.copy(userMessage = R.string.something_went_wrong)
            }

            return
        }

        viewModelScope.launch {
            updateNoteUseCase(
                noteId,
                content = uiState.value.content.sanitize()
            )

            _uiState.update {
                it.copy(shouldNavigateBack = true)
            }
        }
    }

    private fun deleteNote() {
        if (noteId == null) {
            Assert.fail("deleteNote() was called but id is null.")

            _uiState.update {
                it.copy(userMessage = R.string.something_went_wrong)
            }

            return
        }

        viewModelScope.launch {
            deleteNoteUseCase(noteId)

            _uiState.update {
                it.copy(shouldNavigateBack = true)
            }
        }
    }

    private fun userMessageShown() {
        _uiState.update {
            it.copy(userMessage = null)
        }
    }

    private fun loadNote(noteId: String) {
        _uiState.update {
            it.copy(isLoading = true)
        }

        viewModelScope.launch {
            getNoteUseCase(noteId).let { note ->
                if (note != null) {
                    _uiState.update {
                        it.copy(
                            content = note.content,
                            isLoading = false,
                            withDelete = true,
                            previewMode = PreviewMode.Enabled,
                            screenTitleResId = R.string.view_note,
                        )
                    }
                } else {
                    _uiState.update {
                        it.copy(isLoading = false)
                    }
                }
            }
        }
    }

    @AssistedFactory
    interface Factory {
        fun create(route: AddEditNoteRoute): AddEditNoteViewModel
    }

}
