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
    private boolean blinking;
    private boolean mouthOpenPhase;
    /** Micro gesto de boca (meio-sorriso assimétrico) em andamento. */
    private boolean mouthSmirk;
    /** Olhar que perambula, com transição suave (lerp no draw). */
    private float gazeX;
    private float gazeY;
    private float gazeTargetX;
    private float gazeTargetY;
    private long heartBurstStartMs;
    private final Random random = new Random();

    private final Paint eyePaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint mouthPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint decorPaint = new Paint(Paint.ANTI_ALIAS_FLAG);

    private final Handler handler = new Handler(Looper.getMainLooper());
    private final Runnable blinkRunnable = new Runnable() {
        @Override
        public void run() {
            blinking = true;
            invalidate();
            // Duração da fechada variável: piscar humano, não metronômico.
            int closedMs = 300 + random.nextInt(180);
            handler.postDelayed(new Runnable() {
                @Override
                public void run() {
                    blinking = false;
                    invalidate();
                    // De vez em quando, piscada dupla rápida.
                    if (random.nextInt(100) < 18) {
                        handler.postDelayed(blinkRunnable,
                                280 + random.nextInt(250));
                    } else {
                        scheduleBlink();
                    }
                }
            }, closedMs);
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
    /** Redesenho contínuo barato (~11fps): respiração, olhar e explosão de corações. */
    private final Runnable frameRunnable = new Runnable() {
        @Override
        public void run() {
            invalidate();
            handler.postDelayed(this, 90);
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
        expression = newExpression;
        mouthSmirk = false;
        if (expression == Expression.APAIXONADO) {
            heartBurstStartMs = System.currentTimeMillis();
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

    private void scheduleGlance() {
        handler.postDelayed(glanceRunnable, 3500 + random.nextInt(6500));
    }

    private void scheduleMouthGesture() {
        handler.postDelayed(mouthGestureRunnable, 6000 + random.nextInt(8000));
    }

    private void scheduleBlink() {
        // Intervalo aleatório entre piscadas (2,8s a 7,5s).
        handler.postDelayed(blinkRunnable, 2800 + random.nextInt(4700));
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
        float eyeW = unit * 0.150f;
        float eyeH = eyeW * 1.30f;
        float eyeGap = unit * 0.150f; // distância do centro a cada olho
        float eyeY = cy - unit * 0.045f;
        // Respiração sutil: o rosto inteiro sobe/desce de leve.
        float bob = (float) Math.sin(System.currentTimeMillis() / 1600.0) * unit * 0.005f;
        eyeY += bob;
        gazeX += (gazeTargetX - gazeX) * 0.18f;
        gazeY += (gazeTargetY - gazeY) * 0.18f;

        int color = eyeColor(expression);
        eyePaint.setColor(color);
        eyePaint.setShadowLayer(dp(14), 0, 0, color);
        float densityJitter = 0f;
        if (expression == Expression.FRIO) {
            densityJitter = (float) Math.sin(System.currentTimeMillis() / 90.0) * dp(2);
        }

        boolean eyesClosed = blinking
                || expression == Expression.PISCANDO
                || expression == Expression.DORMINDO
                || expression == Expression.SONOLENTO;

        float leftX = cx - eyeGap + densityJitter + gazeX;
        float rightX = cx + eyeGap + densityJitter + gazeX;
        float leftY = eyeY;
        float rightY = eyeY;
        float leftScale = 1f;
        float rightScale = 1f;
        float leftTilt = 0f;
        float rightTilt = 0f;

        switch (expression) {
            case BRAVO:
                leftTilt = 20f;
                rightTilt = -20f;
                break;
            case TRISTE:
                leftTilt = -14f;
                rightTilt = 14f;
                break;
            case CURIOSO:
                rightScale = 1.25f;
                leftTilt = -8f;
                rightTilt = 10f;
                break;
            case CONFUSO:
                leftY -= unit * 0.035f;
                rightY += unit * 0.025f;
                break;
            case PENSANDO:
                leftY -= eyeH * 0.16f;
                rightY -= eyeH * 0.16f;
                gazeTargetX = -unit * 0.012f;
                gazeTargetY = -unit * 0.016f;
                break;
            case SURPRESO:
                eyeH = eyeW * 1.55f;
                break;
            default:
                break;
        }

        // APAIXONADO: só os corações, sem os olhos arredondados por baixo.
        if (expression != Expression.APAIXONADO) {
            drawEye(canvas, leftX, leftY, eyeW * leftScale, eyeH * leftScale,
                    leftTilt, eyesClosed);
            drawEye(canvas, rightX, rightY, eyeW * rightScale, eyeH * rightScale,
                    rightTilt, eyesClosed);
        }

        if (expression == Expression.APAIXONADO) {
            drawHeart(canvas, leftX, leftY, eyeW * 1.15f);
            drawHeart(canvas, rightX, rightY, eyeW * 1.15f);
        }
        if (expression == Expression.CONFUSO) {
            drawQuestion(canvas, rightX + eyeW * 0.6f, rightY - eyeH * 0.95f, unit);
        }
        if (expression == Expression.CALOR) {
            drawSweatDrop(canvas, rightX + eyeW * 0.95f, rightY - eyeH * 0.35f, eyeW * 0.5f);
        }
        if (expression == Expression.OUVINDO) {
            drawSoundArcs(canvas, cx, eyeY, eyeGap, eyeW, color);
        }
        if (expression == Expression.DORMINDO) {
            drawZ(canvas, cx + eyeGap + eyeW, eyeY - eyeH * 0.8f, unit);
        }

        eyePaint.setShadowLayer(0, 0, 0, 0);
        drawMouth(canvas, cx, cy + bob + unit * 0.150f, eyeW, unit, color);
        if (expression == Expression.OUVINDO) {
            drawListeningRing(canvas, cx, cy + bob, unit);
        }
        if (expression == Expression.APAIXONADO) {
            drawHeartBurst(canvas, cx, cy + bob, eyeW, eyeH, unit);
        }
    }

    private void drawListeningRing(Canvas canvas, float cx, float cy, float unit) {
        float pulse = (float) Math.sin(System.currentTimeMillis() / 280.0);
        Paint paint = new Paint(decorPaint);
        paint.setStyle(Paint.Style.STROKE);
        paint.setStrokeWidth(dp(3));
        paint.setColor(0xFFFFF8E7);
        paint.setAlpha((int) (90 + 70 * (pulse * 0.5f + 0.5f)));
        canvas.drawCircle(cx, cy, unit * 0.34f + pulse * unit * 0.008f, paint);
    }

    private void drawHeartBurst(Canvas canvas, float cx, float cy,
                                float eyeW, float eyeH, float unit) {
        long elapsed = System.currentTimeMillis() - heartBurstStartMs;
        if (heartBurstStartMs == 0 || elapsed < 0 || elapsed > 1800) {
            return;
        }
        float t = elapsed / 1800f;
        Paint paint = new Paint(decorPaint);
        paint.setColor(0xFFF2A0B5);
        paint.setAlpha((int) (230 * (1 - t)));
        float[][] spots = {{-0.11f, 0f}, {0.02f, -0.035f}, {0.14f, 0.01f}};
        for (int i = 0; i < spots.length; i++) {
            float hx = cx + spots[i][0] * unit;
            float hy = cy - eyeH * 1.15f + spots[i][1] * unit - t * unit * 0.10f;
            float size = eyeW * (0.30f + 0.07f * i);
            drawHeart(canvas, hx, hy, size, paint);
        }
    }

    private void drawEye(Canvas canvas, float centerX, float centerY,
                         float eyeW, float eyeH, float tiltDegrees, boolean closed) {
        canvas.save();
        canvas.translate(centerX, centerY);
        if (tiltDegrees != 0f) {
            canvas.rotate(tiltDegrees);
        }
        if (closed) {
            float lineH = Math.max(dp(3), eyeW * 0.16f);
            RectF rect = new RectF(-eyeW / 2f, -lineH / 2f, eyeW / 2f, lineH / 2f);
            canvas.drawRoundRect(rect, lineH / 2f, lineH / 2f, eyePaint);
        } else if (expression == Expression.FELIZ) {
            // Olhos felizes: arco virado para cima (∩), em traço grosso.
            Paint stroke = new Paint(eyePaint);
            stroke.setStyle(Paint.Style.STROKE);
            stroke.setStrokeWidth(dp(7));
            stroke.setStrokeCap(Paint.Cap.ROUND);
            float r = eyeW * 0.52f;
            RectF rect = new RectF(-r, -r, r, r);
            canvas.drawArc(rect, 180, 180, false, stroke);
        } else {
            RectF rect = new RectF(-eyeW / 2f, -eyeH / 2f, eyeW / 2f, eyeH / 2f);
            canvas.drawRoundRect(rect, eyeW * 0.34f, eyeW * 0.34f, eyePaint);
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
            case APAIXONADO:
            case OUVINDO:
                // Sorriso aberto (meio-óvalo preenchido).
                Paint fill = new Paint(mouthPaint);
                fill.setStyle(Paint.Style.FILL);
                fill.setShadowLayer(0, 0, 0, 0);
                RectF grin = new RectF(cx - mouthW / 2f, mouthY - mouthW * 0.28f,
                        cx + mouthW / 2f, mouthY + mouthW * 0.28f);
                canvas.drawArc(grin, 0, 180, true, fill);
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

    private void drawHeart(Canvas canvas, float centerX, float centerY, float size) {
        drawHeart(canvas, centerX, centerY, size, eyePaint);
    }

    private void drawHeart(Canvas canvas, float centerX, float centerY, float size, Paint paint) {
        float r = size * 0.30f;
        float topY = centerY - size * 0.10f;
        canvas.drawCircle(centerX - r * 0.85f, topY, r, paint);
        canvas.drawCircle(centerX + r * 0.85f, topY, r, paint);
        Path triangle = new Path();
        triangle.moveTo(centerX - size * 0.52f, topY);
        triangle.lineTo(centerX + size * 0.52f, topY);
        triangle.lineTo(centerX, centerY + size * 0.62f);
        triangle.close();
        canvas.drawPath(triangle, paint);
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

    private void drawSoundArcs(Canvas canvas, float cx, float eyeY,
                               float eyeGap, float eyeW, int color) {
        Paint paint = new Paint(decorPaint);
        paint.setStyle(Paint.Style.STROKE);
        paint.setStrokeWidth(dp(4));
        paint.setStrokeCap(Paint.Cap.ROUND);
        paint.setColor(color);
        float r = eyeW * 0.85f;
        RectF left = new RectF(cx - eyeGap - r - eyeW * 0.5f, eyeY - r,
                cx - eyeGap + r - eyeW * 0.5f, eyeY + r);
        canvas.drawArc(left, 110, 140, false, paint);
        RectF right = new RectF(cx + eyeGap - r + eyeW * 0.5f, eyeY - r,
                cx + eyeGap + r + eyeW * 0.5f, eyeY + r);
        canvas.drawArc(right, -70, 140, false, paint);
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
