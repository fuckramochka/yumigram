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
import android.graphics.drawable.Drawable;
import android.text.TextUtils;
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
    private final TextView showMoreTextView = null;
    private final ImageView imageView;
    private boolean needDivider;
    private boolean contentDescriptionValueFirst;
    private boolean multiline;
    private boolean profileV2Layout;
    private boolean profileV2Colored;
    private boolean profileV2SecondaryLine;
    private int profileV2LabelColor;
    private final Paint profileV2DividerPaint = new Paint(Paint.ANTI_ALIAS_FLAG);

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

        textView = new SpoilersTextView(context, resourcesProvider);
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
                span.onClick(valueTextView);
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
        if (profileV2Layout && profileV2SecondaryLine == hasSecondaryLine && profileV2Colored == colored && profileV2LabelColor == labelColor) return;
        profileV2Layout = true;
        profileV2SecondaryLine = hasSecondaryLine;
        profileV2Colored = colored;
        profileV2LabelColor = labelColor;
        profileV2DividerPaint.setColor(Color.argb(38, 255, 255, 255));
        profileV2DividerPaint.setStrokeWidth(dp(.66f));
        setMinimumHeight(dp(64));
        textView.setTextSize(TypedValue.COMPLEX_UNIT_DIP, 17);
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
        FrameLayout.LayoutParams rightParams = (FrameLayout.LayoutParams) rightValueTextView.getLayoutParams();
        rightParams.gravity = Gravity.TOP | (LocaleController.isRTL ? Gravity.LEFT : Gravity.RIGHT);
        rightParams.topMargin = dp(11);
        rightParams.leftMargin = dp(16);
        rightParams.rightMargin = dp(16);
        rightParams.bottomMargin = 0;
        rightValueTextView.setLayoutParams(rightParams);
        if (imageView != null) {
            FrameLayout.LayoutParams imageParams = (FrameLayout.LayoutParams) imageView.getLayoutParams();
            imageParams.width = dp(42);
            imageParams.height = dp(42);
            imageParams.gravity = Gravity.TOP | Gravity.END;
            imageParams.topMargin = dp(9);
            imageParams.rightMargin = dp(6);
            imageView.setLayoutParams(imageParams);
        }
        updateColors();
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
        if (hit) {
            return true;
        }
        return super.onTouchEvent(ev);
    }

    @Override
    protected void onMeasure(int widthMeasureSpec, int heightMeasureSpec) {
        super.onMeasure(
            MeasureSpec.makeMeasureSpec(MeasureSpec.getSize(widthMeasureSpec), MeasureSpec.EXACTLY),
            multiline ? heightMeasureSpec : MeasureSpec.makeMeasureSpec(Math.max(dp(60), getSuggestedMinimumHeight()) + (needDivider ? 1 : 0), MeasureSpec.EXACTLY)
        );
        if (profileV2Layout) {
            FrameLayout.LayoutParams textParams = (FrameLayout.LayoutParams) textView.getLayoutParams();
            int top = dp(11) + valueTextView.getMeasuredHeight() + dp(3);
            if (textParams.topMargin != top || !multiline) {
                textParams.topMargin = top;
                super.onMeasure(
                    MeasureSpec.makeMeasureSpec(MeasureSpec.getSize(widthMeasureSpec), MeasureSpec.EXACTLY),
                    multiline ? heightMeasureSpec : MeasureSpec.makeMeasureSpec(Math.max(dp(64), top + textView.getMeasuredHeight() + dp(10)) + (needDivider ? 1 : 0), MeasureSpec.EXACTLY)
                );
            }
        }
    }

    public void setNeedDivider(boolean divider) {
        if (needDivider != divider) {
            needDivider = divider;
            setWillNotDraw(!divider);
            requestLayout();
            invalidate();
        }
    }

    public void setTextAndValue(CharSequence text, CharSequence value, boolean divider) {
        textView.setText(text);
        valueTextView.setText(value);
        rightValueTextView.setVisibility(View.GONE);
        setNeedDivider(divider);
    }

    public void setTextAndValue(CharSequence text, CharSequence value, CharSequence value2, boolean divider) {
        textView.setText(text);
        valueTextView.setText(value);
        rightValueTextView.setVisibility(View.VISIBLE);
        rightValueTextView.setText(value2);
        setNeedDivider(divider);
    }

    public void setImage(Drawable drawable) {
        setImage(drawable, null);
    }

    public void setImage(Drawable drawable, CharSequence imageContentDescription) {
        MarginLayoutParams labelParams = (MarginLayoutParams) valueTextView.getLayoutParams();
        if (profileV2Layout) {
            final int inset = dp(16);
            final int trailing = dp(drawable == null ? 16 : 64);
            labelParams.leftMargin = LocaleController.isRTL ? trailing : inset;
            labelParams.rightMargin = LocaleController.isRTL ? inset : trailing;
        } else {
            labelParams.rightMargin = !LocaleController.isRTL && drawable != null ? dp(28 + 12 + 12 + 6) : dp(23);
        }
        imageView.setImageDrawable(drawable);
        final boolean qrCode = imageContentDescription != null && imageContentDescription.toString().equals(LocaleController.getString(org.telegram.messenger.R.string.GetQRCode));
        imageView.setScaleX(profileV2Layout && qrCode ? 1.25f : 1f);
        imageView.setScaleY(profileV2Layout && qrCode ? 1.25f : 1f);
        imageView.setFocusable(drawable != null);
        imageView.setContentDescription(imageContentDescription);
        if (drawable == null) {
            imageView.setBackground(null);
            imageView.setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_NO);
        } else {
            ThemeBind.selectorBackground(imageView, Theme.createSimpleSelectorCircleDrawable(dp(48), Color.TRANSPARENT, Theme.getColor(Theme.key_listSelector, resourcesProvider)), null, ThemeBind.of(Theme.key_listSelector), resourcesProvider);
            imageView.setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_YES);
        }
        int margin = dp(profileV2Layout ? 10 : 23) + (drawable == null ? 0 : dp(48));
        if (LocaleController.isRTL) {
            ((MarginLayoutParams) textView.getLayoutParams()).leftMargin = margin;
        } else {
            ((MarginLayoutParams) textView.getLayoutParams()).rightMargin = margin;
        }
        textView.requestLayout();
        valueTextView.requestLayout();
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
            canvas.drawLine(
                profileV2Layout ? dp(16) : (LocaleController.isRTL ? 0 : dp(20)),
                getMeasuredHeight() - 1,
                getMeasuredWidth() - (profileV2Layout ? dp(16) : (LocaleController.isRTL ? dp(20) : 0)),
                getMeasuredHeight() - 1,
                paint
            );
        }
    }

    @Override
    public void onInitializeAccessibilityNodeInfo(AccessibilityNodeInfo info) {
        super.onInitializeAccessibilityNodeInfo(info);
        final CharSequence text = textView.getText();
        final CharSequence valueText = valueTextView.getText();
        if (!TextUtils.isEmpty(text) && !TextUtils.isEmpty(valueText)) {
            info.setText((contentDescriptionValueFirst ? valueText : text) + ": " + (contentDescriptionValueFirst ? text : valueText));
        }
    }

    @Override
    public void updateColors() {
        textView.setLinkTextColor(processColor(Theme.getColor(Theme.key_chat_messageLinkIn, resourcesProvider)));
        textView.setTextColor(profileV2Colored ? Color.WHITE : Theme.getColor(Theme.key_windowBackgroundWhiteBlackText, resourcesProvider));
        textView.invalidate();
        valueTextView.setLinkTextColor(processColor(Theme.getColor(Theme.key_chat_messageLinkIn, resourcesProvider)));
        valueTextView.setTextColor(profileV2Colored ? profileV2LabelColor : Theme.getColor(Theme.key_windowBackgroundWhiteGrayText2, resourcesProvider));
        rightValueTextView.setTextColor(profileV2Colored ? profileV2LabelColor : Theme.getColor(Theme.key_windowBackgroundWhiteGrayText2, resourcesProvider));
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
