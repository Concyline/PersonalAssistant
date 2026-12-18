package com.personalassistant.app.ui;

import android.content.Intent;
import android.graphics.Typeface;
import android.media.MediaPlayer;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.os.SystemClock;
import android.speech.RecognizerIntent;
import android.speech.tts.TextToSpeech;
import android.speech.tts.UtteranceProgressListener;
import android.text.Layout;
import android.text.SpannableStringBuilder;
import android.text.Spanned;
import android.text.method.ScrollingMovementMethod;
import android.text.style.AbsoluteSizeSpan;
import android.text.style.ForegroundColorSpan;
import android.text.style.StyleSpan;
import android.view.View;
import android.view.Window;
import android.view.WindowManager;
import android.util.Base64;
import android.widget.TextView;

import androidx.activity.ComponentActivity;
import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.lifecycle.ViewModelProvider;

import com.personalassistant.app.R;
import com.personalassistant.app.model.Expression;
import com.personalassistant.app.model.VoiceAudio;
import com.personalassistant.app.model.AssistantUiState;
import com.personalassistant.app.viewmodel.AssistantViewModel;
import com.personalassistant.app.audio.WavCommandRecorder;
import com.personalassistant.app.logging.AppLog;
import com.personalassistant.app.wakeword.WakeWordService;

import java.util.ArrayList;
import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.util.Locale;

/**
 * A única tela do app: o rosto do assistente em tela cheia.
 *
 * Gestos (MVVM: a Activity é a View):
 *  - tocar no rosto  -> carinho/acordar;
 *  - segurar o rosto -> abre o microfone (reconhecimento de voz do sistema);
 *  - a resposta volta por texto na legenda e falada (TTS em pt-BR).
 */
public final class AvatarActivity extends ComponentActivity {

    /** Extra do WakeWordService: abrir ja escutando o comando (sem toque longo). */
    public static final String EXTRA_AUTO_LISTEN =
            "com.personalassistant.app.extra.AUTO_LISTEN";

    /** Intervalo do polling de progresso da fala (karaokê da legenda). */
    private static final long KARAOKE_TICK_MS = 180L;
    /** Cor quente da palavra em destaque no momento da fala. */
    private static final int CURRENT_WORD_COLOR = 0xFFFFD98A;
    /** Base da legenda: 17sp; faladas +2sp (19sp), atual +4sp (21sp). */
    private static final float SPOKEN_TEXT_SP = 19f;
    private static final float CURRENT_TEXT_SP = 21f;

    private AssistantViewModel viewModel;
    private AvatarView avatarView;
    private TextView captionView;
    private TextToSpeech tts;
    private boolean ttsReady;
    private MediaPlayer mediaPlayer;
    /** True entre o acionamento/clique longo e o fim da resposta (repouso). */
    private boolean captureInProgress;
    /** True depois que o comando foi enviado, ate a resposta terminar. */
    private boolean waitingForSpeechFinish;
    private boolean speechInterrupted;
    private WavCommandRecorder commandRecorder;

    private final WakeWordService.TriggerListener wakeTriggerListener =
            new WakeWordService.TriggerListener() {
                @Override
                public boolean onTrigger(String transcript) {
                    if (captureInProgress) {
                        return true;
                    }
                    AssistantUiState state = viewModel == null
                            ? null : viewModel.getState().getValue();
                    if (state != null
                            && state.expression == Expression.FALANDO) {
                        // Barge-in: "escuta" durante a resposta para o audio
                        // na hora e abre a nova escuta (um "parar" em seguida
                        // aborta essa gravacao no recorder).
                        stopCurrentSpeech();
                        startListening();
                        return true;
                    }
                    if (isConversationBusy()) {
                        return false;
                    }
                    startListening();
                    return true;
                }
            };

    // Karaokê: progresso estimado (MP3 real ou TTS local) -> palavra atual.
    private final Handler karaokeHandler = new Handler(Looper.getMainLooper());
    private final Runnable karaokeTick = this::onKaraokeTick;
    private boolean karaokeActive;
    private boolean karaokeFromPlayer;
    private String karaokeText = "";
    private int[] karaokeWordStarts = new int[0];
    private int[] karaokeWordEnds = new int[0];
    private long karaokeDurationMs;
    private long karaokeStartedAtMs;
    private int karaokeLastWordIndex = Integer.MIN_VALUE;

