package org.telegram.ui.music;

import android.animation.ValueAnimator;
import android.content.Context;
import android.graphics.*;
import android.os.SystemClock;
import android.view.Choreographer;
import android.view.View;
import android.view.animation.DecelerateInterpolator;
import androidx.core.graphics.ColorUtils;

/**
 * Apple Music-grade living ambient mesh backdrop:
 * - Saturated Gaussian-blurred artwork crossfade with gentle organic breathing zoom & drift
 * - 4 zero-allocation radial luminous orbs (cached ColorFilters + shared RadialGradient)
 * - Balanced non-muddy translucent veil preserving color vibrancy top-to-bottom
 * - Delicate audio-reactive beat glow when playing & animated; 0% CPU when paused/hidden
 */
final class DynamicBackgroundView extends View implements Choreographer.FrameCallback {
    private final boolean dark;
    private final boolean animate;
    private final Paint basePaint = new Paint(Paint.DITHER_FLAG);
    private final Paint bitmapPaint = new Paint(Paint.FILTER_BITMAP_FLAG | Paint.DITHER_FLAG);
    private final Paint orbPaint = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.DITHER_FLAG);
    private final Paint scrimPaint = new Paint(Paint.DITHER_FLAG);
    private final Matrix orbMatrix = new Matrix();
    private final RectF destRect = new RectF();
    private final Rect srcRect = new Rect();
    private final int[] cachedOrbColors = new int[4];
    private final PorterDuffColorFilter[] cachedOrbFilters = new PorterDuffColorFilter[4];

    private final RadialGradient unitOrb;
    private int fromPrimary = 0xff5a3a4a, toPrimary = 0xff5a3a4a;
    private int fromSecondary = 0xff282038, toSecondary = 0xff282038;
    private int fromAccent = 0xff9a586a, toAccent = 0xff9a586a;
    private int fromGlow = 0xff704060, toGlow = 0xff704060;

    private Bitmap prevBackdrop;
    private Bitmap currBackdrop;
    private float crossfade = 1f;
    private ValueAnimator transition;

    private boolean playing;
    private boolean tickerRunning;
    private long lastFrameMs;
    private float phase;
    private float smoothBeat;
    private float smoothBass;
    private volatile float targetBeat;
    private volatile float targetBass;

    DynamicBackgroundView(Context context, boolean dark, boolean animate) {
        super(context);
        this.dark = dark;
        this.animate = animate;
        unitOrb = new RadialGradient(0f, 0f, 1f,
                new int[]{0xffffffff, 0x99ffffff, 0x22ffffff, 0x00ffffff},
                new float[]{0f, 0.40f, 0.76f, 1f},
                Shader.TileMode.CLAMP);
        orbPaint.setShader(unitOrb);
    }

    DynamicBackgroundView(Context context, boolean dark) {
        this(context, dark, true);
    }

    void setPalette(ArtworkPalette palette, boolean withAnim) {
        if (palette == null) return;
        if (transition != null) transition.cancel();

        int curP = ColorUtils.blendARGB(fromPrimary, toPrimary, crossfade);
        int curS = ColorUtils.blendARGB(fromSecondary, toSecondary, crossfade);
        int curA = ColorUtils.blendARGB(fromAccent, toAccent, crossfade);
        int curG = ColorUtils.blendARGB(fromGlow, toGlow, crossfade);

        fromPrimary = curP;
        fromSecondary = curS;
        fromAccent = curA;
        fromGlow = curG;

        toPrimary = palette.primary;
        toSecondary = palette.secondary;
        toAccent = palette.accent;
        toGlow = palette.glow;

        if (currBackdrop != palette.blurredBackdrop) {
            prevBackdrop = currBackdrop;
            currBackdrop = palette.blurredBackdrop;
        }

        if (!withAnim || !animate) {
            crossfade = 1f;
            prevBackdrop = null;
            invalidate();
            return;
        }

        crossfade = 0f;
        transition = ValueAnimator.ofFloat(0f, 1f);
        transition.setDuration(720);
        transition.setInterpolator(new DecelerateInterpolator(1.6f));
        transition.addUpdateListener(a -> {
            crossfade = (float) a.getAnimatedValue();
            if (crossfade >= 1f) prevBackdrop = null;
            invalidate();
        });
        transition.start();
    }

    void tint(int color, boolean withAnim) {
        setPalette(new ArtworkPalette(color, ColorUtils.blendARGB(color, Color.BLACK, 0.35f),
                ColorUtils.blendARGB(color, Color.WHITE, 0.15f), color, ColorUtils.blendARGB(color, Color.WHITE, 0.55f), null), withAnim);
    }

    void setPlaying(boolean isPlaying) {
        if (playing == isPlaying) return;
        playing = isPlaying;
        if (!playing) {
            targetBeat = 0f;
            targetBass = 0f;
        }
        syncTicker();
    }

    void setAudioBeat(float beat, float bass) {
        targetBeat = Math.max(0f, Math.min(1f, beat));
        targetBass = Math.max(0f, Math.min(1f, bass));
    }

    private void syncTicker() {
        boolean shouldRun = animate && playing && isAttachedToWindow() && getVisibility() == VISIBLE;
        if (shouldRun && !tickerRunning) {
            tickerRunning = true;
            lastFrameMs = SystemClock.uptimeMillis();
            Choreographer.getInstance().postFrameCallback(this);
        } else if (!shouldRun && tickerRunning) {
            tickerRunning = false;
            Choreographer.getInstance().removeFrameCallback(this);
        }
    }

    @Override public void doFrame(long frameTimeNanos) {
        if (!tickerRunning) return;
        long now = SystemClock.uptimeMillis();
        float dt = Math.min(0.05f, Math.max(0.001f, (now - lastFrameMs) / 1000f));
        lastFrameMs = now;
        phase += dt * 0.38f;
        smoothBeat += (targetBeat - smoothBeat) * Math.min(1f, dt * 9f);
        smoothBass += (targetBass - smoothBass) * Math.min(1f, dt * 7f);
        invalidate();
        Choreographer.getInstance().postFrameCallback(this);
    }

    @Override protected void onAttachedToWindow() {
        super.onAttachedToWindow();
        syncTicker();
    }

    @Override protected void onDetachedFromWindow() {
        if (transition != null) transition.cancel();
        tickerRunning = false;
        Choreographer.getInstance().removeFrameCallback(this);
        super.onDetachedFromWindow();
    }

    @Override protected void onSizeChanged(int w, int h, int oldw, int oldh) {
        super.onSizeChanged(w, h, oldw, oldh);
        destRect.set(0, 0, w, h);
        // Preserves luminous rich artwork colors top-to-bottom (matching YumiMusic.html translucent veil)
        int topScrim = dark ? 0x420e0914 : 0x76fffafc;
        int midScrim = dark ? 0x5c140916 : 0x8efaf4f8;
        int botScrim = dark ? 0x780c0812 : 0xb8fff6fa;
        scrimPaint.setShader(new LinearGradient(0, 0, 0, Math.max(1, h),
                new int[]{topScrim, midScrim, botScrim},
                new float[]{0f, 0.54f, 1f}, Shader.TileMode.CLAMP));
    }

    @Override protected void onDraw(Canvas canvas) {
        int w = getWidth();
        int h = getHeight();
        if (w <= 0 || h <= 0) return;

        int primary = ColorUtils.blendARGB(fromPrimary, toPrimary, crossfade);
        int secondary = ColorUtils.blendARGB(fromSecondary, toSecondary, crossfade);
        int accent = ColorUtils.blendARGB(fromAccent, toAccent, crossfade);
        int glow = ColorUtils.blendARGB(fromGlow, toGlow, crossfade);

        int base = dark ? 0xff110c16 : 0xfff8f4f7;
        basePaint.setColor(ColorUtils.blendARGB(primary, base, dark ? 0.42f : 0.62f));
        canvas.drawRect(0, 0, w, h, basePaint);

        // Layer 1: Saturated blurred artwork with gentle organic breathing zoom & micro-drift
        float breathScale = animate ? (1.14f + 0.045f * (float) Math.sin(phase * 0.55f) + smoothBass * 0.03f) : 1.14f;
        float driftX = animate ? (w * 0.03f * (float) Math.sin(phase * 0.42f)) : 0f;
        float driftY = animate ? (h * 0.025f * (float) Math.cos(phase * 0.36f)) : 0f;

        if ((prevBackdrop != null && !prevBackdrop.isRecycled() && crossfade < 1f)
                || (currBackdrop != null && !currBackdrop.isRecycled())) {
            canvas.save();
            canvas.scale(breathScale, breathScale, w * 0.5f + driftX, h * 0.45f + driftY);
            float maxBmpAlpha = dark ? 0.88f : 0.48f;
            if (prevBackdrop != null && !prevBackdrop.isRecycled() && crossfade < 1f) {
                drawCenterCropBitmap(canvas, prevBackdrop, (int) (255 * (1f - crossfade) * maxBmpAlpha));
            }
            if (currBackdrop != null && !currBackdrop.isRecycled()) {
                drawCenterCropBitmap(canvas, currBackdrop, (int) (255 * crossfade * maxBmpAlpha));
            }
            canvas.restore();
        }

        // Layer 2: 4 drifting luminous ambient orbs (zero allocations via shared RadialGradient + cached ColorFilters)
        float maxDim = Math.max(w, h);
        float beatScale = 1f + smoothBass * 0.14f + smoothBeat * 0.08f;
        float alphaBoost = dark ? (0.44f + smoothBeat * 0.16f) : (0.34f + smoothBeat * 0.10f);

        drawOrb(canvas, 0,
                w * (0.20f + 0.14f * (float) Math.sin(phase)),
                h * (0.18f + 0.10f * (float) Math.cos(phase * 0.82f)),
                maxDim * 0.62f * beatScale,
                accent, alphaBoost);

        drawOrb(canvas, 1,
                w * (0.82f + 0.12f * (float) Math.cos(phase * 0.70f + 1.4f)),
                h * (0.40f + 0.12f * (float) Math.sin(phase * 0.61f + 0.8f)),
                maxDim * 0.56f * (1f + smoothBeat * 0.11f),
                glow, alphaBoost * 0.86f);

        drawOrb(canvas, 2,
                w * (0.36f + 0.16f * (float) Math.sin(phase * 0.52f + 2.6f)),
                h * (0.82f + 0.08f * (float) Math.cos(phase * 0.65f)),
                maxDim * 0.64f,
                secondary, alphaBoost * 0.88f);

        drawOrb(canvas, 3,
                w * (0.76f + 0.10f * (float) Math.sin(phase * 0.45f + 4.1f)),
                h * (0.86f + 0.07f * (float) Math.cos(phase * 0.58f + 1.9f)),
                maxDim * 0.48f * (1f + smoothBass * 0.10f),
                primary, alphaBoost * 0.65f);

        // Layer 3: Contrast-preserving soft vertical veil
        canvas.drawRect(0, 0, w, h, scrimPaint);
    }

    private void drawOrb(Canvas canvas, int slot, float cx, float cy, float radius, int color, float alphaFrac) {
        orbMatrix.reset();
        orbMatrix.setScale(radius, radius);
        orbMatrix.postTranslate(cx, cy);
        unitOrb.setLocalMatrix(orbMatrix);
        if (cachedOrbFilters[slot] == null || cachedOrbColors[slot] != color) {
            cachedOrbColors[slot] = color;
            cachedOrbFilters[slot] = new PorterDuffColorFilter(color, PorterDuff.Mode.SRC_IN);
        }
        orbPaint.setColorFilter(cachedOrbFilters[slot]);
        orbPaint.setAlpha((int) (Math.min(1f, Math.max(0f, alphaFrac)) * 255));
        canvas.drawCircle(cx, cy, radius, orbPaint);
    }

    private void drawCenterCropBitmap(Canvas canvas, Bitmap bmp, int alpha) {
        if (alpha <= 1) return;
        int bw = bmp.getWidth(), bh = bmp.getHeight();
        int vw = getWidth(), vh = getHeight();
        float scale = Math.max((float) vw / bw, (float) vh / bh);
        int cropW = Math.round(vw / scale);
        int cropH = Math.round(vh / scale);
        int left = Math.max(0, (bw - cropW) / 2);
        int top = Math.max(0, (bh - cropH) / 2);
        srcRect.set(left, top, Math.min(bw, left + cropW), Math.min(bh, top + cropH));
        bitmapPaint.setAlpha(alpha);
        canvas.drawBitmap(bmp, srcRect, destRect, bitmapPaint);
    }
}
