package org.telegram.ui.music;

import java.util.Locale;

/** Pure Java formatters for zero-allocation clock strings and audio quality badges. */
public final class MusicFormatUtils {
    private MusicFormatUtils() {}

    public static String formatClock(long totalSeconds) {
        StringBuilder out = new StringBuilder(8);
        formatClock(totalSeconds, out);
        return out.toString();
    }

    public static void formatClock(long totalSeconds, StringBuilder out) {
        out.setLength(0);
        if (totalSeconds < 0) totalSeconds = 0;
        long hours = totalSeconds / 3600;
        long minutes = (totalSeconds % 3600) / 60;
        long seconds = totalSeconds % 60;
        if (hours > 0) {
            out.append(hours).append(':');
            if (minutes < 10) out.append('0');
            out.append(minutes).append(':');
        } else {
            out.append(minutes).append(':');
        }
        if (seconds < 10) out.append('0');
        out.append(seconds);
    }

    public static void formatRemaining(long remainingSeconds, StringBuilder out) {
        out.setLength(0);
        out.append('\u2212'); // minus sign −
        long clamped = Math.max(0, remainingSeconds);
        long hours = clamped / 3600;
        long minutes = (clamped % 3600) / 60;
        long seconds = clamped % 60;
        if (hours > 0) {
            out.append(hours).append(':');
            if (minutes < 10) out.append('0');
            out.append(minutes).append(':');
        } else {
            out.append(minutes).append(':');
        }
        if (seconds < 10) out.append('0');
        out.append(seconds);
    }

    public static String formatAudioBadge(String mimeType, String fileName, long fileSizeBytes, double durationSeconds) {
        String codec = detectCodec(mimeType, fileName);
        int kbps = 0;
        if (fileSizeBytes > 0 && durationSeconds >= 1.0) {
            kbps = (int) Math.round((fileSizeBytes * 8.0) / (durationSeconds * 1000.0));
            if (kbps < 16 || kbps > 9600) kbps = 0;
        }
        if (codec.isEmpty() && kbps == 0) return "";
        if (kbps == 0) return codec;
        if (codec.isEmpty()) return kbps + " kbps";
        return codec + " · " + kbps + " kbps";
    }

    static String detectCodec(String mimeType, String fileName) {
        String lowerName = fileName == null ? "" : fileName.toLowerCase(Locale.ROOT);
        String lowerMime = mimeType == null ? "" : mimeType.toLowerCase(Locale.ROOT);
        if (lowerName.endsWith(".flac") || lowerMime.contains("flac")) return "FLAC";
        if (lowerName.endsWith(".alac") || lowerMime.contains("alac")) return "ALAC";
        if (lowerName.endsWith(".wav") || lowerMime.contains("wav")) return "WAV";
        if (lowerName.endsWith(".opus") || lowerMime.contains("opus")) return "OPUS";
        if (lowerName.endsWith(".ogg") || lowerMime.contains("ogg")) return "OGG";
        if (lowerName.endsWith(".m4a") || lowerName.endsWith(".aac") || lowerMime.contains("mp4") || lowerMime.contains("aac")) return "AAC";
        if (lowerName.endsWith(".mp3") || lowerMime.contains("mpeg") || lowerMime.contains("mp3")) return "MP3";
        if (lowerName.endsWith(".wma") || lowerMime.contains("wma")) return "WMA";
        return "";
    }

    public static String formatTotalDuration(long totalSeconds, String hourUnit, String minUnit) {
        if (totalSeconds <= 0) return "0 " + minUnit;
        long hours = totalSeconds / 3600;
        long mins = Math.max(1, (totalSeconds % 3600 + 30) / 60);
        if (hours > 0) {
            long remMins = (totalSeconds % 3600) / 60;
            return remMins > 0 ? hours + " " + hourUnit + " " + remMins + " " + minUnit : hours + " " + hourUnit;
        }
        return mins + " " + minUnit;
    }
}
