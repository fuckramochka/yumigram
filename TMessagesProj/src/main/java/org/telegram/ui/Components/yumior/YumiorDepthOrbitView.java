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
import android.widget.FrameLayout;
import android.widget.ImageButton;
import android.widget.ImageView;
import android.text.Layout;
import android.text.StaticLayout;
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
        public final boolean active, canToggle, canDetails, routeOnly;

        public Item(CharSequence title, CharSequence subtitle, int iconResId, boolean active) {
            this(title, subtitle, iconResId, active, true, true, null, null);
        }

        public Item(CharSequence title, CharSequence subtitle, int iconResId,
                    boolean active, boolean canToggle, boolean canDetails,
                    CharSequence toggleLabel, CharSequence detailsLabel) {
            this(title, subtitle, iconResId, active, canToggle, canDetails, toggleLabel, detailsLabel, false);
        }

        /** routeOnly distinguishes a command or navigation action from an actual switch. */
        public Item(CharSequence title, CharSequence subtitle, int iconResId,
                    boolean active, boolean canToggle, boolean canDetails,
                    CharSequence toggleLabel, CharSequence detailsLabel, boolean routeOnly) {
            this.title = title; this.subtitle = subtitle; this.iconResId = iconResId;
            this.active = active; this.canToggle = canToggle; this.canDetails = canDetails;
            this.toggleLabel = toggleLabel; this.detailsLabel = detailsLabel;
            this.routeOnly = routeOnly;
        }
    }

    public interface Listener {
        void onSelected(int index);
        void onToggle(int index);
        void onDetails(int index);
    }

    private final float density;
    private final TextView title, subtitle, state, count, layerTitle;
    private final Button previous, next, toggle, details;
    private final ImageButton back;
    private final FrameLayout header, statusRow;
    private final LinearLayout actions, status;
    private final FrameLayout.LayoutParams titleParams, previousParams, nextParams, statusParams;
    private final Stage stage;
    private int measuredTitleWidth = -1;
    private float measuredTitleSize = -1f;
    private long measuredTitleGeneration = -1L;
    private boolean compactActions;
    private Item[] items = new Item[0];
    private CharSequence[] subtitles = new CharSequence[0], toggleLabels = new CharSequence[0], detailsLabels = new CharSequence[0];
    private boolean[] active = new boolean[0], canToggle = new boolean[0];
    private Drawable[] icons = new Drawable[0];
    private Listener listener;
    private YumiorTokens palette;
    private YumiorOrbitPhysics physics;
    private boolean preferenceReduced, systemReduced, hostActive = true;
    private int selected = -1, layerDepth;
    private Runnable backAction;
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
        // Dashboard owns the page inset. Do not spend another 32dp on it.
        setPadding(dp(4), dp(6), dp(4), dp(8));
        palette = YumiorTokens.resolve(null);

        header = new FrameLayout(context);
        header.setMinimumHeight(dp(48));
        previous = actionButton(context);
        previous.setText("‹");
        previous.setTextSize(23);
        previous.setContentDescription(YumiLocale.getString(R.string.Select));
        previousParams = new FrameLayout.LayoutParams(dp(48), dp(48), Gravity.START | Gravity.CENTER_VERTICAL);
        header.addView(previous, previousParams);
        title = new TextView(context);
        title.setTextSize(23);
        title.setTypeface(Typeface.DEFAULT, Typeface.BOLD);
        title.setGravity(Gravity.CENTER);
        title.setMinLines(1);
        title.setMaxLines(3);
        title.setEllipsize(TextUtils.TruncateAt.END);
        title.setAccessibilityLiveRegion(View.ACCESSIBILITY_LIVE_REGION_POLITE);
        if (Build.VERSION.SDK_INT >= 28) title.setAccessibilityHeading(true);
        titleParams = new FrameLayout.LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT, Gravity.CENTER);
        titleParams.setMargins(dp(56), 0, dp(56), 0);
        header.addView(title, titleParams);
        next = actionButton(context);
        next.setText("›");
        next.setTextSize(23);
        next.setContentDescription(YumiLocale.getString(R.string.Next));
        nextParams = new FrameLayout.LayoutParams(dp(48), dp(48), Gravity.END | Gravity.CENTER_VERTICAL);
        header.addView(next, nextParams);
        addView(header, new LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT));

        // One compact metadata area: hierarchy context, genuine state and
        // actual summary. Empty summaries no longer reserve three blank lines.
        LinearLayout meta = new LinearLayout(context);
        meta.setOrientation(VERTICAL);
        meta.setGravity(Gravity.CENTER);
        layerTitle = new TextView(context);
        layerTitle.setTextSize(13);
        layerTitle.setTypeface(Typeface.DEFAULT, Typeface.BOLD);
        layerTitle.setGravity(Gravity.CENTER);
        layerTitle.setMaxLines(2);
        layerTitle.setEllipsize(TextUtils.TruncateAt.END);
        layerTitle.setVisibility(GONE);
        meta.addView(layerTitle, new LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT));

        subtitle = new TextView(context);
        subtitle.setGravity(Gravity.CENTER);
        subtitle.setTextSize(14);
        subtitle.setMaxLines(2);
        subtitle.setEllipsize(TextUtils.TruncateAt.END);
        meta.addView(subtitle, new LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT));

        status = new LinearLayout(context);
        status.setGravity(Gravity.CENTER);
        state = new TextView(context);
        state.setTextSize(14);
        state.setGravity(Gravity.CENTER);
        state.setMaxLines(2);
        status.addView(state, new LayoutParams(LayoutParams.WRAP_CONTENT, LayoutParams.WRAP_CONTENT));
        count = new TextView(context);
        count.setTextSize(13);
        count.setGravity(Gravity.CENTER);
        count.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
        status.addView(count, new LayoutParams(LayoutParams.WRAP_CONTENT, LayoutParams.WRAP_CONTENT));
        meta.addView(status, new LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT));

        // Use the actual Telegram back icon, visually distinct from the
        // previous-item chevron. Keep a dedicated 48dp accessible target.
        statusRow = new FrameLayout(context);
        statusRow.setMinimumHeight(dp(48));
        statusParams = new FrameLayout.LayoutParams(
                LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT, Gravity.CENTER);
        statusRow.addView(meta, statusParams);
        back = new ImageButton(context);
        back.setImageResource(R.drawable.msg_arrow_back);
        back.setScaleType(ImageView.ScaleType.CENTER_INSIDE);
        back.setPadding(dp(12), dp(12), dp(12), dp(12));
        back.setMinimumWidth(dp(48));
        back.setMinimumHeight(dp(48));
        back.setStateListAnimator(null);
        back.setContentDescription(YumiLocale.getString(R.string.Back));
        statusRow.addView(back, new FrameLayout.LayoutParams(dp(48), dp(48), Gravity.START | Gravity.CENTER_VERTICAL));
        addView(statusRow, new LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT));
        back.setVisibility(GONE);
        stage = new Stage(context);
        addView(stage, new LayoutParams(LayoutParams.MATCH_PARENT, dp(342)));

        actions = new LinearLayout(context);
        actions.setMinimumHeight(dp(48));
        toggle = actionButton(context);
        details = actionButton(context);
        actions.addView(toggle, new LayoutParams(0, LayoutParams.WRAP_CONTENT, 1f));
        actions.addView(details, new LayoutParams(0, LayoutParams.WRAP_CONTENT, 1f));
        addView(actions, new LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT));
        back.setOnClickListener(v -> {
            final Runnable owner = backAction;
            if (hostActive && owner != null) {
                stage.cancelGesture();
                owner.run();
            }
        });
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

    @Override protected void onMeasure(int widthMeasureSpec, int heightMeasureSpec) {
        if (MeasureSpec.getMode(widthMeasureSpec) != MeasureSpec.UNSPECIFIED) {
            int inner = Math.max(1, MeasureSpec.getSize(widthMeasureSpec) - getPaddingLeft() - getPaddingRight());
            float widthDp = inDp(inner);
            float fontScale = getResources().getConfiguration().fontScale;
            boolean stacked = widthDp < 220f || (fontScale >= 1.45f && widthDp < 340f);
            // In a split pane or with large fonts the heading gets the full
            // width above previous/next, rather than a clipped 48dp label.
            titleParams.gravity = stacked ? Gravity.TOP | Gravity.CENTER_HORIZONTAL : Gravity.CENTER;
            titleParams.setMargins(stacked ? 0 : dp(56), 0, stacked ? 0 : dp(56), stacked ? dp(48) : 0);
            previousParams.gravity = Gravity.START | (stacked ? Gravity.BOTTOM : Gravity.CENTER_VERTICAL);
            nextParams.gravity = Gravity.END | (stacked ? Gravity.BOTTOM : Gravity.CENTER_VERTICAL);
            int titleWidth = Math.max(1, inner - titleParams.leftMargin - titleParams.rightMargin);
            if (measuredTitleWidth != titleWidth || measuredTitleGeneration != listGeneration || measuredTitleSize != title.getTextSize()) {
                measuredTitleWidth = titleWidth;
                measuredTitleGeneration = listGeneration;
                measuredTitleSize = title.getTextSize();
                int lines = 1;
                for (Item item : items) {
                    CharSequence value = item.title == null ? "" : item.title;
                    if (value.length() == 0) continue;
                    StaticLayout layout = StaticLayout.Builder.obtain(value, 0, value.length(), title.getPaint(), titleWidth)
                            .setAlignment(Layout.Alignment.ALIGN_CENTER).setMaxLines(3).build();
                    lines = Math.max(lines, Math.min(3, layout.getLineCount()));
                }
                // Reserve the longest title of the current layer once so wheel
                // selection never changes the Stage's vertical origin.
                title.setMinLines(lines);
            }
            int leading = backAction == null ? 0 : dp(52);
            int trailing = backAction != null && widthDp >= 240f && fontScale < 1.45f ? dp(52) : 0;
            boolean rtl = getLayoutDirection() == View.LAYOUT_DIRECTION_RTL;
            statusParams.setMargins(rtl ? trailing : leading, 0, rtl ? leading : trailing, 0);
            int stageHeight = dp(Math.min(342f, Math.max(296f, widthDp + 32f)));
            stage.getLayoutParams().height = stageHeight;
            compactActions = widthDp < 220f || (fontScale >= 1.3f && widthDp < 320f);
            updateActionLayout();
        }
        super.onMeasure(widthMeasureSpec, heightMeasureSpec);
    }

    private void updateActionLayout() {
        boolean first = toggle.getVisibility() == VISIBLE, second = details.getVisibility() == VISIBLE;
        int orientation = compactActions ? VERTICAL : HORIZONTAL;
        if (actions.getOrientation() != orientation) actions.setOrientation(orientation);
        LayoutParams a = (LayoutParams) toggle.getLayoutParams();
        LayoutParams b = (LayoutParams) details.getLayoutParams();
        a.width = b.width = compactActions ? LayoutParams.MATCH_PARENT : 0;
        a.weight = b.weight = compactActions ? 0f : 1f;
        boolean pair = first && second;
        a.setMargins(0, 0, !compactActions && pair ? dp(4) : 0, 0);
        b.setMargins(!compactActions && pair ? dp(4) : 0, compactActions && pair ? dp(4) : 0, 0, 0);
    }

    public void setLayerTitle(CharSequence value) {
        CharSequence label = value == null ? "" : value;
        layerTitle.setText(label);
        layerTitle.setVisibility(TextUtils.isEmpty(label) ? GONE : VISIBLE);
    }

    public void setListener(Listener listener) { this.listener = listener; }
    public void setPalette(YumiorTokens palette) {
        if (palette == null) return;
        this.palette = palette;
        applyPalette();
        refreshSelection();
        stage.invalidate();
    }
    /** Legacy replacement, without an implied navigation transition. */
    public void setItems(List<Item> newItems, int startSelected) {
        replaceItems(newItems, startSelected, 0, null, false);
        setLayerTitle(null);
    }

    /** A layer is committed synchronously; its previous geometry remains visible during the spring. */
    public void setLayer(List<Item> newItems, int startSelected, int depth, Runnable onBack) {
        replaceItems(newItems, startSelected, Math.max(0, depth), onBack, true);
    }

    public void setBackAction(Runnable onBack) {
        backAction = onBack;
        back.setVisibility(onBack == null ? GONE : VISIBLE);
        back.setEnabled(hostActive && onBack != null);
    }

    public void setBackDescription(CharSequence label) {
        back.setContentDescription(label == null ? YumiLocale.getString(R.string.Back) : label);
    }

    /**
     * These are presentation hooks, not update operations. Owners must deliver the
     * real request outcome and retire stale callbacks before using them.
     */
    public void setUpdateChecking(boolean checking) {
        if (checking == stage.motion.isChecking()) return;
        if (checking) {
            stage.cancelGesture();
            stage.motion.beginUpdate();
        } else {
            stage.motion.cancelUpdate();
            if (!stage.canAnimate()) stage.stopMotion();
        }
        refreshSelection();
        stage.wake();
    }

    public void finishUpdateCheck(boolean updateAvailable) {
        if (!stage.motion.isChecking()) return;
        stage.motion.finishUpdate(updateAvailable && stage.canAnimate());
        if (!stage.canAnimate()) stage.stopMotion();
        refreshSelection();
        stage.wake();
    }

    private boolean sameLayer(Item[] incoming, int depth) {
        if (depth != layerDepth || incoming.length != items.length) return false;
        for (int i = 0; i < incoming.length; i++) {
            Item a = incoming[i], b = items[i];
            if (a.iconResId != b.iconResId || a.routeOnly != b.routeOnly
                    || !TextUtils.equals(a.title, b.title)) return false;
        }
        return true;
    }

    private void replaceItems(List<Item> newItems, int startSelected, int depth, Runnable onBack, boolean layerAware) {
        Item[] incoming = newItems == null ? new Item[0] : newItems.toArray(new Item[0]);
        for (int i = 0; i < incoming.length; i++) {
            if (incoming[i] == null) incoming[i] = new Item("", "", 0, false, false, false, null, null);
        }
        boolean preserve = layerAware && sameLayer(incoming, depth);
        int nextSelected = incoming.length == 0 ? -1 : Math.max(0, Math.min(startSelected, incoming.length - 1));
        if (!preserve) {
            stage.cancelGesture();
            stage.prepareLayer(layerAware && depth >= layerDepth, layerAware && incoming.length != 0);
            listGeneration++;
        } else {
            for (int i = 0; i < incoming.length; i++) {
                if (stage.gesture.isActive() && stage.gesture.item() == i
                        && (canToggle[i] != incoming[i].canToggle || items[i].canDetails != incoming[i].canDetails)) {
                    stage.cancelGesture();
                    break;
                }
            }
        }
        layerDepth = depth;
        items = incoming;
        subtitles = new CharSequence[items.length]; toggleLabels = new CharSequence[items.length]; detailsLabels = new CharSequence[items.length];
        active = new boolean[items.length]; canToggle = new boolean[items.length];
        if (!preserve) icons = new Drawable[items.length];
        for (int i = 0; i < items.length; i++) {
            Item item = items[i];
            active[i] = item.active; subtitles[i] = item.subtitle; canToggle[i] = item.canToggle;
            toggleLabels[i] = item.toggleLabel; detailsLabels[i] = item.detailsLabel;
            if (!preserve && item.iconResId != 0) {
                try {
                    Drawable d = getContext().getDrawable(item.iconResId);
                    if (d != null) icons[i] = d.mutate();
                } catch (android.content.res.Resources.NotFoundException ignored) { }
            }
            tintIcon(i);
        }
        if (!preserve) {
            selected = nextSelected;
            physics = items.length == 0 ? null : new YumiorOrbitPhysics(items.length, selected);
            if (physics != null) physics.setReducedMotion(preferenceReduced || systemReduced);
            stage.setGeometry();
            stage.resizeOrder(items.length);
        } else if (nextSelected != selected && !stage.motion.isChecking()) {
            stage.cancelGesture();
            selected = nextSelected;
            if (physics != null) physics.select(selected, false);
        }
        setBackAction(onBack);
        refreshSelection();
        stage.syncLayerLabels();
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
        if (!hostActive || !valid(index) || stage.motion.isChecking()) return;
        stage.cancelGesture();
        stage.releaseUpdateSpin();
        physics.select(index, animate);
        acceptSelection(index);
        stage.wake();
    }
    /** The fragment may pause while its RecyclerView remains attached. */
    public void setHostActive(boolean active) {
        if (hostActive == active) return;
        hostActive = active;
        stage.cancelGesture();
        if (!active) {
            if (physics != null) physics.stop();
            stage.stopMotion();
        }
        refreshSelection();
        back.setEnabled(active && backAction != null);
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
            if (reduce) stage.stopMotion();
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
        stage.stopMotion();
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
                stage.stopMotion();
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
        layerTitle.setTextColor(palette.secondaryInk);
        applyButton(previous, false); applyButton(next, false);
        applyActionBackground(back, false);
        back.setColorFilter(palette.ink);
        applyButton(toggle, true); applyButton(details, false);
        for (int i = 0; i < icons.length; i++) tintIcon(i);
        stage.tintOutgoing();
    }
    private void applyButton(Button b, boolean primary) {
        applyActionBackground(b, primary);
        b.setTextColor(primary ? palette.onAccent : palette.ink);
    }
    private void applyActionBackground(View b, boolean primary) {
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
    }
    private void refreshSelection() {
        boolean have = valid(selected);
        Item item = have ? items[selected] : null;
        title.setText(have ? item.title : "");
        CharSequence summary = have ? subtitles[selected] : "";
        subtitle.setText(summary);
        subtitle.setVisibility(TextUtils.isEmpty(summary) ? GONE : VISIBLE);
        // State, route and action are distinct. Do not repeat state beside
        // an already meaningful summary (e.g. the active interface).
        boolean hasState = have && !item.routeOnly && canToggle[selected] && TextUtils.isEmpty(summary);
        state.setText(hasState ? YumiLocale.getString(active[selected] ? R.string.YumiOn : R.string.YumiOff) : "");
        state.setTextColor(have && active[selected] ? palette.accent : palette.secondaryInk);
        state.setVisibility(hasState ? VISIBLE : GONE);
        boolean hasCount = have && !hasState && TextUtils.isEmpty(summary);
        count.setText(hasCount ? (selected + 1) + " / " + items.length : "");
        count.setVisibility(hasCount ? VISIBLE : GONE);
        status.setVisibility(hasState || hasCount ? VISIBLE : GONE);
        if (items.length > 1 && have) {
            CharSequence select = YumiLocale.getString(R.string.Select);
            previous.setContentDescription(TextUtils.concat(select, " ", items[wrap(selected - 1)].title));
            next.setContentDescription(TextUtils.concat(select, " ", items[wrap(selected + 1)].title));
        } else {
            previous.setContentDescription(YumiLocale.getString(R.string.Select));
            next.setContentDescription(YumiLocale.getString(R.string.Next));
        }
        boolean canSelect = hostActive && items.length > 1 && !stage.motion.isChecking();
        previous.setEnabled(canSelect); next.setEnabled(canSelect);
        previous.setAlpha(canSelect ? 1f : .45f); next.setAlpha(canSelect ? 1f : .45f);
        // Actual localized action names; owners can override with Apply, Restore, Preview, etc.
        toggle.setText(have ? (toggleLabels[selected] != null ? toggleLabels[selected] : YumiLocale.getString(active[selected] ? R.string.Disable : R.string.Enable)) : "");
        details.setText(have ? (detailsLabels[selected] != null ? detailsLabels[selected] : YumiLocale.getString(R.string.Open)) : "");
        boolean canAct = hostActive && !stage.motion.isChecking();
        toggle.setEnabled(have && canAct && canToggle[selected]); details.setEnabled(have && canAct && item.canDetails);
        toggle.setVisibility(have && canToggle[selected] ? VISIBLE : GONE);
        details.setVisibility(have && item.canDetails ? VISIBLE : GONE);
        updateActionLayout();
    }
    private void acceptSelection(int index) {
        if (!valid(index)) return;
        boolean changed = selected != index;
        selected = index;
        refreshSelection();
        if (changed && listener != null) listener.onSelected(index);
    }
    private void dispatchAction(int index, boolean isToggle) {
        if (!hostActive || !valid(index) || stage.motion.isChecking()) return;
        final Listener owner = listener;
        final long generation = listGeneration;
        final Item item = items[index];
        if (isToggle ? !canToggle[index] : !item.canDetails) return;
        stage.cancelGesture();
        stage.releaseUpdateSpin();
        if (physics != null) physics.setSelected(index);
        acceptSelection(index);
        if (!hostActive || generation != listGeneration || owner == null || owner != listener
                || !valid(index) || stage.motion.isChecking()
                || (isToggle ? !canToggle[index] : !items[index].canDetails)) return;
        performHapticFeedback(HapticFeedbackConstants.VIRTUAL_KEY);
        if (isToggle) owner.onToggle(index); else owner.onDetails(index);
    }

    /** One retiring layer, not a bitmap or a retained view tree. */
    private static final class LayerSnapshot {
        final YumiorOrbitPhysics physics;
        final boolean[] active;
        final Drawable[] icons;
        final int selected;
        final int[] order;
        float alpha = 1f, scale = 1f, offsetY;

        LayerSnapshot(YumiorOrbitPhysics physics, boolean[] active, Drawable[] icons, int selected, int[] order) {
            this.physics = physics;
            this.active = active;
            this.icons = icons;
            this.selected = selected;
            this.order = order;
        }
    }

    private final class Stage extends View {
        private static final float TOP_MARGIN_DP = 52f, VERTICAL_RESERVE_DP = 112f;
        private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Path bodyPath = new Path(), outlinePath = new Path();
        private final RectF orbitRect = new RectF();
        private final Rect visibleRect = new Rect();
        private final float[] points = new float[YumiorOrbitPhysics.CONTOUR_POINTS * 2];
        // Frame-scoped QA contours. Separate reusable buffers for the two layers.
        private float[] incomingBatch, outgoingBatch, batchPoints;
        private YumiorOrbitPhysics batchSource;
        private int batchOutlineIndex = -1;
        private final YumiorOrbitPhysics.Envelope ringEnvelope = new YumiorOrbitPhysics.Envelope();
        private final YumiorOrbitGesture gesture = new YumiorOrbitGesture();
        private final YumiorOrbitMotion motion = new YumiorOrbitMotion();
        private LayerSnapshot outgoing;
        private boolean updateSpinOwned;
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
            incomingBatch = null;
            clearContourBatch();
        }

        void tintOutgoing() {
            if (outgoing == null) return;
            for (int i = 0; i < outgoing.icons.length; i++) {
                Drawable icon = outgoing.icons[i];
                if (icon != null) icon.setTint(outgoing.active[i] ? palette.onAccent : palette.ink);
            }
        }

        void releaseUpdateSpin() {
            if (updateSpinOwned && physics != null) physics.endSpin(0f, true);
            updateSpinOwned = false;
            motion.clearUpdateVisuals();
        }

        void stopMotion() {
            releaseUpdateSpin();
            if (outgoing != null) outgoing.physics.stop();
            outgoing = null;
            motion.stopVisuals();
            syncLayerLabels();
        }

        void syncLayerLabels() {
            // Native text stays present, laid out, and accessible throughout. A
            // small single-layer spring cue avoids a sudden replacement flash.
            float p = outgoing == null ? 1f : motion.layerProgress();
            float y = -motion.layerDirection() * dp(5f) * (1f - p);
            // Keep actual text contrast intact even during a layer change.
            if (title.getTranslationY() != y) title.setTranslationY(y);
            if (subtitle.getTranslationY() != y) subtitle.setTranslationY(y);
        }

        void prepareLayer(boolean forward, boolean animateLayer) {
            releaseUpdateSpin();
            motion.cancelUpdate();
            if (!animateLayer || !canAnimate() || physics == null || items.length == 0) {
                stopMotion();
                motion.reset();
                return;
            }
            float p = motion.layerProgress();
            // Reentrant Back/accessible actions may enter another layer before a
            // spring settles. Pick its dominant *currently visible* geometry and
            // carry over its current transform/opacity instead of flashing it.
            LayerSnapshot retiring;
            if (outgoing != null && outgoing.alpha * (1f - p) > p) {
                retiring = outgoing;
                retiring.alpha *= 1f - p;
                retiring.scale *= 1f - .24f * p;
                retiring.offsetY += motion.layerDirection() * 30f * p;
            } else {
                retiring = new LayerSnapshot(physics, active, icons, selected, order);
                if (outgoing != null) {
                    retiring.alpha = p;
                    retiring.scale = incomingScale(p);
                    retiring.offsetY = incomingOffsetY(p);
                }
            }
            outgoing = retiring;
            motion.reset();
            motion.beginLayer(forward);
        }

        void setGeometry() {
            if (physics == null || getWidth() <= 0 || getHeight() <= 0) return;
            float bottom = Math.max(1, inDp(getHeight()) - TOP_MARGIN_DP);
            physics.resize(Math.max(1, inDp(getWidth())), Math.max(1, inDp(getHeight()) - VERTICAL_RESERVE_DP),
                    -TOP_MARGIN_DP, bottom);
            lastFrame = 0;
        }
        void wake() { if (!canAnimate()) lastFrame = 0; invalidate(); }
        private boolean canAnimate() {
            return hostActive && physics != null && !physics.isReducedMotion() && isAttachedToWindow()
                    && isShown() && getWindowVisibility() == VISIBLE && hasWindowFocus() && getGlobalVisibleRect(visibleRect);
        }
        @Override protected void onSizeChanged(int w, int h, int oldw, int oldh) {
            super.onSizeChanged(w, h, oldw, oldh);
            cancelGesture(); stopMotion(); setGeometry(); wake();
        }
        @Override protected void onAttachedToWindow() { super.onAttachedToWindow(); wake(); }
        @Override protected void onDetachedFromWindow() { cancelGesture(); stopMotion(); lastFrame = 0; super.onDetachedFromWindow(); }
        @Override protected void onWindowVisibilityChanged(int visibility) {
            super.onWindowVisibilityChanged(visibility);
            if (gesture != null && visibility != VISIBLE) {
                cancelGesture();
                if (physics != null) physics.stop();
                stopMotion();
            }
            wake();
        }
        @Override protected void onVisibilityChanged(View changedView, int visibility) {
            super.onVisibilityChanged(changedView, visibility);
            if (gesture != null && visibility != VISIBLE) {
                cancelGesture();
                if (physics != null) physics.stop();
                stopMotion();
            }
            wake();
        }
        private void clearContourBatch() {
            batchSource = null;
            batchPoints = null;
            batchOutlineIndex = -1;
        }
        private void prepareContourBatch(YumiorOrbitPhysics source, int sourceSelected) {
            clearContourBatch();
            int n = source.count();
            if (!BuildConfig.YUMI_CORE_QA_EXPERIMENT || n < 7) return;
            int size = (n + 1) * YumiorOrbitPhysics.CONTOUR_POINTS * 2;
            boolean current = source == physics;
            float[] buffer = current ? incomingBatch : outgoingBatch;
            if (buffer == null || buffer.length != size) {
                buffer = new float[size];
                if (current) incomingBatch = buffer; else outgoingBatch = buffer;
            }
            if (source.batchContours(sourceSelected, buffer)) {
                batchSource = source;
                batchPoints = buffer;
                batchOutlineIndex = sourceSelected;
            }
        }
        private void buildPath(YumiorOrbitPhysics source, int i, float extra, Path destination) {
            float[] contour = points;
            int offset = 0;
            if (batchSource == source && batchPoints != null && (extra == 0f || (extra == .09f && i == batchOutlineIndex))) {
                contour = batchPoints;
                offset = (extra == 0f ? i : source.count()) * YumiorOrbitPhysics.CONTOUR_POINTS * 2;
            } else {
                source.contour(i, extra, points);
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
            if (animate && lastFrame != 0L && now > lastFrame) {
                float elapsed = (now - lastFrame) * .001f;
                motion.step(elapsed);
                if (outgoing != null) {
                    if (motion.isTransitioning()) outgoing.physics.step(elapsed);
                    else outgoing = null;
                    syncLayerLabels();
                }
                if (motion.hasUpdateMotion()) {
                    if (!updateSpinOwned) {
                        physics.beginSpin();
                        updateSpinOwned = true;
                    }
                    // Inject the integrated angular phase rather than stepping the
                    // physics N times per frame. Ordinary liquid springs keep real time.
                    physics.spinBy(-motion.spinAngle() * 138f);
                } else if (updateSpinOwned) releaseUpdateSpin();
                physics.step(elapsed);
            } else if (!animate && (outgoing != null || motion.hasUpdateMotion() || lastFrame != 0L)) {
                // A clipped RecyclerView child can become invisible without
                // an Android visibility callback. Retire motion before sleep.
                if (!physics.isReducedMotion() && lastFrame != 0L) {
                    cancelGesture();
                    physics.stop();
                }
                stopMotion();
            }
            lastFrame = animate ? now : 0;
            int saved = canvas.save();
            canvas.clipRect(0, 0, getWidth(), getHeight());
            canvas.scale(density, density);
            canvas.translate(0f, TOP_MARGIN_DP);
            if (outgoing != null) {
                float p = motion.layerProgress();
                int direction = motion.layerDirection();
                drawLayer(canvas, outgoing.physics, outgoing.active, outgoing.icons, outgoing.selected,
                        outgoing.order, outgoing.alpha * (1f - p),
                        outgoing.scale * (1f - .24f * p), outgoing.offsetY + direction * 30f * p, 0f);
                drawLayer(canvas, physics, active, icons, selected, order, p,
                        incomingScale(p), incomingOffsetY(p), motion.ringAmount());
            } else {
                drawLayer(canvas, physics, active, icons, selected, order, 1f, 1f, 0f, motion.ringAmount());
            }
            if (motion.burstAmount() > 0f) drawBurst(canvas, motion.burstAmount());
            canvas.restoreToCount(saved);
            if (animate) postInvalidateOnAnimation();
        }

        private static int withAlpha(int color, float opacity) {
            int alpha = Math.round((color >>> 24) * Math.max(0f, Math.min(1f, opacity)));
            return (color & 0xffffff) | alpha << 24;
        }

        private void drawLayer(Canvas canvas, YumiorOrbitPhysics source, boolean[] sourceActive,
                               Drawable[] sourceIcons, int sourceSelected, int[] sourceOrder,
                               float opacity, float scale, float offsetY, float ring) {
            if (opacity <= .001f) return;
            int saved = canvas.save();
            float cx = source.centerX(), cy = source.centerY(), rx = source.radiusX(), ry = source.radiusY();
            canvas.translate(0f, offsetY);
            canvas.scale(scale, scale, cx, cy);
            orbitRect.set(cx-rx, cy-ry, cx+rx, cy+ry);
            paint.setStyle(Paint.Style.STROKE); paint.setStrokeWidth(1.2f);
            paint.setColor(withAlpha(palette.divider, opacity));
            int orbitSave = canvas.save(); canvas.rotate((float) Math.toDegrees(-.04), cx, cy);
            canvas.drawOval(orbitRect, paint);
            if (ring > .005f) {
                // A clean continuous ring joins the tangentially stretching bodies.
                paint.setStrokeWidth(1.2f + 14f * ring);
                paint.setColor(withAlpha(palette.accent, opacity * ring * .48f));
                canvas.drawOval(orbitRect, paint);
            }
            canvas.restoreToCount(orbitSave);
            for (int i = 0; i < sourceOrder.length; i++) {
                int at = i;
                while (at > 0 && source.drawOrder(sourceOrder[at-1]) > source.drawOrder(i)) {
                    sourceOrder[at] = sourceOrder[at-1]; at--;
                }
                sourceOrder[at] = i;
            }
            prepareContourBatch(source, sourceSelected);
            try {
                for (int i : sourceOrder) drawBody(canvas, source, sourceActive, sourceIcons, sourceSelected, i, opacity, ring);
            } finally {
                clearContourBatch(); // No reuse across layers or frames.
                canvas.restoreToCount(saved);
            }
        }

        private void drawBurst(Canvas canvas, float remaining) {
            // This expansion is emitted exclusively for a real available update.
            float cx = physics.centerX(), cy = physics.centerY();
            float expansion = 1f + (1f - remaining) * .23f;
            float rx = physics.radiusX() * expansion, ry = physics.radiusY() * expansion;
            orbitRect.set(cx-rx, cy-ry, cx+rx, cy+ry);
            int saved = canvas.save();
            canvas.rotate((float) Math.toDegrees(-.04), cx, cy);
            paint.setStyle(Paint.Style.STROKE);
            paint.setStrokeWidth(1.5f + remaining * 3f);
            paint.setColor(withAlpha(palette.accent, remaining * .82f));
            canvas.drawOval(orbitRect, paint);
            canvas.restoreToCount(saved);
        }

        private void drawBody(Canvas canvas, YumiorOrbitPhysics source, boolean[] sourceActive,
                              Drawable[] sourceIcons, int sourceSelected, int index, float opacity, float ring) {
            YumiorOrbitPhysics.Pose pose = source.pose(index);
            float radius = pose.size * pose.zoom * .5f;
            if (radius <= 0f || !Float.isFinite(radius)) return;
            float tangent = 0f, along = 1f, across = 1f;
            if (ring > .005f) {
                // Fit the actual stretched membrane and its selected outline
                // at the true center, not a clipped enlarged idle circle.
                tangent = (float)(Math.atan2(source.radiusY() * Math.cos(pose.angle),
                        -source.radiusX() * Math.sin(pose.angle)) - .04);
                along = 1f + 1.30f * ring;
                across = 1f - .42f * ring;
                source.contour(index, .10f, points);
                ringEnvelope.setTransformed(points, tangent, along, across);
                radius = ringEnvelope.radiusAtCenter(radius, pose.x, pose.y,
                        0f, source.viewTop(), source.viewWidth(), source.viewBottom());
            }
            int saved = canvas.save();
            canvas.translate(pose.x, pose.y);
            canvas.scale(radius, radius);
            if (ring > .005f) {
                float degrees = (float)Math.toDegrees(tangent);
                canvas.rotate(degrees);
                canvas.scale(along, across);
                canvas.rotate(-degrees);
            }
            boolean on = sourceActive[index], chosen = index == sourceSelected;
            buildPath(source, index, 0f, bodyPath);
            if (chosen) {
                buildPath(source, index, .09f, outlinePath);
                paint.setStyle(Paint.Style.STROKE); paint.setStrokeWidth(1.5f/radius);
                paint.setColor(withAlpha(palette.accent, opacity));
                canvas.drawPath(outlinePath, paint);
            }
            paint.setStyle(Paint.Style.FILL); paint.setColor(withAlpha(on ? palette.accent : palette.rowSurface, opacity));
            canvas.drawPath(bodyPath, paint);
            paint.setStyle(Paint.Style.STROKE); paint.setStrokeWidth((chosen ? 1.8f : 1.1f)/radius);
            paint.setColor(withAlpha(chosen ? palette.accent : palette.controlOutline, opacity));
            canvas.drawPath(bodyPath, paint);
            canvas.restoreToCount(saved);

            Drawable icon = sourceIcons[index];
            float detailAlpha = opacity * (1f - .50f * ring);
            int iconSize = Math.round(Math.max(18f, Math.min(36f, radius * .95f)));
            if (icon != null) {
                int left = Math.round(pose.x - iconSize*.5f), top = Math.round(pose.y - iconSize*.5f);
                icon.setBounds(left, top, left + iconSize, top + iconSize);
                int iconAlpha = Math.round(255f * detailAlpha);
                if (iconAlpha != 255) icon.setAlpha(iconAlpha);
                icon.draw(canvas);
                if (iconAlpha != 255) icon.setAlpha(255);
            } else {
                paint.setStyle(Paint.Style.STROKE); paint.setStrokeWidth(2);
                paint.setColor(withAlpha(on ? palette.onAccent : palette.ink, detailAlpha));
                canvas.drawCircle(pose.x, pose.y, iconSize*.28f, paint);
            }
            // Check-mark is a non-color cue for an actually enabled setting (not decoration).
            if (on) {
                float x = pose.x + radius*.53f, y = pose.y + radius*.53f;
                paint.setStyle(Paint.Style.FILL); paint.setColor(withAlpha(palette.onAccent, detailAlpha)); canvas.drawCircle(x, y, 6f, paint);
                paint.setColor(withAlpha(palette.accent, detailAlpha)); paint.setStrokeWidth(1.4f); paint.setStrokeCap(Paint.Cap.ROUND);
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
        private float incomingScale(float progress) { return .76f + .24f * progress; }
        private float incomingOffsetY(float progress) {
            return -motion.layerDirection() * 30f * (1f - progress);
        }

        /** Invert exactly the incoming layer's draw transform, never the retiring one. */
        private int hitIncoming(float x, float y) {
            float p = motion.layerProgress();
            if (outgoing == null) return physics.hit(x, y);
            if (p <= .001f || p < outgoing.alpha * (1f - p)) return -1;
            float cx = physics.centerX(), cy = physics.centerY(), scale = incomingScale(p);
            return physics.hit(cx + (x - cx) / scale,
                    cy + (y - cy - incomingOffsetY(p)) / scale);
        }

        @Override public boolean onTouchEvent(MotionEvent event) {
            if (!hostActive || physics == null || items.length == 0 || !isEnabled() || motion.isChecking()) return false;
            // Only a fresh DOWN on dominant incoming geometry can capture an
            // in-flight layer. Captured gestures continue while the spring settles;
            // do not snap the bubbles to their final positions under the finger.
            if (motion.isTransitioning() && event.getActionMasked() != MotionEvent.ACTION_DOWN
                    && !gesture.isActive() && !swallowing) return false;
            switch (event.getActionMasked()) {
                case MotionEvent.ACTION_DOWN: {
                    cancelGesture();
                    int id = event.getPointerId(0);
                    float x = touchX(event, 0), y = touchY(event, 0);
                    int hit;
                    if (outgoing != null) {
                        hit = hitIncoming(x, y);
                        // Blank track and retiring-only touches stay available
                        // to the RecyclerView; don't assign an unseen item.
                        if (hit < 0) return false;
                        releaseUpdateSpin();
                    } else {
                        releaseUpdateSpin();
                        hit = physics.hit(x, y);
                    }
                    // Keep displacement/velocity in screen dp, not the animated
                    // transform: spring progress alone cannot arm a gesture.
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
