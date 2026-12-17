package org.telegram.ui.music;

public final class PlaybackSpeedSliderTest {
    public static void main(String[] args) {
        for (int tenth = 5; tenth <= 20; tenth++) {
            require(tenth / 10f, (tenth - 5) / 15f);
        }
        require(0.5f, -0.5f);
        require(2.0f, 1.5f);
        require(1.0f, (5.49f / 15f));
        require(1.1f, (5.51f / 15f));
        System.out.println("PlaybackSpeedSlider: 20 step, rounding and boundary checks passed");
    }

    private static void require(float expected, float progress) {
        float actual = PlaybackSpeedSlider.speedAt(progress);
        if (actual != expected) throw new AssertionError(progress + ": " + actual + " != " + expected);
    }
}
