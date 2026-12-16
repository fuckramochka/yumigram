package org.telegram.ui.music;

import android.content.Context;
import android.graphics.*;
import android.graphics.drawable.Drawable;
import android.graphics.drawable.GradientDrawable;
import android.os.Build;
import android.view.*;
import android.widget.*;
import androidx.annotation.NonNull;
import androidx.core.graphics.ColorUtils;
import androidx.dynamicanimation.animation.DynamicAnimation;
import androidx.dynamicanimation.animation.SpringAnimation;
import androidx.dynamicanimation.animation.SpringForce;
import org.telegram.messenger.FileLoader;
import org.telegram.messenger.LocaleController;
import org.telegram.messenger.MessageObject;
import org.telegram.tgnet.TLRPC;
import java.util.Locale;
import static org.telegram.messenger.AndroidUtilities.dp;
import static org.telegram.messenger.AndroidUtilities.dpf2;

final class MusicUI {
    static String tr(String uk, String ru, String en) {
        Locale locale = LocaleController.getInstance().getCurrentLocale();
        String lang = locale == null ? "" : locale.getLanguage();
        if ("uk".equals(lang)) return uk;
        if ("ru".equals(lang)) return ru;
        return en;
    }

    static String tr(String ru, String en) {
        return tr(ru, ru, en);
    }

    static GradientDrawable rounded(int color, float radiusDp) {
        GradientDrawable bg = new GradientDrawable();
        bg.setColor(color);
        bg.setCornerRadius(dpf2(radiusDp));
        return bg;
    }

    static GradientDrawable roundedTop(int color, float radiusDp) {
        GradientDrawable bg = new GradientDrawable();
        bg.setColor(color);
        float r = dpf2(radiusDp);
        bg.setCornerRadii(new float[]{r, r, r, r, 0, 0, 0, 0});
        return bg;
    }

    static GradientDrawable glassPill(int fillColor, int strokeColor, float radiusDp) {
        GradientDrawable bg = new GradientDrawable();
        bg.setColor(fillColor);
        bg.setCornerRadius(dpf2(radiusDp));
        bg.setStroke(Math.max(1, Math.round(dpf2(0.75f))), strokeColor);
        return bg;
    }

    static GradientDrawable glassTopSheet(int fillColor, int strokeColor, float radiusDp) {
        GradientDrawable bg = new GradientDrawable();
        bg.setColor(fillColor);
        float r = dpf2(radiusDp);
        bg.setCornerRadii(new float[]{r, r, r, r, 0, 0, 0, 0});
        bg.setStroke(Math.max(1, Math.round(dpf2(0.75f))), strokeColor);
        return bg;
    }

    static GradientDrawable circle(int color) {
        GradientDrawable bg = new GradientDrawable();
        bg.setShape(GradientDrawable.OVAL);
        bg.setColor(color);
        return bg;
    }

    static GradientDrawable glassCircle(int fillColor, int strokeColor) {
        GradientDrawable bg = new GradientDrawable();
        bg.setShape(GradientDrawable.OVAL);
        bg.setColor(fillColor);
        bg.setStroke(Math.max(1, Math.round(dpf2(0.75f))), strokeColor);
        return bg;
    }

