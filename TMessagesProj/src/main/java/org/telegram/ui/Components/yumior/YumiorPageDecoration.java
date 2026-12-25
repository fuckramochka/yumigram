package org.telegram.ui.Components.yumior;

import android.content.Context;
import android.graphics.drawable.ColorDrawable;
import android.graphics.drawable.LayerDrawable;
import android.view.View;

import org.telegram.ui.ActionBar.Theme;
import org.telegram.ui.ActionBar.ThemeBind;
import org.telegram.ui.Components.UItem;
import org.telegram.ui.Components.UniversalRecyclerView;

import java.util.ArrayList;

/** Settings-local, non-interactive visual seam. Keep one view per fragment across adapter updates. */
public final class YumiorPageDecoration {
    private SeamView seam;

    /** Drop only visual card decoration; adapter section/reorder semantics remain independent. */
    public static void flatten(UniversalRecyclerView listView) {
        if (listView == null || listView.adapter == null) return;
        listView.disableSections();
        listView.adapter.setApplyBackground(false);
        Theme.ResourcesProvider scoped = listView.adapter.getYumiTideControlsProvider();
        ThemeBind.backgroundColor(listView, Theme.key_windowBackgroundGray, scoped);
        ThemeBind.listSelectorColor(listView, Theme.key_settings_listSelector, scoped);
    }

    /** Only a caller's explicitly enabled native settings adapter may supply TIDE dialog colors. */
    public static Theme.ResourcesProvider providerFor(UniversalRecyclerView listView, Theme.ResourcesProvider fallback) {
        Theme.ResourcesProvider provider = listView == null || listView.adapter == null
                ? null : listView.adapter.getYumiTideControlsProvider();
        return provider instanceof YumiorControls ? provider : fallback;
    }

    public void addTo(ArrayList<UItem> items, Context context, Theme.ResourcesProvider provider) {
        if (context == null) return;
        if (seam == null || seam.getContext() != context || seam.provider != provider) {
            seam = new SeamView(context, provider);
        } else {
            seam.updateColors();
        }
        items.add(UItem.asCustomShadow(seam, YumiorTokens.DETAIL_SEAM_DP).setEnabled(false));
    }

    private static final class SeamView extends View implements Theme.Colorable {
        private final Theme.ResourcesProvider provider;
        private int lastSurface, lastHero, lastSeam, lastAccent;
        private boolean lastRtl;
        private boolean colorsBound;

        SeamView(Context context, Theme.ResourcesProvider provider) {
            super(context);
            this.provider = provider;
            setFocusable(false);
            setClickable(false);
            setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_NO_HIDE_DESCENDANTS);
            updateColors();
        }

        @Override public void onRtlPropertiesChanged(int layoutDirection) {
            super.onRtlPropertiesChanged(layoutDirection);
            updateColors();
        }

        @Override public void updateColors() {
            final boolean rtl = YumiorStyle.isRtl(this);
            YumiorTokens tokens = YumiorTokens.resolve(provider);
            if (colorsBound && lastSurface == tokens.surface && lastHero == tokens.hero
                    && lastSeam == tokens.seam && lastAccent == tokens.accent && lastRtl == rtl) return;
            colorsBound = true;
            lastSurface = tokens.surface;
            lastHero = tokens.hero;
            lastSeam = tokens.seam;
            lastAccent = tokens.accent;
            lastRtl = rtl;
            setBackground(new LayerDrawable(new android.graphics.drawable.Drawable[] {
                new ColorDrawable(tokens.surface),
                YumiorStyle.seam(tokens, YumiorGeometry.DETAIL, rtl)
            }));
        }
    }
}
