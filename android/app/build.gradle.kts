plugins {
    id("com.android.application")
}

android {
    namespace = "de.codeschule.app"
    compileSdk = 35

    defaultConfig {
        applicationId = "de.codeschule.app"
        minSdk = 24
        targetSdk = 35
        versionCode = 2
        versionName = "2.0"
    }

    buildTypes {
        release {
            isMinifyEnabled = false
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }

    // Die Web-App (Ordner ../web) wird beim Bauen als Asset "www" in die App gepackt.
    sourceSets["main"].assets.srcDir(layout.buildDirectory.dir("generated/webassets"))

    androidResources {
        // .wasm, .zip usw. nicht nochmal komprimieren (schnelleres Laden)
        noCompress += listOf("wasm", "zip", "json", "js")
    }
}

val copyWeb by tasks.registering(Sync::class) {
    description = "Kopiert die Web-App in die Android-Assets"
    from(rootProject.file("../web"))
    into(layout.buildDirectory.dir("generated/webassets/www"))
    exclude("sw.js")
    doFirst {
        if (!rootProject.file("../web/vendor/pyodide/pyodide.asm.wasm").exists()) {
            logger.warn("WARNUNG: web/vendor/pyodide fehlt – Python braucht dann Internet. Vorher tools/fetch-pyodide.sh ausführen.")
        }
    }
}
tasks.named("preBuild") { dependsOn(copyWeb) }

dependencies {
    implementation("androidx.webkit:webkit:1.12.1")
}
