package com.personalassistant.app.ui;

import android.Manifest;
import android.content.pm.PackageManager;
import android.os.Build;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.os.SystemClock;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.view.WindowManager;
import android.widget.LinearLayout;
import android.widget.TextView;

import androidx.activity.ComponentActivity;

import com.personalassistant.app.logging.AppLog;
import com.personalassistant.app.wakeword.VoskWakeWordDetector;

import java.util.Locale;

/**
 * Tela descartavel do spike de sensibilidade do "Zaia" (Vosk offline):
 * mostra transcricacoes, contagem de deteccoes e quase-deteccoes ("saia")
 * para o estudo no SM-T280 real. Nao e o fluxo do produto.
 */
public final class WakeWordTestActivity extends ComponentActivity {

    private static final int PERMISSION_REQUEST = 77;
    private static final int TEXT_COLOR = 0xFFFFF8E7;
    private static final int DIM_COLOR = 0xFFB9CBD8;
    private static final Locale PT_BR = new Locale("pt", "BR");

    private final Handler handler = new Handler(Looper.getMainLooper());
    private final Runnable clockTick = new Runnable() {
        @Override
        public void run() {
            updateClock();
            handler.postDelayed(this, 1000L);
        }
    };

    private TextView statusView;
    private TextView heardView;
    private TextView countsView;
    private TextView clockView;
    private TextView logView;

    private VoskWakeWordDetector detector;
    private boolean captureMode;
    private long startedAtMs;
    private int wakeCount;
    private int nearCount;
    private final StringBuilder eventLog = new StringBuilder();

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        captureMode = getIntent() != null
                && "capture".equals(getIntent().getStringExtra("mode"));
        AppLog.init(getApplicationContext());
        getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
        setContentView(buildLayout());
        addEvent("Tela de prototipo aberta. Aguardando permissao/microfone...");
    }

    @Override
    protected void onResume() {
        super.onResume();
        if (!hasPermissions()) {
            requestPermissionsIfNeeded();
            return;
        }
        startDetector();
    }

    @Override
    protected void onPause() {
        stopDetector();
        super.onPause();
    }

    @Override
    public void onRequestPermissionsResult(int requestCode, String[] permissions,
                                           int[] grantResults) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults);
        if (requestCode != PERMISSION_REQUEST) {
            return;
        }
        if (hasPermissions()) {
            startDetector();
        } else {
            statusView.setText("Sem permissao de microfone/arquivo: o prototipo nao ouve.");
            addEvent("Permissoes negadas pelo usuario.");
        }
    }

    private boolean hasPermissions() {
        if (Build.VERSION.SDK_INT < 23) {
            return true;
        }
        return checkSelfPermission(Manifest.permission.RECORD_AUDIO)
                == PackageManager.PERMISSION_GRANTED
                && checkSelfPermission(Manifest.permission.READ_EXTERNAL_STORAGE)
                == PackageManager.PERMISSION_GRANTED;
    }

    private void requestPermissionsIfNeeded() {
        if (Build.VERSION.SDK_INT >= 23) {
            requestPermissions(new String[]{
                    Manifest.permission.RECORD_AUDIO,
                    Manifest.permission.READ_EXTERNAL_STORAGE
            }, PERMISSION_REQUEST);
        }
    }

    private void startDetector() {
        if (detector != null) {
            return;
        }
        startedAtMs = SystemClock.elapsedRealtime();
        wakeCount = 0;
        nearCount = 0;
        eventLog.setLength(0);
        addEvent("Iniciando detector Vosk (modelo /sdcard/vosk-pt)...");
        updateCounts();
        detector = new VoskWakeWordDetector(new VoskWakeWordDetector.Listener() {
            @Override
            public void onStatus(String status) {
                statusView.setText(status);
            }

            @Override
            public void onHeard(String transcript) {
                heardView.setText("Ouviu agora: " + transcript);
            }

            @Override
            public void onWake(String transcript) {
                wakeCount++;
                updateCounts();
                statusView.setText("ACIONADO: " + transcript);
                addEvent("[" + elapsed() + "] ACIONOU #" + wakeCount + ": " + transcript);
            }

            @Override
            public void onNearWake(String transcript) {
                nearCount++;
                updateCounts();
                addEvent("[" + elapsed() + "] quase (saia) #" + nearCount + ": " + transcript);
            }

            @Override
            public void onModelReady(org.vosk.Model model) {
                // Tela de teste nao usa o modelo compartilhado.
            }

            @Override
            public void onError(String message) {
                statusView.setText(message);
                addEvent("ERRO: " + message);
            }
        });
        detector.start(captureMode);
        handler.removeCallbacks(clockTick);
        handler.post(clockTick);
    }

    private void stopDetector() {
        handler.removeCallbacks(clockTick);
        if (detector != null) {
            detector.stop();
            detector = null;
        }
    }

    private View buildLayout() {
        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setBackgroundColor(0xFF0B1D33);
        int pad = 48;
        root.setPadding(pad, pad, pad, pad);

        TextView title = textView("Prototipo Zaia (Vosk)", 26f, TEXT_COLOR);
        LinearLayout.LayoutParams titleParams = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        titleParams.bottomMargin = 24;
        root.addView(title, titleParams);

        statusView = textView("Preparando...", 20f, TEXT_COLOR);
        root.addView(statusView, blockParams());

        heardView = textView("Ouviu agora: -", 18f, DIM_COLOR);
        root.addView(heardView, blockParams());

        clockView = textView("Tempo ouvindo: 00:00", 18f, DIM_COLOR);
        root.addView(clockView, blockParams());

        countsView = textView("", 22f, TEXT_COLOR);
        root.addView(countsView, blockParams());

        TextView hint = textView(
                captureMode
                        ? "Modo captura: fale cada palavra sozinha, uma por vez, "
                                + "com pausa de 2s entre elas. A tela mostra o que o modelo entendeu."
                        : "Fale apenas a palavra de comando \"escuta\", "
                                + "sozinha, em voz normal. "
                                + "Depois repita de mais longe, mais baixo, e fique em silencio "
                                + "conversando/TV para falsos disparos.",
                16f, DIM_COLOR);
        root.addView(hint, blockParams());

        logView = textView("", 16f, DIM_COLOR);
        root.addView(logView, blockParams());

        return root;
    }

    private TextView textView(String text, float sizeSp, int color) {
        TextView view = new TextView(this);
        view.setText(text);
        view.setTextSize(sizeSp);
        view.setTextColor(color);
        view.setGravity(Gravity.LEFT);
        return view;
    }

    private LinearLayout.LayoutParams blockParams() {
        LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        params.bottomMargin = 20;
        return params;
    }

    private void updateClock() {
        clockView.setText("Tempo ouvindo: " + elapsed());
    }

    private void updateCounts() {
        countsView.setText("Acionamentos: " + wakeCount
                + "   |   Quase (saia): " + nearCount);
    }

    private void addEvent(String line) {
        eventLog.insert(0, line + "\n\n");
        if (eventLog.length() > 2400) {
            eventLog.setLength(2400);
        }
        if (logView != null) {
            logView.setText(eventLog.toString());
        }
    }

    private String elapsed() {
        long seconds = Math.max(0L,
                (SystemClock.elapsedRealtime() - startedAtMs) / 1000L);
        long minutes = seconds / 60L;
        long rest = seconds % 60L;
        return String.format(PT_BR, "%02d:%02d", minutes, rest);
    }
}
