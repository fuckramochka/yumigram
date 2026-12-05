package org.telegram.ui;

import android.content.Context;
import android.view.View;

import org.telegram.messenger.R;
import org.telegram.messenger.yumigram.YumiConfig;
import org.telegram.messenger.yumigram.style.InterfaceStyle;
import org.telegram.messenger.yumigram.style.UiStyleManager;
import org.telegram.messenger.yumigram.util.YumiLocale;
import org.telegram.ui.Components.CubicBezierInterpolator;
import org.telegram.ui.Components.RecyclerListView;
import org.telegram.ui.Components.UItem;
import org.telegram.ui.Components.UniversalAdapter;
import org.telegram.ui.Components.UniversalFragment;

import java.util.ArrayList;

/**
 * Dedicated settings screen for Yumigram Interface & Spotify Player.
 * Features dynamic expanding/collapsing of player options.
 */
public class YumiInterfaceSettingsActivity extends UniversalFragment {

    private static final int ID_SPOTIFY_PLAYER = 1;
    private static final int ID_SPOTIFY_DYNAMIC_COLOR = 2;
    private static final int ID_ENHANCED_PLAYER = 3;
    private static final int ID_EQUALIZER = 4;

    private static final int ID_HIDE_STORIES = 10;
    private static final int ID_HIDE_SPONSORED = 11;
    private static final int ID_CONFIRM_VOICE_CALL = 12;
    private static final int ID_PROFILE_V2 = 13;

    private static final int ID_STYLE_MD3 = 20;
    private static final int ID_STYLE_GLASS = 21;
    private static final int ID_STYLE_YUMI = 22;
    private static final int ID_STYLE_STANDARD = 23;

    @Override
    protected CharSequence getTitle() {
        return YumiLocale.getString(R.string.YumiMenuInterface);
    }

    @Override
    protected boolean useSimpleActionBar() {
        return true;
    }

    @Override
    public View createView(Context context) {
        setHasOwnBackground(true);
        fragmentView = super.createView(context);
        listView.setSections();
        listView.setSectionsDrawBackground(true);
        return fragmentView;
    }

    @Override
    protected RecyclerListView getListViewForSimpleGlass() {
        return listView;
    }

    @Override
    public boolean isSupportEdgeToEdge() {
        return true;
    }

    @Override
    protected void fillItems(ArrayList<UItem> items, UniversalAdapter adapter) {
        // --- 0. Interface style ---
        InterfaceStyle currentStyle = UiStyleManager.getCurrent();
        items.add(UItem.asHeader(YumiLocale.getString(R.string.YumiStyleTitle)));
        items.add(radioStyle(ID_STYLE_MD3, InterfaceStyle.MD3_PIXEL, R.string.YumiStyleMd3Pixel, currentStyle));
        items.add(radioStyle(ID_STYLE_GLASS, InterfaceStyle.LIQUID_GLASS_IOS, R.string.YumiStyleLiquidGlass, currentStyle));
        items.add(radioStyle(ID_STYLE_YUMI, InterfaceStyle.YUMI, R.string.YumiStyleYumi, currentStyle));
        items.add(radioStyle(ID_STYLE_STANDARD, InterfaceStyle.STANDARD_TELEGRAM, R.string.YumiStyleStandard, currentStyle));
        items.add(UItem.asShadow(YumiLocale.getString(R.string.YumiStyleInfo)));

        // --- 1. Spotify Player Section ---
        boolean spotifyEnabled = YumiConfig.isSpotifyPlayerEnabled();
        items.add(UItem.asHeader(YumiLocale.getString(R.string.YumiSpotifyPlayer)));
        items.add(UItem.asCheck(ID_SPOTIFY_PLAYER, YumiLocale.getString(R.string.YumiSpotifyPlayer)).setChecked(spotifyEnabled));

        if (spotifyEnabled) {
            items.add(UItem.asCheck(ID_SPOTIFY_DYNAMIC_COLOR, YumiLocale.getString(R.string.YumiSpotifyDynamicColor)).setChecked(YumiConfig.isSpotifyDynamicColorEnabled()));
            items.add(UItem.asCheck(ID_ENHANCED_PLAYER, YumiLocale.getString(R.string.YumiEnhancedPlayer)).setChecked(YumiConfig.isEnhancedPlayerEnabled()));
            items.add(UItem.asCheck(ID_EQUALIZER, YumiLocale.getString(R.string.YumiEqualizer)).setChecked(YumiConfig.isEqualizerEnabled()));
        }
        items.add(UItem.asShadow(YumiLocale.getString(R.string.YumiSpotifyPlayerInfo)));

        // --- 2. Interface Customization ---
        items.add(UItem.asHeader(YumiLocale.getString(R.string.YumiSectionUI)));
        items.add(UItem.asCheck(ID_HIDE_STORIES, YumiLocale.getString(R.string.YumiHideStories)).setChecked(YumiConfig.isHideStoriesEnabled()));
        items.add(UItem.asCheck(ID_HIDE_SPONSORED, YumiLocale.getString(R.string.YumiHideSponsored)).setChecked(YumiConfig.isHideSponsoredEnabled()));
        items.add(UItem.asCheck(ID_CONFIRM_VOICE_CALL, YumiLocale.getString(R.string.YumiConfirmVoiceCall)).setChecked(YumiConfig.isConfirmVoiceCallEnabled()));
        items.add(UItem.asCheck(ID_PROFILE_V2, YumiLocale.getString(R.string.YumiProfileV2)).setChecked(YumiConfig.isProfileV2Enabled()));
        items.add(UItem.asShadow(YumiLocale.getString(R.string.YumiHideStoriesInfo)));
    }

