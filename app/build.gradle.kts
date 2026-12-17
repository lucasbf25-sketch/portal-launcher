import java.util.Properties

plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
}

// Chave de assinatura: se existir app/keystore.properties (repositório privado), usa a chave nova;
// senão, a antiga. A mesma chave sempre = atualizações instalam por cima.
val ksProps = Properties().apply {
    val f = file("keystore.properties")
    if (f.exists()) f.inputStream().use { load(it) }
}

android {
    namespace = "com.lucas.portal"
    compileSdk = 34

    defaultConfig {
        applicationId = "com.lucas.portal"
        minSdk = 26
        targetSdk = 34
        // número de versão vem do build do GitHub (ex.: 1.0.36) para dar para saber qual está instalada
        val run = System.getenv("GITHUB_RUN_NUMBER")?.toIntOrNull() ?: 1
        versionCode = 100 + run
        versionName = "1.0.$run"
    }

    signingConfigs {
        create("portal") {
            if (ksProps.isNotEmpty()) {
                storeFile = file(ksProps.getProperty("storeFile"))
                storePassword = ksProps.getProperty("password")
                keyAlias = ksProps.getProperty("alias")
                keyPassword = ksProps.getProperty("password")
            } else {
                storeFile = file("portal.keystore")
                storePassword = "portal123"
                keyAlias = "portal"
                keyPassword = "portal123"
            }
        }
    }

    buildTypes {
        // versão final: não permite depuração (ninguém lê os dados do app pelo cabo USB)
        release {
            isMinifyEnabled = false
            isDebuggable = false
            signingConfig = signingConfigs.getByName("portal")
            manifestPlaceholders["lockExported"] = "false"
        }
        // só para o teste automático no emulador
        debug {
            signingConfig = signingConfigs.getByName("portal")
            manifestPlaceholders["lockExported"] = "true"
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
    composeOptions {
        kotlinCompilerExtensionVersion = "1.5.14"
    }
    packaging {
        resources {
            excludes += "/META-INF/{AL2.0,LGPL2.1}"
        }
    }
}

dependencies {
    implementation(platform("androidx.compose:compose-bom:2024.06.00"))
    implementation("androidx.core:core-ktx:1.13.1")
    implementation("androidx.activity:activity-compose:1.9.0")
    implementation("androidx.compose.ui:ui")
    implementation("androidx.compose.foundation:foundation")
    implementation("androidx.compose.material3:material3")
    implementation("androidx.compose.material:material-icons-core")
}
