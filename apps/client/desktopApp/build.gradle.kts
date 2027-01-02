import org.jetbrains.compose.desktop.application.dsl.TargetFormat

plugins {
    kotlin("jvm")
    kotlin("plugin.compose")
    id("org.jetbrains.compose")
}

kotlin { jvmToolchain(21) }

dependencies {
    implementation(project(":shared"))
    implementation(compose.desktop.currentOs)
    implementation(compose.material3)
    implementation("org.jetbrains.kotlinx:kotlinx-coroutines-swing:1.10.2")
    testImplementation(kotlin("test"))
    testImplementation("androidx.sqlite:sqlite-bundled:2.6.2")
}

tasks.test {
    systemProperty("probe.classpath", classpath.asPath)
}

compose.desktop {
    application {
        mainClass = "com.kaixu.desktop.MainKt"
        nativeDistributions {
            targetFormats(TargetFormat.Msi)
            packageName = "KaiXu"
            packageVersion = "0.1.0"
            modules("java.sql", "jdk.unsupported", "java.management")
            windows {
                perUserInstall = true
                shortcut = true
                upgradeUuid = "b3ad58e9-9953-4e4f-a62b-b27bb1123efd"
            }
        }
    }
}
