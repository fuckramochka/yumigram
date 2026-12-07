package org.telegram.ui;

import android.content.Context;
import android.content.Intent;
import android.graphics.drawable.GradientDrawable;
import android.text.InputType;
import android.view.Gravity;
import android.view.View;
import android.widget.EditText;
import android.widget.HorizontalScrollView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;

import org.telegram.messenger.R;
import org.telegram.messenger.MessagesController;
import org.telegram.messenger.UserConfig;
import org.telegram.messenger.yumigram.YumiConfig;
import org.telegram.messenger.yumigram.style.InterfaceStyle;
import org.telegram.messenger.yumigram.style.UiVariantProfile;
import org.telegram.messenger.yumigram.style.UiStyleManager;
import org.telegram.messenger.yumigram.style.UiStylePreset;
import org.telegram.messenger.yumigram.util.YumiLocale;
import org.telegram.ui.Components.CubicBezierInterpolator;
import org.telegram.ui.Components.RecyclerListView;
import org.telegram.ui.Components.UItem;
import org.telegram.ui.Components.UniversalAdapter;
import org.telegram.ui.Components.UniversalFragment;
import org.telegram.ui.Components.LayoutHelper;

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
    private static final int ID_DENSITY_COMPACT = 30;
    private static final int ID_DENSITY_COMFORTABLE = 31;
    private static final int ID_DENSITY_SPACIOUS = 32;
    private static final int ID_REDUCED_MOTION = 33;
    private static final int ID_GLASS_EFFECTS = 34;
    private static final int ID_AVATAR_DEFAULT = 35;
    private static final int ID_AVATAR_CIRCLE = 36;
    private static final int ID_AVATAR_SOFT_SQUARE = 37;
    private static final int ID_VARIANT_PREVIEW = 38;
    private static final int ID_MESSAGE_SHAPE_DEFAULT = 39;
    private static final int ID_MESSAGE_SHAPE_COMPACT = 40;
    private static final int ID_MESSAGE_SHAPE_ROUNDED = 41;
    private static final int ID_EXPORT_PROFILE = 42;
    private static final int ID_IMPORT_PROFILE = 43;
    private static final int ID_RESET_PROFILE = 44;
    private static final int ID_SAVE_PRESET = 45;
    private static final int ID_APPLY_INTERFACE_STYLE = 46;
    private static final int ID_PROFILE_HEADER_DEFAULT = 47;
    private static final int ID_PROFILE_HEADER_COMPACT = 48;
    private static final int ID_PROFILE_HEADER_IDENTITY = 49;
    private static final int ID_PROFILE_HEADER_COVER = 50;
    private static final int ID_TEXT_SCALE_COMPACT = 51;
    private static final int ID_TEXT_SCALE_DEFAULT = 52;
    private static final int ID_TEXT_SCALE_LARGE = 53;
    private static final int ID_PRESET_BASE = 1000;
    private static final int ID_YUMI_SPACE_BASE = 10000;
    private static final int ID_YUMI_SPACE_VISIBLE_BASE = 20000;
    private static final int ID_YUMI_SPACE_ICON_BASE = 30000;

    private InterfaceStyle stagedStyle;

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
        InterfaceStyle selectedStyle = stagedStyle == null ? currentStyle : stagedStyle;
        items.add(UItem.asHeader(YumiLocale.getString(R.string.YumiStyleTitle)));
        Context previewContext = getParentActivity();
        if (previewContext != null) {
            UItem previewItem = UItem.asCustomShadow(createVariantPreview(previewContext, currentStyle, selectedStyle), 266);
            previewItem.id = ID_VARIANT_PREVIEW;
            items.add(previewItem);
        }
        items.add(radioStyle(ID_STYLE_MD3, InterfaceStyle.MD3_PIXEL, R.string.YumiStyleMd3Pixel, selectedStyle));
        items.add(radioStyle(ID_STYLE_GLASS, InterfaceStyle.LIQUID_GLASS_IOS, R.string.YumiStyleLiquidGlass, selectedStyle));
        items.add(radioStyle(ID_STYLE_YUMI, InterfaceStyle.YUMI, R.string.YumiStyleYumi, selectedStyle));
        items.add(radioStyle(ID_STYLE_STANDARD, InterfaceStyle.STANDARD_TELEGRAM, R.string.YumiStyleStandard, selectedStyle));
        items.add(UItem.asButton(ID_APPLY_INTERFACE_STYLE, R.drawable.msg_check_s,
                YumiLocale.getString(R.string.YumiApplyInterfaceStyle))
                .setEnabled(selectedStyle != currentStyle));
        items.add(UItem.asShadow(YumiLocale.getString(R.string.YumiStyleInfo)));

        if (selectedStyle != currentStyle) {
            items.add(UItem.asShadow(YumiLocale.getString(R.string.YumiStyleApplyBeforeCustomizing)));
        } else if (currentStyle != InterfaceStyle.STANDARD_TELEGRAM) {
            UiVariantProfile profile = UiStyleManager.profile();
            items.add(UItem.asHeader(YumiLocale.getString(R.string.YumiVariantCustomization)));
            items.add(radioStyle(ID_DENSITY_COMPACT, profile.density == UiVariantProfile.Density.COMPACT, R.string.YumiDensityCompact));
            items.add(radioStyle(ID_DENSITY_COMFORTABLE, profile.density == UiVariantProfile.Density.COMFORTABLE, R.string.YumiDensityComfortable));
            items.add(radioStyle(ID_DENSITY_SPACIOUS, profile.density == UiVariantProfile.Density.SPACIOUS, R.string.YumiDensitySpacious));
            items.add(UItem.asHeader(YumiLocale.getString(R.string.YumiInterfaceTextSize)));
            items.add(radioStyle(ID_TEXT_SCALE_COMPACT,
                    profile.textScale == UiVariantProfile.TextScale.COMPACT, R.string.YumiInterfaceTextSizeCompact));
            items.add(radioStyle(ID_TEXT_SCALE_DEFAULT,
                    profile.textScale == UiVariantProfile.TextScale.DEFAULT, R.string.YumiInterfaceTextSizeDefault));
            items.add(radioStyle(ID_TEXT_SCALE_LARGE,
                    profile.textScale == UiVariantProfile.TextScale.LARGE, R.string.YumiInterfaceTextSizeLarge));
            items.add(UItem.asCheck(ID_REDUCED_MOTION, YumiLocale.getString(R.string.YumiReducedMotion)).setChecked(profile.reducedMotion));
            items.add(radioStyle(ID_AVATAR_DEFAULT,
                    profile.avatarShape == UiVariantProfile.AvatarShape.STYLE_DEFAULT, R.string.YumiAvatarStyleDefault));
            items.add(radioStyle(ID_AVATAR_CIRCLE,
                    profile.avatarShape == UiVariantProfile.AvatarShape.CIRCLE, R.string.YumiAvatarStyleCircle));
            items.add(radioStyle(ID_AVATAR_SOFT_SQUARE,
                    profile.avatarShape == UiVariantProfile.AvatarShape.SOFT_SQUARE, R.string.YumiAvatarStyleSoftSquare));
            items.add(UItem.asHeader(YumiLocale.getString(R.string.YumiProfileHeader)));
            items.add(radioStyle(ID_PROFILE_HEADER_DEFAULT,
                    profile.profileHeaderStyle == UiVariantProfile.ProfileHeaderStyle.STYLE_DEFAULT, R.string.YumiProfileHeaderDefault));
            items.add(radioStyle(ID_PROFILE_HEADER_COMPACT,
                    profile.profileHeaderStyle == UiVariantProfile.ProfileHeaderStyle.COMPACT, R.string.YumiProfileHeaderCompact));
            items.add(radioStyle(ID_PROFILE_HEADER_IDENTITY,
                    profile.profileHeaderStyle == UiVariantProfile.ProfileHeaderStyle.IDENTITY, R.string.YumiProfileHeaderIdentity));
            items.add(radioStyle(ID_PROFILE_HEADER_COVER,
                    profile.profileHeaderStyle == UiVariantProfile.ProfileHeaderStyle.COVER, R.string.YumiProfileHeaderCover));
            items.add(UItem.asHeader(YumiLocale.getString(R.string.YumiMessageShape)));
            items.add(radioStyle(ID_MESSAGE_SHAPE_DEFAULT,
                    profile.messageShape == UiVariantProfile.MessageShape.STYLE_DEFAULT, R.string.YumiMessageShapeDefault));
            items.add(radioStyle(ID_MESSAGE_SHAPE_COMPACT,
                    profile.messageShape == UiVariantProfile.MessageShape.COMPACT, R.string.YumiMessageShapeCompact));
            items.add(radioStyle(ID_MESSAGE_SHAPE_ROUNDED,
                    profile.messageShape == UiVariantProfile.MessageShape.ROUNDED, R.string.YumiMessageShapeRounded));
            if (currentStyle == InterfaceStyle.LIQUID_GLASS_IOS) {
                items.add(UItem.asCheck(ID_GLASS_EFFECTS, YumiLocale.getString(R.string.YumiGlassEffects))
                        .setChecked(profile.glassEffects != UiVariantProfile.GlassEffects.OFF));
            }
            items.add(UItem.asButton(ID_EXPORT_PROFILE, R.drawable.msg_share, YumiLocale.getString(R.string.YumiExportInterfaceProfile)));
            items.add(UItem.asButton(ID_IMPORT_PROFILE, R.drawable.msg_download, YumiLocale.getString(R.string.YumiImportInterfaceProfile)));
            items.add(UItem.asButton(ID_RESET_PROFILE, R.drawable.msg_reset, YumiLocale.getString(R.string.YumiResetInterfaceProfile)));
            items.add(UItem.asButton(ID_SAVE_PRESET, R.drawable.msg_add, YumiLocale.getString(R.string.YumiSaveInterfacePreset)));
            ArrayList<UiStylePreset> presets = YumiConfig.getUiStylePresets(currentStyle);
            if (!presets.isEmpty()) {
                items.add(UItem.asHeader(YumiLocale.getString(R.string.YumiSavedInterfacePresets)));
                for (int i = 0; i < presets.size(); i++) {
                    UiStylePreset preset = presets.get(i);
                    UItem item = UItem.asButton(ID_PRESET_BASE + i, R.drawable.msg_check_s,
                            preset.name, YumiLocale.getString(R.string.YumiLoadInterfacePreset));
                    item.object = preset;
                    items.add(item);
                }
            }
            if (currentStyle == InterfaceStyle.YUMI) {
                items.add(UItem.asHeader(YumiLocale.getString(R.string.YumiSpacesTitle)));
                items.add(UItem.asShadow(YumiLocale.getString(R.string.YumiSpacesInfo)));
                int account = UserConfig.selectedAccount;
                for (MessagesController.DialogFilter filter : MessagesController.getInstance(account).getDialogFilters()) {
                    if (filter.id <= 0) {
                        continue;
                    }
                    boolean hasAlias = org.telegram.messenger.yumigram.style.YumiSpaceLabels.hasOverride(account, filter.id);
                    String displayedName = org.telegram.messenger.yumigram.style.YumiSpaceLabels.get(account,
                            filter.id, filter.name);
                    UItem item = UItem.asButton(ID_YUMI_SPACE_BASE + filter.id,
                            R.drawable.msg_folders_groups, filter.name,
                            hasAlias ? displayedName : YumiLocale.getString(R.string.YumiSpaceUseFolderName));
                    item.object = filter;
                    items.add(item);
                    String icon = org.telegram.messenger.yumigram.style.YumiSpaceIcons.get(account, filter.id);
                    UItem iconItem = UItem.asButton(ID_YUMI_SPACE_ICON_BASE + filter.id,
                            R.drawable.msg_gallery, YumiLocale.formatString("YumiSpaceIconLabel", R.string.YumiSpaceIconLabel, displayedName),
                            icon.isEmpty() ? YumiLocale.getString(R.string.YumiSpaceNoIcon) : icon);
                    iconItem.object = filter;
                    items.add(iconItem);
                    UItem visibilityItem = UItem.asCheck(ID_YUMI_SPACE_VISIBLE_BASE + filter.id,
                            YumiLocale.formatString("YumiSpaceVisibility", R.string.YumiSpaceVisibility, displayedName))
                            .setChecked(org.telegram.messenger.yumigram.style.YumiSpaceLabels.isVisible(account, filter.id));
                    visibilityItem.object = filter;
                    items.add(visibilityItem);
                }
            }
        }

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

    private static UItem radioStyle(int id, boolean checked, int titleRes) {
        return UItem.asRadio(id, YumiLocale.getString(titleRes)).setChecked(checked);
    }

    /** Comparable miniature home, conversation, profile and navigation samples for each variant. */
    private View createVariantPreview(Context context, InterfaceStyle current, InterfaceStyle selected) {
        HorizontalScrollView scroll = new HorizontalScrollView(context);
        scroll.setHorizontalScrollBarEnabled(false);
        scroll.setClipToPadding(false);
        scroll.setPadding(org.telegram.messenger.AndroidUtilities.dp(16), 0,
                org.telegram.messenger.AndroidUtilities.dp(16), org.telegram.messenger.AndroidUtilities.dp(8));
        LinearLayout row = new LinearLayout(context);
        row.setOrientation(LinearLayout.HORIZONTAL);
        scroll.addView(row, new HorizontalScrollView.LayoutParams(-2, -1));
        for (InterfaceStyle style : InterfaceStyle.values()) {
            org.telegram.messenger.yumigram.style.StyleSpec spec = org.telegram.messenger.yumigram.style.StyleSpec.of(style);
            UiVariantProfile previewProfile = UiStyleManager.profile(style);
            float profileTextScale = previewProfile.textScale.multiplier;
            float previewTextScale = spec.type.textScale * profileTextScale;
            LinearLayout card = new LinearLayout(context);
            card.setOrientation(LinearLayout.VERTICAL);
            card.setPadding(org.telegram.messenger.AndroidUtilities.dp(12), org.telegram.messenger.AndroidUtilities.dp(9),
                    org.telegram.messenger.AndroidUtilities.dp(12), org.telegram.messenger.AndroidUtilities.dp(9));
            org.telegram.messenger.yumigram.style.ThemeRoles colors = UiStyleManager.theme(getResourceProvider());
            int text = colors.primaryText;
            int secondary = colors.secondaryText;
            int accent = colors.accent;
            GradientDrawable background = org.telegram.messenger.yumigram.style.StyleComponentFactory.createSurface(
                    getResourceProvider(), style, org.telegram.messenger.yumigram.style.StyleComponentFactory.Surface.CARD);
            background.setStroke(org.telegram.messenger.AndroidUtilities.dp(selected == style ? 2 : 1),
                    selected == style ? accent : colors.outline);
            card.setBackground(background);

            TextView name = new TextView(context);
            name.setText(styleTitle(style));
            name.setTextSize(14 * previewTextScale);
            name.setTypeface(android.graphics.Typeface.create("sans-serif-medium", android.graphics.Typeface.NORMAL));
            name.setTextColor(text);
            card.addView(name, LayoutHelper.createLinear(-1, -2));
            TextView caption = new TextView(context);
            caption.setText(current == style
                    ? "●  " + YumiLocale.getString(R.string.YumiStyleActive)
                    : selected == style ? YumiLocale.getString(R.string.YumiStylePreviewSelected)
                    : YumiLocale.getString(R.string.YumiStylePreview));
            caption.setTextSize(11 * previewTextScale);
            caption.setTextColor(secondary);
            card.addView(caption, LayoutHelper.createLinear(-1, -2, 0, 1, 0, 5));
            card.setContentDescription(styleTitle(style) + ", " + caption.getText());
            card.setFocusable(true);

            LinearLayout sample = new LinearLayout(context);
            sample.setOrientation(LinearLayout.VERTICAL);
            sample.setPadding(org.telegram.messenger.AndroidUtilities.dp(7), org.telegram.messenger.AndroidUtilities.dp(5),
                    org.telegram.messenger.AndroidUtilities.dp(7), org.telegram.messenger.AndroidUtilities.dp(5));
            sample.setBackground(org.telegram.messenger.yumigram.style.StyleComponentFactory.createSurface(
                    getResourceProvider(), style, org.telegram.messenger.yumigram.style.StyleComponentFactory.Surface.MODULE));
            LinearLayout identity = new LinearLayout(context);
            UiVariantProfile.ProfileHeaderStyle profileHeaderStyle = previewProfile.profileHeaderStyle;
            boolean coverHeader = profileHeaderStyle == UiVariantProfile.ProfileHeaderStyle.COVER;
            boolean compactHeader = profileHeaderStyle == UiVariantProfile.ProfileHeaderStyle.COMPACT;
            boolean identityCardHeader = profileHeaderStyle == UiVariantProfile.ProfileHeaderStyle.IDENTITY;
            identity.setOrientation(coverHeader ? LinearLayout.VERTICAL : LinearLayout.HORIZONTAL);
            identity.setGravity(coverHeader ? Gravity.CENTER_HORIZONTAL : Gravity.CENTER_VERTICAL);
            if (identityCardHeader) {
                identity.setPadding(org.telegram.messenger.AndroidUtilities.dp(7),
                        org.telegram.messenger.AndroidUtilities.dp(5), org.telegram.messenger.AndroidUtilities.dp(7),
                        org.telegram.messenger.AndroidUtilities.dp(5));
                identity.setBackground(org.telegram.messenger.yumigram.style.StyleComponentFactory.createSurface(
                        getResourceProvider(), style, org.telegram.messenger.yumigram.style.StyleComponentFactory.Surface.CARD));
            }
            TextView portrait = new TextView(context);
            portrait.setText("A");
            portrait.setTextSize((compactHeader ? 9 : 11) * previewTextScale);
            portrait.setGravity(Gravity.CENTER);
            portrait.setTextColor(text);
            GradientDrawable portraitSurface = new GradientDrawable();
            portraitSurface.setColor(colors.selection);
            int portraitSize = compactHeader ? 27 : coverHeader ? 40 : 34;
            portraitSurface.setCornerRadius(org.telegram.messenger.AndroidUtilities.dp(
                    UiStyleManager.avatarRadius(style, portraitSize / 2)));
            portrait.setBackground(portraitSurface);
            identity.addView(portrait, LayoutHelper.createLinear(portraitSize, portraitSize,
                    coverHeader ? Gravity.CENTER_HORIZONTAL : Gravity.CENTER_VERTICAL,
                    0, 0, coverHeader ? 0 : 7, 0, coverHeader ? 4 : 0));
            LinearLayout identityText = new LinearLayout(context);
            identityText.setOrientation(LinearLayout.VERTICAL);
            TextView profileName = new TextView(context);
            profileName.setText(YumiLocale.getString(R.string.YumiStylePreviewProfileName));
            profileName.setTextSize((compactHeader ? 10 : coverHeader ? 12 : 11) * previewTextScale);
            profileName.setTextColor(text);
            profileName.setSingleLine(true);
            TextView profileStatus = new TextView(context);
            profileStatus.setText(YumiLocale.getString(R.string.Online) + "  ·  "
                    + YumiLocale.getString(R.string.Message) + "   "
                    + YumiLocale.getString(R.string.Call));
            profileStatus.setTextSize((compactHeader ? 8 : 9) * previewTextScale);
            profileStatus.setTextColor(secondary);
            profileStatus.setSingleLine(true);
            identityText.addView(profileName, LayoutHelper.createLinear(-1, -2));
            identityText.addView(profileStatus, LayoutHelper.createLinear(-1, -2));
            if (coverHeader) {
                identityText.setGravity(Gravity.CENTER_HORIZONTAL);
                identity.addView(identityText, LayoutHelper.createLinear(-1, -2));
            } else {
                identity.addView(identityText, new LinearLayout.LayoutParams(0, -2, 1f));
            }
            sample.addView(identity, LayoutHelper.createLinear(-1, -2, 0, 0, 0, 0, 5));
            sample.addView(createPreviewConversationRow(context, style, colors,
                    YumiLocale.getString(R.string.YumiStylePreviewProfileName),
                    YumiLocale.getString(R.string.YumiStylePreviewChat), "M", false));
            View divider = new View(context);
            divider.setBackgroundColor(colors.outline);
            sample.addView(divider, LayoutHelper.createLinear(-1, 1, 0, 4, 0, 4));
            sample.addView(createPreviewConversationRow(context, style, colors,
                    YumiLocale.getString(R.string.Settings),
                    YumiLocale.getString(R.string.YumiStylePreviewMessage), "S", true));

            TextView message = new TextView(context);
            message.setText(YumiLocale.getString(R.string.YumiStylePreviewMessage));
            message.setTextSize(11 * previewTextScale);
            message.setTextColor(text);
            message.setGravity(Gravity.CENTER_VERTICAL);
            message.setPadding(org.telegram.messenger.AndroidUtilities.dp(8), org.telegram.messenger.AndroidUtilities.dp(4),
                    org.telegram.messenger.AndroidUtilities.dp(8), org.telegram.messenger.AndroidUtilities.dp(4));
            GradientDrawable bubble = org.telegram.messenger.yumigram.style.StyleComponentFactory.createSurface(
                    getResourceProvider(), style, org.telegram.messenger.yumigram.style.StyleComponentFactory.Surface.MESSAGE);
            bubble.setCornerRadius(org.telegram.messenger.AndroidUtilities.dp(UiStyleManager.bubbleRadius(style)));
            message.setBackground(bubble);
            sample.addView(message, LayoutHelper.createLinear(-2, -2, Gravity.END, 0, 5, 0, 0));
            LinearLayout player = new LinearLayout(context);
            player.setOrientation(LinearLayout.HORIZONTAL);
            player.setGravity(Gravity.CENTER_VERTICAL);
            player.setPadding(org.telegram.messenger.AndroidUtilities.dp(6),
                    org.telegram.messenger.AndroidUtilities.dp(4),
                    org.telegram.messenger.AndroidUtilities.dp(6),
                    org.telegram.messenger.AndroidUtilities.dp(4));
            player.setBackground(org.telegram.messenger.yumigram.style.StyleComponentFactory.createSurface(
                    getResourceProvider(), style, org.telegram.messenger.yumigram.style.StyleComponentFactory.Surface.CARD));
            int coverSize = Math.max(22, Math.min(30, Math.round(spec.player.coverSize * 0.58f)));
            TextView cover = new TextView(context);
            cover.setText("♫");
            cover.setTextSize(12);
            cover.setGravity(Gravity.CENTER);
            cover.setTextColor(text);
            GradientDrawable coverShape = new GradientDrawable();
            coverShape.setColor(colors.selection);
            coverShape.setCornerRadius(org.telegram.messenger.AndroidUtilities.dp(
                    Math.round(spec.player.coverRadius * coverSize / (float) Math.max(1, spec.player.coverSize))));
            cover.setBackground(coverShape);
            player.addView(cover, LayoutHelper.createLinear(coverSize, coverSize, 0, 0, 6, 0, 0));
            LinearLayout trackCopy = new LinearLayout(context);
            trackCopy.setOrientation(LinearLayout.VERTICAL);
            TextView trackTitle = new TextView(context);
            trackTitle.setText(YumiLocale.getString(R.string.Music));
            trackTitle.setTextSize(10 * previewTextScale);
            trackTitle.setTextColor(text);
            trackTitle.setSingleLine(true);
            TextView trackArtist = new TextView(context);
            trackArtist.setText(YumiLocale.getString(R.string.YumiStylePreviewProfileName));
            trackArtist.setTextSize(8 * previewTextScale);
            trackArtist.setTextColor(secondary);
            trackArtist.setSingleLine(true);
            trackCopy.addView(trackTitle, LayoutHelper.createLinear(-1, -2));
            trackCopy.addView(trackArtist, LayoutHelper.createLinear(-1, -2));
            player.addView(trackCopy, new LinearLayout.LayoutParams(0, -2, 1f));
            TextView play = new TextView(context);
            play.setText("▶");
            play.setTextSize(11);
            play.setGravity(Gravity.CENTER);
            play.setTextColor(accent);
            player.addView(play, LayoutHelper.createLinear(22, 26));
            sample.addView(player, LayoutHelper.createLinear(-1, -2, 0, 6, 0, 0));
            card.addView(sample, LayoutHelper.createLinear(-1, 0, 1f));

            LinearLayout navigation = new LinearLayout(context);
            navigation.setOrientation(LinearLayout.HORIZONTAL);
            navigation.setGravity(Gravity.CENTER);
            navigation.setPadding(org.telegram.messenger.AndroidUtilities.dp(4), 0,
                    org.telegram.messenger.AndroidUtilities.dp(4), 0);
            navigation.setBackground(org.telegram.messenger.yumigram.style.StyleComponentFactory.createSurface(
                    getResourceProvider(), style, org.telegram.messenger.yumigram.style.StyleComponentFactory.Surface.CARD));
            String[] destinations = style == InterfaceStyle.YUMI
                    ? new String[] {YumiLocale.getString(R.string.YumiStylePreviewHome),
                    YumiLocale.getString(R.string.YumiStylePreviewSpaces),
                    YumiLocale.getString(R.string.MainTabsProfile)}
                    : style == InterfaceStyle.MD3_PIXEL
                    ? new String[] {YumiLocale.getString(R.string.MainTabsChats),
                    YumiLocale.getString(R.string.MainTabsCalls), YumiLocale.getString(R.string.Settings)}
                    : style == InterfaceStyle.LIQUID_GLASS_IOS
                    ? new String[] {YumiLocale.getString(R.string.MainTabsChats),
                    YumiLocale.getString(R.string.Search), YumiLocale.getString(R.string.MainTabsProfile)}
                    : new String[] {YumiLocale.getString(R.string.MainTabsChats),
                    YumiLocale.getString(R.string.MainTabsContacts), YumiLocale.getString(R.string.Settings)};
            for (int i = 0; i < destinations.length; i++) {
                TextView destination = new TextView(context);
                destination.setText(destinations[i]);
                destination.setTextSize(9 * previewTextScale);
                destination.setGravity(Gravity.CENTER);
                destination.setTextColor(i == 0 ? accent : secondary);
                navigation.addView(destination, new LinearLayout.LayoutParams(0,
                        org.telegram.messenger.AndroidUtilities.dp(25), 1f));
            }
            card.addView(navigation, LayoutHelper.createLinear(-1, 27, 0, 6, 0, 0));
            card.setOnClickListener(v -> {
                showVariantPreviewStudio(context, style);
            });
            row.addView(card, LayoutHelper.createLinear(214, 252, 0, 0, 8, 0));
        }
        return scroll;
    }

    private void showVariantPreviewStudio(Context context, InterfaceStyle style) {
        final org.telegram.messenger.yumigram.style.ThemeRoles colors =
                org.telegram.messenger.yumigram.style.UiStyleManager.theme(getResourceProvider());
        final LinearLayout root = new LinearLayout(context);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setPadding(org.telegram.messenger.AndroidUtilities.dp(16),
                org.telegram.messenger.AndroidUtilities.dp(8),
                org.telegram.messenger.AndroidUtilities.dp(16),
                org.telegram.messenger.AndroidUtilities.dp(4));
        TextView title = new TextView(context);
        title.setText(styleTitle(style));
        title.setTextSize(20 * org.telegram.messenger.yumigram.style.StyleSpec.of(style).type.textScale);
        title.setTypeface(android.graphics.Typeface.create("sans-serif-medium", android.graphics.Typeface.NORMAL));
        title.setTextColor(colors.primaryText);
        root.addView(title, LayoutHelper.createLinear(-1, -2, 0, 0, 0, 8));

        HorizontalScrollView tabsScroll = new HorizontalScrollView(context);
        tabsScroll.setHorizontalScrollBarEnabled(false);
        LinearLayout tabs = new LinearLayout(context);
        tabs.setOrientation(LinearLayout.HORIZONTAL);
        tabsScroll.addView(tabs, new HorizontalScrollView.LayoutParams(-2, -1));
        root.addView(tabsScroll, LayoutHelper.createLinear(-1, 42));

        ScrollView pageScroll = new ScrollView(context);
        pageScroll.setFillViewport(true);
        pageScroll.setClipToPadding(false);
        pageScroll.setPadding(0, org.telegram.messenger.AndroidUtilities.dp(8), 0,
                org.telegram.messenger.AndroidUtilities.dp(8));
        LinearLayout pageHost = new LinearLayout(context);
        pageHost.setOrientation(LinearLayout.VERTICAL);
        pageScroll.addView(pageHost, new ScrollView.LayoutParams(-1, -1));
        root.addView(pageScroll, LayoutHelper.createLinear(-1, 330));

        String[] labels = {
                YumiLocale.getString(R.string.MainTabsChats),
                YumiLocale.getString(R.string.Message),
                YumiLocale.getString(R.string.MainTabsProfile),
                YumiLocale.getString(R.string.Settings),
                YumiLocale.getString(R.string.Music)
        };
        TextView[] tabViews = new TextView[labels.length];
        int[] selectedPage = {0};
        for (int index = 0; index < labels.length; index++) {
            final int page = index;
            TextView tab = new TextView(context);
            tab.setText(labels[index]);
            tab.setTextSize(12);
            tab.setGravity(Gravity.CENTER);
            tab.setPadding(org.telegram.messenger.AndroidUtilities.dp(12), 0,
                    org.telegram.messenger.AndroidUtilities.dp(12), 0);
            tab.setFocusable(true);
            tab.setClickable(true);
            tab.setOnClickListener(v -> {
                selectedPage[0] = page;
                updateStudioTabs(tabViews, selectedPage[0], style, colors);
                pageHost.animate().cancel();
                pageHost.setAlpha(0f);
                pageHost.removeAllViews();
                pageHost.addView(createStudioPage(context, style, page, colors),
                        new LinearLayout.LayoutParams(-1, -2));
                pageHost.animate().alpha(1f).setDuration(
                        UiStyleManager.duration(style, 180)).setInterpolator(
                        org.telegram.messenger.yumigram.style.StyleSpec.of(style).motion.spring
                                ? new CubicBezierInterpolator(0.2f, 1.25f, 0.3f, 1f)
                                : CubicBezierInterpolator.EASE_OUT_QUINT).start();
            });
            tabViews[index] = tab;
            tabs.addView(tab, LayoutHelper.createLinear(-2, 36, 0, 0, 6, 0));
        }
        updateStudioTabs(tabViews, 0, style, colors);
        pageHost.addView(createStudioPage(context, style, 0, colors),
                new LinearLayout.LayoutParams(-1, -2));
        new org.telegram.ui.ActionBar.AlertDialog.Builder(context, getResourceProvider())
                .setView(root)
                .setNegativeButton(YumiLocale.getString(R.string.Cancel), null)
                .setPositiveButton(YumiLocale.getString(R.string.Select), (dialog, which) -> {
                    stagedStyle = style;
                    updateList();
                })
                .show();
    }

    private void updateStudioTabs(TextView[] tabs, int selected, InterfaceStyle style,
                                  org.telegram.messenger.yumigram.style.ThemeRoles colors) {
        for (int i = 0; i < tabs.length; i++) {
            boolean active = i == selected;
            GradientDrawable background = org.telegram.messenger.yumigram.style.StyleComponentFactory.createSurface(
                    getResourceProvider(), style, active
                            ? org.telegram.messenger.yumigram.style.StyleComponentFactory.Surface.MODULE
                            : org.telegram.messenger.yumigram.style.StyleComponentFactory.Surface.CARD);
            tabs[i].setBackground(background);
            tabs[i].setTextColor(active ? colors.primaryText : colors.secondaryText);
            tabs[i].setTypeface(android.graphics.Typeface.create(
                    active ? "sans-serif-medium" : "sans-serif", android.graphics.Typeface.NORMAL));
            tabs[i].setSelected(active);
            tabs[i].setContentDescription(tabs[i].getText() + (active ? ", "
                    + YumiLocale.getString(R.string.YumiStyleActive) : ""));
        }
    }

    private View createStudioPage(Context context, InterfaceStyle style, int page,
                                  org.telegram.messenger.yumigram.style.ThemeRoles colors) {
        org.telegram.messenger.yumigram.style.StyleSpec spec =
                org.telegram.messenger.yumigram.style.StyleSpec.of(style);
        UiVariantProfile previewProfile = UiStyleManager.profile(style);
        float previewTextScale = spec.type.textScale * previewProfile.textScale.multiplier;
        LinearLayout surface = new LinearLayout(context);
        surface.setOrientation(LinearLayout.VERTICAL);
        int inset = Math.max(10, spec.shapes.sectionPadding);
        surface.setPadding(org.telegram.messenger.AndroidUtilities.dp(inset),
                org.telegram.messenger.AndroidUtilities.dp(inset),
                org.telegram.messenger.AndroidUtilities.dp(inset),
                org.telegram.messenger.AndroidUtilities.dp(inset));
        surface.setBackground(org.telegram.messenger.yumigram.style.StyleComponentFactory.createSurface(
                getResourceProvider(), style, org.telegram.messenger.yumigram.style.StyleComponentFactory.Surface.CARD));
        if (page == 0) {
            String[] titles = {
                    YumiLocale.getString(R.string.YumiStylePreviewProfileName),
                    YumiLocale.getString(R.string.Settings),
                    YumiLocale.getString(R.string.YumiStylePreviewChat),
                    YumiLocale.getString(R.string.MainTabsChats),
                    YumiLocale.getString(R.string.YumiStylePreviewProfileName)
            };
            String[] subtitles = {
                    YumiLocale.getString(R.string.YumiStylePreviewChat),
                    YumiLocale.getString(R.string.YumiStylePreviewMessage),
                    YumiLocale.getString(R.string.YumiStylePreviewMessage),
                    YumiLocale.getString(R.string.YumiStylePreviewChat),
                    YumiLocale.getString(R.string.YumiStylePreviewMessage)
            };
            for (int i = 0; i < titles.length; i++) {
                surface.addView(createPreviewConversationRow(context, style, colors,
                        titles[i], subtitles[i], i == 0 ? "M" : i == 1 ? "S" : "Y", i == 0),
                        LayoutHelper.createLinear(-1, -2, 0, 0, 0, i == titles.length - 1 ? 0 : 6));
            }
        } else if (page == 1) {
            TextView contact = new TextView(context);
            contact.setText(YumiLocale.getString(R.string.YumiStylePreviewProfileName) + "  ·  "
                    + YumiLocale.getString(R.string.YumiStylePreviewChat));
            contact.setTextSize(15 * previewTextScale);
            contact.setTextColor(colors.primaryText);
            surface.addView(contact, LayoutHelper.createLinear(-1, -2, 0, 0, 0, 12));
            addStudioBubble(surface, context, style, colors,
                    YumiLocale.getString(R.string.YumiStylePreviewMessage), Gravity.START);
            addStudioBubble(surface, context, style, colors,
                    YumiLocale.getString(R.string.YumiStylePreviewChat), Gravity.END);
            addStudioBubble(surface, context, style, colors,
                    YumiLocale.getString(R.string.YumiStylePreviewMessage), Gravity.START);
            TextView composer = new TextView(context);
            composer.setText(YumiLocale.getString(R.string.Message));
            composer.setTextSize(13 * previewTextScale);
            composer.setTextColor(colors.secondaryText);
            composer.setPadding(org.telegram.messenger.AndroidUtilities.dp(12),
                    org.telegram.messenger.AndroidUtilities.dp(8),
                    org.telegram.messenger.AndroidUtilities.dp(12),
                    org.telegram.messenger.AndroidUtilities.dp(8));
            composer.setBackground(org.telegram.messenger.yumigram.style.StyleComponentFactory.createSurface(
                    getResourceProvider(), style, org.telegram.messenger.yumigram.style.StyleComponentFactory.Surface.INPUT));
            surface.addView(composer, LayoutHelper.createLinear(-1, -2, 0, 10, 0, 0));
        } else if (page == 2) {
            UiVariantProfile.ProfileHeaderStyle headerStyle = previewProfile.profileHeaderStyle;
            boolean compact = headerStyle == UiVariantProfile.ProfileHeaderStyle.COMPACT;
            boolean cover = headerStyle == UiVariantProfile.ProfileHeaderStyle.COVER
                    || headerStyle == UiVariantProfile.ProfileHeaderStyle.STYLE_DEFAULT
                    && spec.layout.profileHeader == org.telegram.messenger.yumigram.style.InterfaceLayout.ProfileHeader.COLLAPSING_MEDIA;
            boolean card = headerStyle == UiVariantProfile.ProfileHeaderStyle.IDENTITY
                    || headerStyle == UiVariantProfile.ProfileHeaderStyle.STYLE_DEFAULT
                    && (spec.layout.profileHeader == org.telegram.messenger.yumigram.style.InterfaceLayout.ProfileHeader.IDENTITY_CARD
                    || spec.layout.profileHeader == org.telegram.messenger.yumigram.style.InterfaceLayout.ProfileHeader.YUMI_IDENTITY);
            LinearLayout identity = new LinearLayout(context);
            identity.setOrientation(cover ? LinearLayout.VERTICAL : LinearLayout.HORIZONTAL);
            identity.setGravity(cover ? Gravity.CENTER_HORIZONTAL : Gravity.CENTER_VERTICAL);
            identity.setPadding(org.telegram.messenger.AndroidUtilities.dp(12),
                    org.telegram.messenger.AndroidUtilities.dp(cover ? 20 : 12),
                    org.telegram.messenger.AndroidUtilities.dp(12),
                    org.telegram.messenger.AndroidUtilities.dp(cover ? 20 : 12));
            if (card || cover) {
                identity.setBackground(org.telegram.messenger.yumigram.style.StyleComponentFactory.createSurface(
                        getResourceProvider(), style, card
                                ? org.telegram.messenger.yumigram.style.StyleComponentFactory.Surface.CARD
                                : org.telegram.messenger.yumigram.style.StyleComponentFactory.Surface.MODULE));
            }
            int avatarSize = cover ? 64 : compact ? 36 : 48;
            TextView avatar = new TextView(context);
            avatar.setText("A");
            avatar.setTextSize(avatarSize * 0.42f * previewTextScale);
            avatar.setGravity(Gravity.CENTER);
            avatar.setTextColor(colors.primaryText);
            GradientDrawable avatarBackground = new GradientDrawable();
            avatarBackground.setColor(colors.selection);
            avatarBackground.setCornerRadius(org.telegram.messenger.AndroidUtilities.dp(
                    UiStyleManager.avatarRadius(style, avatarSize / 2)));
            avatar.setBackground(avatarBackground);
            identity.addView(avatar, LayoutHelper.createLinear(avatarSize, avatarSize,
                    cover ? Gravity.CENTER_HORIZONTAL : Gravity.CENTER_VERTICAL, 0, 0,
                    cover ? 0 : 10, cover ? 8 : 0));
            LinearLayout identityText = new LinearLayout(context);
            identityText.setOrientation(LinearLayout.VERTICAL);
            identityText.setGravity(cover ? Gravity.CENTER_HORIZONTAL : Gravity.CENTER_VERTICAL);
            TextView profileName = new TextView(context);
            profileName.setText(YumiLocale.getString(R.string.YumiStylePreviewProfileName));
            profileName.setTextSize((compact ? 14 : 18) * previewTextScale);
            profileName.setTextColor(colors.primaryText);
            profileName.setTypeface(android.graphics.Typeface.create("sans-serif-medium", android.graphics.Typeface.NORMAL));
            TextView profileStatus = new TextView(context);
            profileStatus.setText(YumiLocale.getString(R.string.YumiStylePreviewChat));
            profileStatus.setTextSize(12 * previewTextScale);
            profileStatus.setTextColor(colors.secondaryText);
            identityText.addView(profileName, LayoutHelper.createLinear(-1, -2));
            identityText.addView(profileStatus, LayoutHelper.createLinear(-1, -2));
            identity.addView(identityText, cover ? LayoutHelper.createLinear(-1, -2)
                    : new LinearLayout.LayoutParams(0, -2, 1f));
            surface.addView(identity, LayoutHelper.createLinear(-1, -2, 0, 0, 0, 10));
            for (int i = 0; i < 3; i++) {
                surface.addView(createPreviewConversationRow(context, style, colors,
                        i == 0 ? YumiLocale.getString(R.string.Message) : YumiLocale.getString(R.string.Settings),
                        YumiLocale.getString(R.string.YumiStylePreviewMessage), "•", false),
                        LayoutHelper.createLinear(-1, -2, 0, 0, 0, 4));
            }
        } else if (page == 3) {
            for (int i = 0; i < 5; i++) {
                TextView row = new TextView(context);
                row.setText((i == 0 ? "◉  " : "○  ") + YumiLocale.getString(i % 2 == 0
                        ? R.string.Settings : R.string.YumiStylePreviewHome));
                row.setTextSize(14 * previewTextScale);
                row.setTextColor(colors.primaryText);
                row.setGravity(Gravity.CENTER_VERTICAL);
                row.setPadding(org.telegram.messenger.AndroidUtilities.dp(8), 0,
                        org.telegram.messenger.AndroidUtilities.dp(8), 0);
                surface.addView(row, LayoutHelper.createLinear(-1, spec.settings.rowHeight, 0, 0, 0,
                        i == 4 ? 0 : spec.settings.dividerInset));
                if (i != 4) {
                    View divider = new View(context);
                    divider.setBackgroundColor(colors.outline);
                    surface.addView(divider, LayoutHelper.createLinear(-1, 1, 0,
                            spec.settings.dividerInset, 0, spec.settings.dividerInset, 5));
                }
            }
        } else {
            LinearLayout player = new LinearLayout(context);
            player.setOrientation(LinearLayout.VERTICAL);
            player.setGravity(Gravity.CENTER_HORIZONTAL);
            int size = Math.min(176, Math.max(120, spec.player.coverSize * 3));
            TextView cover = new TextView(context);
            cover.setText("♫");
            cover.setTextSize(48);
            cover.setGravity(Gravity.CENTER);
            cover.setTextColor(colors.primaryText);
            GradientDrawable art = new GradientDrawable();
            art.setColor(colors.selection);
            art.setCornerRadius(org.telegram.messenger.AndroidUtilities.dp(spec.player.expandedCoverRadius));
            cover.setBackground(art);
            player.addView(cover, LayoutHelper.createLinear(size, size, 0, 0, 0, 12));
            TextView track = new TextView(context);
            track.setText(YumiLocale.getString(R.string.Music) + "\n"
                    + YumiLocale.getString(R.string.YumiStylePreviewProfileName));
            track.setTextSize(16 * previewTextScale);
            track.setGravity(Gravity.CENTER);
            track.setTextColor(colors.primaryText);
            player.addView(track, LayoutHelper.createLinear(-1, -2, 0, 0, 0, 16));
            View progress = new View(context);
            progress.setBackgroundColor(colors.accent);
            player.addView(progress, LayoutHelper.createLinear(-1, spec.player.speedSliderRadius,
                    0, 0, 0, 18));
            TextView controls = new TextView(context);
            controls.setText("◀     ▶     ▶");
            controls.setTextSize(22);
            controls.setGravity(Gravity.CENTER);
            controls.setTextColor(colors.primaryText);
            player.addView(controls, LayoutHelper.createLinear(-1, 42));
            surface.addView(player, new LinearLayout.LayoutParams(-1, -2));
        }
        return surface;
    }

    private void addStudioBubble(LinearLayout parent, Context context, InterfaceStyle style,
                                 org.telegram.messenger.yumigram.style.ThemeRoles colors,
                                 String text, int gravity) {
        TextView bubble = new TextView(context);
        bubble.setText(text);
        UiVariantProfile profile = UiStyleManager.profile(style);
        bubble.setTextSize(14 * org.telegram.messenger.yumigram.style.StyleSpec.of(style).type.textScale
                * profile.textScale.multiplier);
        bubble.setTextColor(colors.primaryText);
        bubble.setPadding(org.telegram.messenger.AndroidUtilities.dp(12),
                org.telegram.messenger.AndroidUtilities.dp(8),
                org.telegram.messenger.AndroidUtilities.dp(12),
                org.telegram.messenger.AndroidUtilities.dp(8));
        GradientDrawable background = org.telegram.messenger.yumigram.style.StyleComponentFactory.createSurface(
                getResourceProvider(), style, org.telegram.messenger.yumigram.style.StyleComponentFactory.Surface.MESSAGE);
        background.setCornerRadius(org.telegram.messenger.AndroidUtilities.dp(UiStyleManager.bubbleRadius(style)));
        bubble.setBackground(background);
        parent.addView(bubble, LayoutHelper.createLinear(-2, -2, gravity, 0, 0, 0, 8));
    }

    private View createPreviewConversationRow(Context context, InterfaceStyle style,
                                             org.telegram.messenger.yumigram.style.ThemeRoles colors,
                                             String title, String subtitle, String avatarLetter,
                                             boolean unread) {
        LinearLayout row = new LinearLayout(context);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(Gravity.CENTER_VERTICAL);
        org.telegram.messenger.yumigram.style.StyleSpec spec =
                org.telegram.messenger.yumigram.style.StyleSpec.of(style);
        UiVariantProfile previewProfile = UiStyleManager.profile(style);
        float profileTextScale = previewProfile.textScale.multiplier;
        float previewTextScale = spec.type.textScale * profileTextScale;
        org.telegram.messenger.yumigram.style.ChatListMetrics listMetrics = UiStyleManager.chatList(context, style);
        float densityScale = listMetrics.avatarSize / (float) spec.chatList.avatarSize;
        row.setMinimumHeight(org.telegram.messenger.AndroidUtilities.dp(listMetrics.rowHeight));
        TextView avatar = new TextView(context);
        avatar.setText(avatarLetter);
        avatar.setTextSize(10);
        avatar.setGravity(Gravity.CENTER);
        avatar.setTextColor(colors.primaryText);
        GradientDrawable avatarSurface = new GradientDrawable();
        avatarSurface.setColor(colors.selection);
        avatarSurface.setCornerRadius(org.telegram.messenger.AndroidUtilities.dp(
                UiStyleManager.avatarRadius(style, 16)));
        avatar.setBackground(avatarSurface);
        int avatarSize = Math.round(30 * densityScale);
        row.addView(avatar, LayoutHelper.createLinear(avatarSize, avatarSize, 0, 0, 7, 0, 0));

        LinearLayout copy = new LinearLayout(context);
        copy.setOrientation(LinearLayout.VERTICAL);
        TextView name = new TextView(context);
        name.setText(title);
        name.setTextSize(11 * previewTextScale);
        name.setTextColor(colors.primaryText);
        name.setSingleLine(true);
        TextView preview = new TextView(context);
        preview.setText(subtitle);
        preview.setTextSize(9 * previewTextScale);
        preview.setTextColor(colors.secondaryText);
        preview.setSingleLine(true);
        copy.addView(name, LayoutHelper.createLinear(-1, -2));
        copy.addView(preview, LayoutHelper.createLinear(-1, -2));
        row.addView(copy, new LinearLayout.LayoutParams(0, -2, 1f));
        if (unread) {
            TextView unreadBadge = new TextView(context);
            unreadBadge.setText("2");
            unreadBadge.setTextSize(8);
            unreadBadge.setGravity(Gravity.CENTER);
            unreadBadge.setTextColor(colors.primaryText);
            GradientDrawable badge = new GradientDrawable();
            badge.setColor(colors.selection);
            badge.setCornerRadius(org.telegram.messenger.AndroidUtilities.dp(10));
            unreadBadge.setBackground(badge);
            row.addView(unreadBadge, LayoutHelper.createLinear(18, 18, Gravity.CENTER_VERTICAL, 3, 0, 0, 0));
        }
        return row;
    }

    private static String styleTitle(InterfaceStyle style) {
        switch (style) {
            case MD3_PIXEL: return YumiLocale.getString(R.string.YumiStyleMd3Pixel);
            case LIQUID_GLASS_IOS: return YumiLocale.getString(R.string.YumiStyleLiquidGlass);
            case STANDARD_TELEGRAM: return YumiLocale.getString(R.string.YumiStyleStandard);
            case YUMI:
            default: return YumiLocale.getString(R.string.YumiStyleYumi);
        }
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
        if (item.id >= ID_YUMI_SPACE_VISIBLE_BASE && item.id < ID_YUMI_SPACE_ICON_BASE
                && item.object instanceof MessagesController.DialogFilter) {
            MessagesController.DialogFilter filter = (MessagesController.DialogFilter) item.object;
            int account = UserConfig.selectedAccount;
            org.telegram.messenger.yumigram.style.YumiSpaceLabels.setVisible(account, filter.id,
                    !org.telegram.messenger.yumigram.style.YumiSpaceLabels.isVisible(account, filter.id));
            UiStyleManager.applyProfileChanges();
            updateList();
            return;
        }
        if (item.id >= ID_YUMI_SPACE_ICON_BASE && item.object instanceof MessagesController.DialogFilter) {
            showYumiSpaceIconDialog((MessagesController.DialogFilter) item.object);
            return;
        }
        if (item.id >= ID_YUMI_SPACE_BASE && item.id < ID_YUMI_SPACE_VISIBLE_BASE
                && item.object instanceof MessagesController.DialogFilter) {
            showYumiSpaceNameDialog((MessagesController.DialogFilter) item.object);
            return;
        }
        if (item.id == ID_APPLY_INTERFACE_STYLE) {
            InterfaceStyle style = stagedStyle;
            if (style != null && style != UiStyleManager.getCurrent()) {
                stagedStyle = null;
                UiStyleManager.setStyle(style);
                updateList();
                animateStyleChange();
            }
            return;
        }
        if (item.id == ID_SAVE_PRESET) {
            showSavePresetDialog();
            return;
        }
        if (item.id >= ID_PRESET_BASE && item.object instanceof UiStylePreset) {
            UiStylePreset preset = (UiStylePreset) item.object;
            stagedStyle = null;
            YumiConfig.setUiVariantProfile(preset.profile);
            UiStyleManager.setStyle(preset.variant);
            updateList();
            animateStyleChange();
            return;
        }
        switch (item.id) {
            case ID_STYLE_MD3:
                stagedStyle = InterfaceStyle.MD3_PIXEL;
                updateList();
                animateStyleChange();
                break;
            case ID_STYLE_GLASS:
                stagedStyle = InterfaceStyle.LIQUID_GLASS_IOS;
                updateList();
                animateStyleChange();
                break;
            case ID_STYLE_YUMI:
                stagedStyle = InterfaceStyle.YUMI;
                updateList();
                animateStyleChange();
                break;
            case ID_STYLE_STANDARD:
                stagedStyle = InterfaceStyle.STANDARD_TELEGRAM;
                updateList();
                animateStyleChange();
                break;
            case ID_DENSITY_COMPACT:
            case ID_DENSITY_COMFORTABLE:
            case ID_DENSITY_SPACIOUS: {
                UiVariantProfile.Density density = item.id == ID_DENSITY_COMPACT
                        ? UiVariantProfile.Density.COMPACT
                        : item.id == ID_DENSITY_SPACIOUS
                        ? UiVariantProfile.Density.SPACIOUS : UiVariantProfile.Density.COMFORTABLE;
                YumiConfig.setUiVariantProfile(UiStyleManager.profile().withDensity(density));
                UiStyleManager.applyProfileChanges();
                updateList();
                break;
            }
            case ID_REDUCED_MOTION: {
                UiVariantProfile profile = UiStyleManager.profile().withReducedMotion(!UiStyleManager.profile().reducedMotion);
                YumiConfig.setUiVariantProfile(profile);
                UiStyleManager.applyProfileChanges();
                updateList();
                break;
            }
            case ID_TEXT_SCALE_COMPACT:
            case ID_TEXT_SCALE_DEFAULT:
            case ID_TEXT_SCALE_LARGE: {
                UiVariantProfile.TextScale scale = item.id == ID_TEXT_SCALE_COMPACT
                        ? UiVariantProfile.TextScale.COMPACT
                        : item.id == ID_TEXT_SCALE_LARGE
                        ? UiVariantProfile.TextScale.LARGE : UiVariantProfile.TextScale.DEFAULT;
                YumiConfig.setUiVariantProfile(UiStyleManager.profile().withTextScale(scale));
                UiStyleManager.applyProfileChanges();
                updateList();
                break;
            }
            case ID_GLASS_EFFECTS: {
                UiVariantProfile profile = UiStyleManager.profile();
                UiVariantProfile.GlassEffects effects = profile.glassEffects == UiVariantProfile.GlassEffects.OFF
                        ? UiVariantProfile.GlassEffects.AUTO : UiVariantProfile.GlassEffects.OFF;
                YumiConfig.setUiVariantProfile(profile.withGlassEffects(effects));
                UiStyleManager.applyProfileChanges();
                updateList();
                break;
            }
            case ID_AVATAR_DEFAULT:
            case ID_AVATAR_CIRCLE:
            case ID_AVATAR_SOFT_SQUARE: {
                UiVariantProfile.AvatarShape shape = item.id == ID_AVATAR_CIRCLE
                        ? UiVariantProfile.AvatarShape.CIRCLE
                        : item.id == ID_AVATAR_SOFT_SQUARE
                        ? UiVariantProfile.AvatarShape.SOFT_SQUARE : UiVariantProfile.AvatarShape.STYLE_DEFAULT;
                YumiConfig.setUiVariantProfile(UiStyleManager.profile().withAvatarShape(shape));
                UiStyleManager.applyProfileChanges();
                updateList();
                break;
            }
            case ID_MESSAGE_SHAPE_DEFAULT:
            case ID_MESSAGE_SHAPE_COMPACT:
            case ID_MESSAGE_SHAPE_ROUNDED: {
                UiVariantProfile.MessageShape shape = item.id == ID_MESSAGE_SHAPE_COMPACT
                        ? UiVariantProfile.MessageShape.COMPACT
                        : item.id == ID_MESSAGE_SHAPE_ROUNDED
                        ? UiVariantProfile.MessageShape.ROUNDED : UiVariantProfile.MessageShape.STYLE_DEFAULT;
                YumiConfig.setUiVariantProfile(UiStyleManager.profile().withMessageShape(shape));
                UiStyleManager.applyProfileChanges();
                updateList();
                break;
            }
            case ID_EXPORT_PROFILE: {
                Intent share = new Intent(Intent.ACTION_SEND);
                share.setType("text/plain");
                share.putExtra(Intent.EXTRA_TEXT, UiStyleManager.profile().toJson());
                getParentActivity().startActivity(Intent.createChooser(share, YumiLocale.getString(R.string.YumiExportInterfaceProfile)));
                break;
            }
            case ID_IMPORT_PROFILE:
                showImportProfileDialog();
                break;
            case ID_RESET_PROFILE:
                new org.telegram.ui.ActionBar.AlertDialog.Builder(getParentActivity(), getResourceProvider())
                        .setTitle(YumiLocale.getString(R.string.YumiResetInterfaceProfile))
                        .setMessage(YumiLocale.getString(R.string.YumiResetInterfaceProfileConfirm))
                        .setNegativeButton(YumiLocale.getString(R.string.Cancel), null)
                        .setPositiveButton(YumiLocale.getString(R.string.Reset), (dialog, which) -> {
                            YumiConfig.setUiVariantProfile(UiVariantProfile.defaults(UiStyleManager.getCurrent()));
                            UiStyleManager.applyProfileChanges();
                            updateList();
                        }).show();
                break;
            case ID_PROFILE_HEADER_DEFAULT:
            case ID_PROFILE_HEADER_COMPACT:
            case ID_PROFILE_HEADER_IDENTITY:
            case ID_PROFILE_HEADER_COVER: {
                UiVariantProfile.ProfileHeaderStyle header = item.id == ID_PROFILE_HEADER_COMPACT
                        ? UiVariantProfile.ProfileHeaderStyle.COMPACT
                        : item.id == ID_PROFILE_HEADER_IDENTITY
                        ? UiVariantProfile.ProfileHeaderStyle.IDENTITY
                        : item.id == ID_PROFILE_HEADER_COVER
                        ? UiVariantProfile.ProfileHeaderStyle.COVER : UiVariantProfile.ProfileHeaderStyle.STYLE_DEFAULT;
                YumiConfig.setUiVariantProfile(UiStyleManager.profile().withProfileHeaderStyle(header));
                UiStyleManager.applyProfileChanges();
                updateList();
                break;
            }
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
        if (item.id >= ID_PRESET_BASE && item.object instanceof UiStylePreset) {
            UiStylePreset preset = (UiStylePreset) item.object;
            new org.telegram.ui.ActionBar.AlertDialog.Builder(getParentActivity(), getResourceProvider())
                    .setTitle(preset.name)
                    .setItems(new CharSequence[] {
                            YumiLocale.getString(R.string.YumiRenameInterfacePreset),
                            YumiLocale.getString(R.string.Delete)
                    }, (dialog, which) -> {
                        if (which == 0) {
                            showRenamePresetDialog(preset);
                        } else {
                            new org.telegram.ui.ActionBar.AlertDialog.Builder(getParentActivity(), getResourceProvider())
                                    .setTitle(YumiLocale.getString(R.string.Delete))
                                    .setMessage(YumiLocale.getString(R.string.YumiDeleteInterfacePresetConfirm))
                                    .setNegativeButton(YumiLocale.getString(R.string.Cancel), null)
                                    .setPositiveButton(YumiLocale.getString(R.string.Delete), (deleteDialog, deleteWhich) -> {
                                        YumiConfig.deleteUiStylePreset(preset.id);
                                        updateList();
                                    }).show();
                        }
                    }).show();
            return true;
        }
        if (item.id >= ID_YUMI_SPACE_BASE && item.id < ID_YUMI_SPACE_VISIBLE_BASE
                && item.object instanceof MessagesController.DialogFilter) {
            MessagesController.DialogFilter filter = (MessagesController.DialogFilter) item.object;
            ArrayList<MessagesController.DialogFilter> filters = MessagesController.getInstance(UserConfig.selectedAccount).getDialogFilters();
            ArrayList<CharSequence> options = new ArrayList<>();
            ArrayList<Integer> actions = new ArrayList<>();
            options.add(YumiLocale.getString(R.string.YumiRenameSpaceAction));
            actions.add(0);
            if (org.telegram.messenger.yumigram.style.YumiSpaceOrder.canMove(
                    UserConfig.selectedAccount, filter.id, -1, filters)) {
                options.add(YumiLocale.getString(R.string.YumiSpaceMoveEarlier));
                actions.add(-1);
            }
            if (org.telegram.messenger.yumigram.style.YumiSpaceOrder.canMove(
                    UserConfig.selectedAccount, filter.id, 1, filters)) {
                options.add(YumiLocale.getString(R.string.YumiSpaceMoveLater));
                actions.add(1);
            }
            new org.telegram.ui.ActionBar.AlertDialog.Builder(getParentActivity(), getResourceProvider())
                    .setTitle(YumiLocale.formatString("YumiSpaceOptionsTitle", R.string.YumiSpaceOptionsTitle, filter.name))
                    .setItems(options.toArray(new CharSequence[0]), (dialog, which) -> {
                        if (which < 0 || which >= actions.size()) return;
                        int action = actions.get(which);
                        if (action == 0) {
                            showYumiSpaceNameDialog(filter);
                        } else if (org.telegram.messenger.yumigram.style.YumiSpaceOrder.move(
                                UserConfig.selectedAccount, filter.id, action, filters)) {
                            updateList();
                            UiStyleManager.applyProfileChanges();
                        }
                    }).show();
            return true;
        }
        return false;
    }

    private void updateList() {
        if (listView != null && listView.adapter != null) {
            listView.adapter.update(true);
        }
    }

    private void showImportProfileDialog() {
        Context context = getParentActivity();
        if (context == null) return;
        EditText input = new EditText(context);
        input.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_MULTI_LINE | InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS);
        input.setMinLines(3);
        input.setMaxLines(8);
        input.setHint(YumiLocale.getString(R.string.YumiImportInterfaceProfileHint));
        input.setTextSize(14);
        input.setPadding(org.telegram.messenger.AndroidUtilities.dp(16), org.telegram.messenger.AndroidUtilities.dp(8),
                org.telegram.messenger.AndroidUtilities.dp(16), org.telegram.messenger.AndroidUtilities.dp(8));
        new org.telegram.ui.ActionBar.AlertDialog.Builder(context, getResourceProvider())
                .setTitle(YumiLocale.getString(R.string.YumiImportInterfaceProfile))
                .setView(input)
                .setNegativeButton(YumiLocale.getString(R.string.Cancel), null)
                .setPositiveButton(YumiLocale.getString(R.string.Import), (dialog, which) -> {
                    String json = input.getText().toString().trim();
                    InterfaceStyle current = UiStyleManager.getCurrent();
                    if (!UiVariantProfile.isCompatibleJson(current, json)) {
                        Toast.makeText(context, YumiLocale.getString(R.string.YumiImportInterfaceProfileInvalid), Toast.LENGTH_SHORT).show();
                        return;
                    }
                    YumiConfig.setUiVariantProfile(UiVariantProfile.fromJson(current, json));
                    UiStyleManager.applyProfileChanges();
                    updateList();
                }).show();
    }

    private void showSavePresetDialog() {
        Context context = getParentActivity();
        if (context == null) return;
        EditText input = new EditText(context);
        input.setSingleLine(true);
        input.setMaxLines(1);
        input.setHint(YumiLocale.getString(R.string.YumiSaveInterfacePresetHint));
        input.setTextSize(16);
        input.setPadding(org.telegram.messenger.AndroidUtilities.dp(16), org.telegram.messenger.AndroidUtilities.dp(8),
                org.telegram.messenger.AndroidUtilities.dp(16), org.telegram.messenger.AndroidUtilities.dp(8));
        new org.telegram.ui.ActionBar.AlertDialog.Builder(context, getResourceProvider())
                .setTitle(YumiLocale.getString(R.string.YumiSaveInterfacePreset))
                .setView(input)
                .setNegativeButton(YumiLocale.getString(R.string.Cancel), null)
                .setPositiveButton(YumiLocale.getString(R.string.Save), (dialog, which) -> {
                    boolean saved = YumiConfig.saveUiStylePreset(UiStyleManager.getCurrent(),
                            input.getText().toString(), UiStyleManager.profile());
                    Toast.makeText(context, YumiLocale.getString(saved
                            ? R.string.YumiInterfacePresetSaved : R.string.YumiInterfacePresetSaveFailed), Toast.LENGTH_SHORT).show();
                    updateList();
                }).show();
    }

    private void showRenamePresetDialog(UiStylePreset preset) {
        Context context = getParentActivity();
        if (context == null) return;
        EditText input = new EditText(context);
        input.setSingleLine(true);
        input.setMaxLines(1);
        input.setText(preset.name);
        input.setSelection(input.length());
        input.setTextSize(16);
        input.setPadding(org.telegram.messenger.AndroidUtilities.dp(16), org.telegram.messenger.AndroidUtilities.dp(8),
                org.telegram.messenger.AndroidUtilities.dp(16), org.telegram.messenger.AndroidUtilities.dp(8));
        new org.telegram.ui.ActionBar.AlertDialog.Builder(context, getResourceProvider())
                .setTitle(YumiLocale.getString(R.string.YumiRenameInterfacePreset))
                .setView(input)
                .setNegativeButton(YumiLocale.getString(R.string.Cancel), null)
                .setPositiveButton(YumiLocale.getString(R.string.Save), (dialog, which) -> {
                    boolean renamed = YumiConfig.renameUiStylePreset(preset.id, input.getText().toString());
                    Toast.makeText(context, YumiLocale.getString(renamed
                            ? R.string.YumiInterfacePresetRenamed : R.string.YumiInterfacePresetSaveFailed), Toast.LENGTH_SHORT).show();
                    updateList();
                }).show();
    }

    private void showYumiSpaceNameDialog(MessagesController.DialogFilter filter) {
        Context context = getParentActivity();
        if (context == null || filter == null) return;
        int account = UserConfig.selectedAccount;
        EditText input = new EditText(context);
        input.setSingleLine(true);
        input.setMaxLines(1);
        input.setText(org.telegram.messenger.yumigram.style.YumiSpaceLabels.hasOverride(account, filter.id)
                ? org.telegram.messenger.yumigram.style.YumiSpaceLabels.get(account, filter.id, "") : "");
        input.setSelection(input.length());
        input.setHint(YumiLocale.getString(R.string.YumiSpaceNameHint));
        input.setTextSize(16);
        input.setPadding(org.telegram.messenger.AndroidUtilities.dp(16), org.telegram.messenger.AndroidUtilities.dp(8),
                org.telegram.messenger.AndroidUtilities.dp(16), org.telegram.messenger.AndroidUtilities.dp(8));
        new org.telegram.ui.ActionBar.AlertDialog.Builder(context, getResourceProvider())
                .setTitle(YumiLocale.formatString("YumiRenameSpace", R.string.YumiRenameSpace, filter.name))
                .setView(input)
                .setNegativeButton(YumiLocale.getString(R.string.Cancel), null)
                .setPositiveButton(YumiLocale.getString(R.string.Save), (dialog, which) -> {
                    org.telegram.messenger.yumigram.style.YumiSpaceLabels.set(account, filter.id,
                            input.getText().toString());
                    updateList();
                    UiStyleManager.applyProfileChanges();
                }).show();
    }

    private void showYumiSpaceIconDialog(MessagesController.DialogFilter filter) {
        Context context = getParentActivity();
        if (context == null || filter == null) return;
        int account = UserConfig.selectedAccount;
        String[] icons = org.telegram.messenger.yumigram.style.YumiSpaceIcons.choices();
        CharSequence[] choices = new CharSequence[icons.length];
        choices[0] = YumiLocale.getString(R.string.YumiSpaceNoIcon);
        for (int i = 1; i < icons.length; i++) {
            choices[i] = icons[i];
        }
        new org.telegram.ui.ActionBar.AlertDialog.Builder(context, getResourceProvider())
                .setTitle(YumiLocale.formatString("YumiSpaceIconTitle", R.string.YumiSpaceIconTitle, filter.name))
                .setItems(choices, (dialog, which) -> {
                    if (which >= 0 && which < icons.length) {
                        org.telegram.messenger.yumigram.style.YumiSpaceIcons.set(account, filter.id, icons[which]);
                        updateList();
                        UiStyleManager.applyProfileChanges();
                    }
                }).show();
    }
}
