package com.kaixu.storage

import androidx.room.Database
import androidx.room.Entity
import androidx.room.PrimaryKey
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.SQLiteConnection
import androidx.sqlite.execSQL
import kotlinx.coroutines.runBlocking
import kotlin.io.path.createTempDirectory
import kotlin.test.*

// 仅用于验证 Room 跨版本行为，不向生产库注册测试迁移。
@Entity(tableName = "upgrade_probe")
data class UpgradeProbe(@PrimaryKey val id: String)

@Database(
    entities = [
        WorkspaceEntity::class,
        TaskEntity::class,
        FixedEventEntity::class,
        WorkSessionEntity::class,
        WorkSessionMilestoneEntity::class,
        ResourceEntity::class,
        ResourceTaskLink::class,
        ResourceEventLink::class,
        FocusSessionEntity::class,
        FocusSegmentEntity::class,
        PersonalEstimateEntity::class,
        SyncOutboxEntity::class,
        SyncScopeStateEntity::class,
        RoutineWindowEntity::class,
        UpgradeProbe::class,
    ],
    version = 2,
    exportSchema = false,
)
abstract class UpgradeFixture : RoomDatabase() {
    abstract fun workSessionMilestoneDao(): WorkSessionMilestoneDao
    abstract fun tasks(): TaskDao
    abstract fun workspaces(): WorkspaceDao
    abstract fun sessions(): WorkSessionDao
    abstract fun resources(): ResourceDao
    abstract fun sync(): SyncDao
}

class UpgradeTest {
    private inline fun <T> UpgradeFixture.use(block: (UpgradeFixture) -> T): T =
        try { block(this) } finally { close() }

    private val root = createTempDirectory("upgrade-test")
    private val file = root.resolve("guest.db")

    @AfterTest
    fun cleanup() {
        assertTrue(root.toFile().deleteRecursively())
    }

    private suspend fun upgrade(interrupt: Boolean): UpgradeFixture {
        val driver = OpeningDriver()
        val db = Room.databaseBuilder<UpgradeFixture>(name = file.toString())
            .setDriver(driver)
            .addMigrations(object : Migration(1, 2) {
                override fun migrate(connection: SQLiteConnection) {
                    connection.execSQL("CREATE TABLE upgrade_probe (id TEXT NOT NULL PRIMARY KEY)")
                    if (interrupt) {
                        connection.execSQL("DELETE FROM tasks")
                        error("模拟升级中断")
                    }
                }
            }).build()
        return driver.initialize(db) { it.tasks().findById("T1") }
    }

    @Test
    fun upgradePreservesTaskAndOlderAppRefusesDowngrade() = runBlocking {
        val row = seedSession(file)
        GuestStore.open(file).use {
            it.database.workSessionMilestoneDao().bindGuestTargets("H1", listOf(firstStage, secondStage), 300)
        }
        upgrade(false).use {
            assertEquals(row, it.tasks().findById(row.id))
            assertEquals("W1", it.workspaces().findById("P1")?.linkedCourseId)
            val session = it.sessions().forTask(row.id).single()
            assertNull(session.stageId)
            assertEquals(listOf("S1", "S2"), it.workSessionMilestoneDao().forSession("H1").map { m -> m.targetId })
            assertEquals(2L, session.localRevision)
            assertEquals("离线备注", session.localNotes)
            assertEquals("R1", it.resources().forTask(row.id).single().id)
            assertEquals(0, it.sync().estimate("guest", row.id)?.minutes)
        }
        assertFails { GuestStore.open(file).close() }
        upgrade(false).use { assertEquals(row, it.tasks().findById(row.id)) }
    }

    @Test
    fun failedMigrationRollsBackSchemaAndRecords() = runBlocking {
        val row = GuestStore.open(file).use { it.addTask("保留") }
        val failure = assertFails { upgrade(true).use { it.tasks().findById(row.id) } }
        assertTrue(generateSequence(failure) { it.cause }.any { it.message == "模拟升级中断" })
        GuestStore.open(file).use {
            assertEquals(row, it.database.taskDao().findById(row.id))
            it.addTask("恢复后可继续写入")
        }
        upgrade(false).use { assertEquals(row, it.tasks().findById(row.id)) }
    }
}
