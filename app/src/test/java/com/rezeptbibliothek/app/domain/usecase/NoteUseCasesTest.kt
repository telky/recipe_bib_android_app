package com.rezeptbibliothek.app.domain.usecase

import com.rezeptbibliothek.app.data.local.dao.NoteDao
import com.rezeptbibliothek.app.data.local.entity.NoteEntity
import kotlinx.coroutines.test.runTest
import org.junit.jupiter.api.Assertions.*
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Nested
import org.junit.jupiter.api.Test

class NoteUseCasesTest {

    private lateinit var noteDao: FakeNoteDao
    private lateinit var addNoteUseCase: AddNoteUseCase
    private lateinit var editNoteUseCase: EditNoteUseCase
    private lateinit var deleteNoteUseCase: DeleteNoteUseCase

    @BeforeEach
    fun setUp() {
        noteDao = FakeNoteDao()
        addNoteUseCase = AddNoteUseCase(noteDao)
        editNoteUseCase = EditNoteUseCase(noteDao)
        deleteNoteUseCase = DeleteNoteUseCase(noteDao)
    }

    @Nested
    inner class AddNoteUseCaseTests {

        @Test
        fun `valid note creation returns success with note id`() = runTest {
            val result = addNoteUseCase(recipeId = 1L, content = "This turned out great!")

            assertTrue(result.isSuccess)
            assertEquals(1L, result.getOrNull())
            assertEquals(1, noteDao.notes.size)
            assertEquals("This turned out great!", noteDao.notes[0].content)
            assertEquals(1L, noteDao.notes[0].recipeId)
        }

        @Test
        fun `empty content returns failure`() = runTest {
            val result = addNoteUseCase(recipeId = 1L, content = "")

            assertTrue(result.isFailure)
            assertTrue(result.exceptionOrNull()?.message?.contains("Note content is required") == true)
            assertEquals(0, noteDao.notes.size)
        }

        @Test
        fun `whitespace-only content returns failure`() = runTest {
            val result = addNoteUseCase(recipeId = 1L, content = "   \t\n  ")

            assertTrue(result.isFailure)
            assertTrue(result.exceptionOrNull()?.message?.contains("Note content is required") == true)
            assertEquals(0, noteDao.notes.size)
        }

        @Test
        fun `content exceeding 5000 chars returns failure`() = runTest {
            val longContent = "A".repeat(5001)
            val result = addNoteUseCase(recipeId = 1L, content = longContent)

            assertTrue(result.isFailure)
            assertTrue(result.exceptionOrNull()?.message?.contains("Note must not exceed 5000 characters") == true)
            assertEquals(0, noteDao.notes.size)
        }

        @Test
        fun `content exactly 5000 chars succeeds`() = runTest {
            val content = "A".repeat(5000)
            val result = addNoteUseCase(recipeId = 1L, content = content)

            assertTrue(result.isSuccess)
            assertEquals(1, noteDao.notes.size)
        }

        @Test
        fun `maximum 50 notes per recipe enforced`() = runTest {
            // Pre-fill 50 notes for recipe 1
            repeat(50) { i ->
                noteDao.notes.add(
                    NoteEntity(
                        id = (i + 1).toLong(),
                        recipeId = 1L,
                        content = "Note $i",
                        createdAt = System.currentTimeMillis()
                    )
                )
            }
            noteDao.nextId = 51L

            val result = addNoteUseCase(recipeId = 1L, content = "One more note")

            assertTrue(result.isFailure)
            assertTrue(result.exceptionOrNull()?.message?.contains("Maximum of 50 notes per recipe reached") == true)
            assertEquals(50, noteDao.notes.size)
        }

        @Test
        fun `can add note to different recipe when one recipe has 50 notes`() = runTest {
            // Pre-fill 50 notes for recipe 1
            repeat(50) { i ->
                noteDao.notes.add(
                    NoteEntity(
                        id = (i + 1).toLong(),
                        recipeId = 1L,
                        content = "Note $i",
                        createdAt = System.currentTimeMillis()
                    )
                )
            }
            noteDao.nextId = 51L

            val result = addNoteUseCase(recipeId = 2L, content = "Note for different recipe")

            assertTrue(result.isSuccess)
            assertEquals(51, noteDao.notes.size)
        }
    }

