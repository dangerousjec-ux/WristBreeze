import java.util.Properties

plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
    id("org.jetbrains.kotlin.plugin.compose")
}

// A chave de publicação fica fora do código; sem ela, a versão final usa a chave de depuração.
val chave = rootProject.file("chave/chave.properties")

android {
    namespace = "app.wristbreeze"
    compileSdk = 36
    defaultConfig {
        applicationId = "app.wristbreeze"
        minSdk = 30
        targetSdk = 34
        versionCode = 3
        versionName = "1.2"
        // Vazio = servidores reais da TCL
        buildConfigField("String", "SERVIDOR_TESTE", "\"\"")
    }
    signingConfigs {
        if (chave.exists()) create("publicacao") {
            val senha = Properties().apply { chave.inputStream().use(::load) }.getProperty("senha")
            storeFile = rootProject.file("chave/wristbreeze.jks")
            storePassword = senha
            keyAlias = "wristbreeze"
            keyPassword = senha
        }
    }
    buildTypes {
        // Versão de teste: conversa só com o simulador em teste/simulador.py
        debug {
            applicationIdSuffix = ".teste"
            buildConfigField("String", "SERVIDOR_TESTE", "\"http://10.0.2.2:8787\"")
        }
        // Versão para o relógio
        release {
            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"))
            signingConfig = signingConfigs.getByName(if (chave.exists()) "publicacao" else "debug")
        }
    }
    buildFeatures { compose = true; buildConfig = true }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
    lint { checkReleaseBuilds = false }
}
kotlin { jvmToolchain(17) }

dependencies {
    implementation("androidx.activity:activity-compose:1.11.0")
    implementation("androidx.wear.compose:compose-material3:1.5.6")
    implementation("androidx.wear.compose:compose-foundation:1.5.6")
    implementation("androidx.wear.compose:compose-navigation:1.5.6")
    testImplementation("junit:junit:4.13.2")
}
