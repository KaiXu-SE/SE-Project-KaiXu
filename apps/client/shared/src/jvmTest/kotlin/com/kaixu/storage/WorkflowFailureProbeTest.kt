package com.kaixu.storage

import kotlin.test.Test
import kotlin.test.fail

// T03 临时负向验收，仅用于草稿 PR 的失败报告与跨作业隔离检查。
class WorkflowFailureProbeTest {
    @Test fun expectedFailureForIssue124() {
        fail("Expected T03 probe failure for #124")
    }
}
