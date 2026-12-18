package com.personalassistant.app.ui;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RectF;
import android.os.Handler;
import android.os.Looper;
import android.util.AttributeSet;
import android.view.View;

import java.util.Random;

import com.personalassistant.app.model.Expression;

/**
 * O rosto do assistente, desenhado em Canvas (sem imagens nem filtros,
 * como o Pet Face do artigo): olhos arredondados brilhantes e boquinha,
 * variando por expressão. Piscar e boca falando são animações baratas,
 * para rodar bem num tablet antigo com Android 5.1.
 */
public final class AvatarView extends View {

    private Expression expression = Expression.NEUTRO;
    // Piscada por tempo (não binária): de {@code blinkStartMs} deriva-se o
    // fator de abertura do olho em cada frame (1 aberto -> 0 fechado).
    private static final long BLINK_CLOSE_MS = 90;
    private static final long BLINK_HOLD_MS = 60;
    private static final long BLINK_OPEN_MS = 160;
    private static final long BLINK_TOTAL_MS =
            BLINK_CLOSE_MS + BLINK_HOLD_MS + BLINK_OPEN_MS;
    // Pedido do Áureo: olhos abertos por pelo menos 10 minutos com o app aberto.
    private static final long BLINK_INTERVAL_MS = 10L * 60L * 1000L;
    private long blinkStartMs;
    // Valores exibidos das expressões: deslizam (lerp) para os alvos do
    // switch, sem saltos quando a expressão muda.
    private float dispLeftScale = 1f;
    private float dispRightScale = 1f;
    private float dispLeftTilt;
    private float dispRightTilt;
    private float dispLeftYOffset;
    private float dispRightYOffset;
    private float dispEyeHFactor = 1.30f;
    /** Início do "pop" suave (escala do conjunto) na troca de expressão. */
    private long expressionChangeMs;
    private boolean mouthOpenPhase;
    /** Micro gesto de boca (meio-sorriso assimétrico) em andamento. */
    private boolean mouthSmirk;
    /** Olhar que perambula, com transição suave (lerp no draw). */
    private float gazeX;
    private float gazeY;
    private float gazeTargetX;
    private float gazeTargetY;
    // Nivel de voz ao vivo (0..1) durante OUVINDO, vindo do gravador.
    private float listenLevel;
    private float listenLevelTarget;
    private long listenLevelUpdatedMs;
    private long sparkleBurstStartMs;
    // Reação sorteada a cada toque/carinho (nunca repete a anterior na sequência).
    private static final int TAP_SPARKLE = 0;
    private static final int TAP_HAPPY = 1;
    private static final int TAP_WINK = 2;
    private static final int TAP_SURPRISED = 3;
    private static final int TAP_SLEEPY = 4;
    private static final int TAP_CURIOUS = 5;
    private int tapVariant = TAP_SPARKLE;
    private int lastTapVariant = -1;
    private boolean winkLeft;
    private final Random random = new Random();

    private final Paint eyePaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint mouthPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint decorPaint = new Paint(Paint.ANTI_ALIAS_FLAG);

