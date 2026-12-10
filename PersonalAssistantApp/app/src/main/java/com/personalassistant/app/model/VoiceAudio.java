package com.personalassistant.app.model;

/** Resposta falada da ZaIA: texto + MP3 em base64 sintetizado no servidor. */
public final class VoiceAudio {

    public final String text;
    public final String dataBase64;
    public final String mimeType;

    public VoiceAudio(String text, String dataBase64, String mimeType) {
        this.text = text == null ? "" : text;
        this.dataBase64 = dataBase64 == null ? "" : dataBase64;
        this.mimeType = mimeType == null ? "" : mimeType;
    }
}
