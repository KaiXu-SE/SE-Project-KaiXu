package com.kaixu.storage

import androidx.sqlite.driver.bundled.BundledSQLiteDriver
import androidx.sqlite.execSQL
import kotlinx.coroutines.runBlocking
import java.nio.file.Path
import kotlin.io.path.createTempDirectory
import kotlin.test.*

internal val firstStage = MilestoneTarget(TargetKind.STAGE, "S1")
internal val secondStage = MilestoneTarget(TargetKind.STAGE, "S2")
private val step = MilestoneTarget(TargetKind.STEP, "K1")

internal suspend fun seedSession(file: Path): TaskEntity {
    val task = TaskEntity(
        id = "T1", title = "报告", createdAt = 1, updatedAt = 2,
        workspaceId = "P1", estimatedMinutes = 60,
        stagesJson = """
            [
              {"id":"S1","name":"准备","goal":"收集素材","steps":[{"id":"K1","text":"检索","done":true}]},
              {"id":"S2","name":"撰写","dependsOn":["S1"],"steps":[]}
            ]
        """.trimIndent(),
    )
    GuestStore.open(file).use {
        it.database.taskDao().insert(task)
        it.database.taskDao().insert(task.copy(id = "T2", stagesJson = """[{"id":"other"}]"""))
    }
    BundledSQLiteDriver().open(file.toString()).use { db ->
        db.execSQL("PRAGMA foreign_keys = ON")
        db.execSQL("""
            INSERT INTO workspaces(id,owner_user_id,kind,name,visibility,status,linked_course_id,
                created_at,updated_at,updated_by,local_revision,sync_state)
            VALUES ('W1','guest','COURSE','课程','PERSONAL','ACTIVE',NULL,1,2,'guest',1,'LOCAL_ONLY'),
                   ('P1','guest','PROJECT','项目','PERSONAL','ACTIVE','W1',1,2,'guest',1,'LOCAL_ONLY')
        """)
        db.execSQL("""
            INSERT INTO work_sessions(id,owner_user_id,task_id,starts_at,ends_at,status,is_locked,local_notes,
                overlap_confirmed,created_at,updated_at,updated_by,local_revision,sync_state)
            VALUES ('H1','guest','T1',100,200,'PLANNED',0,'离线备注',0,1,2,'guest',1,'LOCAL_ONLY')
        """)
        db.execSQL("""
            INSERT INTO resources(id,workspace_id,name,kind,created_by,created_at,updated_at,updated_by,local_revision,sync_state)
            VALUES ('R1','P1','讲义','TEXT','guest',1,2,'guest',1,'LOCAL_ONLY')
        """)
        db.execSQL("INSERT INTO resource_task_link(task_id,resource_id) VALUES ('T1','R1')")
        db.execSQL("""
            INSERT INTO personal_estimates(owner_id,task_id,minutes,revision,state)
            VALUES ('guest','T1',0,1,'LOCAL_ONLY')
        """)
    }
    return task
}

class MilestoneTest {
    private val root = createTempDirectory("milestones")
    private val file = root.resolve("guest.db")

    @BeforeTest
    fun prepare() {
        runBlocking { seedSession(file) }
    }

    @AfterTest
    fun cleanup() {
        assertTrue(root.toFile().deleteRecursively())
    }

    @Test
    fun orderedTargetsSurviveRestartAndSingleStageProjectionTracksChanges() = runBlocking {
        GuestStore.open(file).use {
            val dao = it.database.workSessionMilestoneDao()
            dao.bindGuestTargets("H1", listOf(firstStage, step), 10)
            assertEquals("S1", it.database.workSessionDao().forTask("T1").single().stageId)
            dao.bindGuestTargets("H1", listOf(secondStage, firstStage, step), 20)
        }
        GuestStore.open(file).use {
            val dao = it.database.workSessionMilestoneDao()
            val rows = dao.forSession("H1")
            assertEquals(listOf("S2", "S1", "K1"), rows.map { row -> row.targetId })
            assertEquals(listOf(20L, 10L, 10L), rows.map { row -> row.createdAt })
            assertNull(it.database.workSessionDao().forTask("T1").single().stageId)
            dao.bindGuestTargets("H1", emptyList(), 30)
            assertTrue(dao.forSession("H1").isEmpty())
            assertNull(it.database.workSessionDao().forTask("T1").single().stageId)
            assertEquals(0, it.database.syncDao().operationCount())
        }
    }

    @Test
    fun invalidOrDuplicateBindingsLeaveTheSessionIntact() = runBlocking {
        GuestStore.open(file).use {
            val dao = it.database.workSessionMilestoneDao()
            dao.bindGuestTargets("H1", listOf(firstStage), 10)
            val before = it.database.workSessionDao().forTask("T1")
            for (invalid in listOf(firstStage, step.copy(id = "S2"), secondStage.copy(id = "other"))) {
                assertFailsWith<IllegalArgumentException> {
                    dao.bindGuestTargets("H1", listOf(firstStage, invalid), 20)
                }
            }
            assertEquals(before, it.database.workSessionDao().forTask("T1"))
            assertEquals("S1", dao.forSession("H1").single().targetId)
        }
    }

    @Test
    fun failedInsertRollsBackBothSessionAndBindings() = runBlocking {
        BundledSQLiteDriver().open(file.toString()).use { db ->
            db.execSQL("""
                CREATE TRIGGER reject_second BEFORE INSERT ON work_session_milestones
                WHEN NEW.target_id = 'S2' BEGIN SELECT RAISE(ABORT, 'reject second'); END
            """)
        }
        GuestStore.open(file).use {
            val dao = it.database.workSessionMilestoneDao()
            dao.bindGuestTargets("H1", listOf(firstStage), 10)
            val before = it.database.workSessionDao().forTask("T1")
            val bindings = dao.forSession("H1")
            val error = assertFails { dao.bindGuestTargets("H1", listOf(firstStage, secondStage), 20) }
            assertTrue(generateSequence(error) { it.cause }.any { cause -> "reject second" in cause.message.orEmpty() })
            assertEquals(before, it.database.workSessionDao().forTask("T1"))
            assertEquals(bindings, dao.forSession("H1"))
        }
    }
}
