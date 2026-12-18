package com.personalassistant.app.wakeword;

import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.app.Service;
import android.content.Context;
import android.content.Intent;
import android.os.Build;
import android.os.Handler;
import android.os.IBinder;
import android.os.Looper;
import android.os.PowerManager;
import android.util.Log;

import com.personalassistant.app.logging.AppLog;
import com.personalassistant.app.ui.AvatarActivity;

import org.vosk.Model;

/**
 * Servico em primeiro plano que mantem o detector Vosk de acionamento
 * sempre ativo (app aberto — caso principal —, fechado, tela apagada,
 * processo morto via START_STICKY ou reboot via BootReceiver).
 *
 * Ao detectar uma palavra de acionamento: pausa o detector, acorda a
 * AvatarActivity (ou abre escuta nela se ja estiver aberta) para capturar
 * o comando seguinte pelo fluxo existente. A activity pede PAUSE/RESUME:
 * pausa durante captura/resposta, retoma ao repouso no fim.
 */
public final class WakeWordService extends Service
        implements VoskWakeWordDetector.Listener {

    public interface TriggerListener {
        /** @return true se a activity aberta assumiu a captura do comando. */
        boolean onTrigger(String transcript);
    }

    private static final String TAG = "ZAIA_WAKE";
    private static final String ACTION_PAUSE =
            "com.personalassistant.app.action.WAKE_PAUSE";
    private static final String ACTION_RESUME =
            "com.personalassistant.app.action.WAKE_RESUME";
    private static final String CHANNEL_ID = "zaia_wakeword";
    private static final int NOTIFICATION_ID = 1;

    private static volatile TriggerListener activityListener;
    private static volatile Model sharedModel;

    public static Model getSharedModel() {
        return sharedModel;
    }

    private VoskWakeWordDetector detector;
    private PowerManager.WakeLock wakeLock;
    private final Handler mainHandler = new Handler(Looper.getMainLooper());
    private final Runnable resumeDetectorTask = new Runnable() {
        @Override
        public void run() {
            if (detector != null) {
                detector.resumeListening();
            }
        }
    };

    public static void setTriggerListener(TriggerListener listener) {
        activityListener = listener;
    }

    public static void clearTriggerListener(TriggerListener listener) {
        if (activityListener == listener) {
            activityListener = null;
        }
    }

    public static void start(Context context) {
        Intent intent = new Intent(context, WakeWordService.class);
        if (Build.VERSION.SDK_INT >= 26) {
            context.startForegroundService(intent);
        } else {
            context.startService(intent);
        }
    }

    public static void pause(Context context) {
        Intent intent = new Intent(context, WakeWordService.class);
        intent.setAction(ACTION_PAUSE);
        context.startService(intent);
    }

    public static void resume(Context context) {
        Intent intent = new Intent(context, WakeWordService.class);
        intent.setAction(ACTION_RESUME);
        context.startService(intent);
    }

    @Override
    public void onCreate() {
        super.onCreate();
        AppLog.init(getApplicationContext());
        AppLog.i(TAG, "servico criado");
        startForeground(NOTIFICATION_ID, buildNotification());
        ensureDetector();
    }

    @Override
    public int onStartCommand(Intent intent, int flags, int startId) {
        ensureDetector();
        String action = intent == null ? null : intent.getAction();
        AppLog.i(TAG, "onStartCommand action=" + action);
        if (ACTION_PAUSE.equals(action)) {
            if (detector != null) {
                detector.pauseListening();
            }
        } else if (ACTION_RESUME.equals(action)) {
            scheduleResumeDetector();
        }
        return START_STICKY;
    }

    @Override
    public IBinder onBind(Intent intent) {
        return null;
    }

    @Override
    public void onDestroy() {
        AppLog.i(TAG, "servico destruido");
        if (detector != null) {
            detector.stop();
            detector = null;
        }
        releaseWakeLock();
        super.onDestroy();
    }

    private void scheduleResumeDetector() {
        // Espera o reconhecedor de comandos liberar o microfone antes de
        // retomar o Vosk (evita "Microphone might be already in use").
        mainHandler.removeCallbacks(resumeDetectorTask);
        mainHandler.postDelayed(resumeDetectorTask, 1500L);
    }

    private void ensureDetector() {
        if (detector == null) {
            detector = new VoskWakeWordDetector(this);
            detector.start(false);
        }
    }

    @Override
    public void onStatus(String status) {
        AppLog.i(TAG, "status: " + status);
    }

    @Override
    public void onHeard(String transcript) {
        // O detector ja registra no log; aqui nao ha UI para atualizar.
    }

    @Override
    public void onWake(String transcript) {
        AppLog.i(TAG, "trigger: " + transcript);
        if (detector != null) {
            detector.pauseListening();
        }
        TriggerListener listener = activityListener;
        if (listener != null && listener.onTrigger(transcript)) {
            return;
        }
        acquireWakeLock();
        Intent intent = new Intent(this, AvatarActivity.class);
        intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK
                | Intent.FLAG_ACTIVITY_CLEAR_TOP
                | Intent.FLAG_ACTIVITY_SINGLE_TOP);
        intent.putExtra(AvatarActivity.EXTRA_AUTO_LISTEN, true);
        try {
            startActivity(intent);
        } catch (Exception e) {
            AppLog.e(TAG, "failed to open AvatarActivity", e);
            scheduleResumeDetector();
        }
    }

    @Override
    public void onNearWake(String transcript) {
        // Legado do prototipo: "saia" agora e acionador pleno (esta na lista).
    }

    @Override
    public void onModelReady(Model model) {
        sharedModel = model;
        AppLog.i(TAG, "modelo compartilhado com o gravador");
    }

    @Override
    public void onError(String message) {
        AppLog.e(TAG, "error: " + message);
    }

    private Notification buildNotification() {
        Intent launch = new Intent(this, AvatarActivity.class);
        launch.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK
                | Intent.FLAG_ACTIVITY_CLEAR_TOP
                | Intent.FLAG_ACTIVITY_SINGLE_TOP);
        PendingIntent pendingIntent = PendingIntent.getActivity(
                this, 0, launch, PendingIntent.FLAG_UPDATE_CURRENT);

        Notification.Builder builder;
        if (Build.VERSION.SDK_INT >= 26) {
            NotificationManager manager =
                    (NotificationManager) getSystemService(NOTIFICATION_SERVICE);
            if (manager != null
                    && manager.getNotificationChannel(CHANNEL_ID) == null) {
                manager.createNotificationChannel(new NotificationChannel(
                        CHANNEL_ID, "Zaia ouvindo", NotificationManager.IMPORTANCE_LOW));
            }
            builder = new Notification.Builder(this, CHANNEL_ID);
        } else {
            builder = new Notification.Builder(this);
        }
        return builder
                .setSmallIcon(android.R.drawable.ic_dialog_info)
                .setContentTitle("Zaia em repouso")
                .setContentText("Diga uma palavra de acionamento")
                .setContentIntent(pendingIntent)
                .setOngoing(true)
                .build();
    }

    private void acquireWakeLock() {
        try {
            PowerManager manager =
                    (PowerManager) getSystemService(POWER_SERVICE);
            if (manager == null) {
                return;
            }
            if (wakeLock == null) {
                wakeLock = manager.newWakeLock(
                        PowerManager.FULL_WAKE_LOCK
                                | PowerManager.ACQUIRE_CAUSES_WAKEUP
                                | PowerManager.ON_AFTER_RELEASE,
                        "ZaiaWake::Trigger");
            }
            wakeLock.acquire(20000L);
        } catch (Exception e) {
            AppLog.e(TAG, "wake lock failed", e);
        }
    }

    private void releaseWakeLock() {
        try {
            if (wakeLock != null && wakeLock.isHeld()) {
                wakeLock.release();
            }
        } catch (Exception ignored) {
        }
        wakeLock = null;
    }
}