    @Nested
    inner class EditNoteUseCaseTests {

        @Test
        fun `valid edit returns success`() = runTest {
            noteDao.notes.add(
                NoteEntity(id = 1L, recipeId = 1L, content = "Original", createdAt = 1000L)
            )

            val result = editNoteUseCase(noteId = 1L, content = "Updated content")

            assertTrue(result.isSuccess)
            assertEquals("Updated content", noteDao.notes[0].content)
        }

        @Test
        fun `edit preserves createdAt timestamp`() = runTest {
            noteDao.notes.add(
                NoteEntity(id = 1L, recipeId = 1L, content = "Original", createdAt = 1000L)
            )

            editNoteUseCase(noteId = 1L, content = "Updated")

            assertEquals(1000L, noteDao.notes[0].createdAt)
        }

        @Test
        fun `edit non-existent note returns failure`() = runTest {
            val result = editNoteUseCase(noteId = 999L, content = "Some content")

            assertTrue(result.isFailure)
            assertTrue(result.exceptionOrNull()?.message?.contains("Note not found") == true)
        }

        @Test
        fun `edit with whitespace-only content returns failure`() = runTest {
            noteDao.notes.add(
                NoteEntity(id = 1L, recipeId = 1L, content = "Original", createdAt = 1000L)
            )

            val result = editNoteUseCase(noteId = 1L, content = "   ")

            assertTrue(result.isFailure)
            assertTrue(result.exceptionOrNull()?.message?.contains("Note content is required") == true)
            // Original content should be unchanged
            assertEquals("Original", noteDao.notes[0].content)
        }

        @Test
        fun `edit with content exceeding 5000 chars returns failure`() = runTest {
            noteDao.notes.add(
                NoteEntity(id = 1L, recipeId = 1L, content = "Original", createdAt = 1000L)
            )

            val longContent = "B".repeat(5001)
            val result = editNoteUseCase(noteId = 1L, content = longContent)

            assertTrue(result.isFailure)
            assertTrue(result.exceptionOrNull()?.message?.contains("Note must not exceed 5000 characters") == true)
            assertEquals("Original", noteDao.notes[0].content)
        }
    }

    @Nested
    inner class DeleteNoteUseCaseTests {

        @Test
        fun `valid delete returns success`() = runTest {
            noteDao.notes.add(
                NoteEntity(id = 1L, recipeId = 1L, content = "To be deleted", createdAt = 1000L)
            )

            val result = deleteNoteUseCase(noteId = 1L)

            assertTrue(result.isSuccess)
            assertEquals(0, noteDao.notes.size)
        }

        @Test
        fun `delete non-existent note still returns success`() = runTest {
            val result = deleteNoteUseCase(noteId = 999L)

            assertTrue(result.isSuccess)
        }
    }
}

/**
 * Fake implementation of NoteDao for testing use cases in isolation.
 */
private class FakeNoteDao : NoteDao {
    val notes = mutableListOf<NoteEntity>()
    var nextId = 1L

    override suspend fun insert(note: NoteEntity): Long {
        val id = nextId++
        notes.add(note.copy(id = id))
        return id
    }

    override suspend fun update(note: NoteEntity) {
        val index = notes.indexOfFirst { it.id == note.id }
        if (index >= 0) {
            notes[index] = note
        }
    }

    override suspend fun delete(noteId: Long) {
        notes.removeAll { it.id == noteId }
    }

    override suspend fun getByRecipeId(recipeId: Long): List<NoteEntity> {
        return notes.filter { it.recipeId == recipeId }.sortedByDescending { it.createdAt }
    }

    override suspend fun getCountByRecipeId(recipeId: Long): Int {
        return notes.count { it.recipeId == recipeId }
    }

    override suspend fun getById(noteId: Long): NoteEntity? {
        return notes.find { it.id == noteId }
    }
}
