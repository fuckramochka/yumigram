package org.telegram.messenger.yumigram.ai;

import android.text.TextUtils;

import java.util.ArrayDeque;
import java.util.List;

/** Builds a bounded, recent-first context window for one AI conversation. */
public final class AgentContextManager {
    public static final class Turn {
        public final boolean assistant;
        public final String text;

        public Turn(boolean assistant, String text) {
            this.assistant = assistant;
            this.text = text;
        }
    }

    private AgentContextManager() {}

    /**
     * Keeps the newest turns that fit, then returns them in chronological order.
     * Limits are measured in UTF-16 units because the resulting prompt is a Java string.
     */
    public static String build(List<Turn> turns, int maxTurns, int maxChars, int maxTurnChars) {
        if (turns == null || turns.isEmpty() || maxTurns <= 0 || maxChars <= 0 || maxTurnChars <= 0) return "";
        ArrayDeque<String> selected = new ArrayDeque<>();
        int used = 0;
        int count = 0;
        for (int i = turns.size() - 1; i >= 0 && count < maxTurns; i--) {
            Turn turn = turns.get(i);
            if (turn == null || TextUtils.isEmpty(turn.text)) continue;
            String text = clean(turn.text.trim());
            if (TextUtils.isEmpty(text)) continue;
            String prefix = turn.assistant ? "Yumi: " : "User: ";
            int remaining = maxChars - used - prefix.length() - 1;
            if (remaining <= 0) break;
            int allowance = Math.min(maxTurnChars, remaining);
            String bounded = truncate(text, allowance);
            if (TextUtils.isEmpty(bounded)) break;
            String formatted = prefix + bounded + '\n';
            if (formatted.length() > maxChars - used) break;
            selected.addFirst(formatted);
            used += formatted.length();
            count++;
            if (bounded.length() < text.length()) break;
        }
        StringBuilder result = new StringBuilder(used);
        for (String turn : selected) result.append(turn);
        return result.toString();
    }

    private static String clean(String text) {
        StringBuilder result = new StringBuilder(text.length());
        for (int i = 0; i < text.length();) {
            int codePoint = text.codePointAt(i);
            i += Character.charCount(codePoint);
            if (codePoint == '\n' || codePoint == '\t' || !Character.isISOControl(codePoint))
                result.appendCodePoint(codePoint);
        }
        return result.toString();
    }

    /** Truncates by code point and includes one ellipsis within the requested limit. */
    private static String truncate(String text, int maxChars) {
        if (text.length() <= maxChars) return text;
        if (maxChars <= 0) return "";
        int contentLimit = Math.max(0, maxChars - 1);
        if (contentLimit > 0 && contentLimit < text.length()
                && Character.isHighSurrogate(text.charAt(contentLimit - 1))) contentLimit--;
        return text.substring(0, contentLimit) + "…";
    }
}
