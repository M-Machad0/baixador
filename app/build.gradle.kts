import org.jetbrains.kotlin.gradle.dsl.JvmTarget

plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
    id("org.jetbrains.kotlin.plugin.compose")
}

android {
    namespace = "app.baixador"
    compileSdk = 35

    defaultConfig {
        applicationId = "app.baixador"
        minSdk = 29
        targetSdk = 35
        // Cada build do GitHub Actions ganha um número maior, para o celular aceitar a atualização.
        versionCode = (System.getenv("GITHUB_RUN_NUMBER") ?: "1").toInt()
        versionName = "1.0.${System.getenv("GITHUB_RUN_NUMBER") ?: "0"}"

        // S24 Ultra e S25 Ultra são arm64; gerar só essa arquitetura deixa o APK bem menor.
        ndk { abiFilters += listOf("arm64-v8a") }
    }

    signingConfigs {
        // Chave fixa guardada no repositório: assim cada APK novo instala por cima do anterior.
        create("fixed") {
            storeFile = file("baixador.keystore")
            storePassword = "baixador"
            keyAlias = "baixador"
            keyPassword = "baixador"
        }
    }

    buildTypes {
        release {
            // Sem R8: a biblioteca usa Jackson por reflexão e minificar quebraria a leitura dos formatos.
            isMinifyEnabled = false
            signingConfig = signingConfigs.getByName("fixed")
        }
        debug {
            signingConfig = signingConfigs.getByName("fixed")
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }

    buildFeatures { compose = true }

    packaging {
        // O yt-dlp/python/ffmpeg rodam como executáveis extraídos da pasta de libs nativas.
        jniLibs { useLegacyPackaging = true }
        resources { excludes += "/META-INF/{AL2.0,LGPL2.1,DEPENDENCIES,LICENSE*,NOTICE*}" }
    }
}

kotlin {
    compilerOptions { jvmTarget.set(JvmTarget.JVM_17) }
}

dependencies {
    val ytdl = "0.18.1"
    implementation("io.github.junkfood02.youtubedl-android:library:$ytdl")
    implementation("io.github.junkfood02.youtubedl-android:ffmpeg:$ytdl")

    implementation(platform("androidx.compose:compose-bom:2025.04.00"))
    implementation("androidx.compose.ui:ui")
    implementation("androidx.compose.material3:material3")
    implementation("androidx.activity:activity-compose:1.10.1")
    implementation("androidx.core:core-ktx:1.15.0")
    implementation("androidx.lifecycle:lifecycle-viewmodel-compose:2.8.7")
    implementation("androidx.lifecycle:lifecycle-runtime-compose:2.8.7")
    implementation("org.jetbrains.kotlinx:kotlinx-coroutines-android:1.10.1")
    implementation("io.coil-kt:coil-compose:2.7.0")
}
