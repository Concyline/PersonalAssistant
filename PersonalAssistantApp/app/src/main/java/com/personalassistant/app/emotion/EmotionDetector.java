package com.personalassistant.app.emotion;

import com.personalassistant.app.model.Expression;

/**
 * Emoção pela fala, por palavras-chave (como no Pet Face):
 * a expressão acompanha a resposta e o ViewModel a devolve ao neutro.
 * Classe pura, sem Android, para ser testável em JVM.
 */
public final class EmotionDetector {

    private EmotionDetector() {
    }

    public static Expression fromReply(String reply) {
        if (reply == null) {
            return Expression.NEUTRO;
        }
        String text = reply.toLowerCase();

        if (contains(text, "desculp", "sinto muito", "não pude", "infelizmente", "falha", "erro")) {
            return Expression.TRISTE;
        }
        if (contains(text, "uau", "surpre", "incrível", "nossa", "que legal")) {
            return Expression.SURPRESO;
        }
        if (contains(text, "irrit", "absurdo", "inaceitável", "revolt")) {
            return Expression.BRAVO;
        }
        if (contains(text, "amo", "adorei", "maravilh", "lindo", "amei")) {
            return Expression.APAIXONADO;
        }
        if (contains(text, "não entendi", "confus", "pode repetir")) {
            return Expression.CONFUSO;
        }
        if (contains(text, "pronto", "feito", "consegui", "tudo certo", "guardado",
                "anotado", "criado", "olá", "bom dia", "boa tarde", "boa noite")) {
            return Expression.FELIZ;
        }
        return Expression.NEUTRO;
    }

    private static boolean contains(String text, String... keys) {
        for (String key : keys) {
            if (text.contains(key)) {
                return true;
            }
        }
        return false;
    }
}
