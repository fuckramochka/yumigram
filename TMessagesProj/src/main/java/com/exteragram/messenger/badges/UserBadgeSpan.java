package com.exteragram.messenger.badges;

import android.animation.ValueAnimator;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Rect;
import android.graphics.RectF;
import android.text.Layout;
import android.text.SpannableStringBuilder;
import android.text.Spanned;
import android.text.TextPaint;
import android.text.TextUtils;
import android.text.style.ReplacementSpan;
import android.view.View;
import android.view.MotionEvent;
import android.view.ViewParent;
import android.view.accessibility.AccessibilityNodeInfo;
import android.view.Gravity;
import android.widget.LinearLayout;
import android.widget.RadioButton;
import android.widget.RadioGroup;
import android.widget.TextView;
import java.lang.ref.WeakReference;
import androidx.recyclerview.widget.RecyclerView;


import org.telegram.messenger.AndroidUtilities;
import org.telegram.messenger.R;
import org.telegram.messenger.LocaleController;
import org.telegram.ui.ActionBar.AlertDialog;
import org.telegram.ui.Components.yumior.YumiorControls;
import org.telegram.ui.Components.yumior.YumiorFormControls;
import org.telegram.ui.Components.yumior.YumiorStyle;
import org.telegram.ui.Components.yumior.YumiorTokens;
import org.telegram.tgnet.TLRPC;
import org.telegram.messenger.yumigram.style.UiStyleManager;

public final class UserBadgeSpan extends ReplacementSpan {
    // A custom accessibility ID, scoped to one bound span rather than a
    // reusable View. Android framework/resource actions are outside this range.
    private static final int BADGE_ACTION_NAMESPACE = 0x02000000;
    private static final int BADGE_ACTION_MASK = 0x00FFFFFF;
    private static int nextBadgeAction;
    private int badgeAction;
    private final int badge;
    private final long userId;
    private final boolean inlinePreview;
    private final YumiBadgeDrawable mark;
    private final WeakReference<View> host;
    private final Rect visibleBounds = new Rect();
    private ValueAnimator timeline;
    private boolean animationStarted;
    private boolean animationRetryScheduled;
    private int animationRetryCount;

    public static UserBadgeSpan forUser(View host, long userId) {
        int badge = UserBadges.badgeFor(userId);
        return badge == 0 ? null : new UserBadgeSpan(host, userId, badge);
    }

    private static final int[] TITLES = {R.string.YumigramBadgeTitle, R.string.YumigramBadgeFrame,
            R.string.YumigramBadgeLayers, R.string.YumigramBadgePixel};
    private static final int[] DESCRIPTIONS = {0, R.string.YumigramBadgeFrameInfo,
            R.string.YumigramBadgeLayersInfo, R.string.YumigramBadgePixelInfo};
    private static final int[] MOTION = {R.string.YumiBadgeStill, R.string.YumiBadgeSoft, R.string.YumiBadgeFull};

    public void open(View host) {
        showInfo(host, badge);
    }

    public CharSequence accessibleTitle() {
        return LocaleController.getString(TITLES[badge]);
    }

    public boolean isCurrentFor(long ownerId) {
        return ownerId > 0 && ownerId == userId && UserBadges.badgeFor(ownerId) == badge;
    }

    public void addAccessibilityAction(AccessibilityNodeInfo info, long ownerId) {
        if (!isCurrentFor(ownerId)) return;
        if (badgeAction == 0) {
            badgeAction = BADGE_ACTION_NAMESPACE | (++nextBadgeAction & BADGE_ACTION_MASK);
        }
        info.addAction(new AccessibilityNodeInfo.AccessibilityAction(badgeAction,
                LocaleController.getString(R.string.YumigramBadgeAboutAction)));
    }

    public static boolean isBadgeAccessibilityAction(int action) {
        return (action & ~BADGE_ACTION_MASK) == BADGE_ACTION_NAMESPACE;
    }

    public boolean performBadgeAccessibilityAction(View view, long ownerId, int action) {
        if (badgeAction == 0 || badgeAction != action || host.get() != view
                || !view.isAttachedToWindow() || !isCurrentFor(ownerId)) return false;
        open(view);
        return true;
    }

    public static void showInfo(View host, int badge) {
        showInfo(host, badge, null);
    }