    private final Handler handler = new Handler(Looper.getMainLooper());
    private final Runnable blinkRunnable = new Runnable() {
        @Override
        public void run() {
            // Só registra o início: a abertura em cada frame vem do tempo
            // decorrido (fechar/segurar/abrir), sem liga-desliga binário.
            blinkStartMs = System.currentTimeMillis();
            invalidate();
            handler.postDelayed(new Runnable() {
                @Override
                public void run() {
                    blinkStartMs = 0;
                    invalidate();
                    scheduleBlink();
                }
            }, BLINK_TOTAL_MS);
        }
    };
    private final Runnable mouthGestureRunnable = new Runnable() {
        @Override
        public void run() {
            if (expression == Expression.NEUTRO) {
                mouthSmirk = true;
                invalidate();
                handler.postDelayed(new Runnable() {
                    @Override
                    public void run() {
                        mouthSmirk = false;
                        invalidate();
                        scheduleMouthGesture();
                    }
                }, 700 + random.nextInt(700));
            } else {
                scheduleMouthGesture();
            }
        }
    };
    private final Runnable speakingRunnable = new Runnable() {
        @Override
        public void run() {
            if (expression != Expression.FALANDO) {
                return;
            }
            mouthOpenPhase = !mouthOpenPhase;
            invalidate();
            handler.postDelayed(this, 140);
        }
    };
    /**
     * Redesenho contínuo barato (~20fps): respiração, olhar, piscada por
     * fases e pop. 50ms (não 90ms) porque a fase de fechar dura ~90ms:
     * com 90ms ela cabia num só frame e a piscada voltava a ser binária.
     * Continua barato no SM-T280: são poucos arcos/ovais por frame.
     */
    private final Runnable frameRunnable = new Runnable() {
        @Override
        public void run() {
            invalidate();
            handler.postDelayed(this, 50);
        }
    };
    private final Runnable glanceRunnable = new Runnable() {
        @Override
        public void run() {
            float unitRef = Math.min(getWidth(), getHeight());
            if (unitRef <= 0) {
                scheduleGlance();
                return;
            }
            int roll = random.nextInt(100);
            if (roll < 45) {
                gazeTargetX = 0;
                gazeTargetY = 0;
            } else if (roll < 62) {
                gazeTargetX = -unitRef * 0.020f;
                gazeTargetY = 0;
            } else if (roll < 79) {
                gazeTargetX = unitRef * 0.020f;
                gazeTargetY = 0;
            } else if (roll < 90) {
                gazeTargetX = 0;
                gazeTargetY = -unitRef * 0.014f;
            } else {
                gazeTargetX = 0;
                gazeTargetY = unitRef * 0.010f;
            }
            scheduleGlance();
        }
    };

    public AvatarView(Context context, AttributeSet attrs) {
        super(context, attrs);
        eyePaint.setStyle(Paint.Style.FILL);
        mouthPaint.setStyle(Paint.Style.STROKE);
        mouthPaint.setStrokeCap(Paint.Cap.ROUND);
        decorPaint.setStyle(Paint.Style.FILL);
        scheduleBlink();
        scheduleMouthGesture();
        scheduleGlance();
        handler.post(frameRunnable);
    }

    public void setExpression(Expression newExpression) {
        if (newExpression == null) {
            return;
        }
        boolean changed = newExpression != expression;
        expression = newExpression;
        mouthSmirk = false;
        // Pop na troca de expressão; no toque (APAIXONADO) também, mesmo
        // que a expressão anterior já fosse APAIXONADO (nova reação).
        if (changed || expression == Expression.APAIXONADO) {
            expressionChangeMs = System.currentTimeMillis();
        }
        if (expression == Expression.APAIXONADO) {
            sparkleBurstStartMs = System.currentTimeMillis();
            // Cada toque sorteia uma reação nova (sem repetir a anterior).
            int variant;
            do {
                variant = random.nextInt(6);
            } while (variant == lastTapVariant);
            tapVariant = variant;
            lastTapVariant = variant;
            winkLeft = random.nextBoolean();
        }
        handler.removeCallbacks(speakingRunnable);
        if (expression == Expression.FALANDO) {
            handler.post(speakingRunnable);
        }
        invalidate();
    }

    public Expression getExpression() {
        return expression;
    }

    /** Chamado pelo gravador com o nivel da voz (0..1) durante a escuta. */
    public void setListenLevel(float level) {
        listenLevelTarget = Math.max(0f, Math.min(1f, level));
        listenLevelUpdatedMs = System.currentTimeMillis();
    }

    private void scheduleGlance() {
        handler.postDelayed(glanceRunnable, 3500 + random.nextInt(6500));
    }

    private void scheduleMouthGesture() {
        handler.postDelayed(mouthGestureRunnable, 6000 + random.nextInt(8000));
    }

    private void scheduleBlink() {
        handler.postDelayed(blinkRunnable, BLINK_INTERVAL_MS);
    }

