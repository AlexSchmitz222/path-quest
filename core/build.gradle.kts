// SPDX-License-Identifier: PolyForm-Noncommercial-1.0.0
plugins {
    kotlin("jvm")
}

kotlin {
    jvmToolchain(21)
}

dependencies {
    testImplementation(kotlin("test"))
}

tasks.test {
    useJUnitPlatform()
}

// ./gradlew -q :core:matchReport -PreportArgs="DIR 09162 100 walk 42" drives simulated tracks through real road files.
tasks.register<JavaExec>("matchReport") {
    classpath = sourceSets["test"].runtimeClasspath
    mainClass.set("io.github.alexschmitz222.pathquest.core.MatchReportKt")
    args((project.findProperty("reportArgs") as String? ?: "").split(" ").filter { it.isNotEmpty() })
}

// tools/build.sh roads DIR reads the road data of a country the way the app does; tools/roads/release.py asks for it.
tasks.register<JavaExec>("readRoads") {
    classpath = sourceSets["test"].runtimeClasspath
    mainClass.set("io.github.alexschmitz222.pathquest.core.ReadRoadsKt")
    maxHeapSize = "4g"
    args(listOfNotNull(project.findProperty("roads") as String?))
}

// ./gradlew -q :core:guessReport -PreportArgs="DIR 09162+09184 30" compares automatic recordings with the movement chosen by hand.
tasks.register<JavaExec>("guessReport") {
    classpath = sourceSets["test"].runtimeClasspath
    mainClass.set("io.github.alexschmitz222.pathquest.core.GuessReportKt")
    maxHeapSize = "8g"
    args((project.findProperty("reportArgs") as String? ?: "").split(" ").filter { it.isNotEmpty() })
}

// ./gradlew -q :core:autoStartReport -PreportArgs="400 42" shows how soon automatic recordings begin, and what that costs.
tasks.register<JavaExec>("autoStartReport") {
    classpath = sourceSets["test"].runtimeClasspath
    mainClass.set("io.github.alexschmitz222.pathquest.core.AutoStartReportKt")
    args((project.findProperty("reportArgs") as String? ?: "").split(" ").filter { it.isNotEmpty() })
}

// ./gradlew -q :core:journeyGpx -PreportArgs="DIR 09182 walk 1500 5 FILE.gpx" writes a simulated journey as GPX.
tasks.register<JavaExec>("journeyGpx") {
    classpath = sourceSets["test"].runtimeClasspath
    mainClass.set("io.github.alexschmitz222.pathquest.core.JourneyGpxKt")
    args((project.findProperty("reportArgs") as String? ?: "").split(" ").filter { it.isNotEmpty() })
}

// ./gradlew -q :core:soundFiles writes every sound as a WAV file to build/sounds.
tasks.register<JavaExec>("soundFiles") {
    classpath = sourceSets["test"].runtimeClasspath
    mainClass.set("io.github.alexschmitz222.pathquest.core.SoundFilesKt")
    args(rootProject.layout.buildDirectory.dir("sounds").get().asFile.path)
}
