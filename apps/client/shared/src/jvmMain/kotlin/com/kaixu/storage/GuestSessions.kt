package com.kaixu.storage

import java.util.UUID

/** 访客工作时段存储。时间为 UTC 毫秒，查询区间为 [start, end)。 */
class GuestSessions internal constructor(private val dao: WorkSessionDao) {
    suspend fun forTask(taskId: String) = dao.listByOwnerAndTask("guest", taskId)

    suspend fun inRange(start: Long, end: Long) = dao.listInRange("guest", start, end)

    suspend fun add(taskId: String, start: Long, end: Long) =
        dao.addGuest(UUID.randomUUID().toString(), taskId, start, end, System.currentTimeMillis())

    suspend fun move(row: WorkSessionEntity, start: Long, end: Long) =
        dao.moveGuest(row, start, end, System.currentTimeMillis())

    suspend fun cancel(row: WorkSessionEntity) {
        check(dao.cancelGuest(row.id, row.localRevision, System.currentTimeMillis()) == 1) {
            "时段已变化或不可取消"
        }
    }
}
