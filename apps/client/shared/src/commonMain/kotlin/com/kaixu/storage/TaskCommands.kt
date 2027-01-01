package com.kaixu.storage

/** 完成任务时对操作者本人未来计划中（PLANNED）工作时段的处理策略。 */
enum class FutureSessionPolicy {
    KEEP_FUTURE,
    CANCEL_FUTURE,
}

sealed interface CompleteTaskResult {
    data class Completed(
        val task: TaskEntity,
        val shortenedCount: Int = 0,
        val retainedFutureCount: Int = 0,
        val cancelledFutureCount: Int = 0,
    ) : CompleteTaskResult

    data class NeedsFutureSessionDecision(
        val task: TaskEntity,
        val running: List<WorkSessionEntity>,
        val futureSessions: List<WorkSessionEntity>,
        val refreshed: Boolean = false,
        val focus: FocusSessionEntity? = null,
    ) : CompleteTaskResult
}
