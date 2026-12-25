package org.telegram.ui;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.drawable.ColorDrawable;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.StateListDrawable;
import android.os.Bundle;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.KeyEvent;
import android.view.View;
import android.view.accessibility.AccessibilityNodeInfo;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.TextView;

import androidx.core.graphics.ColorUtils;
import androidx.recyclerview.widget.RecyclerView;

import org.telegram.messenger.LocaleController;
import org.telegram.messenger.R;
import org.telegram.messenger.yumigram.style.StyleComponentFactory;
import org.telegram.ui.ActionBar.Theme;
import org.telegram.ui.Components.RecyclerListView;
import org.telegram.ui.Components.UItem;
import org.telegram.ui.Components.UniversalAdapter;
import org.telegram.ui.Components.UniversalRecyclerView;

import java.util.HashSet;

import static org.telegram.messenger.AndroidUtilities.dp;

/** One branded entry; the Settings list remains the single owner of navigation. */
public final class YumiClientSettingsCell extends LinearLayout implements Theme.Colorable {
    private static final int ITEM_ID = 99;
    private final Theme.ResourcesProvider resourcesProvider;
    private final LinearLayout labels;
    private final TextView title;
    private final TextView subtitle;
    private final Mark mark;
    private final Mark chevron;
    private boolean mirrored;
    private boolean arranged;
    private Activation activation;
    private int pressedKey = KeyEvent.KEYCODE_UNKNOWN;

    @FunctionalInterface
    private interface Activation {
        boolean run();
    }

    public YumiClientSettingsCell(Context context, Theme.ResourcesProvider resourcesProvider) {
        super(context);
        this.resourcesProvider = resourcesProvider;
        setLayoutDirection(View.LAYOUT_DIRECTION_LTR);
        setOrientation(HORIZONTAL);
        setGravity(Gravity.CENTER_VERTICAL);
        setMinimumHeight(dp(56));
        setFocusable(true);
        setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_YES);
        // Pointer input is handled by RecyclerListView, rather than two click handlers.
        setClickable(false);

