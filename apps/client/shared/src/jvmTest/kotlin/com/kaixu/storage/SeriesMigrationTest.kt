package com.kaixu.storage

import androidx.sqlite.driver.bundled.BundledSQLiteDriver
import androidx.sqlite.execSQL
import java.nio.file.Files
import java.nio.file.Path
import java.time.LocalDate
import java.time.ZoneId
import kotlin.io.path.createTempDirectory
import kotlin.test.*
import kotlinx.coroutines.runBlocking
import kotlinx.serialization.json.*

class SeriesMigrationTest {
    private val root = createTempDirectory("series-v1-")
    private val file = root.resolve("guest.db")
    private val zone = ZoneId.of("Asia/Shanghai")
    private val monday = LocalDate.parse("2026-12-28")
    private val driver = BundledSQLiteDriver()

    @AfterTest fun cleanup() {
        assertTrue(root.toFile().deleteRecursively())
    }

    // 用真实 v1 快照建库，避免在新版实体上模拟旧版数据。
    private fun createOldDatabase() {
        val path = Path.of("schemas/com.kaixu.storage.KaiXuDatabase/1.json")
        val schema = Json.parseToJsonElement(Files.readString(path)).jsonObject.getValue("database").jsonObject
        driver.open(file.toString()).use { db ->
            for (entry in schema.getValue("entities").jsonArray) {
                val entity = entry.jsonObject
                val name = entity.getValue("tableName").jsonPrimitive.content
                fun create(definition: JsonObject) {
                    db.execSQL(definition.getValue("createSql").jsonPrimitive.content.replace("\${TABLE_NAME}", name))
                }
                create(entity)
                entity["indices"]?.jsonArray?.forEach { create(it.jsonObject) }
            }
            schema.getValue("setupQueries").jsonArray.forEach { db.execSQL(it.jsonPrimitive.content) }
            db.execSQL("PRAGMA user_version=1")
            db.execSQL("PRAGMA journal_mode=WAL")
            val start = monday.atTime(8, 0).atZone(zone).toInstant().toEpochMilli()
            db.execSQL("""INSERT INTO fixed_events
                (id,title,created_by,starts_at,ends_at,series_id,original_date,is_override,
                 repeat_weekdays,repeat_until,reminder_offset_minutes,created_at,updated_at,
                 updated_by,deleted_at,local_revision,sync_state) VALUES
                ('math','数学','guest',$start,$start+3600000,NULL,NULL,0,'1','2027-01-31',10,1,1,'guest',NULL,1,'LOCAL_ONLY'),
                ('skip','数学','guest',$start,$start+3600000,'math','2026-12-28',1,NULL,NULL,10,1,2,'guest',2,2,'LOCAL_ONLY')""")
        }
    }

    @Test fun knownZoneRetainsCancellationAndOriginalDates() = runBlocking {
        createOldDatabase()
        GuestStore.open(file, mapOf("math" to zone)).use { store ->
            val calendar = GuestCalendar(store, ZoneId.of("America/Los_Angeles"))
            assertTrue(calendar.unresolvedSeries().isEmpty())
            val slots = calendar.between(monday.minusDays(1), monday.plusDays(7))
            assertEquals(monday.plusDays(7), slots.single().original)
            val cancelled = store.database.fixedEventDao().guestRows().single { it.id == "skip" }
            assertEquals(2L, cancelled.deletedAt)
            assertNull(cancelled.seriesTimezone)
            assertEquals("2026-12-28", cancelled.originalDate)
            assertEquals("math", cancelled.seriesId)
            assertFails { store.database.fixedEventDao().insert(cancelled.copy(id = "duplicate")) }
        }
        val backup = Files.list(root).use { files -> files.filter { Files.isDirectory(it) }.findFirst().get() }
        driver.open(backup.resolve("guest-v1.db").toString()).use { db ->
            db.prepare("PRAGMA user_version").use { assertTrue(it.step()); assertEquals(1, it.getInt(0)) }
        }
    }

    @Test fun deferredZoneConfirmationSurvivesRestart() = runBlocking {
        createOldDatabase()
        GuestStore.open(file).use { store ->
            val calendar = GuestCalendar(store, ZoneId.of("UTC"))
            assertEquals("math", calendar.unresolvedSeries().single().id)
            assertTrue(calendar.between(monday, monday.plusDays(15)).isEmpty())
            assertFailsWith<IllegalArgumentException> { calendar.confirmTimezone("math", "invalid") }
        }
        GuestStore.open(file).use { store ->
            val calendar = GuestCalendar(store, zone)
            calendar.confirmTimezone(calendar.unresolvedSeries().single().id, zone.id)
            assertFails { calendar.confirmTimezone("math", "UTC") }
        }
        GuestStore.open(file).use { store ->
            val calendar = GuestCalendar(store, zone)
            assertTrue(calendar.unresolvedSeries().isEmpty())
            assertEquals(monday.plusDays(7), calendar.between(monday, monday.plusDays(8)).single().original)
            assertEquals(2, store.database.fixedEventDao().guestRows().size)
        }
    }

    @Test fun interruptedCopyLeavesV1Usable() = runBlocking {
        createOldDatabase()
        assertFails { GuestUpgrade(file).open { error("模拟副本升级失败") } }
        driver.open(file.toString()).use { db ->
            db.prepare("PRAGMA user_version").use { assertTrue(it.step()); assertEquals(1, it.getInt(0)) }
            db.prepare("SELECT count(*) FROM fixed_events").use { assertTrue(it.step()); assertEquals(2, it.getInt(0)) }
        }
        GuestStore.open(file).use { assertEquals(2, it.database.fixedEventDao().guestRows().size) }
    }

    @Test fun pendingMarkerAfterReplacementRecoversFromMatchingBackup() = runBlocking {
        createOldDatabase()
        GuestStore.open(file, mapOf("math" to zone)).close()
        val backup = Files.list(root).use { files -> files.filter { Files.isDirectory(it) }.findFirst().get() }
        val marker = root.resolve("guest.db.v1-upgrade")
        Files.writeString(marker, backup.fileName.toString().substringAfter(".v1-"))
        // 模拟原子替换后、重开校验前中断，现场库不可读。
        Files.writeString(file, "interrupted")
        GuestStore.open(file, mapOf("math" to zone)).use { store ->
            val rows = store.database.fixedEventDao().guestRows()
            assertEquals(setOf("math", "skip"), rows.map { it.id }.toSet())
            assertEquals(2L, rows.single { it.id == "skip" }.deletedAt)
        }
        assertFalse(Files.exists(marker))
    }
}
