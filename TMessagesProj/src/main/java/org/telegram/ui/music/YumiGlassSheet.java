package org.telegram.ui.music;

import android.app.Dialog;
import android.content.Context;
import android.graphics.Color;
import android.graphics.Typeface;
import android.os.Build;
import android.os.Bundle;
import android.text.TextUtils;
import android.view.*;
import android.view.animation.DecelerateInterpolator;
import android.widget.*;
import androidx.core.graphics.ColorUtils;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowCompat;
import androidx.core.view.WindowInsetsCompat;
import androidx.core.view.WindowInsetsControllerCompat;
import androidx.dynamicanimation.animation.DynamicAnimation;
import androidx.dynamicanimation.animation.SpringAnimation;
import androidx.dynamicanimation.animation.SpringForce;
import java.util.ArrayList;
import static org.telegram.messenger.AndroidUtilities.dp;
import static org.telegram.ui.music.MusicUI.*;

/**
 * Custom Apple Music-style frosted glass bottom sheet replacing stock AlertDialogs across Yumi Music.
 * Features rounded top corners, specular hairline border, drag-to-dismiss spring physics,
 * crisp VectorIcons, trailing value pills / checkmarks, and Dark/Light theme parity.
 */
final class YumiGlassSheet extends Dialog {
    static final class Item {
        final int iconKind; // -1 for no icon
        final String title;
        final String badge;
        final boolean checked;
        final boolean destructive;
        final boolean dividerBefore;
        final Runnable onClick;

        Item(int iconKind, String title, String badge, boolean checked, boolean destructive, boolean dividerBefore, Runnable onClick) {
            this.iconKind = iconKind;
            this.title = title;
            this.badge = badge;
            this.checked = checked;
            this.destructive = destructive;
            this.dividerBefore = dividerBefore;
            this.onClick = onClick;
        }
    }

    private final boolean dark;
    private final boolean animate;
    private final int accentColor;
    private final int ink;
    private final int sheetSurface;
    private final int sheetStroke;
    private final String titleText;
    private final String subtitleText;
    private final ArrayList<Item> items = new ArrayList<>();
    private View customContent;

    private FrameLayout backdrop;
    private LinearLayout sheet;
    private boolean dismissing;

    YumiGlassSheet(Context context, boolean dark, boolean animate, int accentColor, String title, String subtitle) {
        super(context, android.R.style.Theme_Translucent_NoTitleBar);
        this.dark = dark;
        this.animate = animate;
        this.accentColor = accentColor;
        this.titleText = title;
        this.subtitleText = subtitle;
        this.ink = dark ? Color.WHITE : 0xff181622;
        int base = dark ? 0xf2161420 : 0xf6fbf8fb;
        this.sheetSurface = ColorUtils.blendARGB(base, accentColor, dark ? 0.14f : 0.06f);
        this.sheetStroke = ColorUtils.setAlphaComponent(ink, dark ? 34 : 22);
    }

    YumiGlassSheet add(int iconKind, String title, Runnable onClick) {
        items.add(new Item(iconKind, title, null, false, false, false, onClick));
        return this;
    }

    YumiGlassSheet add(int iconKind, String title, String badge, boolean checked, Runnable onClick) {
        items.add(new Item(iconKind, title, badge, checked, false, false, onClick));
        return this;
    }

    YumiGlassSheet addSection(int iconKind, String title, String badge, boolean checked, Runnable onClick) {
        items.add(new Item(iconKind, title, badge, checked, false, true, onClick));
        return this;
    }

    YumiGlassSheet addDestructive(int iconKind, String title, Runnable onClick) {
        items.add(new Item(iconKind, title, null, false, true, true, onClick));
        return this;
    }

    YumiGlassSheet setCustomContent(View view) {
        this.customContent = view;
        return this;
    }

    @Override protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        Context c = getContext();
        Window window = getWindow();
        if (window != null) {
            window.setLayout(-1, -1);
            window.setStatusBarColor(Color.TRANSPARENT);
            window.setNavigationBarColor(Color.TRANSPARENT);
            window.setSoftInputMode(WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE);
            WindowCompat.setDecorFitsSystemWindows(window, false);
            WindowInsetsControllerCompat ctrl = WindowCompat.getInsetsController(window, window.getDecorView());
            if (ctrl != null) {
                ctrl.setAppearanceLightStatusBars(!dark);
                ctrl.setAppearanceLightNavigationBars(!dark);
            }
            window.setWindowAnimations(0);
        }