    private final ActivityResultLauncher<Intent> speechLauncher =
            registerForActivityResult(
                    new ActivityResultContracts.StartActivityForResult(), result -> {
                        if (result.getData() == null) {
                            viewModel.onListeningFailed();
                            resumeWakeDetector();
                            return;
                        }
                        ArrayList<String> matches = result.getData()
                                .getStringArrayListExtra(RecognizerIntent.EXTRA_RESULTS);
                        if (matches == null || matches.isEmpty()) {
                            viewModel.onListeningFailed();
                            resumeWakeDetector();
                            return;
                        }
                        String command = matches.get(0).trim();
                        if (command.length() < 2) {
                            AppLog.i("ZAIA_FLOW",
                                    "fragmento ignorado ( <2 chars): " + command);
                            viewModel.onListeningFailed();
                            resumeWakeDetector();
                            return;
                        }
                        waitingForSpeechFinish = true;
                        AppLog.i("ZAIA_FLOW",
                                "comando reconhecido: " + command);
                        viewModel.sendUserText(command);
                        resumeWakeDetector();
                    });

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);

        requestWindowFeature(Window.FEATURE_NO_TITLE);
        getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
        setContentView(R.layout.activity_avatar);

        avatarView = findViewById(R.id.avatar);
        captionView = findViewById(R.id.caption);
        // Sem isto a TextView não rola mesmo com maxHeight/scrollbars no XML.
        captionView.setMovementMethod(new ScrollingMovementMethod());

        AppLog.init(getApplicationContext());
        AppLog.i("ZAIA_FLOW", "AvatarActivity criada");
        WakeWordService.start(getApplicationContext());
        viewModel = new ViewModelProvider(
                this, new AssistantViewModelFactory(this))
                .get(AssistantViewModel.class);

        viewModel.getState().observe(this, state -> {
            if (state == null) {
                return;
            }
            avatarView.setExpression(state.expression);
            if (state.expression == Expression.FALANDO) {
                // Durante a fala o polling desenha os destaques: não apagar
                // os spans com o texto puro quando o estado FALANDO chega
                // depois do início do karaokê.
                if (!(karaokeActive && karaokeText.equals(state.caption))) {
                    captionView.setText(state.caption);
                    captionView.scrollTo(0, 0);
                }
            } else {
                // Fim/troca de estado: para o polling e volta à legenda simples.
                stopKaraokeAndRestore(state.caption);
                if (waitingForSpeechFinish) {
                    if (state.expression == Expression.NEUTRO
                            && AssistantUiState.IDLE_CAPTION.equals(state.caption)) {
                        // Resposta vazia (sem audio/TTS): volta ao repouso.
                        resumeWakeDetector();
                    } else if (state.expression == Expression.TRISTE
                            || state.expression == Expression.CONFUSO) {
                        // Erro/confirmacao sem evento de fala: retoma apos a
                        // legenda de erro (nao retomar no NEUTRO avulso).
                        karaokeHandler.postDelayed(new Runnable() {
                            @Override
                            public void run() {
                                resumeWakeDetector();
                            }
                        }, 7000L);
                    }
                }
            }
        });

        viewModel.getSpeakEvents().observe(this, text -> {
            if (text != null) {
                AppLog.i("ZAIA_FLOW", "resposta TTS: " + text);
            }
            if (text != null && ttsReady) {
                speak(text);
            } else if (text != null) {
                // Sem TTS utilizavel: legenda sem voz, mas libera o repouso.
                resumeWakeDetector();
            }
        });

        viewModel.getAudioEvents().observe(this, audio -> {
            if (audio != null) {
                AppLog.i("ZAIA_FLOW", "resposta MP3: " + audio.text);
                playMp3(audio);
            }
        });

        avatarView.setOnClickListener(v -> viewModel.onFaceTap());
        avatarView.setOnLongClickListener(v -> {
            startListening();
            return true;
        });

        initTts();
        handleAutoListen(getIntent());
    }

    private void startListening() {
        captureInProgress = true;
        pauseWakeDetector();
        AppLog.i("ZAIA_FLOW", "escuta de comando aberta");
        viewModel.onFaceLongPress();
        if (commandRecorder != null) {
            return;
        }
        commandRecorder = new WavCommandRecorder(
                getApplicationContext(), new WavCommandRecorder.Listener() {
                    @Override
                    public void onLevel(final double rms) {
                        karaokeHandler.post(new Runnable() {
                            @Override
                            public void run() {
                                float level = (float) ((rms - 250.0) / 2250.0);
                                if (level < 0f) {
                                    level = 0f;
                                } else if (level > 1f) {
                                    level = 1f;
                                }
                                avatarView.setListenLevel(level);
                            }
                        });
                    }

                    @Override
                    public void onFinished(final File file, final long durationMs) {
                        karaokeHandler.post(new Runnable() {
                            @Override
                            public void run() {
                                commandRecorder = null;
                                avatarView.setListenLevel(0f);
                                AppLog.i("ZAIA_FLOW", "audio gravado: "
                                        + file.length() + " bytes, "
                                        + durationMs + "ms");
                                sendRecordedAudio(file);
                            }
                        });
                    }

                    @Override
                    public void onError(final String message,
                                        final boolean useFallbackGoogle) {
                        karaokeHandler.post(new Runnable() {
                            @Override
                            public void run() {
                                commandRecorder = null;
                                avatarView.setListenLevel(0f);
                                AppLog.e("ZAIA_FLOW", "gravador: " + message);
                                if (useFallbackGoogle) {
                                    startGoogleListening();
                                } else {
                                    viewModel.onListeningFailed();
                                    resumeWakeDetector();
                                }
                            }
                        });
                    }

                    @Override
                    public void onAborted() {
                        karaokeHandler.post(new Runnable() {
                            @Override
                            public void run() {
                                commandRecorder = null;
                                avatarView.setListenLevel(0f);
                                AppLog.i("ZAIA_FLOW",
                                        "gravacao abortada pela palavra parar");
                                viewModel.onRecordingAborted();
                                resumeWakeDetector();
                            }
                        });
                    }
                }, WakeWordService.getSharedModel());
        commandRecorder.start();
    }

    /** Reserva apenas para falha de inicializacao do gravador proprio. */
    private void startGoogleListening() {
        Intent intent = new Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH);
        intent.putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL,
                RecognizerIntent.LANGUAGE_MODEL_FREE_FORM);
        intent.putExtra(RecognizerIntent.EXTRA_LANGUAGE, "pt-BR");
        intent.putExtra(RecognizerIntent.EXTRA_PROMPT, "Fale comigo");
        // Tolera pausas no meio do comando antes de encerrar a escuta.
        intent.putExtra(
                RecognizerIntent.EXTRA_SPEECH_INPUT_COMPLETE_SILENCE_LENGTH_MILLIS, 5000L);
        intent.putExtra(
                RecognizerIntent.EXTRA_SPEECH_INPUT_POSSIBLY_COMPLETE_SILENCE_LENGTH_MILLIS,
                5000L);
        try {
            speechLauncher.launch(intent);
        } catch (Exception ignored) {
            // Sem reconhecedor de voz neste aparelho: a legenda avisa.
            viewModel.onListeningFailed();
            resumeWakeDetector();
        }
    }

    private void sendRecordedAudio(final File file) {
        new Thread(new Runnable() {
            @Override
            public void run() {
                try {
                    byte[] bytes = readFile(file);
                    final String base64 = Base64.encodeToString(
                            bytes, Base64.NO_WRAP);
                    karaokeHandler.post(new Runnable() {
                        @Override
                        public void run() {
                            waitingForSpeechFinish = true;
                            viewModel.sendAudioMessage(base64, "audio/wav");
                            // Detector volta ja no envio: "escuta" durante a
                            // resposta interrompe a fala (barge-in).
                            resumeWakeDetector();
                        }
                    });
                } catch (Exception e) {
                    karaokeHandler.post(new Runnable() {
                        @Override
                        public void run() {
                            viewModel.onListeningFailed();
                            resumeWakeDetector();
                        }
                    });
                } finally {
                    file.delete();
                }
            }
        }, "zaia-send-audio").start();
    }

    private static byte[] readFile(File file) throws java.io.IOException {
        FileInputStream in = new FileInputStream(file);
        try {
            ByteArrayOutputStream out = new ByteArrayOutputStream();
            byte[] buffer = new byte[8192];
            int read;
            while ((read = in.read(buffer)) > 0) {
                out.write(buffer, 0, read);
            }
            return out.toByteArray();
        } finally {
            in.close();
        }
    }

    private void handleAutoListen(final Intent intent) {
        if (intent == null
                || !intent.getBooleanExtra(EXTRA_AUTO_LISTEN, false)
                || captureInProgress) {
            return;
        }
        AppLog.i("ZAIA_FLOW", "auto-listen recebido");
        if (isConversationBusy()) {
            forceResumeWakeDetector();
            return;
        }
        avatarView.post(new Runnable() {
            @Override
            public void run() {
                if (!captureInProgress) {
                    startListening();
                }
            }
        });
    }

    private boolean isConversationBusy() {
        if (viewModel == null) {
            return false;
        }
        AssistantUiState state = viewModel.getState().getValue();
        if (state == null) {
            return false;
        }
        return state.expression == Expression.OUVINDO
                || state.expression == Expression.PENSANDO
                || state.expression == Expression.FALANDO;
    }

    private void pauseWakeDetector() {
        WakeWordService.pause(getApplicationContext());
    }

    private void resumeWakeDetector() {
        if (!captureInProgress) {
            return;
        }
        captureInProgress = false;
        waitingForSpeechFinish = false;
        WakeWordService.resume(getApplicationContext());
    }

    /** Retomada mesmo sem captura em curso (ex.: acionamento durante a fala). */
    private void forceResumeWakeDetector() {
        captureInProgress = false;
        waitingForSpeechFinish = false;
        WakeWordService.resume(getApplicationContext());
    }

    @Override
    protected void onResume() {
        super.onResume();
        WakeWordService.setTriggerListener(wakeTriggerListener);
    }

    @Override
    protected void onPause() {
        WakeWordService.clearTriggerListener(wakeTriggerListener);
        super.onPause();
    }

    @Override
    protected void onNewIntent(Intent intent) {
        super.onNewIntent(intent);
        setIntent(intent);
        handleAutoListen(intent);
    }

    private void initTts() {
        tts = new TextToSpeech(this, status -> {
            if (status != TextToSpeech.SUCCESS) {
                return;
            }
            Locale ptBr = new Locale("pt", "BR");
            int languageResult = tts.isLanguageAvailable(ptBr) >= 0
                    ? tts.setLanguage(ptBr)
                    : TextToSpeech.LANG_NOT_SUPPORTED;
            // Sem pt-BR utilizavel, melhor so mostrar a legenda do que
            // "falar" portugues com a voz padrao errada do aparelho.
            ttsReady = languageResult >= 0;
            tts.setOnUtteranceProgressListener(new UtteranceProgressListener() {
                @Override
                public void onStart(String utteranceId) {
                }

                @Override
                public void onDone(String utteranceId) {
                    runOnUiThread(() -> {
                        if (speechInterrupted) {
                            speechInterrupted = false;
                            return;
                        }
                        stopKaraokeAndRestore();
                        viewModel.onSpeechFinished();
                        resumeWakeDetector();
                    });
                }

                @Override
                public void onError(String utteranceId) {
                    runOnUiThread(() -> {
                        if (speechInterrupted) {
                            speechInterrupted = false;
                            return;
                        }
                        stopKaraokeAndRestore();
                        viewModel.onSpeechFinished();
                        resumeWakeDetector();
                    });
                }
            });
        });
    }

    private void playMp3(VoiceAudio audio) {
        try {
            byte[] mp3 = Base64.decode(audio.dataBase64, Base64.DEFAULT);
            File out = new File(getCacheDir(), "reply-voice.mp3");
            FileOutputStream fos = new FileOutputStream(out);
            fos.write(mp3);
            fos.close();
            releasePlayer();
            mediaPlayer = new MediaPlayer();
            mediaPlayer.setDataSource(out.getAbsolutePath());
            mediaPlayer.setOnCompletionListener(mp -> {
                stopKaraokeAndRestore(audio.text);
                viewModel.onSpeechFinished();
                resumeWakeDetector();
            });
            mediaPlayer.setOnErrorListener((mp, what, extra) -> {
                stopKaraoke();
                if (ttsReady) {
                    speak(audio.text);
                } else {
                    stopKaraokeAndRestore(audio.text);
                    viewModel.onSpeechFinished();
                    resumeWakeDetector();
                }
                return true;
            });
            mediaPlayer.setOnPreparedListener(mp -> {
                mp.start();
                int durationMs = mp.getDuration();
                viewModel.onSpeechStarted(durationMs);
                // Duração real do MP3 guia o karaokê palavra a palavra.
                startKaraoke(audio.text, durationMs, true);
            });
            mediaPlayer.prepareAsync();
        } catch (Exception ignored) {
            if (ttsReady) {
                speak(audio.text);
            } else {
                viewModel.onSpeechFinished();
                resumeWakeDetector();
            }
        }
    }

    private void stopCurrentSpeech() {
        speechInterrupted = true;
        try {
            if (tts != null) {
                tts.stop();
            }
        } catch (Exception ignored) {
        }
        releasePlayer();
        stopKaraokeAndRestore(karaokeText);
        AppLog.i("ZAIA_FLOW", "fala interrompida por acionamento (escuta)");
        viewModel.onSpeechFinished();
    }

    private void releasePlayer() {
        // Player antigo não pode continuar alimentando o polling.
        stopKaraoke();
        if (mediaPlayer != null) {
            try {
                mediaPlayer.release();
            } catch (Exception ignored) {
            }
            mediaPlayer = null;
        }
    }

    private void speak(String text) {
        // Reserva local: o TTS do aparelho também lia o nome dos emoji;
        // falamos só letras, números e pontuação comum.
        String spoken = stripForSpeech(text);
        if (spoken.isEmpty()) {
            viewModel.onSpeechFinished();
            resumeWakeDetector();
            return;
        }
        Bundle params = new Bundle();
        // Sem callback de palavra no Android 5.1 (onRangeStart é API 26+):
        // o karaokê do TTS local usa o tempo decorrido sobre uma duração
        // estimada (~15 caracteres/segundo do texto efetivamente falado).
        startKaraoke(text, estimateTtsDurationMs(spoken), false);
        tts.speak(spoken, TextToSpeech.QUEUE_FLUSH, params, "assistant-reply");
    }

    private static long estimateTtsDurationMs(String spoken) {
        return Math.max(600L, spoken.length() * 1000L / 15L);
    }

    private static String stripForSpeech(String text) {
        if (text == null) {
            return "";
        }
        StringBuilder out = new StringBuilder();
        for (int i = 0; i < text.length();) {
            int cp = Character.codePointAt(text, i);
            i += Character.charCount(cp);
            if (Character.isLetterOrDigit(cp)
                    || cp == ' ' || cp == '\n' || cp == '\t'
                    || cp == '.' || cp == ',' || cp == '!' || cp == '?'
                    || cp == ';' || cp == ':' || cp == '(' || cp == ')'
                    || cp == '-' || cp == '/' || cp == '%' || cp == '\''
                    || cp == '"') {
                out.appendCodePoint(cp);
            }
        }
        return out.toString().replaceAll("\\s+", " ").trim();
    }

    // -- Karaokê da legenda: destaque + rolagem acompanhando a fala -----------

    private void startKaraoke(String text, long durationMs, boolean fromPlayer) {
        stopKaraoke();
        karaokeText = "";
        karaokeWordStarts = new int[0];
        karaokeWordEnds = new int[0];
        karaokeDurationMs = 0;
        if (text == null || text.trim().isEmpty() || durationMs <= 0
                || captionView == null) {
            return;
        }
        karaokeText = text;
        karaokeFromPlayer = fromPlayer;
        karaokeDurationMs = durationMs;
        karaokeStartedAtMs = SystemClock.elapsedRealtime();
        karaokeLastWordIndex = Integer.MIN_VALUE;
        int[][] words = tokenizeWords(text);
        karaokeWordStarts = words[0];
        karaokeWordEnds = words[1];
        if (karaokeWordStarts.length == 0) {
            return;
        }
        karaokeActive = true;
        onKaraokeTick();
    }

    /** Só para o polling; quem restaura a legenda simples é o chamador. */
    private void stopKaraoke() {
        karaokeHandler.removeCallbacks(karaokeTick);
        karaokeActive = false;
        karaokeLastWordIndex = Integer.MIN_VALUE;
    }

    private void stopKaraokeAndRestore() {
        stopKaraokeAndRestore(karaokeText);
    }

    private void stopKaraokeAndRestore(String plainText) {
        String restore = plainText == null ? karaokeText : plainText;
        stopKaraoke();
        if (captionView != null) {
            captionView.setText(restore);
            captionView.scrollTo(0, 0);
        }
        karaokeText = "";
        karaokeWordStarts = new int[0];
        karaokeWordEnds = new int[0];
        karaokeDurationMs = 0;
    }

    private void onKaraokeTick() {
        if (!karaokeActive) {
            return;
        }
        float fraction;
        if (karaokeFromPlayer) {
            MediaPlayer mp = mediaPlayer;
            if (mp == null) {
                stopKaraoke();
                return;
            }
            try {
                int duration = mp.getDuration();
                fraction = duration > 0
                        ? mp.getCurrentPosition() / (float) duration
                        : elapsedFraction();
            } catch (Exception ignored) {
                fraction = elapsedFraction();
            }
        } else {
            fraction = elapsedFraction();
        }
        if (fraction < 0f) {
            fraction = 0f;
        } else if (fraction > 1f) {
            fraction = 1f;
        }
        int wordIndex = wordIndexForFraction(karaokeWordStarts, karaokeWordEnds,
                fraction, karaokeText.length());
        if (wordIndex != karaokeLastWordIndex) {
            // Só re-renderiza quando a palavra muda: sem piscar a cada tick.
            karaokeLastWordIndex = wordIndex;
            renderKaraoke(wordIndex);
        }
        karaokeHandler.postDelayed(karaokeTick, KARAOKE_TICK_MS);
    }

    private float elapsedFraction() {
        if (karaokeDurationMs <= 0) {
            return 0f;
        }
        long elapsed = SystemClock.elapsedRealtime() - karaokeStartedAtMs;
        return elapsed / (float) karaokeDurationMs;
    }

    private void renderKaraoke(int currentIndex) {
        if (captionView == null || karaokeText.isEmpty()
                || karaokeWordStarts.length == 0) {
            return;
        }
        SpannableStringBuilder sb = new SpannableStringBuilder(karaokeText);
        float scaledDensity = getResources().getDisplayMetrics().scaledDensity;
        int spokenPx = Math.round(SPOKEN_TEXT_SP * scaledDensity);
        int currentPx = Math.round(CURRENT_TEXT_SP * scaledDensity);
        int wordCount = karaokeWordStarts.length;
        int offset;
        if (currentIndex >= wordCount) {
            applySpoken(sb, 0, karaokeText.length(), spokenPx);
            offset = karaokeWordStarts[wordCount - 1];
        } else {
            int safeIndex = Math.max(0, currentIndex);
            int start = karaokeWordStarts[safeIndex];
            int end = karaokeWordEnds[safeIndex];
            if (start > 0) {
                applySpoken(sb, 0, start, spokenPx);
            }
            sb.setSpan(new StyleSpan(Typeface.BOLD), start, end,
                    Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
            sb.setSpan(new AbsoluteSizeSpan(currentPx), start, end,
                    Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
            sb.setSpan(new ForegroundColorSpan(CURRENT_WORD_COLOR), start, end,
                    Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
            offset = start;
        }
        captionView.setText(sb);
        final int wordAtRender = currentIndex;
        final int offsetAtRender = offset;
        captionView.post(() -> {
            if (karaokeActive && karaokeLastWordIndex == wordAtRender) {
                scrollCaptionToOffset(offsetAtRender);
            }
        });
    }

    private static void applySpoken(SpannableStringBuilder sb, int start, int end,
                                    int sizePx) {
        sb.setSpan(new StyleSpan(Typeface.BOLD), start, end,
                Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
        sb.setSpan(new AbsoluteSizeSpan(sizePx), start, end,
                Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
    }

    private void scrollCaptionToOffset(int offset) {
        if (captionView == null) {
            return;
        }
        Layout layout = captionView.getLayout();
        if (layout == null || layout.getLineCount() == 0) {
            return;
        }
        int maxOffset = karaokeText.length() > 0 ? karaokeText.length() - 1 : 0;
        int safeOffset = Math.max(0, Math.min(offset, maxOffset));
        int line = layout.getLineForOffset(safeOffset);
        int lineTop = layout.getLineTop(line);
        int lineHeight = line + 1 < layout.getLineCount()
                ? layout.getLineTop(line + 1) - lineTop
                : Math.max(0, layout.getHeight() - lineTop);
        // Uma linha de contexto acima da palavra atual, sem passar do fim.
        int desired = Math.max(0, lineTop - lineHeight);
        int maxScroll = Math.max(0, layout.getHeight() - captionView.getHeight());
        if (desired > maxScroll) {
            desired = maxScroll;
        }
        captionView.scrollTo(0, desired);
    }

    /** Tokens por espaços: pares [início, fim) de cada palavra. */
    private static int[][] tokenizeWords(String text) {
        ArrayList<Integer> starts = new ArrayList<>();
        ArrayList<Integer> ends = new ArrayList<>();
        int i = 0;
        int n = text.length();
        while (i < n) {
            while (i < n && Character.isWhitespace(text.charAt(i))) {
                i++;
            }
            if (i >= n) {
                break;
            }
            int start = i;
            while (i < n && !Character.isWhitespace(text.charAt(i))) {
                i++;
            }
            starts.add(start);
            ends.add(i);
        }
        int[] startArray = new int[starts.size()];
        int[] endArray = new int[ends.size()];
        for (int j = 0; j < starts.size(); j++) {
            startArray[j] = starts.get(j);
            endArray[j] = ends.get(j);
        }
        return new int[][]{startArray, endArray};
    }

    /**
     * Fração da fala -> índice da palavra atual, por proporção de caracteres
     * acumulados. Retorna o nº de palavras quando a fala termina (tudo dito).
     */
    private static int wordIndexForFraction(int[] starts, int[] ends,
                                            float fraction, int textLength) {
        if (starts == null || starts.length == 0) {
            return -1;
        }
        if (fraction >= 1f || textLength <= 0) {
            return starts.length;
        }
        float target = fraction * textLength;
        for (int i = 0; i < ends.length; i++) {
            if (target < ends[i]) {
                return i;
            }
        }
        return starts.length;
    }

    @Override
    public void onWindowFocusChanged(boolean hasFocus) {
        super.onWindowFocusChanged(hasFocus);
        if (hasFocus) {
            // Tela cheia imersiva, como station de dock (API 19+).
            int flags = View.SYSTEM_UI_FLAG_LOW_PROFILE
                    | View.SYSTEM_UI_FLAG_FULLSCREEN
                    | View.SYSTEM_UI_FLAG_HIDE_NAVIGATION
                    | View.SYSTEM_UI_FLAG_IMMERSIVE_STICKY
                    | View.SYSTEM_UI_FLAG_LAYOUT_STABLE
                    | View.SYSTEM_UI_FLAG_LAYOUT_FULLSCREEN
                    | View.SYSTEM_UI_FLAG_LAYOUT_HIDE_NAVIGATION;
            getWindow().getDecorView().setSystemUiVisibility(flags);
        }
    }

    @Override
    protected void onDestroy() {
        if (commandRecorder != null) {
            commandRecorder.cancel();
            commandRecorder = null;
        }
        forceResumeWakeDetector();
        karaokeHandler.removeCallbacksAndMessages(null);
        stopKaraoke();
        releasePlayer();
        if (tts != null) {
            tts.stop();
            tts.shutdown();
            tts = null;
        }
        super.onDestroy();
    }
}
