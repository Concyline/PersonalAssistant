package com.personalassistant.app.logging;

import android.content.Context;
import android.util.Log;

import java.io.BufferedWriter;
import java.io.File;
import java.io.FileWriter;
import java.io.IOException;
import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.Locale;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/**
 * Log persistente do app em arquivo (logs/zaia.log, com rotacao simples),
 * espelhado no logcat. Um unico writer em background para nao travar a UI
 * do tablet antigo. Uso: AppLog.init(context) no inicio do processo e
 * AppLog.i/w/e(TAG, mensagem) nos pontos de interesse (acionamento,
 * comando, resposta, erros) — nunca segredos nem conteudo de audio.
 */
public final class AppLog {

    private static final long MAX_FILE_BYTES = 1024L * 1024L;
    private static final Locale PT_BR = new Locale("pt", "BR");

    private static volatile boolean initialized;
    private static volatile File logFile;
    private static volatile ExecutorService writer;

    private AppLog() {
    }

    public static synchronized void init(Context context) {
        if (initialized || context == null) {
            return;
        }
        initialized = true;
        File dir = null;
        try {
            File external = context.getExternalFilesDir(null);
            if (external != null) {
                dir = new File(external, "logs");
            }
        } catch (Exception ignored) {
        }
        if (dir == null) {
            dir = new File(context.getFilesDir(), "logs");
        }
        try {
            if (!dir.exists()) {
                dir.mkdirs();
            }
            logFile = new File(dir, "zaia.log");
        } catch (Exception ignored) {
            logFile = null;
        }
        writer = Executors.newSingleThreadExecutor();
        if (logFile != null) {
            i("AppLog", "log iniciado em " + logFile.getAbsolutePath());
        }
    }

    public static void i(String tag, String message) {
        Log.i(tag, message);
        write("I", tag, message, null);
    }

    public static void w(String tag, String message) {
        Log.w(tag, message);
        write("W", tag, message, null);
    }

    public static void e(String tag, String message) {
        Log.e(tag, message);
        write("E", tag, message, null);
    }

    public static void e(String tag, String message, Throwable error) {
        Log.e(tag, message, error);
        write("E", tag, message + " [" + error + "]", null);
    }

    private static void write(final String level, final String tag,
                              final String message, final Throwable ignored) {
        ExecutorService executor = writer;
        final File file = logFile;
        if (executor == null || file == null || message == null) {
            return;
        }
        executor.execute(new Runnable() {
            @Override
            public void run() {
                BufferedWriter out = null;
                try {
                    rotateIfNeeded(file);
                    String time = new SimpleDateFormat(
                            "yyyy-MM-dd HH:mm:ss.SSS", PT_BR)
                            .format(new Date());
                    out = new BufferedWriter(new FileWriter(file, true));
                    out.write(time);
                    out.write(" ");
                    out.write(level);
                    out.write("/");
                    out.write(tag);
                    out.write(": ");
                    out.write(message);
                    out.write("\n");
                } catch (IOException ignored) {
                    // Log nunca derruba o app: falha de escrita e silenciosa.
                } finally {
                    if (out != null) {
                        try {
                            out.close();
                        } catch (IOException ignored2) {
                        }
                    }
                }
            }
        });
    }

    private static void rotateIfNeeded(File file) {
        if (!file.exists() || file.length() < MAX_FILE_BYTES) {
            return;
        }
        File dir = file.getParentFile();
        if (dir == null) {
            return;
        }
        File second = new File(dir, "zaia-2.log");
        File first = new File(dir, "zaia-1.log");
        if (second.exists()) {
            second.delete();
        }
        if (first.exists()) {
            first.renameTo(second);
        }
        file.renameTo(first);
    }
}