    static TextView label(Context c, String text, float sizeSp, int color) {
        TextView v = new TextView(c);
        v.setText(text);
        v.setTextSize(sizeSp);
        v.setTextColor(color);
        v.setGravity(Gravity.CENTER_VERTICAL);
        v.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL));
        return v;
    }

    static TextView tabularLabel(Context c, String text, float sizeSp, int color) {
        TextView v = label(c, text, sizeSp, color);
        if (Build.VERSION.SDK_INT >= 21) {
            v.setFontFeatureSettings("tnum");
        }
        return v;
    }

    static LinearLayout row(Context c) {
        LinearLayout v = new LinearLayout(c);
        v.setGravity(Gravity.CENTER);
        return v;
    }

    static void weight(LinearLayout row, View child) {
        row.addView(child, new LinearLayout.LayoutParams(0, -1, 1));
    }

    static void action(View v, Runnable run) {
        v.setOnClickListener(button -> {
            button.performHapticFeedback(HapticFeedbackConstants.VIRTUAL_KEY);
            run.run();
        });
    }

    static void attachSpringPress(View view, boolean animate) {
        attachSpringPress(view, animate, 0.88f, false);
    }

    static void attachSpringPress(View view, boolean animate, float pressedScale, boolean withGlowBloom) {
        if (!animate) return;
        view.setOnTouchListener((v, event) -> {
            int act = event.getActionMasked();
            if (act == MotionEvent.ACTION_DOWN) {
                animateScale(v, pressedScale);
                if (withGlowBloom) v.animate().alpha(0.78f).setDuration(90).start();
            } else if (act == MotionEvent.ACTION_UP || act == MotionEvent.ACTION_CANCEL) {
                animateScale(v, 1.0f);
                if (withGlowBloom) v.animate().alpha(1f).setDuration(160).start();
            }
            return false;
        });
    }

    static void animateScale(View view, float target) {
        animateScale(view, target, SpringForce.STIFFNESS_MEDIUM, 0.68f);
    }

    static void animateScale(View view, float target, float stiffness, float damping) {
        SpringAnimation sx = new SpringAnimation(view, DynamicAnimation.SCALE_X, target);
        SpringAnimation sy = new SpringAnimation(view, DynamicAnimation.SCALE_Y, target);
        sx.getSpring().setStiffness(stiffness).setDampingRatio(damping);
        sy.getSpring().setStiffness(stiffness).setDampingRatio(damping);
        sx.start();
        sy.start();
    }

    static void popView(View view, boolean animate) {
        if (!animate) return;
        view.setScaleX(0.72f);
        view.setScaleY(0.72f);
        animateScale(view, 1f, 380f, 0.48f);
    }

    static String audioBadge(MessageObject song) {
        if (song == null) return "";
        TLRPC.Document doc = song.getDocument();
        if (doc == null) return "";
        String fileName = FileLoader.getDocumentFileName(doc);
        return MusicFormatUtils.formatAudioBadge(doc.mime_type, fileName, doc.size, song.getDuration());
    }

    /**
     * Container that applies true transparent top & bottom alpha fading (PorterDuff DST_IN)
     * so scrolling lyrics & queue fade seamlessly into the living animated background.
     */
    static class AlphaFadeLayout extends FrameLayout {
        private final Paint maskPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final int topFadePx;
        private final int bottomFadePx;
        private LinearGradient topGrad;
        private LinearGradient bottomGrad;

        AlphaFadeLayout(Context context, int topFadeDp, int bottomFadeDp) {
            super(context);
            this.topFadePx = dp(topFadeDp);
            this.bottomFadePx = dp(bottomFadeDp);
            maskPaint.setXfermode(new PorterDuffXfermode(PorterDuff.Mode.DST_IN));
            setWillNotDraw(false);
        }

        @Override protected void onSizeChanged(int w, int h, int oldw, int oldh) {
            super.onSizeChanged(w, h, oldw, oldh);
            if (topFadePx > 0) {
                topGrad = new LinearGradient(0, 0, 0, topFadePx,
                        0x00000000, 0xff000000, Shader.TileMode.CLAMP);
            }
            if (bottomFadePx > 0 && h > bottomFadePx) {
                bottomGrad = new LinearGradient(0, h - bottomFadePx, 0, h,
                        0xff000000, 0x00000000, Shader.TileMode.CLAMP);
            } else {
                bottomGrad = null;
            }
        }

        @Override protected void dispatchDraw(Canvas canvas) {
            int w = getWidth(), h = getHeight();
            if (w <= 0 || h <= 0 || (topGrad == null && bottomGrad == null)) {
                super.dispatchDraw(canvas);
                return;
            }
            int save = canvas.saveLayer(0, 0, w, h, null);
            super.dispatchDraw(canvas);
            if (topGrad != null) {
                maskPaint.setShader(topGrad);
                canvas.drawRect(0, 0, w, topFadePx, maskPaint);
            }
            if (bottomGrad != null) {
                maskPaint.setShader(bottomGrad);
                canvas.drawRect(0, h - bottomFadePx, w, h, maskPaint);
            }
            canvas.restoreToCount(save);
        }
    }

    /**
     * Optically balanced, Apple Music-inspired vector icon set drawn natively on Canvas.
     * Unified corner roundness, stroke weights, and optical centering across the entire player.
     */
    static final class VectorIcon extends Drawable {
        static final int CHEVRON_DOWN = 0;
        static final int MORE_DOTS = 1;
        static final int HEART_OUTLINE = 2;
        static final int HEART_FILLED = 3;
        static final int LYRICS_BUBBLE = 4;
        static final int QUEUE_LIST = 5;
        static final int LIBRARY_NOTES = 6;
        static final int EQUALIZER = 7;
        static final int SLEEP_MOON = 8;
        static final int AUDIO_OUTPUT = 9;
        static final int SKIP_NEXT = 10;
        static final int SKIP_PREV = 11;
        static final int SHUFFLE = 12;
        static final int REPEAT = 13;
        static final int REPEAT_ONE = 14;
        static final int PLAY_FILLED = 15;
        static final int SPEED_GAUGE = 16;
        static final int PLAYLIST_ADD = 17;
        static final int CHAT_GOTO = 18;
        static final int SHARE = 19;
        static final int SUBTITLES = 20;
        static final int IMAGE_ART = 21;
        static final int THEME_SUN_MOON = 22;
        static final int SPARKLES = 23;
        static final int GLOBE = 24;
        static final int TELEGRAM_PLANE = 25;
        static final int SEARCH = 26;
        static final int CHECK = 27;
        static final int DOWNLOAD_DONE = 28;
        static final int CLOSE_X = 29;
        static final int EDIT_PENCIL = 30;
        static final int TRASH = 31;
        static final int PLUS = 32;

        private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Path path = new Path();
        private final RectF rf = new RectF();
        private final int kind;
        private int color;
        private int alpha = 255;

        VectorIcon(int kind, int color) {
            this.kind = kind;
            this.color = color;
            paint.setColor(color);
            paint.setStrokeCap(Paint.Cap.ROUND);
            paint.setStrokeJoin(Paint.Join.ROUND);
        }

        void setColor(int c) {
            if (color == c) return;
            color = c;
            paint.setColor(c);
            paint.setAlpha(alpha);
            invalidateSelf();
        }

        @Override public void draw(@NonNull Canvas canvas) {
            Rect b = getBounds();
            float w = b.width();
            float h = b.height();
            float cx = b.centerX();
            float cy = b.centerY();
            float s = Math.min(w, h) * 0.5f;
            if (s <= 0) return;

            paint.setColor(color);
            paint.setAlpha(alpha);
            paint.setStyle(Paint.Style.STROKE);
            paint.setStrokeWidth(s * 0.17f);
            path.rewind();

            switch (kind) {
                case CHEVRON_DOWN:
                    paint.setStrokeWidth(s * 0.21f);
                    path.moveTo(cx - s * 0.52f, cy - s * 0.18f);
                    path.lineTo(cx, cy + s * 0.30f);
                    path.lineTo(cx + s * 0.52f, cy - s * 0.18f);
                    canvas.drawPath(path, paint);
                    break;

                case MORE_DOTS:
                    paint.setStyle(Paint.Style.FILL);
                    float dr = s * 0.145f;
                    canvas.drawCircle(cx - s * 0.46f, cy, dr, paint);
                    canvas.drawCircle(cx, cy, dr, paint);
                    canvas.drawCircle(cx + s * 0.46f, cy, dr, paint);
                    break;

                case HEART_OUTLINE:
                case HEART_FILLED:
                    buildHeart(path, cx, cy + s * 0.04f, s * 0.78f);
                    if (kind == HEART_FILLED) {
                        paint.setStyle(Paint.Style.FILL);
                    } else {
                        paint.setStyle(Paint.Style.STROKE);
                        paint.setStrokeWidth(s * 0.17f);
                    }
                    canvas.drawPath(path, paint);
                    break;

                case SKIP_NEXT:
                case SKIP_PREV:
                    canvas.save();
                    if (kind == SKIP_PREV) canvas.scale(-1f, 1f, cx, cy);
                    paint.setStyle(Paint.Style.FILL);
                    paint.setPathEffect(new CornerPathEffect(s * 0.16f));
                    // Left rounded triangle
                    path.moveTo(cx - s * 0.84f, cy - s * 0.54f);
                    path.lineTo(cx + s * 0.04f, cy);
                    path.lineTo(cx - s * 0.84f, cy + s * 0.54f);
                    path.close();
                    canvas.drawPath(path, paint);
                    // Right rounded triangle
                    path.rewind();
                    path.moveTo(cx - s * 0.04f, cy - s * 0.54f);
                    path.lineTo(cx + s * 0.84f, cy);
                    path.lineTo(cx - s * 0.04f, cy + s * 0.54f);
                    path.close();
                    canvas.drawPath(path, paint);
                    paint.setPathEffect(null);
                    canvas.restore();
                    break;

                case PLAY_FILLED:
                    paint.setStyle(Paint.Style.FILL);
                    paint.setPathEffect(new CornerPathEffect(s * 0.18f));
                    path.moveTo(cx - s * 0.46f, cy - s * 0.64f);
                    path.lineTo(cx + s * 0.66f, cy);
                    path.lineTo(cx - s * 0.46f, cy + s * 0.64f);
                    path.close();
                    canvas.drawPath(path, paint);
                    paint.setPathEffect(null);
                    break;

                case SHUFFLE:
                    paint.setStrokeWidth(s * 0.165f);
                    // Top-left to bottom-right S-curve
                    path.moveTo(cx - s * 0.72f, cy - s * 0.42f);
                    path.lineTo(cx - s * 0.34f, cy - s * 0.42f);
                    path.cubicTo(cx, cy - s * 0.42f, cx, cy + s * 0.42f, cx + s * 0.34f, cy + s * 0.42f);
                    path.lineTo(cx + s * 0.68f, cy + s * 0.42f);
                    canvas.drawPath(path, paint);
                    // Bottom-left to top-right S-curve
                    path.rewind();
                    path.moveTo(cx - s * 0.72f, cy + s * 0.42f);
                    path.lineTo(cx - s * 0.34f, cy + s * 0.42f);
                    path.cubicTo(cx, cy + s * 0.42f, cx, cy - s * 0.42f, cx + s * 0.34f, cy - s * 0.42f);
                    path.lineTo(cx + s * 0.68f, cy - s * 0.42f);
                    canvas.drawPath(path, paint);
                    // Arrowheads
                    drawArrowRight(canvas, cx + s * 0.70f, cy - s * 0.42f, s * 0.22f);
                    drawArrowRight(canvas, cx + s * 0.70f, cy + s * 0.42f, s * 0.22f);
                    break;

                case REPEAT:
                case REPEAT_ONE:
                    paint.setStrokeWidth(s * 0.165f);
                    // Top loop
                    path.moveTo(cx - s * 0.68f, cy - s * 0.08f);
                    path.lineTo(cx - s * 0.68f, cy - s * 0.22f);
                    rf.set(cx - s * 0.68f, cy - s * 0.50f, cx - s * 0.12f, cy + s * 0.06f);
                    path.arcTo(rf, 180f, 90f, false);
                    path.lineTo(cx + s * 0.64f, cy - s * 0.50f);
                    canvas.drawPath(path, paint);
                    drawArrowRight(canvas, cx + s * 0.66f, cy - s * 0.50f, s * 0.22f);
                    // Bottom loop
                    path.rewind();
                    path.moveTo(cx + s * 0.68f, cy + s * 0.08f);
                    path.lineTo(cx + s * 0.68f, cy + s * 0.22f);
                    rf.set(cx + s * 0.12f, cy - s * 0.06f, cx + s * 0.68f, cy + s * 0.50f);
                    path.arcTo(rf, 0f, 90f, false);
                    path.lineTo(cx - s * 0.64f, cy + s * 0.50f);
                    canvas.drawPath(path, paint);
                    drawArrowLeft(canvas, cx - s * 0.66f, cy + s * 0.50f, s * 0.22f);
                    if (kind == REPEAT_ONE) {
                        paint.setStyle(Paint.Style.FILL);
                        paint.setTextSize(s * 0.62f);
                        paint.setTypeface(Typeface.DEFAULT_BOLD);
                        paint.setTextAlign(Paint.Align.CENTER);
                        canvas.drawText("1", cx, cy + s * 0.22f, paint);
                    }
                    break;

                case LYRICS_BUBBLE:
                    paint.setStrokeWidth(s * 0.155f);
                    rf.set(cx - s * 0.72f, cy - s * 0.64f, cx + s * 0.72f, cy + s * 0.40f);
                    canvas.drawRoundRect(rf, s * 0.28f, s * 0.28f, paint);
                    canvas.drawLine(cx - s * 0.36f, cy - s * 0.24f, cx + s * 0.36f, cy - s * 0.24f, paint);
                    canvas.drawLine(cx - s * 0.36f, cy + s * 0.06f, cx + s * 0.12f, cy + s * 0.06f, paint);
                    paint.setStyle(Paint.Style.FILL);
                    path.moveTo(cx - s * 0.30f, cy + s * 0.42f);
                    path.lineTo(cx - s * 0.44f, cy + s * 0.76f);
                    path.lineTo(cx - s * 0.02f, cy + s * 0.42f);
                    path.close();
                    canvas.drawPath(path, paint);
                    break;

                case QUEUE_LIST:
                    paint.setStrokeWidth(s * 0.17f);
                    canvas.drawLine(cx - s * 0.66f, cy - s * 0.42f, cx + s * 0.68f, cy - s * 0.42f, paint);
                    canvas.drawLine(cx - s * 0.66f, cy, cx + s * 0.68f, cy, paint);
                    canvas.drawLine(cx - s * 0.66f, cy + s * 0.42f, cx + s * 0.28f, cy + s * 0.42f, paint);
                    break;

                case LIBRARY_NOTES:
                    paint.setStrokeWidth(s * 0.16f);
                    canvas.drawLine(cx - s * 0.18f, cy + s * 0.42f, cx - s * 0.18f, cy - s * 0.46f, paint);
                    canvas.drawLine(cx + s * 0.50f, cy + s * 0.30f, cx + s * 0.50f, cy - s * 0.60f, paint);
                    canvas.drawLine(cx - s * 0.18f, cy - s * 0.46f, cx + s * 0.50f, cy - s * 0.60f, paint);
                    paint.setStyle(Paint.Style.FILL);
                    canvas.drawCircle(cx - s * 0.40f, cy + s * 0.44f, s * 0.23f, paint);
                    canvas.drawCircle(cx + s * 0.28f, cy + s * 0.32f, s * 0.23f, paint);
                    break;

                case EQUALIZER:
                    paint.setStrokeWidth(s * 0.175f);
                    canvas.drawLine(cx - s * 0.48f, cy + s * 0.56f, cx - s * 0.48f, cy - s * 0.12f, paint);
                    canvas.drawLine(cx, cy + s * 0.56f, cx, cy - s * 0.56f, paint);
                    canvas.drawLine(cx + s * 0.48f, cy + s * 0.56f, cx + s * 0.48f, cy + s * 0.08f, paint);
                    break;

                case SLEEP_MOON:
                    paint.setStrokeWidth(s * 0.165f);
                    rf.set(cx - s * 0.58f, cy - s * 0.58f, cx + s * 0.58f, cy + s * 0.58f);
                    canvas.drawArc(rf, -42f, 255f, false, paint);
                    break;

                case AUDIO_OUTPUT:
                    paint.setStrokeWidth(s * 0.145f);
                    rf.set(cx - s * 0.68f, cy - s * 0.68f, cx + s * 0.68f, cy + s * 0.68f);
                    canvas.drawArc(rf, 145f, 250f, false, paint);
                    rf.set(cx - s * 0.38f, cy - s * 0.38f, cx + s * 0.38f, cy + s * 0.38f);
                    canvas.drawArc(rf, 145f, 250f, false, paint);
                    paint.setStyle(Paint.Style.FILL);
                    path.moveTo(cx, cy + s * 0.16f);
                    path.lineTo(cx - s * 0.42f, cy + s * 0.72f);
                    path.lineTo(cx + s * 0.42f, cy + s * 0.72f);
                    path.close();
                    canvas.drawPath(path, paint);
                    break;

                case SPEED_GAUGE:
                    paint.setStrokeWidth(s * 0.16f);
                    rf.set(cx - s * 0.68f, cy - s * 0.52f, cx + s * 0.68f, cy + s * 0.84f);
                    canvas.drawArc(rf, 190f, 160f, false, paint);
                    canvas.drawLine(cx, cy + s * 0.24f, cx + s * 0.36f, cy - s * 0.20f, paint);
                    paint.setStyle(Paint.Style.FILL);
                    canvas.drawCircle(cx, cy + s * 0.24f, s * 0.14f, paint);
                    break;

                case PLAYLIST_ADD:
                    paint.setStrokeWidth(s * 0.16f);
                    canvas.drawLine(cx - s * 0.66f, cy - s * 0.42f, cx + s * 0.48f, cy - s * 0.42f, paint);
                    canvas.drawLine(cx - s * 0.66f, cy, cx + s * 0.22f, cy, paint);
                    canvas.drawLine(cx - s * 0.66f, cy + s * 0.42f, cx + s * 0.08f, cy + s * 0.42f, paint);
                    canvas.drawLine(cx + s * 0.46f, cy + s * 0.10f, cx + s * 0.46f, cy + s * 0.64f, paint);
                    canvas.drawLine(cx + s * 0.19f, cy + s * 0.37f, cx + s * 0.73f, cy + s * 0.37f, paint);
                    break;

                case CHAT_GOTO:
                    paint.setStrokeWidth(s * 0.16f);
                    rf.set(cx - s * 0.66f, cy - s * 0.56f, cx + s * 0.66f, cy + s * 0.46f);
                    canvas.drawRoundRect(rf, s * 0.28f, s * 0.28f, paint);
                    path.moveTo(cx - s * 0.28f, cy + s * 0.46f);
                    path.lineTo(cx - s * 0.50f, cy + s * 0.72f);
                    path.lineTo(cx - s * 0.02f, cy + s * 0.46f);
                    canvas.drawPath(path, paint);
                    break;

                case SHARE:
                    paint.setStrokeWidth(s * 0.16f);
                    canvas.drawLine(cx, cy + s * 0.18f, cx, cy - s * 0.62f, paint);
                    path.moveTo(cx - s * 0.32f, cy - s * 0.32f);
                    path.lineTo(cx, cy - s * 0.66f);
                    path.lineTo(cx + s * 0.32f, cy - s * 0.32f);
                    canvas.drawPath(path, paint);
                    path.rewind();
                    path.moveTo(cx - s * 0.58f, cy + s * 0.06f);
                    path.lineTo(cx - s * 0.58f, cy + s * 0.56f);
                    path.lineTo(cx + s * 0.58f, cy + s * 0.56f);
                    path.lineTo(cx + s * 0.58f, cy + s * 0.06f);
                    canvas.drawPath(path, paint);
                    break;

                case SUBTITLES:
                    paint.setStrokeWidth(s * 0.155f);
                    rf.set(cx - s * 0.72f, cy - s * 0.52f, cx + s * 0.72f, cy + s * 0.52f);
                    canvas.drawRoundRect(rf, s * 0.22f, s * 0.22f, paint);
                    canvas.drawLine(cx - s * 0.42f, cy + s * 0.16f, cx - s * 0.04f, cy + s * 0.16f, paint);
                    canvas.drawLine(cx + s * 0.14f, cy + s * 0.16f, cx + s * 0.42f, cy + s * 0.16f, paint);
                    canvas.drawLine(cx - s * 0.42f, cy - s * 0.14f, cx + s * 0.18f, cy - s * 0.14f, paint);
                    break;

                case IMAGE_ART:
                    paint.setStrokeWidth(s * 0.155f);
                    rf.set(cx - s * 0.66f, cy - s * 0.66f, cx + s * 0.66f, cy + s * 0.66f);
                    canvas.drawRoundRect(rf, s * 0.22f, s * 0.22f, paint);
                    path.moveTo(cx - s * 0.52f, cy + s * 0.46f);
                    path.lineTo(cx - s * 0.12f, cy + s * 0.02f);
                    path.lineTo(cx + s * 0.16f, cy + s * 0.28f);
                    path.lineTo(cx + s * 0.36f, cy + s * 0.10f);
                    path.lineTo(cx + s * 0.56f, cy + s * 0.46f);
                    canvas.drawPath(path, paint);
                    paint.setStyle(Paint.Style.FILL);
                    canvas.drawCircle(cx - s * 0.28f, cy - s * 0.26f, s * 0.13f, paint);
                    break;

                case THEME_SUN_MOON:
                    paint.setStrokeWidth(s * 0.16f);
                    canvas.drawCircle(cx, cy, s * 0.58f, paint);
                    paint.setStyle(Paint.Style.FILL);
                    rf.set(cx - s * 0.58f, cy - s * 0.58f, cx + s * 0.58f, cy + s * 0.58f);
                    canvas.drawArc(rf, -90f, 180f, true, paint);
                    break;

                case SPARKLES:
                    paint.setStyle(Paint.Style.FILL);
                    path.moveTo(cx, cy - s * 0.72f);
                    path.quadTo(cx, cy, cx + s * 0.72f, cy);
                    path.quadTo(cx, cy, cx, cy + s * 0.72f);
                    path.quadTo(cx, cy, cx - s * 0.72f, cy);
                    path.quadTo(cx, cy, cx, cy - s * 0.72f);
                    path.close();
                    canvas.drawPath(path, paint);
                    break;

                case GLOBE:
                    paint.setStrokeWidth(s * 0.15f);
                    canvas.drawCircle(cx, cy, s * 0.64f, paint);
                    rf.set(cx - s * 0.30f, cy - s * 0.64f, cx + s * 0.30f, cy + s * 0.64f);
                    canvas.drawOval(rf, paint);
                    canvas.drawLine(cx - s * 0.62f, cy, cx + s * 0.62f, cy, paint);
                    break;

                case TELEGRAM_PLANE:
                    paint.setStrokeWidth(s * 0.155f);
                    path.moveTo(cx - s * 0.68f, cy);
                    path.lineTo(cx + s * 0.68f, cy - s * 0.56f);
                    path.lineTo(cx + s * 0.36f, cy + s * 0.62f);
                    path.lineTo(cx - s * 0.08f, cy + s * 0.24f);
                    path.close();
                    canvas.drawPath(path, paint);
                    break;

                case SEARCH:
                    paint.setStrokeWidth(s * 0.17f);
                    canvas.drawCircle(cx - s * 0.12f, cy - s * 0.12f, s * 0.46f, paint);
                    canvas.drawLine(cx + s * 0.22f, cy + s * 0.22f, cx + s * 0.66f, cy + s * 0.66f, paint);
                    break;

                case CHECK:
                    paint.setStrokeWidth(s * 0.20f);
                    path.moveTo(cx - s * 0.52f, cy + s * 0.04f);
                    path.lineTo(cx - s * 0.14f, cy + s * 0.42f);
                    path.lineTo(cx + s * 0.56f, cy - s * 0.38f);
                    canvas.drawPath(path, paint);
                    break;

                case DOWNLOAD_DONE:
                    paint.setStrokeWidth(s * 0.17f);
                    canvas.drawCircle(cx, cy, s * 0.64f, paint);
                    path.moveTo(cx - s * 0.28f, cy + s * 0.02f);
                    path.lineTo(cx - s * 0.06f, cy + s * 0.24f);
                    path.lineTo(cx + s * 0.32f, cy - s * 0.22f);
                    canvas.drawPath(path, paint);
                    break;

                case CLOSE_X:
                    paint.setStrokeWidth(s * 0.18f);
                    canvas.drawLine(cx - s * 0.44f, cy - s * 0.44f, cx + s * 0.44f, cy + s * 0.44f, paint);
                    canvas.drawLine(cx + s * 0.44f, cy - s * 0.44f, cx - s * 0.44f, cy + s * 0.44f, paint);
                    break;

                case EDIT_PENCIL:
                    paint.setStrokeWidth(s * 0.16f);
                    path.moveTo(cx - s * 0.56f, cy + s * 0.56f);
                    path.lineTo(cx - s * 0.44f, cy + s * 0.14f);
                    path.lineTo(cx + s * 0.26f, cy - s * 0.56f);
                    path.lineTo(cx + s * 0.56f, cy - s * 0.26f);
                    path.lineTo(cx - s * 0.14f, cy + s * 0.44f);
                    path.close();
                    canvas.drawPath(path, paint);
                    break;

                case TRASH:
                    paint.setStrokeWidth(s * 0.16f);
                    canvas.drawLine(cx - s * 0.62f, cy - s * 0.42f, cx + s * 0.62f, cy - s * 0.42f, paint);
                    canvas.drawLine(cx - s * 0.22f, cy - s * 0.62f, cx + s * 0.22f, cy - s * 0.62f, paint);
                    path.moveTo(cx - s * 0.44f, cy - s * 0.42f);
                    path.lineTo(cx - s * 0.34f, cy + s * 0.60f);
                    path.lineTo(cx + s * 0.34f, cy + s * 0.60f);
                    path.lineTo(cx + s * 0.44f, cy - s * 0.42f);
                    canvas.drawPath(path, paint);
                    break;

                case PLUS:
                    paint.setStrokeWidth(s * 0.19f);
                    canvas.drawLine(cx, cy - s * 0.56f, cx, cy + s * 0.56f, paint);
                    canvas.drawLine(cx - s * 0.56f, cy, cx + s * 0.56f, cy, paint);
                    break;
            }
        }

        private void drawArrowRight(Canvas canvas, float tipX, float tipY, float len) {
            path.rewind();
            path.moveTo(tipX - len, tipY - len * 0.85f);
            path.lineTo(tipX, tipY);
            path.lineTo(tipX - len, tipY + len * 0.85f);
            canvas.drawPath(path, paint);
        }

        private void drawArrowLeft(Canvas canvas, float tipX, float tipY, float len) {
            path.rewind();
            path.moveTo(tipX + len, tipY - len * 0.85f);
            path.lineTo(tipX, tipY);
            path.lineTo(tipX + len, tipY + len * 0.85f);
            canvas.drawPath(path, paint);
        }

        private static void buildHeart(Path p, float cx, float cy, float s) {
            p.moveTo(cx, cy + s * 0.70f);
            p.cubicTo(cx - s * 1.14f, cy + s * 0.04f, cx - s * 0.86f, cy - s * 0.90f, cx, cy - s * 0.30f);
            p.cubicTo(cx + s * 0.86f, cy - s * 0.90f, cx + s * 1.14f, cy + s * 0.04f, cx, cy + s * 0.70f);
            p.close();
        }

        @Override public void setAlpha(int a) { alpha = a; invalidateSelf(); }
        @Override public void setColorFilter(ColorFilter cf) { paint.setColorFilter(cf); invalidateSelf(); }
        @Override public int getOpacity() { return PixelFormat.TRANSLUCENT; }
    }
}
