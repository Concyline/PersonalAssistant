package com.personalassistant.app.wakeword;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;

import com.personalassistant.app.logging.AppLog;

/** Religa o servico de acionamento apos reiniciar o tablet. */
public final class BootReceiver extends BroadcastReceiver {

    @Override
    public void onReceive(Context context, Intent intent) {
        if (intent != null
                && Intent.ACTION_BOOT_COMPLETED.equals(intent.getAction())) {
            AppLog.init(context.getApplicationContext());
            AppLog.i("ZAIA_WAKE", "boot completed: iniciando servico");
            WakeWordService.start(context.getApplicationContext());
        }
    }
}
