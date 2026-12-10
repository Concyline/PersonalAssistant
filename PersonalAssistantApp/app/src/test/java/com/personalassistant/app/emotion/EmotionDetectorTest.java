package com.personalassistant.app.emotion;

import com.personalassistant.app.model.Expression;

import org.junit.Test;

import static org.junit.Assert.assertEquals;

public class EmotionDetectorTest {

    @Test
    public void apologyMapsToSad() {
        assertEquals(Expression.TRISTE,
                EmotionDetector.fromReply("Desculpe, não pude concluir isso."));
    }

    @Test
    public void doneMapsToHappy() {
        assertEquals(Expression.FELIZ,
                EmotionDetector.fromReply("Pronto, tarefa criada para amanhã."));
    }

    @Test
    public void surpriseMapsToSurprised() {
        assertEquals(Expression.SURPRESO,
                EmotionDetector.fromReply("Uau, você tem três tarefas hoje!"));
    }

    @Test
    public void neutralReplyStaysNeutral() {
        assertEquals(Expression.NEUTRO,
                EmotionDetector.fromReply("Sua agenda de hoje está vazia."));
        assertEquals(Expression.NEUTRO, EmotionDetector.fromReply(null));
    }
}
