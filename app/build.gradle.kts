plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
    id("org.jetbrains.kotlin.plugin.compose")
    id("org.jetbrains.kotlin.plugin.parcelize")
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
            // Si falta el archivo de propiedades, se usa la debug para builds locales.
            val releaseProps = File("release-signing.properties")
            signingConfig = if (releaseProps.exists()) {
                signingConfigs.create("release").apply {
                    val props = mutableMapOf<String, String>()
                    releaseProps.readLines().forEach { line ->
                        val trimmed = line.trim()
                        if (trimmed.isNotEmpty() && trimmed.contains("=") && !trimmed.startsWith("#")) {
                            val (key, value) = trimmed.split("=", limit = 2)
                            props[key.trim()] = value.trim()
                        }
                    }
                    storeFile = File(props["storeFile"] ?: "")
                    storePassword = props["storePassword"] ?: ""
                    keyAlias = props["keyAlias"] ?: ""
                    keyPassword = props["keyPassword"] ?: ""
                }
            } else {
                signingConfigs.getByName("debug")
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
    val ytdlVersion = "0.17.2"
    implementation("io.github.junkfood02.youtubedl-android:library:$ytdlVersion")
    implementation("io.github.junkfood02.youtubedl-android:ffmpeg:$ytdlVersion")
    implementation("io.github.junkfood02.youtubedl-android:aria2c:$ytdlVersion")

    // WorkManager para actualizaciones en segundo plano del binario de yt-dlp.
    implementation("androidx.work:work-runtime-ktx:2.9.0")

    // TODO: NewPipeExtractor se añadirá aquí cuando la versión esté disponible en JitPack.
    // implementation("com.github.NewPipeExtractor.NewPipeExtractor:NewPipeExtractor:VERSION")
}
