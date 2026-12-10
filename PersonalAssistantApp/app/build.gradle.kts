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

        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"

        // Integração com o canal Android da ZaIA em produção (Vercel).
        // A chave é o valor da ANDROID_API_KEY do servidor; em tempo de build:
        // -PandroidApiKey=... (ou -PagentToken=..., legado) ou env ANDROID_API_KEY.
        // Ver README.md ("Integração com o agente") antes de gerar o APK.
        val androidApiKey = providers.gradleProperty("androidApiKey").orNull
            ?: providers.gradleProperty("agentToken").orNull
            ?: System.getenv("ANDROID_API_KEY")
            ?: System.getenv("AGENT_TOKEN")
            ?: ""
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

    testImplementation("junit:junit:4.13.2")

    androidTestImplementation("androidx.test.ext:junit:1.1.5")
    androidTestImplementation("androidx.test:runner:1.5.2")
}