    private static void showInfo(View host, int badge, org.telegram.ui.ActionBar.Theme.ResourcesProvider provider) {
        showInfo(host, badge, provider, null);
    }

    private static void showInfo(View host, int badge, org.telegram.ui.ActionBar.Theme.ResourcesProvider provider, Runnable onClosed) {
        if (host == null || host.getContext() == null) return;
        final boolean tide = provider instanceof YumiorControls;
        final YumiorTokens tokens = tide ? ((YumiorControls) provider).getTokens() : null;
        final boolean rtl = LocaleController.isRTL;
        badge = Math.max(1, Math.min(3, badge));
        String name = LocaleController.getString(TITLES[badge]);
        LinearLayout content = new LinearLayout(host.getContext());
        content.setOrientation(LinearLayout.VERTICAL);
        content.setLayoutDirection(LocaleController.isRTL ? View.LAYOUT_DIRECTION_RTL : View.LAYOUT_DIRECTION_LTR);

        YumiBadgeAnimator preview = new YumiBadgeAnimator(host.getContext(), badge);
        preview.setContentDescription(LocaleController.getString(R.string.YumigramBadgeReplayAction));
        preview.setOnClickListener(v -> preview.replay());
        content.addView(preview, new LinearLayout.LayoutParams(-1, AndroidUtilities.dp(tide ? 112 : 140)));
        if (tide) {
            // The image is a preview, not an unlabeled extra button. Offer the
            // real replay action only when the selected motion mode permits it.
            preview.setOnClickListener(null);
            preview.setClickable(false);
            preview.setFocusable(false);
            preview.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
            if (host.getContext().getSharedPreferences("yumigram_config", 0).getInt("badgeMotion", 2) > 0
                    && !UiStyleManager.isReducedMotionEnabled()) {
                TextView replay = new TextView(host.getContext());
                replay.setText(LocaleController.getString(R.string.YumigramBadgeReplayAction));
                YumiorFormControls.plainAction(replay, tokens);
                replay.setGravity(Gravity.CENTER);
                replay.setOnClickListener(v -> preview.replay());
                LinearLayout.LayoutParams action = new LinearLayout.LayoutParams(-1, -2);
                action.leftMargin = action.rightMargin = AndroidUtilities.dp(YumiorTokens.EDGE_DP);
                content.addView(replay, action);
            }
        }

        LinearLayout inline = new LinearLayout(host.getContext());
        inline.setOrientation(LinearLayout.VERTICAL);
        inline.setPaddingRelative(AndroidUtilities.dp(20), 0, AndroidUtilities.dp(20), AndroidUtilities.dp(12));
        TextView label = new TextView(host.getContext());
        label.setText(LocaleController.getString(R.string.YumigramBadgeInlineLabel));
        label.setTextSize(13);
        label.setTextColor(org.telegram.ui.ActionBar.Theme.getColor(org.telegram.ui.ActionBar.Theme.key_dialogTextBlack, provider));
        label.setGravity(Gravity.START);
        if (tide) {
            inline.setBackground(YumiorStyle.rounded(tokens.rowSurface, YumiorStyle.CHOICE_RADIUS_DP));
            inline.setPadding(AndroidUtilities.dp(12), AndroidUtilities.dp(12), AndroidUtilities.dp(12), AndroidUtilities.dp(12));
            YumiorStyle.text(label, YumiorTokens.CAPTION_SP, tokens.secondaryInk, false);
            label.setGravity(rtl ? Gravity.RIGHT : Gravity.LEFT);
            label.setTextDirection(rtl ? View.TEXT_DIRECTION_FIRST_STRONG_RTL : View.TEXT_DIRECTION_FIRST_STRONG_LTR);
        }
        inline.addView(label, new LinearLayout.LayoutParams(-1, -2));

        String exampleName = LocaleController.getString(R.string.YumigramBadgeExampleName);
        TextView example = new TextView(host.getContext());
        example.setTextSize(16);
        example.setTextColor(org.telegram.ui.ActionBar.Theme.getColor(org.telegram.ui.ActionBar.Theme.key_dialogTextBlack, provider));
        example.setGravity(Gravity.START);
        example.setTextDirection(LocaleController.isRTL ? View.TEXT_DIRECTION_RTL : View.TEXT_DIRECTION_LTR);
        // Deliberately unassigned: preview the chosen mark and the same
        // inline span metrics without making this sample a profile.
        example.setText(withInlineMark(exampleName + "\u2060", new UserBadgeSpan(null, 0, badge)));
        example.setContentDescription(exampleName);
        if (tide) {
            YumiorStyle.text(example, YumiorTokens.LABEL_SP, tokens.ink, true);
            example.setGravity(rtl ? Gravity.RIGHT : Gravity.LEFT);
        }
        LinearLayout.LayoutParams exampleParams = new LinearLayout.LayoutParams(-1, -2);
        exampleParams.topMargin = AndroidUtilities.dp(4);
        inline.addView(example, exampleParams);
        LinearLayout.LayoutParams inlineParams = new LinearLayout.LayoutParams(-1, -2);
        if (tide) {
            inlineParams.leftMargin = inlineParams.rightMargin = AndroidUtilities.dp(YumiorTokens.EDGE_DP);
            inlineParams.topMargin = inlineParams.bottomMargin = AndroidUtilities.dp(8);
        }
        content.addView(inline, inlineParams);

        AlertDialog.Builder detail = new AlertDialog.Builder(host.getContext(), provider).setTitle(name)
                .setView(content)
                .setMessage(LocaleController.getString(DESCRIPTIONS[badge]))
                .setPositiveButton(LocaleController.getString(R.string.OK), null);
        if (tide && onClosed != null) {
            detail.setOnDismissListener(dialog -> afterBadgeDialogDismissed(host, (AlertDialog) dialog, onClosed));
        }
        detail.show();
    }

