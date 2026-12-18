package com.personalassistant.app.audio;

import android.content.Context;
import android.media.AudioFormat;
import android.media.AudioRecord;
import android.media.MediaRecorder;
import android.os.SystemClock;

import com.personalassistant.app.logging.AppLog;

import org.json.JSONArray;
import org.json.JSONObject;
import org.vosk.Model;
import org.vosk.Recognizer;

import java.io.File;
import java.io.IOException;
import java.io.RandomAccessFile;

/**
 * Gravador proprio de comando em WAV (PCM 16 kHz mono 16 bits), sem abrir
 * o reconhecedor do Google: AudioRecord escreve o arquivo no dispositivo,
 * encerra apos ~1,2s de silencio (ou 30s maximo) e entrega o arquivo para
 * envio/transcricao no servidor. Callbacks sao chamados na thread do
 * gravador; a Activity trata a entrega/marshaling.
 */
public final class WavCommandRecorder {

    public interface Listener {
        void onFinished(File file, long durationMs);

        /** @param useFallbackGoogle true em falha de inicializacao (sem mic). */
        void onError(String message, boolean useFallbackGoogle);

        /** Palavra "parar" detectada durante a gravacao: abortar sem enviar. */
        void onAborted();

        /** Nivel de voz do trecho atual (RMS), para animar a escuta. */
        void onLevel(double rms);
    }

    private static final String TAG = "ZAIA_REC";
    private static final int SAMPLE_RATE = 16000;
    private static final int CHUNK_BYTES = 3200; // 100 ms de PCM mono 16 bits
    private static final long NO_SPEECH_TIMEOUT_MS = 6000L;
    private static final long MAX_RECORD_MS = 30000L;
    private static final int SILENCE_END_CHUNKS = 12; // ~1,2 s apos a fala
    private static final double RMS_THRESHOLD = 450.0;

    private final Context context;
    private final Listener listener;
    private final Model sharedModel;

    private volatile boolean cancelled;
    private volatile Thread thread;
    private volatile AudioRecord audioRecord;

    public WavCommandRecorder(Context context, Listener listener) {
        this(context, listener, null);
    }

    public WavCommandRecorder(Context context, Listener listener, Model sharedModel) {
        this.context = context.getApplicationContext();
        this.listener = listener;
        this.sharedModel = sharedModel;
    }

    public void start() {
        if (thread != null && thread.isAlive()) {
            return;
        }
        cancelled = false;
        thread = new Thread(new Runnable() {
            @Override
            public void run() {
                recordLoop();
            }
        }, "zaia-recorder");
        thread.start();
    }

    public void cancel() {
        cancelled = true;
        AudioRecord recorder = audioRecord;
        if (recorder != null) {
            try {
                recorder.stop();
            } catch (Exception ignored) {
            }
        }
    }

