package com.personalassistant.app.wakeword;

import android.os.Handler;
import android.os.Looper;

import org.json.JSONObject;
import org.vosk.Model;
import org.vosk.Recognizer;
import org.vosk.android.RecognitionListener;
import org.vosk.android.SpeechService;

import com.personalassistant.app.logging.AppLog;

import java.io.File;
import java.util.Arrays;
import java.util.HashSet;
import java.util.Locale;
import java.util.Set;

/**
 * Protótipo (branch personalização) de deteccao de acionamento com Vosk
 * offline: modelo pequeno pt em /sdcard/vosk-pt, gramatica restrita a
 * palavra de acionamento definida pelo Aureo ("escuta"/"escute") + [unk].
 * Serve para medir sensibilidade no SM-T280 real (distancia, volume,
 * falsos disparos) antes de virar servico persistente.
 */
public final class VoskWakeWordDetector {

    public interface Listener {
        void onStatus(String status);

        /** Transcricao parcial/final normalizada (minusculas, sem pontuacao). */
        void onHeard(String transcript);

        /** Palavra de acionamento reconhecida (com debounce de 3s). */
        void onWake(String transcript);

        /** "saia" reconhecido: quase-confusao a observar no estudo. */
        void onNearWake(String transcript);

        /** Modelo Vosk carregado (compartilhado com o gravador de comando). */
        void onModelReady(Model model);

        void onError(String message);
    }

    private static final String TAG = "ZAIA_SPIKE";
    private static final String MODEL_PATH = "/sdcard/vosk-pt";
    private static final float SAMPLE_RATE = 16000f;
    // Só "escuta" como palavra de comando/acionamento (pedido do Áureo,
    // 2026-12-17); "escute" entra como forma que o modelo pode devolver.
    private static final String GRAMMAR =
            "[\"escuta\", \"escute\", \"[unk]\"]";
    private static final Set<String> TRIGGER_WORDS = new HashSet<String>(Arrays.asList(
            "escuta", "escute"));
    private static final long WAKE_DEBOUNCE_MS = 3000L;
    private static final Locale PT_BR = new Locale("pt", "BR");

    private final Listener listener;
    private final Handler mainHandler = new Handler(Looper.getMainLooper());

    private volatile boolean stopped;
    private volatile boolean captureMode;
    private volatile boolean listeningPaused;
    private volatile Thread initThread;
    private volatile SpeechService speechService;
    private volatile RecognitionListener recognitionListener;
    private Model model;
    private Recognizer recognizer;
    private String lastHeard = "";
    private long lastWakeAtMs;
    private long lastNearWakeAtMs;

    public VoskWakeWordDetector(Listener listener) {
        this.listener = listener;
    }

    public void start(boolean captureMode) {
        this.captureMode = captureMode;
        stopped = false;
        listeningPaused = false;
        Thread thread = new Thread(new Runnable() {
            @Override
            public void run() {
                initAndListen();
            }
        }, "zaia-detector-init");
        initThread = thread;
        thread.start();
    }

    public void stop() {
        stopped = true;
        final SpeechService service = speechService;
        speechService = null;
        if (service != null) {
            new Thread(new Runnable() {
                @Override
                public void run() {
                    try {
                        service.stop();
                    } catch (Exception ignored) {
                    }
                    try {
                        service.shutdown();
                    } catch (Exception ignored) {
                    }
                    closeNative();
                }
            }, "zaia-detector-stop").start();
        } else {
            closeNative();
        }
    }

    /** Pausa a escuta sem descarregar o modelo (captura de comando/TTS). */
    public synchronized void pauseListening() {
        if (stopped || listeningPaused) {
            return;
        }
        listeningPaused = true;
        SpeechService service = speechService;
        if (service != null) {
            try {
                service.stop();
            } catch (Exception ignored) {
            }
        }
        AppLog.i(TAG, "listening paused");
    }

    /** Retoma a escuta de acionamento no mesmo modelo/recognizer. */
    public synchronized void resumeListening() {
        if (stopped || !listeningPaused) {
            return;
        }
        listeningPaused = false;
        SpeechService service = speechService;
        RecognitionListener listener = recognitionListener;
        if (service != null && listener != null) {
            try {
                service.startListening(listener);
                AppLog.i(TAG, "listening resumed");
                postStatus(captureMode
                        ? "Modo captura: fale cada palavra sozinha, com pausa entre elas"
                        : "Ouvindo... fale uma palavra de acionamento");
            } catch (Exception e) {
                AppLog.e(TAG, "resume failed", e);
                postError("Falha ao retomar a escuta: " + e);
            }
        }
    }

