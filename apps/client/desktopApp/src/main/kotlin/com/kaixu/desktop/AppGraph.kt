package com.kaixu.desktop

import com.kaixu.storage.GuestStore
import com.kaixu.storage.guestDatabasePath
import java.nio.file.Path

class AppGraph private constructor(val guest: GuestStore) : AutoCloseable {
    override fun close() = guest.close()

    companion object {
        suspend fun open(
            path: Path = guestDatabasePath(dataRoot = System.getenv("KAIXU_DATA_ROOT")),
        ) = AppGraph(GuestStore.open(path))
    }
}