    public static void showGallery(View host) {
        showGallery(host, null);
    }

    public static void showGallery(View host, org.telegram.ui.ActionBar.Theme.ResourcesProvider provider) {
        if (host == null || host.getContext() == null) return;
        final boolean tide = provider instanceof YumiorControls;
        final YumiorTokens tokens = tide ? ((YumiorControls) provider).getTokens() : null;
        final boolean rtl = LocaleController.isRTL;
        final AlertDialog[] gallery = {null};
        final int[] pendingBadge = {0};
        android.content.SharedPreferences prefs = host.getContext().getSharedPreferences("yumigram_config", 0);
        int selected = Math.max(0, Math.min(2, prefs.getInt("badgeMotion", 2)));
        LinearLayout content = new LinearLayout(host.getContext());
        content.setOrientation(LinearLayout.VERTICAL);
        content.setPadding(AndroidUtilities.dp(16), AndroidUtilities.dp(4), AndroidUtilities.dp(16), AndroidUtilities.dp(8));
        final LinearLayout galleryRows;
        if (tide) {
            galleryRows = new LinearLayout(host.getContext());
            galleryRows.setOrientation(LinearLayout.VERTICAL);
            galleryRows.setBackground(YumiorStyle.rounded(tokens.rowSurface, YumiorStyle.CHOICE_RADIUS_DP));
            content.addView(galleryRows, new LinearLayout.LayoutParams(-1, -2));
        } else {
            galleryRows = content;
        }
        YumiBadgeAnimator[] previews = new YumiBadgeAnimator[3];
        for (int badge = 1; badge <= 3; badge++) {
            final int badgeId = badge;
            LinearLayout row = tide ? new LinearLayout(host.getContext()) {
                @Override public CharSequence getAccessibilityClassName() {
                    return android.widget.Button.class.getName();
                }
            } : new LinearLayout(host.getContext());
            row.setGravity(Gravity.CENTER_VERTICAL);
            row.setMinimumHeight(AndroidUtilities.dp(tide ? 64 : 82));
            if (tide) {
                // Framework RTL is disabled in the app manifest; order the
                // children physically and use the locale direction for text.
                row.setOrientation(LinearLayout.HORIZONTAL);
                row.setLayoutDirection(View.LAYOUT_DIRECTION_LTR);
                row.setPadding(AndroidUtilities.dp(8), AndroidUtilities.dp(6),
                        AndroidUtilities.dp(8), AndroidUtilities.dp(6));
                row.setBackground(YumiorStyle.choiceBackground(tokens.rowSurface, tokens.ink, tokens.controlOutline, false));
                row.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_YES);
            }
            row.setFocusable(true);
            row.setClickable(true);
            YumiBadgeAnimator preview = new YumiBadgeAnimator(host.getContext(), badgeId);
            previews[badge - 1] = preview;
            preview.setContentDescription(LocaleController.getString(TITLES[badgeId]));
            LinearLayout.LayoutParams previewParams = new LinearLayout.LayoutParams(AndroidUtilities.dp(tide ? 52 : 64), AndroidUtilities.dp(tide ? 52 : 64));
            if (tide) {
                final int inset = AndroidUtilities.dp(10);
                preview.setPadding(inset, inset, inset, inset);
                preview.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
            }
            if (!tide || !rtl) row.addView(preview, previewParams);
            LinearLayout labels = new LinearLayout(host.getContext());
            labels.setOrientation(LinearLayout.VERTICAL);
            labels.setPadding(AndroidUtilities.dp(8), 0, 0, 0);
            TextView title = new TextView(host.getContext());
            title.setText(LocaleController.getString(TITLES[badgeId]));
            title.setTextSize(16);
            title.setTypeface(android.graphics.Typeface.create("sans-serif-medium", android.graphics.Typeface.NORMAL));
            title.setTextColor(org.telegram.ui.ActionBar.Theme.getColor(org.telegram.ui.ActionBar.Theme.key_dialogTextBlack, provider));
            if (tide) {
                labels.setPadding(rtl ? 0 : AndroidUtilities.dp(8), 0, rtl ? AndroidUtilities.dp(8) : 0, 0);
                labels.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO_HIDE_DESCENDANTS);
                YumiorStyle.text(title, YumiorTokens.LABEL_SP, tokens.ink, true);
                title.setGravity(rtl ? Gravity.RIGHT : Gravity.LEFT);
                title.setTextDirection(rtl ? View.TEXT_DIRECTION_FIRST_STRONG_RTL : View.TEXT_DIRECTION_FIRST_STRONG_LTR);
                title.setSingleLine(false);
                title.setMaxLines(Integer.MAX_VALUE);
                title.setEllipsize(null);
            }
            labels.addView(title, new LinearLayout.LayoutParams(-1, -2));
            // The detail already gives the full explanation. The scoped gallery
            // needs only a real preview and its title, not another copy of it.
            if (tide) {
                row.addView(labels, new LinearLayout.LayoutParams(0, -2, 1));
                if (rtl) row.addView(preview, previewParams);
                row.setContentDescription(TextUtils.concat(title.getText(), ". ",
                        LocaleController.getString(R.string.YumigramBadgeAboutAction)));
                row.setOnClickListener(v -> requestBadgeDetail(gallery[0], pendingBadge, badgeId));
                galleryRows.addView(row, new LinearLayout.LayoutParams(-1, -2));
                continue;
            }
            TextView description = new TextView(host.getContext());
            description.setText(LocaleController.getString(DESCRIPTIONS[badgeId]));
            description.setTextSize(13);
            description.setTextColor(org.telegram.ui.ActionBar.Theme.getColor(org.telegram.ui.ActionBar.Theme.key_dialogTextGray2, provider));
            LinearLayout.LayoutParams descriptionParams = new LinearLayout.LayoutParams(-1, -2);
            descriptionParams.topMargin = AndroidUtilities.dp(3);
            labels.addView(description, descriptionParams);
            row.addView(labels, new LinearLayout.LayoutParams(0, -2, 1));
            row.setContentDescription(title.getText() + ". " + description.getText());
            row.setOnClickListener(v -> showInfo(host, badgeId, provider));
            content.addView(row, new LinearLayout.LayoutParams(-1, -2));
            if (badge < 3) {
                View divider = new View(host.getContext());
                divider.setBackgroundColor(org.telegram.ui.ActionBar.Theme.getColor(org.telegram.ui.ActionBar.Theme.key_dialogLineProgress, provider));
                LinearLayout.LayoutParams dividerParams = new LinearLayout.LayoutParams(-1, AndroidUtilities.dp(1));
                content.addView(divider, dividerParams);
            }
        }
        TextView motionTitle = new TextView(host.getContext());
        motionTitle.setText(LocaleController.getString(R.string.YumiBadgeMotionTitle));
        motionTitle.setTextSize(14);
        motionTitle.setTextColor(org.telegram.ui.ActionBar.Theme.getColor(org.telegram.ui.ActionBar.Theme.key_dialogTextBlack, provider));
        motionTitle.setTypeface(android.graphics.Typeface.create("sans-serif-medium", android.graphics.Typeface.NORMAL));
        motionTitle.setPadding(0, AndroidUtilities.dp(8), 0, AndroidUtilities.dp(2));
        if (tide) {
            YumiorStyle.text(motionTitle, YumiorTokens.SECTION_SP, tokens.sectionInk, true);
            motionTitle.setGravity(rtl ? Gravity.RIGHT : Gravity.LEFT);
            motionTitle.setTextDirection(rtl ? View.TEXT_DIRECTION_FIRST_STRONG_RTL : View.TEXT_DIRECTION_FIRST_STRONG_LTR);
            motionTitle.setPadding(AndroidUtilities.dp(12), AndroidUtilities.dp(20), AndroidUtilities.dp(12), AndroidUtilities.dp(8));
            androidx.core.view.ViewCompat.setAccessibilityHeading(motionTitle, true);
        }
        content.addView(motionTitle, new LinearLayout.LayoutParams(-1, -2));
        RadioGroup motionChoices = new RadioGroup(host.getContext());
        motionChoices.setOrientation(RadioGroup.VERTICAL);
        if (tide) motionChoices.setBackground(YumiorStyle.rounded(tokens.rowSurface, YumiorStyle.CHOICE_RADIUS_DP));
        for (int i = 0; i < MOTION.length; i++) {
            RadioButton choice = new RadioButton(host.getContext());
            choice.setId(100 + i);
            choice.setText(LocaleController.getString(MOTION[i]));
            choice.setTextColor(org.telegram.ui.ActionBar.Theme.getColor(org.telegram.ui.ActionBar.Theme.key_dialogTextBlack, provider));
            choice.setMinimumHeight(AndroidUtilities.dp(provider instanceof org.telegram.ui.Components.yumior.YumiorControls ? 48 : 44));
            if (provider instanceof org.telegram.ui.Components.yumior.YumiorControls) {
                YumiorStyle.text(choice, YumiorTokens.LABEL_SP, tokens.ink, true);
                choice.setSingleLine(false);
                choice.setMaxLines(Integer.MAX_VALUE);
                choice.setEllipsize(null);
                choice.setLayoutDirection(rtl ? View.LAYOUT_DIRECTION_RTL : View.LAYOUT_DIRECTION_LTR);
                choice.setGravity(Gravity.CENTER_VERTICAL | (rtl ? Gravity.RIGHT : Gravity.LEFT));
                choice.setTextDirection(rtl ? View.TEXT_DIRECTION_FIRST_STRONG_RTL : View.TEXT_DIRECTION_FIRST_STRONG_LTR);
                choice.setPadding(AndroidUtilities.dp(8), AndroidUtilities.dp(10), AndroidUtilities.dp(8), AndroidUtilities.dp(10));
                choice.setFocusable(true);
                choice.setBackground(YumiorStyle.choiceBackground(tokens.rowSurface, tokens.ink, tokens.controlOutline, false));
                android.content.res.ColorStateList radioTint = new android.content.res.ColorStateList(
                        new int[][] { new int[] {android.R.attr.state_checked}, new int[] {} },
                        new int[] {
                                org.telegram.ui.ActionBar.Theme.getColor(org.telegram.ui.ActionBar.Theme.key_dialogRadioBackgroundChecked, provider),
                                org.telegram.ui.ActionBar.Theme.getColor(org.telegram.ui.ActionBar.Theme.key_dialogRadioBackground, provider)
                        });
                choice.setButtonTintList(radioTint);
                if (rtl && choice.getButtonDrawable() != null) {
                    // Move the actual stateful radio mark to the physical right.
                    // Android manifest disables framework RTL; the native checked
                    // state/accessibility remains with the RadioButton itself.
                    android.graphics.drawable.Drawable indicator = choice.getButtonDrawable().mutate();
                    choice.setButtonDrawable((android.graphics.drawable.Drawable) null);
                    indicator.setTintList(radioTint);
                    choice.setCompoundDrawablesWithIntrinsicBounds(null, null, indicator, null);
                    choice.setCompoundDrawablePadding(AndroidUtilities.dp(8));
                }
            }
            motionChoices.addView(choice, new RadioGroup.LayoutParams(-1, -2));
        }
        motionChoices.check(100 + selected);
        int[] currentMotion = {selected};
        motionChoices.setOnCheckedChangeListener((group, checkedId) -> {
            int next = checkedId - 100;
            if (next < 0 || next >= MOTION.length || next == currentMotion[0]) return;
            prefs.edit().putInt("badgeMotion", next).apply();
            org.telegram.messenger.yumigram.settings.YumiSettingsRegistry.recordNamedChange(
                    R.string.YumigramBadgeTitle,
                    LocaleController.getString(MOTION[currentMotion[0]]),
                    LocaleController.getString(MOTION[next]));
            currentMotion[0] = next;
            for (YumiBadgeAnimator preview : previews) {
                if (preview != null) preview.replay();
            }
        });
        content.addView(motionChoices, new LinearLayout.LayoutParams(-1, -2));
        // Message dialogs already measure and scroll this content under the
        // title and buttons; a nested fixed-height scroll view wastes space.
        AlertDialog.Builder builder = new AlertDialog.Builder(host.getContext(), provider).setTitle(LocaleController.getString(TITLES[0]))
                .setView(content)
                .setPositiveButton(LocaleController.getString(R.string.OK), null);
        if (tide) {
            builder.setOnDismissListener(dialog -> {
                final int badge = pendingBadge[0];
                pendingBadge[0] = 0;
                gallery[0] = null;
                if (badge != 0) {
                    afterBadgeDialogDismissed(host, (AlertDialog) dialog,
                            () -> showInfo(host, badge, provider, () -> showGallery(host, provider)));
                }
            });
        }
        gallery[0] = builder.show();
    }

    // Selection is one-shot even if a row receives another tap while Android
    // is removing the dialog's window. Back/OK without a selection stays closed.
    private static void requestBadgeDetail(AlertDialog current, int[] pending, int badge) {
        if (current == null || !current.isShowing() || current.isDismissed()
                || pending[0] != 0 || badge < 1 || badge > 3) return;
        pending[0] = badge;
        current.dismiss();
    }

    private static boolean canPresentBadgeDialog(View host) {
        if (host == null || !host.isAttachedToWindow()) return false;
        android.app.Activity activity = AndroidUtilities.findActivity(host.getContext());
        return activity != null && !activity.isFinishing() && !activity.isDestroyed();
    }

    private static void afterBadgeDialogDismissed(View host, AlertDialog current, Runnable next) {
        // Framework OnDismissListener is delivered after the window dismiss;
        // posting also handles synchronous callbacks without stacking windows.
        AndroidUtilities.runOnUIThread(() -> {
            if (!current.isShowing() && canPresentBadgeDialog(host)) next.run();
        });
    }

    public int width(Paint paint) {
        return height(paint);
    }

    public static final class Tap {
        private final RectF target = new RectF();
        private UserBadgeSpan drawnBadge;
        private UserBadgeSpan pressedBadge;
        private int activePointer = -1;

        public void clear() {
            target.setEmpty();
            drawnBadge = null;
        }

        /** Geometry and the old gesture no longer belong to the current layout/binding. */
        public void reset() {
            clear();
            pressedBadge = null;
        }

        public boolean isDrawn(UserBadgeSpan badge) {
            return badge != null && drawnBadge == badge && !target.isEmpty();
        }

        public void draw(UserBadgeSpan badge, Canvas canvas, float x, float center, Paint paint) {
            drawnBadge = badge;
            final float half = badge.height(paint) / 2f;
            target.set(x, center - half, x + badge.width(paint), center + half);
            badge.drawAt(canvas, x, center, paint);
        }

        public boolean handle(View host, MotionEvent event) {
            int action = event.getActionMasked();
            if (action == MotionEvent.ACTION_DOWN) {
                pressedBadge = drawnBadge != null && target.contains(event.getX(), event.getY()) ? drawnBadge : null;
                activePointer = pressedBadge == null ? -1 : event.getPointerId(0);
                return pressedBadge != null;
            }
            if (activePointer == -1) return false;
            int pointerIndex = event.findPointerIndex(activePointer);
            // A normal redraw replaces the hit rectangle but keeps the same span. A
            // recycled row, revoked badge, or dragged-off pointer must not open it.
            if (pressedBadge != drawnBadge || pointerIndex < 0
                    || !target.contains(event.getX(pointerIndex), event.getY(pointerIndex))) {
                pressedBadge = null;
            }
            if (action == MotionEvent.ACTION_POINTER_UP && event.getPointerId(event.getActionIndex()) == activePointer) {
                pressedBadge = null;
            }
            if (action == MotionEvent.ACTION_UP || action == MotionEvent.ACTION_CANCEL) {
                UserBadgeSpan selected = pressedBadge;
                activePointer = -1;
                pressedBadge = null;
                if (action == MotionEvent.ACTION_UP && selected != null
                        && UserBadges.badgeFor(selected.userId) == selected.badge) {
                    selected.open(host);
                }
            }
            return true;
        }
    }

    private UserBadgeSpan(View host, long userId, int badge) {
        this.userId = userId;
        inlinePreview = host == null;
        this.badge = Math.max(1, Math.min(3, badge));
        this.host = new WeakReference<>(host);
        mark = new YumiBadgeDrawable(this.badge);
    }

    public static CharSequence append(View host, CharSequence name, TLRPC.User user) {
        return append(host, name, user == null ? 0 : user.id, null, 0);
    }

    public static CharSequence append(View host, CharSequence name, long id, TextPaint paint, int width) {
        int badge = UserBadges.badgeFor(id);
        if (badge == 0 || TextUtils.isEmpty(name)) {
            return paint == null ? name : TextUtils.ellipsize(name, paint, width, TextUtils.TruncateAt.END);
        }
        UserBadgeSpan span = new UserBadgeSpan(host, id, badge);
        if (paint != null) {
            int remaining = width - span.getSize(paint, "", 0, 0, null);
            CharSequence shortened = remaining > 0
                    ? TextUtils.ellipsize(name, paint, remaining, TextUtils.TruncateAt.END) : "";
            if (!hasVisibleName(shortened)) {
                return TextUtils.ellipsize(name, paint, width, TextUtils.TruncateAt.END);
            }
            name = shortened;
        }
        return withInlineMark(name, span);
    }

    private static CharSequence withInlineMark(CharSequence name, UserBadgeSpan span) {
        SpannableStringBuilder result = new SpannableStringBuilder(name);
        // U+FFFC gives ReplacementSpan one compact object slot without a text label.
        result.append('\uFFFC');
        result.setSpan(span, result.length() - 1, result.length(), SpannableStringBuilder.SPAN_EXCLUSIVE_EXCLUSIVE);
        return result;
    }

    public static CharSequence ellipsize(CharSequence text, TextPaint paint, int width) {
        if (text instanceof Spanned) {
            Spanned spans = (Spanned) text;
            UserBadgeSpan[] badges = spans.getSpans(0, spans.length(), UserBadgeSpan.class);
            if (badges.length == 1 && spans.getSpanEnd(badges[0]) == spans.length()) {
                UserBadgeSpan badge = badges[0];
                int start = spans.getSpanStart(badge);
                int remaining = width - badge.getSize(paint, text, 0, 0, null);
                if (start >= 0 && android.text.Layout.getDesiredWidth(text, paint) > width) {
                    CharSequence name = text.subSequence(0, start);
                    CharSequence shortened = remaining > 0
                            ? TextUtils.ellipsize(name, paint, remaining, TextUtils.TruncateAt.END) : "";
                    if (!hasVisibleName(shortened)) {
                        return TextUtils.ellipsize(name, paint, width, TextUtils.TruncateAt.END);
                    }
                    return new SpannableStringBuilder(shortened).append(text.subSequence(start, text.length()));
                }
            }
        }
        return TextUtils.ellipsize(text, paint, width, TextUtils.TruncateAt.END);
    }

    // Do not reserve space for a decoration when that leaves only a
    // truncation marker, directional controls, or whitespace for the name.
    private static boolean hasVisibleName(CharSequence text) {
        return hasVisibleName(text, 0, text.length());
    }

    /** Separate badge draw paths must also have visible name glyphs on their first line. */
    public static boolean hasVisibleNameOnFirstLine(Layout layout) {
        if (layout == null || layout.getLineCount() == 0) return false;
        int start = layout.getLineStart(0);
        int end = layout.getEllipsisCount(0) > 0
                ? start + layout.getEllipsisStart(0) : layout.getLineEnd(0);
        return hasVisibleName(layout.getText(), start, end);
    }

    private static boolean hasVisibleName(CharSequence text, int start, int end) {
        for (int i = start; i < end;) {
            int codePoint = Character.codePointAt(text, i);
            i += Character.charCount(codePoint);
            if (codePoint != '\u2026' && codePoint != '\ufffc' && !Character.isWhitespace(codePoint)
                    && !Character.isSpaceChar(codePoint) && Character.getType(codePoint) != Character.FORMAT) {
                return true;
            }
        }
        return false;
    }

    @Override
    public int getSize(Paint paint, CharSequence text, int start, int end, Paint.FontMetricsInt metrics) {
        return AndroidUtilities.dp(4) + width(paint);
    }

    public int height(Paint paint) {
        return Math.min(AndroidUtilities.dp(20), Math.max(AndroidUtilities.dp(16), Math.round(paint.getTextSize())));
    }

    @Override
    public void draw(Canvas canvas, CharSequence text, int from, int to, float x,
                     int top, int baseline, int bottom, Paint paint) {
        final boolean gapOnRight = inlinePreview && LocaleController.isRTL;
        drawAt(canvas, x + (gapOnRight ? 0 : AndroidUtilities.dp(4)),
                baseline + (paint.ascent() + paint.descent()) / 2, paint);
    }

    public void drawAt(Canvas canvas, float left, float centerY, Paint paint) {
        if (!inlinePreview) startAnimationIfNeeded();
        int height = height(paint);
        canvas.save();
        canvas.translate(left, centerY - height / 2f);
        mark.setBounds(0, 0, height, height);
        mark.draw(canvas);
        canvas.restore();
    }

    private void startAnimationIfNeeded() {
        View target = host.get();
        if (animationStarted || !canAnimateInWindow(target)) return;
        int motion = Math.max(0, Math.min(2, target.getContext()
                .getSharedPreferences("yumigram_config", 0).getInt("badgeMotion", 2)));
        if (motion == 0 || UiStyleManager.isReducedMotionEnabled()) {
            animationStarted = true;
            mark.frame(1000, 0);
            return;
        }
        if (!isVisible(target)) return;
        if (!isRecyclerIdle(target)) {
            if (!animationRetryScheduled && animationRetryCount < 3) {
                animationRetryScheduled = true;
                animationRetryCount++;
                target.postDelayed(() -> {
                    animationRetryScheduled = false;
                    startAnimationIfNeeded();
                }, 300);
            }
            return;
        }
        animationRetryCount = 0;
        animationStarted = true;
        timeline = ValueAnimator.ofInt(0, 1000);
        timeline.setDuration(1000);
        timeline.setInterpolator(new android.view.animation.LinearInterpolator());
        timeline.addUpdateListener(animator -> {
            View current = host.get();
            if (!canAnimateInWindow(current) || !isVisibleAndIdle(current)
                    || UiStyleManager.isReducedMotionEnabled()) {
                animator.cancel();
                mark.frame(1000, 0);
                if (current != null && current.isAttachedToWindow()) current.invalidate();
                return;
            }
            mark.frame((int) animator.getAnimatedValue(), motion / 2f);
            current.invalidate();
        });
        timeline.start();
    }

    // A View can remain drawn and measured beneath an activity/dialog that
    // owns the window focus. Do not spend a one-shot animation behind it.
    private static boolean canAnimateInWindow(View target) {
        return target != null && target.isAttachedToWindow() && target.isShown()
                && target.getWindowVisibility() == View.VISIBLE && target.hasWindowFocus();
    }

    private boolean isVisibleAndIdle(View target) {
        return isVisible(target) && isRecyclerIdle(target);
    }

    private boolean isVisible(View target) {
        visibleBounds.setEmpty();
        return target.getGlobalVisibleRect(visibleBounds);
    }

    private boolean isRecyclerIdle(View target) {
        for (ViewParent parent = target.getParent(); parent != null; parent = parent.getParent()) {
            if (parent instanceof RecyclerView recyclerView
                    && recyclerView.getScrollState() != RecyclerView.SCROLL_STATE_IDLE) return false;
        }
        return true;
    }
}