        backdrop = new FrameLayout(c);
        backdrop.setBackgroundColor(dark ? 0x88040308 : 0x55100e18);
        backdrop.setOnClickListener(v -> dismissSmooth());

        sheet = new LinearLayout(c);
        sheet.setOrientation(LinearLayout.VERTICAL);
        sheet.setBackground(glassTopSheet(sheetSurface, sheetStroke, 28));
        sheet.setClickable(true);
        sheet.setElevation(dp(24));

        // Grabber pill with interactive drag-to-dismiss
        FrameLayout grabberZone = new FrameLayout(c);
        View pill = new View(c);
        pill.setBackground(rounded(ColorUtils.setAlphaComponent(ink, dark ? 95 : 70), 3));
        grabberZone.addView(pill, new FrameLayout.LayoutParams(dp(40), dp(4.5f), Gravity.CENTER));
        sheet.addView(grabberZone, -1, dp(24));
        attachDragDismiss(grabberZone);

        // Header
        if (!TextUtils.isEmpty(titleText)) {
            LinearLayout hdr = new LinearLayout(c);
            hdr.setOrientation(LinearLayout.VERTICAL);
            hdr.setPadding(dp(22), dp(2), dp(22), dp(12));
            TextView t = label(c, titleText, 18, ink);
            t.setTypeface(Typeface.create("sans-serif-black", Typeface.BOLD));
            t.setSingleLine();
            t.setEllipsize(TextUtils.TruncateAt.END);
            hdr.addView(t);
            if (!TextUtils.isEmpty(subtitleText)) {
                TextView sub = label(c, subtitleText, 13, ColorUtils.setAlphaComponent(ink, 155));
                sub.setSingleLine();
                sub.setEllipsize(TextUtils.TruncateAt.END);
                LinearLayout.LayoutParams sp = new LinearLayout.LayoutParams(-1, -2);
                sp.topMargin = dp(2);
                hdr.addView(sub, sp);
            }
            sheet.addView(hdr);
            attachDragDismiss(hdr);
        }

        // Scrollable content (items and/or custom view)
        ScrollView scroll = new ScrollView(c);
        scroll.setOverScrollMode(View.OVER_SCROLL_NEVER);
        scroll.setVerticalScrollBarEnabled(false);
        LinearLayout content = new LinearLayout(c);
        content.setOrientation(LinearLayout.VERTICAL);
        content.setPadding(dp(12), 0, dp(12), dp(12));

        if (customContent != null) {
            content.addView(customContent, new LinearLayout.LayoutParams(-1, -2));
        }

        for (int i = 0; i < items.size(); i++) {
            Item item = items.get(i);
            if (item.dividerBefore && i > 0) {
                View div = new View(c);
                div.setBackgroundColor(ColorUtils.setAlphaComponent(ink, dark ? 20 : 16));
                LinearLayout.LayoutParams dpLp = new LinearLayout.LayoutParams(-1, Math.max(1, dp(0.75f)));
                dpLp.setMargins(dp(14), dp(6), dp(14), dp(6));
                content.addView(div, dpLp);
            }
            content.addView(buildRow(c, item));
        }

        scroll.addView(content);
        LinearLayout.LayoutParams scrollLp = new LinearLayout.LayoutParams(-1, -2);
        sheet.addView(scroll, scrollLp);

        FrameLayout.LayoutParams sheetLp = new FrameLayout.LayoutParams(-1, -2, Gravity.BOTTOM);
        backdrop.addView(sheet, sheetLp);
        setContentView(backdrop);

        ViewCompat.setOnApplyWindowInsetsListener(sheet, (v, insets) -> {
            Insets bars = insets.getInsets(WindowInsetsCompat.Type.systemBars() | WindowInsetsCompat.Type.ime());
            v.setPadding(0, 0, 0, Math.max(dp(10), bars.bottom));
            return insets;
        });

        // Cap sheet height to 80% of screen so long menus scroll gracefully
        sheet.post(() -> {
            int maxH = (int) (backdrop.getHeight() * 0.80f);
            if (maxH > 0 && sheet.getHeight() > maxH) {
                ViewGroup.LayoutParams lp = sheet.getLayoutParams();
                lp.height = maxH;
                sheet.setLayoutParams(lp);
            }
        });

