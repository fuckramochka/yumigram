package org.telegram.ui.music;

import java.util.ArrayList;
import java.util.Collections;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

public final class LrcParser {
    private static final Pattern TIME = Pattern.compile("\\[(\\d{1,4}):([0-5]\\d)(?:[.:](\\d{1,3}))?\\]");
    private static final Pattern OFFSET = Pattern.compile("(?i)\\[offset:([+-]?\\d{1,8})\\]");
    public static final class Line {
        public final long ms;
        public final String text;
        Line(long ms, String text) {
            this.ms = ms;
            this.text = text;
        }
    }

    public static ArrayList<Line> parse(String input) {
        ArrayList<Line> result = new ArrayList<>();
        if (input == null) return result;
        Matcher offset = OFFSET.matcher(input);
        long shift = offset.find() ? Long.parseLong(offset.group(1)) : 0;
        for (String row : input.split("\\r?\\n")) {
            Matcher time = TIME.matcher(row);
            String words = time.replaceAll("").trim();
            if (words.isEmpty()) continue;
            time.reset();
            while (time.find()) {
                String fraction = time.group(3);
                long ms = Long.parseLong(time.group(1)) * 60000 + Long.parseLong(time.group(2)) * 1000;
                if (fraction != null) ms += Integer.parseInt((fraction + "00").substring(0, 3));
                if (result.size() >= 5000) return new ArrayList<>();
                result.add(new Line(Math.max(0, ms - shift), words));
            }
        }
        Collections.sort(result, (a,b) -> Long.compare(a.ms, b.ms));
        return result;
    }

    public static int active(ArrayList<Line> lines, long ms) {
        int low = 0, high = lines.size();
        while (low < high) {
            int mid = (low + high) >>> 1;
            if (lines.get(mid).ms <= ms) low = mid + 1;
            else high = mid;
        }
        return low - 1;
    }
}