    @Override
    protected void onDraw(Canvas canvas) {
        super.onDraw(canvas);

        float w = getWidth();
        float h = getHeight();
        if (w == 0 || h == 0) {
            return;
        }
        float cx = w / 2f;
        float cy = h / 2f;
        float unit = Math.min(w, h);
        long now = System.currentTimeMillis();
        float eyeW = unit * 0.150f;
        float eyeGap = unit * 0.150f; // distância do centro a cada olho
        float eyeY = cy - unit * 0.045f;
        // Respiração sutil: o rosto inteiro sobe/desce de leve.
        float bob = (float) Math.sin(now / 1600.0) * unit * 0.005f;
        eyeY += bob;
        gazeX += (gazeTargetX - gazeX) * 0.18f;
        gazeY += (gazeTargetY - gazeY) * 0.18f;
        if (now - listenLevelUpdatedMs > 350L) {
            listenLevelTarget = 0f;
        }
        listenLevel += (listenLevelTarget - listenLevel) * 0.35f;

        int color = eyeColor(expression);
        eyePaint.setColor(color);
        eyePaint.setShadowLayer(dp(14), 0, 0, color);
        float densityJitter = 0f;
        if (expression == Expression.FRIO) {
            densityJitter = (float) Math.sin(now / 90.0) * dp(2);
        }

        float leftX = cx - eyeGap + densityJitter + gazeX;
        float rightX = cx + eyeGap + densityJitter + gazeX;

        // Alvos da expressão atual; os valores exibidos (disp*) deslizam
        // até eles a cada frame, então trocar de expressão não dá salto.
        float targetLeftScale = 1f;
        float targetRightScale = 1f;
        float targetLeftTilt = 0f;
        float targetRightTilt = 0f;
        float targetLeftYOffset = 0f;
        float targetRightYOffset = 0f;
        float targetEyeHFactor = 1.30f;

        switch (expression) {
            case BRAVO:
                targetLeftTilt = 20f;
                targetRightTilt = -20f;
                break;
            case TRISTE:
                targetLeftTilt = -14f;
                targetRightTilt = 14f;
                break;
            case CURIOSO:
                targetRightScale = 1.25f;
                targetLeftTilt = -8f;
                targetRightTilt = 10f;
                break;
            case CONFUSO:
                targetLeftYOffset = -unit * 0.035f;
                targetRightYOffset = unit * 0.025f;
                break;
            case OUVINDO:
                // Ouvindo de verdade: olhos maiores e atentos, reagindo ao
                // volume da voz, olhar varrendo quem fala (para baixo).
                targetLeftScale = 1.12f + listenLevel * 0.10f;
                targetRightScale = 1.12f + listenLevel * 0.10f;
                targetLeftTilt = -6f;
                targetRightTilt = 6f;
                targetEyeHFactor = 1.38f + listenLevel * 0.22f;
                gazeTargetX = (float) Math.sin(now / 950.0) * unit * 0.026f
                        * (0.4f + 0.6f * listenLevel);
                gazeTargetY = unit * 0.014f
                        + (float) Math.cos(now / 1400.0) * unit * 0.008f;
                break;
            case PENSANDO:
                targetLeftScale = 0.97f;
                targetRightScale = 0.90f;
                targetLeftTilt = -10f;
                targetRightTilt = 5f;
                targetLeftYOffset = -eyeW * 1.30f * 0.16f;
                targetRightYOffset = -eyeW * 1.30f * 0.16f;
                gazeTargetX = -unit * 0.012f;
                gazeTargetY = -unit * 0.016f;
                break;
            case SURPRESO:
                targetEyeHFactor = 1.55f;
                break;
            case APAIXONADO:
                if (tapVariant == TAP_SURPRISED) {
                    targetEyeHFactor = 1.55f;
                } else if (tapVariant == TAP_CURIOUS) {
                    targetRightScale = 1.25f;
                    targetLeftTilt = -8f;
                    targetRightTilt = 10f;
                }
                break;
            default:
                break;
        }

        dispLeftScale += (targetLeftScale - dispLeftScale) * 0.25f;
        dispRightScale += (targetRightScale - dispRightScale) * 0.25f;
        dispLeftTilt += (targetLeftTilt - dispLeftTilt) * 0.25f;
        dispRightTilt += (targetRightTilt - dispRightTilt) * 0.25f;
        dispLeftYOffset += (targetLeftYOffset - dispLeftYOffset) * 0.25f;
        dispRightYOffset += (targetRightYOffset - dispRightYOffset) * 0.25f;
        dispEyeHFactor += (targetEyeHFactor - dispEyeHFactor) * 0.25f;
        float eyeH = eyeW * dispEyeHFactor;
        float leftY = eyeY + dispLeftYOffset;
        float rightY = eyeY + dispRightYOffset;

        // Abertura por olho (1 aberto -> 0 fechado): a piscada espontânea
        // vem do tempo; estas expressões/reação de toque forçam 0.
        boolean forcedClosed = expression == Expression.PISCANDO
                || expression == Expression.DORMINDO
                || expression == Expression.SONOLENTO;
        float blinkOpen = forcedClosed ? 0f : blinkOpenness(now);
        float leftOpen = blinkOpen;
        float rightOpen = blinkOpen;
        if (expression == Expression.APAIXONADO && tapVariant == TAP_SLEEPY) {
            leftOpen = 0f;
            rightOpen = 0f;
        } else if (expression == Expression.APAIXONADO && tapVariant == TAP_WINK) {
            if (winkLeft) {
                leftOpen = 0f;
            } else {
                rightOpen = 0f;
            }
        }

        // Pop suave na troca de expressão: o conjunto olho+boca (e os
        // brilhinhos) escala de ~0.94 a 1.0 em ~260ms, com leve overshoot.
        float pop = popScale(now);
        canvas.save();
        canvas.translate(cx, cy + bob);
        canvas.scale(pop, pop);
        canvas.translate(-cx, -(cy + bob));
        if (expression == Expression.OUVINDO) {
            // Cabecinha inclinando para quem fala, bem sutil.
            float lean = (float) Math.sin(now / 2400.0) * 2.0f
                    * (0.4f + 0.6f * listenLevel);
            canvas.rotate(lean, cx, cy + bob);
        }

        drawEye(canvas, leftX, leftY, eyeW * dispLeftScale, eyeH * dispLeftScale,
                dispLeftTilt, leftOpen);
        drawEye(canvas, rightX, rightY, eyeW * dispRightScale, eyeH * dispRightScale,
                dispRightTilt, rightOpen);

        // Reação brilhinho do toque, conforme o sorteio.
        if (expression == Expression.APAIXONADO && tapVariant == TAP_SPARKLE) {
            drawEyeGlints(canvas, leftX, leftY, rightX, rightY, eyeW, eyeH);
        }

        eyePaint.setShadowLayer(0, 0, 0, 0);
        drawMouth(canvas, cx, cy + bob + unit * 0.150f, eyeW, unit, color);
        if (expression == Expression.OUVINDO) {
            drawListeningWaves(canvas, cx, eyeY, eyeW, eyeGap, now);
        }
        if (expression == Expression.APAIXONADO && tapVariant == TAP_SPARKLE) {
            drawSparkleBurst(canvas, cx, cy + bob, eyeW, eyeH, unit);
        }
        canvas.restore();

        if (expression == Expression.CONFUSO) {
            drawQuestion(canvas, rightX + eyeW * 0.6f, rightY - eyeH * 0.95f, unit);
        }
        if (expression == Expression.CALOR) {
            drawSweatDrop(canvas, rightX + eyeW * 0.95f, rightY - eyeH * 0.35f, eyeW * 0.5f);
        }
        if (expression == Expression.DORMINDO) {
            drawZ(canvas, cx + eyeGap + eyeW, eyeY - eyeH * 0.8f, unit);
        }
    }

