package com.personalassistant.app.data;

/**
 * Porta de saída para o agente (MVVM: ViewModel depende desta interface).
 * Implementação atual: canal Android da ZaIA (POST /android/messages,
 * HTTP síncrono com a resposta no JSON) no deployment em produção.
 */
public interface AssistantRepository {

    interface Callback {
        /** Texto parcial da resposta, para legenda ao vivo (canal atual é síncrono: não emite). */
        void onPartialReply(String text);

        /** Resposta final: texto ("reply") e áudio MP3 em base64 quando o canal sintetizou voz. */
        void onReply(String text, String audioBase64, String audioMimeType);

        /** O turno pausou esperando interação humana (ex.: aprovação de tool). */
        void onAwaitingInput();

        /** Falha de rede/servidor; a mensagem é segura para mostrar na legenda. */
        void onError(String message);
    }

    /** GET /eve/v1/health (público). */
    void checkHealth(Runnable onOk, Runnable onFail);

    /** Envia uma mensagem e entrega a resposta final, assíncrono. */
    void sendMessage(String text, Callback callback);

    /** Envia audio gravado (base64) para transcricao no servidor. */
    void sendAudioMessage(String audioBase64, String audioMimeType, Callback callback);
}
