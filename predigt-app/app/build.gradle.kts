plugins {
    id("com.android.application")
}

android {
    namespace = "de.predigt.app"
    compileSdk = 35

    defaultConfig {
        applicationId = "de.predigt.app"
        minSdk = 26
        targetSdk = 35
        versionCode = 5
        versionName = "1.2.1"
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

    testOptions {
        unitTests.isIncludeAndroidResources = true
        unitTests.all {
            // Robolectric lädt android-all selbst nach – ebenfalls über den Spiegel
            it.systemProperty("robolectric.dependency.repo.url",
                "https://maven-central.storage-download.googleapis.com/maven2/")
        }
    }

    packaging {
        resources {
            excludes += listOf(
                "META-INF/DEPENDENCIES", "META-INF/LICENSE*", "META-INF/NOTICE*",
                "META-INF/*.kotlin_module", "META-INF/versions/9/OSGI-INF/MANIFEST.MF"
            )
        }
    }
}

dependencies {
    implementation("com.anthropic:anthropic-java:3.16.0")
    implementation("androidx.core:core:1.13.1")
    // Texterkennung auf dem Gerät (kostenlos; Modell kommt über Google-Play-Dienste, App bleibt klein)
    implementation("com.google.android.gms:play-services-mlkit-text-recognition:19.0.1")

    testImplementation("junit:junit:4.13.2")
    testImplementation("org.robolectric:robolectric:4.14.1")
    testImplementation("androidx.test:core:1.6.1")
}
