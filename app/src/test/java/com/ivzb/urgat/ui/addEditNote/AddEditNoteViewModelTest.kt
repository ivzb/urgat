package com.ivzb.urgat.ui.addEditNote

import com.ivzb.urgat.R
import com.ivzb.urgat.data.note.Note
import com.ivzb.urgat.domain.note.FakeCreateNoteUseCase
import com.ivzb.urgat.domain.note.FakeDeleteNoteUseCase
import com.ivzb.urgat.domain.note.FakeGetNoteUseCase
import com.ivzb.urgat.domain.note.FakeUpdateNoteUseCase
import com.ivzb.urgat.ui.components.PreviewMode
import kotlin.test.assertFailsWith
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class AddEditNoteViewModelTest {

    private val dispatcher = StandardTestDispatcher()

    private lateinit var getUseCase: FakeGetNoteUseCase

    private lateinit var createUseCase: FakeCreateNoteUseCase

    private lateinit var updateUseCase: FakeUpdateNoteUseCase

    private lateinit var deleteUseCase: FakeDeleteNoteUseCase

    private lateinit var viewModel: AddEditNoteViewModel

    @Before
    fun setup() {
        Dispatchers.setMain(dispatcher)

        getUseCase = FakeGetNoteUseCase()
        createUseCase = FakeCreateNoteUseCase()
        updateUseCase = FakeUpdateNoteUseCase()
        deleteUseCase = FakeDeleteNoteUseCase()

        viewModel = createViewModel(id = null)
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
    }

    @Test
    fun `init without id does not load note`() = runTest {
        assertNull(getUseCase.calledWithId)
        assertFalse(viewModel.uiState.value.isLoading)
    }

    @Test
    fun `init with id loads note`() = runTest {
        val noteId = "123"
        val note = Note(
            id = noteId,
            content = "Note",
            isDeleted = false,
            createdAt = 123
        )

        getUseCase.toReturn = note

        viewModel = createViewModel(id = noteId)

        advanceUntilIdle()

        val state = viewModel.uiState.value
        assertEquals("Note", state.content)
        assertFalse(state.isLoading)
        assertEquals("123", getUseCase.calledWithId)
        assertEquals(true, state.withDelete)
        assertEquals(PreviewMode.Enabled, state.previewMode)
        assertEquals(R.string.view_note, state.screenTitleResId)
        assertEquals(false, state.shouldNavigateBack)
    }

    @Test
    fun `togglePreviewMode switches between preview and edit keeping edits`() = runTest {
        val noteId = "123"
        getUseCase.toReturn = Note(
            id = noteId,
            content = "Note",
            isDeleted = false,
            createdAt = 123
        )

        viewModel = createViewModel(id = noteId)

        advanceUntilIdle()

        viewModel.onIntent(AddEditNoteIntent.TogglePreviewMode)
        assertFalse(viewModel.uiState.value.previewMode.isEnabled)
        assertEquals(R.string.edit_note, viewModel.uiState.value.screenTitleResId)

        viewModel.onIntent(AddEditNoteIntent.UpdateContent("Edited"))
        viewModel.onIntent(AddEditNoteIntent.TogglePreviewMode)

        val state = viewModel.uiState.value
        assertTrue(state.previewMode.isEnabled)
        assertEquals(R.string.view_note, state.screenTitleResId)
        assertEquals("Edited", state.content)
    }

    @Test
    fun `togglePreviewMode for new note previews the draft`() = runTest {
        viewModel.onIntent(AddEditNoteIntent.TogglePreviewMode)

        val state = viewModel.uiState.value
        assertTrue(state.previewMode.isEnabled)
        assertEquals(R.string.view_note, state.screenTitleResId)
    }

    @Test
    fun `updateContent updates ui state`() = runTest {
        viewModel.onIntent(AddEditNoteIntent.UpdateContent("New Content"))
        assertEquals("New Content", viewModel.uiState.value.content)
    }

    @Test
    fun `saveNote with empty fields shows message`() = runTest {
        viewModel.onIntent(AddEditNoteIntent.SaveNote)
        assertEquals(R.string.empty_note_message, viewModel.uiState.value.userMessage)
    }

    @Test
    fun `saveNote with spaces shows message`() = runTest {
        viewModel.onIntent(AddEditNoteIntent.UpdateContent(" "))
        viewModel.onIntent(AddEditNoteIntent.SaveNote)
        assertEquals(R.string.empty_note_message, viewModel.uiState.value.userMessage)
    }

    @Test
    fun `saveNote creates new note`() = runTest {
        viewModel.onIntent(AddEditNoteIntent.UpdateContent("Note"))
        viewModel.onIntent(AddEditNoteIntent.SaveNote)

        advanceUntilIdle()

        val created = createUseCase.created
        assertEquals("Note", created)
        assertTrue(viewModel.uiState.value.shouldNavigateBack)
    }

    @Test
    fun `saveNote creates new note trimmed`() = runTest {
        viewModel.onIntent(AddEditNoteIntent.UpdateContent(" Note "))
        viewModel.onIntent(AddEditNoteIntent.SaveNote)

        advanceUntilIdle()

        val created = createUseCase.created
        assertEquals("Note", created)
        assertTrue(viewModel.uiState.value.shouldNavigateBack)
    }

    @Test
    fun `saveNote updates existing note`() = runTest {
        val noteId = "abc"
        val note = Note(
            id = noteId,
            content = "Old",
            isDeleted = false,
            createdAt = 123
        )
        getUseCase.toReturn = note

        viewModel = createViewModel(id = noteId)

        advanceUntilIdle()

        val uiState = viewModel.uiState.value
        assertEquals(note.content, uiState.content)
        assertFalse(uiState.isLoading)

        viewModel.onIntent(AddEditNoteIntent.UpdateContent("Updated"))
        viewModel.onIntent(AddEditNoteIntent.SaveNote)

        advanceUntilIdle()

        assertTrue(viewModel.uiState.value.shouldNavigateBack)
        val (id, content) = updateUseCase.updated
        assertEquals(noteId, id)
        assertEquals("Updated", content)
    }

    @Test
    fun `saveNote updates existing note trimmed`() = runTest {
        val noteId = "abc"
        val note = Note(
            id = noteId,
            content = "Old",
            isDeleted = false,
            createdAt = 123
        )
        getUseCase.toReturn = note

        viewModel = createViewModel(id = noteId)

        advanceUntilIdle()

        val uiState = viewModel.uiState.value
        assertEquals(note.content, uiState.content)
        assertFalse(uiState.isLoading)

        viewModel.onIntent(AddEditNoteIntent.UpdateContent(" Updated "))
        viewModel.onIntent(AddEditNoteIntent.SaveNote)

        advanceUntilIdle()

        assertTrue(viewModel.uiState.value.shouldNavigateBack)
        val (id, content) = updateUseCase.updated
        assertEquals(noteId, id)
        assertEquals("Updated", content)
    }

    @Test
    fun `deleteNote deletes existing note`() = runTest {
        val noteId = "123"
        viewModel = createViewModel(id = noteId)
        advanceUntilIdle()

        viewModel.onIntent(AddEditNoteIntent.DeleteNote)
        advanceUntilIdle()

        val (id) = deleteUseCase.deleted
        assertEquals(noteId, id)
    }

    @Test
    fun `deleteNote deletes non-existing note`() = runTest {
        assertFailsWith<Exception> {
            viewModel.onIntent(AddEditNoteIntent.DeleteNote)

            val uiState = viewModel.uiState.value
            assertEquals(R.string.something_went_wrong, uiState.userMessage)
        }
    }

    @Test
    fun `userMessageShown clears message`() = runTest {
        viewModel.onIntent(AddEditNoteIntent.SaveNote)
        assertNotNull(viewModel.uiState.value.userMessage)

        viewModel.onIntent(AddEditNoteIntent.UserMessageShown)
        assertNull(viewModel.uiState.value.userMessage)
    }

    private fun createViewModel(id: String?): AddEditNoteViewModel {
        val route = AddEditNoteRoute(id, if (id == null) R.string.add_note else R.string.edit_note)

        return AddEditNoteViewModel(
            route,
            getUseCase,
            createUseCase,
            updateUseCase,
            deleteUseCase,
        )
    }
}
