plugins {
    id("com.android.application")
}

android {
    namespace = "com.personalassistant.app"
    compileSdk = 36

    defaultConfig {
        applicationId = "com.personalassistant.app"

        // Android 5.1.1 (API 22) é o aparelho-alvo: tablet antigo de dock.
        minSdk = 22
        targetSdk = 36

        versionCode = 1
        versionName = "1.0"

        // Protótipo "Zaia": SM-T280 é armeabi-v7a; x86_64 só para o emulador.
        ndk {
            abiFilters += listOf("armeabi-v7a", "x86_64")
        }

        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"

        // Integração com o canal Android da ZaIA em produção (Vercel).
        // A chave é o valor da ANDROID_API_KEY do servidor; fontes, em ordem:
        // -PandroidApiKey=... (ou -PagentToken=..., legado), env ANDROID_API_KEY
        // (ou AGENT_TOKEN) e, por último, ZaIA/.env.local na raiz do workspace
        // (arquivo ignorado pelo git — copiar manualmente entre computadores).
        // Sem chave o build falha aqui, em vez de gerar um APK que só dá 401.
        // Ver README.md ("Integração com o agente") antes de gerar o APK.
        val androidApiKey = providers.gradleProperty("androidApiKey").orNull
            ?: providers.gradleProperty("agentToken").orNull
            ?: System.getenv("ANDROID_API_KEY")
            ?: System.getenv("AGENT_TOKEN")
            ?: rootProject.file("../ZaIA/.env.local").takeIf { it.exists() }?.readLines()
                ?.firstOrNull { it.startsWith("ANDROID_API_KEY=") }
                ?.substringAfter("=")?.trim()?.trim('"')?.trim('\'')
                ?.takeIf { it.isNotBlank() }
            ?: ""
        require(androidApiKey.isNotBlank()) {
            "ANDROID_API_KEY vazia: defina -PandroidApiKey=..., a env ANDROID_API_KEY " +
                "ou o arquivo ZaIA/.env.local (mesmo valor da Vercel) antes do build."
        }
        buildConfigField("String", "AGENT_BASE_URL", "\"https://lumia-assistant.vercel.app\"")
        buildConfigField("String", "ANDROID_API_KEY", "\"$androidApiKey\"")
    }

    buildFeatures {
        buildConfig = true
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }

    packaging {
        resources {
            excludes += "/META-INF/{AL2.0,LGPL2.1}"
        }
    }
}

dependencies {
    // MVVM (AndroidX Lifecycle) + ComponentActivity. Sem AppCompat:
    // o aparelho-alvo roda Activity do framework e o APK deve ser leve.
    // Pinned: androidx.savedstate >= 1.4 (trazido pelo lifecycle 2.11) exige
    // API 23, incompatível com o Android 5.1.1 (API 22) do aparelho-alvo.
    implementation("androidx.activity:activity:1.8.0")
    implementation("androidx.lifecycle:lifecycle-viewmodel:2.9.0")
    implementation("androidx.lifecycle:lifecycle-livedata:2.9.0")

    // Protótipo de palavra-gatilho "Zaia" (branch personalização): Vosk
    // offline com o modelo pequeno pt carregado de /sdcard/vosk-pt.
    // JNA 5.18 quebra no Android 5.1 (ExternalSyntheticLambda ausente);
    // o 5.10 é a combinação antiga e comprovada com o Vosk nesses aparelhos.
    implementation("com.alphacephei:vosk-android:0.3.75@aar") {
        exclude(group = "net.java.dev.jna", module = "jna")
    }
    implementation("net.java.dev.jna:jna:5.10.0@aar")

    testImplementation("junit:junit:4.13.2")

    androidTestImplementation("androidx.test.ext:junit:1.1.5")
    androidTestImplementation("androidx.test:runner:1.5.2")
}
