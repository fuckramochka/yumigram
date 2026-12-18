package org.telegram.ui.music;

import android.content.Context;
import android.view.Gravity;
import android.view.View;
import android.widget.FrameLayout;
import android.widget.LinearLayout;

/** The captions, not the decorative indicator, determine the dock's height. */
final class YumiMusicDockLayout extends FrameLayout {
    private final View indicator;
    private final LinearLayout row;
    private final int minimumTabHeight;

    YumiMusicDockLayout(Context context, int padding, int minimumTabHeight, int indicatorWidth) {
        super(context);
        this.minimumTabHeight = minimumTabHeight;
        setPadding(padding, padding, padding, padding);

        // An empty FrameLayout has no intrinsic height in the first, AT_MOST
        // measurement. MATCH_PARENT fills the content height once the row fits.
        indicator = new FrameLayout(context);
        indicator.setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_NO);
        addView(indicator, new LayoutParams(indicatorWidth, LayoutParams.MATCH_PARENT,
                Gravity.START | Gravity.CENTER_VERTICAL));

        row = new LinearLayout(context);
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.setMinimumHeight(minimumTabHeight);
        addView(row, new LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT));
    }

    View getIndicator() {
        return indicator;
    }

    void addTab(YumiMusicDockTab tab) {
        tab.setMinimumHeight(minimumTabHeight);
        row.addView(tab, new LinearLayout.LayoutParams(0, LayoutParams.MATCH_PARENT, 1f));
    }
}
