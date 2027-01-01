package com.kaixu.storage

import androidx.room.migration.Migration
import androidx.sqlite.SQLiteConnection
import androidx.sqlite.driver.bundled.BundledSQLiteDriver
import androidx.sqlite.execSQL
import java.nio.channels.FileChannel
import java.nio.file.Files
import java.nio.file.Path
import java.nio.file.StandardCopyOption.ATOMIC_MOVE
import java.nio.file.StandardCopyOption.REPLACE_EXISTING
import java.nio.file.StandardOpenOption.CREATE
import java.nio.file.StandardOpenOption.WRITE
import java.time.ZoneId
import java.util.UUID

/** v1 没有原时区列。仅接受按系列 ID 核实的值，未核实的主行留空。 */
internal class SeriesTimezoneMigration(private val verified: Map<String, ZoneId>) : Migration(1, 2) {
    override fun migrate(connection: SQLiteConnection) {
        connection.execSQL("ALTER TABLE fixed_events ADD COLUMN series_timezone TEXT")
        for ((id, zone) in verified) {
            connection.prepare("""UPDATE fixed_events SET series_timezone = ?
                WHERE id = ? AND is_override = 0 AND repeat_weekdays IS NOT NULL AND created_by = 'guest'""").use {
                it.bindText(1, zone.id)
                it.bindText(2, id)
                it.step()
            }
        }
    }
}

/** 访客空间首次升到 v2 时先升级副本。标记存在期间不向应用交出连接。 */
internal class GuestUpgrade(private val file: Path) {
    private val driver = BundledSQLiteDriver()
    private val marker = file.resolveSibling("${file.fileName}.v1-upgrade")
    private fun directory(key: String) = file.resolveSibling("${file.fileName}.v1-${UUID.fromString(key)}")
    private fun version(db: SQLiteConnection) =
        db.prepare("PRAGMA user_version").use { check(it.step()); it.getInt(0) }

    private fun verify(path: Path, expected: Int) {
        check(Files.isRegularFile(path))
        driver.open(path.toString()).use { db ->
            check(version(db) == expected)
            db.prepare("PRAGMA integrity_check").use { check(it.step() && it.getText(0) == "ok") }
            db.prepare("PRAGMA foreign_key_check").use { check(!it.step()) }
        }
    }

    private fun checkRows(path: Path, backup: Path) {
        verify(path, 2)
        driver.open(path.toString()).use { db ->
            db.prepare("ATTACH DATABASE ? AS original").use { it.bindText(1, backup.toString()); it.step() }
            val fields = "id,series_id,original_date,starts_at,ends_at,reminder_offset_minutes,deleted_at,is_override"
            val rows = "SELECT $fields FROM fixed_events"
            val old = "SELECT $fields FROM original.fixed_events"
            for (query in listOf("$rows EXCEPT $old", "$old EXCEPT $rows")) {
                db.prepare(query).use { check(!it.step()) { "迁移后课次不一致" } }
            }
        }
    }

    private fun recover() {
        val dir = directory(Files.readString(marker))
        val backup = dir.resolve("guest-v1.db")
        verify(backup, 1)
        val restore = Files.copy(backup, dir.resolve("restore-${UUID.randomUUID()}.db"))
        val quarantine = Files.createTempDirectory(dir, "interrupted-")
        for (suffix in listOf("-wal", "-shm", "-journal", "")) {
            val source = file.resolveSibling("${file.fileName}$suffix")
            if (Files.exists(source)) Files.move(source, quarantine.resolve(source.fileName), ATOMIC_MOVE)
        }
        Files.move(restore, file, ATOMIC_MOVE)
        verify(file, 1)
        Files.delete(marker)
    }

    suspend fun open(connect: suspend (Path) -> KaiXuDatabase): KaiXuDatabase {
        val lock = file.resolveSibling("${file.fileName}.upgrade.lock")
        FileChannel.open(lock, CREATE, WRITE).use { channel ->
            checkNotNull(channel.tryLock()) { "另一个窗口正在打开访客数据库。" }.use {
                if (Files.exists(marker)) recover()
                if (!Files.exists(file) || Files.size(file) == 0L) return connect(file)
                val key = UUID.randomUUID().toString()
                val dir = directory(key)
                val backup = dir.resolve("guest-v1.db")
                driver.open(file.toString()).use { db ->
                    when (version(db)) {
                        2 -> Unit
                        1 -> {
                            // 独占旧库并收拢 WAL，再用 SQLite 生成一致快照。
                            db.execSQL("PRAGMA locking_mode=EXCLUSIVE")
                            db.execSQL("BEGIN EXCLUSIVE")
                            db.execSQL("COMMIT")
                            Files.createDirectory(dir)
                            db.prepare("VACUUM INTO ?").use { it.bindText(1, backup.toString()); it.step() }
                        }
                        else -> error("数据库版本不受支持，已保留原库。")
                    }
                }
                if (!Files.exists(backup)) return connect(file)
                verify(backup, 1)
                val copy = Files.copy(backup, dir.resolve("guest-v2.db"))
                // 替换前旧库始终可用。副本升级失败时直接终止，不覆盖原件。
                connect(copy).close()
                checkRows(copy, backup)
                for (db in listOf(file, copy)) {
                    for (suffix in listOf("-wal", "-journal", "-shm")) {
                        check(!Files.exists(db.resolveSibling("${db.fileName}$suffix"))) { "数据库仍在使用中" }
                    }
                }
                val pending = Files.writeString(dir.resolve("pending"), key)
                Files.move(pending, marker, ATOMIC_MOVE)
                try {
                    Files.move(copy, file, ATOMIC_MOVE, REPLACE_EXISTING)
                    checkRows(file, backup)
                    val opened = connect(file)
                    try { Files.delete(marker) } catch (failure: Throwable) {
                        opened.close()
                        throw failure
                    }
                    return opened
                } catch (failure: Throwable) {
                    recover()
                    throw failure
                }
            }
        }
    }
}
