package com.ivzb.urgat.ui.addEditTodo

import com.ivzb.urgat.R
import com.ivzb.urgat.data.todo.Todo
import com.ivzb.urgat.domain.todo.FakeCreateTodoUseCase
import com.ivzb.urgat.domain.todo.FakeDeleteTodoUseCase
import com.ivzb.urgat.domain.todo.FakeGetTodoUseCase
import com.ivzb.urgat.domain.todo.FakeUpdateTodoUseCase
import com.ivzb.urgat.ui.components.PreviewMode
import kotlin.collections.component1
import kotlin.test.assertFailsWith
import kotlinx.coroutines.*
import kotlinx.coroutines.test.*
import org.junit.*
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue

@OptIn(ExperimentalCoroutinesApi::class)
class AddEditTodoViewModelTest {

    private val testDispatcher = StandardTestDispatcher()

    private lateinit var getUseCase: FakeGetTodoUseCase

    private lateinit var createUseCase: FakeCreateTodoUseCase

    private lateinit var updateUseCase: FakeUpdateTodoUseCase

    private lateinit var deleteUseCase: FakeDeleteTodoUseCase

    private lateinit var viewModel: AddEditTodoViewModel

    @Before
    fun setup() {
        Dispatchers.setMain(testDispatcher)

        getUseCase = FakeGetTodoUseCase()
        createUseCase = FakeCreateTodoUseCase()
        updateUseCase = FakeUpdateTodoUseCase()
        deleteUseCase = FakeDeleteTodoUseCase()

        viewModel = createViewModel(id = null)
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
    }

    @Test
    fun `init without id does not load todo`() = runTest {
        assertNull(getUseCase.calledWithId)

        val uiState = viewModel.uiState.value
        assertEquals("", uiState.content)
        assertFalse(uiState.isLoading)
        assertNull(uiState.userMessage)
        assertFalse(uiState.shouldNavigateBack)
    }

    @Test
    fun `init with id loads todo`() = runTest {
        val todoId = "123"
        val todo = Todo(
            id = todoId,
            content = "Hello World",
            isCompleted = false,
            isDeleted = false,
            createdAt = 1L,
        )

        getUseCase.toReturn = todo

        val viewModel = createViewModel(id = todoId)

        advanceUntilIdle()

        val state = viewModel.uiState.value
        assertEquals("Hello World", state.content)
        assertFalse(state.isLoading)
        assertEquals("123", getUseCase.calledWithId)
        assertEquals(true, state.withDelete)
        assertEquals(PreviewMode.Enabled, state.previewMode)
        assertEquals(R.string.view_todo, state.screenTitleResId)
        assertEquals(false, state.shouldNavigateBack)
    }

    @Test
    fun `togglePreviewMode switches between preview and edit keeping edits`() = runTest {
        val todoId = "123"
        getUseCase.toReturn = Todo(
            id = todoId,
            content = "Hello World",
            isCompleted = false,
            isDeleted = false,
            createdAt = 1L,
        )

        val viewModel = createViewModel(id = todoId)

        advanceUntilIdle()

        viewModel.onIntent(AddEditTodoIntent.TogglePreviewMode)
        assertFalse(viewModel.uiState.value.previewMode.isEnabled)
        assertEquals(R.string.edit_todo, viewModel.uiState.value.screenTitleResId)

        viewModel.onIntent(AddEditTodoIntent.UpdateContent("Edited"))
        viewModel.onIntent(AddEditTodoIntent.TogglePreviewMode)

        val state = viewModel.uiState.value
        assertTrue(state.previewMode.isEnabled)
        assertEquals(R.string.view_todo, state.screenTitleResId)
        assertEquals("Edited", state.content)
    }

    @Test
    fun `togglePreviewMode for new todo previews the draft`() = runTest {
        viewModel.onIntent(AddEditTodoIntent.TogglePreviewMode)

        val state = viewModel.uiState.value
        assertTrue(state.previewMode.isEnabled)
        assertEquals(R.string.view_todo, state.screenTitleResId)
    }

    @Test
    fun `updateTitle updates ui state`() = runTest {
        viewModel.onIntent(AddEditTodoIntent.UpdateContent("New Content"))
        assertEquals("New Content", viewModel.uiState.value.content)
    }

    @Test
    fun `saveTodo with empty fields shows message`() = runTest {
        viewModel.onIntent(AddEditTodoIntent.SaveTodo)
        assertEquals(R.string.empty_todo_message, viewModel.uiState.value.userMessage)
    }

