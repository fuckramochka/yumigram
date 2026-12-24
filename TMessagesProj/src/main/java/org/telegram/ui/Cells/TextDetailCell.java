/*
 * This is the source code of Telegram for Android v. 5.x.x.
 * It is licensed under GNU GPL v. 2 or later.
 * You should have received a copy of the license in this archive (see LICENSE).
 *
 * Copyright Nikolai Kudashov, 2013-2018.
 */

package org.telegram.ui.Cells;

import static org.telegram.messenger.AndroidUtilities.dp;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.PorterDuff;
import android.graphics.PorterDuffColorFilter;
import android.graphics.drawable.Drawable;
import android.text.Layout;
import android.text.TextUtils;
import android.text.style.ClickableSpan;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.HapticFeedbackConstants;
import android.view.MotionEvent;
import android.view.View;
import android.view.accessibility.AccessibilityNodeInfo;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.TextView;

import org.telegram.messenger.Emoji;
import org.telegram.messenger.LocaleController;
import org.telegram.ui.ActionBar.Theme;
import org.telegram.ui.ActionBar.ThemeBind;
import org.telegram.ui.Components.LayoutHelper;
import org.telegram.ui.Components.LinkSpanDrawable;
import org.telegram.ui.Components.RecyclerListView;
import org.telegram.ui.Components.UItem;
import org.telegram.ui.Components.UniversalAdapter;
import org.telegram.ui.Components.UniversalRecyclerView;
import org.telegram.ui.Components.spoilers.SpoilersTextView;

public class TextDetailCell extends FrameLayout implements Theme.Colorable {

    public final SpoilersTextView textView;
    public final LinkSpanDrawable.LinksTextView valueTextView;
    public final LinkSpanDrawable.LinksTextView rightValueTextView;
    private TextView showMoreTextView;
    private boolean profileV2Note;
    private boolean profileV2NoteExpanded;
    private boolean profileV2NotePreview;
    private Runnable profileV2NoteExpandAction;
    private final ImageView imageView;
    private boolean needDivider;
    private boolean contentDescriptionValueFirst;
    private boolean multiline;
    private boolean profileV2Layout;
    private boolean profileV2Colored;
    private boolean profileV2ActionImage;
    private boolean profileV2ActionTintApplied;
    private int profileV2ActionTint;
    private boolean profileV2SecondaryLine;
    private boolean profileV2Username;
    private final boolean bodyOriginallyMultiline;
    private int profileV2LabelColor;
    private int profileV2ActionTextTrailingInset;
    private boolean profileV2DirectionInitialized;
    private boolean profileV2Rtl;
    private final Paint profileV2DividerPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint profileV2DividerFillPaint = new Paint(Paint.ANTI_ALIAS_FLAG);

    private Theme.ResourcesProvider resourcesProvider;

    public TextDetailCell(Context context) {
        this(context, null);
    }

    public TextDetailCell(Context context, Theme.ResourcesProvider resourcesProvider) {
        this(context, resourcesProvider, false, false);
    }

    public TextDetailCell(Context context, Theme.ResourcesProvider resourcesProvider, boolean textMultiline, boolean valueMultiline) {
        this(context, 23, resourcesProvider, textMultiline, valueMultiline);
    }

    public TextDetailCell(Context context, int horizPadding, Theme.ResourcesProvider resourcesProvider, boolean textMultiline, boolean valueMultiline) {
        super(context);
        this.resourcesProvider = resourcesProvider;
        this.multiline = textMultiline || valueMultiline;
        bodyOriginallyMultiline = textMultiline;

        textView = new SpoilersTextView(context, resourcesProvider) {
            @Override
            public ClickableSpan hit(int x, int y) {
                // The note keeps its full native text layout, but its preview
                // clips the child. Hidden lines must not handle link taps.
                if (profileV2NotePreview && (y < 0 || y >= getHeight())) return null;
                return super.hit(x, y);
            }
        };
        textView.setOnLinkLongPressListener(span -> {
            if (span != null) {
                try {
                    performHapticFeedback(HapticFeedbackConstants.LONG_PRESS, HapticFeedbackConstants.FLAG_IGNORE_VIEW_SETTING);
                } catch (Exception ignore) {};
                span.onClick(textView);
            }
        });
        textView.setTextSize(TypedValue.COMPLEX_UNIT_DIP, 16);
        textView.setGravity(LocaleController.isRTL ? Gravity.RIGHT : Gravity.LEFT);
        if (textMultiline) {
            setMinimumHeight(dp(60));
        } else {
            textView.setLines(1);
            textView.setMaxLines(1);
            textView.setSingleLine(true);
        }
        textView.setEllipsize(TextUtils.TruncateAt.END);
        textView.setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_NO);
        textView.setPadding(dp(6), dp(2), dp(6), dp(5));
        addView(textView, LayoutHelper.createFrame(LayoutHelper.WRAP_CONTENT, LayoutHelper.WRAP_CONTENT, LocaleController.isRTL ? Gravity.RIGHT : Gravity.LEFT, horizPadding - 6, 8 - 2, horizPadding - 6, textMultiline ? 27 : 0));

