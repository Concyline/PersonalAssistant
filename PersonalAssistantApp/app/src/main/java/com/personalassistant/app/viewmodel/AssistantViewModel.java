package com.personalassistant.app.viewmodel;

import android.os.Handler;
import android.os.Looper;

import androidx.lifecycle.LiveData;
import androidx.lifecycle.MutableLiveData;
import androidx.lifecycle.ViewModel;

import com.personalassistant.app.data.AssistantRepository;
import com.personalassistant.app.emotion.EmotionDetector;
import com.personalassistant.app.logging.AppLog;
import com.personalassistant.app.model.AssistantUiState;
import com.personalassistant.app.model.VoiceAudio;
import com.personalassistant.app.model.Expression;

/**
 * ViewModel do avatar (MVVM).
 *
 * A Activity só observa o estado e manda gestos (tocar/segurar);
 * toda a conversa com o agente e a máquina de expressões vive aqui.
 */
public final class AssistantViewModel extends ViewModel {

    /** Tempo sem interação até o rosto ficar sonolento; pedido do Áureo:
     *  olhos abertos por pelo menos 10 minutos com o app aberto. */
    private static final long IDLE_TO_SLEEP_MS = 10L * 60L * 1000L;
    /** A emoção da resposta volta sozinha ao neutro depois da fala. */
    private static final long EMOTION_HOLD_MS = 6000;

    private final AssistantRepository repository;
    private final Handler handler = new Handler(Looper.getMainLooper());

    private final MutableLiveData<AssistantUiState> state =
            new MutableLiveData<>(AssistantUiState.idle());
    /** Eventos únicos para a View falar em voz (TTS). */
    private final MutableLiveData<String> speakEvents = new MutableLiveData<>();
    /** Eventos únicos para a View tocar o MP3 sintetizado pela ZaIA. */
    private final MutableLiveData<VoiceAudio> audioEvents = new MutableLiveData<>();

    private boolean busy;
    private Expression pendingEmotion = Expression.NEUTRO;
    private String replyCaption = "";
    private Runnable idleRunnable;
    private Runnable emotionRunnable;

    public AssistantViewModel(AssistantRepository repository) {
        this.repository = repository;
        checkConnection();
        armIdleTimer();
    }

    public LiveData<AssistantUiState> getState() {
        return state;
    }

    public LiveData<String> getSpeakEvents() {
        return speakEvents;
    }

    public LiveData<VoiceAudio> getAudioEvents() {
        return audioEvents;
    }

    // -- Gestos da tela -------------------------------------------------------

    /** Tocar no rosto: carinho (e acorda, se estiver dormindo/sonolento). */
    public void onFaceTap() {
        armIdleTimer();
        Expression current = state.getValue().expression;
        if (current == Expression.DORMINDO || current == Expression.SONOLENTO) {
            set(Expression.NEUTRO, AssistantUiState.IDLE_CAPTION);
        } else if (!busy) {
            set(Expression.APAIXONADO, "");
            scheduleEmotionReturn();
        }
    }

    /** Segurar o rosto abre o microfone (a Activity captura a voz). */
    public void onFaceLongPress() {
        armIdleTimer();
        if (!busy) {
            set(Expression.OUVINDO, "Ouvindo…");
        }
    }

    /** O reconhecimento de voz falhou ou foi cancelado. */
    public void onListeningFailed() {
        AppLog.i("ZAIA_FLOW", "reconhecimento de comando falhou/cancelou");
        if (!busy) {
            set(Expression.TRISTE, "Não consegui ouvir. Fale de novo.");
            scheduleEmotionReturn();
        }
    }

    /** "Parar" durante a gravacao: descarta o comando e volta ao repouso. */
    public void onRecordingAborted() {
        AppLog.i("ZAIA_FLOW", "gravacao abortada pelo usuario (parar)");
        if (!busy) {
            cancelEmotionReturn();
            set(Expression.NEUTRO, AssistantUiState.IDLE_CAPTION);
        }
    }

    // -- Conversa -------------------------------------------------------------

    public void sendUserText(final String text) {
        if (busy || text == null || text.trim().isEmpty()) {
            return;
        }
        busy = true;
        armIdleTimer();
        cancelEmotionReturn();
        AppLog.i("ZAIA_FLOW", "enviando comando para a Zaia: " + text.trim());
        set(Expression.PENSANDO, text.trim());

        repository.sendMessage(text.trim(), newReplyCallback());
    }

    /** Envia o audio gravado no aparelho; o servidor transcreve e processa. */
    public void sendAudioMessage(String audioBase64, String audioMimeType) {
        if (busy || audioBase64 == null || audioBase64.isEmpty()) {
            return;
        }
        busy = true;
        armIdleTimer();
        cancelEmotionReturn();
        AppLog.i("ZAIA_FLOW", "enviando audio para a Zaia: "
                + audioBase64.length() + " base64 chars, mime=" + audioMimeType);
        set(Expression.PENSANDO, "Enviando seu áudio…");
        repository.sendAudioMessage(audioBase64, audioMimeType, newReplyCallback());
    }

