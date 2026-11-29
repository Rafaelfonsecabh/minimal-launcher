plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
}

android {
    namespace = "dev.minimal.launcher"
    compileSdk = 35

    defaultConfig {
        applicationId = "dev.minimal.launcher"
        minSdk = 26
        targetSdk = 35
        versionCode = 6
        versionName = "1.5"
    }

    // Chave de assinatura: vem de variáveis de ambiente (no GitHub Actions, dos segredos do repositório).
    // Sem elas, usa a chave de debug da máquina. Atenção: o Android só instala uma atualização
    // por cima se ela for assinada com a mesma chave da versão instalada.
    val keystorePath: String? = System.getenv("MINIMAL_KEYSTORE")
    signingConfigs {
        if (keystorePath != null) {
            create("release") {
                storeFile = file(keystorePath)
                storePassword = System.getenv("MINIMAL_KEYSTORE_PASSWORD") ?: "android"
                keyAlias = System.getenv("MINIMAL_KEY_ALIAS") ?: "androiddebugkey"
                keyPassword = System.getenv("MINIMAL_KEY_PASSWORD") ?: "android"
            }
        }
    }

    buildTypes {
        release {
            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"))
            signingConfig = signingConfigs.getByName(if (keystorePath != null) "release" else "debug")
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
}

kotlin {
    compilerOptions {
        jvmTarget.set(org.jetbrains.kotlin.gradle.dsl.JvmTarget.JVM_17)
    }
}
