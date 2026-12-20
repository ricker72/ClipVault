plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
    id("org.jetbrains.kotlin.plugin.compose")
    id("org.jetbrains.kotlin.plugin.parcelize")
    id("com.google.devtools.ksp")
}

android {
    namespace = "io.github.ricker72.clipvault"
    compileSdk = 35

    defaultConfig {
        applicationId = "io.github.ricker72.clipvault"
        minSdk = 24
        targetSdk = 35
        versionCode = 6
        versionName = "2.4"

        ndk {
            abiFilters += listOf("armeabi-v7a", "arm64-v8a", "x86_64")
        }

        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
        vectorDrawables {
            useSupportLibrary = true
        }
    }

    buildTypes {
        release {
            isMinifyEnabled = false
            // Firma de release con keystore propio. Lee release-signing.properties
            // (no versionada): storeFile, storePassword, keyAlias, keyPassword.
            // Genera el keystore con:
            //   keytool -genkeypair -v -keystore release-keystore.jks
            //       -alias clipvault-release -keyalg RSA -keysize 2048 -validity 10000
            // La variante release nunca debe producir un APK firmado con debug.
            val releaseProps = File("release-signing.properties")
            val releaseRequested = gradle.startParameter.taskNames.any { it.contains("release", ignoreCase = true) }
            if (!releaseProps.exists() && releaseRequested) {
                error("Missing release-signing.properties. Configure production signing before assembling release.")
            }
            signingConfig = signingConfigs.create("release").apply {
                val props = mutableMapOf<String, String>()
                if (releaseProps.exists()) releaseProps.readLines().forEach { line ->
                    val trimmed = line.trim()
                    if (trimmed.isNotEmpty() && trimmed.contains("=") && !trimmed.startsWith("#")) {
                        val (key, value) = trimmed.split("=", limit = 2)
                        props[key.trim()] = value.trim()
                    }
                }
                val required = listOf("storeFile", "storePassword", "keyAlias", "keyPassword")
                if (releaseRequested) require(required.all { !props[it].isNullOrBlank() }) {
                    "release-signing.properties must define storeFile, storePassword, keyAlias and keyPassword."
                }
                if (required.all { !props[it].isNullOrBlank() }) {
                    val keystore = File(props.getValue("storeFile"))
                    if (releaseRequested) require(keystore.exists()) { "Release keystore does not exist: ${keystore.absolutePath}" }
                    storeFile = keystore
                    storePassword = props.getValue("storePassword")
                    keyAlias = props.getValue("keyAlias")
                    keyPassword = props.getValue("keyPassword")
                }
            }
            proguardFiles(
                getDefaultProguardFile("proguard-android-optimize.txt"),
                "proguard-rules.pro"
            )
        }
    }

    bundle {
        density {
            enableSplit = true
        }
        abi {
            enableSplit = true
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }

    kotlinOptions {
        jvmTarget = "17"
    }

    buildFeatures {
        compose = true
    }

    // Android framework calls are stubbed in local JVM tests; return safe defaults
    // so pure Kotlin logic tests can execute without a device or Robolectric.
    testOptions {
        unitTests.isReturnDefaultValues = true
    }

    packaging {
        resources {
            excludes += "/META-INF/{AL2.0,LGPL2.1}"
        }
        jniLibs {
            useLegacyPackaging = true
        }
    }

    applicationVariants.all {
        outputs.all {
            if (buildType.name == "release") {
                (this as com.android.build.gradle.internal.api.BaseVariantOutputImpl)
                    .outputFileName = "clipvault.apk"
            }
        }
    }
}

tasks.withType<Test>().configureEach {
    // El smoke test de red real solo se activa con CLIPVAULT_SMOKE=true.
    systemProperty("clipvault.smoke", System.getenv("CLIPVAULT_SMOKE") ?: "false")
}

dependencies {
    val composeBom = platform("androidx.compose:compose-bom:2024.10.01")
    implementation(composeBom)
    androidTestImplementation(composeBom)

    implementation("androidx.core:core-ktx:1.15.0")
    implementation("androidx.lifecycle:lifecycle-runtime-ktx:2.8.7")
    implementation("androidx.lifecycle:lifecycle-runtime-compose:2.8.7")
    implementation("androidx.activity:activity-compose:1.9.3")
    implementation("androidx.biometric:biometric:1.1.0")

    implementation("androidx.compose.ui:ui")
    implementation("androidx.compose.ui:ui-graphics")
    implementation("androidx.compose.ui:ui-tooling-preview")
    // `LazyColumn`/`items` de la biblioteca; se declara explícito en vez de
    // depender de que material3 lo arrastre de forma transitiva.
    implementation("androidx.compose.foundation:foundation")
    implementation("androidx.compose.material3:material3")
    implementation("androidx.compose.material:material-icons-extended")

    implementation("io.coil-kt:coil-compose:2.6.0")

    debugImplementation("androidx.compose.ui:ui-tooling")
    debugImplementation("androidx.compose.ui:ui-test-manifest")

    testImplementation("junit:junit:4.13.2")
    testImplementation("com.squareup.okhttp3:mockwebserver:4.12.0")

    androidTestImplementation("junit:junit:4.13.2")
    androidTestImplementation("androidx.test:runner:1.6.2")
    androidTestImplementation("androidx.test.ext:junit:1.2.1")
    androidTestImplementation("androidx.compose.ui:ui-test-junit4")

    // yt-dlp para Android + FFmpeg + aria2c (junkfood02 fork, mantenido activamente).
    // Aumenta ~40-60 MB por ABI; los splits de ABI ya están configurados arriba.
    val ytdlVersion = "0.18.1"
    implementation("io.github.junkfood02.youtubedl-android:library:$ytdlVersion")
    implementation("io.github.junkfood02.youtubedl-android:ffmpeg:$ytdlVersion")
    implementation("io.github.junkfood02.youtubedl-android:aria2c:$ytdlVersion")

    // WorkManager para actualizaciones en segundo plano del binario de yt-dlp.
    implementation("androidx.work:work-runtime-ktx:2.9.0")

    implementation("androidx.room:room-runtime:2.6.1")
    implementation("androidx.room:room-ktx:2.6.1")
    ksp("androidx.room:room-compiler:2.6.1")

    // Media3 ExoPlayer for video playback with subtitle overlay
    val exoPlayerVersion = "1.5.1"
    implementation("androidx.media3:media3-exoplayer:$exoPlayerVersion")
    implementation("androidx.media3:media3-ui:$exoPlayerVersion")
    implementation("androidx.media3:media3-common:$exoPlayerVersion")

    // TODO: NewPipeExtractor se añadirá aquí cuando la versión esté disponible en JitPack.
    // implementation("com.github.NewPipeExtractor.NewPipeExtractor:NewPipeExtractor:VERSION")
}

ksp {
    arg("room.schemaLocation", "$projectDir/schemas")
    arg("room.generateKotlin", "true")
}
