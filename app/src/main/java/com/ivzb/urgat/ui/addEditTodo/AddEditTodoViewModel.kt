package com.ivzb.urgat.ui.addEditTodo

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.ivzb.urgat.R
import com.ivzb.urgat.domain.todo.CreateTodoUseCase
import com.ivzb.urgat.domain.todo.DeleteTodoUseCase
import com.ivzb.urgat.domain.todo.GetTodoUseCase
import com.ivzb.urgat.domain.todo.UpdateTodoUseCase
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

@HiltViewModel(assistedFactory = AddEditTodoViewModel.Factory::class)
class AddEditTodoViewModel @AssistedInject constructor(
    @Assisted val route: AddEditTodoRoute,
    private val getTodoUseCase: GetTodoUseCase,
    private val createTodoUseCase: CreateTodoUseCase,
    private val updateTodoUseCase: UpdateTodoUseCase,
    private val deleteTodoUseCase: DeleteTodoUseCase,
): ViewModel() {

    private val screenTitleResId: Int = route.titleResId
    private val todoId: String? = route.id

    private val _uiState = MutableStateFlow(
        AddEditTodoUiState(
            screenTitleResId = screenTitleResId,
        )
    )
    val uiState: StateFlow<AddEditTodoUiState> = _uiState.asStateFlow()

    init {
        if (todoId != null) {
            loadTodo(todoId)
        }
    }

    fun onIntent(intent: AddEditTodoIntent) {
        when (intent) {
            is AddEditTodoIntent.UpdateContent -> updateContent(intent.value)
            AddEditTodoIntent.SaveTodo -> saveTodo()
            AddEditTodoIntent.DeleteTodo -> deleteTodo()
            AddEditTodoIntent.TogglePreviewMode -> togglePreviewMode()
            AddEditTodoIntent.UserMessageShown -> userMessageShown()
        }
    }

    private fun togglePreviewMode() {
        _uiState.update {
            val previewMode = it.previewMode.toggle()

            it.copy(
                previewMode = previewMode,
                screenTitleResId = when {
                    previewMode.isEnabled -> R.string.view_todo
                    todoId == null -> R.string.add_todo
                    else -> R.string.edit_todo
                },
            )
        }
    }

    private fun updateContent(newContent: String) {
        _uiState.update {
            it.copy(content = newContent)
        }
    }

    private fun saveTodo() {
        val fields = listOf(
            uiState.value.content
        )

        val emptyIndex = fields.indexOfFirst { it.sanitize().isEmpty() }

        if (emptyIndex != -1) {
            _uiState.update {
                it.copy(
                    focusIndex = emptyIndex,
                    userMessage = R.string.empty_todo_message
                )
            }

            return
        }

        if (todoId == null) {
            createNewTodo()
        } else {
            updateTodo()
        }
    }

    private fun createNewTodo() = viewModelScope.launch {
        createTodoUseCase(
            content = uiState.value.content.sanitize(),
        )

        _uiState.update {
            it.copy(shouldNavigateBack = true)
        }
    }

    private fun updateTodo() {
        if (todoId == null) {
            Assert.fail("updateTodo() was called but id is null.")

            _uiState.update {
                it.copy(userMessage = R.string.something_went_wrong)
            }

            return
        }

        viewModelScope.launch {
            updateTodoUseCase(
                todoId,
                content = uiState.value.content.sanitize(),
            )

            _uiState.update {
                it.copy(shouldNavigateBack = true)
            }
        }
    }

    private fun deleteTodo() {
        if (todoId == null) {
            Assert.fail("deleteTodo() was called but id is null.")

            _uiState.update {
                it.copy(userMessage = R.string.something_went_wrong)
            }

            return
        }

        viewModelScope.launch {
            deleteTodoUseCase(todoId)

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

    private fun loadTodo(todoId: String) {
        _uiState.update {
            it.copy(isLoading = true)
        }

        viewModelScope.launch {
            getTodoUseCase(todoId).let { todo ->
                if (todo != null) {
                    _uiState.update {
                        it.copy(
                            content = todo.content,
                            isTodoCompleted = todo.isCompleted,
                            isLoading = false,
                            withDelete = true,
                            previewMode = PreviewMode.Enabled,
                            screenTitleResId = R.string.view_todo,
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

        fun create(route: AddEditTodoRoute): AddEditTodoViewModel

    }

}
