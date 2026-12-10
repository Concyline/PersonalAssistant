package com.personalassistant.app.data;

import com.personalassistant.app.BuildConfig;

/**
 * Configuração da integração, via BuildConfig (gerado das properties do Gradle).
 *
 * baseUrl: deployment da ZaIA em produção.
 * apiKey: valor da ANDROID_API_KEY do servidor, enviado como Bearer no canal
 * Android (/android/messages). Vazio = sem Authorization (o servidor
 * responde 401 e o rosto avisa na legenda).
 */
public final class AgentConfig {

    public final String baseUrl;
    public final String apiKey;

    public AgentConfig(String baseUrl, String apiKey) {
        this.baseUrl = trim(baseUrl);
        this.apiKey = apiKey == null ? "" : apiKey;
    }

    public static AgentConfig fromBuildConfig() {
        return new AgentConfig(BuildConfig.AGENT_BASE_URL, BuildConfig.ANDROID_API_KEY);
    }

    private static String trim(String url) {
        if (url == null || url.isEmpty()) {
            return "https://lumia-assistant.vercel.app";
        }
        return url.endsWith("/") ? url.substring(0, url.length() - 1) : url;
    }
}