    @Test
    fun `saveTodo with spaces shows message`() = runTest {
        viewModel.onIntent(AddEditTodoIntent.UpdateContent(" "))
        viewModel.onIntent(AddEditTodoIntent.SaveTodo)
        assertEquals(R.string.empty_todo_message, viewModel.uiState.value.userMessage)
    }

    @Test
    fun `saveTodo creates new todo`() = runTest {
        viewModel.onIntent(AddEditTodoIntent.UpdateContent("Content"))
        viewModel.onIntent(AddEditTodoIntent.SaveTodo)

        advanceUntilIdle()

        val (content) = createUseCase.created
        assertEquals("Content", content)
        assertTrue(viewModel.uiState.value.shouldNavigateBack)
    }

    @Test
    fun `saveTodo creates new todo trimmed`() = runTest {
        viewModel.onIntent(AddEditTodoIntent.UpdateContent(" Content "))
        viewModel.onIntent(AddEditTodoIntent.SaveTodo)

        advanceUntilIdle()

        val (content) = createUseCase.created
        assertEquals("Content", content)
        assertTrue(viewModel.uiState.value.shouldNavigateBack)
    }

    @Test
    fun `saveTodo updates existing todo`() = runTest {
        val todoId = "abc"
        val todo = Todo(
            id = todoId,
            content = "Old",
            isCompleted = false,
            isDeleted = false,
            createdAt = 1L,
        )
        getUseCase.toReturn = todo

        val viewModel = createViewModel(id = todoId)

        advanceUntilIdle()

        val uiState = viewModel.uiState.value
        assertEquals(todo.content, uiState.content)
        assertEquals(todo.isCompleted, uiState.isTodoCompleted)
        assertFalse(uiState.isLoading)

        viewModel.onIntent(AddEditTodoIntent.UpdateContent("Updated Content"))
        viewModel.onIntent(AddEditTodoIntent.SaveTodo)

        advanceUntilIdle()

        assertTrue(viewModel.uiState.value.shouldNavigateBack)
        val (id, content) = updateUseCase.updated
        assertEquals(todoId, id)
        assertEquals("Updated Content", content)
    }

    @Test
    fun `saveTodo updates existing todo trimmed`() = runTest {
        val todoId = "abc"
        val todo = Todo(
            id = todoId,
            content = "Old",
            isCompleted = false,
            isDeleted = false,
            createdAt = 1L,
        )
        getUseCase.toReturn = todo

        val viewModel = createViewModel(id = todoId)

        advanceUntilIdle()

        val uiState = viewModel.uiState.value
        assertEquals(todo.content, uiState.content)
        assertEquals(todo.isCompleted, uiState.isTodoCompleted)
        assertFalse(uiState.isLoading)

        viewModel.onIntent(AddEditTodoIntent.UpdateContent(" Updated Content "))
        viewModel.onIntent(AddEditTodoIntent.SaveTodo)

        advanceUntilIdle()

        assertTrue(viewModel.uiState.value.shouldNavigateBack)
        val (id, content) = updateUseCase.updated
        assertEquals(todoId, id)
        assertEquals("Updated Content", content)
    }

    @Test
    fun `deleteTodo deletes existing todo`() = runTest {
        val todoId = "123"

        viewModel = createViewModel(id = todoId)
        advanceUntilIdle()

        viewModel.onIntent(AddEditTodoIntent.DeleteTodo)
        advanceUntilIdle()

        val (id) = deleteUseCase.deleted
        assertEquals(todoId, id)
    }

    @Test
    fun `deleteTodo deletes non-existing todo`() = runTest {
        assertFailsWith<Exception> {
            viewModel.onIntent(AddEditTodoIntent.DeleteTodo)

            val uiState = viewModel.uiState.value
            assertEquals(R.string.something_went_wrong, uiState.userMessage)
        }
    }

    @Test
    fun `userMessageShown clears message`() = runTest {
        viewModel.onIntent(AddEditTodoIntent.SaveTodo)
        assertNotNull(viewModel.uiState.value.userMessage)

        viewModel.onIntent(AddEditTodoIntent.UserMessageShown)
        assertNull(viewModel.uiState.value.userMessage)
    }

    private fun createViewModel(id: String?): AddEditTodoViewModel {
        val route = AddEditTodoRoute(id, if (id == null) R.string.add_todo else R.string.edit_todo)

        return AddEditTodoViewModel(
            route,
            getUseCase,
            createUseCase,
            updateUseCase,
            deleteUseCase,
        )
    }
}
