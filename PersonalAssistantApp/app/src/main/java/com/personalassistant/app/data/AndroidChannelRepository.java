package com.personalassistant.app.data;

import android.content.Context;
import android.content.SharedPreferences;

import org.json.JSONArray;
import org.json.JSONObject;

import com.personalassistant.app.logging.AppLog;

import java.io.BufferedReader;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.OutputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.nio.charset.Charset;
import java.util.UUID;

import javax.net.ssl.HttpsURLConnection;
import javax.net.ssl.SSLContext;
import javax.net.ssl.SSLSocketFactory;

/**
 * Cliente do canal Android da ZaIA (agent/channels/android.ts no servidor):
 * HTTP síncrono, sem stream.
 *
 *   POST /android/messages
 *   Authorization: Bearer <ANDROID_API_KEY>
 *   {"conversationId": "...", "message": "...", "idempotencyKey": "..."}
 *     -> 200 {"ok":true,"reply":"...","outcome":"...","interactions":[...]}
 *
 * O servidor aguarda o turno terminar (até 120s) e devolve a resposta pronta;
 * o tenant é resolvido no servidor a partir da chave — o app nunca envia ID
 * de tenant. O conversationId é um UUID persistido no aparelho e reutilizado,
 * para a conversa continuar na mesma sessão server-side.
 */
public final class AndroidChannelRepository implements AssistantRepository {

    private static final Charset UTF8 = Charset.forName("UTF-8");
    private static final String PREFS = "assistant_prefs";
    private static final String KEY_CONVERSATION = "android_conversation_id";

    private final AgentConfig config;
    private final SharedPreferences prefs;

    public AndroidChannelRepository(Context context, AgentConfig config) {
        this.config = config;
        this.prefs = context.getApplicationContext()
                .getSharedPreferences(PREFS, Context.MODE_PRIVATE);
    }

    @Override
    public void checkHealth(final Runnable onOk, final Runnable onFail) {
        new Thread(new Runnable() {
            @Override
            public void run() {
                try {
                    HttpResult result = request("GET", "/eve/v1/health", null);
                    if (result.code == 200) {
                        onOk.run();
                    } else {
                        onFail.run();
                    }
                } catch (Exception ignored) {
                    onFail.run();
                }
            }
        }).start();
    }

    @Override
    public void sendMessage(final String text, final Callback callback) {
        new Thread(new Runnable() {
            @Override
            public void run() {
                try {
                    JSONObject body = new JSONObject()
                            .put("conversationId", conversationId())
                            .put("message", text)
                            .put("idempotencyKey", UUID.randomUUID().toString())
                            .put("voice", true);
                    HttpResult result = request("POST", "/android/messages", body.toString());
                    if (result.code == 200) {
                        handleSuccess(result.body, callback);
                    } else {
                        callback.onError(friendlyMessage(result));
                    }
                } catch (Exception e) {
                    callback.onError("Sem conexão com o agente. Verifique a rede do tablet.");
                }
            }
        }).start();
    }

    @Override
    public void sendAudioMessage(final String audioBase64,
                                 final String audioMimeType,
                                 final Callback callback) {
        new Thread(new Runnable() {
            @Override
            public void run() {
                try {
                    JSONObject body = new JSONObject()
                            .put("conversationId", conversationId())
                            .put("audioBase64", audioBase64)
                            .put("audioMimeType", audioMimeType)
                            .put("idempotencyKey", UUID.randomUUID().toString())
                            .put("voice", true);
                    HttpResult result = request("POST", "/android/messages", body.toString());
                    if (result.code == 200) {
                        handleSuccess(result.body, callback);
                    } else {
                        callback.onError(friendlyMessage(result));
                    }
                } catch (Exception e) {
                    callback.onError("Sem conexão com o agente. Verifique a rede do tablet.");
                }
            }
        }).start();
    }