    /** Fator de abertura da piscada espontânea a partir do tempo decorrido. */
    private float blinkOpenness(long now) {
        if (blinkStartMs == 0) {
            return 1f;
        }
        long elapsed = now - blinkStartMs;
        if (elapsed < 0 || elapsed >= BLINK_TOTAL_MS) {
            return 1f;
        }
        if (elapsed < BLINK_CLOSE_MS) {
            float t = elapsed / (float) BLINK_CLOSE_MS;
            return 1f - smoothstep(t);
        }
        if (elapsed < BLINK_CLOSE_MS + BLINK_HOLD_MS) {
            return 0f;
        }
        float t = (elapsed - BLINK_CLOSE_MS - BLINK_HOLD_MS) / (float) BLINK_OPEN_MS;
        return smoothstep(t);
    }

    private static float smoothstep(float t) {
        if (t <= 0f) {
            return 0f;
        }
        if (t >= 1f) {
            return 1f;
        }
        return t * t * (3f - 2f * t);
    }

    /** Escala do pop: ~0.94 -> 1.0 (ease-out-back, leve overshoot) em 260ms. */
    private float popScale(long now) {
        if (expressionChangeMs == 0) {
            return 1f;
        }
        long elapsed = now - expressionChangeMs;
        if (elapsed < 0 || elapsed >= 260) {
            return 1f;
        }
        float t = elapsed / 260f;
        float c1 = 1.2f;
        float c3 = c1 + 1f;
        float u = t - 1f;
        float eased = 1f + c3 * u * u * u + c1 * u * u;
        return 0.94f + 0.06f * eased;
    }

