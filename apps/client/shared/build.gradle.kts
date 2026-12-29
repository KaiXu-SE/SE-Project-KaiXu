plugins {
    kotlin("multiplatform")
    id("com.google.devtools.ksp")
    id("androidx.room")
}

kotlin {
    jvmToolchain(21)
    jvm()
    sourceSets {
        commonMain.dependencies {
            implementation("org.jetbrains.kotlinx:kotlinx-serialization-json:1.8.1")
            api("androidx.room:room-runtime:2.8.4")
            implementation("androidx.sqlite:sqlite-bundled:2.6.2")
            implementation("org.jetbrains.kotlinx:kotlinx-coroutines-core:1.10.2")
        }
        jvmTest.dependencies { implementation(kotlin("test")) }
    }
}

dependencies {
    add("kspJvm", "androidx.room:room-compiler:2.8.4")
    add("kspJvmTest", "androidx.room:room-compiler:2.8.4")
}
room { schemaDirectory(layout.projectDirectory.dir("schemas").asFile.path) }
