package com.kaixu.storage

import androidx.room.Database
import androidx.room.RoomDatabase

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
    ],
    version = 1,
    exportSchema = true,
)
abstract class KaiXuDatabase : RoomDatabase() {
    abstract fun workSessionMilestoneDao(): WorkSessionMilestoneDao
    abstract fun taskSessionDao(): TaskSessionDao
    abstract fun taskDao(): TaskDao
    abstract fun workspaceDao(): WorkspaceDao
    abstract fun fixedEventDao(): FixedEventDao
    abstract fun workSessionDao(): WorkSessionDao
    abstract fun resourceDao(): ResourceDao
    abstract fun focusSessionDao(): FocusSessionDao
    abstract fun focusSegmentDao(): FocusSegmentDao
    abstract fun syncDao(): SyncDao
    abstract fun weeklyRoutineDao(): WeeklyRoutineDao
}