    /** Ondinhas sonoras sutis dos lados da cabeca durante a escuta. */
    private void drawListeningWaves(Canvas canvas, float cx, float eyeY,
                                    float eyeW, float eyeGap, long now) {
        float strength = 0.25f + 0.75f * listenLevel;
        float phase = (now % 1400L) / 1400f;
        Paint paint = new Paint(decorPaint);
        paint.setStyle(Paint.Style.STROKE);
        paint.setStrokeCap(Paint.Cap.ROUND);
        paint.setShadowLayer(0, 0, 0, 0);
        paint.setColor(0xFFFFF8E7);
        for (int side = -1; side <= 1; side += 2) {
            float centerX = cx + side * (eyeGap + eyeW * 0.95f);
            for (int i = 0; i < 2; i++) {
                float radius = eyeW * (0.85f + i * 0.45f + phase * 0.70f);
                int alpha = (int) ((1f - phase) * (60f + 100f * strength)
                        * (i == 0 ? 1f : 0.55f));
                if (alpha <= 0) {
                    continue;
                }
                paint.setAlpha(alpha);
                paint.setStrokeWidth(dp(i == 0 ? 4f : 3f));
                RectF arc = new RectF(centerX - radius, eyeY - radius,
                        centerX + radius, eyeY + radius);
                float start = side > 0 ? -50f : 130f;
                canvas.drawArc(arc, start, 100f, false, paint);
            }
        }
        paint.setAlpha(255);
    }

    // Brilhinhos (faíscas de 4 pontas) piscando junto aos olhos no carinho.
    private void drawEyeGlints(Canvas canvas, float leftX, float leftY,
                               float rightX, float rightY, float eyeW, float eyeH) {
        long now = System.currentTimeMillis();
        Paint paint = new Paint(decorPaint);
        paint.setColor(0xFFFFF8E7);
        paint.setShadowLayer(dp(8), 0, 0, 0xFFFFF8E7);
        float pulseL = 0.72f + 0.28f * (float) Math.sin(now / 260.0);
        float pulseR = 0.72f + 0.28f * (float) Math.sin(now / 260.0 + 1.9);
        drawSparkle(canvas, leftX + eyeW * 0.55f, leftY - eyeH * 0.62f,
                eyeW * 0.30f * pulseL, paint);
        drawSparkle(canvas, rightX - eyeW * 0.55f, rightY - eyeH * 0.62f,
                eyeW * 0.34f * pulseR, paint);
    }

