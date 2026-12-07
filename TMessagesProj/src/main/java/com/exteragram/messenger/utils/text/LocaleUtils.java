package com.exteragram.messenger.utils.text;

import android.content.Context;
import android.graphics.PorterDuff;
import android.graphics.PorterDuffColorFilter;
import android.graphics.drawable.Drawable;
import android.text.Spannable;
import android.text.SpannableString;
import android.text.SpannableStringBuilder;
import android.text.Spanned;
import android.text.TextUtils;
import android.text.style.URLSpan;
import android.view.View;

import androidx.annotation.DrawableRes;
import androidx.core.content.ContextCompat;

import org.telegram.messenger.AndroidUtilities;
import org.telegram.messenger.ApplicationLoader;
import org.telegram.messenger.LinkifyPort;
import org.telegram.messenger.LocaleController;
import org.telegram.messenger.R;
import org.telegram.ui.ActionBar.BaseFragment;
import org.telegram.ui.ActionBar.Theme;
import org.telegram.ui.Components.ColoredImageSpan;
import org.telegram.ui.Components.URLSpanNoUnderline;
import org.telegram.ui.FilterCreateActivity;

import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** Formatting helpers required by plugin descriptions and settings rows. */
public final class LocaleUtils {
    private static final Pattern MARKDOWN_LINK = Pattern.compile("\\[([^]]+?)]\\((https?://[^\\s)]+)\\)");

    private LocaleUtils() {
    }

    public static CharSequence formatWithUsernames(CharSequence text) {
        return formatWithUsernames(text, null, null);
    }

    public static CharSequence formatWithUsernames(CharSequence text, BaseFragment fragment) {
        return formatWithUsernames(text, fragment, null);
    }

    public static CharSequence formatWithUsernames(CharSequence text, BaseFragment fragment, Runnable onClick) {
        if (TextUtils.isEmpty(text)) {
            return text;
        }
        SpannableStringBuilder result = new SpannableStringBuilder(text);
        int start = -1;
        for (int i = 0; i <= text.length(); i++) {
            boolean usernameChar = i < text.length()
                    && (Character.isLetterOrDigit(text.charAt(i)) || text.charAt(i) == '_');
            if (i < text.length() && text.charAt(i) == '@' && start < 0) {
                start = i;
            } else if (start >= 0 && !usernameChar) {
                int end = i;
                if (end > start + 1) {
                    String username = text.subSequence(start, end).toString();
                    result.setSpan(new URLSpanNoUnderline("https://t.me/" + username.substring(1)) {
                        @Override
                        public void onClick(View widget) {
                            if (onClick != null) {
                                onClick.run();
                            }
                            if (fragment != null && fragment.getMessagesController() != null) {
                                fragment.getMessagesController().openByUserName(username.substring(1), fragment, 1);
                            } else {
                                super.onClick(widget);
                            }
                        }
                    }, start, end, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
                }
                start = -1;
            }
        }
        return result;
    }

    public static CharSequence formatWithHtmlURLs(CharSequence text) {
        if (TextUtils.isEmpty(text)) {
            return text;
        }
        SpannableStringBuilder result = new SpannableStringBuilder(text);
        URLSpan[] spans = result.getSpans(0, result.length(), URLSpan.class);
        for (URLSpan span : spans) {
            int start = result.getSpanStart(span);
            int end = result.getSpanEnd(span);
            String url = span.getURL();
            result.removeSpan(span);
            result.setSpan(new URLSpanNoUnderline(url), start, end, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
        }
        return result;
    }

    public static CharSequence fullyFormatText(CharSequence text) {
        return fullyFormatText(text, null, null);
    }

    public static CharSequence fullyFormatText(CharSequence text, BaseFragment fragment, Runnable onClick) {
        if (TextUtils.isEmpty(text)) {
            return text;
        }
        SpannableStringBuilder result = new SpannableStringBuilder(text);
        Matcher matcher = MARKDOWN_LINK.matcher(text);
        int offset = 0;
        while (matcher.find()) {
            int start = matcher.start() + offset;
            int end = matcher.end() + offset;
            int labelEnd = start + matcher.group(1).length();
            result.replace(start, end, matcher.group(1));
            result.setSpan(new URLSpanNoUnderline(matcher.group(2)) {
                @Override
                public void onClick(View widget) {
                    if (onClick != null) {
                        onClick.run();
                    }
                    super.onClick(widget);
                }
            }, start, labelEnd, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
            offset += matcher.group(1).length() - (matcher.end() - matcher.start());
        }
        if (LinkifyPort.WEB_URL != null) {
            Matcher urls = LinkifyPort.WEB_URL.matcher(result);
            while (urls.find()) {
                int start = urls.start();
                int end = urls.end();
                if (result.getSpans(start, end, URLSpan.class).length == 0) {
                    String url = urls.group();
                    if (!url.contains("://")) {
                        url = "https://" + url;
                    }
                    result.setSpan(new URLSpanNoUnderline(url), start, end, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
                }
            }
        }
        CharSequence withUsernames = formatWithUsernames(result, fragment, onClick);
        return AndroidUtilities.replaceTags(withUsernames);
    }

    public static CharSequence applyNewSpan(CharSequence text) {
        SpannableStringBuilder result = new SpannableStringBuilder(text == null ? "" : text);
        result.append("  d");
        FilterCreateActivity.NewSpan span = new FilterCreateActivity.NewSpan(10);
        span.setText("NEW");
        span.setTypeface(AndroidUtilities.bold());
        span.setColor(Theme.getColor(Theme.key_featuredStickers_addButton));
        result.setSpan(span, result.length() - 1, result.length(), Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
        return result;
    }

    public static SpannableStringBuilder replaceArrows(Context context, CharSequence text, @DrawableRes int icon) {
        SpannableStringBuilder result = new SpannableStringBuilder(text);
        int index = TextUtils.indexOf(result, "->");
        while (index >= 0) {
            Drawable drawable = ContextCompat.getDrawable(context, icon);
            if (drawable != null) {
                ColoredImageSpan span = new ColoredImageSpan(drawable.mutate(), ColoredImageSpan.ALIGN_CENTER);
                if (LocaleController.isRTL) {
                    span.rotate(180);
                }
                result.replace(index, index + 2, ">");
                result.setSpan(span, index, index + 1, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
            } else {
                result.replace(index, index + 2, "→");
            }
            index = TextUtils.indexOf(result, "->", index + 1);
        }
        return result;
    }

    public static Spannable createCopySpan(BaseFragment fragment) {
        SpannableString result = new SpannableString(" ");
        if (fragment == null || fragment.getParentActivity() == null) {
            return result;
        }
        Drawable icon = ContextCompat.getDrawable(fragment.getParentActivity(), R.drawable.msg_copy);
        if (icon != null) {
            icon = icon.mutate();
            icon.setColorFilter(new PorterDuffColorFilter(
                    Theme.getColor(Theme.key_undo_cancelColor, fragment.getResourceProvider()),
                    PorterDuff.Mode.SRC_IN));
            icon.setBounds(0, 0, AndroidUtilities.dp(22), AndroidUtilities.dp(22));
            result.setSpan(new android.text.style.ImageSpan(icon, android.text.style.ImageSpan.ALIGN_BOTTOM),
                    0, 1, Spannable.SPAN_EXCLUSIVE_EXCLUSIVE);
        }
        return result;
    }
}