    private AssistantRepository.Callback newReplyCallback() {
        return new AssistantRepository.Callback() {
            @Override
            public void onPartialReply(String partialText) {
                // Legenda ao vivo é opcional no v1: mantém "Entendi: ..." estável
                // para não piscar a tela do tablet antigo a cada delta.
            }

            @Override
            public void onReply(String reply, String audioBase64, String audioMimeType) {
                busy = false;
                armIdleTimer();
                AppLog.i("ZAIA_FLOW", "resposta recebida: "
                        + (reply == null ? 0 : reply.trim().length())
                        + " chars, audio=" + (audioBase64 != null
                        && !audioBase64.isEmpty()));
                if (reply == null || reply.trim().isEmpty()) {
                    set(Expression.NEUTRO, AssistantUiState.IDLE_CAPTION);
                    return;
                }
                Expression emotion = EmotionDetector.fromReply(reply);
                pendingEmotion = emotion;
                replyCaption = reply.trim();
                set(Expression.FALANDO, reply.trim());
                if (audioBase64 != null && !audioBase64.isEmpty()) {
                    audioEvents.postValue(
                            new VoiceAudio(reply.trim(), audioBase64, audioMimeType));
                } else {
                    // Canal sem áudio (ex.: síntese falhou): fala local via TTS.
                    speakEvents.postValue(reply.trim());
                }
                // A volta ao neutro acontece em onSpeechFinished (fim do TTS)
                // ou, se o TTS nem começar, pelo timer de segurança abaixo.
                scheduleEmotionReturn(
                        emotion == Expression.NEUTRO ? Expression.NEUTRO : emotion,
                        estimateSpeechMs(reply.trim()));
            }

            @Override
            public void onAwaitingInput() {
                busy = false;
                armIdleTimer();
                AppLog.i("ZAIA_FLOW", "turno aguardando confirmacao do usuario");
                set(Expression.CONFUSO,
                        "Preciso de uma confirmação sua para continuar. "
                                + "Veja o aviso no Telegram e fale comigo de novo.");
                scheduleEmotionReturn();
            }

            @Override
            public void onError(String message) {
                busy = false;
                armIdleTimer();
                AppLog.e("ZAIA_FLOW", "erro no envio/resposta: " + message);
                set(Expression.TRISTE, message);
                scheduleEmotionReturn();
            }
        };
    }

    /** A View começou a tocar o MP3: usa a duração REAL dele como trava. */
    public void onSpeechStarted(long durationMs) {
        AssistantUiState current = state.getValue();
        if (current == null || current.expression != Expression.FALANDO) {
            return;
        }
        cancelEmotionReturn();
        long delay = durationMs > 0 ? durationMs + 400 : EMOTION_HOLD_MS;
        scheduleEmotionReturn(pendingEmotion, delay);
    }

    /**
     * A View terminou de falar (fim do MP3 ou do TTS): a boca para JÁ,
     * trocando para a emoção da resposta — sem esperar timer.
     */
    public void onSpeechFinished() {
        AssistantUiState current = state.getValue();
        if (current == null || current.expression != Expression.FALANDO) {
            return;
        }
        cancelEmotionReturn();
        set(pendingEmotion, replyCaption);
        scheduleEmotionReturn(null, EMOTION_HOLD_MS);
    }

    // -- Internos -------------------------------------------------------------

    private void checkConnection() {
        repository.checkHealth(new Runnable() {
            @Override
            public void run() {
                // Conexão ok não muda a expressão: o rosto já está neutro.
            }
        }, new Runnable() {
            @Override
            public void run() {
                AppLog.e("ZAIA_FLOW", "health check falhou: sem conexao");
                state.postValue(new AssistantUiState(Expression.TRISTE,
                        "Sem conexão com o agente."));
            }
        });
    }

    private void armIdleTimer() {
        if (idleRunnable != null) {
            handler.removeCallbacks(idleRunnable);
        }
        idleRunnable = new Runnable() {
            @Override
            public void run() {
                if (!busy) {
                    AppLog.i("ZAIA_FLOW", "repouso visual apos 10min sem interacao");
                    set(Expression.SONOLENTO, "");
                }
            }
        };
        handler.postDelayed(idleRunnable, IDLE_TO_SLEEP_MS);
    }

    private void scheduleEmotionReturn() {
        scheduleEmotionReturn(null, EMOTION_HOLD_MS);
    }

    /** Duracao estimada da fala: a boca nao para antes da voz terminar. */
    private static long estimateSpeechMs(String text) {
        long ms = text.length() * 100L;
        return Math.max(EMOTION_HOLD_MS, Math.min(ms, 90000));
    }

    /** Volta ao neutro mantendo a legenda; {@code after} mostra a emoção alvo. */
    private void scheduleEmotionReturn(final Expression after, long delayMs) {
        cancelEmotionReturn();
        emotionRunnable = new Runnable() {
            @Override
            public void run() {
                if (busy) {
                    return;
                }
                AssistantUiState current = state.getValue();
                String caption = current != null ? current.caption : "";
                Expression next = (after != null && after != Expression.NEUTRO)
                        ? after
                        : Expression.NEUTRO;
                set(next, caption);
                if (next != Expression.NEUTRO) {
                    // Mostra a emoção do texto por mais um ciclo e volta ao neutro.
                    scheduleEmotionReturn(null, EMOTION_HOLD_MS);
                } else if (caption.isEmpty()) {
                    set(Expression.NEUTRO, AssistantUiState.IDLE_CAPTION);
                }
            }
        };
        handler.postDelayed(emotionRunnable, delayMs);
    }

    private void cancelEmotionReturn() {
        if (emotionRunnable != null) {
            handler.removeCallbacks(emotionRunnable);
            emotionRunnable = null;
        }
    }

    private void set(Expression expression, String caption) {
        // postValue: callbacks do repositório chegam em thread de fundo.
        state.postValue(new AssistantUiState(expression, caption));
    }

    @Override
    protected void onCleared() {
        handler.removeCallbacksAndMessages(null);
        super.onCleared();
    }
}