    private void recordLoop() {
        File out = null;
        RandomAccessFile raf = null;
        AudioRecord recorder = null;
        Recognizer stopRecognizer = null;
        boolean aborted = false;
        boolean reported = false;
        boolean keepFile = false;
        try {
            out = newRecordingFile();
            int minBuffer = AudioRecord.getMinBufferSize(
                    SAMPLE_RATE,
                    AudioFormat.CHANNEL_IN_MONO,
                    AudioFormat.ENCODING_PCM_16BIT);
            if (minBuffer <= 0) {
                reported = reportError("buffer minimo invalido: " + minBuffer, true);
                return;
            }
            boolean started = false;
            for (int attempt = 0; attempt < 5 && !started && !cancelled; attempt++) {
                recorder = new AudioRecord(
                        MediaRecorder.AudioSource.MIC,
                        SAMPLE_RATE,
                        AudioFormat.CHANNEL_IN_MONO,
                        AudioFormat.ENCODING_PCM_16BIT,
                        Math.max(minBuffer, CHUNK_BYTES * 2));
                audioRecord = recorder;
                if (recorder.getState() == AudioRecord.STATE_INITIALIZED) {
                    try {
                        recorder.startRecording();
                        started = true;
                    } catch (Exception startError) {
                        AppLog.i(TAG, "microfone ainda ocupado, tentando de novo: "
                                + startError);
                    }
                }
                if (!started) {
                    try {
                        recorder.release();
                    } catch (Exception ignored) {
                    }
                    audioRecord = null;
                    recorder = null;
                    if (attempt < 4) {
                        Thread.sleep(350L);
                    }
                }
            }
            if (cancelled) {
                return;
            }
            if (!started) {
                reported = reportError("AudioRecord nao inicializou/iniciou", true);
                return;
            }
            raf = new RandomAccessFile(out, "rw");
            raf.write(buildHeader(0L));
            AppLog.i(TAG, "gravando: " + out.getName());
            if (sharedModel != null) {
                try {
                    stopRecognizer = new Recognizer(sharedModel, SAMPLE_RATE,
                            "[\"parar\", \"[unk]\"]");
                    stopRecognizer.setWords(true);
                    AppLog.i(TAG, "detector parar ativo");
                } catch (Exception e) {
                    AppLog.e(TAG, "detector parar indisponivel: " + e);
                    stopRecognizer = null;
                }
            }

            byte[] buffer = new byte[CHUNK_BYTES];
            long totalBytes = 0L;
            boolean speechStarted = false;
            int silenceChunks = 0;
            long startedAt = SystemClock.elapsedRealtime();
            boolean noSpeech = false;
            while (!cancelled) {
                int read = recorder.read(buffer, 0, buffer.length);
                if (read < 0) {
                    reported = reportError("erro de leitura do microfone: " + read, true);
                    break;
                }
                if (read == 0) {
                    continue;
                }
                raf.write(buffer, 0, read);
                totalBytes += read;
                double rms = computeRms(buffer, read);
                listener.onLevel(rms);
                long now = SystemClock.elapsedRealtime();
                boolean loud = rms > RMS_THRESHOLD;
                if (loud) {
                    speechStarted = true;
                    silenceChunks = 0;
                } else if (speechStarted) {
                    silenceChunks++;
                } else if (now - startedAt > NO_SPEECH_TIMEOUT_MS) {
                    noSpeech = true;
                }
                // Alimenta o detector do "parar" com TODOS os trechos,
                // inclusive o silencio: a palavra so se confirma no fim do
                // trecho, e era esse silencio que faltava antes do envio.
                if (stopRecognizer != null && !aborted) {
                    try {
                        boolean endpoint = stopRecognizer.acceptWaveForm(buffer, read);
                        if (endpoint
                                && isStopWord(stopRecognizer.getResult(), "text")) {
                            aborted = true;
                        } else if (isStopWord(
                                stopRecognizer.getPartialResult(), "partial")) {
                            aborted = true;
                        }
                    } catch (Exception ignored) {
                        stopRecognizer = null;
                    }
                }
                if (aborted) {
                    break;
                }
                if (speechStarted && silenceChunks >= SILENCE_END_CHUNKS) {
                    break;
                }
                if (noSpeech) {
                    break;
                }
                if (now - startedAt > MAX_RECORD_MS) {
                    break;
                }
            }
            if (cancelled) {
                return;
            }
            if (!aborted && stopRecognizer != null) {
                try {
                    if (isStopWord(stopRecognizer.getResult(), "text")
                            || isStopWord(stopRecognizer.getPartialResult(), "partial")) {
                        aborted = true;
                    }
                } catch (Exception ignored) {
                }
            }
            if (aborted) {
                try {
                    recorder.stop();
                } catch (Exception ignored) {
                }
                if (raf != null) {
                    raf.close();
                    raf = null;
                }
                AppLog.i(TAG, "gravacao abortada pela palavra parar");
                reported = true;
                listener.onAborted();
                return;
            }
            if (noSpeech || !speechStarted) {
                reported = reportError("nenhuma fala detectada", false);
                return;
            }
            try {
                recorder.stop();
            } catch (Exception ignored) {
            }
            raf.seek(0L);
            raf.write(buildHeader(totalBytes));
            raf.close();
            raf = null;
            long durationMs = totalBytes * 1000L / (SAMPLE_RATE * 2L);
            AppLog.i(TAG, "gravacao pronta: " + out.getName()
                    + " " + totalBytes + " bytes, " + durationMs + "ms");
            keepFile = true;
            if (!reported) {
                listener.onFinished(out, durationMs);
            }
        } catch (Exception e) {
            if (!cancelled && !reported) {
                reportError("falha ao gravar: " + e, true);
            }
        } finally {
            if (stopRecognizer != null) {
                try {
                    stopRecognizer.close();
                } catch (Exception ignored) {
                }
            }
            if (recorder != null) {
                try {
                    recorder.release();
                } catch (Exception ignored) {
                }
                audioRecord = null;
            }
            if (raf != null) {
                try {
                    raf.close();
                } catch (IOException ignored) {
                }
            }
            if (!keepFile && out != null && (cancelled || reported)) {
                out.delete();
            }
        }
    }