        if (animate) {
            backdrop.setAlpha(0f);
            sheet.setTranslationY(dp(220));
            backdrop.animate().alpha(1f).setDuration(200).start();
            sheet.animate().translationY(0f).setDuration(280)
                    .setInterpolator(new DecelerateInterpolator(2.0f)).start();
        }
    }

    private View buildRow(Context c, Item item) {
        LinearLayout r = row(c);
        r.setPadding(dp(14), dp(12), dp(14), dp(12));
        r.setBackground(item.checked
                ? rounded(ColorUtils.setAlphaComponent(ink, dark ? 26 : 18), 16)
                : null);

        int rowColor = item.destructive ? 0xffff5c74 : ink;
        if (item.iconKind >= 0) {
            ImageView iv = new ImageView(c);
            iv.setImageDrawable(new VectorIcon(item.iconKind, ColorUtils.setAlphaComponent(rowColor, item.checked ? 255 : 210)));
            LinearLayout.LayoutParams ilp = new LinearLayout.LayoutParams(dp(22), dp(22));
            ilp.rightMargin = dp(14);
            r.addView(iv, ilp);
        }

        TextView tv = label(c, item.title, 15.5f, rowColor);
        tv.setSingleLine();
        tv.setEllipsize(TextUtils.TruncateAt.END);
        if (item.checked) tv.setTypeface(Typeface.DEFAULT_BOLD);
        r.addView(tv, new LinearLayout.LayoutParams(0, -2, 1f));

        if (!TextUtils.isEmpty(item.badge)) {
            TextView b = tabularLabel(c, item.badge, 12.5f, ColorUtils.setAlphaComponent(ink, 210));
            b.setPadding(dp(10), dp(4), dp(10), dp(4));
            b.setBackground(rounded(ColorUtils.setAlphaComponent(ink, dark ? 28 : 18), 12));
            LinearLayout.LayoutParams blp = new LinearLayout.LayoutParams(-2, -2);
            blp.leftMargin = dp(8);
            r.addView(b, blp);
        }

        if (item.checked) {
            ImageView chk = new ImageView(c);
            chk.setImageDrawable(new VectorIcon(VectorIcon.CHECK, dark ? Color.WHITE : 0xff181622));
            LinearLayout.LayoutParams clp = new LinearLayout.LayoutParams(dp(18), dp(18));
            clp.leftMargin = dp(8);
            r.addView(chk, clp);
        }

        action(r, () -> dispatchMenuAction(item.onClick));
        attachSpringPress(r, animate, 0.97f, true);
        return r;
    }

    private void attachDragDismiss(View target) {
        target.setOnTouchListener(new View.OnTouchListener() {
            float downY;
            @Override public boolean onTouch(View v, MotionEvent e) {
                switch (e.getActionMasked()) {
                    case MotionEvent.ACTION_DOWN:
                        downY = e.getRawY();
                        return true;
                    case MotionEvent.ACTION_MOVE:
                        float dy = Math.max(0, e.getRawY() - downY);
                        sheet.setTranslationY(dy);
                        backdrop.setAlpha(Math.max(0.2f, 1f - dy / Math.max(1f, sheet.getHeight())));
                        return true;
                    case MotionEvent.ACTION_UP:
                    case MotionEvent.ACTION_CANCEL:
                        float total = e.getRawY() - downY;
                        if (total > dp(85)) {
                            dismissSmooth();
                        } else {
                            SpringAnimation sy = new SpringAnimation(sheet, DynamicAnimation.TRANSLATION_Y, 0f);
                            sy.getSpring().setStiffness(SpringForce.STIFFNESS_MEDIUM).setDampingRatio(0.75f);
                            sy.start();
                            backdrop.animate().alpha(1f).setDuration(150).start();
                        }
                        return true;
                }
                return false;
            }
        });
    }

    @Override protected void onStart() {
        super.onStart();
        dismissing = false;
    }

    /** Menu navigation must retire the current modal before opening another.
     * No delayed callback can outlive the track/owner that was tapped. */
    private void dispatchMenuAction(Runnable action) {
        if (!isShowing() || dismissing) return;
        dismissing = true;
        if (sheet != null) sheet.animate().cancel();
        if (backdrop != null) backdrop.animate().cancel();
        dismiss();
        if (action != null) action.run();
    }

    void dismissSmooth() {
        if (!isShowing() || dismissing) return;
        dismissing = true;
        if (!animate || sheet == null || backdrop == null) {
            dismiss();
            return;
        }
        backdrop.animate().alpha(0f).setDuration(170).start();
        sheet.animate().translationY(Math.max(dp(180), sheet.getHeight())).setDuration(190)
                .withEndAction(this::dismiss).start();
    }

    @Override public void onBackPressed() {
        dismissSmooth();
    }
}
