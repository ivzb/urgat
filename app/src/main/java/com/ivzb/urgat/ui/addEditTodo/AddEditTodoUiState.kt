package com.ivzb.urgat.ui.addEditTodo

import androidx.annotation.StringRes
import com.ivzb.urgat.ui.components.PreviewMode

data class AddEditTodoUiState(
    @StringRes
    val screenTitleResId: Int? = null,
    val content: String = "",
    val focusIndex: Int = 0,
    val isTodoCompleted: Boolean = false,
    val isLoading: Boolean = false,
    val userMessage: Int? = null,
    val withDelete: Boolean = false,
    val previewMode: PreviewMode = PreviewMode(),
    val shouldNavigateBack: Boolean = false
)
