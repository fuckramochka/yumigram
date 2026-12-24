package org.telegram.ui.Components;

import static org.telegram.messenger.AndroidUtilities.dp;
import static org.telegram.messenger.AndroidUtilities.dpf2;
import static org.telegram.messenger.LocaleController.getString;

import android.annotation.SuppressLint;
import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.ColorFilter;
import android.graphics.Matrix;
import android.graphics.Paint;
import android.graphics.PorterDuff;
import android.graphics.PorterDuffColorFilter;
import android.graphics.RadialGradient;
import android.graphics.Rect;
import android.graphics.RectF;
import android.graphics.Shader;
import android.graphics.drawable.Drawable;
import android.os.Bundle;
import android.text.Layout;
import android.text.TextUtils;
import android.view.HapticFeedbackConstants;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewConfiguration;
import android.view.accessibility.AccessibilityEvent;
import android.view.accessibility.AccessibilityManager;
import android.view.accessibility.AccessibilityNodeInfo;
import android.view.accessibility.AccessibilityNodeProvider;

import androidx.annotation.DrawableRes;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.annotation.RawRes;
import androidx.annotation.StringRes;
import androidx.core.graphics.ColorUtils;
import androidx.core.math.MathUtils;

import org.telegram.messenger.AndroidUtilities;
import org.telegram.messenger.BuildConfig;
import org.telegram.messenger.R;
import org.telegram.messenger.SharedConfig;
import org.telegram.messenger.Utilities;
import org.telegram.ui.ActionBar.Theme;
import org.telegram.ui.Cells.ChatMessageCell;
import org.telegram.ui.Components.blur3.BlurredBackgroundDrawableViewFactory;
import org.telegram.ui.Components.blur3.drawable.BlurredBackgroundDrawable;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.function.BooleanSupplier;

@SuppressLint("ViewConstructor")
public class ProfileActionsView extends View {

    /** Geometry of a visible circular action button, for nearby profile gift lighting. */
    public static final class ProfileV2GlassSpot {
        public final RectF rect = new RectF();
        public float alpha;
    }

    private final List<Action> actions = new ArrayList<>();
    private final Paint paint = new Paint();
    private final Paint shaderPaint = new Paint();
    private final Paint profileV2GlassOutlinePaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final android.graphics.Path profileV2ButtonClipPath = new android.graphics.Path();
    private float parentExpanded;
    private final ProfileV2MenuHighlight menuHighlight = new ProfileV2MenuHighlight();

    public boolean isAnimatingCallAction = false;
    public boolean isOpeningLayout = true;
    public float clipHeight = -1;

    /** The buttons' glass, one drawable per drawn button in order; without it they are filled with their color. */
    @Nullable
    private BlurredBackgroundDrawableViewFactory glassFactory;
    private final ArrayList<BlurredBackgroundDrawable> glass = new ArrayList<>();
    private final ArrayList<Float> glassRadii = new ArrayList<>();
    private int glassUsed;

    private int activeCount = 0;
    private final int targetHeight;
    private final boolean userProfileV2;
    private final int touchSlop;
    private float currentHeight = 0;

    private OnActionClickListener onActionClickListener = null;

    private final Set<Integer> allAvailableActions = new HashSet<>();

    public int mode = MODE_MY_PROFILE;
    public static final int MODE_USER = 0;
    public static final int MODE_CHANNEL = 1;
    public static final int MODE_BOT = 2;
    public static final int MODE_GROUP = 3;
    public static final int MODE_FORUM = 4;
    public static final int MODE_TOPIC = 5;
    public static final int MODE_MY_PROFILE = 6;

    public static final int KEY_MESSAGE = 0;
    public static final int KEY_NOTIFICATION = 1;
    public static final int KEY_DISCUSS = 2;
    public static final int KEY_GIFT = 3;
    public static final int KEY_SHARE = 4;
    public static final int KEY_CALL = 5;
    public static final int KEY_VIDEO = 6;
    public static final int KEY_JOIN = 7;
    public static final int KEY_REPORT = 8;
    public static final int KEY_LEAVE = 9;
    public static final int KEY_VOICE_CHAT = 10;
    public static final int KEY_STREAM = 11;
    public static final int KEY_STORY = 12;
    public static final int KEY_STOP = 13;
    public static final int KEY_SET_PHOTO = 14;
    public static final int KEY_EDIT_USERNAME = 15;
    public static final int KEY_EDIT_INFO = 16;
    public static final int KEY_SETTINGS = 17;
    public static final int KEY_MORE = 18;
    public static final int KEY_RESTART_BOT = 19;

    private boolean isApplying;
    private boolean isNotificationsEnabled;
    private boolean profileV2BotRestart;

    private Action callAction = null;
    private Action firstAction, lastAction;
    final float xpadding;
    final float ypadding;
    final float top;
    final float textPadding;

    private int color = 0;
    private boolean actionsColorInitialized;
    private boolean hasColorById;
    private RadialGradient radialGradient;
    private final Matrix matrix = new Matrix();

    public boolean myProfile;

