package com.kaixu.storage

import androidx.sqlite.driver.bundled.BundledSQLiteDriver
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import java.nio.file.Files
import kotlin.io.path.createTempDirectory
import kotlin.test.*

class GuestStoreTest {
    private val root = createTempDirectory("guest-test")
    private val file = guestDatabasePath(root.toString())

    @AfterTest
    fun cleanup() {
        assertTrue(root.toFile().deleteRecursively())
    }

    @Test
    fun pathDoesNotDependOnWorkingDirectory() {
        assertEquals(root.resolve("KaiXu/local/kaixu.db"), file)
        assertEquals(root.resolve("local/kaixu.db"), guestDatabasePath(dataRoot = root.toString()))
        assertFailsWith<IllegalArgumentException> { guestDatabasePath(dataRoot = "relative") }
        assertEquals(root.resolve(".local/share/KaiXu/local/kaixu.db"), guestDatabasePath(" ", root))
    }

    @Test
    fun createsEmptyDatabaseAndRestoresAllFields() = runBlocking {
        val row = TaskEntity(
            id = "T1", title = "完成报告", description = "整理数据", priority = "HIGH",
            deadlineDate = "2027-01-04", estimatedMinutes = 45,
            stagesJson = """[{"id":"S1","steps":[{"id":"K1","done":true}]}]""",
            createdAt = 1234, updatedAt = 5678,
        )
        GuestStore.open(file).use {
            assertTrue(Files.isRegularFile(file))
            assertTrue(it.tasks.first().isEmpty())
            it.database.taskDao().insert(row)
        }
        GuestStore.open(file).use {
            assertEquals(file, it.path)
            assertEquals(row, it.database.taskDao().findById(row.id))
            assertEquals(listOf(row), it.tasks.first())
            assertEquals(0, it.database.syncDao().operationCount())
        }
        BundledSQLiteDriver().open(file.toString()).use { db ->
            db.prepare("PRAGMA user_version").use { assertTrue(it.step()); assertEquals(2, it.getInt(0)) }
            db.prepare("PRAGMA foreign_key_check").use { assertFalse(it.step()) }
            db.prepare("SELECT count(*) FROM sqlite_master WHERE type='table' AND name NOT LIKE 'sqlite_%' AND name NOT LIKE 'room_%'").use {
                assertTrue(it.step())
                assertEquals(14, it.getInt(0))
            }
        }
    }

    @Test
    fun rejectsInvalidTitleAndDuplicateIdWithoutOverwritingData() = runBlocking {
        GuestStore.open(file).use { store ->
            assertFailsWith<IllegalArgumentException> { store.addTask("   ") }
            assertFailsWith<IllegalArgumentException> { store.addTask("测".repeat(121)) }
            val row = store.addTask("  " + "测".repeat(120) + "  ")
            assertEquals(120, row.title.length)
            assertFails { store.database.taskDao().insert(row.copy(title = "覆盖")) }
            assertEquals(listOf(row), store.tasks.first())
        }
    }

    @Test
    fun titleLimitCountsUtf16UnitsAfterTrimming() = runBlocking {
        GuestStore.open(file).use { store ->
            val limit = "📚".repeat(60)
            assertEquals(limit, store.addTask("  $limit  ").title)
            assertFailsWith<IllegalArgumentException> { store.addTask(limit + "书") }
            assertEquals(limit, store.tasks.first().single().title)
        }
    }

    @Test
    fun invalidPathAndCorruptFileAreNotReplaced() = runBlocking {
        val blocked = Files.writeString(root.resolve("blocked"), "keep")
        assertFails { GuestStore.open(blocked.resolve("kaixu.db")).close() }
        assertEquals("keep", Files.readString(blocked))
        Files.createDirectories(file.parent)
        Files.writeString(file, "invalid sqlite")
        assertFails { GuestStore.open(file).close() }
        assertEquals("invalid sqlite", Files.readString(file))
    }
}