        valueTextView = new LinkSpanDrawable.LinksTextView(context, resourcesProvider) {
            @Override
            protected int processColor(int color) {
                return TextDetailCell.this.processColor(color);
            }
            @Override
            public int overrideColor() {
                return processColor(super.overrideColor());
            }
        };
        valueTextView.setOnLinkLongPressListener(span -> {
            if (span != null) {
                try {
                    performHapticFeedback(HapticFeedbackConstants.LONG_PRESS, HapticFeedbackConstants.FLAG_IGNORE_VIEW_SETTING);
                } catch (Exception ignore) {};
                span.onClick(valueTextView);
            }
        });
        if (valueMultiline) {
            setMinimumHeight(dp(60));
        } else {
            valueTextView.setLines(1);
            valueTextView.setSingleLine(true);
        }
        valueTextView.setTextSize(TypedValue.COMPLEX_UNIT_DIP, 13);
        valueTextView.setGravity(LocaleController.isRTL ? Gravity.RIGHT : Gravity.LEFT);
        valueTextView.setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_NO);
        valueTextView.setEllipsize(TextUtils.TruncateAt.END);
        valueTextView.setPadding(0, dp(1), 0, dp(6));
        if (textMultiline) {
            addView(valueTextView, LayoutHelper.createFrame(LayoutHelper.MATCH_PARENT, LayoutHelper.WRAP_CONTENT, Gravity.BOTTOM | (LocaleController.isRTL ? Gravity.RIGHT : Gravity.LEFT), horizPadding, 33 - 1, horizPadding, 10 - 6));
        } else {
            addView(valueTextView, LayoutHelper.createFrame(LayoutHelper.MATCH_PARENT, LayoutHelper.WRAP_CONTENT, LocaleController.isRTL ? Gravity.RIGHT : Gravity.LEFT, horizPadding, 33 - 1, horizPadding, 10 - 6));
        }

        rightValueTextView = new LinkSpanDrawable.LinksTextView(context, resourcesProvider) {
            @Override
            protected int processColor(int color) {
                return TextDetailCell.this.processColor(color);
            }
            @Override
            public int overrideColor() {
                return processColor(super.overrideColor());
            }
        };
        rightValueTextView.setOnLinkLongPressListener(span -> {
            if (span != null) {
                try {
                    performHapticFeedback(HapticFeedbackConstants.LONG_PRESS, HapticFeedbackConstants.FLAG_IGNORE_VIEW_SETTING);
                } catch (Exception ignore) {};
                span.onClick(profileV2Layout ? rightValueTextView : valueTextView);
            }
        });
        if (this.multiline = multiline) {
            setMinimumHeight(dp(60));
        } else {
            rightValueTextView.setLines(1);
            rightValueTextView.setSingleLine(true);
        }
        rightValueTextView.setTextSize(TypedValue.COMPLEX_UNIT_DIP, 13);
        rightValueTextView.setGravity(LocaleController.isRTL ? Gravity.LEFT : Gravity.RIGHT);
        rightValueTextView.setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_NO);
        rightValueTextView.setEllipsize(TextUtils.TruncateAt.END);
        rightValueTextView.setPadding(0, dp(1), 0, dp(6));
        if (textMultiline) {
            addView(rightValueTextView, LayoutHelper.createFrame(LayoutHelper.MATCH_PARENT, LayoutHelper.WRAP_CONTENT, Gravity.BOTTOM | (LocaleController.isRTL ? Gravity.RIGHT : Gravity.LEFT), horizPadding, 33 - 1, horizPadding, 10 - 6));
        } else {
            addView(rightValueTextView, LayoutHelper.createFrame(LayoutHelper.MATCH_PARENT, LayoutHelper.WRAP_CONTENT, LocaleController.isRTL ? Gravity.RIGHT : Gravity.LEFT, horizPadding, 33 - 1, horizPadding, 10 - 6));
        }

        updateColors();

        imageView = new ImageView(context);
        imageView.setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_NO);
        imageView.setScaleType(ImageView.ScaleType.CENTER);
        addView(imageView, LayoutHelper.createFrameRelatively(48, 48, Gravity.END | Gravity.CENTER_VERTICAL, 0, 0, 12, 0));
    }

    /** Uses the Profile v2 order: secondary label above the primary value. */
    public void setProfileV2Layout(boolean hasSecondaryLine, boolean colored, int labelColor) {
        if (profileV2Layout && profileV2SecondaryLine == hasSecondaryLine && profileV2Colored == colored && profileV2LabelColor == labelColor) {
            reconcileProfileV2Direction();
            return;
        }
        final boolean layoutChanged = !profileV2Layout || profileV2SecondaryLine != hasSecondaryLine;
        profileV2Layout = true;
        profileV2SecondaryLine = hasSecondaryLine;
        profileV2Colored = colored;
        profileV2LabelColor = labelColor;
        if (!layoutChanged) {
            // Peer color/theme refresh doesn't need to remeasure geometry
            // unless the retained holder's layout direction actually changed.
            reconcileProfileV2Direction();
            updateColors();
            return;
        }
        profileV2DividerPaint.setColor(Color.argb(38, 255, 255, 255));
        profileV2DividerPaint.setStrokeWidth(dp(.66f));
        setMinimumHeight(dp(64));
        textView.setTextSize(TypedValue.COMPLEX_UNIT_DIP, 17);
        // iOS information-card values wrap even when the legacy detail cell
        // is single-line (e.g. a date plus age next to the birthday gift).
        configureProfileV2BodyWrap();
        valueTextView.setTextSize(TypedValue.COMPLEX_UNIT_DIP, 15);
        textView.setPadding(dp(6), 0, dp(6), 0);
        valueTextView.setPadding(0, 0, 0, 0);
        FrameLayout.LayoutParams textParams = (FrameLayout.LayoutParams) textView.getLayoutParams();
        textParams.gravity = Gravity.TOP | (LocaleController.isRTL ? Gravity.RIGHT : Gravity.LEFT);
        textParams.topMargin = dp(32);
        textParams.leftMargin = dp(10);
        textParams.rightMargin = dp(10);
        textParams.bottomMargin = dp(10);
        textView.setLayoutParams(textParams);
        FrameLayout.LayoutParams labelParams = (FrameLayout.LayoutParams) valueTextView.getLayoutParams();
        labelParams.gravity = Gravity.TOP | (LocaleController.isRTL ? Gravity.RIGHT : Gravity.LEFT);
        labelParams.topMargin = dp(11);
        labelParams.leftMargin = dp(16);
        labelParams.rightMargin = dp(16);
        labelParams.bottomMargin = 0;
        valueTextView.setLayoutParams(labelParams);
        rightValueTextView.setTextSize(TypedValue.COMPLEX_UNIT_DIP, 15);
        rightValueTextView.setPadding(0, 0, 0, 0);
        if (hasSecondaryLine) {
            valueTextView.setSingleLine(false);
            valueTextView.setMaxLines(2);
            rightValueTextView.setSingleLine(false);
            rightValueTextView.setMaxLines(2);
        }
        FrameLayout.LayoutParams trailingParams = (FrameLayout.LayoutParams) rightValueTextView.getLayoutParams();
        trailingParams.gravity = Gravity.TOP | (LocaleController.isRTL ? Gravity.LEFT : Gravity.RIGHT);
        trailingParams.topMargin = dp(11);
        trailingParams.leftMargin = dp(16);
        trailingParams.rightMargin = dp(16);
        trailingParams.bottomMargin = 0;
        rightValueTextView.setLayoutParams(trailingParams);
        profileV2DirectionInitialized = false;
        reconcileProfileV2Direction();
        imageView.setVisibility(hasImage() ? VISIBLE : GONE);
        updateColors();
    }

    private void reconcileProfileV2Direction() {
        final boolean rtl = LocaleController.isRTL;
        if (profileV2DirectionInitialized && profileV2Rtl == rtl) return;
        profileV2DirectionInitialized = true;
        profileV2Rtl = rtl;
        final int leading = rtl ? Gravity.RIGHT : Gravity.LEFT;
        final int trailing = profileV2Username ? leading : (rtl ? Gravity.LEFT : Gravity.RIGHT);
        textView.setGravity(leading);
        valueTextView.setGravity(leading);
        rightValueTextView.setGravity(trailing);
        ((FrameLayout.LayoutParams) textView.getLayoutParams()).gravity = Gravity.TOP | leading;
        ((FrameLayout.LayoutParams) valueTextView.getLayoutParams()).gravity = Gravity.TOP | leading;
        ((FrameLayout.LayoutParams) rightValueTextView.getLayoutParams()).gravity = Gravity.TOP | trailing;
        if (showMoreTextView != null) {
            showMoreTextView.setGravity(Gravity.CENTER_VERTICAL | (rtl ? Gravity.LEFT : Gravity.RIGHT));
            ((FrameLayout.LayoutParams) showMoreTextView.getLayoutParams()).gravity =
                    Gravity.TOP | (rtl ? Gravity.LEFT : Gravity.RIGHT);
        }
        configureProfileV2ImageGeometry();
        requestLayout();
    }

    private void configureProfileV2ImageGeometry() {
        final int touchSize = dp(ProfileDetailCellLayout.ACTION_TOUCH_SIZE_DP);
        final int glyphSize = dp(ProfileDetailCellLayout.ACTION_GLYPH_SIZE_DP);
        final int leadingPadding = ProfileDetailCellLayout.actionPaddingLeading(touchSize, glyphSize);
        final int trailingPadding = ProfileDetailCellLayout.actionPaddingTrailing(touchSize, glyphSize);
        final int topInset = ProfileDetailCellLayout.actionViewInset(
                dp(ProfileDetailCellLayout.ACTION_GLYPH_TOP_DP), leadingPadding);
        final int endInset = ProfileDetailCellLayout.actionViewInset(
                dp(ProfileDetailCellLayout.ACTION_GLYPH_TRAILING_DP), trailingPadding);
        final boolean rtl = LocaleController.isRTL;
        FrameLayout.LayoutParams imageParams = (FrameLayout.LayoutParams) imageView.getLayoutParams();
        imageParams.width = imageParams.height = touchSize;
        imageParams.gravity = Gravity.TOP | (rtl ? Gravity.LEFT : Gravity.RIGHT);
        imageParams.leftMargin = rtl ? endInset : 0;
        imageParams.rightMargin = rtl ? 0 : endInset;
        imageParams.topMargin = topInset;
        imageParams.bottomMargin = 0;
        imageView.setLayoutParams(imageParams);
        // Scale only the drawable to the 30dp content box, not the 48dp
        // touch/ripple/accessibility box. Align against the first line even
        // when a long username/notes row makes the rest of the card taller.
        imageView.setScaleType(ImageView.ScaleType.FIT_CENTER);
        imageView.setScaleX(1f);
        imageView.setScaleY(1f);
        imageView.setPadding(rtl ? trailingPadding : leadingPadding, leadingPadding,
                rtl ? leadingPadding : trailingPadding, trailingPadding);
        profileV2ActionTextTrailingInset = ProfileDetailCellLayout.actionTextTrailingInset(
                touchSize, endInset, dp(ProfileDetailCellLayout.ACTION_BODY_GAP_DP));
    }

    protected int processColor(int color) {
        return color;
    }

    @Override
    public boolean onTouchEvent(MotionEvent ev) {
        boolean hit = valueTextView.hit((int) ev.getX() - valueTextView.getLeft(), (int) ev.getY() - valueTextView.getTop()) != null;
        if (!hit) {
            hit = textView.hit((int) ev.getX() - textView.getLeft(), (int) ev.getY() - textView.getTop()) != null;
        }
        if (!hit && profileV2Username && rightValueTextView.getVisibility() == VISIBLE) {
            // RecyclerListView probes this method before the normal child
            // dispatch. Suppress its primary row action on an extra mention,
            // just as when that mention previously lived in the label.
            hit = rightValueTextView.hit((int) ev.getX() - rightValueTextView.getLeft(),
                    (int) ev.getY() - rightValueTextView.getTop()) != null;
        }
        if (hit) {
            return true;
        }
        return super.onTouchEvent(ev);
    }

    @Override
    protected void onMeasure(int widthMeasureSpec, int heightMeasureSpec) {
        if (!profileV2Layout) {
            super.onMeasure(
                    MeasureSpec.makeMeasureSpec(MeasureSpec.getSize(widthMeasureSpec), MeasureSpec.EXACTLY),
                    multiline ? heightMeasureSpec : MeasureSpec.makeMeasureSpec(Math.max(dp(60), getSuggestedMinimumHeight()) + (needDivider ? 1 : 0), MeasureSpec.EXACTLY)
            );
            return;
        }

        reconcileProfileV2Direction();
        final int width = MeasureSpec.getSize(widthMeasureSpec);
        final int inset = dp(16);
        final int trailingInset = hasImage() ? profileV2ActionTextTrailingInset : inset;
        final int labelWidth = Math.max(0, width - inset - trailingInset);
        final int gap = dp(3);
        final int labelTop = dp(11);
        final boolean hasExtra = profileV2Username && rightValueTextView.getVisibility() == VISIBLE;
        final boolean hasTrailingLabel = !profileV2Username && rightValueTextView.getVisibility() == VISIBLE
                && !TextUtils.isEmpty(rightValueTextView.getText());
        // Inline two labels only if both actual strings fit. Localized labels that
        // don't fit stack above the primary body; never draw over the body or QR.
        final int desiredLabelWidth = hasTrailingLabel ? (int) Math.ceil(Layout.getDesiredWidth(
                valueTextView.getText(), valueTextView.getPaint())) : 0;
        final int desiredTrailingWidth = hasTrailingLabel ? (int) Math.ceil(Layout.getDesiredWidth(
                rightValueTextView.getText(), rightValueTextView.getPaint())) : 0;
        final boolean stacked = hasTrailingLabel && ProfileDetailCellLayout.stackLabels(
                labelWidth, desiredLabelWidth, desiredTrailingWidth, dp(8));

        final FrameLayout.LayoutParams labelParams = (FrameLayout.LayoutParams) valueTextView.getLayoutParams();
        final FrameLayout.LayoutParams trailingParams = (FrameLayout.LayoutParams) rightValueTextView.getLayoutParams();
        labelParams.leftMargin = trailingParams.leftMargin = LocaleController.isRTL ? trailingInset : inset;
        labelParams.rightMargin = trailingParams.rightMargin = LocaleController.isRTL ? inset : trailingInset;
        labelParams.width = trailingParams.width = hasTrailingLabel && !stacked ? LayoutHelper.WRAP_CONTENT : LayoutHelper.MATCH_PARENT;
        labelParams.topMargin = labelTop;

        final int labelWidthSpec = MeasureSpec.makeMeasureSpec(labelWidth,
                hasTrailingLabel && !stacked ? MeasureSpec.AT_MOST : MeasureSpec.EXACTLY);
        final int unboundedHeight = MeasureSpec.makeMeasureSpec(0, MeasureSpec.UNSPECIFIED);
        valueTextView.measure(labelWidthSpec, unboundedHeight);
        int trailingHeight = 0;
        if (hasTrailingLabel) {
            rightValueTextView.measure(labelWidthSpec, unboundedHeight);
            trailingHeight = rightValueTextView.getMeasuredHeight();
        }
        final int labelHeight = valueTextView.getMeasuredHeight();
        trailingParams.topMargin = ProfileDetailCellLayout.trailingTop(labelTop, labelHeight, gap, stacked);

        final FrameLayout.LayoutParams textParams = (FrameLayout.LayoutParams) textView.getLayoutParams();
        // textView already has 6dp horizontal padding, so its outer margins
        // must be 6dp smaller than the labels' visual content insets.
        final int bodyLeadingMargin = dp(10);
        final int bodyTrailingMargin = hasImage() ? Math.max(0, trailingInset - dp(6)) : bodyLeadingMargin;
        textParams.leftMargin = LocaleController.isRTL ? bodyTrailingMargin : bodyLeadingMargin;
        textParams.rightMargin = LocaleController.isRTL ? bodyLeadingMargin : bodyTrailingMargin;
        textParams.topMargin = ProfileDetailCellLayout.bodyTop(labelTop, labelHeight,
                trailingHeight, gap, stacked);
        if (profileV2Note) textParams.height = LayoutHelper.WRAP_CONTENT;
        textView.measure(MeasureSpec.makeMeasureSpec(
                        Math.max(0, width - textParams.leftMargin - textParams.rightMargin), MeasureSpec.AT_MOST),
                unboundedHeight);

        int bodyHeight = textView.getMeasuredHeight();
        if (profileV2Note) {
            final Layout noteLayout = textView.getLayout();
            profileV2NotePreview = ProfileBioCellLayout.usePreview(
                    noteLayout != null ? noteLayout.getLineCount() : 0, profileV2NoteExpanded);
            if (profileV2NotePreview) {
                // Use the actual line bottoms of the native SpoilersTextView.
                // Retain original spans/layout rather than reconstructing strings.
                int previewHeight = noteLayout.getLineBottom(2) + textView.getCompoundPaddingTop()
                        + textView.getCompoundPaddingBottom();
                textParams.height = previewHeight;
                if (textView.getScrollY() != 0) textView.scrollTo(0, 0);
                final FrameLayout.LayoutParams moreParams =
                        (FrameLayout.LayoutParams) showMoreTextView.getLayoutParams();
                moreParams.topMargin = textParams.topMargin + previewHeight + dp(2);
                // A separate trailing footer cannot cover a link or a spoiler
                // on the last visible line. Keep the original row menu available.
                moreParams.height = dp(28);
                bodyHeight = previewHeight + dp(2) + moreParams.height;
            }
            setProfileV2NoteMoreVisible(profileV2NotePreview);
        }
        if (hasExtra) {
            // Additional public usernames are a separate, multiline body
            // line, not the small title above the primary handle.
            trailingParams.width = LayoutHelper.MATCH_PARENT;
            trailingParams.topMargin = ProfileDetailCellLayout.extraTop(textParams.topMargin, bodyHeight);
            rightValueTextView.measure(MeasureSpec.makeMeasureSpec(labelWidth, MeasureSpec.EXACTLY),
                    unboundedHeight);
            bodyHeight += rightValueTextView.getMeasuredHeight();
        }
        final int contentHeight = ProfileDetailCellLayout.rowHeight(dp(64), textParams.topMargin,
                bodyHeight, dp(10));
        super.onMeasure(MeasureSpec.makeMeasureSpec(width, MeasureSpec.EXACTLY),
                MeasureSpec.makeMeasureSpec(resolveSize(contentHeight, heightMeasureSpec), MeasureSpec.EXACTLY));
    }

    public void setNeedDivider(boolean divider) {
        if (needDivider != divider) {
            needDivider = divider;
            setWillNotDraw(!divider);
            if (!profileV2Layout) requestLayout();
            invalidate();
        }
    }

    public void setTextAndValue(CharSequence text, CharSequence value, boolean divider) {
        clearProfileV2Note();
        clearProfileV2Username();
        textView.setText(text);
        valueTextView.setText(value);
        rightValueTextView.setVisibility(View.GONE);
        setNeedDivider(divider);
    }

    public void setTextAndValue(CharSequence text, CharSequence value, CharSequence value2, boolean divider) {
        clearProfileV2Note();
        clearProfileV2Username();
        textView.setText(text);
        valueTextView.setText(value);
        rightValueTextView.setVisibility(View.VISIBLE);
        rightValueTextView.setText(value2);
        setNeedDivider(divider);
    }

    /** Note-only preview; no changes to the ordinary row or its edit/copy menu. */
    public void setProfileV2Note(CharSequence text, CharSequence label, CharSequence secondaryLabel,
                                 boolean divider, boolean expanded, Runnable onExpand) {
        if (!profileV2Layout || !profileV2SecondaryLine) {
            setTextAndValue(text, label, secondaryLabel, divider);
            return;
        }
        clearProfileV2Username();
        profileV2Note = true;
        profileV2NoteExpanded = expanded;
        profileV2NotePreview = false;
        profileV2NoteExpandAction = onExpand;
        if (showMoreTextView == null) {
            final boolean rtl = LocaleController.isRTL;
            showMoreTextView = new TextView(getContext());
            showMoreTextView.setTextSize(TypedValue.COMPLEX_UNIT_DIP, 17);
            showMoreTextView.setGravity(Gravity.CENTER_VERTICAL | (rtl ? Gravity.LEFT : Gravity.RIGHT));
            showMoreTextView.setMinWidth(dp(48));
            showMoreTextView.setSingleLine(true);
            showMoreTextView.setEllipsize(TextUtils.TruncateAt.END);
            setProfileV2NoteMoreVisible(false);
            showMoreTextView.setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_YES);
            showMoreTextView.setOnClickListener(v -> {
                if (!profileV2NotePreview) return;
                profileV2NoteExpanded = true;
                profileV2NotePreview = false;
                setProfileV2NoteMoreVisible(false);
                if (profileV2NoteExpandAction != null) profileV2NoteExpandAction.run();
                requestLayout();
            });
            setProfileV2NoteMoreVisible(false); // setOnClickListener makes the child clickable
            addView(showMoreTextView, LayoutHelper.createFrame(LayoutHelper.WRAP_CONTENT, 28,
                    Gravity.TOP | (rtl ? Gravity.LEFT : Gravity.RIGHT), 16, 0, 16, 0));
            updateColors();
        }
        setProfileV2NoteMoreVisible(false);
        showMoreTextView.setText(LocaleController.getString(org.telegram.messenger.R.string.DescriptionMore));
        textView.setText(text);
        valueTextView.setText(label);
        rightValueTextView.setVisibility(VISIBLE);
        rightValueTextView.setText(secondaryLabel);
        setNeedDivider(divider);
        requestLayout();
    }

    private void setProfileV2NoteMoreVisible(boolean visible) {
        if (showMoreTextView == null) return;
        showMoreTextView.setVisibility(visible ? VISIBLE : GONE);
        // RecyclerListView's child hit probe checks clickable bounds even for
        // GONE views, which may retain their old laid-out rectangle.
        showMoreTextView.setClickable(visible);
    }

    private void clearProfileV2Note() {
        if (!profileV2Note) return;
        profileV2Note = false;
        profileV2NoteExpanded = false;
        profileV2NotePreview = false;
        profileV2NoteExpandAction = null;
        setProfileV2NoteMoreVisible(false);
        textView.getLayoutParams().height = LayoutHelper.WRAP_CONTENT;
    }

    private void configureProfileV2BodyWrap() {
        textView.setSingleLine(false);
        textView.setMaxLines(Integer.MAX_VALUE);
        textView.setEllipsize(null);
    }

    /** Label, main handle, then optional linked additional handles (Profile V2). */
    public void setProfileV2Username(CharSequence primary, CharSequence label, CharSequence extra, boolean divider) {
        if (!profileV2Layout) {
            setTextAndValue(primary, TextUtils.isEmpty(extra) ? label : extra, divider);
            return;
        }
        clearProfileV2Note();
        if (!profileV2Username) {
            profileV2Username = true;
            configureProfileV2BodyWrap();
            rightValueTextView.setSingleLine(false);
            rightValueTextView.setMaxLines(Integer.MAX_VALUE);
            rightValueTextView.setEllipsize(null);
            profileV2DirectionInitialized = false;
            reconcileProfileV2Direction();
            updateColors();
        }
        textView.setText(primary);
        valueTextView.setText(label);
        rightValueTextView.setText(extra);
        rightValueTextView.setVisibility(TextUtils.isEmpty(extra) ? GONE : VISIBLE);
        if (TextUtils.isEmpty(extra)) rightValueTextView.setLoading(null);
        setNeedDivider(divider);
    }

    private void clearProfileV2Username() {
        if (!profileV2Username) return;
        profileV2Username = false;
        if (profileV2Layout) {
            configureProfileV2BodyWrap();
        } else {
            textView.setSingleLine(!bodyOriginallyMultiline);
            textView.setMaxLines(bodyOriginallyMultiline ? Integer.MAX_VALUE : 1);
            textView.setEllipsize(TextUtils.TruncateAt.END);
        }
        rightValueTextView.setSingleLine(!(profileV2SecondaryLine || multiline));
        rightValueTextView.setMaxLines(profileV2SecondaryLine ? 2 : multiline ? Integer.MAX_VALUE : 1);
        rightValueTextView.setEllipsize(TextUtils.TruncateAt.END);
        rightValueTextView.setLoading(null);
        rightValueTextView.setText(null);
        profileV2DirectionInitialized = false;
        reconcileProfileV2Direction();
        updateColors();
    }

    /** Include the relocated mention link in the same collectible loading state. */
    public void setProfileLinkLoading(android.text.style.CharacterStyle span) {
        textView.setLoading(span);
        valueTextView.setLoading(span);
        if (profileV2Username) rightValueTextView.setLoading(span);
    }

    public void setImage(Drawable drawable) {
        setImage(drawable, null);
    }

    public void setImage(Drawable drawable, CharSequence imageContentDescription) {
        clearProfileV2ActionImageTint();
        if (!profileV2Layout) {
            MarginLayoutParams labelParams = (MarginLayoutParams) valueTextView.getLayoutParams();
            labelParams.rightMargin = !LocaleController.isRTL && drawable != null ? dp(28 + 12 + 12 + 6) : dp(23);
        }
        imageView.setImageDrawable(drawable);
        if (profileV2Layout) {
            imageView.setVisibility(drawable == null ? GONE : VISIBLE);
        } else {
            imageView.setScaleX(1f);
            imageView.setScaleY(1f);
        }
        imageView.setFocusable(drawable != null);
        imageView.setContentDescription(imageContentDescription);
        if (drawable == null) {
            imageView.setBackground(null);
            imageView.setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_NO);
        } else {
            ThemeBind.selectorBackground(imageView, Theme.createSimpleSelectorCircleDrawable(dp(48), Color.TRANSPARENT, Theme.getColor(Theme.key_listSelector, resourcesProvider)), null, ThemeBind.of(Theme.key_listSelector), resourcesProvider);
            imageView.setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_YES);
        }
        if (profileV2Layout) {
            // Background changes can affect padding; install the geometry
            // afterwards so the ripple still occupies the whole target.
            configureProfileV2ImageGeometry();
            requestLayout();
        } else {
            final int margin = dp(23) + (drawable == null ? 0 : dp(48));
            if (LocaleController.isRTL) {
                ((MarginLayoutParams) textView.getLayoutParams()).leftMargin = margin;
            } else {
                ((MarginLayoutParams) textView.getLayoutParams()).rightMargin = margin;
            }
            textView.requestLayout();
            valueTextView.requestLayout();
        }
    }

    /** V2 QR/gift glyphs use the card's own icon ink, not action-bar ink. */
    public void setProfileV2ActionImage(Drawable drawable, CharSequence imageContentDescription) {
        setImage(profileV2Layout && drawable != null ? drawable.mutate() : drawable, imageContentDescription);
        if (profileV2Layout && drawable != null) {
            profileV2ActionImage = true;
            updateProfileV2ActionImageTint();
        }
    }

    private void clearProfileV2ActionImageTint() {
        if (!profileV2ActionImage) return;
        final Drawable previous = imageView.getDrawable();
        if (previous != null) previous.clearColorFilter();
        profileV2ActionImage = false;
        profileV2ActionTintApplied = false;
    }

    private void updateProfileV2ActionImageTint() {
        if (!profileV2ActionImage) return;
        final Drawable image = imageView.getDrawable();
        if (image == null) return;
        final int color = profileV2Colored ? Color.WHITE :
                Theme.getColor(Theme.key_windowBackgroundWhiteBlueIcon, resourcesProvider);
        if (!profileV2ActionTintApplied || color != profileV2ActionTint) {
            profileV2ActionTintApplied = true;
            profileV2ActionTint = color;
            // Tint this holder's mutated drawable. An ImageView-level filter
            // would follow future drawables and overwrite legacy filters.
            image.setColorFilter(new PorterDuffColorFilter(color, PorterDuff.Mode.SRC_IN));
            imageView.invalidate();
        }
    }

    public boolean hasImage() {
        return imageView.getDrawable() != null;
    }

    public ImageView getImageView() {
        return imageView;
    }

    public void setImageClickListener(View.OnClickListener clickListener) {
        imageView.setOnClickListener(clickListener);
        if (clickListener == null) {
            imageView.setClickable(false);
        }
    }

    public void setTextWithEmojiAndValue(CharSequence text, CharSequence value, boolean divider) {
        clearProfileV2Note();
        clearProfileV2Username();
        textView.setText(Emoji.replaceEmoji(text, textView.getPaint().getFontMetricsInt(), false));
        valueTextView.setText(value);
        rightValueTextView.setVisibility(View.GONE);
        setNeedDivider(divider);
    }

    public void setContentDescriptionValueFirst(boolean contentDescriptionValueFirst) {
        this.contentDescriptionValueFirst = contentDescriptionValueFirst;
    }

    @Override
    public void invalidate() {
        super.invalidate();
        textView.invalidate();
    }

    @Override
    protected void onDraw(Canvas canvas) {
        if (needDivider) {
            Paint paint = profileV2Colored ? profileV2DividerPaint : resourcesProvider != null ? resourcesProvider.getPaint(Theme.key_paint_divider) : Theme.dividerPaint;
            if (paint == null) paint = Theme.dividerPaint;
            if (profileV2Layout) {
                ProfileV2CardDivider.draw(canvas, profileV2DividerFillPaint, paint,
                        dp(16), getMeasuredWidth() - dp(16), getMeasuredHeight(),
                        org.telegram.messenger.AndroidUtilities.density);
            } else {
                canvas.drawLine(LocaleController.isRTL ? 0 : dp(20), getMeasuredHeight() - 1,
                        getMeasuredWidth() - (LocaleController.isRTL ? dp(20) : 0), getMeasuredHeight() - 1, paint);
            }
        }
    }

    @Override
    public void onInitializeAccessibilityNodeInfo(AccessibilityNodeInfo info) {
        super.onInitializeAccessibilityNodeInfo(info);
        final CharSequence text = textView.getText();
        final CharSequence valueText = valueTextView.getText();
        if (!TextUtils.isEmpty(text) && !TextUtils.isEmpty(valueText)) {
            final boolean labelFirst = profileV2Username || contentDescriptionValueFirst;
            CharSequence description = (labelFirst ? valueText : text) + ": " + (labelFirst ? text : valueText);
            if (profileV2Layout && rightValueTextView.getVisibility() == VISIBLE
                    && !TextUtils.isEmpty(rightValueTextView.getText())) {
                description = TextUtils.concat(description, ". ", rightValueTextView.getText());
            }
            info.setText(description);
        }
    }

    @Override
    public void updateColors() {
        textView.setLinkTextColor(processColor(Theme.getColor(Theme.key_chat_messageLinkIn, resourcesProvider)));
        textView.setTextColor(profileV2Colored ? Color.WHITE : Theme.getColor(profileV2Username
                ? Theme.key_windowBackgroundWhiteBlueText : Theme.key_windowBackgroundWhiteBlackText, resourcesProvider));
        textView.invalidate();
        valueTextView.setLinkTextColor(processColor(Theme.getColor(Theme.key_chat_messageLinkIn, resourcesProvider)));
        valueTextView.setTextColor(profileV2Colored ? profileV2LabelColor : Theme.getColor(Theme.key_windowBackgroundWhiteGrayText2, resourcesProvider));
        rightValueTextView.setTextColor(profileV2Username
                ? (profileV2Colored ? Color.WHITE : Theme.getColor(Theme.key_windowBackgroundWhiteBlackText, resourcesProvider))
                : (profileV2Colored ? profileV2LabelColor : Theme.getColor(Theme.key_windowBackgroundWhiteGrayText2, resourcesProvider)));
        if (profileV2Username) {
            rightValueTextView.setLinkTextColor(processColor(Theme.getColor(Theme.key_chat_messageLinkIn, resourcesProvider)));
        }
        if (showMoreTextView != null) {
            showMoreTextView.setTextColor(profileV2Colored ? Color.WHITE
                    : Theme.getColor(Theme.key_windowBackgroundWhiteBlueText, resourcesProvider));
        }
        updateProfileV2ActionImageTint();
        valueTextView.invalidate();
    }

    public static final class Factory extends UItem.UItemFactory<TextDetailCell> {
        static { setup(new Factory()); }

        @Override
        public TextDetailCell createView(Context context, RecyclerListView listView, int currentAccount, int classGuid, Theme.ResourcesProvider resourcesProvider) {
            return new TextDetailCell(context, 18, resourcesProvider, false, false);
        }

        @Override
        public void bindView(View view, UItem item, boolean divider, UniversalAdapter adapter, UniversalRecyclerView listView) {
            view.setId(item.id);
            ((TextDetailCell) view).setTextAndValue(item.text, item.subtext, divider);
        }

        public static UItem of(int id, CharSequence title, CharSequence value) {
            final UItem item = UItem.ofFactory(Factory.class);
            item.id = id;
            item.text = title;
            item.subtext = value;
            return item;
        }
    }
}
