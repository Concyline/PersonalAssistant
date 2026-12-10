package com.personalassistant.app.data;

import android.content.Context;

import androidx.test.core.app.ApplicationProvider;
import androidx.test.ext.junit.runners.AndroidJUnit4;

import org.junit.Test;
import org.junit.runner.RunWith;

import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicReference;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

/**
 * Teste de instrumentação: exercita o repositório real (com a chave embutida
 * no BuildConfig) a partir do processo do app rodando no emulador/dispositivo,
 * contra o canal Android da ZaIA em produção.
 */
@RunWith(AndroidJUnit4.class)
public class AndroidChannelRepositoryTest {

    @Test
    public void sendMessageReceivesReplyFromZaia() throws Exception {
        Context context = ApplicationProvider.getApplicationContext();
        AgentConfig config = AgentConfig.fromBuildConfig();
        assertFalse("ANDROID_API_KEY vazia no build (use -PandroidApiKey=...)",
                config.apiKey.isEmpty());

        AndroidChannelRepository repository = new AndroidChannelRepository(context, config);

        final CountDownLatch latch = new CountDownLatch(1);
        final AtomicReference<String> reply = new AtomicReference<>("");
        final AtomicReference<String> audioB64 = new AtomicReference<>("");
        final AtomicReference<String> error = new AtomicReference<>(null);
        final AtomicBoolean awaiting = new AtomicBoolean(false);

        repository.sendMessage(
                "Qual e a minha agenda de hoje? Responda de forma curta.",
                new AssistantRepository.Callback() {
                    @Override
                    public void onPartialReply(String text) {
                    }

                    @Override
                    public void onReply(String text, String audioBase64, String audioMimeType) {
                        reply.set(text == null ? "" : text);
                        audioB64.set(audioBase64 == null ? "" : audioBase64);
                        latch.countDown();
                    }

                    @Override
                    public void onAwaitingInput() {
                        awaiting.set(true);
                        latch.countDown();
                    }

                    @Override
                    public void onError(String message) {
                        error.set(message);
                        latch.countDown();
                    }
                });

        assertTrue("Timeout esperando a Zaia responder",
                latch.await(180, TimeUnit.SECONDS));
        assertEquals(null, error.get());
        assertFalse("Turno nao deveria pausar por interacao", awaiting.get());
        assertFalse("Reply da Zaia veio vazio", reply.get().trim().isEmpty());
        assertTrue("Audio MP3 da Zaia nao retornou", audioB64.get().length() > 10000);
    }
}
