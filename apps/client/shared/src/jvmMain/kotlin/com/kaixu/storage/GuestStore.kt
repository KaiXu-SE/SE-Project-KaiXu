package com.kaixu.storage

import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.sqlite.SQLiteConnection
import androidx.sqlite.SQLiteDriver
import androidx.sqlite.driver.bundled.BundledSQLiteDriver
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.nio.file.Files
import java.nio.file.Path
import java.util.UUID
import java.time.ZoneId

fun guestDatabasePath(
    localAppData: String? = System.getenv("LOCALAPPDATA"),
    home: Path = Path.of(System.getProperty("user.home")),
    dataRoot: String? = null,
): Path {
    if (!dataRoot.isNullOrBlank()) {
        val root = Path.of(dataRoot)
        require(root.isAbsolute) { "KAIXU_DATA_ROOT 必须是绝对路径" }
        return root.resolve("local/kaixu.db").normalize()
    }
    val base = localAppData?.takeIf { it.isNotBlank() }?.let { Path.of(it) }
        ?: home.resolve(".local/share")
    return base.resolve("KaiXu/local/kaixu.db").toAbsolutePath().normalize()
}

// Room 首次配置失败时，连接尚未归入连接池。显式释放它，避免 Windows 锁住原库。
internal class OpeningDriver : SQLiteDriver {
    private val bundled = BundledSQLiteDriver()
    @Volatile private var ready = false
    @Volatile private var opening: SQLiteConnection? = null

    override fun open(fileName: String): SQLiteConnection = bundled.open(fileName).also {
        if (!ready) opening = it
    }

    suspend fun <T : RoomDatabase> initialize(db: T, verify: suspend (T) -> Unit): T {
        try {
            verify(db)
            ready = true
            return db
        } catch (failure: Throwable) {
            db.close()
            opening?.close()
            throw failure
        } finally {
            opening = null
        }
    }
}

class GuestStore private constructor(
    val path: Path,
    internal val database: KaiXuDatabase,
) : AutoCloseable {
    val tasks = database.taskDao().observe()
    val sessions = GuestSessions(database)

    suspend fun addTask(title: String): TaskEntity {
        val text = title.trim()
        require(text.length in 1..120)
        val now = System.currentTimeMillis()
        val task = TaskEntity(
            id = UUID.randomUUID().toString(),
            title = text,
            createdAt = now,
            updatedAt = now,
        )
        database.taskDao().insert(task)
        return task
    }

    override fun close() = database.close()

    companion object {
        suspend fun open(
            path: Path = guestDatabasePath(),
            verifiedSeriesZones: Map<String, ZoneId> = emptyMap(),
        ): GuestStore = withContext(Dispatchers.IO) {
            val file = path.toAbsolutePath().normalize()
            Files.createDirectories(file.parent)
            GuestStore(file, GuestUpgrade(file).open { target -> openRoom(target, verifiedSeriesZones) })
        }

        private suspend fun openRoom(file: Path, verified: Map<String, ZoneId>): KaiXuDatabase {
            val driver = OpeningDriver()
            val db = Room.databaseBuilder<KaiXuDatabase>(name = file.toString())
                .setDriver(driver)
                .addMigrations(SeriesTimezoneMigration(verified))
                .build()
            // Room 延迟打开数据库。在显示主界面前触发建表与结构验证。
            return driver.initialize(db) { it.syncDao().operationCount() }
        }
    }
}
