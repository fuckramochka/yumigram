package org.telegram.messenger.yumigram.player;

import java.util.Map;
import java.util.TreeMap;

public final class EqualizerCurvePlanTest {
    private static void require(boolean condition, String scenario) {
        if (!condition) throw new AssertionError(scenario);
    }

    public static void main(String[] args) {
        // Android's documented center frequencies are mHz; these are 60 Hz to 14 kHz.
        int[] android = {60_000, 230_000, 910_000, 3_600_000, 14_000_000};
        int[] gains = {400, 100, -300, 250, 600};
        var saved = new TreeMap<Integer, Integer>();
        for (int i = 0; i < android.length; i++) {
            require(EqualizerCurvePlan.validFrequency(android[i]), "normal band rejected: " + android[i]);
            if (EqualizerCurvePlan.validGain(gains[i])) saved.put(android[i], gains[i]);
        }
        require(saved.size() == android.length, "high bands missing from backup");
        for (int i = 0; i < android.length; i++)
            require(EqualizerCurvePlan.project(saved, android[i], -1500, 1500) == gains[i], "session lost exact band");

        var octave = new TreeMap<>(Map.of(1_000_000, -600, 4_000_000, 600));
        require(EqualizerCurvePlan.project(octave, 2_000_000, -1500, 1500) == 0, "interpolation is not on log-frequency axis");
        require(EqualizerCurvePlan.project(octave, 4_000_000, -200, 200) == 200, "clamp to renderer range");
        require(EqualizerCurvePlan.project(octave, 1_000_000, -200, 200) == -200, "negative clamp");
        require(EqualizerCurvePlan.project(octave, 6_000_000, -1500, 1500) == 249, "shifted outer band should taper");
        require(EqualizerCurvePlan.project(octave, 8_000_000, -1500, 1500) == 0, "no distant boost");
        require(EqualizerCurvePlan.project(new TreeMap<>(), 3_600_000, -1500, 1500) == 0, "neutral reset");
        require(!EqualizerCurvePlan.validFrequency(0) && !EqualizerCurvePlan.validFrequency(Integer.MAX_VALUE),
                "bad frequencies accepted");
        require(!EqualizerCurvePlan.validGain(1501) && !EqualizerCurvePlan.validGain(-1501), "bad gains accepted");

        require(EqualizerCurvePlan.presetIndex("Jazz", new String[]{"Flat", "Rock", "Jazz"}, saved, android) == 2,
                "preset moved to another index");
        require(EqualizerCurvePlan.presetIndex("Jazz", new String[]{"Flat", "Jazz"}, saved,
                new int[]{60_000, 230_000, 910_000, 3_600_000, 16_000_000}) == -1,
                "projected frequencies cannot keep a native preset stamp");
        require(EqualizerCurvePlan.presetIndex("Jazz", new String[]{"Jazz", "Jazz"}, saved, android) == -1,
                "duplicate preset label must not guess");
        require(EqualizerCurvePlan.presetIndex(null, new String[]{"Rock", "Jazz"}, saved, android) == -1,
                "legacy index without stable identity falls back to custom, retaining gains");
        System.out.println("EqualizerCurvePlan: 23 fake-band and preset assertions passed");
    }
}
