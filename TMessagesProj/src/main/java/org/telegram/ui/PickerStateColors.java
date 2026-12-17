package org.telegram.ui;

import androidx.core.graphics.ColorUtils;

/** Makes the small status copy readable without replacing the active theme's palette. */
final class PickerStateColors {
    private PickerStateColors() {}

    static int withContrast(int preferred, int primary, int background, double minimum) {
        if (ColorUtils.calculateContrast(preferred, background) >= minimum) return preferred;
        int toward = primary | 0xff000000;
        if (ColorUtils.calculateContrast(toward, background) < minimum) {
            toward = ColorUtils.calculateContrast(0xff000000, background)
                    >= ColorUtils.calculateContrast(0xffffffff, background) ? 0xff000000 : 0xffffffff;
        }
        // Contrast is monotonic along the normal theme's muted-to-primary text ramp. Keep
        // the closer end of that ramp; the tested upper bound always passes even for custom hues.
        int low = 0;
        int high = 255;
        while (high - low > 1) {
            int mid = (low + high) / 2;
            int candidate = ColorUtils.blendARGB(preferred, toward, mid / 255f);
            if (ColorUtils.calculateContrast(candidate, background) >= minimum) high = mid;
            else low = mid;
        }
        return ColorUtils.blendARGB(preferred, toward, high / 255f);
    }
}