    private static boolean isStopWord(String json, String field) {
        try {
            JSONObject result = new JSONObject(json);
            String partial = result.optString(field, "").trim().toLowerCase();
            if ("parar".equals(partial)) {
                return true;
            }
            if (!partial.contains("parar")) {
                return false;
            }
            JSONArray words = result.optJSONArray("words");
            if (words == null) {
                return true;
            }
            for (int i = 0; i < words.length(); i++) {
                JSONObject word = words.optJSONObject(i);
                if (word != null
                        && "parar".equals(word.optString("word", ""))
                        && word.optDouble("conf", 0.0) >= 0.45) {
                    return true;
                }
            }
            return false;
        } catch (Exception ignored) {
            return false;
        }
    }

    private boolean reportError(String message, boolean fallback) {
        AppLog.e(TAG, message);
        if (!cancelled) {
            listener.onError(message, fallback);
        }
        return true;
    }

    private File newRecordingFile() {
        File base = null;
        try {
            base = context.getExternalFilesDir(null);
        } catch (Exception ignored) {
        }
        if (base == null) {
            base = context.getFilesDir();
        }
        File dir = new File(base, "audio");
        if (!dir.exists()) {
            dir.mkdirs();
        }
        return new File(dir, "command-" + System.currentTimeMillis() + ".wav");
    }

    private static double computeRms(byte[] buffer, int read) {
        long sumSquares = 0L;
        int samples = read / 2;
        for (int i = 0; i + 1 < read; i += 2) {
            int sample = (buffer[i] & 0xFF) | (buffer[i + 1] << 8);
            sumSquares += (long) sample * (long) sample;
        }
        if (samples <= 0) {
            return 0.0;
        }
        return Math.sqrt(sumSquares / (double) samples);
    }

    private static byte[] buildHeader(long dataBytes) {
        byte[] header = new byte[44];
        putAscii(header, 0, "RIFF");
        putIntLe(header, 4, (int) (36L + dataBytes));
        putAscii(header, 8, "WAVE");
        putAscii(header, 12, "fmt ");
        putIntLe(header, 16, 16);
        putShortLe(header, 20, 1); // PCM
        putShortLe(header, 22, 1); // mono
        putIntLe(header, 24, SAMPLE_RATE);
        putIntLe(header, 28, SAMPLE_RATE * 2); // byte rate
        putShortLe(header, 32, 2); // block align
        putShortLe(header, 34, 16); // bits per sample
        putAscii(header, 36, "data");
        putIntLe(header, 40, (int) dataBytes);
        return header;
    }

    private static void putAscii(byte[] target, int offset, String value) {
        for (int i = 0; i < value.length(); i++) {
            target[offset + i] = (byte) value.charAt(i);
        }
    }

    private static void putIntLe(byte[] target, int offset, int value) {
        target[offset] = (byte) value;
        target[offset + 1] = (byte) (value >> 8);
        target[offset + 2] = (byte) (value >> 16);
        target[offset + 3] = (byte) (value >> 24);
    }

    private static void putShortLe(byte[] target, int offset, int value) {
        target[offset] = (byte) value;
        target[offset + 1] = (byte) (value >> 8);
    }
}
