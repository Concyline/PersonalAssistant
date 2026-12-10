package com.personalassistant.app.ui;

import android.content.Intent;
import android.media.MediaPlayer;
import android.os.Bundle;
import android.speech.RecognizerIntent;
import android.speech.tts.TextToSpeech;
import android.speech.tts.UtteranceProgressListener;
import android.view.View;
import android.view.Window;
import android.view.WindowManager;
import android.view.inputmethod.EditorInfo;
import android.view.inputmethod.InputMethodManager;
import android.util.Base64;
import android.widget.Button;
import android.widget.EditText;
import android.widget.TextView;

import androidx.activity.ComponentActivity;
import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.lifecycle.ViewModelProvider;

import com.personalassistant.app.R;
import com.personalassistant.app.model.VoiceAudio;
import com.personalassistant.app.viewmodel.AssistantViewModel;

import java.util.ArrayList;
import java.io.File;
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

    private AssistantViewModel viewModel;
    private AvatarView avatarView;
    private TextView captionView;
    // TEMPORÁRIO: campo de texto do topo (ver layout/activity_avatar.xml).
    private EditText queryInput;
    private TextToSpeech tts;
    private boolean ttsReady;
    private MediaPlayer mediaPlayer;

    private final ActivityResultLauncher<Intent> speechLauncher =
            registerForActivityResult(
                    new ActivityResultContracts.StartActivityForResult(), result -> {
                        if (result.getData() == null) {
                            viewModel.onListeningFailed();
                            return;
                        }
                        ArrayList<String> matches = result.getData()
                                .getStringArrayListExtra(RecognizerIntent.EXTRA_RESULTS);
                        if (matches == null || matches.isEmpty()) {
                            viewModel.onListeningFailed();
                            return;
                        }
                        viewModel.sendUserText(matches.get(0));
                    });

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);

        requestWindowFeature(Window.FEATURE_NO_TITLE);
        getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
        setContentView(R.layout.activity_avatar);

        avatarView = findViewById(R.id.avatar);
        queryInput = findViewById(R.id.queryInput);
        captionView = findViewById(R.id.caption);

        viewModel = new ViewModelProvider(
                this, new AssistantViewModelFactory(this))
                .get(AssistantViewModel.class);

        viewModel.getState().observe(this, state -> {
            if (state == null) {
                return;
            }
            avatarView.setExpression(state.expression);
            captionView.setText(state.caption);
        });

        viewModel.getSpeakEvents().observe(this, text -> {
            if (text != null && ttsReady) {
                speak(text);
            }
        });

        viewModel.getAudioEvents().observe(this, audio -> {
            if (audio != null) {
                playMp3(audio);
            }
        });

        // TEMPORÁRIO: enviar o texto digitado como se tivesse sido falado.
        Button sendButton = findViewById(R.id.sendButton);
        sendButton.setOnClickListener(v -> submitQuery());
        queryInput.setOnEditorActionListener((v, actionId, event) -> {
            if (actionId == EditorInfo.IME_ACTION_SEND
                    || actionId == EditorInfo.IME_ACTION_DONE) {
                submitQuery();
                return true;
            }
            return false;
        });

        avatarView.setOnClickListener(v -> viewModel.onFaceTap());
        avatarView.setOnLongClickListener(v -> {
            startListening();
            return true;
        });

        initTts();
    }

    private void submitQuery() {
        String text = queryInput.getText().toString().trim();
        if (text.isEmpty()) {
            return;
        }
        viewModel.sendUserText(text);
        queryInput.setText("");
        queryInput.clearFocus();
        InputMethodManager imm = (InputMethodManager) getSystemService(INPUT_METHOD_SERVICE);
        if (imm != null) {
            imm.hideSoftInputFromWindow(queryInput.getWindowToken(), 0);
        }
    }

    private void startListening() {
        viewModel.onFaceLongPress();
        Intent intent = new Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH);
        intent.putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL,
                RecognizerIntent.LANGUAGE_MODEL_FREE_FORM);
        intent.putExtra(RecognizerIntent.EXTRA_LANGUAGE, "pt-BR");
        intent.putExtra(RecognizerIntent.EXTRA_PROMPT, "Fale comigo");
        try {
            speechLauncher.launch(intent);
        } catch (Exception ignored) {
            // Sem reconhecedor de voz neste aparelho: a legenda avisa.
            viewModel.onListeningFailed();
        }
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
                    runOnUiThread(() -> viewModel.onSpeechFinished());
                }

                @Override
                public void onError(String utteranceId) {
                    runOnUiThread(() -> viewModel.onSpeechFinished());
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
            mediaPlayer.setOnCompletionListener(mp -> viewModel.onSpeechFinished());
            mediaPlayer.setOnErrorListener((mp, what, extra) -> {
                if (ttsReady) {
                    speak(audio.text);
                } else {
                    viewModel.onSpeechFinished();
                }
                return true;
            });
            mediaPlayer.setOnPreparedListener(mp -> {
                mp.start();
                viewModel.onSpeechStarted(mp.getDuration());
            });
            mediaPlayer.prepareAsync();
        } catch (Exception ignored) {
            if (ttsReady) {
                speak(audio.text);
            } else {
                viewModel.onSpeechFinished();
            }
        }
    }

    private void releasePlayer() {
        if (mediaPlayer != null) {
            try {
                mediaPlayer.release();
            } catch (Exception ignored) {
            }
            mediaPlayer = null;
        }
    }

    private void speak(String text) {
        Bundle params = new Bundle();
        tts.speak(text, TextToSpeech.QUEUE_FLUSH, params, "assistant-reply");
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
        releasePlayer();
        if (tts != null) {
            tts.stop();
            tts.shutdown();
            tts = null;
        }
        super.onDestroy();
    }
}