    private void drawSparkleBurst(Canvas canvas, float cx, float cy,
                                  float eyeW, float eyeH, float unit) {
        long elapsed = System.currentTimeMillis() - sparkleBurstStartMs;
        if (sparkleBurstStartMs == 0 || elapsed < 0 || elapsed > 1800) {
            return;
        }
        float t = elapsed / 1800f;
        Paint paint = new Paint(decorPaint);
        paint.setColor(0xFFFFF8E7);
        paint.setShadowLayer(dp(6), 0, 0, 0xFFFFF8E7);
        paint.setAlpha((int) (230 * (1 - t)));
        float[][] spots = {{-0.11f, 0f}, {0.02f, -0.035f}, {0.14f, 0.01f}};
        for (int i = 0; i < spots.length; i++) {
            float sx = cx + spots[i][0] * unit;
            float sy = cy - eyeH * 1.15f + spots[i][1] * unit - t * unit * 0.10f;
            float size = eyeW * (0.20f + 0.05f * i);
            drawSparkle(canvas, sx, sy, size, paint);
        }
    }

    // Faisca de 4 pontas: estrela côncava clássica de brilho.
    private void drawSparkle(Canvas canvas, float cx, float cy, float size, Paint paint) {
        Path sparkle = new Path();
        sparkle.moveTo(cx, cy - size);
        sparkle.quadTo(cx, cy, cx + size, cy);
        sparkle.quadTo(cx, cy, cx, cy + size);
        sparkle.quadTo(cx, cy, cx - size, cy);
        sparkle.quadTo(cx, cy, cx, cy - size);
        sparkle.close();
        canvas.drawPath(sparkle, paint);
    }

    /**
     * Desenha um olho com fator de abertura: abaixo de ~0.3 vira a linha
     * fechada; acima, a altura morfa pelo fator (piscada parcial suave).
     */
    private void drawEye(Canvas canvas, float centerX, float centerY,
                         float eyeW, float eyeH, float tiltDegrees, float openness) {
        canvas.save();
        canvas.translate(centerX, centerY);
        if (tiltDegrees != 0f) {
            canvas.rotate(tiltDegrees);
        }
        if (openness < 0.3f) {
            float lineH = Math.max(dp(3), eyeW * 0.16f);
            RectF rect = new RectF(-eyeW / 2f, -lineH / 2f, eyeW / 2f, lineH / 2f);
            canvas.drawRoundRect(rect, lineH / 2f, lineH / 2f, eyePaint);
        } else if (expression == Expression.FELIZ
                || (expression == Expression.APAIXONADO && tapVariant == TAP_HAPPY)) {
            // Olhos felizes: arco virado para cima (∩), em traço grosso;
            // a altura do arco morfa com a abertura (piscada parcial).
            Paint stroke = new Paint(eyePaint);
            stroke.setStyle(Paint.Style.STROKE);
            stroke.setStrokeWidth(dp(7));
            stroke.setStrokeCap(Paint.Cap.ROUND);
            float r = eyeW * 0.52f;
            float ry = r * Math.max(openness, 0.3f);
            RectF rect = new RectF(-r, -ry, r, ry);
            canvas.drawArc(rect, 180, 180, false, stroke);
        } else {
            float morphedH = eyeH * openness;
            float corner = Math.min(eyeW * 0.34f, morphedH / 2f);
            RectF rect = new RectF(-eyeW / 2f, -morphedH / 2f, eyeW / 2f, morphedH / 2f);
            canvas.drawRoundRect(rect, corner, corner, eyePaint);
        }
        canvas.restore();
    }