    private static UItem radioStyle(int id, InterfaceStyle style, int titleRes, InterfaceStyle current) {
        return UItem.asRadio(id, YumiLocale.getString(titleRes)).setChecked(current == style);
    }

    /** Uses the active style's motion tokens for the visible style-change feedback. */
    private void animateStyleChange() {
        if (listView == null) {
            return;
        }
        listView.animate().cancel();
        listView.setAlpha(0.8f);
        listView.animate()
                .alpha(1f)
                .setDuration(UiStyleManager.duration(220))
                .setInterpolator(UiStyleManager.motion().spring
                        ? new CubicBezierInterpolator(0.2f, 1.25f, 0.3f, 1f)
                        : CubicBezierInterpolator.EASE_OUT_QUINT)
                .start();
    }

    @Override
    protected void onClick(UItem item, View view, int position, float x, float y) {
        switch (item.id) {
            case ID_STYLE_MD3:
                UiStyleManager.setStyle(InterfaceStyle.MD3_PIXEL);
                updateList();
                animateStyleChange();
                break;
            case ID_STYLE_GLASS:
                UiStyleManager.setStyle(InterfaceStyle.LIQUID_GLASS_IOS);
                updateList();
                animateStyleChange();
                break;
            case ID_STYLE_YUMI:
                UiStyleManager.setStyle(InterfaceStyle.YUMI);
                updateList();
                animateStyleChange();
                break;
            case ID_STYLE_STANDARD:
                UiStyleManager.setStyle(InterfaceStyle.STANDARD_TELEGRAM);
                updateList();
                animateStyleChange();
                break;
            case ID_SPOTIFY_PLAYER:
                YumiConfig.setSpotifyPlayerEnabled(!YumiConfig.isSpotifyPlayerEnabled());
                updateList();
                break;
            case ID_SPOTIFY_DYNAMIC_COLOR:
                YumiConfig.setSpotifyDynamicColorEnabled(!YumiConfig.isSpotifyDynamicColorEnabled());
                updateList();
                break;
            case ID_ENHANCED_PLAYER:
                YumiConfig.setEnhancedPlayerEnabled(!YumiConfig.isEnhancedPlayerEnabled());
                updateList();
                break;
            case ID_EQUALIZER:
                YumiConfig.setEqualizerEnabled(!YumiConfig.isEqualizerEnabled());
                updateList();
                break;
            case ID_HIDE_STORIES:
                YumiConfig.setHideStoriesEnabled(!YumiConfig.isHideStoriesEnabled());
                updateList();
                break;
            case ID_HIDE_SPONSORED:
                YumiConfig.setHideSponsoredEnabled(!YumiConfig.isHideSponsoredEnabled());
                updateList();
                break;
            case ID_CONFIRM_VOICE_CALL:
                YumiConfig.setConfirmVoiceCallEnabled(!YumiConfig.isConfirmVoiceCallEnabled());
                updateList();
                break;
            case ID_PROFILE_V2:
                YumiConfig.setProfileV2Enabled(!YumiConfig.isProfileV2Enabled());
                updateList();
                break;
        }
    }

    @Override
    protected boolean onLongClick(UItem item, View view, int position, float x, float y) {
        return false;
    }

    private void updateList() {
        if (listView != null && listView.adapter != null) {
            listView.adapter.update(true);
        }
    }
}
