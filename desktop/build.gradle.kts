plugins {
    kotlin("jvm") version "2.4.21"
    application
}

group = "com.example.desktop"
version = (System.getenv("APP_VERSION_NAME")?.takeIf { it.isNotBlank() } ?: "1.6.0")

val lwjglVersion = "3.3.6"
val osName = System.getProperty("os.name").lowercase()
val lwjglNatives = when {
    osName.contains("win") -> "natives-windows"
    osName.contains("mac") && System.getProperty("os.arch").contains("aarch64") -> "natives-macos-arm64"
    osName.contains("mac") -> "natives-macos"
    else -> "natives-linux"
}

java {
    sourceCompatibility = JavaVersion.VERSION_17
    targetCompatibility = JavaVersion.VERSION_17
}

kotlin {
    compilerOptions {
        jvmTarget.set(org.jetbrains.kotlin.gradle.dsl.JvmTarget.JVM_17)
    }
}

sourceSets {
    main {
        // Reuse the EXACT game engine source files directly from the Android module
        // so every car, track, shader, physics, and combat update stays automatically in sync!
        kotlin.srcDir("src/main/kotlin")
        kotlin.srcDir(file("../app/src/main/java"))
        kotlin.include(
            // Desktop entry point, audio, HUD, and minimal Android/GL shims
            "android/**",
            "javax/**",
            "com/example/desktop/**",
            // Shared pure-Kotlin math, models & procedural 3D geometry
            "com/example/showroom/engine/math/**",
            "com/example/showroom/engine/model/**",
            "com/example/showroom/engine/geometry/**",
            // Shared OpenGL ES 2.0 renderers (mapped to desktop OpenGL via android.opengl shims)
            "com/example/showroom/engine/gl/GlMeshBuffer.kt",
            "com/example/showroom/engine/gl/ShaderProgram.kt",
            "com/example/showroom/engine/gl/ShowroomRenderer.kt",
            // Shared track, physics & Combat Road engine
            "com/example/showroom/engine/race/TrackDefinitionsA.kt",
            "com/example/showroom/engine/race/TrackDefinitionsB.kt",
            "com/example/showroom/engine/race/TrackCatalog.kt",
            "com/example/showroom/engine/race/Trees9Catalog.kt",
            "com/example/showroom/engine/race/TrackPropsBuilder.kt",
            "com/example/showroom/engine/race/TrackBiomeStructures.kt",
            "com/example/showroom/engine/race/InterlagosTrack.kt",
            "com/example/showroom/engine/race/TrackMeshGenerator.kt",
            "com/example/showroom/engine/race/AiPilotRoster.kt",
            "com/example/showroom/engine/race/RaceAiController.kt",
            "com/example/showroom/engine/race/RacePhysicsEngine.kt",
            "com/example/showroom/engine/race/CombatModels.kt",
            "com/example/showroom/engine/race/CombatEngine.kt",
            "com/example/showroom/engine/race/CombatEffects3D.kt",
            "com/example/showroom/engine/race/RaceRenderer.kt",
            // Shared pure-Kotlin isolated scene lifecycle manager
            "com/example/showroom/engine/scene/GameScene.kt",
            "com/example/showroom/engine/scene/SceneManager.kt"
        )
        // Reuse the exact same 7 .ogg SFX files from Android res/raw/
        resources.srcDir(file("../app/src/main/res/raw"))
    }
}

dependencies {
    implementation(platform("org.lwjgl:lwjgl-bom:$lwjglVersion"))
    implementation("org.lwjgl:lwjgl")
    implementation("org.lwjgl:lwjgl-glfw")
    implementation("org.lwjgl:lwjgl-opengl")
    implementation("org.lwjgl:lwjgl-openal")
    implementation("org.lwjgl:lwjgl-stb")

    runtimeOnly("org.lwjgl:lwjgl::$lwjglNatives")
    runtimeOnly("org.lwjgl:lwjgl-glfw::$lwjglNatives")
    runtimeOnly("org.lwjgl:lwjgl-opengl::$lwjglNatives")
    runtimeOnly("org.lwjgl:lwjgl-openal::$lwjglNatives")
    runtimeOnly("org.lwjgl:lwjgl-stb::$lwjglNatives")
}

application {
    mainClass.set("com.example.desktop.MainKt")
}

tasks.named<Jar>("jar") {
    archiveBaseName.set("combat-road-2-super-desktop")
    archiveVersion.set("")
    manifest {
        attributes["Main-Class"] = "com.example.desktop.MainKt"
    }
}

// Collect main jar + all runtime dependencies into build/jpackage-input for jpackage (.exe)
tasks.register<Copy>("prepareJpackageInput") {
    dependsOn("jar")
    into(layout.buildDirectory.dir("jpackage-input"))
    from(tasks.named("jar"))
    from(configurations.runtimeClasspath)
    doFirst {
        delete(layout.buildDirectory.dir("jpackage-input"))
    }
}