    private void drawMouth(Canvas canvas, float cx, float mouthY,
                           float eyeW, float unit, int color) {
        // Pedido do Áureo (2026-12-10): boca no mesmo branco quente dos olhos.
        color = 0xFFFFF8E7;
        float mouthW = eyeW * 0.95f;
        Paint stroke = mouthPaint;
        stroke.setStyle(Paint.Style.STROKE);
        stroke.setStrokeWidth(dp(5));
        stroke.setColor(color);
        stroke.setShadowLayer(dp(8), 0, 0, color);

        switch (expression) {
            case FELIZ:
                // Sorriso aberto (meio-óvalo preenchido).
                Paint fill = new Paint(mouthPaint);
                fill.setStyle(Paint.Style.FILL);
                fill.setShadowLayer(0, 0, 0, 0);
                RectF grin = new RectF(cx - mouthW / 2f, mouthY - mouthW * 0.28f,
                        cx + mouthW / 2f, mouthY + mouthW * 0.28f);
                canvas.drawArc(grin, 0, 180, true, fill);
                break;
            case OUVINDO:
                // Boca entreaberta de quem escuta: abre com o volume da voz
                // (listenLevel do gravador), com respiro quando em silencio.
                Paint fillListen = new Paint(mouthPaint);
                fillListen.setStyle(Paint.Style.FILL);
                fillListen.setShadowLayer(0, 0, 0, 0);
                float breath = 0.90f
                        + 0.10f * (float) Math.sin(System.currentTimeMillis() / 280.0);
                float listenW = mouthW * (0.34f + 0.18f * listenLevel);
                float listenH = mouthW * (0.14f + 0.38f * listenLevel) * breath;
                RectF listenOval = new RectF(cx - listenW / 2f, mouthY - listenH / 2f,
                        cx + listenW / 2f, mouthY + listenH / 2f);
                canvas.drawOval(listenOval, fillListen);
                break;
            case APAIXONADO:
                // Reações do toque só com olho e boca: sorriso, piscadinha,
                // "O" de surpreso, linhazinha sonolenta ou de lado curioso.
                if (tapVariant == TAP_WINK) {
                    RectF smirkRect = new RectF(cx - mouthW * 0.20f, mouthY - mouthW * 0.16f,
                            cx + mouthW * 0.46f, mouthY + mouthW * 0.20f);
                    canvas.drawArc(smirkRect, 20, 120, false, stroke);
                } else if (tapVariant == TAP_SURPRISED) {
                    Paint oval = new Paint(mouthPaint);
                    oval.setStyle(Paint.Style.FILL);
                    oval.setShadowLayer(0, 0, 0, 0);
                    float mw = mouthW * 0.42f;
                    float mh = mouthW * 0.55f * 0.75f;
                    RectF o = new RectF(cx - mw / 2f, mouthY - mh / 2f,
                            cx + mw / 2f, mouthY + mh / 2f);
                    canvas.drawOval(o, oval);
                } else if (tapVariant == TAP_SLEEPY) {
                    canvas.drawLine(cx - mouthW * 0.22f, mouthY,
                            cx + mouthW * 0.22f, mouthY, stroke);
                } else if (tapVariant == TAP_CURIOUS) {
                    canvas.drawLine(cx + mouthW * 0.05f, mouthY,
                            cx + mouthW * 0.42f, mouthY, stroke);
                } else {
                    Paint fillTap = new Paint(mouthPaint);
                    fillTap.setStyle(Paint.Style.FILL);
                    fillTap.setShadowLayer(0, 0, 0, 0);
                    RectF grinTap = new RectF(cx - mouthW / 2f, mouthY - mouthW * 0.28f,
                            cx + mouthW / 2f, mouthY + mouthW * 0.28f);
                    canvas.drawArc(grinTap, 0, 180, true, fillTap);
                }
                break;
            case SURPRESO:
            case FALANDO:
                Paint oval = new Paint(mouthPaint);
                oval.setStyle(Paint.Style.FILL);
                oval.setShadowLayer(0, 0, 0, 0);
                float open;
                if (expression == Expression.FALANDO) {
                    long nowMs = System.currentTimeMillis();
                    double wave = Math.sin(nowMs / 95.0) * 0.28
                            + Math.sin(nowMs / 53.0 + 1.7) * 0.17;
                    open = (float) Math.max(0.15, Math.min(1.0, 0.55 + wave));
                } else {
                    open = 0.75f;
                }
                float mw = mouthW * 0.42f;
                float mh = mouthW * 0.55f * open;
                RectF o = new RectF(cx - mw / 2f, mouthY - mh / 2f,
                        cx + mw / 2f, mouthY + mh / 2f);
                canvas.drawOval(o, oval);
                break;
            case TRISTE:
                RectF frown = new RectF(cx - mouthW / 2f, mouthY - mouthW * 0.10f,
                        cx + mouthW / 2f, mouthY + mouthW * 0.45f);
                canvas.drawArc(frown, 200, 140, false, stroke);
                break;
            case NEUTRO:
                if (mouthSmirk) {
                    // Micro gesto: sorrisinho assimétrico, deslocado p/ a direita.
                    RectF smirkRect = new RectF(cx - mouthW * 0.20f, mouthY - mouthW * 0.16f,
                            cx + mouthW * 0.46f, mouthY + mouthW * 0.20f);
                    canvas.drawArc(smirkRect, 20, 120, false, stroke);
                } else {
                    // Meio sorriso padrão: arco raso e curto, sem exagero.
                    RectF softSmile = new RectF(cx - mouthW * 0.30f, mouthY - mouthW * 0.18f,
                            cx + mouthW * 0.30f, mouthY + mouthW * 0.18f);
                    canvas.drawArc(softSmile, 25, 130, false, stroke);
                }
                break;
            case CURIOSO:
            case DORMINDO:
                canvas.drawLine(cx - mouthW * 0.22f, mouthY,
                        cx + mouthW * 0.22f, mouthY, stroke);
                break;
            case PENSANDO:
            case CONFUSO:
                canvas.drawLine(cx + mouthW * 0.05f, mouthY,
                        cx + mouthW * 0.42f, mouthY, stroke);
                break;
            case BRAVO:
                canvas.drawLine(cx - mouthW * 0.35f, mouthY + dp(2),
                        cx + mouthW * 0.35f, mouthY - dp(2), stroke);
                break;
            default:
                RectF smile = new RectF(cx - mouthW / 2f, mouthY - mouthW * 0.30f,
                        cx + mouthW / 2f, mouthY + mouthW * 0.30f);
                canvas.drawArc(smile, 20, 140, false, stroke);
                break;
        }
        stroke.setShadowLayer(0, 0, 0, 0);
    }

