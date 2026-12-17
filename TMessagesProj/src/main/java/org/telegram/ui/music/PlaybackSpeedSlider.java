package org.telegram.ui.music;

/** Shared by the speed slider's preview and commit. */
final class PlaybackSpeedSlider {
    private PlaybackSpeedSlider() {}

    static float speedAt(float progress) {
        return Math.round(5f + 15f * Math.max(0f, Math.min(1f, progress))) / 10f;
    }
}
