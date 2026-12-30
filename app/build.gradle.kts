plugins {
    id("com.android.application") version "8.13.2"
    id("org.jetbrains.kotlin.android") version "2.2.21"
    id("org.jetbrains.kotlin.plugin.compose") version "2.2.21"
    id("org.jetbrains.kotlin.kapt") version "2.2.21"
}
android {
    namespace = "org.qurancompanion"
    compileSdk = 36

    defaultConfig {
        applicationId = "org.qurancompanion"
        minSdk = 24
        targetSdk = 36
        versionCode = 8
        versionName = "0.8.0"
    }
    buildFeatures { compose = true }
    compileOptions {
        isCoreLibraryDesugaringEnabled = true
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
    testOptions.unitTests.isIncludeAndroidResources = true
}
kotlin { jvmToolchain(17) }

kapt {
    arguments { arg("room.schemaLocation", "$projectDir/schemas") }
}

dependencies {
    coreLibraryDesugaring("com.android.tools:desugar_jdk_libs:2.1.5")
    implementation(platform("androidx.compose:compose-bom:2025.10.01"))
    implementation("androidx.activity:activity-compose:1.11.0")
    implementation("androidx.compose.material3:material3")
    implementation("androidx.datastore:datastore-preferences:1.1.7")
    implementation("androidx.lifecycle:lifecycle-runtime-compose:2.9.4")
    implementation("androidx.lifecycle:lifecycle-viewmodel-ktx:2.9.4")
    implementation("androidx.room:room-runtime:2.8.4")
    kapt("androidx.room:room-compiler:2.8.4")
    testImplementation("junit:junit:4.13.2")
    testImplementation("org.robolectric:robolectric:4.16.1")
}

val mushafDir = layout.buildDirectory.dir("generated/mushaf")
val prepareMushaf by tasks.registering(Exec::class) {
    val script = file("prepare_mushaf.py")
    inputs.file(script)
    inputs.dir("src/main/assets/phones")
    inputs.dir("src/main/assets/tafsir")
    outputs.dir(mushafDir)
    commandLine("python3", script.absolutePath, mushafDir.get().asFile.absolutePath)
}
android.sourceSets.getByName("main").assets.srcDir(mushafDir)
tasks.named("preBuild").configure { dependsOn(prepareMushaf) }

tasks.withType<org.gradle.api.tasks.testing.Test>().configureEach {
    systemProperty("robolectric.dependency.repo.url", "https://repo.maven.apache.org/maven2")
    testLogging {
        exceptionFormat = org.gradle.api.tasks.testing.logging.TestExceptionFormat.FULL
        events("passed", "failed", "skipped")
    }
}

val speechDir = layout.buildDirectory.dir("generated/speech")
val prepareSpeech by tasks.registering(Exec::class) {
    inputs.files("prepare_speech.sh", "../scripts/fetch_zipformer.sh")
    outputs.dir(speechDir)
    commandLine("bash", file("prepare_speech.sh").absolutePath)
}
android.sourceSets.getByName("main").assets.srcDir(speechDir.map { it.dir("assets") })
android.androidResources.noCompress += "onnx"
dependencies {
    implementation(files(speechDir.map { it.file("sherpa.aar") }).builtBy(prepareSpeech))
}
tasks.named("preBuild").configure { dependsOn(prepareSpeech) }