    public ProfileActionsView(Context context, int targetHeight, boolean userProfileV2) {
        super(context);
        this.userProfileV2 = userProfileV2;

        paint.setColor(Color.BLACK);
        paint.setAlpha(40);

        xpadding = dpf2(14);
        ypadding = dpf2(12);
        top = dpf2(8);
        textPadding = dpf2(4);

        this.targetHeight = (int) (targetHeight - ypadding - top);
        touchSlop = ViewConfiguration.get(context).getScaledTouchSlop();

        setBackgroundColor(0);

        setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_YES);
    }

    /** The buttons on glass, see {@link ProfileButtonsGlass#actionsFactory}. */
    public void setGlassFactory(@Nullable BlurredBackgroundDrawableViewFactory factory) {
        glassFactory = factory;
        glass.clear();
        glassRadii.clear();
        glassUsed = 0;
        invalidate();
    }

    private void drawGlass(Canvas canvas, RectF rect, float radius, float alpha) {
        if (glassUsed == glass.size()) {
            glass.add(glassFactory.create(this, ProfileButtonsGlass.NO_COLORS).setRadius(radius));
            glassRadii.add(radius);
        }
        final int index = glassUsed++;
        final BlurredBackgroundDrawable drawable = glass.get(index);
        // Rebuild the glass shape only when the button actually changes size.
        if (glassRadii.get(index) != radius) {
            glassRadii.set(index, radius);
            drawable.setRadius(radius);
        }
        drawable.setBounds((int) rect.left, (int) rect.top, (int) Math.ceil(rect.right), (int) Math.ceil(rect.bottom));
        drawable.setAlpha((int) (0xFF * alpha));
        drawable.draw(canvas);
    }

    /** The glass of the buttons that are not drawn any more is out of the capture. */
    private void hideUnusedGlass() {
        for (int i = glassUsed; i < glass.size(); i++) {
            final BlurredBackgroundDrawable drawable = glass.get(i);
            if (!drawable.getBounds().isEmpty()) {
                drawable.setBounds(0, 0, 0, 0);
            }
        }
    }

    public void setOnActionClickListener(OnActionClickListener onActionClickListener) {
        this.onActionClickListener = onActionClickListener;
    }

    /** Only V2 ink dims, as in iOS ProfileActionButtonsView.applyHighlight; the glass and input stay unchanged. */
    public void highlightOpenMenuAction(int key, BooleanSupplier menuVisible) {
        if (!isProfileV2()) return;
        menuHighlight.show(key, menuVisible);
        invalidate();
    }

    public void refreshMenuHighlight() {
        if (isProfileV2()) menuHighlight.clearIfClosed();
        else menuHighlight.clear();
        invalidate();
    }

    /** Detach/pause can destroy a popup before the action row draws again. */
    public void resetMenuHighlight() {
        menuHighlight.clear();
        for (Action action : actions) action.menuInkAlpha.force(1f);
        invalidate();
    }

    @Override
    protected void onAttachedToWindow() {
        super.onAttachedToWindow();
        startProfileV2AccessibilityObserver();
    }

    @Override
    protected void onDetachedFromWindow() {
        resetMenuHighlight();
        stopProfileV2AccessibilityObserver();
        if (isProfileV2()) clearProfileV2Accessibility();
        super.onDetachedFromWindow();
    }

    @Override
    protected void onVisibilityChanged(@NonNull View changedView, int visibility) {
        super.onVisibilityChanged(changedView, visibility);
        if (isProfileV2() && visibility != VISIBLE) clearProfileV2Accessibility();
    }

    @Override
    protected void onWindowVisibilityChanged(int visibility) {
        super.onWindowVisibilityChanged(visibility);
        if (isProfileV2() && visibility != VISIBLE) clearProfileV2Accessibility();
    }

    private float getMenuInkAlpha(Action action) {
        final boolean profileV2 = isProfileV2();
        final float target = menuHighlight.alphaFor(action.key, profileV2);
        return action.menuInkAlpha.set(target, !profileV2 || !SharedConfig.animationsEnabled()
                || org.telegram.messenger.yumigram.style.UiStyleManager.isReducedMotionEnabled());
    }

    public void setParentExpanded(float expanded) {
        if (parentExpanded != expanded) {
            parentExpanded = expanded;
            checkPaints();
            invalidate();
        }
    }

    public void setActionsColor(int color, boolean hasColorById) {
        if (!actionsColorInitialized || this.color != color || this.hasColorById != hasColorById || (hasColorById && color != 0 && radialGradient == null && getMeasuredWidth() > 0)) {
            actionsColorInitialized = true;
            this.color = color;
            this.hasColorById = hasColorById;
            createColorShader();
            checkPaints();
            invalidate();
        }
    }

    @Override
    protected void onSizeChanged(int w, int h, int oldw, int oldh) {
        super.onSizeChanged(w, h, oldw, oldh);
        if (w != oldw && hasColorById) {
            createColorShader();
        }
    }

    private boolean isButtonColorLight() {
        return AndroidUtilities.computePerceivedBrightness(color) > 0.72f;
    }

    private void checkPaints() {

    }

    private void createColorShader() {
        if (color == 0) {
            radialGradient = null;
            shaderPaint.setShader(null);
            paint.setColor(Color.TRANSPARENT);
            return;
        }
        if (!hasColorById) {
            // Do not retain the previous peer's gradient after returning to a standard profile.
            radialGradient = null;
            shaderPaint.setShader(null);
            paint.setColor(color);
            return;
        }
        if (isProfileV2()) {
            // Match a freshly created colored V2 action. A previously plain
            // profile may have left a white or transparent fallback underlay.
            paint.setColor(Color.BLACK);
            paint.setAlpha(40);
        }
        int w = getMeasuredWidth();
        if (w <= 0) return;

        float betweenPadding = xpadding / 2f;
        float width = isProfileV2()
                ? Math.min(dp(54), Math.max(1f, getItemWidth()))
                : Math.max(1f, (w - betweenPadding * Math.max(0, activeCount - 1) - xpadding * 2f) / Math.max(1, activeCount));

        this.radialGradient = new RadialGradient(
                width / 2f,
                isProfileV2() ? width / 2f : targetHeight / 2f,
                Math.max(1f, width * 0.65f),
                Theme.multAlpha(color, 0.8f),
                color,
                Shader.TileMode.CLAMP
        );
        shaderPaint.setShader(radialGradient);
    }

    @Override
    protected void onMeasure(int widthMeasureSpec, int heightMeasureSpec) {
        setMeasuredDimension(
                MeasureSpec.getSize(widthMeasureSpec),
                (int) (targetHeight + top + ypadding)
        );
    }

    public void updatePosition(float y, float newHeight) {
        currentHeight = newHeight;
        setTranslationY(y);
        pruneProfileV2Accessibility();
        invalidate();
    }

    private boolean isProfileV2() {
        return userProfileV2 && (mode == MODE_USER || mode == MODE_MY_PROFILE || mode == MODE_BOT);
    }

    public boolean hasVisibleActions() {
        return getVisibility() == VISIBLE && activeCount > 0;
    }

    public void collectProfileV2GlassSpots(ArrayList<ProfileV2GlassSpot> out) {
        if (!isProfileV2() || getVisibility() != VISIBLE) {
            out.clear();
            return;
        }
        final float fraction = Utilities.clamp01(Math.max(0f, currentHeight - ypadding - top) / Math.max(1f, targetHeight));
        final float visibleAlpha = Utilities.clamp01((fraction - .2f) / .8f);
        if (visibleAlpha <= .01f) {
            out.clear();
            return;
        }
        int count = 0;
        for (Action action : actions) {
            if (action.isDeleted || action.isDeleting || action.rect.isEmpty()) {
                continue;
            }
            final float radius = Math.min(dp(27), Math.min(action.rect.width(), action.rect.height()) * .5f);
            final float scaledRadius = radius * action.getScale();
            if (scaledRadius <= .5f) {
                continue;
            }
            final ProfileV2GlassSpot spot;
            if (count < out.size()) {
                spot = out.get(count);
            } else {
                spot = new ProfileV2GlassSpot();
                out.add(spot);
            }
            spot.rect.set(action.rect.centerX() - scaledRadius, action.rect.top + radius - scaledRadius,
                    action.rect.centerX() + scaledRadius, action.rect.top + radius + scaledRadius);
            spot.alpha = action.getAlpha() * visibleAlpha;
            if (spot.alpha > .01f) {
                count++;
            }
        }
        while (out.size() > count) out.remove(out.size() - 1);
    }

    private float getItemWidth() {
        int w = getMeasuredWidth();
        float betweenPadding = xpadding / 2f;
        if (activeCount == 0) return 0;
        if (isProfileV2()) return Math.min(dp(74), getProfileV2Pitch());
        return (w - betweenPadding * (activeCount - 1) - xpadding * 2f) / activeCount;
    }

    private float getProfileV2Pitch() {
        final float gap = dp(activeCount <= 3 ? 42 : activeCount == 4 ? 30 : 21);
        return ProfileV2ActionGeometry.pitch(activeCount, getMeasuredWidth(), dp(74), dp(54), dp(32), gap);
    }

    @Override
    protected void onDraw(@NonNull Canvas canvas) {
        pruneProfileV2Accessibility();
        glassUsed = 0;
        if (clipHeight >= 0f) {
            final float bottom = clipHeight - getY();
            if (bottom <= 0) {
                hideUnusedGlass();
                return;
            }
            canvas.clipRect(0f, 0f, getMeasuredWidth(), bottom);
        }

        float height = Math.max(0f, currentHeight - ypadding - top);

        if (height <= 0f) {
            hideUnusedGlass();
            return;
        }

        final float width = getItemWidth();
        final float betweenPadding = isProfileV2() ? getProfileV2Pitch() - width : xpadding / 2f;
        float left = isProfileV2() ? (getMeasuredWidth() - width * activeCount - betweenPadding * (activeCount - 1)) / 2f : xpadding;
        float r = getRoundRadius();

        Action newFirstAction = null, newLastAction = null;
        int c = actions.size();
        for (int i = 0; i < c; i++) {
            Action action = actions.get(i);
            if (action.isDeleted) continue;

            if (!action.isDeleting) {
                action.rect.set(left, top, left + width, top + height);
                left += width + betweenPadding;

                if (newFirstAction == null) {
                    newFirstAction = action;
                }
                newLastAction = action;
            }

            action.updatePosition();
        }
        firstAction = newFirstAction;
        lastAction = newLastAction;
        pruneProfileV2Accessibility();
        dispatchProfileV2AccessibilityStructureChange();

        float fraction = Utilities.clamp01(height / targetHeight);
        float alphaFraction1 = Utilities.clamp01((fraction - 0.2f) / 0.8f);
        if (alphaFraction1 <= 0f) {
            hideUnusedGlass();
            return;
        }

        for (int i = 0; i < c; i++) {
            Action action = actions.get(i);
            if (action.isDeleted) {
                continue;
            }
            AndroidUtilities.rectTmp.set(action.rect);
            final boolean profileV2 = isProfileV2();
            final float backgroundRadius = profileV2 ? Math.min(dp(27), Math.min(action.rect.width(), action.rect.height()) * .5f) : r;
            if (profileV2) {
                final float radius = backgroundRadius;
                AndroidUtilities.rectTmp.set(action.rect.centerX() - radius, action.rect.top, action.rect.centerX() + radius, action.rect.top + radius * 2);
            }
            AndroidUtilities.rectTmp.inset(
                AndroidUtilities.rectTmp.width() / 2.0f * (1.0f - action.getScale()),
                AndroidUtilities.rectTmp.height() / 2.0f * (1.0f - action.getScale())
            );
            int profileV2CanvasSave = -1;
            if (profileV2) {
                profileV2ButtonClipPath.reset();
                profileV2ButtonClipPath.addCircle(
                        AndroidUtilities.rectTmp.centerX(),
                        AndroidUtilities.rectTmp.centerY(),
                        Math.min(AndroidUtilities.rectTmp.width(), AndroidUtilities.rectTmp.height()) * .5f,
                        android.graphics.Path.Direction.CW
                );
                profileV2CanvasSave = canvas.save();
                canvas.clipPath(profileV2ButtonClipPath);
            }
            if (glassFactory != null) {
                drawGlass(canvas, AndroidUtilities.rectTmp, backgroundRadius, action.getAlpha() * alphaFraction1);
                if (profileV2) {
                    canvas.restoreToCount(profileV2CanvasSave);
                }
                if (profileV2) {
                    profileV2GlassOutlinePaint.setStyle(Paint.Style.STROKE);
                    profileV2GlassOutlinePaint.setStrokeWidth(dp(1));
                    profileV2GlassOutlinePaint.setColor(Theme.multAlpha(isButtonColorLight() ? 0x44000000 : 0x66FFFFFF, action.getAlpha() * alphaFraction1));
                    canvas.drawCircle(AndroidUtilities.rectTmp.centerX(), AndroidUtilities.rectTmp.centerY(), Math.max(0, Math.min(AndroidUtilities.rectTmp.width(), AndroidUtilities.rectTmp.height()) * .5f - dp(.5f)), profileV2GlassOutlinePaint);
                }
                continue;
            }
            int wasAlpha = paint.getAlpha();
            int newAlpha = (int) (action.getAlpha() * alphaFraction1 * wasAlpha);
            paint.setAlpha((int) (newAlpha * (radialGradient != null ? 0.1f : 1f)));
            paint.setShadowLayer(0, 0, 0, 0);

            canvas.drawRoundRect(AndroidUtilities.rectTmp, backgroundRadius, backgroundRadius, paint);
            if (radialGradient != null) {
                int wasAlpha2 = shaderPaint.getAlpha();
                shaderPaint.setAlpha((int) (action.getAlpha() * alphaFraction1 * wasAlpha2));
                matrix.setTranslate(AndroidUtilities.rectTmp.left, AndroidUtilities.rectTmp.top);
                radialGradient.setLocalMatrix(matrix);
                canvas.drawRoundRect(AndroidUtilities.rectTmp, backgroundRadius, backgroundRadius, shaderPaint);
                shaderPaint.setAlpha(wasAlpha2);
            }
            paint.setAlpha(wasAlpha);
            if (profileV2) {
                canvas.restoreToCount(profileV2CanvasSave);
                profileV2GlassOutlinePaint.setStyle(Paint.Style.STROKE);
                profileV2GlassOutlinePaint.setStrokeWidth(dp(1));
                profileV2GlassOutlinePaint.setColor(Theme.multAlpha(isButtonColorLight() ? 0x44000000 : 0x66FFFFFF, action.getAlpha() * alphaFraction1));
                canvas.drawCircle(AndroidUtilities.rectTmp.centerX(), AndroidUtilities.rectTmp.centerY(), Math.max(0, Math.min(AndroidUtilities.rectTmp.width(), AndroidUtilities.rectTmp.height()) * .5f - dp(.5f)), profileV2GlassOutlinePaint);
            }
        }
        hideUnusedGlass();

        float alphaFraction2 = Utilities.clamp01((fraction - 0.4f) / 0.6f);
        if (alphaFraction2 > 0f) {
            for (int i = 0; i < c; i++) {
                drawAction(canvas, actions.get(i), fraction, alphaFraction2);
            }
        }
    }

    public void stopLoading(int key) {
        stopLoading(find(key));
    }

    private void stopLoading(Action a) {
        if (a != null && a.isLoading) {
            a.isLoading = false;
            invalidate();
        }
    }

    private void updateBounds(Action action) {
        final float cx = action.rect.centerX();
        final float cy = action.rect.centerY();

        // iOS gives its animated "More" Lottie a 40pt box; static action glyphs use 24pt assets.
        final int drawableSize = dp(action.key == KEY_MORE ? 40 : 24);
        final float drawableR = drawableSize * 0.5f;

        // StaticLayout takes an integer width; ellipsize against the same width to avoid wrapping.
        // iOS measures the label against the whole action column. Subtracting 2dp here
        // needlessly ellipsizes localized labels that fit in the reference layout.
        float labelWidth = Math.max(1, (int) (isProfileV2() ? Math.min(dp(74), getProfileV2Pitch()) : action.rect.width()));
        if (isProfileV2()) {
            if (action.lastLabelWidth != labelWidth) {
                action.lastLabelWidth = labelWidth;
                action.text.setMaxWidth(labelWidth);
                action.text.setText(android.text.TextUtils.ellipsize(action.labelText, action.text.paint, labelWidth, android.text.TextUtils.TruncateAt.END));
            }
        } else {
            action.text.setMaxWidth(labelWidth);
        }
        action.textScale = action.text.getLineCount() >= 3 ? 0.75f : action.text.getLineCount() >= 2 ? 0.85f : 1.0f;
        final float drawableTop = isProfileV2() ? top + dp(27) - drawableR : Math.max(0, (targetHeight - action.text.getHeight() * action.textScale) / 3f + dpf2(1.33f));
        action.setBounds(
            (int) (cx - drawableR),
            (int) (drawableTop),
            (int) (cx + drawableR),
            (int) (drawableTop + drawableSize)
        );
    }

    private int lastColorFilterColor;
    private ColorFilter lastColorFilter;

    private void drawAction(Canvas canvas, Action action, float fraction, float alpha) {
        if (action == null || action.isDeleted) {
            return;
        }

        if (isProfileV2() && action.key == KEY_NOTIFICATION && action.drawableAnimated != null
                && !canPlayProfileV2MuteAnimation()) {
            discardProfileV2MuteAnimation(action);
        }

        final boolean isButtonColorLight = isButtonColorLight();
        // over the photo the buttons are the dimmed photo on every Android (see ProfileButtonsGlass): white icons there
        final float useFilledWhiteIcon = isProfileV2() && hasColorById
                ? 1f
                : !isButtonColorLight ? 1 : MathUtils.clamp((parentExpanded - 0.75f) / 0.25f, 0, 1);

        final int textColor = ColorUtils.blendARGB(Color.BLACK, Color.WHITE, useFilledWhiteIcon);
        if (lastColorFilter == null || lastColorFilterColor != textColor) {
            lastColorFilterColor = textColor;
            lastColorFilter = new PorterDuffColorFilter(textColor, PorterDuff.Mode.SRC_IN);
        }

        canvas.save();
        alpha *= action.getAlpha() * getMenuInkAlpha(action);
        final float cx = action.rect.centerX();
        final float cy = isProfileV2() ? action.rect.top + Math.min(dp(27), action.rect.height() / 2f) : action.rect.centerY();
        fraction *= action.getScale();
        canvas.scale(fraction, fraction, cx, cy);
        if (isProfileV2()) {
            final float columnWidth = Math.min(dp(74), getProfileV2Pitch());
            canvas.clipRect(cx - columnWidth / 2f, action.rect.top, cx + columnWidth / 2f, action.rect.bottom);
        } else {
            canvas.clipRect(action.rect);
        }

        updateBounds(action);

        final float textY = isProfileV2() ? top + dp(54 + 6) + action.text.getHeight() / 2f : action.bounds.bottom + action.bounds.top - action.text.getHeight() * action.textScale / 2.0f - dp(4.66f);
        canvas.save();
        canvas.scale(action.textScale, action.textScale, cx, isProfileV2() ? textY : textY + action.text.getHeight() * action.textScale / 2.0f);
        action.text.draw(canvas, cx - action.text.getWidth() / 2f, textY, textColor, alpha);
        canvas.restore();

        if (action.iconTranslationY != 0) {
            canvas.translate(0, action.iconTranslationY);
        }

        if (action.iconScale != 1f) {
            canvas.scale(action.iconScale, action.iconScale, action.bounds.centerX(), action.bounds.centerY());
        }
        if (!isAnimatingCallAction || action.key != KEY_CALL) {
            final float outlineAlpha = (1f - useFilledWhiteIcon) * alpha;
            final float filledAlpha = useFilledWhiteIcon * alpha;
            if (action.drawableAnimated != null) {
                if (action.key == KEY_NOTIFICATION) {
                    drawActionDrawable(canvas, action.drawableOutline, outlineAlpha);
                    drawActionDrawable(canvas, action.drawableAnimated, filledAlpha);
                } else {
                    drawActionDrawable(canvas, action.drawableAnimated, alpha);
                }
            } else {
                drawActionDrawable(canvas, action.drawableOutline, outlineAlpha);
                drawActionDrawable(canvas, action.drawableFilled, filledAlpha);
            }
        }

        canvas.restore();
        drawLoading(canvas, action, alpha, textColor);
    }

    private void drawActionDrawable(Canvas canvas, Drawable drawable, float alpha) {
        if (drawable == null) {
            return;
        }

        final int a = (int) (alpha * 255);

        drawable.setColorFilter(lastColorFilter);
        drawable.setAlpha(a);
        drawable.draw(canvas);
    }

    private void drawLoading(Canvas canvas, Action action, float alpha, int actionInk) {
        if (action.stopDelay > 0 && System.currentTimeMillis() > action.stopDelay + action.startTime) {
            action.isLoading = false;
        }

        if (action.isLoading) {
            if (action.loadingDrawable == null) {
                action.loadingDrawable = new LoadingDrawable();
                action.loadingDrawable.setCallback(this);
                action.loadingDrawable.setAppearByGradient(true);
                action.loadingDrawable.strokePaint.setStrokeWidth(dpf2(1.25f));
            } else if (action.loadingDrawable.isDisappeared() || action.loadingDrawable.isDisappearing()) {
                action.loadingDrawable.reset();
                action.loadingDrawable.resetDisappear();
            }
        } else if (action.loadingDrawable != null && !action.loadingDrawable.isDisappearing() && !action.loadingDrawable.isDisappeared()) {
            action.loadingDrawable.disappear();
        }

        if (action.loadingDrawable != null) {
            // V2's light controls have dark glyphs. A white loading stroke is
            // invisible there, and a cached loader must follow a live theme change.
            // Keep the original colour treatment of the legacy action row.
            final int loadingColor = isProfileV2() ? actionInk : Color.WHITE;
            if (action.loadingColor != loadingColor) {
                action.loadingColor = loadingColor;
                action.loadingDrawable.setColors(
                        Theme.multAlpha(loadingColor, .1f),
                        Theme.multAlpha(loadingColor, .3f),
                        Theme.multAlpha(loadingColor, .35f),
                        Theme.multAlpha(loadingColor, .8f)
                );
            }
            if (isProfileV2()) {
                float radius = Math.min(dp(27), Math.min(action.rect.width(), action.rect.height()) / 2f);
                AndroidUtilities.rectTmp.set(action.rect.centerX() - radius, action.rect.top,
                        action.rect.centerX() + radius, action.rect.top + radius * 2f);
                action.loadingDrawable.setBounds(AndroidUtilities.rectTmp);
                action.loadingDrawable.setRadii(radius);
            } else {
                action.loadingDrawable.setBounds(action.rect);
                action.loadingDrawable.setRadii(getRoundRadius());
            }
            action.loadingDrawable.setAlpha((int) (0xFF * alpha));
            action.loadingDrawable.draw(canvas);
        }
    }

    public float getRoundRadius() {
        return isProfileV2() ? dp(27) : dp(16);
    }

    private Action hit = null;
    private float downX, downY;
    private long downTime;

    @Override
    public boolean onTouchEvent(MotionEvent event) {
        if (currentHeight < dp(8)) {
            if (hit != null && isProfileV2()) {
                hit.bounce.setPressed(false);
                hit = null;
            }
            return false;
        }

        float x = event.getX();
        float y = event.getY();
        int eventAction = event.getAction();

        if (eventAction == MotionEvent.ACTION_DOWN) {
            hit = null;
            int c = actions.size();
            for (int i = 0; i < c; i++) {
                Action a = actions.get(i);
                if (!a.isDeleting && isActionHit(a, x, y)) {
                    hit = a;
                    downX = x;
                    downY = y;
                    downTime = System.currentTimeMillis();
                    hit.bounce.setPressed(true);
//                    try {
//                        performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP, HapticFeedbackConstants.FLAG_IGNORE_VIEW_SETTING);
//                    } catch (Exception ignore) {}
                    break;
                }
            }
        } else if (eventAction == MotionEvent.ACTION_MOVE) {
            if (hit != null) {
                if (Math.hypot(x - downX, y - downY) > touchSlop) {
                    hit.bounce.setPressed(false);
                    hit = null;
                }
            }
        } else if (eventAction == MotionEvent.ACTION_UP || eventAction == MotionEvent.ACTION_CANCEL) {
            if (hit != null) {
                hit.bounce.setPressed(false);
                if (eventAction == MotionEvent.ACTION_UP && isActionHit(hit, x, y)) {
                    if (System.currentTimeMillis() - downTime > 250) {
                        try {
                            performHapticFeedback(HapticFeedbackConstants.LONG_PRESS, HapticFeedbackConstants.FLAG_IGNORE_VIEW_SETTING);
                        } catch (Exception ignore) {
                        }
                    }
                    if (hit.supportsLoading && !hit.isLoading) {
                        hit.isLoading = true;
                        invalidate();
                    }
                    if (hit.supportsAnimate != 0) {
                        hit.updateDrawable(true, hit.supportsAnimate);
                    }
                    hit.startTime = System.currentTimeMillis();
                    final Action finalHit = hit;
                    if (onActionClickListener != null) {
                        if (finalHit.callDelay == 0) {
                            onActionClickListener.onClick(hit.key, hit.rect.left, hit.rect.top);
                        } else {
                            postDelayed(() -> {
                                if (onActionClickListener != null && (!isProfileV2() || actionInputBounds(finalHit, inputBounds))) {
                                    onActionClickListener.onClick(finalHit.key, finalHit.rect.left, finalHit.rect.top);
                                }
                            }, finalHit.callDelay);
                        }
                    }
                }
                hit = null;
                return true;
            }
        }
        return hit != null;
    }

    private final RectF inputBounds = new RectF();

    // Draw may exit early when the profile header collapses or is clipped. Its
    // previous action rectangles are then stale; touch and accessibility must
    // both use the current visible portion, not just those cached rectangles.
    private boolean actionInputBounds(Action action, RectF bounds) {
        if (action == null || action.isDeleted || action.isDeleting || action.rect.isEmpty()) {
            return false;
        }
        if (!isProfileV2()) {
            bounds.set(action.rect);
            return true;
        }
        if (!isShown()) return false;
        final float halfWidth = Math.min(dp(74), getProfileV2Pitch()) / 2f;
        final float visibleTop = Math.max(0, action.rect.top);
        final float clipBottom = clipHeight >= 0f ? clipHeight - getY() : Float.POSITIVE_INFINITY;
        final float visibleBottom = ProfileV2ActionGeometry.visibleBottom(
                top, ypadding, currentHeight, targetHeight,
                action.rect.bottom, getHeight(), clipBottom, getAlpha());
        bounds.set(Math.max(0, action.rect.centerX() - halfWidth), visibleTop,
                Math.min(getWidth(), action.rect.centerX() + halfWidth), visibleBottom);
        return !bounds.isEmpty();
    }

    private boolean isActionHit(Action action, float x, float y) {
        if (!isProfileV2()) return action.rect.contains(x, y);
        return actionInputBounds(action, inputBounds) && inputBounds.contains(x, y);
    }

    @Override
    protected boolean verifyDrawable(@NonNull Drawable who) {
        return super.verifyDrawable(who) || who instanceof LoadingDrawable;
    }

    /** Refresh labels in retained profile views without resetting animated icons. */
    public void refreshProfileV2Language() {
        if (!isProfileV2()) return;
        for (int i = 0; i < actions.size(); i++) {
            Action action = actions.get(i);
            if (action.titleResource != 0 && !action.isDeleted) {
                action.setTextResource(action.titleResource);
            }
        }
        invalidate();
        sendAccessibilityEvent(AccessibilityEvent.TYPE_WINDOW_CONTENT_CHANGED);
    }

    public void beginApplyingActions() {
        isApplying = true;
    }

    public void commitActions() {
        if (isApplying) {
            isApplying = false;
            applyVisibleActions();
        }
    }

    public void set(int key, boolean enabled) {
        boolean changed;
        if (enabled) {
            changed = allAvailableActions.add(key);
        } else {
            changed = allAvailableActions.remove(key);
        }
        if (changed) {
            applyVisibleActions();
        }
    }

    public void setProfileV2BotRestart(boolean restart) {
        if (!isProfileV2() || mode != MODE_BOT || profileV2BotRestart == restart) return;
        profileV2BotRestart = restart;
        // Keep distinct action/virtual accessibility IDs for stop and restart.
        // A stale touch on Stop must not become an implicit Restart.
        applyVisibleActions();
    }

    public void setNotifications(boolean enabled) {
        final boolean animated = isNotificationsEnabled != enabled;
        isNotificationsEnabled = enabled;
        Action notificationAction = find(KEY_NOTIFICATION);
        if (notificationAction != null) {
            final CharSequence previousLabel = notificationAction.accessibilityText;
            updateNotification(notificationAction, animated);
            notifyProfileV2AccessibilityLabelChange(notificationAction, previousLabel);
            invalidate();
        } else {
            allAvailableActions.add(KEY_NOTIFICATION);
            applyVisibleActions();
        }
    }

    public void addCameraAction() {
        Action action = new Action(ActionButton.SET_PHOTO);
        action.key = KEY_SET_PHOTO;
        actions.add(action);
    }

    public void addEditInfo() {
        final Action action = new Action(ActionButton.EDIT_INFO);
        action.key = KEY_EDIT_INFO;
        actions.add(action);
    }

    public void addSettings() {
        final Action action = new Action(ActionButton.SETTINGS);
        action.key = KEY_SETTINGS;
        actions.add(action);
    }

    public void startAnimatedActions() {
        if (mode == MODE_MY_PROFILE) {
            int c = actions.size();
            for (int i = 0; i < c; i++) {
                Action a = actions.get(i);
                if (a.drawableAnimated != null) {
                    if (a.key == KEY_EDIT_USERNAME) {
                        a.drawableAnimated.setCurrentFrame(14);
                    } else {
                        a.drawableAnimated.setCurrentFrame(0);
                    }
                    a.drawableAnimated.start();
                }
            }
        }
    }

    public boolean supportsEditInfo() {
        return mode == MODE_MY_PROFILE;
    }

    public void startCameraAnimation() {
        Action camera = find(KEY_SET_PHOTO);
        if (camera != null && camera.drawableAnimated != null) {
            camera.drawableAnimated.start();
        }
    }

    public boolean canHaveJoinAction() {
        return mode == MODE_CHANNEL || mode == MODE_GROUP;
    }

    private boolean canPlayProfileV2MuteAnimation() {
        return SharedConfig.animationsEnabled()
                && !org.telegram.messenger.yumigram.style.UiStyleManager.isReducedMotionEnabled();
    }

    private void discardProfileV2MuteAnimation(Action action) {
        final RLottieDrawable old = action.drawableAnimated;
        if (old == null) return;
        // The matching static outline and filled icons are already loaded.
        action.drawableAnimated = null;
        old.setMasterParent(null);
        old.recycle(true);
    }

    private void updateNotification(Action notificationAction, boolean animated) {
        final ActionButton button = isNotificationsEnabled ? ActionButton.NOTIFICATION_MUTE : ActionButton.NOTIFICATION_UNMUTE;
        if (isProfileV2()) {
            // iOS ProfileModel/ProfileContent.swift: only a real mute-state flip
            // plays the new icon once, not a relayout or a look/ink update.
            final Boolean previous = notificationAction.notificationEnabledState;
            final boolean playAnimation = canPlayProfileV2MuteAnimation();
            if (previous != null && previous == isNotificationsEnabled) {
                if (!playAnimation) discardProfileV2MuteAnimation(notificationAction);
                final String label = getString(button.title);
                if (!TextUtils.equals(label, notificationAction.accessibilityText)) {
                    notificationAction.setTextResource(button.title);
                }
                return;
            }
            discardProfileV2MuteAnimation(notificationAction);
            animated = previous != null && playAnimation;
            notificationAction.notificationEnabledState = isNotificationsEnabled;
        } else {
            notificationAction.notificationEnabledState = null;
        }
        if (animated) {
            notificationAction.setTextResource(button.title);
            notificationAction.updateDrawable(
                isNotificationsEnabled ? R.raw.profile_unmuting : R.raw.profile_muting,
                button.filledIcon,
                button.outlineIcon
            );
        } else {
            notificationAction.update(button);
        }
    }

    private void applyVisibleActions() {
        if (isApplying) return;
        if (mode == MODE_MY_PROFILE) {
            activeCount = actions.size();
            invalidate();
            return;
        }

        List<Action> out = new ArrayList<>();
        boolean join = hasJoin();

        switch (mode) {
            case MODE_USER:
                insertIfAvailable(out, KEY_MESSAGE);
                if (isProfileV2()) {
                    insertIfAvailable(out, KEY_CALL);
                    insertIfAvailable(out, KEY_NOTIFICATION);
                } else {
                    insertIfAvailable(out, KEY_NOTIFICATION);
                    insertIfAvailable(out, KEY_CALL);
                }
                insertIfAvailable(out, KEY_VIDEO);
                insertIfNotAvailable(out, KEY_GIFT, KEY_VIDEO);
                if (isProfileV2()) out.add(getOrCreate(KEY_MORE));
                break;
            case MODE_TOPIC:
                insertIfAvailable(out, KEY_MESSAGE);
                insertIfAvailable(out, KEY_NOTIFICATION);
                break;
            case MODE_CHANNEL:
                if (join) {
                    insertIfAvailable(out, KEY_JOIN);
                } else {
                    insertIfAvailable(out, KEY_VOICE_CHAT);
                    insertIfNotAvailable(out, KEY_STREAM, KEY_VOICE_CHAT);
                }
                insertIfAvailable(out, KEY_NOTIFICATION);
                if (!join) {
                    insertIfAvailable(out, KEY_DISCUSS);
                    insertIfNotAvailable2(out, KEY_GIFT, KEY_DISCUSS, KEY_STORY);
                }
                insertIfNotAvailable(out, KEY_SHARE, KEY_STORY);
                if (join) {
                    out.add(getOrCreate(KEY_REPORT));
                } else {
                    insertIfAvailable(out, KEY_STORY);
                    insertIfNotAvailable(out, KEY_LEAVE, KEY_STORY);
                }
                break;
            case MODE_GROUP:
            case MODE_FORUM:
                if (join) {
                    insertIfAvailable(out, KEY_JOIN);
                } else {
                    insertIfAvailable(out, KEY_MESSAGE);
                }
                insertIfAvailable(out, KEY_NOTIFICATION);
                if (join) {
                    out.add(getOrCreate(KEY_REPORT));
                } else {
                    insertIfAvailable(out, KEY_VOICE_CHAT);
                    insertIfNotAvailable(out, KEY_STREAM, KEY_VOICE_CHAT);
                    insertIfAvailable(out, KEY_STORY);
                    insertIfAvailable(out, KEY_LEAVE);
                }
                break;
            case MODE_BOT:
                insertIfAvailable(out, KEY_MESSAGE);
                insertIfAvailable(out, KEY_NOTIFICATION);
                insertIfAvailable(out, KEY_SHARE);
                out.add(getOrCreate(isProfileV2() && profileV2BotRestart ? KEY_RESTART_BOT : KEY_STOP));
                break;
        }

        AndroidUtilities.runOnUIThread(() -> {
            if (isProfileV2() && profileV2ActionOrderChanged(out)) {
                profileV2AccessibilityStructureDirty = true;
            }
            int oldCount = activeCount;
            activeCount = out.size();

            if (oldCount != activeCount && radialGradient != null) {
                createColorShader();
            }

            int c = actions.size();
            for (int i = 0; i < c; i++) {
                Action a = actions.get(i);
                if (a.isDeleting && !a.isDeleted) {
                    out.add(a);
                } else if (find(out, a.key) == null) {
                    a.delete();
                    out.add(a);
                }
            }

            actions.clear();
            actions.addAll(out);
            pruneProfileV2Accessibility();
            invalidate();
        });
    }

    private void insertIfAvailable(List<Action> list, int key) {
        if (allAvailableActions.contains(key)) {
            list.add(getOrCreate(key));
        }
    }

    private void insertIfNotAvailable(List<Action> list, int key, int notAvailable) {
        if (allAvailableActions.contains(key) &&
                !allAvailableActions.contains(notAvailable)) {
            list.add(getOrCreate(key));
        }
    }

    private void insertIfNotAvailable2(List<Action> list, int key, int notAvailable1, int notAvailable2) {
        if (allAvailableActions.contains(key) &&
                !allAvailableActions.contains(notAvailable1) &&
                !allAvailableActions.contains(notAvailable2)) {
            list.add(getOrCreate(key));
        }
    }

    private boolean hasJoin() {
        return allAvailableActions.contains(KEY_JOIN) &&
                !allAvailableActions.contains(KEY_LEAVE);
    }

    private Action getOrCreate(int key) {
        Action newAction = find(key);
        if (newAction != null) {
            if (key == KEY_NOTIFICATION) {
                updateNotification(newAction, false);
            }
            return newAction;
        }

        switch (key) {
            case KEY_MESSAGE:
                newAction = new Action(ActionButton.MESSAGE);
                break;
            case KEY_DISCUSS:
                newAction = new Action(ActionButton.DISCUSS);
                break;
            case KEY_GIFT:
                newAction = new Action(ActionButton.GIFT);
                newAction.supportsLoading = true;
                newAction.stopDelay = 200;
                break;
            case KEY_SHARE:
                newAction = new Action(ActionButton.SHARE);
                break;
            case KEY_CALL:
                newAction = new Action(ActionButton.CALL);
                callAction = newAction;
                newAction.supportsLoading = true;
                newAction.stopDelay = 500;
                break;
            case KEY_VIDEO:
                newAction = new Action(ActionButton.VIDEO);
                newAction.supportsLoading = true;
                newAction.stopDelay = 500;
                break;
            case KEY_JOIN:
                newAction = new Action(ActionButton.JOIN);
                newAction.supportsLoading = true;
                newAction.callDelay = 300;
                break;
            case KEY_REPORT:
                newAction = new Action(ActionButton.REPORT);
                newAction.supportsLoading = true;
                newAction.stopDelay = 500;
                break;
            case KEY_LEAVE:
                newAction = new Action(ActionButton.LEAVE);
                newAction.supportsLoading = true;
                newAction.supportsAnimate = R.raw.profile_leave;
                newAction.stopDelay = 300;
                break;
            case KEY_VOICE_CHAT:
                newAction = new Action(ActionButton.VOICE_CHAT);
                newAction.supportsLoading = true;
                newAction.supportsAnimate = R.raw.profile_voicechat;
                newAction.stopDelay = 500;
                break;
            case KEY_STREAM:
                newAction = new Action(ActionButton.STREAM);
                newAction.supportsLoading = true;
                newAction.supportsAnimate = R.raw.profile_voicechat;
                newAction.stopDelay = 500;
                break;
            case KEY_STORY:
                newAction = new Action(ActionButton.STORY);
                break;
            case KEY_RESTART_BOT:
                newAction = new Action(ActionButton.RESTART_BOT);
                newAction.supportsLoading = true;
                newAction.stopDelay = 300;
                break;
            case KEY_STOP:
                newAction = new Action(ActionButton.STOP);
                newAction.supportsLoading = true;
                newAction.stopDelay = 300;
                break;
            case KEY_MORE:
                newAction = new Action(ActionButton.MORE);
                break;
            case KEY_NOTIFICATION:
                newAction = new Action();
                updateNotification(newAction, false);
                break;
        }

        if (newAction != null) {
            newAction.key = key;
        }
        return newAction;
    }

    private Action find(int key) {
        return find(actions, key);
    }

    private Action find(List<Action> actions, int key) {
        int c = actions.size();
        for (int i = 0; i < c; i++) {
            Action a = actions.get(i);
            if (!a.isDeleting && a.key == key) {
                return a;
            }
        }
        return null;
    }

    public boolean hasCall() {
        return allAvailableActions.contains(KEY_CALL) && callAction != null;
    }

    private boolean callAnimationStateLoaded = false;
    private float callBackwardAnimateFromX = -1;
    private float callBackwardAnimateFromY = -1;

    public void applyCallTransition(
            View callView,
            boolean isOpen,
            float maxBottom,
            float fraction
    ) {
        if (callView == null || getMeasuredWidth() <= 0f) {
            return;
        }

        float callAnimateFromX = callView.getLeft();
        float callAnimateFromY = callView.getTop();
        if (isOpen) {
            int c = actions.size();
            final float width = getItemWidth();
            final float betweenPadding = isProfileV2() ? getProfileV2Pitch() - width : xpadding / 2f;
            float left = isProfileV2() ? (getMeasuredWidth() - width * activeCount - betweenPadding * (activeCount - 1)) / 2f : xpadding;

            for (int i = 0; i < c; i++) {
                Action action = actions.get(i);
                if (action.isDeleted) continue;
                if (action.key == KEY_CALL) {
                    callAction.rect.set(left, top, left + width, top + targetHeight);
                    break;
                }
                left += width + betweenPadding;
            }

            updateBounds(callAction);

            float callAnimateEndY = maxBottom - targetHeight - ypadding - top
                    + callAction.bounds.centerY()
                    - callView.getMeasuredHeight() / 2f
                    - callAnimateFromY;
            float callAnimateEndX = callAction.bounds.centerX()
                    - callView.getMeasuredWidth() / 2f
                    - callAnimateFromX;

            callView.setTranslationX(AndroidUtilities.lerp(0f, callAnimateEndX, fraction));
            callView.setTranslationY(AndroidUtilities.lerp(0f, callAnimateEndY, fraction));
        } else {
            if (!callAnimationStateLoaded) {
                callAnimationStateLoaded = true;
                callBackwardAnimateFromY = getTranslationY()
                        + callAction.bounds.centerY()
                        - callView.getMeasuredHeight() / 2f
                        - callAnimateFromY;

                callBackwardAnimateFromX = callAction.bounds.centerX()
                        - callView.getMeasuredWidth() / 2f
                        - callAnimateFromX;
            }

            callView.setTranslationX(AndroidUtilities.lerp(0f, callBackwardAnimateFromX, fraction));
            callView.setTranslationY(AndroidUtilities.lerp(0f, callBackwardAnimateFromY, fraction));
        }

        if (callView.getVisibility() != View.VISIBLE) {
            callView.setVisibility(View.VISIBLE);
        }
    }

    public interface OnActionClickListener {
        void onClick(int key, float x, float y);
    }

    private class Action {
        int key;

        private final ButtonBounce bounce = new ButtonBounce(ProfileActionsView.this);
        private final AnimatedFloat menuInkAlpha = new AnimatedFloat(1f, ProfileActionsView.this,
                0, 200, CubicBezierInterpolator.EASE_BOTH);
        final RectF prevRect = new RectF();
        final RectF rect = new RectF();

        private final AnimatedFloat positionFraction = new AnimatedFloat(ProfileActionsView.this, 0, 250, CubicBezierInterpolator.DEFAULT);
        private final RectF to = new RectF();
        private final RectF from = new RectF();

        private final Rect bounds = new Rect();
        private Drawable drawableFilled;
        private Drawable drawableOutline;
        private RLottieDrawable drawableAnimated;
        private Text text;
        private CharSequence accessibilityText;
        private @StringRes int titleResource;
        private Boolean notificationEnabledState;
        private CharSequence labelText;
        private float lastLabelWidth = -1f;
        private float textScale = 1.0f;

        public void setBounds(int l, int t, int r, int b) {
            bounds.set(l, t, r, b);
            checkBounds();
        }

        private void checkBounds() {
            if (drawableAnimated != null) {
                drawableAnimated.setBounds(bounds);
            }
            if (drawableFilled != null) {
                drawableFilled.setBounds(bounds);
            }
            if (drawableOutline != null) {
                drawableOutline.setBounds(bounds);
            }
        }

        private void setTextResource(@StringRes int resource) {
            titleResource = resource;
            setText(getString(resource));
        }

        public void setText(CharSequence cs) {
            accessibilityText = cs;
            java.util.Locale locale = org.telegram.messenger.LocaleController.getInstance().getCurrentLocale();
            if (locale == null) locale = java.util.Locale.getDefault();
            labelText = isProfileV2() ? cs.toString().toLowerCase(locale) : cs;
            lastLabelWidth = -1f;
            this.text = new Text(labelText, 11, isProfileV2() ? AndroidUtilities.regular() : AndroidUtilities.bold())
                .multiline(isProfileV2() ? 1 : 3)
                .align(Layout.Alignment.ALIGN_CENTER);
        }

        boolean isOpening = false;
        boolean isDeleting = false;
        boolean isDeleted = false;

        int iconTranslationY = 0;
        float iconScale = 1f;

        LoadingDrawable loadingDrawable;
        int loadingColor;
        boolean isLoading;
        boolean supportsLoading;
        int supportsAnimate;
        int callDelay = 0;
        long startTime;
        int stopDelay;

        @Deprecated
        public Action() {
        }

        public Action(ActionButton button) {
            update(button);
        }

        public float getAlpha() {
            if (isDeleting) {
                return 1f - positionFraction.set(1f);
            } else if (isOpening) {
                return positionFraction.set(1f);
            } else {
                return 1f;
            }
        }

        public void delete() {
            if (loadingDrawable != null) {
                loadingDrawable.disappear();
                supportsLoading = false;
                isLoading = false;
            }
            isDeleting = true;

            boolean isFirstItem = prevRect.left - 1 <= xpadding;
            boolean isLastItem = prevRect.right + 1 >= getMeasuredWidth() - xpadding;

            if (isFirstItem && isLastItem) {
                isFirstItem = isLastItem = false;
            }
            from.set(prevRect);
            to.set(prevRect);

            if (isFirstItem) {
                to.right = to.left;
            } else if (isLastItem) {
                to.left = to.right;
            } else if ((key == KEY_GIFT || key == KEY_DISCUSS) && mode == MODE_CHANNEL) {
                to.left = to.right;
            } else {
                to.left = to.right = to.centerX();
            }
            positionFraction.set(0f, true);
        }

        @Deprecated
        public void updateDrawable(boolean animated, int drawableRes) {
            if (animated) {
                updateDrawable(drawableRes, 0, 0);
            } else {
                updateDrawable(0, drawableRes, drawableRes);
            }
        }

        @Deprecated
        public void update(boolean animated, int drawableRes, int textRes) {
            updateDrawable(animated, drawableRes);
            setTextResource(textRes);
        }

        public void updatePosition() {
            if (isDeleting) {
                animatePosition();
                return;
            }

            if (isOpeningLayout) {
                isOpening = false;
                prevRect.set(rect);
                from.set(rect);
                to.set(rect);
                positionFraction.set(1f, true);
                return;
            }

            if (to.isEmpty()) {
                isOpening = true;
                to.set(rect);
                from.set(rect);

                boolean fromRight = rect.left - 1 <= xpadding;
                boolean fromLeft = rect.right + 1 >= getMeasuredWidth() - xpadding;

                if ((fromRight && fromLeft) ||
                        (firstAction != null && firstAction.key == key) ||
                        (lastAction != null && lastAction.key == key)) {
                    fromRight = fromLeft = false;
                }

                if ((key == KEY_CALL || key == KEY_VIDEO) && mode == MODE_USER) {
                    fromLeft = false;
                    fromRight = true;
                } else if ((key == KEY_GIFT || key == KEY_DISCUSS) && mode == MODE_CHANNEL) {
                    fromLeft = false;
                    fromRight = true;
                } else if (fromRight && firstAction != null && !firstAction.isDeleting) {
                    fromLeft = true;
                    fromRight = false;
                } else if (fromLeft && lastAction != null && !lastAction.isDeleting) {
                    fromLeft = false;
                    fromRight = true;
                }

                if (fromRight) {
                    from.left = from.right;
                } else if (fromLeft) {
                    from.right = from.left;
                } else {
                    from.left = from.right = to.centerX();
                }

                positionFraction.set(0f, true);
            }

            if (!rect.equals(to)) {
                from.set(prevRect);
                to.set(rect);
                positionFraction.set(0f, true);
            }

            animatePosition();
            prevRect.set(rect);
        }

        private void animatePosition() {
            float fraction = positionFraction.set(1f);
            if (fraction != 1f) {
                rect.left = AndroidUtilities.lerp(from.left, to.left, fraction);
                rect.right = AndroidUtilities.lerp(from.right, to.right, fraction);
            } else {
                isOpening = false;
                if (isDeleting) {
                    isDeleted = true;
                }
            }
        }

        public float getScale() {
            return bounce.getScale(0.04f);
        }

        public void update(ActionButton button) {
            updateDrawable(button.animatedIcon, button.filledIcon, button.outlineIcon, button.animatedIconPlays);
            setTextResource(button.title);
        }

        @SuppressLint("UseCompatLoadingForDrawables")
        public void updateDrawable(@RawRes int animatedRes, @DrawableRes int filledRes, @DrawableRes int outlineRes) {
            updateDrawable(animatedRes, filledRes, outlineRes, true);
        }

        @SuppressLint("UseCompatLoadingForDrawables")
        private void updateDrawable(@RawRes int animatedRes, @DrawableRes int filledRes, @DrawableRes int outlineRes, boolean playAnimatedIcon) {
            if (animatedRes != 0) {
                RLottieDrawable drawable = new RLottieDrawable(animatedRes, dp(56), dp(56), false, null);
                drawable.setMasterParent(ProfileActionsView.this);
                if (playAnimatedIcon) {
                    drawable.start();
                } else {
                    drawable.setAutoRepeat(0);
                    drawable.setCurrentFrame(drawable.getFramesCount() - 1, false);
                }
                drawableAnimated = drawable;
            } else {
                drawableAnimated = null;
            }
            drawableFilled = filledRes != 0 ? getResources().getDrawable(filledRes).mutate() : null;
            drawableOutline = outlineRes != 0 ? getResources().getDrawable(outlineRes).mutate() : null;

            checkBounds();
        }
    }

    public enum ActionButton {
        MESSAGE(R.string.ProfileActionsMessage, R.drawable.filled_profile_message_24, R.drawable.outline_profile_message_24),
        NOTIFICATION_MUTE(R.string.ProfileButtonMute, R.drawable.filled_profile_mute_24, R.drawable.outline_profile_mute_24),
        NOTIFICATION_UNMUTE(R.string.ProfileButtonUnmute, R.drawable.filled_profile_unmute_24, R.drawable.outline_profile_unmute_24),
        DISCUSS(R.string.ProfileActionsDiscuss, R.drawable.filled_profile_message_24, R.drawable.outline_profile_message_24),
        GIFT(R.string.ProfileActionsGift, R.drawable.gift, R.drawable.input_gift_s),
        SHARE(R.string.ProfileActionsShare, R.drawable.action_share, R.drawable.msg_share),
        CALL(R.string.ProfileActionsCall, R.drawable.filled_profile_call_24, R.drawable.outline_profile_call_24),
        VIDEO(R.string.ProfileActionsVideo, R.drawable.filled_profile_video_24, R.drawable.outline_profile_video_24),
        JOIN(R.string.ProfileActionsJoin, R.drawable.filled_profile_member_24, R.drawable.outline_profile_member_24),
        REPORT(R.string.ProfileActionsReport, R.drawable.report, R.drawable.msg_report),
        LEAVE(R.string.ProfileActionsLeave, R.drawable.leave, R.drawable.leave),
        VOICE_CHAT(R.string.ProfileActionsVoiceChat, R.drawable.live_stream, R.drawable.live_stream),
        STREAM(R.string.ProfileActionsLiveStream, R.drawable.live_stream, R.drawable.live_stream),
        STORY(R.string.ProfileActionsAddStory, R.drawable.filled_profile_story, R.drawable.outline_profile_story),
        STOP(R.string.ProfileActionsStop, R.drawable.filled_profile_stop_24, R.drawable.outline_profile_stop_24),
        RESTART_BOT(R.string.BotRestart, R.drawable.msg_retry, R.drawable.msg_retry),
        SET_PHOTO(R.string.ProfileActionsEditPhoto2, R.drawable.filled_profile_photo, R.drawable.outline_profile_photo),
        EDIT_USERNAME(R.string.ProfileActionsEditUsername, R.drawable.filled_profile_edit_24, R.drawable.outline_profile_edit_24),
        EDIT_INFO(R.string.ProfileActionsEditInfo, R.drawable.filled_profile_edit_24, R.drawable.outline_profile_edit_24),
        SETTINGS(R.string.Settings, R.drawable.filled_profile_settings, R.drawable.outline_profile_settings),
        MORE(R.raw.anim_profilemore, R.string.YumiProfileMore, 0, 0, false),;

        final @RawRes int animatedIcon;
        final boolean animatedIconPlays;
        final @StringRes int title;
        final @DrawableRes int filledIcon;
        final @DrawableRes int outlineIcon;

        ActionButton(@StringRes int title, @DrawableRes int filledIcon, @DrawableRes int outlineIcon) {
            this(0, title, filledIcon, outlineIcon, false);
        }

        ActionButton(@RawRes int animatedIcon, @StringRes int title, @DrawableRes int filledIcon, @DrawableRes int outlineIcon, boolean animatedIconPlays) {
            this.animatedIcon = animatedIcon;
            this.animatedIconPlays = animatedIconPlays;
            this.title = title;
            this.filledIcon = filledIcon;
            this.outlineIcon = outlineIcon;
        }
    }

    // Virtual accessibility focus belongs to the currently visible V2 action,
    // not to the host View. Follow ExploreByTouchHelper's focus/hover contract.
    private static final int NO_VIRTUAL_ACTION = Integer.MIN_VALUE;
    private int profileV2FocusedAction = NO_VIRTUAL_ACTION;
    private int profileV2HoveredAction = NO_VIRTUAL_ACTION;

    private boolean profileV2AccessibilityStructureDirty;

    // ExploreByTouchHelper.invalidateRoot is required after virtual children
    // change. Compare active ordered keys, not the transient deleting rows.
    private boolean profileV2ActionOrderChanged(List<Action> next) {
        int index = 0;
        for (Action current : actions) {
            if (current.isDeleted || current.isDeleting) continue;
            while (index < next.size() && (next.get(index).isDeleted || next.get(index).isDeleting)) {
                index++;
            }
            if (index >= next.size() || current.key != next.get(index++).key) return true;
        }
        while (index < next.size()) {
            final Action item = next.get(index++);
            if (!item.isDeleted && !item.isDeleting) return true;
        }
        return false;
    }

    private void dispatchProfileV2AccessibilityStructureChange() {
        if (!isProfileV2() || !profileV2AccessibilityStructureDirty) return;
        // The next draw has now assigned the new actions' bounds. A framework
        // query caused by this event can see the newly visible virtual nodes.
        profileV2AccessibilityStructureDirty = false;
        notifyProfileV2AccessibilityChange(AccessibilityNodeProvider.HOST_VIEW_ID,
                AccessibilityEvent.CONTENT_CHANGE_TYPE_SUBTREE);
    }

    private void notifyProfileV2AccessibilityLabelChange(Action action, CharSequence previousLabel) {
        if (isProfileV2() && !TextUtils.equals(previousLabel, action.accessibilityText)
                && actionInputBounds(action, inputBounds)) {
            notifyProfileV2AccessibilityChange(action.key, AccessibilityEvent.CONTENT_CHANGE_TYPE_TEXT);
        }
    }

    private void notifyProfileV2AccessibilityChange(int id, int changeType) {
        if (getParent() == null) return;
        final AccessibilityManager manager = (AccessibilityManager)
                getContext().getSystemService(Context.ACCESSIBILITY_SERVICE);
        if (manager == null || !manager.isEnabled()) return;
        final AccessibilityEvent event = AccessibilityEvent.obtain(AccessibilityEvent.TYPE_WINDOW_CONTENT_CHANGED);
        if (id == AccessibilityNodeProvider.HOST_VIEW_ID) {
            onInitializeAccessibilityEvent(event);
            event.setSource(this);
        } else {
            event.setSource(this, id);
            event.setClassName(android.widget.Button.class.getName());
            event.setPackageName(getContext().getPackageName());
            event.setEnabled(true);
            final Action item = find(id);
            if (item != null && item.accessibilityText != null) {
                event.getText().add(item.accessibilityText);
            }
        }
        event.setContentChangeTypes(changeType);
        getParent().requestSendAccessibilityEvent(this, event);
    }

    private ProfileV2AccessibilityObserver profileV2AccessibilityObserver;

    private void startProfileV2AccessibilityObserver() {
        if (!isProfileV2() || profileV2AccessibilityObserver != null) return;
        final AccessibilityManager manager = (AccessibilityManager)
                getContext().getSystemService(Context.ACCESSIBILITY_SERVICE);
        if (manager == null) return;
        final ProfileV2AccessibilityObserver observer = new ProfileV2AccessibilityObserver(manager);
        profileV2AccessibilityObserver = observer;
        // These overloads deliver on the process main handler and exist before minSdk 24.
        manager.addAccessibilityStateChangeListener(observer);
        manager.addTouchExplorationStateChangeListener(observer);
        if (!manager.isEnabled() || !manager.isTouchExplorationEnabled()) {
            clearProfileV2Accessibility();
        }
    }

    private void stopProfileV2AccessibilityObserver() {
        final ProfileV2AccessibilityObserver observer = profileV2AccessibilityObserver;
        if (observer == null) return;
        // Framework notifications may already be queued from a snapshot of the
        // listener set. Retire this exact observer before unregistering both.
        profileV2AccessibilityObserver = null;
        observer.manager.removeAccessibilityStateChangeListener(observer);
        observer.manager.removeTouchExplorationStateChangeListener(observer);
    }

    private final class ProfileV2AccessibilityObserver implements
            AccessibilityManager.AccessibilityStateChangeListener,
            AccessibilityManager.TouchExplorationStateChangeListener {
        private final AccessibilityManager manager;

        private ProfileV2AccessibilityObserver(AccessibilityManager manager) {
            this.manager = manager;
        }

        private void onStateChanged(boolean enabled) {
            if (!enabled && profileV2AccessibilityObserver == this && isProfileV2()) {
                // A new screen-reader session must not inherit the previous
                // session's focused/hovered virtual action, even without a draw.
                clearProfileV2Accessibility();
            }
        }

        @Override
        public void onAccessibilityStateChanged(boolean enabled) {
            onStateChanged(enabled);
        }

        @Override
        public void onTouchExplorationStateChanged(boolean enabled) {
            onStateChanged(enabled);
        }
    }

    private boolean isProfileV2TouchExplorationEnabled() {
        final AccessibilityManager manager = (AccessibilityManager)
                getContext().getSystemService(Context.ACCESSIBILITY_SERVICE);
        return manager != null && manager.isEnabled() && manager.isTouchExplorationEnabled();
    }

    private void sendProfileV2AccessibilityEvent(int id, int type) {
        if (id == NO_VIRTUAL_ACTION || getParent() == null) return;
        final AccessibilityManager manager = (AccessibilityManager)
                getContext().getSystemService(Context.ACCESSIBILITY_SERVICE);
        if (manager == null || !manager.isEnabled()) return;
        final AccessibilityEvent event = AccessibilityEvent.obtain(type);
        event.setClassName(android.widget.Button.class.getName());
        event.setPackageName(getContext().getPackageName());
        event.setEnabled(true);
        event.setSource(this, id);
        final Action action = find(id);
        if (action != null && action.accessibilityText != null) {
            event.getText().add(action.accessibilityText);
        }
        getParent().requestSendAccessibilityEvent(this, event);
    }

    private boolean clearProfileV2AccessibilityFocus(int id) {
        if (id == NO_VIRTUAL_ACTION || profileV2FocusedAction != id) return false;
        profileV2FocusedAction = NO_VIRTUAL_ACTION;
        sendProfileV2AccessibilityEvent(id, AccessibilityEvent.TYPE_VIEW_ACCESSIBILITY_FOCUS_CLEARED);
        invalidate();
        return true;
    }

    private boolean requestProfileV2AccessibilityFocus(int id) {
        if (!isProfileV2TouchExplorationEnabled() || profileV2FocusedAction == id
                || !actionInputBounds(find(id), inputBounds)) {
            return false;
        }
        clearProfileV2AccessibilityFocus(profileV2FocusedAction);
        profileV2FocusedAction = id;
        sendProfileV2AccessibilityEvent(id, AccessibilityEvent.TYPE_VIEW_ACCESSIBILITY_FOCUSED);
        invalidate();
        return true;
    }

    private void setProfileV2HoveredAction(int id) {
        if (profileV2HoveredAction == id) return;
        final int previous = profileV2HoveredAction;
        profileV2HoveredAction = id;
        // Send enter before exit, matching AndroidX ExploreByTouchHelper.
        sendProfileV2AccessibilityEvent(id, AccessibilityEvent.TYPE_VIEW_HOVER_ENTER);
        sendProfileV2AccessibilityEvent(previous, AccessibilityEvent.TYPE_VIEW_HOVER_EXIT);
    }

    private void clearProfileV2Accessibility() {
        clearProfileV2AccessibilityFocus(profileV2FocusedAction);
        setProfileV2HoveredAction(NO_VIRTUAL_ACTION);
    }

    private void pruneProfileV2Accessibility() {
        if (!isProfileV2()) return;
        if (profileV2FocusedAction != NO_VIRTUAL_ACTION
                && !actionInputBounds(find(profileV2FocusedAction), inputBounds)) {
            clearProfileV2AccessibilityFocus(profileV2FocusedAction);
        }
        if (profileV2HoveredAction != NO_VIRTUAL_ACTION
                && !actionInputBounds(find(profileV2HoveredAction), inputBounds)) {
            setProfileV2HoveredAction(NO_VIRTUAL_ACTION);
        }
    }

    @Override
    protected boolean dispatchHoverEvent(MotionEvent event) {
        if (isProfileV2() && isProfileV2TouchExplorationEnabled()) {
            switch (event.getActionMasked()) {
                case MotionEvent.ACTION_HOVER_ENTER:
                case MotionEvent.ACTION_HOVER_MOVE: {
                    int id = NO_VIRTUAL_ACTION;
                    for (Action action : actions) {
                        if (actionInputBounds(action, inputBounds)
                                && inputBounds.contains(event.getX(), event.getY())) {
                            id = action.key;
                            break;
                        }
                    }
                    setProfileV2HoveredAction(id);
                    if (id != NO_VIRTUAL_ACTION) return true;
                    break;
                }
                case MotionEvent.ACTION_HOVER_EXIT:
                    if (profileV2HoveredAction != NO_VIRTUAL_ACTION) {
                        setProfileV2HoveredAction(NO_VIRTUAL_ACTION);
                        return true;
                    }
                    break;
            }
        }
        return super.dispatchHoverEvent(event);
    }

    private AccessibilityNodeProvider accessibilityNodeProvider;
    @Override
    public AccessibilityNodeProvider getAccessibilityNodeProvider() {
        if (accessibilityNodeProvider == null) {
            accessibilityNodeProvider = new AccessibilityNodeProvider() {
                @Override
                public AccessibilityNodeInfo createAccessibilityNodeInfo(int virtualViewId) {
                    pruneProfileV2Accessibility();
                    int[] pos = {0, 0};
                    getLocationOnScreen(pos);
                    if (virtualViewId == HOST_VIEW_ID) {
                        AccessibilityNodeInfo info = AccessibilityNodeInfo.obtain(ProfileActionsView.this);
                        onInitializeAccessibilityNodeInfo(info);
                        info.setEnabled(true);

                        for (int i = 0; i < actions.size(); ++i) {
                            Action action = actions.get(i);
                            if (actionInputBounds(action, inputBounds)) {
                                info.addChild(ProfileActionsView.this, action.key);
                            }
                        }

                        return info;
                    } else {
                        Action action = null;
                        for (int i = 0; i < actions.size(); ++i) {
                            if (actions.get(i).key == virtualViewId) {
                                action = actions.get(i);
                                break;
                            }
                        }
                        if (!actionInputBounds(action, inputBounds)) return null;

                        AccessibilityNodeInfo info = AccessibilityNodeInfo.obtain();
                        info.setSource(ProfileActionsView.this, virtualViewId);
                        info.setParent(ProfileActionsView.this);
                        info.setPackageName(getContext().getPackageName());

                        info.addAction(AccessibilityNodeInfo.ACTION_CLICK);
                        if (isProfileV2()) {
                            final boolean focused = profileV2FocusedAction == virtualViewId;
                            info.setAccessibilityFocused(focused);
                            info.addAction(focused ? AccessibilityNodeInfo.ACTION_CLEAR_ACCESSIBILITY_FOCUS
                                    : AccessibilityNodeInfo.ACTION_ACCESSIBILITY_FOCUS);
                        } else {
                            info.addAction(AccessibilityNodeInfo.ACTION_ACCESSIBILITY_FOCUS);
                        }
                        info.setClickable(true);
                        info.setFocusable(true);
                        info.setEnabled(true);
                        info.setVisibleToUser(true);
                        info.setClassName(android.widget.Button.class.getName());

                        info.setText(action.accessibilityText);

                        Rect parentBounds = new Rect((int) inputBounds.left, (int) inputBounds.top,
                                (int) inputBounds.right, (int) inputBounds.bottom);
                        info.setBoundsInParent(parentBounds);
                        parentBounds.offset(pos[0], pos[1]);
                        info.setBoundsInScreen(parentBounds);

                        return info;
                    }
                }

                @Override
                public AccessibilityNodeInfo findFocus(int focus) {
                    if (isProfileV2() && focus == AccessibilityNodeInfo.FOCUS_ACCESSIBILITY) {
                        pruneProfileV2Accessibility();
                        if (profileV2FocusedAction != NO_VIRTUAL_ACTION) {
                            return createAccessibilityNodeInfo(profileV2FocusedAction);
                        }
                    }
                    return super.findFocus(focus);
                }

                @Override
                public boolean performAction(int virtualViewId, int action, @Nullable Bundle arguments) {
                    if (virtualViewId == HOST_VIEW_ID) {
                        return performAccessibilityAction(action, arguments);
                    }

                    if (isProfileV2()) {
                        if (action == AccessibilityNodeInfo.ACTION_ACCESSIBILITY_FOCUS) {
                            return requestProfileV2AccessibilityFocus(virtualViewId);
                        }
                        if (action == AccessibilityNodeInfo.ACTION_CLEAR_ACCESSIBILITY_FOCUS) {
                            return clearProfileV2AccessibilityFocus(virtualViewId);
                        }
                    }

                    Action button = null;
                    for (int i = 0; i < actions.size(); ++i) {
                        if (actions.get(i).key == virtualViewId) {
                            button = actions.get(i);
                            break;
                        }
                    }
                    if (!actionInputBounds(button, inputBounds)) return false;

                    if (action == AccessibilityNodeInfo.ACTION_ACCESSIBILITY_FOCUS) {
                        sendAccessibilityEventForVirtualView(virtualViewId, AccessibilityEvent.TYPE_VIEW_ACCESSIBILITY_FOCUSED);
                        return true;
                    } else if (action == AccessibilityNodeInfo.ACTION_CLICK) {
                        if (onActionClickListener != null) {
                            onActionClickListener.onClick(virtualViewId, button.rect.left, button.rect.top);
                        }
                        return true;
                    }

                    return false;
                }

                private void sendAccessibilityEventForVirtualView(int viewId, int eventType) {
                    sendAccessibilityEventForVirtualView(viewId, eventType, null);
                }

                private void sendAccessibilityEventForVirtualView(int viewId, int eventType, String text) {
                    AccessibilityManager am = (AccessibilityManager) getContext().getSystemService(Context.ACCESSIBILITY_SERVICE);
                    if (am.isTouchExplorationEnabled()) {
                        AccessibilityEvent event = AccessibilityEvent.obtain(eventType);
                        event.setPackageName(getContext().getPackageName());
                        event.setSource(ProfileActionsView.this, viewId);
                        if (text != null) {
                            event.getText().add(text);
                        }
                        if (getParent() != null) {
                            getParent().requestSendAccessibilityEvent(ProfileActionsView.this, event);
                        }
                    }
                }
            };
        }
        return accessibilityNodeProvider;
    }
}
