import java.net.URI
import java.util.zip.ZipInputStream

plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
}

// Das Erkennungsmodell (NudeNet 320n, MIT-Lizenz) wird beim ersten Build aus dem
// offiziellen PyPI-Paket geladen, damit keine 12-MB-Binärdatei im Repo liegen muss.
val modelDir = layout.buildDirectory.dir("generated/model-assets")
val nudenetWheel =
    "https://files.pythonhosted.org/packages/1c/ee/1aa02d44ba958cc77e16ff1e41a0aac5e721037db7bf62b9c9d124917f87/nudenet-3.4.2-py3-none-any.whl"

val fetchModel by tasks.registering {
    description = "Lädt das NudeNet-Modell (320n.onnx) in die App-Assets."
    val out = modelDir.map { it.file("320n.onnx") }
    outputs.file(out)
    doLast {
        val target = out.get().asFile
        if (target.exists() && target.length() > 1_000_000) return@doLast
        target.parentFile.mkdirs()
        URI(nudenetWheel).toURL().openStream().use { raw ->
            ZipInputStream(raw).use { zip ->
                while (true) {
                    val entry = zip.nextEntry ?: break
                    if (entry.name.endsWith("320n.onnx")) {
                        target.outputStream().use { zip.copyTo(it) }
                        return@doLast
                    }
                }
            }
        }
        throw GradleException("320n.onnx wurde im NudeNet-Paket nicht gefunden")
    }
}

android {
    namespace = "de.klarsicht.app"
    compileSdk = 35

    defaultConfig {
        applicationId = "de.klarsicht.app"
        minSdk = 30 // Android 11: nötig für Screenshots über die Bedienungshilfe
        targetSdk = 35
        versionCode = 15
        versionName = "1.5.0"
        ndk { abiFilters += listOf("arm64-v8a", "armeabi-v7a", "x86_64") }
    }

    buildTypes {
        release {
            isMinifyEnabled = false
            // Signiert mit dem Debug-Schlüssel, damit die APK ohne eigenen Keystore
            // direkt installierbar ist. Für eine Store-Veröffentlichung ersetzen.
            signingConfig = signingConfigs.getByName("debug")
        }
    }

    sourceSets["main"].assets.srcDirs("src/main/assets", "../../shared", modelDir)

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
    androidResources { noCompress += "onnx" }
    buildFeatures { buildConfig = true }
}

kotlin { compilerOptions { jvmTarget.set(org.jetbrains.kotlin.gradle.dsl.JvmTarget.JVM_17) } }

tasks.named("preBuild") { dependsOn(fetchModel) }

dependencies {
    implementation("androidx.core:core-ktx:1.15.0")
    implementation("androidx.appcompat:appcompat:1.7.0")
    implementation("com.google.android.material:material:1.12.0")
    implementation("androidx.preference:preference-ktx:1.2.1")
    implementation("com.microsoft.onnxruntime:onnxruntime-android:1.22.0")
    testImplementation("junit:junit:4.13.2")
}
