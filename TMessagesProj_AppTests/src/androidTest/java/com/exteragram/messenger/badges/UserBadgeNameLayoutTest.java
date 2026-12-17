package com.exteragram.messenger.badges;

import android.graphics.Paint;
import android.text.Layout;
import android.text.SpannableStringBuilder;
import android.text.Spanned;
import android.text.StaticLayout;
import android.text.TextDirectionHeuristics;
import android.text.TextPaint;
import android.text.TextUtils;
import android.view.View;

import org.junit.Test;

import java.lang.reflect.Constructor;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

public class UserBadgeNameLayoutTest {
    @Test
    public void tightlyEllipsizedNameKeepsTextInsteadOfAnOrphanBadge() throws Exception {
        String[] names = {"Alexandria Park", "الاسم العربي الطويل", "👩‍👩‍👧‍👦 Sofia 🌙"};
        Constructor<UserBadgeSpan> constructor =
                UserBadgeSpan.class.getDeclaredConstructor(View.class, long.class, int.class);
        constructor.setAccessible(true);
        assertWidthBoundaries(constructor.newInstance(null, 0L, 1));
        for (int i = 0; i < names.length; i++) {
            boolean rtl = i == 1;
            UserBadgeSpan badge = constructor.newInstance(null, 0L, 2);
            TextPaint paint = new TextPaint(Paint.ANTI_ALIAS_FLAG);
            paint.setTextSize(badge.height(paint) * (i == 2 ? 1.5f : 1f));
            String name = names[i];
            SpannableStringBuilder marked = new SpannableStringBuilder(name).append('\ufffc');
            marked.setSpan(badge, name.length(), marked.length(), Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
            int narrow = badge.getSize(paint, marked, name.length(), marked.length(), null)
                    + Math.max(1, (int) (paint.measureText("…") * .25f));

            CharSequence plain = TextUtils.ellipsize(name, paint, narrow, TextUtils.TruncateAt.END);
            CharSequence actual = UserBadgeSpan.ellipsize(marked, paint, narrow);
            assertEquals(name, plain.toString(), actual.toString());
            assertEquals(name, 0, badgeCount(actual));

            int wide = (int) Math.ceil(StaticLayout.getDesiredWidth(marked, paint)) + 1;
            CharSequence kept = UserBadgeSpan.ellipsize(marked, paint, wide);
            assertEquals(name, 1, badgeCount(kept));
            StaticLayout layout = StaticLayout.Builder.obtain(kept, 0, kept.length(), paint, wide)
                    .setTextDirection(rtl ? TextDirectionHeuristics.FIRSTSTRONG_RTL
                            : TextDirectionHeuristics.FIRSTSTRONG_LTR)
                    .setEllipsize(TextUtils.TruncateAt.END)
                    .setMaxLines(2)
                    .build();
            assertEquals(1, layout.getLineCount());
            assertEquals(0, layout.getEllipsisCount(0));
            assertTrue(layout.getLineBaseline(0) > 0);
            assertTrue(UserBadgeSpan.hasVisibleNameOnFirstLine(layout));

            String noName = "\u200f\u2026 ";
            StaticLayout empty = StaticLayout.Builder.obtain(noName, 0, noName.length(), paint, wide)
                    .setTextDirection(rtl ? TextDirectionHeuristics.FIRSTSTRONG_RTL
                            : TextDirectionHeuristics.FIRSTSTRONG_LTR).build();
            assertFalse(UserBadgeSpan.hasVisibleNameOnFirstLine(empty));
        }
    }

    private static void assertWidthBoundaries(UserBadgeSpan badge) {
        TextPaint paint = new TextPaint(Paint.ANTI_ALIAS_FLAG);
        paint.setTextSize(13f);
        String name = "Very Long Forwarded Sender Name";
        SpannableStringBuilder marked = new SpannableStringBuilder(name).append('\ufffc');
        marked.setSpan(badge, name.length(), marked.length(), Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
        int badgeWidth = badge.getSize(paint, marked, name.length(), marked.length(), null);
        int ellipsisWidth = (int) Math.ceil(paint.measureText("…"));
        for (int width : new int[]{badgeWidth - 1, badgeWidth + 1, badgeWidth + ellipsisWidth}) {
            CharSequence plain = TextUtils.ellipsize(name, paint, width, TextUtils.TruncateAt.END);
            CharSequence actual = UserBadgeSpan.ellipsize(marked, paint, width);
            assertEquals(plain.toString(), actual.toString());
            assertEquals(0, badgeCount(actual));
            assertTrue(Layout.getDesiredWidth(actual, paint) <= width);
        }
        int enough = badgeWidth + (int) Math.ceil(paint.measureText("Very…")) + 1;
        CharSequence shortened = UserBadgeSpan.ellipsize(marked, paint, enough);
        assertTrue(shortened.length() > 1 && shortened.length() < marked.length());
        assertEquals(1, badgeCount(shortened));
        assertTrue(Layout.getDesiredWidth(shortened, paint) <= enough);

        int fullWidth = (int) Math.ceil(Layout.getDesiredWidth(marked, paint));
        CharSequence full = UserBadgeSpan.ellipsize(marked, paint, fullWidth);
        assertEquals(marked.toString(), full.toString());
        assertEquals(1, badgeCount(full));
    }

    private static int badgeCount(CharSequence text) {
        return text instanceof Spanned
                ? ((Spanned) text).getSpans(0, text.length(), UserBadgeSpan.class).length : 0;
    }
}
