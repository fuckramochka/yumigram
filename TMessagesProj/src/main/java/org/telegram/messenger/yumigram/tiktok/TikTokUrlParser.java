package org.telegram.messenger.yumigram.tiktok;

import java.net.URI;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** Pure Java TikTok media URL recognizer, caption splitter, and album chunker. */
public final class TikTokUrlParser {
    private static final Set<String> ALLOWED_HOSTS = new HashSet<>(Arrays.asList(
            "tiktok.com", "www.tiktok.com", "m.tiktok.com", "vm.tiktok.com", "vt.tiktok.com"
    ));

    private static final Pattern URL_FINDER = Pattern.compile(
            "(?i)(https?://(?:(?:www|m|vm|vt)\\.)?tiktok\\.com/[^\\s<>\"'\\)\\]]+)"
    );

    private static final Pattern CANONICAL_MEDIA_PATH = Pattern.compile(
            "^/(?:@[^/]+/(?:video|photo)/(\\d+)|v/(\\d+)(?:\\.html)?|t/([A-Za-z0-9_-]+)/?|embed/v\\d+/(\\d+))(?:/.*)?$"
    );

    private static final Pattern SHORT_HOST_PATH = Pattern.compile(
            "^/([A-Za-z0-9_-]{5,32})/?$"
    );

    public static final class Extraction {
        public final String url;
        public final String remainingText;

        public Extraction(String url, String remainingText) {
            this.url = url;
            this.remainingText = remainingText;
        }
    }

    private TikTokUrlParser() {}

    public static boolean isAllowedHost(String host) {
        if (host == null) return false;
        return ALLOWED_HOSTS.contains(host.toLowerCase(Locale.ROOT));
    }

    public static boolean isMediaUrl(String rawUrl) {
        if (rawUrl == null) return false;
        String trimmed = stripTrailingPunctuation(rawUrl.trim());
        try {
            URI uri = URI.create(trimmed);
            String scheme = uri.getScheme();
            if (scheme == null || (!scheme.equalsIgnoreCase("https") && !scheme.equalsIgnoreCase("http"))) {
                return false;
            }
            String host = uri.getHost();
            if (!isAllowedHost(host)) return false;
            String path = uri.getPath();
            if (path == null || path.isEmpty() || "/".equals(path)) return false;
            String lowerHost = host.toLowerCase(Locale.ROOT);
            if ("vm.tiktok.com".equals(lowerHost) || "vt.tiktok.com".equals(lowerHost)) {
                return SHORT_HOST_PATH.matcher(path).matches();
            }
            return CANONICAL_MEDIA_PATH.matcher(path).matches();
        } catch (Exception ignored) {
            return false;
        }
    }

    public static String normalizeUrl(String rawUrl) {
        if (rawUrl == null) return null;
        String cleaned = stripTrailingPunctuation(rawUrl.trim());
        if (!isMediaUrl(cleaned)) return null;
        if (cleaned.regionMatches(true, 0, "http://", 0, 7)) {
            cleaned = "https://" + cleaned.substring(7);
        }
        return cleaned;
    }

    /** Extracts a stable cache key (numeric video/photo ID when known, otherwise normalized URL without query). */
    public static String cacheKey(String rawUrl) {
        String norm = normalizeUrl(rawUrl);
        if (norm == null) return "";
        try {
            URI uri = URI.create(norm);
            String host = uri.getHost().toLowerCase(Locale.ROOT);
            String path = uri.getPath();
            Matcher m = CANONICAL_MEDIA_PATH.matcher(path);
            if (m.matches()) {
                for (int g = 1; g <= 4; g++) {
                    if (m.group(g) != null) return (g == 3 ? "t_" : "id_") + m.group(g);
                }
            }
            Matcher sm = SHORT_HOST_PATH.matcher(path);
            if (sm.matches()) {
                return host.substring(0, 2) + "_" + sm.group(1);
            }
            return host + path;
        } catch (Exception e) {
            return norm;
        }
    }

    /** Finds the first TikTok media URL inside composer text and returns the remaining text as caption. */
    public static Extraction extractFromText(CharSequence input) {
        if (input == null) return null;
        String text = input.toString();
        Matcher matcher = URL_FINDER.matcher(text);
        while (matcher.find()) {
            String rawMatch = matcher.group(1);
            String cleanUrl = stripTrailingPunctuation(rawMatch);
            if (isMediaUrl(cleanUrl)) {
                int start = matcher.start(1);
                int end = start + cleanUrl.length();
                String before = text.substring(0, start);
                String after = text.substring(end);
                if (before.trim().isEmpty() && stripTrailingPunctuation(after.trim()).isEmpty()) {
                    after = "";
                }
                String remaining = (before + " " + after)
                        .replaceAll("[ \\t]{2,}", " ")
                        .replaceAll("\\n{3,}", "\n\n")
                        .trim();
                return new Extraction(normalizeUrl(cleanUrl), remaining);
            }
        }
        return null;
    }

    /** Splits photo carousels into Telegram-compliant albums (max 10 items per grouped album). */
    public static <T> List<List<T>> chunkForTelegramAlbums(List<T> items, int maxPerAlbum) {
        List<List<T>> result = new ArrayList<>();
        if (items == null || items.isEmpty()) return result;
        int limit = Math.max(1, Math.min(10, maxPerAlbum));
        for (int i = 0; i < items.size(); i += limit) {
            result.add(new ArrayList<>(items.subList(i, Math.min(items.size(), i + limit))));
        }
        return result;
    }

    private static String stripTrailingPunctuation(String s) {
        int end = s.length();
        while (end > 0) {
            char c = s.charAt(end - 1);
            if (c == '.' || c == ',' || c == '!' || c == '?' || c == ';' || c == ':' || c == ')' || c == ']') {
                end--;
            } else {
                break;
            }
        }
        return s.substring(0, end);
    }
}