        labels = new LinearLayout(context);
        labels.setOrientation(VERTICAL);
        labels.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
        title = text(context, 16);
        title.setTypeface(android.graphics.Typeface.DEFAULT_BOLD);
        subtitle = text(context, 13);
        labels.addView(title, LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT);
        labels.addView(subtitle, LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT);
        mark = new Mark(context, false);
        chevron = new Mark(context, true);
        arrange(LocaleController.isRTL);
        updateColors();
    }

    private static TextView text(Context context, int size) {
        TextView view = new TextView(context);
        view.setTextSize(TypedValue.COMPLEX_UNIT_SP, size);
        view.setSingleLine(false);
        view.setMaxLines(Integer.MAX_VALUE);
        view.setEllipsize(null);
        view.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
        return view;
    }

    private void arrange(boolean rtl) {
        if (arranged && mirrored == rtl) return;
        arranged = true;
        mirrored = rtl;
        removeAllViews();
        int gravity = rtl ? Gravity.RIGHT : Gravity.LEFT;
        title.setGravity(gravity);
        subtitle.setGravity(gravity);
        chevron.mirrored = rtl;
        // The messenger manifest disables framework RTL; mirror the physical
        // placement from the app locale rather than depending on layoutDirection.
        addView(rtl ? chevron : mark, dp(rtl ? 18 : 32), dp(rtl ? 18 : 32));
        LayoutParams copy = new LayoutParams(0, LayoutParams.WRAP_CONTENT, 1);
        copy.leftMargin = copy.rightMargin = dp(12);
        addView(labels, copy);
        addView(rtl ? mark : chevron, dp(rtl ? 32 : 18), dp(rtl ? 32 : 18));
    }

    private void bind(CharSequence name, CharSequence description, Activation action) {
        clearPressedKey();
        arrange(LocaleController.isRTL);
        activation = action;
        title.setText(name);
        subtitle.setText(description);
        setContentDescription(name + ", " + description);
        setBackground(null);
        StyleComponentFactory.applySettingsRowSurface(this, resourcesProvider);
        setPadding(dp(18), dp(8), dp(18), dp(8));
        updateColors();
    }

    private int themed(int key) {
        return Theme.getColor(key, resourcesProvider);
    }

    @Override
    public void updateColors() {
        int background = themed(Theme.key_windowBackgroundWhite) | 0xff000000;
        int primary = PickerStateColors.withContrast(
                themed(Theme.key_windowBackgroundWhiteBlackText), Color.BLACK, background, 4.5);
        int secondary = PickerStateColors.withContrast(
                themed(Theme.key_windowBackgroundWhiteGrayText), primary, background, 4.5);
        boolean dark = resourcesProvider == null ? Theme.isCurrentThemeDark() : resourcesProvider.isDark();
        int brand = dark ? 0xffffa1b6 : 0xffa32146;
        int tile = ColorUtils.blendARGB(background, brand, dark ? .19f : .13f);
        int brandInk = PickerStateColors.withContrast(brand, primary, tile, 3);
        int focusInk = PickerStateColors.withContrast(brand, primary, background, 3);
        title.setTextColor(primary);
        subtitle.setTextColor(secondary);
        mark.setColors(tile, brandInk);
        chevron.setColors(Color.TRANSPARENT, secondary);
        GradientDrawable focus = new GradientDrawable();
        focus.setColor(Color.TRANSPARENT);
        focus.setCornerRadius(dp(10));
        focus.setStroke(dp(2), focusInk);
        StateListDrawable indicator = new StateListDrawable();
        indicator.addState(new int[]{android.R.attr.state_focused}, focus);
        indicator.addState(new int[0], new ColorDrawable(Color.TRANSPARENT));
        setForeground(indicator);
    }

    @Override
    public void addColorKeys(HashSet<Integer> keys) {
        keys.add(Theme.key_windowBackgroundWhite);
        keys.add(Theme.key_windowBackgroundWhiteBlackText);
        keys.add(Theme.key_windowBackgroundWhiteGrayText);
    }

    @Override
    public CharSequence getAccessibilityClassName() {
        return Button.class.getName();
    }

    @Override
    public void onInitializeAccessibilityNodeInfo(AccessibilityNodeInfo info) {
        super.onInitializeAccessibilityNodeInfo(info);
        if (activation != null && isEnabled()) {
            info.setClickable(true);
            info.addAction(AccessibilityNodeInfo.AccessibilityAction.ACTION_CLICK);
        }
    }

    @Override
    public boolean performAccessibilityAction(int action, Bundle arguments) {
        return action == AccessibilityNodeInfo.ACTION_CLICK ? performClick()
                : super.performAccessibilityAction(action, arguments);
    }

    @Override
    public boolean performClick() {
        if (!isEnabled() || activation == null || !activation.run()) return false;
        super.performClick();
        return true;
    }

    private static boolean isActivationKey(int keyCode) {
        return keyCode == KeyEvent.KEYCODE_DPAD_CENTER || keyCode == KeyEvent.KEYCODE_ENTER
                || keyCode == KeyEvent.KEYCODE_NUMPAD_ENTER || keyCode == KeyEvent.KEYCODE_SPACE;
    }

    @Override
    public boolean onKeyDown(int keyCode, KeyEvent event) {
        if (!isActivationKey(keyCode) || !isEnabled() || !isFocused()) {
            return super.onKeyDown(keyCode, event);
        }
        if (event.getRepeatCount() == 0) {
            pressedKey = keyCode;
            setPressed(true);
        }
        return true;
    }

    @Override
    public boolean onKeyUp(int keyCode, KeyEvent event) {
        if (!isActivationKey(keyCode)) return super.onKeyUp(keyCode, event);
        boolean matched = pressedKey == keyCode;
        clearPressedKey();
        if (matched && !event.isCanceled() && isFocused()) performClick();
        return matched || super.onKeyUp(keyCode, event);
    }

    @Override
    protected void onFocusChanged(boolean focused, int direction, android.graphics.Rect previous) {
        super.onFocusChanged(focused, direction, previous);
        if (!focused) clearPressedKey();
    }

    @Override
    protected void onDetachedFromWindow() {
        clearPressedKey();
        super.onDetachedFromWindow();
    }

    private void clearPressedKey() {
        if (pressedKey == KeyEvent.KEYCODE_UNKNOWN) return;
        pressedKey = KeyEvent.KEYCODE_UNKNOWN;
        setPressed(false);
    }

    private static final class Mark extends View {
        private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Path tideMark = new Path();
        private final boolean arrow;
        private boolean mirrored;
        private int fill, ink;

        Mark(Context context, boolean arrow) {
            super(context);
            this.arrow = arrow;
            setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
            paint.setStrokeCap(Paint.Cap.ROUND);
            // Original TIDE silhouette in normalized 32-unit space, built once.
            // Decorative only: the accessible row retains its original hit region.
            if (!arrow) {
                tideMark.moveTo(2, 16);
                tideMark.cubicTo(2, 7, 10, 3, 18, 2);
                tideMark.cubicTo(26, 1, 31, 5, 30, 14);
                tideMark.cubicTo(29, 23, 24, 30, 14, 30);
                tideMark.cubicTo(6, 30, 1, 24, 2, 16);
                tideMark.close();
            }
        }

        void setColors(int fill, int ink) {
            this.fill = fill;
            this.ink = ink;
            invalidate();
        }

        @Override
        protected void onDraw(Canvas canvas) {
            super.onDraw(canvas);
            int save = canvas.save();
            float space = arrow ? 18 : 32;
            canvas.scale(getWidth() / space, getHeight() / space);
            paint.setColor(ink);
            if (arrow) {
                paint.setStrokeWidth(1.7f);
                float outer = mirrored ? 11 : 7;
                float point = mirrored ? 6 : 12;
                canvas.drawLine(outer, 4, point, 9, paint);
                canvas.drawLine(point, 9, outer, 14, paint);
            } else {
                paint.setColor(fill);
                canvas.drawPath(tideMark, paint);
                paint.setColor(ink);
                paint.setStrokeWidth(2.6f);
                canvas.drawLine(9, 9, 16, 17, paint);
                canvas.drawLine(23, 9, 16, 17, paint);
                canvas.drawLine(16, 17, 16, 24, paint);
            }
            canvas.restoreToCount(save);
        }
    }

    public static final class Factory extends UItem.UItemFactory<YumiClientSettingsCell> {
        static { setup(new Factory()); }

        @Override
        public YumiClientSettingsCell createView(Context context, RecyclerListView listView, int currentAccount,
                                                 int classGuid, Theme.ResourcesProvider resourcesProvider) {
            YumiClientSettingsCell row = new YumiClientSettingsCell(context, resourcesProvider);
            // The vertical list's default width is WRAP_CONTENT, including its section backing.
            row.setLayoutParams(new RecyclerView.LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT));
            return row;
        }

        @Override
        public void bindView(View view, UItem item, boolean divider, UniversalAdapter adapter,
                             UniversalRecyclerView listView) {
            YumiClientSettingsCell row = (YumiClientSettingsCell) view;
            row.bind(item.text, item.subtext, () -> {
                if (listView == null || adapter == null || listView.getAdapter() != adapter
                        || !row.isAttachedToWindow() || row.getParent() != listView) return false;
                int position = listView.getChildAdapterPosition(row);
                if (position == RecyclerView.NO_POSITION) return false;
                UItem current = adapter.getItem(position);
                if (current == null || current.id != ITEM_ID || !current.instanceOf(Factory.class)) return false;
                listView.clickItem(row, position);
                return true;
            });
        }

        public static UItem createItem() {
            UItem item = UItem.ofFactory(Factory.class);
            item.id = ITEM_ID;
            item.text = LocaleController.getString(R.string.YumiClientEntryTitle);
            item.subtext = LocaleController.getString(R.string.YumiClientEntrySubtitle);
            return item;
        }
    }
}