    private void drawQuestion(Canvas canvas, float x, float y, float unit) {
        Paint paint = new Paint(decorPaint);
        paint.setColor(0xFFF27BB5);
        paint.setTextAlign(Paint.Align.CENTER);
        paint.setFakeBoldText(true);
        paint.setTextSize(unit * 0.075f);
        paint.setShadowLayer(dp(8), 0, 0, 0xFFF27BB5);
        canvas.drawText("?", x, y, paint);
    }

    private void drawSweatDrop(Canvas canvas, float x, float y, float size) {
        Paint paint = new Paint(decorPaint);
        paint.setColor(0xFF9ED8F5);
        paint.setShadowLayer(dp(6), 0, 0, 0xFF9ED8F5);
        Path drop = new Path();
        drop.moveTo(x, y - size);
        drop.cubicTo(x + size * 0.55f, y - size * 0.15f,
                x + size * 0.55f, y + size * 0.55f, x, y + size * 0.55f);
        drop.cubicTo(x - size * 0.55f, y + size * 0.55f,
                x - size * 0.55f, y - size * 0.15f, x, y - size);
        drop.close();
        canvas.drawPath(drop, paint);
    }

    private void drawZ(Canvas canvas, float x, float y, float unit) {
        Paint paint = new Paint(decorPaint);
        paint.setColor(0xFF8FB4D8);
        paint.setTextAlign(Paint.Align.CENTER);
        paint.setFakeBoldText(true);
        paint.setTextSize(unit * 0.06f);
        canvas.drawText("z", x, y, paint);
    }

    private static int eyeColor(Expression e) {
        // Pedido do Áureo (2026-12-10): olhinhos sempre em branco quente
        // brilhante, como no tablet da foto de referência.
        return 0xFFFFF8E7;
    }

    private float dp(float value) {
        return value * getResources().getDisplayMetrics().density;
    }

    @Override
    protected void onDetachedFromWindow() {
        handler.removeCallbacksAndMessages(null);
        super.onDetachedFromWindow();
    }
}
