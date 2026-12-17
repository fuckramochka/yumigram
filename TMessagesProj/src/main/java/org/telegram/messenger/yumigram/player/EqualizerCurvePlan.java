package org.telegram.messenger.yumigram.player;

import java.util.Map;
import java.util.NavigableMap;

/** Validation for portable EQ settings; platform frequencies are millihertz. */
public final class EqualizerCurvePlan {
    private static final int MAX_MILLIHERTZ = 100_000_000;

    private EqualizerCurvePlan() {}

    public static boolean validFrequency(int millihertz) {
        return millihertz > 0 && millihertz <= MAX_MILLIHERTZ;
    }

    public static boolean validGain(int millibels) {
        return millibels >= -1500 && millibels <= 1500;
    }

    static short project(NavigableMap<Integer, Integer> bands, int frequency, int min, int max) {
        double gain = 0;
        if (validFrequency(frequency)) {
            var low = bands.floorEntry(frequency);
            var high = bands.ceilingEntry(frequency);
            if (low != null && high != null) {
                if (low.getKey().equals(high.getKey())) {
                    gain = low.getValue();
                } else {
                    double fraction = Math.log((double) frequency / low.getKey())
                            / Math.log((double) high.getKey() / low.getKey());
                    gain = low.getValue() + fraction * (high.getValue() - low.getValue());
                }
            } else {
                var nearest = low != null ? low : high;
                // Preserve a slightly shifted edge; fade to neutral one octave outside
                // the saved range instead of applying an isolated band to the whole device.
                if (nearest != null) {
                    double octaves = Math.abs(Math.log((double) frequency / nearest.getKey()) / Math.log(2));
                    gain = nearest.getValue() * Math.max(0, 1 - octaves);
                }
            }
        }
        return (short) Math.max(min, Math.min(max, Math.round(gain)));
    }

    static int presetIndex(String name, String[] presets, Map<Integer, Integer> saved, int[] frequencies) {
        if (name == null || name.isEmpty() || saved.size() != frequencies.length) return -1;
        for (int frequency : frequencies) if (!saved.containsKey(frequency)) return -1;
        int match = -1;
        for (int i = 0; i < presets.length; i++) if (name.equals(presets[i])) {
            if (match != -1) return -1; // ambiguous platform labels are not a portable preset
            match = i;
        }
        return match;
    }
}