    private void handleSuccess(String body, Callback callback) throws Exception {
        JSONObject json = new JSONObject(body);
        if (json.has("transcript")) {
            AppLog.i("ZAIA_FLOW", "transcricao do servidor: "
                    + json.optString("transcript", ""));
        }
        JSONArray interactions = json.optJSONArray("interactions");
        boolean awaiting = "awaiting-input".equals(json.optString("outcome", ""))
                || (interactions != null && interactions.length() > 0);
        if (awaiting) {
            callback.onAwaitingInput();
            return;
        }
        JSONObject audio = json.optJSONObject("audio");
        String audioBase64 = audio == null ? "" : audio.optString("dataBase64", "");
        String audioMime = audio == null ? "" : audio.optString("mimeType", "");
        callback.onReply(json.optString("reply", ""), audioBase64, audioMime);
    }

    private String conversationId() {
        String id = prefs.getString(KEY_CONVERSATION, null);
        if (id == null || id.isEmpty()) {
            id = UUID.randomUUID().toString();
            prefs.edit().putString(KEY_CONVERSATION, id).apply();
        }
        return id;
    }

    // -- Erros -----------------------------------------------------------------

    private static String friendlyMessage(HttpResult result) {
        String serverError = null;
        String code = null;
        try {
            JSONObject json = new JSONObject(result.body);
            serverError = json.optString("error", null);
            code = json.optString("code", null);
        } catch (Exception ignored) {
            // corpo não-JSON: cai para a mensagem genérica abaixo
        }
        if ("unauthorized".equals(code)) {
            return "Chave do app recusada (401). Verifique a chave usada no build do APK.";
        }
        if (serverError != null && !serverError.isEmpty()) {
            return serverError;
        }
        return "O agente respondeu erro " + result.code + ". Tente de novo.";
    }

    // -- HTTP ------------------------------------------------------------------

    private HttpResult request(String method, String path, String jsonBody) throws Exception {
        HttpURLConnection conn = open(path);
        conn.setRequestMethod(method);
        conn.setConnectTimeout(15000);
        // O servidor aguarda o turno (timeout de 120s no canal Android).
        conn.setReadTimeout(150000);
        if (jsonBody != null) {
            conn.setDoOutput(true);
            conn.setRequestProperty("Content-Type", "application/json; charset=utf-8");
            OutputStream out = conn.getOutputStream();
            out.write(jsonBody.getBytes(UTF8));
            out.flush();
            out.close();
        }
        int code = conn.getResponseCode();
        InputStream stream = code >= 200 && code < 300
                ? conn.getInputStream() : conn.getErrorStream();
        String body = readAll(stream);
        conn.disconnect();
        return new HttpResult(code, body);
    }

    private HttpURLConnection open(String path) throws Exception {
        HttpURLConnection conn =
                (HttpURLConnection) new URL(config.baseUrl + path).openConnection();
        conn.setRequestProperty("Accept", "application/json");
        if (!config.apiKey.isEmpty()) {
            conn.setRequestProperty("Authorization", "Bearer " + config.apiKey);
        }
        applyTls12(conn);
        return conn;
    }

    /**
     * Força TLS 1.2 quando o socket aceita: o Android 5.1 nem sempre o
     * negocia por padrão e a Vercel exige TLS 1.2+. Falha silenciosa é
     * aceitável: vários 5.1 já negociam 1.2 por padrão.
     */
    private static void applyTls12(HttpURLConnection conn) {
        if (!(conn instanceof HttpsURLConnection)) {
            return;
        }
        try {
            SSLContext context = SSLContext.getInstance("TLSv1.2");
            context.init(null, null, null);
            SSLSocketFactory factory = context.getSocketFactory();
            ((HttpsURLConnection) conn).setSSLSocketFactory(factory);
        } catch (Exception ignored) {
            // mantém o factory padrão do sistema
        }
    }

    private static String readAll(InputStream stream) throws Exception {
        if (stream == null) {
            return "";
        }
        BufferedReader reader = new BufferedReader(new InputStreamReader(stream, UTF8));
        StringBuilder out = new StringBuilder();
        String line;
        while ((line = reader.readLine()) != null) {
            out.append(line);
        }
        reader.close();
        return out.toString();
    }

    private static final class HttpResult {
        final int code;
        final String body;

        HttpResult(int code, String body) {
            this.code = code;
            this.body = body == null ? "" : body;
        }
    }
}
