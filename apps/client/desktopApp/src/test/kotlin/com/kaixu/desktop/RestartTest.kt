package com.kaixu.desktop

import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import java.nio.file.Files
import java.nio.file.Path
import java.util.concurrent.TimeUnit
import kotlin.io.path.createTempDirectory
import kotlin.test.*

class RestartTest {
    @Test
    fun twoLaunchesShareOnlyTheSelectedGuestDirectory() {
        val root = createTempDirectory("KaiXu 访客 ")
        try {
            val written = launch(root, "write")
            assertTrue(Files.isRegularFile(root.resolve("KaiXu/local/kaixu.db")))
            assertEquals(written, launch(root, "read"))
            launch(root.resolve("other"), "empty")
        } finally {
            assertTrue(root.toFile().deleteRecursively())
        }
    }

    private fun launch(root: Path, action: String): String {
        Files.createDirectories(root)
        val output = root.resolve("$action.log")
        val process = ProcessBuilder(
            Path.of(System.getProperty("java.home"), "bin", "java").toString(),
            "-Dstdout.encoding=UTF-8", "-Dstderr.encoding=UTF-8", "-cp", System.getProperty("probe.classpath"),
            GuestProbe::class.java.name, action,
        ).apply {
            environment().remove("KAIXU_DATA_ROOT")
            environment()["LOCALAPPDATA"] = root.toString()
            redirectErrorStream(true)
            redirectOutput(output.toFile())
        }.start()
        if (!process.waitFor(40, TimeUnit.SECONDS)) {
            process.destroyForcibly().waitFor()
            fail("访客进程未退出")
        }
        val log = Files.readString(output)
        assertEquals(0, process.exitValue(), log)
        return log.lineSequence().single { it.startsWith("RESULT ") }
    }
}

object GuestProbe {
    @JvmStatic
    fun main(args: Array<String>) = runBlocking {
        AppGraph.open().use { graph ->
            val store = graph.guest
            val records = store.tasks.first()
            val row = when (args.single()) {
                "write" -> {
                    check(records.isEmpty())
                    store.addTask("离线记录")
                }
                "read" -> records.single()
                else -> {
                    check(records.isEmpty())
                    null
                }
            }
            println("RESULT ${store.path} $row")
        }
    }
}
