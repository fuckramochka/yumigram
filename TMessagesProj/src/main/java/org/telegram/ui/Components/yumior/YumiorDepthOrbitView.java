package org.telegram.ui.Components.yumior;

import android.animation.ValueAnimator;
import android.content.Context;
import android.database.ContentObserver;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.Rect;
import android.graphics.RectF;
import android.graphics.Typeface;
import android.graphics.drawable.Drawable;
import android.graphics.drawable.GradientDrawable;
import android.os.Build;
import android.os.Handler;
import android.os.Looper;
import android.os.SystemClock;
import android.provider.Settings;
import android.text.TextUtils;
import android.view.Gravity;
import android.view.HapticFeedbackConstants;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewParent;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.TextView;

import org.telegram.messenger.R;
import org.telegram.messenger.BuildConfig;
import org.telegram.messenger.yumigram.util.YumiLocale;

import java.util.List;

/** A settings-owned Depth orbit. Stable item identities, ordinary accessible buttons and real native motion.
 * It never writes a preference: callbacks must read and commit the owning setting, then update the item copy.
 */
public final class YumiorDepthOrbitView extends LinearLayout {
    public static final class Item {
        public final CharSequence title, subtitle, toggleLabel, detailsLabel;
        public final int iconResId;
        public final boolean active, canToggle, canDetails;

        public Item(CharSequence title, CharSequence subtitle, int iconResId, boolean active) {
            this(title, subtitle, iconResId, active, true, true, null, null);
        }

        public Item(CharSequence title, CharSequence subtitle, int iconResId,
                    boolean active, boolean canToggle, boolean canDetails,
                    CharSequence toggleLabel, CharSequence detailsLabel) {
            this.title = title; this.subtitle = subtitle; this.iconResId = iconResId;
            this.active = active; this.canToggle = canToggle; this.canDetails = canDetails;
            this.toggleLabel = toggleLabel; this.detailsLabel = detailsLabel;
        }
    }

    public interface Listener {
        void onSelected(int index);
        void onToggle(int index);
        void onDetails(int index);
    }

    private final float density;
    private final TextView title, subtitle, state, count;
    private final Button previous, next, toggle, details;
    private final Stage stage;
    private Item[] items = new Item[0];
    private CharSequence[] subtitles = new CharSequence[0], toggleLabels = new CharSequence[0], detailsLabels = new CharSequence[0];
    private boolean[] active = new boolean[0], canToggle = new boolean[0];
    private Drawable[] icons = new Drawable[0];
    private Listener listener;
    private YumiorTokens palette;
    private YumiorOrbitPhysics physics;
    private boolean preferenceReduced, systemReduced, hostActive = true;
    private int selected = -1;
    private boolean observerRegistered;
    private long listGeneration;
    private final ContentObserver motionObserver = new ContentObserver(new Handler(Looper.getMainLooper())) {
        @Override public void onChange(boolean selfChange) { refreshSystemMotion(); }
    };

    public YumiorDepthOrbitView(Context context) {
        super(context);
        density = getResources().getDisplayMetrics().density;
        setOrientation(VERTICAL);
        setClipChildren(false);
        setClipToPadding(false);
        setPadding(dp(16), dp(12), dp(16), dp(12));
        palette = YumiorTokens.resolve(null);

        LinearLayout header = new LinearLayout(context);
        header.setGravity(Gravity.CENTER_VERTICAL);
        previous = actionButton(context);
        previous.setText("‹");
        previous.setTextSize(23);
        previous.setContentDescription(YumiLocale.getString(R.string.Back));
        header.addView(previous, new LayoutParams(dp(48), LayoutParams.WRAP_CONTENT));
        title = new TextView(context);
        title.setTextSize(23);
        title.setTypeface(Typeface.DEFAULT, Typeface.BOLD);
        title.setGravity(Gravity.CENTER);
        title.setMinLines(2);
        title.setMaxLines(2);
        title.setEllipsize(TextUtils.TruncateAt.END);
        title.setAccessibilityLiveRegion(View.ACCESSIBILITY_LIVE_REGION_POLITE);
        if (Build.VERSION.SDK_INT >= 28) title.setAccessibilityHeading(true);
        LayoutParams titleParams = new LayoutParams(0, LayoutParams.WRAP_CONTENT, 1f);
        titleParams.setMargins(dp(8), 0, dp(8), 0);
        header.addView(title, titleParams);
        next = actionButton(context);
        next.setText("›");
        next.setTextSize(23);
        next.setContentDescription(YumiLocale.getString(R.string.Next));
        header.addView(next, new LayoutParams(dp(48), LayoutParams.WRAP_CONTENT));
        addView(header, new LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT));

