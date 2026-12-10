package com.personalassistant.app.model;

/** Estado imutável que a View observa (MVVM: estado -> LiveData -> tela). */
public final class AssistantUiState {

    public static final String IDLE_CAPTION = "Toque no rosto ou segure para falar";

    public final Expression expression;
    public final String caption;

    public AssistantUiState(Expression expression, String caption) {
        this.expression = expression;
        this.caption = caption == null ? "" : caption;
    }

    public static AssistantUiState idle() {
        return new AssistantUiState(Expression.NEUTRO, IDLE_CAPTION);
    }
}