    private void initAndListen() {
        if (stopped) {
            return;
        }
        File modelFile = new File(MODEL_PATH, "final.mdl");
        if (!modelFile.exists()) {
            postError("Modelo Vosk nao encontrado em " + MODEL_PATH
                    + " (final.mdl ausente). Empurre com: "
                    + "adb push vosk-model-small-pt-0.3 /sdcard/vosk-pt");
            return;
        }
        postStatus("Carregando modelo pt (~32 MB)...");
        try {
            model = new Model(MODEL_PATH);
            if (stopped) {
                closeNative();
                return;
            }
            listener.onModelReady(model);
            recognizer = captureMode
                    ? new Recognizer(model, SAMPLE_RATE)
                    : new Recognizer(model, SAMPLE_RATE, GRAMMAR);
            recognizer.setWords(true);
            SpeechService service = new SpeechService(recognizer, SAMPLE_RATE);
            speechService = service;
            recognitionListener = new RecognitionListener() {
                @Override
                public void onPartialResult(String hypothesis) {
                    handleHypothesis(hypothesis, "partial");
                }

                @Override
                public void onResult(String hypothesis) {
                    handleHypothesis(hypothesis, "text");
                }

                @Override
                public void onFinalResult(String hypothesis) {
                    handleHypothesis(hypothesis, "text");
                }

                @Override
                public void onError(Exception e) {
                    if (!stopped) {
                        // Permite nova tentativa de resume (ex.: microfone ainda
                        // sendo liberado pelo reconhecedor de comandos).
                        listeningPaused = true;
                        postError("Erro no reconhecedor: " + e);
                    }
                }

                @Override
                public void onTimeout() {
                    // Escuta continua: timeout nao encerra o prototipo.
                }
            };
            if (listeningPaused) {
                AppLog.i(TAG, "init done, staying paused");
                return;
            }
            service.startListening(recognitionListener);
            AppLog.i(TAG, captureMode ? "capture listening started" : "listening started");
            postStatus(captureMode
                    ? "Modo captura: fale cada palavra sozinha, com pausa entre elas"
                    : "Ouvindo... fale uma palavra de acionamento");
        } catch (Exception e) {
            AppLog.e(TAG, "init failed", e);
            if (!stopped) {
                postError("Falha ao iniciar o Vosk: " + e);
            }
        }
    }

    private void handleHypothesis(String json, String field) {
        if (stopped || listeningPaused || json == null) {
            return;
        }
        String transcript = normalize(extract(json, field));
        if (transcript.isEmpty() || "[unk]".equals(transcript)) {
            return;
        }
        if (!transcript.equals(lastHeard)) {
            lastHeard = transcript;
            AppLog.i(TAG, "heard: " + transcript);
            final String heard = transcript;
            mainHandler.post(new Runnable() {
                @Override
                public void run() {
                    listener.onHeard(heard);
                }
            });
        }
        if (captureMode) {
            return;
        }
        String[] tokens = transcript.split(" ");
        for (String token : tokens) {
            if (TRIGGER_WORDS.contains(token)) {
                long now = System.currentTimeMillis();
                if (now - lastWakeAtMs >= WAKE_DEBOUNCE_MS) {
                    lastWakeAtMs = now;
                    AppLog.i(TAG, "TRIGGER detected: " + transcript);
                    final String wake = transcript;
                    mainHandler.post(new Runnable() {
                        @Override
                        public void run() {
                            listener.onWake(wake);
                        }
                    });
                }
                break;
            }
        }
    }

    private void closeNative() {
        try {
            if (recognizer != null) {
                recognizer.close();
            }
        } catch (Exception ignored) {
        }
        recognizer = null;
        try {
            if (model != null) {
                model.close();
            }
        } catch (Exception ignored) {
        }
        model = null;
    }

    private void postStatus(final String status) {
        AppLog.i(TAG, "status: " + status);
        mainHandler.post(new Runnable() {
            @Override
            public void run() {
                listener.onStatus(status);
            }
        });
    }

    private void postError(final String message) {
        AppLog.e(TAG, "error: " + message);
        mainHandler.post(new Runnable() {
            @Override
            public void run() {
                listener.onError(message);
            }
        });
    }

    private static String extract(String json, String field) {
        try {
            return new JSONObject(json).optString(field, "");
        } catch (Exception ignored) {
            return "";
        }
    }

    private static String normalize(String text) {
        if (text == null) {
            return "";
        }
        String lower = text.toLowerCase(PT_BR)
                .replaceAll("[^a-zà-ÿ\\[\\] ]", " ")
                .replaceAll("\\s+", " ")
                .trim();
        return lower;
    }
}