        subtitle = new TextView(context);
        subtitle.setGravity(Gravity.CENTER);
        subtitle.setTextSize(14);
        subtitle.setMaxLines(3);
        subtitle.setEllipsize(TextUtils.TruncateAt.END);
        subtitle.setMinLines(3);
        addView(subtitle, new LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT));
        LinearLayout status = new LinearLayout(context);
        status.setGravity(Gravity.CENTER);
        state = new TextView(context);
        state.setTextSize(14);
        state.setGravity(Gravity.CENTER);
        status.addView(state, new LayoutParams(LayoutParams.WRAP_CONTENT, LayoutParams.WRAP_CONTENT));
        count = new TextView(context);
        count.setTextSize(13);
        count.setGravity(Gravity.CENTER);
        count.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
        LayoutParams countParams = new LayoutParams(LayoutParams.WRAP_CONTENT, LayoutParams.WRAP_CONTENT);
        countParams.setMargins(dp(12), 0, 0, 0);
        status.addView(count, countParams);
        addView(status, new LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT));

        stage = new Stage(context);
        addView(stage, new LayoutParams(LayoutParams.MATCH_PARENT, dp(342)));

        LinearLayout actions = new LinearLayout(context);
        toggle = actionButton(context);
        details = actionButton(context);
        LayoutParams toggleParams = new LayoutParams(0, LayoutParams.WRAP_CONTENT, 1f);
        toggleParams.setMargins(0, 0, dp(4), 0);
        LayoutParams detailsParams = new LayoutParams(0, LayoutParams.WRAP_CONTENT, 1f);
        detailsParams.setMargins(dp(4), 0, 0, 0);
        actions.addView(toggle, toggleParams);
        actions.addView(details, detailsParams);
        addView(actions, new LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT));
        previous.setOnClickListener(v -> selectItem(wrap(selected - 1), true));
        next.setOnClickListener(v -> selectItem(wrap(selected + 1), true));
        toggle.setOnClickListener(v -> dispatchAction(selected, true));
        details.setOnClickListener(v -> dispatchAction(selected, false));
        applyPalette();
        refreshSelection();
    }

    private int dp(float value) { return Math.round(value * density); }
    private float inDp(float pixels) { return pixels / Math.max(.1f, density); }
    private int wrap(int index) { return items.length == 0 ? -1 : Math.floorMod(index, items.length); }
    private boolean valid(int index) { return index >= 0 && index < items.length; }
    private Button actionButton(Context context) {
        Button b = new Button(context);
        b.setAllCaps(false);
        b.setTextSize(14);
        b.setGravity(Gravity.CENTER);
        b.setMinHeight(dp(48));
        b.setMinimumHeight(dp(48));
        b.setMinWidth(dp(48));
        b.setMinimumWidth(dp(48));
        b.setPadding(dp(6), dp(6), dp(6), dp(6));
        b.setMaxLines(2);
        b.setEllipsize(TextUtils.TruncateAt.END);
        b.setStateListAnimator(null);
        return b;
    }

    public void setListener(Listener listener) { this.listener = listener; }
    public void setPalette(YumiorTokens palette) {
        if (palette == null) return;
        this.palette = palette;
        applyPalette();
        refreshSelection();
        stage.invalidate();
    }
    public void setItems(List<Item> newItems, int startSelected) {
        stage.cancelGesture();
        listGeneration++;
        items = newItems == null ? new Item[0] : newItems.toArray(new Item[0]);
        subtitles = new CharSequence[items.length]; toggleLabels = new CharSequence[items.length]; detailsLabels = new CharSequence[items.length];
        active = new boolean[items.length]; canToggle = new boolean[items.length]; icons = new Drawable[items.length];
        for (int i = 0; i < items.length; i++) {
            Item item = items[i];
            if (item == null) item = items[i] = new Item("", "", 0, false, false, false, null, null);
            active[i] = item.active; subtitles[i] = item.subtitle; canToggle[i] = item.canToggle;
            toggleLabels[i] = item.toggleLabel; detailsLabels[i] = item.detailsLabel;
            if (item.iconResId != 0) {
                try {
                    Drawable d = getContext().getDrawable(item.iconResId);
                    if (d != null) icons[i] = d.mutate();
                } catch (android.content.res.Resources.NotFoundException ignored) { }
            }
            tintIcon(i);
        }
        selected = items.length == 0 ? -1 : Math.max(0, Math.min(startSelected, items.length - 1));
        physics = items.length == 0 ? null : new YumiorOrbitPhysics(items.length, selected);
        if (physics != null) physics.setReducedMotion(preferenceReduced || systemReduced);
        stage.setGeometry();
        stage.resizeOrder(items.length);
        refreshSelection();
        stage.wake();
    }
    public void setItemActive(int index, boolean on) {
        if (!valid(index) || active[index] == on) return;
        active[index] = on;
        tintIcon(index);
        if (index == selected) refreshSelection();
        stage.invalidate();
    }
    public void setItemSubtitle(int index, CharSequence text) {
        if (!valid(index)) return;
        subtitles[index] = text;
        if (index == selected) refreshSelection();
    }
    public void setItemCanToggle(int index, boolean value) {
        if (!valid(index) || canToggle[index] == value) return;
        if (stage.gesture.isActive() && stage.gesture.item() == index) stage.cancelGesture();
        canToggle[index] = value;
        if (index == selected) refreshSelection();
    }
    public void setItemLabels(int index, CharSequence toggleLabel, CharSequence detailsLabel) {
        if (!valid(index)) return;
        toggleLabels[index] = toggleLabel;
        detailsLabels[index] = detailsLabel;
        if (index == selected) refreshSelection();
    }
    public int getSelectedIndex() { return selected; }
    public void selectItem(int index, boolean animate) {
        if (!hostActive || !valid(index)) return;
        stage.cancelGesture();
        physics.select(index, animate);
        acceptSelection(index);
        stage.wake();
    }
    /** The fragment may pause while its RecyclerView remains attached. */
    public void setHostActive(boolean active) {
        if (hostActive == active) return;
        hostActive = active;
        stage.cancelGesture();
        if (!active && physics != null) physics.stop();
        stage.wake();
    }
    public void setReducedMotion(boolean reduce) {
        preferenceReduced = reduce;
        applyMotionPolicy();
    }
    private void refreshSystemMotion() {
        try {
            systemReduced = Build.VERSION.SDK_INT >= 26 ? !ValueAnimator.areAnimatorsEnabled() :
                    Settings.Global.getFloat(getContext().getContentResolver(), Settings.Global.ANIMATOR_DURATION_SCALE, 1f) == 0f;
        } catch (RuntimeException ignored) { systemReduced = false; }
        applyMotionPolicy();
    }
    private void applyMotionPolicy() {
        if (physics == null) return;
        boolean reduce = preferenceReduced || systemReduced;
        if (physics.isReducedMotion() != reduce) {
            // Retire a half-completed gesture when the policy changes. No preference was committed yet.
            stage.cancelGesture();
            physics.setReducedMotion(reduce);
            stage.wake();
        }
    }
    @Override protected void onAttachedToWindow() {
        super.onAttachedToWindow();
        if (!observerRegistered) {
            try {
                getContext().getContentResolver().registerContentObserver(
                        Settings.Global.getUriFor(Settings.Global.ANIMATOR_DURATION_SCALE), false, motionObserver);
                observerRegistered = true;
            } catch (RuntimeException ignored) { }
        }
        refreshSystemMotion();
        stage.wake();
    }
    @Override protected void onDetachedFromWindow() {
        stage.cancelGesture();
        if (physics != null) physics.stop();
        if (observerRegistered) {
            try { getContext().getContentResolver().unregisterContentObserver(motionObserver); }
            catch (RuntimeException ignored) { }
            observerRegistered = false;
        }
        super.onDetachedFromWindow();
    }
    @Override public void onWindowFocusChanged(boolean hasWindowFocus) {
        super.onWindowFocusChanged(hasWindowFocus);
        if (stage != null) {
            if (!hasWindowFocus) {
                stage.cancelGesture();
                if (physics != null) physics.stop();
            }
            else refreshSystemMotion();
            stage.wake();
        }
    }
    private void tintIcon(int index) {
        if (valid(index) && icons[index] != null) icons[index].setTint(active[index] ? palette.onAccent : palette.ink);
    }
    private void applyPalette() {
        setBackgroundColor(palette.surface);
        title.setTextColor(palette.ink);
        subtitle.setTextColor(palette.secondaryInk);
        count.setTextColor(palette.secondaryInk);
        state.setTextColor(palette.secondaryInk);
        applyButton(previous, false); applyButton(next, false);
        applyButton(toggle, true); applyButton(details, false);
        for (int i = 0; i < icons.length; i++) tintIcon(i);
    }
    private void applyButton(Button b, boolean primary) {
        GradientDrawable bg = new GradientDrawable();
        bg.setColor(primary ? palette.accent : palette.rowSurface);
        bg.setCornerRadius(dp(22));
        if (!primary) bg.setStroke(dp(1), palette.controlOutline);
        GradientDrawable mask = new GradientDrawable();
        mask.setColor(0xffffffff);
        mask.setCornerRadius(dp(22));
        int ripple = palette.dark ? 0x24ffffff : 0x20000000;
        b.setBackground(new android.graphics.drawable.RippleDrawable(
                android.content.res.ColorStateList.valueOf(ripple), bg, mask));
        b.setTextColor(primary ? palette.onAccent : palette.ink);
    }
    private void refreshSelection() {
        boolean have = valid(selected);
        Item item = have ? items[selected] : null;
        title.setText(have ? item.title : "");
        subtitle.setText(have ? subtitles[selected] : "");
        // State and action are distinct. Use the existing translated On/Off labels.
        state.setText(have && canToggle[selected] ? YumiLocale.getString(active[selected] ? R.string.YumiOn : R.string.YumiOff) : "");
        state.setTextColor(have && active[selected] ? palette.accent : palette.secondaryInk);
        count.setText(have ? (selected + 1) + " / " + items.length : "");
        if (items.length > 1 && have) {
            CharSequence select = YumiLocale.getString(R.string.Select);
            previous.setContentDescription(TextUtils.concat(select, " ", items[wrap(selected - 1)].title));
            next.setContentDescription(TextUtils.concat(select, " ", items[wrap(selected + 1)].title));
        } else {
            previous.setContentDescription(YumiLocale.getString(R.string.Back));
            next.setContentDescription(YumiLocale.getString(R.string.Next));
        }
        previous.setEnabled(items.length > 1); next.setEnabled(items.length > 1);
        previous.setAlpha(items.length > 1 ? 1f : .45f); next.setAlpha(items.length > 1 ? 1f : .45f);
        // Actual localized action names; owners can override with Apply, Restore, Preview, etc.
        toggle.setText(have ? (toggleLabels[selected] != null ? toggleLabels[selected] : YumiLocale.getString(active[selected] ? R.string.Disable : R.string.Enable)) : "");
        details.setText(have ? (detailsLabels[selected] != null ? detailsLabels[selected] : YumiLocale.getString(R.string.Open)) : "");
        toggle.setEnabled(have && canToggle[selected]); details.setEnabled(have && item.canDetails);
        toggle.setVisibility(have && canToggle[selected] ? VISIBLE : INVISIBLE);
        details.setVisibility(have && item.canDetails ? VISIBLE : INVISIBLE);
    }
    private void acceptSelection(int index) {
        if (!valid(index)) return;
        boolean changed = selected != index;
        selected = index;
        refreshSelection();
        if (changed && listener != null) listener.onSelected(index);
    }
    private void dispatchAction(int index, boolean isToggle) {
        if (!hostActive || !valid(index)) return;
        final Listener owner = listener;
        final long generation = listGeneration;
        final Item item = items[index];
        if (isToggle ? !canToggle[index] : !item.canDetails) return;
        stage.cancelGesture();
        if (physics != null) physics.setSelected(index);
        acceptSelection(index);
        if (!hostActive || generation != listGeneration || owner == null || owner != listener
                || (isToggle ? !canToggle[index] : !item.canDetails)) return;
        performHapticFeedback(HapticFeedbackConstants.VIRTUAL_KEY);
        if (isToggle) owner.onToggle(index); else owner.onDetails(index);
    }

    private final class Stage extends View {
        private static final float TOP_MARGIN_DP = 52f, VERTICAL_RESERVE_DP = 112f;
        private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Path bodyPath = new Path(), outlinePath = new Path();
        private final RectF orbitRect = new RectF();
        private final Rect visibleRect = new Rect();
        private final float[] points = new float[YumiorOrbitPhysics.CONTOUR_POINTS * 2];
        private float[] batchPoints; // QA-only, one reusable frame buffer
        private boolean batchReady;
        private int batchOutlineIndex = -1;
        private final YumiorOrbitGesture gesture = new YumiorOrbitGesture();
        private int[] order = new int[0];
        private long lastFrame;
        private boolean armedLast, spinOwned, swallowing;

        Stage(Context context) {
            super(context);
            // Native previous/next, title and actions are the stable accessible controls.
            // Do not expose animated offscreen geometry as competing TalkBack focus nodes.
            setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
            setClickable(true);
        }
        void resizeOrder(int n) {
            order = new int[n];
            batchPoints = BuildConfig.YUMI_CORE_QA_EXPERIMENT && n >= 7
                    ? new float[(n+1)*YumiorOrbitPhysics.CONTOUR_POINTS*2] : null;
            batchReady = false;
            batchOutlineIndex = -1;
        }
        void setGeometry() {
            if (physics == null || getWidth() <= 0 || getHeight() <= 0) return;
            float bottom = Math.max(1, inDp(getHeight()) - TOP_MARGIN_DP);
            physics.resize(Math.max(1, inDp(getWidth())), Math.max(1, inDp(getHeight()) - VERTICAL_RESERVE_DP), bottom);
            lastFrame = 0;
        }
        void wake() { lastFrame = 0; invalidate(); }
        private boolean canAnimate() {
            return hostActive && physics != null && !physics.isReducedMotion() && isAttachedToWindow()
                    && isShown() && getWindowVisibility() == VISIBLE && hasWindowFocus() && getGlobalVisibleRect(visibleRect);
        }
        @Override protected void onSizeChanged(int w, int h, int oldw, int oldh) {
            super.onSizeChanged(w, h, oldw, oldh);
            cancelGesture(); setGeometry(); wake();
        }
        @Override protected void onAttachedToWindow() { super.onAttachedToWindow(); wake(); }
        @Override protected void onDetachedFromWindow() { cancelGesture(); lastFrame = 0; super.onDetachedFromWindow(); }
        @Override protected void onWindowVisibilityChanged(int visibility) {
            super.onWindowVisibilityChanged(visibility);
            if (gesture != null && visibility != VISIBLE) {
                cancelGesture();
                if (physics != null) physics.stop();
            }
            wake();
        }
        @Override protected void onVisibilityChanged(View changedView, int visibility) {
            super.onVisibilityChanged(changedView, visibility);
            if (gesture != null && visibility != VISIBLE) {
                cancelGesture();
                if (physics != null) physics.stop();
            }
            wake();
        }
        private void prepareFrameContourBatch() {
            batchReady = batchPoints != null && physics.batchContours(selected, batchPoints);
            batchOutlineIndex = batchReady ? selected : -1;
        }
        private void buildPath(int i, float extra, Path destination) {
            float[] contour = points;
            int offset = 0;
            if (batchReady && (extra == 0f || (extra == .09f && i == batchOutlineIndex))) {
                contour = batchPoints;
                offset = (extra == 0f ? i : physics.count()) * YumiorOrbitPhysics.CONTOUR_POINTS * 2;
            } else {
                physics.contour(i, extra, points);
            }
            destination.rewind();
            destination.moveTo(contour[offset], contour[offset+1]);
            for (int k = 1; k < YumiorOrbitPhysics.CONTOUR_POINTS; k++) destination.lineTo(contour[offset+k*2], contour[offset+k*2+1]);
            destination.close();
        }
        @Override protected void onDraw(Canvas canvas) {
            super.onDraw(canvas);
            if (physics == null || items.length == 0) return;
            long now = SystemClock.uptimeMillis();
            boolean animate = canAnimate();
            if (animate && lastFrame != 0L && now > lastFrame) physics.step((now-lastFrame) * .001f);
            lastFrame = animate ? now : 0;
            int saved = canvas.save();
            canvas.clipRect(0, 0, getWidth(), getHeight());
            canvas.scale(density, density);
            canvas.translate(0f, TOP_MARGIN_DP);
            float cx = physics.centerX(), cy = physics.centerY(), rx = physics.radiusX(), ry = physics.radiusY();
            orbitRect.set(cx-rx, cy-ry, cx+rx, cy+ry);
            paint.setStyle(Paint.Style.STROKE); paint.setStrokeWidth(1.2f); paint.setColor(palette.divider);
            int orbitSave = canvas.save(); canvas.rotate((float) Math.toDegrees(-.04), cx, cy);
            canvas.drawOval(orbitRect, paint); canvas.restoreToCount(orbitSave);
            for (int i = 0; i < items.length; i++) {
                int at = i;
                while (at > 0 && physics.drawOrder(order[at-1]) > physics.drawOrder(i)) {
                    order[at] = order[at-1]; at--;
                }
                order[at] = i;
            }
            prepareFrameContourBatch();
            try {
                for (int i : order) drawBody(canvas, i);
            } finally {
                batchReady = false; // never reuse a previous frame after any early return
                canvas.restoreToCount(saved);
            }
            if (animate) postInvalidateOnAnimation();
        }
        private void drawBody(Canvas canvas, int index) {
            YumiorOrbitPhysics.Pose pose = physics.pose(index);
            float radius = pose.size * pose.zoom * .5f;
            if (radius <= 0f || !Float.isFinite(radius)) return;
            int saved = canvas.save();
            canvas.translate(pose.x, pose.y);
            canvas.scale(radius, radius);
            boolean on = active[index], chosen = index == selected;
            buildPath(index, 0f, bodyPath);
            if (chosen) {
                buildPath(index, .09f, outlinePath);
                paint.setStyle(Paint.Style.STROKE); paint.setStrokeWidth(1.5f/radius); paint.setColor(palette.accent);
                canvas.drawPath(outlinePath, paint);
            }
            paint.setStyle(Paint.Style.FILL); paint.setColor(on ? palette.accent : palette.rowSurface);
            canvas.drawPath(bodyPath, paint);
            paint.setStyle(Paint.Style.STROKE); paint.setStrokeWidth((chosen ? 1.8f : 1.1f)/radius);
            paint.setColor(chosen ? palette.accent : palette.controlOutline);
            canvas.drawPath(bodyPath, paint);
            canvas.restoreToCount(saved);

            Drawable icon = icons[index];
            int iconSize = Math.round(Math.max(18f, Math.min(36f, radius * .95f)));
            if (icon != null) {
                int left = Math.round(pose.x - iconSize*.5f), top = Math.round(pose.y - iconSize*.5f);
                icon.setBounds(left, top, left + iconSize, top + iconSize);
                icon.draw(canvas);
            } else {
                paint.setStyle(Paint.Style.STROKE); paint.setStrokeWidth(2); paint.setColor(on ? palette.onAccent : palette.ink);
                canvas.drawCircle(pose.x, pose.y, iconSize*.28f, paint);
            }
            // Check-mark is a non-color cue for an actually enabled setting (not decoration).
            if (on) {
                float x = pose.x + radius*.53f, y = pose.y + radius*.53f;
                paint.setStyle(Paint.Style.FILL); paint.setColor(palette.onAccent); canvas.drawCircle(x, y, 6f, paint);
                paint.setColor(palette.accent); paint.setStrokeWidth(1.4f); paint.setStrokeCap(Paint.Cap.ROUND);
                canvas.drawLine(x-2.8f, y, x-.7f, y+2.1f, paint);
                canvas.drawLine(x-.7f, y+2.1f, x+3.2f, y-2.4f, paint);
                paint.setStrokeCap(Paint.Cap.BUTT);
            }
        }
        private void interceptParent(boolean disallow) {
            ViewParent p = getParent(); if (p != null) p.requestDisallowInterceptTouchEvent(disallow);
        }
        void cancelGesture() {
            if (gesture == null) return;
            if (gesture.isActive() && physics != null) {
                if (spinOwned) physics.endSpin(0f, true);
                else if (gesture.item() >= 0) physics.release(0f, 0f, true);
            }
            gesture.cancel(); armedLast = spinOwned = swallowing = false;
            interceptParent(false); invalidate();
        }
        private void applyDrag() {
            if (gesture.axis() == YumiorOrbitGesture.Axis.HORIZONTAL) {
                if (!spinOwned) {
                    if (gesture.item() >= 0) physics.release(0f, 0f, true);
                    physics.beginSpin(); spinOwned = true;
                    interceptParent(true);
                }
                physics.spinBy(gesture.dx());
            } else if (gesture.axis() == YumiorOrbitGesture.Axis.VERTICAL) {
                physics.drag(gesture.dx(), gesture.dy());
                Item item = items[gesture.item()];
                boolean armed = gesture.armed() && (gesture.dy() > 0f ? canToggle[gesture.item()] : item.canDetails);
                if (armed && !armedLast) performHapticFeedback(HapticFeedbackConstants.VIRTUAL_KEY);
                armedLast = armed;
                interceptParent(true);
            }
        }
        private float touchX(MotionEvent event, int pointerIndex) { return inDp(event.getX(pointerIndex)); }
        private float touchY(MotionEvent event, int pointerIndex) { return inDp(event.getY(pointerIndex)) - TOP_MARGIN_DP; }
        @Override public boolean onTouchEvent(MotionEvent event) {
            if (!hostActive || physics == null || items.length == 0 || !isEnabled()) return false;
            switch (event.getActionMasked()) {
                case MotionEvent.ACTION_DOWN: {
                    cancelGesture();
                    int id = event.getPointerId(0);
                    float x = touchX(event, 0), y = touchY(event, 0);
                    int hit = physics.hit(x, y);
                    if (!gesture.begin(id, hit, x, y, event.getEventTime())) return false;
                    physics.begin(hit); // even blank-track DOWN stops an earlier horizontal fling
                    if (hit >= 0) interceptParent(true);
                    // Empty track may start horizontal spin but lets RecyclerView intercept vertical scroll.
                    invalidate(); return true;
                }
                case MotionEvent.ACTION_POINTER_DOWN:
                case MotionEvent.ACTION_POINTER_UP:
                    cancelGesture(); swallowing = true; return true;
                case MotionEvent.ACTION_CANCEL:
                    cancelGesture(); return true;
                case MotionEvent.ACTION_MOVE: {
                    if (swallowing || !gesture.isActive()) return true;
                    int pointerIndex = event.findPointerIndex(gesture.pointerId());
                    if (pointerIndex < 0) { cancelGesture(); swallowing = true; return true; }
                    if (!gesture.move(gesture.pointerId(), touchX(event, pointerIndex), touchY(event, pointerIndex), event.getEventTime())) {
                        cancelGesture(); return true;
                    }
                    applyDrag(); invalidate(); return true;
                }
                case MotionEvent.ACTION_UP: {
                    if (swallowing || !gesture.isActive()) { cancelGesture(); return true; }
                    int id = gesture.pointerId(), pointerIndex = event.findPointerIndex(id);
                    if (pointerIndex < 0) { cancelGesture(); return true; }
                    final int index = gesture.item();
                    if (!gesture.move(id, touchX(event, pointerIndex), touchY(event, pointerIndex), event.getEventTime())) {
                        cancelGesture(); return true;
                    }
                    final YumiorOrbitGesture.Result result = gesture.finish(id, touchX(event, pointerIndex), touchY(event, pointerIndex), event.getEventTime());
                    applyDrag(); // includes last coordinates, even if ACTION_UP crossed the threshold
                    if (spinOwned) {
                        physics.endSpin(gesture.vx(), result != YumiorOrbitGesture.Result.ROTATE);
                        final int nearest = physics.selected();
                        spinOwned = armedLast = false; interceptParent(false);
                        if (result == YumiorOrbitGesture.Result.ROTATE) acceptSelection(nearest);
                    } else {
                        final boolean vertical = gesture.axis() == YumiorOrbitGesture.Axis.VERTICAL;
                        if (index >= 0) physics.release(gesture.vx(), gesture.vy(), !vertical);
                        armedLast = false; interceptParent(false);
                        if (result == YumiorOrbitGesture.Result.SELECT) {
                            physics.setSelected(index); acceptSelection(index); performClick();
                        } else if (result == YumiorOrbitGesture.Result.TOGGLE || result == YumiorOrbitGesture.Result.DETAILS) {
                            dispatchAction(index, result == YumiorOrbitGesture.Result.TOGGLE);
                        }
                    }
                    invalidate(); return true;
                }
                default: return true;
            }
        }
        @Override public boolean performClick() { super.performClick(); return true; }
    }
}
