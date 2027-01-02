package org.telegram.ui;

import android.content.Context;
import android.content.Intent;
import android.graphics.drawable.GradientDrawable;
import android.text.InputType;
import android.view.Gravity;
import android.view.View;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;

import androidx.core.graphics.ColorUtils;

import org.telegram.messenger.AndroidUtilities;
import org.telegram.messenger.LocaleController;
import org.telegram.messenger.R;
import org.telegram.messenger.MessagesController;
import org.telegram.messenger.UserConfig;
import org.telegram.messenger.yumigram.YumiConfig;
import org.telegram.messenger.yumigram.style.InterfaceLayout;
import org.telegram.messenger.yumigram.style.InterfaceStyle;
import org.telegram.messenger.yumigram.style.InterfaceStyleSelection;
import org.telegram.messenger.yumigram.style.StyleComponentFactory;
import org.telegram.messenger.yumigram.style.StyleSpec;
import org.telegram.messenger.yumigram.style.ThemeRoles;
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
import org.telegram.ui.Components.yumior.YumiorChoiceGroup;
import org.telegram.ui.Components.yumior.YumiorFormControls;
import org.telegram.ui.Components.yumior.YumiorPageDecoration;
import org.telegram.ui.Components.yumior.YumiorStyle;
import org.telegram.ui.Components.yumior.YumiorTokens;
import org.telegram.ui.Cells.TextCell;
import org.telegram.ui.ActionBar.BottomSheet;
import org.telegram.ui.ActionBar.Theme;

import java.util.ArrayList;

/**
 * Dedicated settings screen for Yumigram appearance and interface variants.
 */
public class YumiInterfaceSettingsActivity extends YumiSettingsPage {

    private static final View.AccessibilityDelegate PREVIEW_BUTTON_ACCESSIBILITY = new View.AccessibilityDelegate() {
        @Override
        public void onInitializeAccessibilityNodeInfo(View host,
                android.view.accessibility.AccessibilityNodeInfo info) {
            super.onInitializeAccessibilityNodeInfo(host, info);
            info.setClassName(android.widget.Button.class.getName());
            info.setSelected(host.isSelected());
        }
    };

    private static final int ID_HIDE_STORIES = 10;
    private static final int ID_HIDE_SPONSORED = 11;
    private static final int ID_CONFIRM_VOICE_CALL = 12;
    private static final int ID_PROFILE_V2 = 13;
    private static final int ID_TIKTOK_MEDIA = 14;
    private static final int ID_TIKTOK_AUTO_CAPTION = 15;
    private static final int ID_TIKTOK_CAROUSEL_AUDIO = 16;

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
    private static final int PREVIEW_CARD_WIDTH = 214;
    private static final int PREVIEW_CARD_SIDE_PADDING = 12;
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
    private static final int ID_TOGGLE_SPACE_REORDER = 54;
    private static final int ID_DISCARD_INTERFACE_STYLE = 55;
    private static final int ID_PRESET_BASE = 1000;
    private static final int ID_YUMI_SPACE_BASE = 10000;
    private static final int ID_YUMI_SPACE_VISIBLE_BASE = 20000;
    private static final int ID_YUMI_SPACE_ICON_BASE = 30000;

    private final InterfaceStyleSelection styleSelection = new InterfaceStyleSelection();
    private YumiorPreviewStrip previewCarousel;
    private long previewStudioEpoch;
    private int previewScrollFromStart;
    private InterfaceStyle keyboardFocusAfterStage;
    private enum DetailScope { FULL, CHAT_BEHAVIOR, TIKTOK }
    private final DetailScope detailScope;
    private final String searchQuery;
    private int searchTargetPosition = -1;
    private int queryTargetId;
    private long spaceOwner;
    private boolean spaceReorderMode;
    private boolean tideExplicitStylePreview;
    private int tideChoiceWidthPx;
    private long tideChoiceGeneration;
    private View tideStyleSummaryView;
    private int spaceReorderSectionId = -1;

    public YumiInterfaceSettingsActivity() {
        this(null);
    }

    public YumiInterfaceSettingsActivity(String searchQuery) {
        this(searchQuery, DetailScope.FULL);
    }

    private YumiInterfaceSettingsActivity(String searchQuery, DetailScope detailScope) {
        this.searchQuery = searchQuery == null ? "" : searchQuery.trim().toLowerCase(java.util.Locale.ROOT);
        this.detailScope = detailScope;
    }

    // Orbit and ordinary route entries reuse the same production setting rows
    // and setters, rather than opening an unrelated style picker or cloning prefs.
    static YumiInterfaceSettingsActivity forChatBehavior() {
        return new YumiInterfaceSettingsActivity(null, DetailScope.CHAT_BEHAVIOR);
    }

    static YumiInterfaceSettingsActivity forTikTok() {
        return new YumiInterfaceSettingsActivity(null, DetailScope.TIKTOK);
    }

    /** Hub preview is picker-local; only the existing Apply action persists it. */
    static YumiInterfaceSettingsActivity forStylePreview(InterfaceStyle style) {
        YumiInterfaceSettingsActivity page = new YumiInterfaceSettingsActivity();
        page.tideExplicitStylePreview = true;
        page.styleSelection.stage(style, UiStyleManager.getCurrent());
        return page;
    }

    static int searchFallbackItemId(int id) {
        return id == ID_TIKTOK_AUTO_CAPTION || id == ID_TIKTOK_CAROUSEL_AUDIO ? ID_TIKTOK_MEDIA : 0;
    }

    static int searchItemIdForHistoryTitle(int title) {
        if (title == R.string.YumiChatListDensity) return ID_DENSITY_COMPACT;
        if (title == R.string.YumiInterfaceTextSize) return ID_TEXT_SCALE_COMPACT;
        if (title == R.string.YumiAvatarShape && UiStyleManager.getCurrent() != InterfaceStyle.STANDARD_TELEGRAM)
            return ID_AVATAR_DEFAULT;
        return 0;
    }

    static int searchItemIdForSetting(String key) {
        if (key == null) return 0;
        return switch (key) {
            case "hide_stories" -> ID_HIDE_STORIES;
            case "hide_sponsored" -> ID_HIDE_SPONSORED;
            case "confirm_voice_call" -> ID_CONFIRM_VOICE_CALL;
            case "profile_v2" -> ID_PROFILE_V2;
            case "tiktok_media" -> ID_TIKTOK_MEDIA;
            case "tiktok_auto_caption" -> ID_TIKTOK_AUTO_CAPTION;
            case "tiktok_carousel_audio" -> ID_TIKTOK_CAROUSEL_AUDIO;
            default -> 0;
        };
    }

    @Override
    protected CharSequence getTitle() {
        return YumiLocale.getString(switch (detailScope) {
            case FULL -> R.string.YumiMenuInterface;
            case CHAT_BEHAVIOR -> R.string.YumiOrbitChatBehavior;
            case TIKTOK -> R.string.YumiSectionTikTok;
        });
    }

    @Override
    protected boolean useSimpleActionBar() {
        return true;
    }

    @Override
    public View createView(Context context) {
        setHasOwnBackground(true);
        tideChoiceWidthPx = 0;
        tideChoiceGeneration++;
        spaceOwner = UserConfig.getInstance(currentAccount).getClientUserId();
        fragmentView = super.createView(context);
        listView.setSections();
        org.telegram.ui.Components.yumior.YumiorPageDecoration.flatten(listView);
        if (detailScope != DetailScope.FULL) {
            // Focused pages have no style carousel, space reorder, or search
            // target. The shared native YumiSettingsPage still owns headers.
            listView.allowReorder(false);
            return fragmentView;
        }
        listView.listenReorder(this::whenSpacesReordered);
        listView.allowReorder(spaceReorderMode && searchQuery.isEmpty());
        listView.addOnLayoutChangeListener((v, left, top, right, bottom, oldLeft, oldTop, oldRight, oldBottom) -> {
            if (v != listView) return;
            int width = Math.max(0, right - left - v.getPaddingLeft() - v.getPaddingRight());
            if (width == tideChoiceWidthPx || width == 0) return;
            tideChoiceWidthPx = width;
            tideChoiceGeneration++;
            // First fill is intentionally the native rows until a real measured viewport exists.
            final int account = currentAccount;
            final long owner = UserConfig.getInstance(account).getClientUserId();
            final InterfaceStyle style = UiStyleManager.getCurrent();
            if (!isOrdinaryTideAppearanceRoute() || owner == 0 || owner != spaceOwner
                    || UserConfig.selectedAccount != account || style == InterfaceStyle.STANDARD_TELEGRAM
                    || styleSelection.selected(style) != style) return;
            v.post(() -> {
                if (v != listView || !v.isAttachedToWindow() || width != tideChoiceWidthPx
                        || !isOrdinaryTideAppearanceRoute() || listView.adapter == null || listView.layoutManager == null
                        || currentAccount != account || UserConfig.selectedAccount != account
                        || UserConfig.getInstance(account).getClientUserId() != owner || owner != spaceOwner
                        || UiStyleManager.getCurrent() != style || styleSelection.selected(style) != style) return;
                int first = listView.layoutManager.findFirstVisibleItemPosition();
                UItem anchor = first < 0 ? null : listView.adapter.getItem(first);
                View child = first < 0 ? null : listView.layoutManager.findViewByPosition(first);
                int anchorId = anchor == null ? 0 : anchor.id;
                boolean wasStyleSummary = anchor != null && tideStyleSummaryView != null && anchor.view == tideStyleSummaryView;
                int offset = child == null ? 0 : child.getTop() - listView.getPaddingTop();
                listView.adapter.update(false);
                int target = anchorId == 0 ? -1 : listView.findPositionByItemId(anchorId);
                if (anchorId != 0 && target < 0) target = listView.findPositionByItemId(tideFirstChoiceId(anchorId));
                if (wasStyleSummary) {
                    if (tideStyleSummaryView != null) {
                        for (int i = 0; i < listView.adapter.getItemCount(); i++) {
                            UItem row = listView.adapter.getItem(i);
                            if (row != null && row.view == tideStyleSummaryView) { target = i; break; }
                        }
                    }
                    if (target < 0) target = listView.findPositionByItemId(ID_VARIANT_PREVIEW);
                    if (target < 0) target = listView.findPositionByItemId(ID_STYLE_MD3);
                }
                if (target >= 0) listView.layoutManager.scrollToPositionWithOffset(target, offset);
            });
        });
        revealSearchTarget();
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
        searchTargetPosition = -1;
        queryTargetId = 0;
        tideChoiceGeneration++;
        tideStyleSummaryView = null;
        spaceReorderSectionId = -1;
        if (detailScope != DetailScope.FULL) {
            appendFocusedSettings(items);
            return;
        }
        // --- 0. Interface style ---
        InterfaceStyle currentStyle = UiStyleManager.getCurrent();
        if (currentStyle != InterfaceStyle.YUMI && spaceReorderMode) {
            spaceReorderMode = false;
            if (listView != null) listView.allowReorder(false);
        }
        InterfaceStyle selectedStyle = styleSelection.selected(currentStyle);
        boolean compactTide = isOrdinaryTideAppearanceRoute()
                && currentStyle != InterfaceStyle.STANDARD_TELEGRAM && selectedStyle == currentStyle
                && allPrimaryChoicesFit(getParentActivity());
        if (!compactTide) appendStyleRows(items, currentStyle, selectedStyle);

        if (selectedStyle != currentStyle) {
            items.add(UItem.asShadow(YumiLocale.getString(R.string.YumiStyleApplyBeforeCustomizing)));
        } else if (currentStyle != InterfaceStyle.STANDARD_TELEGRAM) {
            UiVariantProfile profile = UiStyleManager.profile();
            if (compactTide) appendAppliedStyleSummary(items, currentStyle);
            // The compact primary groups already have their own accessible
            // headings. Preserve the umbrella label on the full native fallback.
            if (!compactTide) items.add(UItem.asHeader(YumiLocale.getString(R.string.YumiVariantCustomization)));
            if (!compactTide) appendReducedMotion(items, profile);
            appendPrimaryChoices(items, profile, compactTide);
            if (compactTide) {
                // Keep every native preview, radio and Apply/Discard action in the same scroll.
                appendReducedMotion(items, profile);
                appendStyleRows(items, currentStyle, selectedStyle);
            }
            items.add(UItem.asHeader(YumiLocale.getString(R.string.YumiProfileHeader)));
            markSearchTarget(items, "profile header profile layout identity cover обложка профиля шапка профиля заголовок профілю");
            items.add(radioStyle(ID_PROFILE_HEADER_DEFAULT,
                    profile.profileHeaderStyle == UiVariantProfile.ProfileHeaderStyle.STYLE_DEFAULT, R.string.YumiProfileHeaderDefault));
            items.add(radioStyle(ID_PROFILE_HEADER_COMPACT,
                    profile.profileHeaderStyle == UiVariantProfile.ProfileHeaderStyle.COMPACT, R.string.YumiProfileHeaderCompact));
            items.add(radioStyle(ID_PROFILE_HEADER_IDENTITY,
                    profile.profileHeaderStyle == UiVariantProfile.ProfileHeaderStyle.IDENTITY, R.string.YumiProfileHeaderIdentity));
            items.add(radioStyle(ID_PROFILE_HEADER_COVER,
                    profile.profileHeaderStyle == UiVariantProfile.ProfileHeaderStyle.COVER, R.string.YumiProfileHeaderCover));
            items.add(UItem.asHeader(YumiLocale.getString(R.string.YumiMessageShape)));
            markSearchTarget(items, "message shape bubble shape chat bubbles форма сообщений форма пузырей форма бульбашок форма повідомлень");
            items.add(radioStyle(ID_MESSAGE_SHAPE_DEFAULT,
                    profile.messageShape == UiVariantProfile.MessageShape.STYLE_DEFAULT, R.string.YumiMessageShapeDefault));
            items.add(radioStyle(ID_MESSAGE_SHAPE_COMPACT,
                    profile.messageShape == UiVariantProfile.MessageShape.COMPACT, R.string.YumiMessageShapeCompact));
            items.add(radioStyle(ID_MESSAGE_SHAPE_ROUNDED,
                    profile.messageShape == UiVariantProfile.MessageShape.ROUNDED, R.string.YumiMessageShapeRounded));
            if (currentStyle == InterfaceStyle.LIQUID_GLASS_IOS) {
                markSearchTarget(items, "glass effects blur transparency glass effect скло ефекти размытие прозрачность");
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
                markSearchTarget(items, "spaces folders yumi spaces tabs папки пространства вкладки простори теки");
                int account = currentAccount;
                ArrayList<MessagesController.DialogFilter> filters =
                        MessagesController.getInstance(account).getDialogFilters();
                java.util.List<Integer> customIds = org.telegram.messenger.yumigram.style.YumiSpaceOrder
                        .orderedCustomIds(account, filters);
                boolean showReorder = searchQuery.isEmpty() && customIds.size() > 1 && canEditCurrentSpaces();
                if (showReorder) {
                    items.add(UItem.asButton(ID_TOGGLE_SPACE_REORDER, R.drawable.list_reorder,
                            YumiLocale.getString(spaceReorderMode ? R.string.YumiSpaceReorderDone : R.string.YumiSpaceReorder)));
                    if (spaceReorderMode) {
                        items.add(UItem.asShadow(YumiLocale.getString(R.string.YumiSpaceReorderHint)));
                        spaceReorderSectionId = adapter.reorderSectionStart();
                    }
                } else {
                    spaceReorderMode = false;
                    if (listView != null) listView.allowReorder(false);
                }
                int[] orderedFilters = org.telegram.messenger.yumigram.style.YumiSpaceOrder
                        .orderedIndices(account, filters);
                for (int index : orderedFilters) {
                    MessagesController.DialogFilter filter = filters.get(index);
                    if (filter.id <= 0) {
                        continue;
                    }
                    boolean hasAlias = org.telegram.messenger.yumigram.style.YumiSpaceLabels.hasOverride(account, filter.id);
                    String displayedName = org.telegram.messenger.yumigram.style.YumiSpaceLabels.get(account,
                            filter.id, filter.name);
                    UItem item = spaceReorderMode
                            ? UItem.asButton(ID_YUMI_SPACE_BASE + filter.id, R.drawable.msg_folders_groups, displayedName)
                            : UItem.asButton(ID_YUMI_SPACE_BASE + filter.id,
                                    R.drawable.msg_folders_groups, filter.name,
                                    hasAlias ? displayedName : YumiLocale.getString(R.string.YumiSpaceUseFolderName));
                    item.object = filter;
                    items.add(item);
                    if (spaceReorderMode) continue;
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
                if (spaceReorderSectionId >= 0) adapter.reorderSectionEnd();
            }
        }

        appendChatBehavior(items, true);
        appendTikTok(items, true);
        // The marked index exists only during this fill. Resolve it to an
        // item ID before any asynchronous scroll/highlight is requested.
        if (searchTargetPosition >= 0 && searchTargetPosition < items.size()) {
            queryTargetId = items.get(searchTargetPosition).id;
            if (queryTargetId == 0 && currentStyle == InterfaceStyle.YUMI)
                queryTargetId = ID_STYLE_YUMI; // no editable custom folders
        }
    }

    /** Focused routes deliberately omit the duplicate section title and the
     * Profile V2 appearance switch; the full studio still includes both. */
    private void appendFocusedSettings(ArrayList<UItem> items) {
        if (detailScope == DetailScope.CHAT_BEHAVIOR) appendChatBehavior(items, false);
        else if (detailScope == DetailScope.TIKTOK) appendTikTok(items, false);
    }

    private void appendChatBehavior(ArrayList<UItem> items, boolean fullPage) {
        if (fullPage) items.add(UItem.asHeader(YumiLocale.getString(R.string.YumiSectionUI)));
        items.add(UItem.asCheck(ID_HIDE_STORIES, YumiLocale.getString(R.string.YumiHideStories)).setChecked(YumiConfig.isHideStoriesEnabled()));
        items.add(UItem.asCheck(ID_HIDE_SPONSORED, YumiLocale.getString(R.string.YumiHideSponsored)).setChecked(YumiConfig.isHideSponsoredEnabled()));
        items.add(UItem.asCheck(ID_CONFIRM_VOICE_CALL, YumiLocale.getString(R.string.YumiConfirmVoiceCall)).setChecked(YumiConfig.isConfirmVoiceCallEnabled()));
        if (fullPage) items.add(UItem.asCheck(ID_PROFILE_V2, YumiLocale.getString(R.string.YumiProfileV2)).setChecked(YumiConfig.isProfileV2Enabled()));
        items.add(UItem.asShadow(YumiLocale.getString(R.string.YumiHideStoriesInfo)));
    }

    private void appendTikTok(ArrayList<UItem> items, boolean fullPage) {
        if (fullPage) items.add(UItem.asHeader(YumiLocale.getString(R.string.YumiSectionTikTok)));
        boolean enabled = YumiConfig.isTikTokMediaEnabled();
        items.add(UItem.asCheck(ID_TIKTOK_MEDIA, YumiLocale.getString(R.string.YumiTikTokMedia)).setChecked(enabled));
        if (enabled) {
            items.add(UItem.asCheck(ID_TIKTOK_AUTO_CAPTION, YumiLocale.getString(R.string.YumiTikTokAutoCaption)).setChecked(YumiConfig.isTikTokAutoCaptionEnabled()));
            items.add(UItem.asCheck(ID_TIKTOK_CAROUSEL_AUDIO, YumiLocale.getString(R.string.YumiTikTokCarouselAudio)).setChecked(YumiConfig.isTikTokCarouselAudioEnabled()));
        }
        items.add(UItem.asShadow(YumiLocale.getString(R.string.YumiTikTokMediaInfo)));
    }

    private boolean isOrdinaryTideAppearanceRoute() {
        if (detailScope != DetailScope.FULL) return false;
        return !tideExplicitStylePreview && searchQuery.isEmpty() && searchTitle == 0 && searchItemId == 0;
    }

    private static CharSequence[] tideShortDensityLabels() {
        return new CharSequence[] {
                YumiLocale.getString(R.string.YumiTideDensityCompact),
                YumiLocale.getString(R.string.YumiTideDensityComfortable),
                YumiLocale.getString(R.string.YumiTideDensitySpacious)
        };
    }

    private static CharSequence[] tideShortTextLabels() {
        return new CharSequence[] {
                YumiLocale.getString(R.string.YumiInterfaceTextSizeCompact),
                YumiLocale.getString(R.string.YumiInterfaceTextSizeDefault),
                YumiLocale.getString(R.string.YumiInterfaceTextSizeLarge)
        };
    }

    private static CharSequence[] tideShortAvatarLabels() {
        return new CharSequence[] {
                YumiLocale.getString(R.string.YumiTideAvatarMatchStyle),
                YumiLocale.getString(R.string.YumiTideAvatarCircle),
                YumiLocale.getString(R.string.YumiTideAvatarSoftSquare)
        };
    }

    private boolean allPrimaryChoicesFit(Context context) {
        return tideChoiceWidthPx > 0 && UserConfig.selectedAccount == currentAccount
                && spaceOwner != 0 && UserConfig.getInstance(currentAccount).getClientUserId() == spaceOwner
                && tideDialogProvider() instanceof org.telegram.ui.Components.yumior.YumiorControls
                && YumiorChoiceGroup.fits(context, tideChoiceWidthPx, tideShortDensityLabels())
                && YumiorChoiceGroup.fits(context, tideChoiceWidthPx, tideShortTextLabels())
                && YumiorChoiceGroup.fits(context, tideChoiceWidthPx, tideShortAvatarLabels());
    }

    private void appendStyleRows(ArrayList<UItem> items, InterfaceStyle currentStyle, InterfaceStyle selectedStyle) {
        items.add(UItem.asHeader(YumiLocale.getString(R.string.YumiStyleTitle)));
        markSearchTarget(items, "interface style design theme appearance оформление дизайн оформлення стиль зовнішній вигляд");
        Context previewContext = getParentActivity();
        if (previewContext != null) {
            int previewHeight = previewCardHeight(previewContext);
            UItem previewItem = UItem.asCustomShadow(
                    createVariantPreview(previewContext, currentStyle, selectedStyle, previewHeight), LayoutHelper.WRAP_CONTENT);
            previewItem.id = ID_VARIANT_PREVIEW;
            items.add(previewItem);
        }
        markSearchTarget(items, "md3 pixel material android піксель пиксель матеріал");
        items.add(radioStyle(ID_STYLE_MD3, InterfaceStyle.MD3_PIXEL, R.string.YumiStyleMd3Pixel, selectedStyle));
        markSearchTarget(items, "glass liquid glass ios glass style скло прозорість");
        items.add(radioStyle(ID_STYLE_GLASS, InterfaceStyle.LIQUID_GLASS_IOS, R.string.YumiStyleLiquidGlass, selectedStyle));
        markSearchTarget(items, "yumi personal spaces yumi власний юми");
        items.add(radioStyle(ID_STYLE_YUMI, InterfaceStyle.YUMI, R.string.YumiStyleYumi, selectedStyle));
        markSearchTarget(items, "standard telegram original стандарт телеграм оригінальний");
        items.add(radioStyle(ID_STYLE_STANDARD, InterfaceStyle.STANDARD_TELEGRAM, R.string.YumiStyleStandard, selectedStyle));
        boolean pending = selectedStyle != currentStyle;
        items.add(UItem.asButton(ID_APPLY_INTERFACE_STYLE, R.drawable.msg_check_s,
                pending ? YumiLocale.formatString("YumiApplyNamedInterfaceStyle",
                        R.string.YumiApplyNamedInterfaceStyle, styleTitle(selectedStyle))
                        : YumiLocale.getString(R.string.YumiApplyInterfaceStyle)).setEnabled(pending));
        if (pending) {
            items.add(UItem.asButton(ID_DISCARD_INTERFACE_STYLE,
                    YumiLocale.getString(R.string.YumiDiscardInterfaceSelection)));
        }
        items.add(UItem.asShadow(YumiLocale.getString(R.string.YumiStyleInfo)));

    }

    private void appendReducedMotion(ArrayList<UItem> items, UiVariantProfile profile) {
        markSearchTarget(items, "reduced motion animation animations анимация анімація руху уменьшить движение зменшити рух");
        items.add(UItem.asCheck(ID_REDUCED_MOTION, YumiLocale.getString(R.string.YumiReducedMotion)).setChecked(profile.reducedMotion));
    }

    private void appendAppliedStyleSummary(ArrayList<UItem> items, InterfaceStyle style) {
        Context context = getParentActivity();
        if (context == null) return;
        TextCell summary = new TextCell(context, tideDialogProvider());
        summary.setTextAndValueAndIcon(YumiLocale.getString(R.string.YumiStyleTitle), styleTitle(style),
                R.drawable.yumi_category_interface, false);
        summary.setFocusable(true);
        YumiorTokens t = YumiorTokens.resolve(getResourceProvider());
        org.telegram.ui.ActionBar.ThemeBind.backgroundColor(summary, Theme.key_windowBackgroundWhite, tideDialogProvider());
        summary.setForeground(YumiorStyle.outlineFeedback(t.rowSurface, t.ink, YumiorStyle.CHOICE_RADIUS_DP));
        final long generation = tideChoiceGeneration;
        final int account = currentAccount;
        final long owner = UserConfig.getInstance(account).getClientUserId();
        tideStyleSummaryView = summary;
        summary.setOnClickListener(v -> {
            if (generation != tideChoiceGeneration || !v.isAttachedToWindow()
                    || owner == 0 || owner != spaceOwner || currentAccount != account || UserConfig.selectedAccount != account
                    || UserConfig.getInstance(account).getClientUserId() != owner
                    || listView == null || listView.layoutManager == null || UiStyleManager.getCurrent() != style
                    || styleSelection.selected(style) != style) return;
            int target = listView.findPositionByItemId(ID_VARIANT_PREVIEW);
            if (target < 0) target = listView.findPositionByItemId(ID_STYLE_MD3);
            if (target >= 0) listView.layoutManager.scrollToPositionWithOffset(target, AndroidUtilities.dp(72));
        });
        items.add(UItem.asCustom(summary, LayoutHelper.WRAP_CONTENT));
    }

    private void appendPrimaryChoices(ArrayList<UItem> items, UiVariantProfile profile, boolean compactTide) {
        items.add(UItem.asHeader(YumiLocale.getString(R.string.YumiChatListDensity)));
        markSearchTarget(items, "density spacing compact comfortable spacious плотность отступы щільність відступи");
        appendTideChoice(items, compactTide, tideShortDensityLabels(),
                radioStyle(ID_DENSITY_COMPACT, profile.density == UiVariantProfile.Density.COMPACT, R.string.YumiDensityCompact),
                radioStyle(ID_DENSITY_COMFORTABLE, profile.density == UiVariantProfile.Density.COMFORTABLE, R.string.YumiDensityComfortable),
                radioStyle(ID_DENSITY_SPACIOUS, profile.density == UiVariantProfile.Density.SPACIOUS, R.string.YumiDensitySpacious));
        items.add(UItem.asHeader(YumiLocale.getString(R.string.YumiInterfaceTextSize)));
        markSearchTarget(items, "text size font scale font size размер текста масштаб шрифт розмір тексту масштаб шрифту");
        appendTideChoice(items, compactTide, tideShortTextLabels(),
                radioStyle(ID_TEXT_SCALE_COMPACT, profile.textScale == UiVariantProfile.TextScale.COMPACT, R.string.YumiInterfaceTextSizeCompact),
                radioStyle(ID_TEXT_SCALE_DEFAULT, profile.textScale == UiVariantProfile.TextScale.DEFAULT, R.string.YumiInterfaceTextSizeDefault),
                radioStyle(ID_TEXT_SCALE_LARGE, profile.textScale == UiVariantProfile.TextScale.LARGE, R.string.YumiInterfaceTextSizeLarge));
        items.add(UItem.asHeader(YumiLocale.getString(R.string.YumiAvatarShape)));
        markSearchTarget(items, "avatar shape avatar corners contact picture аватар форма аватара форма контакта");
        appendTideChoice(items, compactTide, tideShortAvatarLabels(),
                radioStyle(ID_AVATAR_DEFAULT, profile.avatarShape == UiVariantProfile.AvatarShape.STYLE_DEFAULT, R.string.YumiAvatarStyleDefault),
                radioStyle(ID_AVATAR_CIRCLE, profile.avatarShape == UiVariantProfile.AvatarShape.CIRCLE, R.string.YumiAvatarStyleCircle),
                radioStyle(ID_AVATAR_SOFT_SQUARE, profile.avatarShape == UiVariantProfile.AvatarShape.SOFT_SQUARE, R.string.YumiAvatarStyleSoftSquare));
    }

    private static int tideFirstChoiceId(int id) {
        return switch (id) {
            case ID_DENSITY_COMPACT, ID_DENSITY_COMFORTABLE, ID_DENSITY_SPACIOUS -> ID_DENSITY_COMPACT;
            case ID_TEXT_SCALE_COMPACT, ID_TEXT_SCALE_DEFAULT, ID_TEXT_SCALE_LARGE -> ID_TEXT_SCALE_COMPACT;
            case ID_AVATAR_DEFAULT, ID_AVATAR_CIRCLE, ID_AVATAR_SOFT_SQUARE -> ID_AVATAR_DEFAULT;
            default -> id;
        };
    }

    private static int tideSelectedChoiceId(int first, UiVariantProfile profile) {
        return switch (first) {
            case ID_DENSITY_COMPACT -> profile.density == UiVariantProfile.Density.COMPACT ? ID_DENSITY_COMPACT
                    : profile.density == UiVariantProfile.Density.SPACIOUS ? ID_DENSITY_SPACIOUS : ID_DENSITY_COMFORTABLE;
            case ID_TEXT_SCALE_COMPACT -> profile.textScale == UiVariantProfile.TextScale.COMPACT ? ID_TEXT_SCALE_COMPACT
                    : profile.textScale == UiVariantProfile.TextScale.LARGE ? ID_TEXT_SCALE_LARGE : ID_TEXT_SCALE_DEFAULT;
            case ID_AVATAR_DEFAULT -> profile.avatarShape == UiVariantProfile.AvatarShape.CIRCLE ? ID_AVATAR_CIRCLE
                    : profile.avatarShape == UiVariantProfile.AvatarShape.SOFT_SQUARE ? ID_AVATAR_SOFT_SQUARE : ID_AVATAR_DEFAULT;
            default -> 0;
        };
    }

    private void appendTideChoice(ArrayList<UItem> items, boolean compactTide, CharSequence[] visibleLabels,
                                  UItem first, UItem second, UItem third) {
        // Exact original UItems preserve IDs, checked state and existing click dispatch.
        UItem[] choices = {first, second, third};
        Context context = getParentActivity();
        if (compactTide && YumiorChoiceGroup.fits(context, tideChoiceWidthPx, visibleLabels)) {
            int selectedId = first.checked ? first.id : second.checked ? second.id : third.checked ? third.id : 0;
            int[] ids = {first.id, second.id, third.id};
            CharSequence[] fullLabels = {first.text, second.text, third.text};
            final int account = currentAccount;
            final long owner = UserConfig.getInstance(account).getClientUserId();
            final long generation = tideChoiceGeneration;
            final InterfaceStyle style = UiStyleManager.getCurrent();
            final View[] group = new View[1];
            YumiorChoiceGroup.MarkerMode markerMode = switch (first.id) {
                case ID_DENSITY_COMPACT -> YumiorChoiceGroup.MarkerMode.DENSITY;
                case ID_TEXT_SCALE_COMPACT -> YumiorChoiceGroup.MarkerMode.TEXT_SIZE;
                case ID_AVATAR_DEFAULT -> YumiorChoiceGroup.MarkerMode.AVATAR;
                default -> YumiorChoiceGroup.MarkerMode.RADIO;
            };
            group[0] = YumiorChoiceGroup.create(context, getResourceProvider(), visibleLabels, fullLabels, ids,
                    selectedId, markerMode, id -> {
                        if (group[0] == null || !group[0].isAttachedToWindow() || listView == null
                                || generation != tideChoiceGeneration || context != getParentActivity()
                                || owner == 0 || owner != spaceOwner || currentAccount != account || UserConfig.selectedAccount != account
                                || UserConfig.getInstance(account).getClientUserId() != owner
                                || !isOrdinaryTideAppearanceRoute() || UiStyleManager.getCurrent() != style
                                || style == InterfaceStyle.STANDARD_TELEGRAM || styleSelection.selected(style) != style
                                || !YumiorChoiceGroup.fits(context, tideChoiceWidthPx, visibleLabels)) return;
                        if (tideSelectedChoiceId(first.id, UiStyleManager.profile()) != selectedId) {
                            updateList();
                            return;
                        }
                        for (UItem choice : choices) {
                            if (choice.id == id) {
                                onClick(choice, group[0], -1, 0f, 0f);
                                return;
                            }
                        }
                    });
            if (group[0] != null) {
                // RecyclerListView checks direct children for clickability before row gestures.
                // The group itself has no action; only its native RadioButtons are accessible/clickable.
                group[0].setClickable(true);
                group[0].setFocusable(false);
                group[0].setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
                UItem groupItem = UItem.asCustom(group[0], LayoutHelper.WRAP_CONTENT);
                groupItem.id = first.id;
                items.add(groupItem);
                return;
            }
        }
        for (UItem choice : choices) items.add(choice);
    }

    @Override int rawSearchTargetId() { return queryTargetId; }

    private void markSearchTarget(ArrayList<UItem> items, String terms) {
        if (searchItemId == 0 && searchTargetPosition < 0 && !searchQuery.isEmpty()
                && org.telegram.messenger.yumigram.settings.YumiSettingsRegistry.matches(searchQuery, terms)) {
            searchTargetPosition = items.size();
        }
    }

    private static UItem radioStyle(int id, InterfaceStyle style, int titleRes, InterfaceStyle current) {
        return UItem.asRadio(id, YumiLocale.getString(titleRes)).setChecked(current == style);
    }

    private static UItem radioStyle(int id, boolean checked, int titleRes) {
        return UItem.asScalableRadio(id, YumiLocale.getString(titleRes)).setChecked(checked);
    }

    private static int previewCardHeight(Context context) {
        float scale = context.getResources().getConfiguration().fontScale;
        return 252 + Math.round(Math.min(1.2f, Math.max(0f, scale - 1f)) * 100f);
    }

    /** Compare the same home screen in each variant before entering its full preview studio. */
    private View createVariantPreview(Context context, InterfaceStyle current, InterfaceStyle selected, int height) {
        if (keyboardFocusAfterStage != selected) keyboardFocusAfterStage = null;
        if (previewCarousel != null) previewScrollFromStart = previewCarousel.offsetFromStart();
        YumiorPreviewStrip scroll = new YumiorPreviewStrip(context, LocaleController.isRTL, previewScrollFromStart);
        previewCarousel = scroll;
        scroll.setClipToPadding(false);
        scroll.setPadding(org.telegram.messenger.AndroidUtilities.dp(16), 0,
                org.telegram.messenger.AndroidUtilities.dp(16), org.telegram.messenger.AndroidUtilities.dp(8));
        LinearLayout row = scroll.row();
        for (InterfaceStyle style : InterfaceStyle.values()) {
            StyleSpec spec = StyleSpec.of(style);
            UiVariantProfile previewProfile = UiStyleManager.profile(style);
            float profileTextScale = previewProfile.textScale.multiplier;
            float previewTextScale = spec.type.textScale * profileTextScale;
            LinearLayout card = new LinearLayout(context);
            card.setOrientation(LinearLayout.VERTICAL);
            card.setPadding(AndroidUtilities.dp(PREVIEW_CARD_SIDE_PADDING), AndroidUtilities.dp(9),
                    AndroidUtilities.dp(PREVIEW_CARD_SIDE_PADDING), AndroidUtilities.dp(9));
            org.telegram.messenger.yumigram.style.ThemeRoles colors = UiStyleManager.theme(getResourceProvider());
            int text = colors.primaryText;
            int secondary = colors.secondaryText;
            int accent = colors.accent;
            GradientDrawable background = org.telegram.messenger.yumigram.style.StyleComponentFactory.createSurface(
                    getResourceProvider(), style, org.telegram.messenger.yumigram.style.StyleComponentFactory.Surface.CARD);
            int backing = Theme.getColor(Theme.key_windowBackgroundGray, getResourceProvider()) | 0xff000000;
            int cardFill = ColorUtils.compositeColors(background.getColor().getDefaultColor(), backing);
            background.setStroke(org.telegram.messenger.AndroidUtilities.dp(selected == style ? 2 : 1),
                    selected == style ? PickerStateColors.withContrast(accent, text, cardFill, 3) : colors.outline);
            card.setBackground(background);
            card.setForeground(Theme.createRadSelectorDrawable(
                    Theme.multAlpha(accent, .14f),
                    org.telegram.messenger.AndroidUtilities.dp(spec.shapes.cardRadius),
                    org.telegram.messenger.AndroidUtilities.dp(spec.shapes.cardRadius)));

            TextView name = new TextView(context);
            name.setText(styleTitle(style));
            name.setTextSize(14 * previewTextScale);
            name.setTypeface(android.graphics.Typeface.create("sans-serif-medium", android.graphics.Typeface.NORMAL));
            name.setTextColor(PickerStateColors.withContrast(text, text, cardFill, 4.5));
            card.addView(name, LayoutHelper.createLinear(-1, -2));
            LinearLayout previewMeta = new LinearLayout(context);
            previewMeta.setOrientation(LinearLayout.HORIZONTAL);
            previewMeta.setGravity(Gravity.CENTER_VERTICAL);
            TextView caption = new TextView(context);
            InterfaceStyleSelection.Status status = styleSelection.status(style, current);
            String state = YumiLocale.getString(switch (status) {
                case ACTIVE -> R.string.YumiStyleActive;
                case AWAITING_APPLY -> R.string.YumiStylePreviewSelected;
                case PREVIEW -> R.string.YumiStylePreview;
            });
            caption.setText(status == InterfaceStyleSelection.Status.ACTIVE ? "●  " + state : state);
            caption.setTextSize(10.5f * previewTextScale);
            caption.setTextColor(PickerStateColors.withContrast(secondary, text, cardFill, 4.5));
            TextView statusChip = null;
            String developmentStatus = "";
            if (style != InterfaceStyle.STANDARD_TELEGRAM) {
                developmentStatus = YumiLocale.getString(R.string.YumiStyleInDevelopment);
                statusChip = new TextView(context);
                statusChip.setText(developmentStatus);
                statusChip.setTextSize(9.5f * previewTextScale);
                int chipTint = Theme.multAlpha(accent, .12f);
                int chipFill = ColorUtils.compositeColors(chipTint, cardFill);
                statusChip.setTextColor(PickerStateColors.withContrast(accent, text, chipFill, 4.5));
                statusChip.setPadding(org.telegram.messenger.AndroidUtilities.dp(7),
                        org.telegram.messenger.AndroidUtilities.dp(3),
                        org.telegram.messenger.AndroidUtilities.dp(7),
                        org.telegram.messenger.AndroidUtilities.dp(3));
                GradientDrawable chipBackground = new GradientDrawable();
                chipBackground.setColor(chipTint);
                chipBackground.setCornerRadius(org.telegram.messenger.AndroidUtilities.dp(999));
                statusChip.setBackground(chipBackground);
            }
            addPreviewStatus(previewMeta, caption, statusChip);
            card.addView(previewMeta, LayoutHelper.createLinear(-1, -2, 0, 1, 0, 5));
            card.setContentDescription(styleTitle(style) + ", " + state
                    + (developmentStatus.isEmpty() ? "" : ", " + developmentStatus)
                    + ". " + YumiLocale.getString(compactHomeDescription(spec.layout.chatList)));
            card.setFocusable(true);
            card.setClickable(true);
            card.setSelected(selected == style);
            card.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_YES);
            card.setAccessibilityDelegate(PREVIEW_BUTTON_ACCESSIBILITY);

            View sample = createCompactHomePreview(context, style, spec.layout.chatList, colors, previewTextScale);
            // Measure the sample's intrinsic content as well as its real
            // share of any extra space; a fixed zero base would permit a
            // tall localized caption to starve the visible illustration.
            card.addView(sample, LayoutHelper.createLinear(-1, LayoutHelper.WRAP_CONTENT, 1f));

            View previewNavigation = createPreviewNavigation(context, style, previewTextScale, colors);
            int dockInset = spec.layout.navigation == InterfaceLayout.Navigation.FLOATING_BAR ? 10 : 0;
            card.addView(previewNavigation, LayoutHelper.createLinear(-1, -2,
                    dockInset, 6, dockInset, 0));
            // The card itself is the only actionable node; the miniature controls are illustrations.
            for (int i = 0; i < card.getChildCount(); i++) {
                card.getChildAt(i).setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO_HIDE_DESCENDANTS);
            }
            card.setOnClickListener(v -> showVariantPreviewStudio(context, style, v));
            if (style == selected && style == keyboardFocusAfterStage) {
                PickerKeyboardFocus.restoreAfterLayout(card, () -> {
                    if (previewCarousel != scroll || keyboardFocusAfterStage != style) return false;
                    keyboardFocusAfterStage = null;
                    return true;
                });
            }
            LinearLayout.LayoutParams cardParams = LayoutHelper.createLinear(PREVIEW_CARD_WIDTH, LayoutHelper.WRAP_CONTENT);
            cardParams.setMarginEnd(AndroidUtilities.dp(8));
            row.addView(card, cardParams);
        }
        scroll.fitCardHeights(AndroidUtilities.dp(height), AndroidUtilities.dp(14));
        return scroll;
    }

    private static void addPreviewStatus(LinearLayout row, TextView caption, TextView chip) {
        if (chip == null) {
            row.addView(caption, LayoutHelper.createLinear(-1, -2));
            return;
        }
        int width = AndroidUtilities.dp(PREVIEW_CARD_WIDTH) - 2 * AndroidUtilities.dp(PREVIEW_CARD_SIDE_PADDING);
        int captionWidth = (int) Math.ceil(android.text.Layout.getDesiredWidth(caption.getText(), caption.getPaint()));
        int chipWidth = (int) Math.ceil(android.text.Layout.getDesiredWidth(chip.getText(), chip.getPaint()))
                + chip.getPaddingLeft() + chip.getPaddingRight();
        int gap = AndroidUtilities.dp(4);
        if (PickerPreviewSizing.stackStatus(width, captionWidth, chipWidth, gap)) {
            row.setOrientation(LinearLayout.VERTICAL);
            row.setGravity(Gravity.START);
            row.addView(caption, LayoutHelper.createLinear(-1, -2));
            LinearLayout.LayoutParams chipParams = LayoutHelper.createLinear(-2, -2, Gravity.START);
            chipParams.topMargin = AndroidUtilities.dp(3);
            row.addView(chip, chipParams);
        } else {
            row.addView(caption, new LinearLayout.LayoutParams(0, -2, 1f));
            LinearLayout.LayoutParams chipParams = LayoutHelper.createLinear(-2, -2, Gravity.CENTER_VERTICAL);
            chipParams.setMarginStart(gap);
            row.addView(chip, chipParams);
        }
    }

    private static int compactHomeDescription(InterfaceLayout.ChatList layout) {
        return switch (layout) {
            case SPACES -> R.string.YumiStylePreviewStructureSpaces;
            case STRUCTURED_ROWS -> R.string.YumiStylePreviewStructureStructured;
            case FLOATING_SURFACE -> R.string.YumiStylePreviewStructureFloating;
            case TELEGRAM_ROWS -> R.string.YumiStylePreviewStructureTelegram;
        };
    }

    private View createCompactHomePreview(Context context, InterfaceStyle style, InterfaceLayout.ChatList layout,
                                          ThemeRoles colors, float textScale) {
        boolean spaces = layout == InterfaceLayout.ChatList.SPACES;
        boolean floating = layout == InterfaceLayout.ChatList.FLOATING_SURFACE;
        boolean structured = layout == InterfaceLayout.ChatList.STRUCTURED_ROWS;
        LinearLayout sample = new LinearLayout(context);
        sample.setOrientation(LinearLayout.VERTICAL);
        sample.setPadding(AndroidUtilities.dp(7), AndroidUtilities.dp(5),
                AndroidUtilities.dp(7), AndroidUtilities.dp(5));
        sample.setBackground(StyleComponentFactory.createSurface(
                getResourceProvider(), style, StyleComponentFactory.Surface.MODULE));

        TextView heading = new TextView(context);
        heading.setText(YumiLocale.getString(R.string.MainTabsChats));
        heading.setTextColor(colors.primaryText);
        heading.setTextSize((floating ? 15 : 13) * textScale);
        heading.setSingleLine(true);
        heading.setEllipsize(android.text.TextUtils.TruncateAt.END);
        heading.setGravity(floating ? Gravity.CENTER_HORIZONTAL : Gravity.START);
        heading.setTypeface(android.graphics.Typeface.create("sans-serif-medium", android.graphics.Typeface.NORMAL));
        sample.addView(heading, LayoutHelper.createLinear(-1, -2, 0, 0, 0, 4));

        if (spaces || structured) {
            // Yumi's first-level spaces appear as modules; MD3 keeps a single structured filter bar.
            LinearLayout filters = new LinearLayout(context);
            filters.setOrientation(LinearLayout.HORIZONTAL);
            if (structured) {
                filters.setBackground(StyleComponentFactory.createSurface(
                        getResourceProvider(), style, StyleComponentFactory.Surface.INPUT));
            }
            int[] titles = {R.string.MainTabsChats, spaces ? R.string.NewsTitle : R.string.MainTabsContacts};
            for (int n = 0; n < titles.length; n++) {
                TextView filter = createPreviewChip(context, style, colors,
                        YumiLocale.getString(titles[n]), n == 0, textScale);
                filter.setSingleLine(true);
                filter.setEllipsize(android.text.TextUtils.TruncateAt.END);
                LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(0, -2, 1f);
                params.setMarginEnd(AndroidUtilities.dp(spaces && n == 0 ? 4 : 0));
                filters.addView(filter, params);
            }
            sample.addView(filters, LayoutHelper.createLinear(-1, -2, 0, 0, 0, 5));
        }

        for (int n = 0; n < 2; n++) {
            String name = YumiLocale.getString(n == 0 ? R.string.YumiStylePreviewProfileName : R.string.NewsTitle);
            String copy = YumiLocale.getString(n == 0 ? R.string.YumiStylePreviewMessage : R.string.YumiStylePreviewChat);
            View chat = createPreviewConversationRow(context, style, colors, name, copy, n == 0 ? "M" : "N", n == 0);
            chat.setMinimumHeight(AndroidUtilities.dp(36));
            if (spaces || floating) {
                chat.setPadding(AndroidUtilities.dp(5), AndroidUtilities.dp(3),
                        AndroidUtilities.dp(5), AndroidUtilities.dp(3));
                chat.setBackground(StyleComponentFactory.createSurface(getResourceProvider(), style,
                        spaces ? StyleComponentFactory.Surface.MODULE : StyleComponentFactory.Surface.CARD));
            } else if (n > 0) {
                View divider = new View(context);
                divider.setBackgroundColor(Theme.multAlpha(colors.outline, structured ? .72f : .37f));
                sample.addView(divider, LayoutHelper.createLinear(-1, 1, 0, 1, 0, 1));
            }
            int inset = floating ? 6 : 0;
            sample.addView(chat, LayoutHelper.createLinear(-1, -2, inset, n == 0 ? 0 : floating ? 6 : spaces ? 4 : 0,
                    inset, 0));
        }
        return sample;
    }

    private void showVariantPreviewStudio(Context context, InterfaceStyle style, View origin) {
        AppearanceDialogOwner modal = new AppearanceDialogOwner(context);
        if (!modal.current() || isPaused() || origin == null || !origin.isAttachedToWindow()) return;
        final long epoch = ++previewStudioEpoch;
        final InterfaceStyle openingStyle = UiStyleManager.getCurrent();
        boolean returnKeyboardFocus = PickerKeyboardFocus.shouldReturnTo(origin);
        StudioContent studio = createStudioContent(context, style);
        BottomSheet.Builder builder = new BottomSheet.Builder(context, false, getResourceProvider())
                .setCustomView(studio.root())
                .setApplyTopPadding(true)
                .setApplyBottomPadding(true);
        builder.setUseFullWidth(true);
        builder.setUseFullscreen(true);
        BottomSheet sheet = builder.create();
        // Only Select creates a pending result. The real native window-dismiss
        // callback (not BottomSheet's early onHide Runnable) consumes it once.
        final boolean[] selection = {false};
        final boolean[] restoreFocus = {false};
        studio.cancel().setOnClickListener(v -> sheet.dismiss());
        studio.select().setOnClickListener(v -> {
            if (selection[0] || sheet.isDismissed() || !sheet.isShowing()
                    || !modal.current() || isPaused() || epoch != previewStudioEpoch
                    || UiStyleManager.getCurrent() != openingStyle) return;
            if (!studio.previewingActive()) {
                selection[0] = true;
                restoreFocus[0] = returnKeyboardFocus && !v.isInTouchMode();
            }
            sheet.dismiss();
        });
        showDialog(sheet, dismissed -> {
            boolean chosen = selection[0];
            selection[0] = false;
            if (dismissed != sheet || !chosen || sheet.isShowing() || !modal.current()
                    || isPaused() || epoch != previewStudioEpoch || UiStyleManager.getCurrent() != openingStyle) return;
            stageStyle(style, restoreFocus[0]);
        });
    }

    private record StudioContent(View root, TextView cancel, TextView select, boolean previewingActive) {}

    private StudioContent createStudioContent(Context context, InterfaceStyle style) {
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

        // The app deliberately disables framework RTL. Share the physical
        // strip and its captured logical direction with the carousel.
        YumiorPreviewStrip tabsScroll = new YumiorPreviewStrip(context, LocaleController.isRTL, 0);
        LinearLayout tabs = tabsScroll.row();
        tabs.setGravity(Gravity.CENTER_VERTICAL);
        android.view.ViewGroup.LayoutParams stripRow = tabs.getLayoutParams();
        stripRow.height = android.view.ViewGroup.LayoutParams.WRAP_CONTENT;
        tabs.setLayoutParams(stripRow);
        tabsScroll.setMinimumHeight(AndroidUtilities.dp(50));
        root.addView(tabsScroll, LayoutHelper.createLinear(-1, LayoutHelper.WRAP_CONTENT));

        ScrollView pageScroll = new ScrollView(context);
        pageScroll.setFillViewport(true);
        pageScroll.setClipToPadding(false);
        pageScroll.setPadding(0, org.telegram.messenger.AndroidUtilities.dp(8), 0,
                org.telegram.messenger.AndroidUtilities.dp(8));
        LinearLayout pageHost = new LinearLayout(context);
        pageHost.setOrientation(LinearLayout.VERTICAL);
        pageScroll.addView(pageHost, new ScrollView.LayoutParams(-1, -1));
        // The Studio's adaptive native viewport below measures the fixed
        // chrome before assigning this sample its actual scrolling height.
        root.addView(pageScroll, LayoutHelper.createLinear(-1, LayoutHelper.WRAP_CONTENT));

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
            tab.setTextSize(14);
            tab.setGravity(Gravity.CENTER);
            tab.setMinWidth(AndroidUtilities.dp(48));
            tab.setMinHeight(AndroidUtilities.dp(48));
            tab.setPadding(AndroidUtilities.dp(12), AndroidUtilities.dp(8),
                    AndroidUtilities.dp(12), AndroidUtilities.dp(8));
            tab.setFocusable(true);
            tab.setClickable(true);
            tab.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_YES);
            tab.setAccessibilityDelegate(PREVIEW_BUTTON_ACCESSIBILITY);
            tab.setOnClickListener(v -> {
                showStudioPage(context, pageHost, pageScroll, tabsScroll, tabViews, selectedPage, page, style, colors);
            });
            tabViews[index] = tab;
            tabs.addView(tab, LayoutHelper.createLinear(LayoutHelper.WRAP_CONTENT,
                    LayoutHelper.WRAP_CONTENT, 0, 0, 6, 0));
        }
        updateStudioTabs(tabViews, 0, style, colors);
        pageHost.addView(createStudioPage(context, style, 0, colors),
                new LinearLayout.LayoutParams(-1, -2));
        final android.view.GestureDetector pageGestures = new android.view.GestureDetector(context,
                new android.view.GestureDetector.SimpleOnGestureListener() {
                    @Override
                    public boolean onDown(android.view.MotionEvent event) {
                        return true;
                    }

                    @Override
                    public boolean onFling(android.view.MotionEvent start, android.view.MotionEvent end,
                                           float velocityX, float velocityY) {
                        if (start == null || end == null) return false;
                        float distanceX = end.getX() - start.getX();
                        float distanceY = end.getY() - start.getY();
                        if (Math.abs(distanceX) < org.telegram.messenger.AndroidUtilities.dp(56)
                                || Math.abs(distanceX) <= Math.abs(distanceY) * 1.25f
                                || Math.abs(velocityX) < org.telegram.messenger.AndroidUtilities.dp(280)) {
                            return false;
                        }
                        boolean rtl = tabsScroll.isAppRtl();
                        int nextPage = StudioSwipeDirection.nextPage(selectedPage[0], tabViews.length, distanceX, rtl);
                        if (nextPage < 0) return false;
                        showStudioPage(context, pageHost, pageScroll, tabsScroll, tabViews, selectedPage, nextPage, style, colors);
                        return true;
                    }
                });
        pageScroll.setOnTouchListener((view, event) -> {
            pageGestures.onTouchEvent(event);
            return false;
        });
        LinearLayout actions = new YumiorPreviewStrip.LogicalRow(context, tabsScroll.isAppRtl());
        actions.setGravity(Gravity.CENTER_VERTICAL);
        TextView cancel = new TextView(context);
        cancel.setText(YumiLocale.getString(R.string.Cancel));
        cancel.setTextSize(15);
        cancel.setGravity(Gravity.CENTER);
        cancel.setTextColor(colors.secondaryText);
        cancel.setBackground(org.telegram.messenger.yumigram.style.StyleComponentFactory.createSurface(
                getResourceProvider(), style, org.telegram.messenger.yumigram.style.StyleComponentFactory.Surface.CARD));
        TextView select = new TextView(context);
        boolean previewingActive = style == UiStyleManager.getCurrent();
        select.setText(YumiLocale.getString(previewingActive ? R.string.Done : R.string.YumiStageInterfaceSelection));
        select.setTextSize(15);
        select.setTypeface(android.graphics.Typeface.create("sans-serif-medium", android.graphics.Typeface.NORMAL));
        select.setGravity(Gravity.CENTER);
        select.setTextColor(colors.primaryText);
        select.setBackground(org.telegram.messenger.yumigram.style.StyleComponentFactory.createSurface(
                getResourceProvider(), style, org.telegram.messenger.yumigram.style.StyleComponentFactory.Surface.MODULE));
        for (TextView action : new TextView[]{cancel, select}) {
            action.setMinHeight(AndroidUtilities.dp(48));
            action.setPadding(AndroidUtilities.dp(8), AndroidUtilities.dp(8),
                    AndroidUtilities.dp(8), AndroidUtilities.dp(8));
            action.setFocusable(true);
            action.setAccessibilityDelegate(PREVIEW_BUTTON_ACCESSIBILITY);
        }
        LinearLayout.LayoutParams actionParams = new LinearLayout.LayoutParams(0, -2, 1f);
        actionParams.setMargins(0, org.telegram.messenger.AndroidUtilities.dp(4),
                org.telegram.messenger.AndroidUtilities.dp(6), org.telegram.messenger.AndroidUtilities.dp(8));
        actions.addView(cancel, actionParams);
        LinearLayout.LayoutParams selectParams = new LinearLayout.LayoutParams(0, -2, 1f);
        selectParams.setMargins(org.telegram.messenger.AndroidUtilities.dp(6),
                org.telegram.messenger.AndroidUtilities.dp(4), 0,
                org.telegram.messenger.AndroidUtilities.dp(8));
        actions.addView(select, selectParams);
        root.addView(actions, LayoutHelper.createLinear(-1, -2));
        View viewport = new YumiorStudioLayout(context, root, pageScroll, AndroidUtilities.dp(48));
        return new StudioContent(viewport, cancel, select, previewingActive);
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
            // The Button role exposes selected separately; avoid announcing
            // the same state twice as an appended spoken label.
            tabs[i].setContentDescription(tabs[i].getText());
        }
    }

    private void showStudioPage(Context context, LinearLayout pageHost, ScrollView pageScroll,
                                YumiorPreviewStrip tabsScroll, TextView[] tabs,
                                int[] selectedPage, int page, InterfaceStyle style,
                                org.telegram.messenger.yumigram.style.ThemeRoles colors) {
        if (page < 0 || page >= tabs.length || selectedPage[0] == page) return;
        selectedPage[0] = page;
        updateStudioTabs(tabs, page, style, colors);
        tabs[page].sendAccessibilityEvent(android.view.accessibility.AccessibilityEvent.TYPE_VIEW_SELECTED);
        tabsScroll.post(() -> {
            if (selectedPage[0] == page && tabsScroll.isAttachedToWindow())
                tabsScroll.centerChild(tabs[page], !UiStyleManager.isReducedMotionEnabled());
        });
        pageHost.animate().cancel();
        boolean reducedMotion = UiStyleManager.isReducedMotionEnabled();
        pageHost.setAlpha(reducedMotion ? 1f : 0f);
        pageHost.removeAllViews();
        pageHost.addView(createStudioPage(context, style, page, colors),
                new LinearLayout.LayoutParams(-1, -2));
        // The preview ScrollView is shared across sample pages. Start a new
        // page at its own top instead of inheriting the preceding scroll.
        pageScroll.scrollTo(0, 0);
        if (reducedMotion) return;
        pageHost.animate().alpha(1f).setDuration(UiStyleManager.duration(style, 180)).setInterpolator(
                org.telegram.messenger.yumigram.style.StyleSpec.of(style).motion.spring
                        ? new CubicBezierInterpolator(0.2f, 1.25f, 0.3f, 1f)
                        : CubicBezierInterpolator.EASE_OUT_QUINT).start();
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
            addPreviewChatHomeHeader(surface, context, style, colors, previewTextScale);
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
                View chat = createPreviewConversationRow(context, style, colors,
                        titles[i], subtitles[i], i == 0 ? "M" : i == 1 ? "S" : "Y", i == 0);
                if (style == InterfaceStyle.YUMI || style == InterfaceStyle.LIQUID_GLASS_IOS) {
                    chat.setPadding(org.telegram.messenger.AndroidUtilities.dp(8),
                            org.telegram.messenger.AndroidUtilities.dp(4),
                            org.telegram.messenger.AndroidUtilities.dp(8),
                            org.telegram.messenger.AndroidUtilities.dp(4));
                    chat.setBackground(org.telegram.messenger.yumigram.style.StyleComponentFactory.createSurface(
                            getResourceProvider(), style, org.telegram.messenger.yumigram.style.StyleComponentFactory.Surface.MODULE));
                }
                int gap = style == InterfaceStyle.YUMI ? 5 : style == InterfaceStyle.LIQUID_GLASS_IOS ? 7 : 1;
                surface.addView(chat, LayoutHelper.createLinear(-1, -2, 0, 0, 0,
                        i == titles.length - 1 ? 0 : gap));
                if ((style == InterfaceStyle.MD3_PIXEL || style == InterfaceStyle.STANDARD_TELEGRAM)
                        && i != titles.length - 1) {
                    View divider = new View(context);
                    divider.setBackgroundColor(Theme.multAlpha(colors.outline,
                            style == InterfaceStyle.MD3_PIXEL ? .45f : .25f));
                    surface.addView(divider, LayoutHelper.createLinear(-1, 1, 0, 0, 0, 3));
                }
            }
        } else if (page == 1) {
            TextView contact = new TextView(context);
            contact.setText(YumiLocale.getString(R.string.YumiStylePreviewProfileName) + "  ·  "
                    + YumiLocale.getString(R.string.YumiStylePreviewChat));
            contact.setTextSize(15 * previewTextScale);
            contact.setTextColor(colors.primaryText);
            surface.addView(contact, LayoutHelper.createLinear(-1, -2, 0, 0, 0, 12));
            addStudioBubble(surface, context, style, colors,
                    YumiLocale.getString(R.string.YumiStylePreviewMessage), Gravity.START, false, 0);
            addStudioBubble(surface, context, style, colors,
                    YumiLocale.getString(R.string.YumiStylePreviewChat), Gravity.START, false, 1);
            addStudioBubble(surface, context, style, colors,
                    YumiLocale.getString(R.string.YumiStylePreviewMessage), Gravity.END, true, 2);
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
            if (style == InterfaceStyle.YUMI) {
                TextView title = new TextView(context);
                title.setText(YumiLocale.getString(R.string.YumiSettings));
                title.setTextSize(20 * previewTextScale);
                title.setTypeface(android.graphics.Typeface.create("sans-serif-medium", android.graphics.Typeface.NORMAL));
                title.setTextColor(colors.primaryText);
                surface.addView(title, LayoutHelper.createLinear(-1, -2, 0, 0, 0, 12));
                LinearLayout shortcuts = new LinearLayout(context);
                shortcuts.setOrientation(LinearLayout.HORIZONTAL);
                String[] quick = {YumiLocale.getString(R.string.YumiMenuAI),
                        YumiLocale.getString(R.string.YumiStyleShort), YumiLocale.getString(R.string.Music)};
                for (int i = 0; i < quick.length; i++) {
                    TextView tile = new TextView(context);
                    tile.setText(quick[i]);
                    tile.setTextSize(10 * previewTextScale);
                    tile.setTextColor(colors.primaryText);
                    tile.setGravity(Gravity.CENTER);
                    tile.setPadding(org.telegram.messenger.AndroidUtilities.dp(4),
                            org.telegram.messenger.AndroidUtilities.dp(8),
                            org.telegram.messenger.AndroidUtilities.dp(4),
                            org.telegram.messenger.AndroidUtilities.dp(8));
                    tile.setBackground(org.telegram.messenger.yumigram.style.StyleComponentFactory.createSurface(
                            getResourceProvider(), style, org.telegram.messenger.yumigram.style.StyleComponentFactory.Surface.MODULE));
                    LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(0,
                            org.telegram.messenger.AndroidUtilities.dp(54), 1f);
                    if (i > 0) params.leftMargin = org.telegram.messenger.AndroidUtilities.dp(5);
                    shortcuts.addView(tile, params);
                }
                surface.addView(shortcuts, LayoutHelper.createLinear(-1, -2, 0, 0, 0, 14));
                addPreviewSectionTitle(surface, YumiLocale.getString(R.string.YumiMenuInterface), colors, previewTextScale);
                addPreviewSettingsRow(surface, style, colors, R.string.YumiMenuInterface, R.string.YumiMenuInterfaceSubtitle, 0, previewTextScale, true);
                addPreviewSettingsRow(surface, style, colors, R.string.YumiMenuAI, R.string.YumiMenuAISubtitle, 1, previewTextScale, true);
                addPreviewSettingsRow(surface, style, colors, R.string.YumiStorageBackup, R.string.YumiBackupDescription, 2, previewTextScale, true);
            } else if (style == InterfaceStyle.MD3_PIXEL) {
                LinearLayout filters = new LinearLayout(context);
                filters.setOrientation(LinearLayout.HORIZONTAL);
                for (int i = 0; i < 3; i++) {
                    TextView chip = new TextView(context);
                    chip.setText(YumiLocale.getString(i == 0 ? R.string.SettingsAccount
                            : i == 1 ? R.string.SettingsPrivacySecurity : R.string.SettingsChat));
                    chip.setTextSize(10 * previewTextScale);
                    chip.setTextColor(i == 0 ? colors.primaryText : colors.secondaryText);
                    chip.setGravity(Gravity.CENTER);
                    chip.setPadding(org.telegram.messenger.AndroidUtilities.dp(9), 0,
                            org.telegram.messenger.AndroidUtilities.dp(9), 0);
                    chip.setBackground(org.telegram.messenger.yumigram.style.StyleComponentFactory.createSurface(
                            getResourceProvider(), style, i == 0
                                    ? org.telegram.messenger.yumigram.style.StyleComponentFactory.Surface.MODULE
                                    : org.telegram.messenger.yumigram.style.StyleComponentFactory.Surface.CARD));
                    LinearLayout.LayoutParams params = LayoutHelper.createLinear(-2, 30, 0, 0, 5, 0, 0);
                    filters.addView(chip, params);
                }
                surface.addView(filters, LayoutHelper.createLinear(-1, -2, 0, 0, 0, 10));
                addPreviewSettingsRow(surface, style, colors, R.string.SettingsAccount, R.string.SettingsAccountInfo, 0, previewTextScale, true);
                addPreviewSettingsRow(surface, style, colors, R.string.SettingsChat, R.string.SettingsChatInfo, 1, previewTextScale, true);
                addPreviewSettingsRow(surface, style, colors, R.string.SettingsPrivacySecurity, R.string.SettingsPrivacySecurityInfo, 2, previewTextScale, true);
            } else if (style == InterfaceStyle.LIQUID_GLASS_IOS) {
                addPreviewSettingsRow(surface, style, colors, R.string.SettingsAccount, R.string.SettingsAccountInfo, 0, previewTextScale, true);
                addPreviewSettingsRow(surface, style, colors, R.string.SettingsNotifications, R.string.SettingsNotificationsInfo, 1, previewTextScale, true);
                addPreviewSettingsRow(surface, style, colors, R.string.SettingsPrivacySecurity, R.string.SettingsPrivacySecurityInfo, 2, previewTextScale, true);
                addPreviewSettingsRow(surface, style, colors, R.string.SettingsData, R.string.SettingsDataInfo, 3, previewTextScale, true);
            } else {
                addPreviewSettingsRow(surface, style, colors, R.string.SettingsAccount, R.string.SettingsAccountInfo, 0, previewTextScale, false);
                addPreviewSettingsRow(surface, style, colors, R.string.SettingsChat, R.string.SettingsChatInfo, 1, previewTextScale, false);
                addPreviewSettingsRow(surface, style, colors, R.string.SettingsPrivacySecurity, R.string.SettingsPrivacySecurityInfo, 2, previewTextScale, false);
                addPreviewSettingsRow(surface, style, colors, R.string.SettingsNotifications, R.string.SettingsNotificationsInfo, 3, previewTextScale, false);
                addPreviewSettingsRow(surface, style, colors, R.string.SettingsData, R.string.SettingsDataInfo, 4, previewTextScale, false);
            }
        } else {
            LinearLayout player = new LinearLayout(context);
            player.setOrientation(LinearLayout.VERTICAL);
            player.setGravity(Gravity.CENTER_HORIZONTAL);
            int size = Math.min(176, Math.max(120, spec.player.coverSize * 3));
            ImageView cover = new ImageView(context);
            cover.setImageResource(R.drawable.yumi_music_note);
            cover.setColorFilter(colors.primaryText);
            cover.setScaleType(ImageView.ScaleType.CENTER_INSIDE);
            int coverInset = org.telegram.messenger.AndroidUtilities.dp(size / 3);
            cover.setPadding(coverInset, coverInset, coverInset, coverInset);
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
            LinearLayout timeline = new LinearLayout(context);
            timeline.setOrientation(LinearLayout.HORIZONTAL);
            timeline.setGravity(Gravity.CENTER_VERTICAL);
            TextView elapsed = new TextView(context);
            elapsed.setText("0:54");
            elapsed.setTextSize(10 * previewTextScale);
            elapsed.setTextColor(colors.secondaryText);
            elapsed.setGravity(Gravity.CENTER_VERTICAL | Gravity.START);
            timeline.addView(elapsed, LayoutHelper.createLinear(34, 30));
            android.widget.SeekBar progress = new android.widget.SeekBar(context);
            progress.setMax(100);
            progress.setProgress(36);
            progress.setProgressTintList(android.content.res.ColorStateList.valueOf(colors.accent));
            progress.setThumbTintList(android.content.res.ColorStateList.valueOf(colors.accent));
            progress.setContentDescription(YumiLocale.getString(R.string.YumiStylePreviewPlayerProgress));
            progress.setOnSeekBarChangeListener(new android.widget.SeekBar.OnSeekBarChangeListener() {
                @Override public void onProgressChanged(android.widget.SeekBar seekBar, int value, boolean fromUser) {
                    int seconds = Math.round(value * 1.5f);
                    elapsed.setText((seconds / 60) + ":" + String.format(java.util.Locale.ROOT, "%02d", seconds % 60));
                }
                @Override public void onStartTrackingTouch(android.widget.SeekBar seekBar) {}
                @Override public void onStopTrackingTouch(android.widget.SeekBar seekBar) {}
            });
            timeline.addView(progress, new LinearLayout.LayoutParams(0,
                    org.telegram.messenger.AndroidUtilities.dp(30), 1f));
            TextView duration = new TextView(context);
            duration.setText("2:30");
            duration.setTextSize(10 * previewTextScale);
            duration.setTextColor(colors.secondaryText);
            duration.setGravity(Gravity.CENTER_VERTICAL | Gravity.END);
            timeline.addView(duration, LayoutHelper.createLinear(34, 30));
            player.addView(timeline, LayoutHelper.createLinear(-1, 30, 0, 0, 0, 12));
            LinearLayout controls = new LinearLayout(context);
            controls.setGravity(Gravity.CENTER);
            controls.setOrientation(LinearLayout.HORIZONTAL);
            controls.addView(previewIcon(context, R.drawable.yumi_track_previous, colors.primaryText),
                    LayoutHelper.createLinear(36, 36, 0, 0, 10, 0, 0));
            ImageView play = previewIcon(context, R.drawable.ic_action_play, colors.primaryText);
            play.setContentDescription(YumiLocale.getString(R.string.YumiStylePreviewPlay));
            play.setFocusable(true);
            play.setClickable(true);
            play.setOnClickListener(v -> {
                boolean isPlaying = Boolean.TRUE.equals(v.getTag());
                v.setTag(!isPlaying);
                play.setImageResource(isPlaying ? R.drawable.ic_action_play : R.drawable.ic_action_pause);
                play.setContentDescription(YumiLocale.getString(isPlaying
                        ? R.string.YumiStylePreviewPlay : R.string.YumiStylePreviewPause));
            });
            controls.addView(play, LayoutHelper.createLinear(42, 36, 0, 0, 10, 0, 0));
            controls.addView(previewIcon(context, R.drawable.yumi_track_next, colors.primaryText),
                    LayoutHelper.createLinear(36, 36));
            player.addView(controls, LayoutHelper.createLinear(-1, 42));
            surface.addView(player, new LinearLayout.LayoutParams(-1, -2));
        }
        return surface;
    }

    private void addPreviewChatHomeHeader(LinearLayout parent, Context context, InterfaceStyle style,
                                         org.telegram.messenger.yumigram.style.ThemeRoles colors,
                                         float textScale) {
        TextView heading = new TextView(context);
        heading.setText(style == InterfaceStyle.YUMI
                ? "Y  ·  " + YumiLocale.getString(R.string.MainTabsChats)
                : YumiLocale.getString(R.string.MainTabsChats));
        heading.setTextSize((style == InterfaceStyle.MD3_PIXEL || style == InterfaceStyle.LIQUID_GLASS_IOS
                ? 25 : style == InterfaceStyle.YUMI ? 20 : 18) * textScale);
        heading.setTypeface(android.graphics.Typeface.create("sans-serif-medium", android.graphics.Typeface.NORMAL));
        heading.setTextColor(colors.primaryText);
        parent.addView(heading, LayoutHelper.createLinear(-1, -2, 0, 0, 0, 7));

        if (style == InterfaceStyle.YUMI) {
            LinearLayout spaces = new LinearLayout(context);
            spaces.setOrientation(LinearLayout.HORIZONTAL);
            int[] labels = {R.string.MainTabsChats, R.string.NewsTitle, R.string.MainTabsContacts};
            for (int i = 0; i < labels.length; i++) {
                TextView space = createPreviewChip(context, style, colors, YumiLocale.getString(labels[i]), i == 0, textScale);
                LinearLayout.LayoutParams params = LayoutHelper.createLinear(-2, 28, 0, 0, 5, 0, 0);
                spaces.addView(space, params);
            }
            parent.addView(spaces, LayoutHelper.createLinear(-1, -2, 0, 0, 0, 9));

            LinearLayout pinned = new LinearLayout(context);
            pinned.setOrientation(LinearLayout.HORIZONTAL);
            pinned.setGravity(Gravity.CENTER_VERTICAL);
            for (int i = 0; i < 4; i++) {
                TextView contact = new TextView(context);
                contact.setText(i == 0 ? "A" : i == 1 ? "M" : i == 2 ? "S" : "+");
                contact.setTextSize(10 * textScale);
                contact.setGravity(Gravity.CENTER);
                contact.setTextColor(colors.primaryText);
                GradientDrawable avatar = new GradientDrawable();
                avatar.setColor(colors.selection);
                avatar.setCornerRadius(org.telegram.messenger.AndroidUtilities.dp(18));
                contact.setBackground(avatar);
                LinearLayout.LayoutParams params = LayoutHelper.createLinear(34, 34, 0, 0, 6, 0, 0);
                pinned.addView(contact, params);
            }
            TextView pinnedLabel = new TextView(context);
            pinnedLabel.setText(YumiLocale.getString(R.string.YumiStylePreviewHome));
            pinnedLabel.setTextSize(10 * textScale);
            pinnedLabel.setTextColor(colors.secondaryText);
            pinned.addView(pinnedLabel, LayoutHelper.createLinear(-2, -2, 0, 4, 0, 0));
            parent.addView(pinned, LayoutHelper.createLinear(-1, -2, 0, 0, 0, 9));
            return;
        }

        TextView search = new TextView(context);
        search.setText(YumiLocale.getString(R.string.Search));
        search.setTextSize(11 * textScale);
        search.setTextColor(colors.secondaryText);
        search.setGravity(Gravity.CENTER_VERTICAL);
        search.setPadding(org.telegram.messenger.AndroidUtilities.dp(11), 0,
                org.telegram.messenger.AndroidUtilities.dp(11), 0);
        search.setBackground(org.telegram.messenger.yumigram.style.StyleComponentFactory.createSurface(
                getResourceProvider(), style, org.telegram.messenger.yumigram.style.StyleComponentFactory.Surface.INPUT));
        int searchHeight = style == InterfaceStyle.MD3_PIXEL ? 42 : style == InterfaceStyle.LIQUID_GLASS_IOS ? 38 : 34;
        parent.addView(search, LayoutHelper.createLinear(-1, searchHeight, 0, 0, 0, 8));

        if (style == InterfaceStyle.MD3_PIXEL) {
            LinearLayout filters = new LinearLayout(context);
            filters.setOrientation(LinearLayout.HORIZONTAL);
            filters.addView(createPreviewChip(context, style, colors,
                    YumiLocale.getString(R.string.MainTabsChats), true, textScale),
                    LayoutHelper.createLinear(-2, 29, 0, 0, 5, 0, 0));
            filters.addView(createPreviewChip(context, style, colors,
                    YumiLocale.getString(R.string.MainTabsContacts), false, textScale),
                    LayoutHelper.createLinear(-2, 29));
            parent.addView(filters, LayoutHelper.createLinear(-1, -2, 0, 0, 0, 7));
        }
    }

    private TextView createPreviewChip(Context context, InterfaceStyle style,
                                       org.telegram.messenger.yumigram.style.ThemeRoles colors,
                                       String title, boolean selected, float textScale) {
        TextView chip = new TextView(context);
        chip.setText(title);
        chip.setTextSize(10 * textScale);
        chip.setTextColor(selected ? colors.primaryText : colors.secondaryText);
        chip.setGravity(Gravity.CENTER);
        chip.setPadding(org.telegram.messenger.AndroidUtilities.dp(9), 0,
                org.telegram.messenger.AndroidUtilities.dp(9), 0);
        chip.setBackground(org.telegram.messenger.yumigram.style.StyleComponentFactory.createSurface(
                getResourceProvider(), style, selected
                        ? org.telegram.messenger.yumigram.style.StyleComponentFactory.Surface.MODULE
                        : org.telegram.messenger.yumigram.style.StyleComponentFactory.Surface.CARD));
        return chip;
    }

    private void addPreviewSectionTitle(LinearLayout parent, String title,
                                       org.telegram.messenger.yumigram.style.ThemeRoles colors,
                                       float textScale) {
        TextView label = new TextView(parent.getContext());
        label.setText(title);
        label.setTextSize(11 * textScale);
        label.setTextColor(colors.secondaryText);
        label.setTypeface(android.graphics.Typeface.create("sans-serif-medium", android.graphics.Typeface.NORMAL));
        parent.addView(label, LayoutHelper.createLinear(-1, -2, 0, 0, 0, 5));
    }

    private void addPreviewSettingsRow(LinearLayout parent, InterfaceStyle style,
                                      org.telegram.messenger.yumigram.style.ThemeRoles colors,
                                      int titleRes, int subtitleRes, int index, float textScale,
                                      boolean card) {
        Context context = parent.getContext();
        LinearLayout row = new LinearLayout(context);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(Gravity.CENTER_VERTICAL);
        int horizontalInset = style == InterfaceStyle.MD3_PIXEL ? 12 : 9;
        row.setPadding(org.telegram.messenger.AndroidUtilities.dp(horizontalInset),
                org.telegram.messenger.AndroidUtilities.dp(6),
                org.telegram.messenger.AndroidUtilities.dp(horizontalInset),
                org.telegram.messenger.AndroidUtilities.dp(6));
        if (card) {
            row.setBackground(org.telegram.messenger.yumigram.style.StyleComponentFactory.createSurface(
                    getResourceProvider(), style, org.telegram.messenger.yumigram.style.StyleComponentFactory.Surface.CARD));
        }
        TextView marker = new TextView(context);
        marker.setText(Integer.toString(index + 1));
        marker.setTextSize(11 * textScale);
        marker.setTypeface(android.graphics.Typeface.create("sans-serif-medium", android.graphics.Typeface.NORMAL));
        marker.setTextColor(colors.accent);
        marker.setGravity(Gravity.CENTER);
        GradientDrawable markerShape = new GradientDrawable();
        markerShape.setColor(colors.selection);
        markerShape.setCornerRadius(org.telegram.messenger.AndroidUtilities.dp(
                style == InterfaceStyle.MD3_PIXEL ? 10 : style == InterfaceStyle.STANDARD_TELEGRAM ? 4 : 15));
        marker.setBackground(markerShape);
        row.addView(marker, LayoutHelper.createLinear(28, 28, 0, 0, 9, 0, 0));

        LinearLayout copy = new LinearLayout(context);
        copy.setOrientation(LinearLayout.VERTICAL);
        TextView title = new TextView(context);
        title.setText(YumiLocale.getString(titleRes));
        title.setTextSize(12 * textScale);
        title.setTextColor(colors.primaryText);
        title.setSingleLine(true);
        title.setEllipsize(android.text.TextUtils.TruncateAt.END);
        TextView subtitle = new TextView(context);
        subtitle.setText(YumiLocale.getString(subtitleRes));
        subtitle.setTextSize(9 * textScale);
        subtitle.setTextColor(colors.secondaryText);
        subtitle.setSingleLine(true);
        subtitle.setEllipsize(android.text.TextUtils.TruncateAt.END);
        copy.addView(title, LayoutHelper.createLinear(-1, -2));
        copy.addView(subtitle, LayoutHelper.createLinear(-1, -2));
        row.addView(copy, new LinearLayout.LayoutParams(0, -2, 1f));
        TextView chevron = new TextView(context);
        chevron.setText("›");
        chevron.setTextSize(18 * textScale);
        chevron.setTextColor(colors.secondaryText);
        chevron.setGravity(Gravity.CENTER);
        row.addView(chevron, LayoutHelper.createLinear(18, 32));
        LinearLayout.LayoutParams params = LayoutHelper.createLinear(-1, -2, 0,
                0, 0, style == InterfaceStyle.LIQUID_GLASS_IOS ? 7 : 2);
        parent.addView(row, params);
        if (!card && style == InterfaceStyle.STANDARD_TELEGRAM) {
            View divider = new View(context);
            divider.setBackgroundColor(colors.outline);
            parent.addView(divider, LayoutHelper.createLinear(-1, 1, 0, 0, 0, 3));
        }
    }

    private ImageView previewIcon(Context context, int drawable, int color) {
        ImageView icon = new ImageView(context);
        icon.setImageResource(drawable);
        icon.setColorFilter(color);
        icon.setScaleType(ImageView.ScaleType.CENTER_INSIDE);
        icon.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
        return icon;
    }

    /** Each card gets the navigation silhouette of its own variant. */
    private View createPreviewNavigation(Context context, InterfaceStyle style, float textScale,
                                         org.telegram.messenger.yumigram.style.ThemeRoles colors) {
        LinearLayout navigation = new LinearLayout(context);
        navigation.setOrientation(LinearLayout.HORIZONTAL);
        navigation.setBaselineAligned(false);
        navigation.setGravity(Gravity.CENTER);
        navigation.setMinimumHeight(AndroidUtilities.dp(style == InterfaceStyle.YUMI ? 38 : 34));
        navigation.setPadding(org.telegram.messenger.AndroidUtilities.dp(4), 0,
                org.telegram.messenger.AndroidUtilities.dp(4), 0);
        navigation.setBackground(org.telegram.messenger.yumigram.style.StyleComponentFactory.createSurface(
                getResourceProvider(), style, org.telegram.messenger.yumigram.style.StyleComponentFactory.Surface.NAVIGATION));

        final int[] icons;
        final String[] labels;
        final boolean labelsVisible;
        final boolean pillSelection;
        if (style == InterfaceStyle.YUMI) {
            icons = new int[]{R.drawable.outline_search_1_24, R.drawable.yumi_category_player, R.drawable.msg_home,
                    R.drawable.msg_add, R.drawable.msg_settings};
            labels = new String[]{YumiLocale.getString(R.string.Search), YumiLocale.getString(R.string.Music),
                    YumiLocale.getString(R.string.YumiSettings), YumiLocale.getString(R.string.YumiStylePreviewHome),
                    YumiLocale.getString(R.string.Settings)};
            labelsVisible = false;
            pillSelection = true;
        } else if (style == InterfaceStyle.LIQUID_GLASS_IOS) {
            icons = new int[]{R.drawable.msg_home, R.drawable.outline_search_1_24,
                    R.drawable.yumi_category_player, R.drawable.msg_contacts};
            labels = new String[]{YumiLocale.getString(R.string.MainTabsChats), YumiLocale.getString(R.string.Search),
                    YumiLocale.getString(R.string.Music), YumiLocale.getString(R.string.MainTabsProfile)};
            labelsVisible = false;
            pillSelection = true;
        } else if (style == InterfaceStyle.MD3_PIXEL) {
            icons = new int[]{R.drawable.msg_home, R.drawable.msg_calls, R.drawable.msg_contacts};
            labels = new String[]{YumiLocale.getString(R.string.MainTabsChats), YumiLocale.getString(R.string.MainTabsCalls),
                    YumiLocale.getString(R.string.MainTabsProfile)};
            labelsVisible = true;
            pillSelection = true;
        } else {
            icons = new int[]{R.drawable.msg_home, R.drawable.msg_contacts, R.drawable.msg_calls, R.drawable.msg_settings};
            labels = new String[]{YumiLocale.getString(R.string.MainTabsChats), YumiLocale.getString(R.string.MainTabsContacts),
                    YumiLocale.getString(R.string.MainTabsCalls), YumiLocale.getString(R.string.Settings)};
            labelsVisible = true;
            pillSelection = false;
        }

        for (int i = 0; i < icons.length; i++) {
            boolean selected = style == InterfaceStyle.YUMI ? i == 2 : i == 0;
            LinearLayout slot = new LinearLayout(context);
            slot.setOrientation(LinearLayout.VERTICAL);
            slot.setGravity(Gravity.CENTER);
            slot.setMinimumHeight(AndroidUtilities.dp(style == InterfaceStyle.YUMI ? 34 : 30));
            ImageView icon = previewIcon(context, icons[i], selected ? colors.accent : colors.secondaryText);
            if (style == InterfaceStyle.YUMI && i == 2) {
                TextView brand = new TextView(context);
                brand.setText("Y");
                brand.setTextColor(colors.primaryText);
                brand.setTextSize(15 * textScale);
                brand.setTypeface(android.graphics.Typeface.create("sans-serif-black", android.graphics.Typeface.NORMAL));
                brand.setGravity(Gravity.CENTER);
                brand.setBackground(org.telegram.messenger.yumigram.style.StyleComponentFactory.createSurface(
                        getResourceProvider(), style, org.telegram.messenger.yumigram.style.StyleComponentFactory.Surface.MODULE));
                slot.addView(brand, LayoutHelper.createLinear(30, 30));
            } else if (pillSelection && selected) {
                FrameLayout iconPill = new FrameLayout(context);
                iconPill.setBackground(org.telegram.messenger.yumigram.style.StyleComponentFactory.createSurface(
                        getResourceProvider(), style, org.telegram.messenger.yumigram.style.StyleComponentFactory.Surface.MODULE));
                iconPill.addView(icon, LayoutHelper.createFrame(20, 20, Gravity.CENTER));
                slot.addView(iconPill, LayoutHelper.createLinear(style == InterfaceStyle.LIQUID_GLASS_IOS ? 34 : 38,
                        style == InterfaceStyle.LIQUID_GLASS_IOS ? 28 : 23));
            } else {
                slot.addView(icon, LayoutHelper.createLinear(20, 22));
            }
            if (labelsVisible) {
                TextView label = new TextView(context);
                label.setText(labels[i]);
                label.setTextSize((style == InterfaceStyle.MD3_PIXEL ? 8 : 7) * textScale);
                label.setGravity(Gravity.CENTER);
                label.setTextColor(selected ? colors.accent : colors.secondaryText);
                label.setMaxLines(2);
                label.setEllipsize(android.text.TextUtils.TruncateAt.END);
                slot.addView(label, LayoutHelper.createLinear(-1, -2));
            }
            slot.setContentDescription(labels[i]);
            navigation.addView(slot, new LinearLayout.LayoutParams(0, -2, 1f));
        }
        return navigation;
    }

    private void addStudioBubble(LinearLayout parent, Context context, InterfaceStyle style,
                                 org.telegram.messenger.yumigram.style.ThemeRoles colors,
                                 String text, int gravity, boolean outgoing, int groupPosition) {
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
        int radius = org.telegram.messenger.AndroidUtilities.dp(UiStyleManager.bubbleRadius(style));
        int near = org.telegram.messenger.AndroidUtilities.dp(UiStyleManager.bubbleNearRadius(style));
        float[] corners = {radius, radius, radius, radius, radius, radius, radius, radius};
        if (groupPosition < 2) {
            boolean rtl = org.telegram.messenger.LocaleController.isRTL;
            int corner;
            if (groupPosition == 0) {
                corner = outgoing ? (rtl ? 4 : 6) : (rtl ? 6 : 4);
            } else {
                corner = outgoing ? (rtl ? 2 : 0) : (rtl ? 0 : 2);
            }
            corners[corner] = corners[corner + 1] = near;
        }
        background.setCornerRadii(corners);
        bubble.setBackground(background);
        int bottomGap = groupPosition == 0 ? 2 : 8;
        parent.addView(bubble, LayoutHelper.createLinear(-2, -2, gravity, 0, 0, 0, bottomGap));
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
        return YumiLocale.getString(styleTitleResource(style));
    }

    private static int styleTitleResource(InterfaceStyle style) {
        return switch (style) {
            case MD3_PIXEL -> R.string.YumiStyleMd3Pixel;
            case LIQUID_GLASS_IOS -> R.string.YumiStyleLiquidGlass;
            case STANDARD_TELEGRAM -> R.string.YumiStyleStandard;
            case YUMI -> R.string.YumiStyleYumi;
        };
    }

    private static int densityTitle(UiVariantProfile.Density density) {
        return switch (density) {
            case COMPACT -> R.string.YumiDensityCompact;
            case COMFORTABLE -> R.string.YumiDensityComfortable;
            case SPACIOUS -> R.string.YumiDensitySpacious;
        };
    }

    private static int textScaleTitle(UiVariantProfile.TextScale scale) {
        return switch (scale) {
            case COMPACT -> R.string.YumiInterfaceTextSizeCompact;
            case DEFAULT -> R.string.YumiInterfaceTextSizeDefault;
            case LARGE -> R.string.YumiInterfaceTextSizeLarge;
        };
    }

    private static int avatarShapeTitle(UiVariantProfile.AvatarShape shape) {
        return switch (shape) {
            case STYLE_DEFAULT -> R.string.YumiAvatarStyleDefault;
            case CIRCLE -> R.string.YumiAvatarStyleCircle;
            case SOFT_SQUARE -> R.string.YumiAvatarStyleSoftSquare;
        };
    }

    private static int messageShapeTitle(UiVariantProfile.MessageShape shape) {
        return switch (shape) {
            case STYLE_DEFAULT -> R.string.YumiMessageShapeDefault;
            case COMPACT -> R.string.YumiMessageShapeCompact;
            case ROUNDED -> R.string.YumiMessageShapeRounded;
        };
    }

    private static int profileHeaderTitle(UiVariantProfile.ProfileHeaderStyle style) {
        return switch (style) {
            case STYLE_DEFAULT -> R.string.YumiProfileHeaderDefault;
            case COMPACT -> R.string.YumiProfileHeaderCompact;
            case IDENTITY -> R.string.YumiProfileHeaderIdentity;
            case COVER -> R.string.YumiProfileHeaderCover;
        };
    }

    private void recordProfileChange(int title, int before, int after) {
        org.telegram.messenger.yumigram.settings.YumiSettingsRegistry.recordNamedChange(
                title, YumiLocale.getString(before), YumiLocale.getString(after));
    }

    private void recordProfileDiff(UiVariantProfile before, UiVariantProfile after) {
        if (before.density != after.density) recordProfileChange(R.string.YumiChatListDensity,
                densityName(before.density), densityName(after.density));
        if (before.textScale != after.textScale) recordProfileChange(R.string.YumiInterfaceTextSize,
                textScaleName(before.textScale), textScaleName(after.textScale));
        if (before.reducedMotion != after.reducedMotion) recordProfileChange(R.string.YumiReducedMotion,
                before.reducedMotion ? R.string.YumiOn : R.string.YumiOff,
                after.reducedMotion ? R.string.YumiOn : R.string.YumiOff);
        if (before.glassEffects != after.glassEffects) recordProfileChange(R.string.YumiGlassEffects,
                before.glassEffects == UiVariantProfile.GlassEffects.AUTO ? R.string.YumiOn : R.string.YumiOff,
                after.glassEffects == UiVariantProfile.GlassEffects.AUTO ? R.string.YumiOn : R.string.YumiOff);
        if (before.avatarShape != after.avatarShape) recordProfileChange(R.string.YumiAvatarShape,
                avatarShapeTitle(before.avatarShape), avatarShapeTitle(after.avatarShape));
        if (before.messageShape != after.messageShape) recordProfileChange(R.string.YumiMessageShape,
                messageShapeTitle(before.messageShape), messageShapeTitle(after.messageShape));
        if (before.profileHeaderStyle != after.profileHeaderStyle) recordProfileChange(R.string.YumiProfileHeader,
                profileHeaderTitle(before.profileHeaderStyle), profileHeaderTitle(after.profileHeaderStyle));
    }

    /** Uses the active style's motion tokens for the visible style-change feedback. */
    private void animateStyleChange() {
        if (listView == null) {
            return;
        }
        listView.animate().cancel();
        if (UiStyleManager.isReducedMotionEnabled()) {
            listView.setAlpha(1f);
            return;
        }
        listView.setAlpha(0.8f);
        listView.animate()
                .alpha(1f)
                .setDuration(UiStyleManager.duration(220))
                .setInterpolator(UiStyleManager.motion().spring
                        ? new CubicBezierInterpolator(0.2f, 1.25f, 0.3f, 1f)
                        : CubicBezierInterpolator.EASE_OUT_QUINT)
                .start();
    }

    private boolean focusedActionCurrent(int id) {
        if (detailScope == DetailScope.FULL) return true;
        if (isFinished || isFinishing() || isPaused() || fragmentView == null || !fragmentView.isAttachedToWindow()
                || currentAccount != UserConfig.selectedAccount || spaceOwner == 0
                || UserConfig.getInstance(currentAccount).getClientUserId() != spaceOwner) return false;
        // A hidden child cannot be toggled by a stale row click after the
        // TikTok parent is disabled. Its saved value is retained for later.
        return switch (detailScope) {
            case FULL -> true;
            case CHAT_BEHAVIOR -> id == ID_HIDE_STORIES || id == ID_HIDE_SPONSORED || id == ID_CONFIRM_VOICE_CALL;
            case TIKTOK -> id == ID_TIKTOK_MEDIA || YumiConfig.isTikTokMediaEnabled()
                    && (id == ID_TIKTOK_AUTO_CAPTION || id == ID_TIKTOK_CAROUSEL_AUDIO);
        };
    }

    @Override
    protected void onClick(UItem item, View view, int position, float x, float y) {
        if (!focusedActionCurrent(item.id)) return;
        // The custom wrapper keeps the first real ID for anchoring, never for a row click.
        if (item.view instanceof YumiorChoiceGroup) return;
        if (item.id == ID_TOGGLE_SPACE_REORDER) {
            if (!canEditCurrentSpaces()) return;
            spaceReorderMode = !spaceReorderMode;
            listView.allowReorder(spaceReorderMode && searchQuery.isEmpty());
            updateList();
            return;
        }
        if (item.id >= ID_YUMI_SPACE_VISIBLE_BASE && item.id < ID_YUMI_SPACE_ICON_BASE
                && item.object instanceof MessagesController.DialogFilter) {
            MessagesController.DialogFilter filter = (MessagesController.DialogFilter) item.object;
            if (!canEditSpace(filter.id)) return;
            int account = currentAccount;
            boolean wasVisible = org.telegram.messenger.yumigram.style.YumiSpaceLabels.isVisible(account, filter.id);
            org.telegram.messenger.yumigram.style.YumiSpaceLabels.setVisible(account, filter.id, !wasVisible);
            org.telegram.messenger.yumigram.settings.YumiSettingsRegistry.recordNamedChange(
                    R.string.YumiSpacesTitle, YumiLocale.getString(wasVisible ? R.string.YumiOn : R.string.YumiOff),
                    YumiLocale.getString(wasVisible ? R.string.YumiOff : R.string.YumiOn));
            refreshYumiSpaces();
            updateList();
            return;
        }
        if (item.id >= ID_YUMI_SPACE_ICON_BASE && item.object instanceof MessagesController.DialogFilter) {
            MessagesController.DialogFilter filter = (MessagesController.DialogFilter) item.object;
            if (!canEditSpace(filter.id)) return;
            showYumiSpaceIconDialog(filter);
            return;
        }
        if (item.id >= ID_YUMI_SPACE_BASE && item.id < ID_YUMI_SPACE_VISIBLE_BASE
                && item.object instanceof MessagesController.DialogFilter) {
            if (spaceReorderMode) return;
            MessagesController.DialogFilter filter = (MessagesController.DialogFilter) item.object;
            if (!canEditSpace(filter.id)) return;
            showYumiSpaceNameDialog(filter);
            return;
        }
        if (item.id == ID_DISCARD_INTERFACE_STYLE) {
            if (styleSelection.discard()) updateList();
            return;
        }
        if (item.id == ID_APPLY_INTERFACE_STYLE) {
            InterfaceStyle style = styleSelection.takeForApply(UiStyleManager.getCurrent());
            if (style != null) {
                org.telegram.messenger.yumigram.settings.YumiSettingsRegistry.recordNamedChange(
                        R.string.YumiStyleTitle, YumiLocale.getString(styleTitleResource(UiStyleManager.getCurrent())),
                        YumiLocale.getString(styleTitleResource(style)));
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
            styleSelection.discard();
            InterfaceStyle beforeStyle = UiStyleManager.getCurrent();
            UiVariantProfile beforeProfile = YumiConfig.getUiVariantProfile(preset.variant);
            if (beforeStyle != preset.variant) {
                org.telegram.messenger.yumigram.settings.YumiSettingsRegistry.recordNamedChange(
                        R.string.YumiStyleTitle, YumiLocale.getString(styleTitleResource(beforeStyle)),
                        preset.name);
            }
            recordProfileDiff(beforeProfile, preset.profile);
            YumiConfig.setUiVariantProfile(preset.profile);
            UiStyleManager.setStyle(preset.variant);
            updateList();
            animateStyleChange();
            return;
        }
        switch (item.id) {
            case ID_STYLE_MD3:
                stageStyle(InterfaceStyle.MD3_PIXEL);
                break;
            case ID_STYLE_GLASS:
                stageStyle(InterfaceStyle.LIQUID_GLASS_IOS);
                break;
            case ID_STYLE_YUMI:
                stageStyle(InterfaceStyle.YUMI);
                break;
            case ID_STYLE_STANDARD:
                stageStyle(InterfaceStyle.STANDARD_TELEGRAM);
                break;
            case ID_DENSITY_COMPACT:
            case ID_DENSITY_COMFORTABLE:
            case ID_DENSITY_SPACIOUS: {
                UiVariantProfile.Density density = item.id == ID_DENSITY_COMPACT
                        ? UiVariantProfile.Density.COMPACT
                        : item.id == ID_DENSITY_SPACIOUS
                        ? UiVariantProfile.Density.SPACIOUS : UiVariantProfile.Density.COMFORTABLE;
                UiVariantProfile before = UiStyleManager.profile();
                if (before.density != density) recordProfileChange(R.string.YumiChatListDensity,
                        densityTitle(before.density), densityTitle(density));
                YumiConfig.setUiVariantProfile(before.withDensity(density));
                UiStyleManager.applyProfileChanges();
                updateList();
                break;
            }
            case ID_REDUCED_MOTION: {
                UiVariantProfile before = UiStyleManager.profile();
                UiVariantProfile profile = before.withReducedMotion(!before.reducedMotion);
                recordProfileChange(R.string.YumiReducedMotion,
                        before.reducedMotion ? R.string.YumiOn : R.string.YumiOff,
                        profile.reducedMotion ? R.string.YumiOn : R.string.YumiOff);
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
                UiVariantProfile before = UiStyleManager.profile();
                if (before.textScale != scale) recordProfileChange(R.string.YumiInterfaceTextSize,
                        textScaleTitle(before.textScale), textScaleTitle(scale));
                YumiConfig.setUiVariantProfile(before.withTextScale(scale));
                UiStyleManager.applyProfileChanges();
                updateList();
                break;
            }
            case ID_GLASS_EFFECTS: {
                UiVariantProfile profile = UiStyleManager.profile();
                UiVariantProfile.GlassEffects effects = profile.glassEffects == UiVariantProfile.GlassEffects.OFF
                        ? UiVariantProfile.GlassEffects.AUTO : UiVariantProfile.GlassEffects.OFF;
                recordProfileChange(R.string.YumiGlassEffects,
                        profile.glassEffects == UiVariantProfile.GlassEffects.OFF ? R.string.YumiOff : R.string.YumiOn,
                        effects == UiVariantProfile.GlassEffects.OFF ? R.string.YumiOff : R.string.YumiOn);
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
                UiVariantProfile before = UiStyleManager.profile();
                if (before.avatarShape != shape) recordProfileChange(R.string.YumiAvatarShape,
                        avatarShapeTitle(before.avatarShape), avatarShapeTitle(shape));
                YumiConfig.setUiVariantProfile(before.withAvatarShape(shape));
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
                UiVariantProfile before = UiStyleManager.profile();
                if (before.messageShape != shape) recordProfileChange(R.string.YumiMessageShape,
                        messageShapeTitle(before.messageShape), messageShapeTitle(shape));
                YumiConfig.setUiVariantProfile(before.withMessageShape(shape));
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
            case ID_RESET_PROFILE: {
                Context context = getParentActivity();
                AppearanceDialogOwner modal = new AppearanceDialogOwner(context);
                if (!modal.current()) break;
                InterfaceStyle resetStyle = UiStyleManager.getCurrent();
                modal.show(new org.telegram.ui.ActionBar.AlertDialog.Builder(context, tideDialogProvider())
                        .setTitle(YumiLocale.getString(R.string.YumiResetInterfaceProfile))
                        .setMessage(YumiLocale.getString(R.string.YumiResetInterfaceProfileConfirm))
                        .setNegativeButton(YumiLocale.getString(R.string.Cancel), null)
                        .setPositiveButton(YumiLocale.getString(R.string.Reset), (dialog, which) -> {
                            if (!modal.accepts(dialog) || UiStyleManager.getCurrent() != resetStyle) return;
                            UiVariantProfile before = UiStyleManager.profile();
                            UiVariantProfile defaults = UiVariantProfile.defaults(resetStyle);
                            if (!before.toJson().equals(defaults.toJson())) recordProfileChange(R.string.YumiStyleTitle,
                                    R.string.YumiCustom, R.string.Default);
                            YumiConfig.setUiVariantProfile(defaults);
                            UiStyleManager.applyProfileChanges();
                            updateList();
                        }));
                break;
            }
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
                UiVariantProfile before = UiStyleManager.profile();
                if (before.profileHeaderStyle != header) recordProfileChange(R.string.YumiProfileHeader,
                        profileHeaderTitle(before.profileHeaderStyle), profileHeaderTitle(header));
                YumiConfig.setUiVariantProfile(before.withProfileHeaderStyle(header));
                UiStyleManager.applyProfileChanges();
                updateList();
                break;
            }
            case ID_HIDE_STORIES:
                org.telegram.messenger.yumigram.settings.YumiSettingsRegistry.setBoolean("hide_stories", !YumiConfig.isHideStoriesEnabled());
                updateList();
                break;
            case ID_HIDE_SPONSORED:
                org.telegram.messenger.yumigram.settings.YumiSettingsRegistry.setBoolean("hide_sponsored", !YumiConfig.isHideSponsoredEnabled());
                updateList();
                break;
            case ID_CONFIRM_VOICE_CALL:
                org.telegram.messenger.yumigram.settings.YumiSettingsRegistry.setBoolean("confirm_voice_call", !YumiConfig.isConfirmVoiceCallEnabled());
                updateList();
                break;
            case ID_PROFILE_V2:
                org.telegram.messenger.yumigram.settings.YumiSettingsRegistry.setBoolean("profile_v2", !YumiConfig.isProfileV2Enabled());
                updateList();
                break;
            case ID_TIKTOK_MEDIA:
                org.telegram.messenger.yumigram.settings.YumiSettingsRegistry.setBoolean("tiktok_media", !YumiConfig.isTikTokMediaEnabled());
                updateList();
                break;
            case ID_TIKTOK_AUTO_CAPTION:
                org.telegram.messenger.yumigram.settings.YumiSettingsRegistry.setBoolean("tiktok_auto_caption", !YumiConfig.isTikTokAutoCaptionEnabled());
                updateList();
                break;
            case ID_TIKTOK_CAROUSEL_AUDIO:
                org.telegram.messenger.yumigram.settings.YumiSettingsRegistry.setBoolean("tiktok_carousel_audio", !YumiConfig.isTikTokCarouselAudioEnabled());
                updateList();
                break;
        }
    }

    @Override
    public void onPause() {
        // BaseFragment dismisses visible dialogs here. Retire a staged preview
        // receipt even if the animation completes after a rapid resume.
        previewStudioEpoch++;
        super.onPause();
    }

    @Override
    public void onFragmentDestroy() {
        previewStudioEpoch++;
        styleSelection.discard();
        previewCarousel = null;
        keyboardFocusAfterStage = null;
        if (listView != null) listView.allowReorder(false);
        super.onFragmentDestroy();
    }

    @Override
    protected boolean onLongClick(UItem item, View view, int position, float x, float y) {
        if (detailScope != DetailScope.FULL) return false;
        Context context = getParentActivity();
        AppearanceDialogOwner modal = new AppearanceDialogOwner(context);
        if (!modal.current() || view == null || !view.isAttachedToWindow()) return false;
        if (item.id >= ID_PRESET_BASE && item.object instanceof UiStylePreset) {
            UiStylePreset preset = (UiStylePreset) item.object;
            modal.show(new org.telegram.ui.ActionBar.AlertDialog.Builder(context, tideDialogProvider())
                    .setTitle(preset.name)
                    .setItems(new CharSequence[] {
                            YumiLocale.getString(R.string.YumiRenameInterfacePreset),
                            YumiLocale.getString(R.string.Delete)
                    }, (dialog, which) -> {
                        if (!modal.accepts(dialog)) return;
                        if (isFinished || getParentActivity() == null) return;
                        // Native AlertDialog invokes this callback before its automatic
                        // dismiss. The next form/confirmation must not overlap it.
                        dialog.dismiss();
                        if (which == 0) {
                            showRenamePresetDialog(preset);
                        } else if (which == 1) {
                            modal.show(new org.telegram.ui.ActionBar.AlertDialog.Builder(context, tideDialogProvider())
                                    .setTitle(YumiLocale.getString(R.string.Delete))
                                    .setMessage(YumiLocale.getString(R.string.YumiDeleteInterfacePresetConfirm))
                                    .setNegativeButton(YumiLocale.getString(R.string.Cancel), null)
                                    .setPositiveButton(YumiLocale.getString(R.string.Delete), (deleteDialog, deleteWhich) -> {
                                        if (!modal.accepts(deleteDialog)) return;
                                        YumiConfig.deleteUiStylePreset(preset.id);
                                        updateList();
                                    }));
                        }
                    }));
            return true;
        }
        if (item.id >= ID_YUMI_SPACE_BASE && item.id < ID_YUMI_SPACE_VISIBLE_BASE
                && item.object instanceof MessagesController.DialogFilter) {
            if (spaceReorderMode) return false;
            MessagesController.DialogFilter filter = (MessagesController.DialogFilter) item.object;
            if (!canEditSpace(filter.id)) return false;
            ArrayList<MessagesController.DialogFilter> filters = MessagesController.getInstance(currentAccount).getDialogFilters();
            ArrayList<CharSequence> options = new ArrayList<>();
            ArrayList<Integer> actions = new ArrayList<>();
            options.add(YumiLocale.getString(R.string.YumiRenameSpaceAction));
            actions.add(0);
            if (org.telegram.messenger.yumigram.style.YumiSpaceOrder.canMove(
                    currentAccount, filter.id, -1, filters)) {
                options.add(YumiLocale.getString(R.string.YumiSpaceMoveEarlier));
                actions.add(-1);
            }
            if (org.telegram.messenger.yumigram.style.YumiSpaceOrder.canMove(
                    currentAccount, filter.id, 1, filters)) {
                options.add(YumiLocale.getString(R.string.YumiSpaceMoveLater));
                actions.add(1);
            }
            modal.show(new org.telegram.ui.ActionBar.AlertDialog.Builder(context, tideDialogProvider())
                    .setTitle(YumiLocale.formatString("YumiSpaceOptionsTitle", R.string.YumiSpaceOptionsTitle, filter.name))
                    .setItems(options.toArray(new CharSequence[0]), (dialog, which) -> {
                        if (!modal.accepts(dialog)) return;
                        if (!canEditSpace(filter.id) || which < 0 || which >= actions.size()) return;
                        int action = actions.get(which);
                        if (action == 0) {
                            if (isFinished || getParentActivity() == null) return;
                            dialog.dismiss();
                            showYumiSpaceNameDialog(filter);
                        } else if (canEditSpace(filter.id)) {
                            // A server sync may have replaced/reordered the
                            // filter array while the options dialog was open.
                            ArrayList<MessagesController.DialogFilter> currentFilters =
                                    MessagesController.getInstance(currentAccount).getDialogFilters();
                            if (!org.telegram.messenger.yumigram.style.YumiSpaceOrder.canMove(
                                    currentAccount, filter.id, action, currentFilters)) return;
                            java.util.List<Integer> before = org.telegram.messenger.yumigram.style.YumiSpaceOrder
                                    .orderedCustomIds(currentAccount, currentFilters);
                            if (org.telegram.messenger.yumigram.style.YumiSpaceOrder.move(
                                    currentAccount, filter.id, action, currentFilters)) {
                                java.util.List<Integer> after = org.telegram.messenger.yumigram.style.YumiSpaceOrder
                                        .orderedCustomIds(currentAccount, currentFilters);
                                org.telegram.messenger.yumigram.settings.YumiSettingsRegistry.recordNamedChange(
                                        R.string.YumiSpacesTitle, describeSpaceOrder(before, currentFilters),
                                        describeSpaceOrder(after, currentFilters));
                                updateList();
                                refreshYumiSpaces();
                            }
                        }
                    }));
            return true;
        }
        return false;
    }

    private boolean canEditCurrentSpaces() {
        return spaceOwner != 0 && currentAccount >= 0 && currentAccount < UserConfig.MAX_ACCOUNT_COUNT
                && UserConfig.selectedAccount == currentAccount
                && UserConfig.getInstance(currentAccount).getClientUserId() == spaceOwner;
    }

    private void whenSpacesReordered(int sectionId, ArrayList<UItem> items) {
        if (sectionId != spaceReorderSectionId || !spaceReorderMode || !canEditCurrentSpaces()) return;
        ArrayList<Integer> requested = new ArrayList<>();
        for (UItem item : items) {
            if (item.object instanceof MessagesController.DialogFilter) {
                MessagesController.DialogFilter filter = (MessagesController.DialogFilter) item.object;
                if (filter.id > 0 && canEditSpace(filter.id)) requested.add(filter.id);
            }
        }
        ArrayList<MessagesController.DialogFilter> filters = MessagesController.getInstance(currentAccount).getDialogFilters();
        java.util.List<Integer> previous = org.telegram.messenger.yumigram.style.YumiSpaceOrder
                .orderedCustomIds(currentAccount, filters);
        if (requested.size() != previous.size() || requested.equals(previous)) return;
        org.telegram.messenger.yumigram.style.YumiSpaceOrder.setCustomOrder(currentAccount, requested, filters);
        org.telegram.messenger.yumigram.settings.YumiSettingsRegistry.recordNamedChange(
                R.string.YumiSpacesTitle, describeSpaceOrder(previous, filters),
                describeSpaceOrder(requested, filters));
        refreshYumiSpaces();
        updateList();
    }

    private String describeSpaceOrder(java.util.List<Integer> ids,
                                      ArrayList<MessagesController.DialogFilter> filters) {
        StringBuilder order = new StringBuilder();
        for (Integer id : ids) {
            if (id == null) continue;
            for (MessagesController.DialogFilter filter : filters) {
                if (filter.id != id) continue;
                if (order.length() > 0) order.append(" → ");
                order.append(org.telegram.messenger.yumigram.style.YumiSpaceLabels.get(
                        currentAccount, filter.id, filter.name));
                break;
            }
        }
        return order.length() == 0 ? YumiLocale.getString(R.string.YumiSpacesTitle) : order.toString();
    }

    /** Refreshes the Yumi folder projection without rebuilding every open screen. */
    private void refreshYumiSpaces() {
        if (currentAccount < 0 || currentAccount >= UserConfig.MAX_ACCOUNT_COUNT) return;
        org.telegram.messenger.NotificationCenter.getInstance(currentAccount)
                .postNotificationName(org.telegram.messenger.NotificationCenter.dialogFiltersUpdated);
    }

    private boolean canEditSpace(int filterId) {
        if (!canEditCurrentSpaces() || filterId <= 0) return false;
        for (MessagesController.DialogFilter filter : MessagesController.getInstance(currentAccount).getDialogFilters())
            if (filter.id == filterId && !filter.isDefault()) return true;
        return false;
    }

    private void stageStyle(InterfaceStyle style) {
        stageStyle(style, false);
    }

    private void stageStyle(InterfaceStyle style, boolean returnKeyboardFocus) {
        if (styleSelection.stage(style, UiStyleManager.getCurrent())) {
            keyboardFocusAfterStage = returnKeyboardFocus ? style : null;
            updateList();
        }
    }

    private void updateList() {
        if (listView != null && listView.adapter != null) {
            listView.adapter.update(true);
        }
    }

    /** Dialog callbacks belong to this attached page and account, not to a
     * stale activity window or a replacement settings view. */
    private final class AppearanceDialogOwner {
        private final Context context;
        private final View page = fragmentView;
        private final int account = currentAccount;
        private final long owner = UserConfig.getInstance(account).getClientUserId();

        AppearanceDialogOwner(Context context) {
            this.context = context;
        }

        boolean current() {
            return context != null && !isFinished && getParentActivity() == context
                    && page != null && fragmentView == page && page.isAttachedToWindow()
                    && currentAccount == account && UserConfig.selectedAccount == account
                    && UserConfig.getInstance(account).getClientUserId() == owner;
        }

        // Item clicks use Android DialogInterface; action buttons use the
        // native Telegram AlertDialog type. Reject foreign dialog instances.
        boolean accepts(android.content.DialogInterface candidate) {
            if (!(candidate instanceof org.telegram.ui.ActionBar.AlertDialog)) return false;
            org.telegram.ui.ActionBar.AlertDialog dialog =
                    (org.telegram.ui.ActionBar.AlertDialog) candidate;
            return current() && !dialog.isDismissed() && dialog.isShowing();
        }

        void show(org.telegram.ui.ActionBar.AlertDialog.Builder builder) {
            if (current()) showDialog(builder.create());
        }
    }

    private void showImportProfileDialog() {
        Context context = getParentActivity();
        if (context == null) return;
        AppearanceDialogOwner modal = new AppearanceDialogOwner(context);
        if (!modal.current()) return;
        EditText input = new EditText(context);
        input.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_MULTI_LINE | InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS);
        input.setMinLines(3);
        input.setMaxLines(8);
        input.setHint(YumiLocale.getString(R.string.YumiImportInterfaceProfileHint));
        input.setTextSize(14);
        input.setPadding(org.telegram.messenger.AndroidUtilities.dp(16), org.telegram.messenger.AndroidUtilities.dp(8),
                org.telegram.messenger.AndroidUtilities.dp(16), org.telegram.messenger.AndroidUtilities.dp(8));
        modal.show(new org.telegram.ui.ActionBar.AlertDialog.Builder(context, tideDialogProvider())
                .setTitle(YumiLocale.getString(R.string.YumiImportInterfaceProfile))
                .setView(YumiorFormControls.dialogInput(input, tideDialogProvider(), true, true))
                .setNegativeButton(YumiLocale.getString(R.string.Cancel), null)
                .setPositiveButton(YumiLocale.getString(R.string.YumiImportProfilePreviewAction), (dialog, which) -> {
                    if (!modal.accepts(dialog)) return;
                    if (dialog.isDismissed() || isFinished || getParentActivity() != context) return;
                    String json = input.getText().toString().trim();
                    InterfaceStyle current = UiStyleManager.getCurrent();
                    if (!UiVariantProfile.isCompatibleJson(current, json)) {
                        Toast.makeText(context, YumiLocale.getString(R.string.YumiImportInterfaceProfileInvalid), Toast.LENGTH_SHORT).show();
                        return;
                    }
                    UiVariantProfile before = UiStyleManager.profile(current);
                    UiVariantProfile imported = UiVariantProfile.fromJson(current, json);
                    String preview = profileImportPreview(before, imported);
                    // Both the no-change notice and review are separate windows.
                    // The parsed profile is local; no settings write until confirmed.
                    dialog.dismiss();
                    if (isFinished || getParentActivity() != context || !modal.current()) return;
                    if (preview.isEmpty()) {
                        modal.show(new org.telegram.ui.ActionBar.AlertDialog.Builder(context, tideDialogProvider())
                                .setTitle(YumiLocale.getString(R.string.YumiImportInterfaceProfile))
                                .setMessage(YumiLocale.getString(R.string.YumiProfileNoChanges))
                                .setPositiveButton(YumiLocale.getString(R.string.OK), null));
                        return;
                    }
                    modal.show(new org.telegram.ui.ActionBar.AlertDialog.Builder(context, tideDialogProvider())
                            .setTitle(YumiLocale.getString(R.string.YumiImportInterfaceProfile))
                            .setMessage(preview)
                            .setNegativeButton(YumiLocale.getString(R.string.Cancel), null)
                            .setPositiveButton(YumiLocale.getString(R.string.Import), (previewDialog, previewWhich) -> {
                                if (!modal.accepts(previewDialog)) return;
                                if (previewDialog.isDismissed() || isFinished || getParentActivity() != context) return;
                                if (UiStyleManager.getCurrent() != current) {
                                    Toast.makeText(context, YumiLocale.getString(R.string.YumiImportInterfaceProfileInvalid), Toast.LENGTH_SHORT).show();
                                    return;
                                }
                                recordProfileDiff(UiStyleManager.profile(), imported);
                                YumiConfig.setUiVariantProfile(imported);
                                UiStyleManager.applyProfileChanges();
                                updateList();
                            }));
                }));
    }

    private String profileImportPreview(UiVariantProfile before, UiVariantProfile after) {
        StringBuilder changes = new StringBuilder();
        if (before.density != after.density) appendProfileChange(changes, R.string.YumiChatListDensity,
                densityName(before.density), densityName(after.density));
        if (before.textScale != after.textScale) appendProfileChange(changes, R.string.YumiInterfaceTextSize,
                textScaleName(before.textScale), textScaleName(after.textScale));
        if (before.reducedMotion != after.reducedMotion) appendProfileChange(changes, R.string.YumiReducedMotion,
                before.reducedMotion ? R.string.YumiOn : R.string.YumiOff,
                after.reducedMotion ? R.string.YumiOn : R.string.YumiOff);
        if (before.glassEffects != after.glassEffects) appendProfileChange(changes, R.string.YumiGlassEffects,
                before.glassEffects == UiVariantProfile.GlassEffects.AUTO ? R.string.YumiOn : R.string.YumiOff,
                after.glassEffects == UiVariantProfile.GlassEffects.AUTO ? R.string.YumiOn : R.string.YumiOff);
        if (before.avatarShape != after.avatarShape) appendProfileChange(changes, R.string.YumiAvatarShape,
                avatarName(before.avatarShape), avatarName(after.avatarShape));
        if (before.messageShape != after.messageShape) appendProfileChange(changes, R.string.YumiMessageShape,
                messageShapeName(before.messageShape), messageShapeName(after.messageShape));
        if (before.profileHeaderStyle != after.profileHeaderStyle) appendProfileChange(changes, R.string.YumiProfileHeader,
                profileHeaderName(before.profileHeaderStyle), profileHeaderName(after.profileHeaderStyle));
        return changes.toString();
    }

    private void appendProfileChange(StringBuilder changes, int title, int before, int after) {
        appendProfileChange(changes, YumiLocale.getString(title), YumiLocale.getString(before), YumiLocale.getString(after));
    }

    private void appendProfileChange(StringBuilder changes, String title, int before, int after) {
        appendProfileChange(changes, title, YumiLocale.getString(before), YumiLocale.getString(after));
    }

    private void appendProfileChange(StringBuilder changes, String title, String before, String after) {
        changes.append(title).append(" · ").append(before).append(" → ").append(after).append('\n');
    }

    private int densityName(UiVariantProfile.Density value) {
        return switch (value) {
            case COMPACT -> R.string.YumiDensityCompact;
            case SPACIOUS -> R.string.YumiDensitySpacious;
            default -> R.string.YumiDensityComfortable;
        };
    }

    private int textScaleName(UiVariantProfile.TextScale value) {
        return switch (value) {
            case COMPACT -> R.string.YumiInterfaceTextSizeCompact;
            case LARGE -> R.string.YumiInterfaceTextSizeLarge;
            default -> R.string.YumiInterfaceTextSizeDefault;
        };
    }

    private int avatarName(UiVariantProfile.AvatarShape value) {
        return switch (value) {
            case CIRCLE -> R.string.YumiAvatarStyleCircle;
            case SOFT_SQUARE -> R.string.YumiAvatarStyleSoftSquare;
            default -> R.string.YumiAvatarStyleDefault;
        };
    }

    private int messageShapeName(UiVariantProfile.MessageShape value) {
        return switch (value) {
            case COMPACT -> R.string.YumiMessageShapeCompact;
            case ROUNDED -> R.string.YumiMessageShapeRounded;
            default -> R.string.YumiMessageShapeDefault;
        };
    }

    private int profileHeaderName(UiVariantProfile.ProfileHeaderStyle value) {
        return switch (value) {
            case COMPACT -> R.string.YumiProfileHeaderCompact;
            case IDENTITY -> R.string.YumiProfileHeaderIdentity;
            case COVER -> R.string.YumiProfileHeaderCover;
            default -> R.string.YumiProfileHeaderDefault;
        };
    }

    private void showSavePresetDialog() {
        Context context = getParentActivity();
        if (context == null) return;
        AppearanceDialogOwner modal = new AppearanceDialogOwner(context);
        if (!modal.current()) return;
        EditText input = new EditText(context);
        input.setSingleLine(true);
        input.setMaxLines(1);
        input.setHint(YumiLocale.getString(R.string.YumiSaveInterfacePresetHint));
        input.setTextSize(16);
        input.setPadding(org.telegram.messenger.AndroidUtilities.dp(16), org.telegram.messenger.AndroidUtilities.dp(8),
                org.telegram.messenger.AndroidUtilities.dp(16), org.telegram.messenger.AndroidUtilities.dp(8));
        modal.show(new org.telegram.ui.ActionBar.AlertDialog.Builder(context, tideDialogProvider())
                .setTitle(YumiLocale.getString(R.string.YumiSaveInterfacePreset))
                .setView(YumiorFormControls.dialogInput(input, tideDialogProvider(), false, false))
                .setNegativeButton(YumiLocale.getString(R.string.Cancel), null)
                .setPositiveButton(YumiLocale.getString(R.string.Save), (dialog, which) -> {
                    if (!modal.accepts(dialog)) return;
                    boolean saved = YumiConfig.saveUiStylePreset(UiStyleManager.getCurrent(),
                            input.getText().toString(), UiStyleManager.profile());
                    Toast.makeText(context, YumiLocale.getString(saved
                            ? R.string.YumiInterfacePresetSaved : R.string.YumiInterfacePresetSaveFailed), Toast.LENGTH_SHORT).show();
                    updateList();
                }));
    }

    private void showRenamePresetDialog(UiStylePreset preset) {
        Context context = getParentActivity();
        if (context == null) return;
        AppearanceDialogOwner modal = new AppearanceDialogOwner(context);
        if (!modal.current()) return;
        EditText input = new EditText(context);
        input.setSingleLine(true);
        input.setMaxLines(1);
        input.setText(preset.name);
        input.setSelection(input.length());
        input.setHint(YumiLocale.getString(R.string.YumiSaveInterfacePresetHint));
        input.setTextSize(16);
        input.setPadding(org.telegram.messenger.AndroidUtilities.dp(16), org.telegram.messenger.AndroidUtilities.dp(8),
                org.telegram.messenger.AndroidUtilities.dp(16), org.telegram.messenger.AndroidUtilities.dp(8));
        modal.show(new org.telegram.ui.ActionBar.AlertDialog.Builder(context, tideDialogProvider())
                .setTitle(YumiLocale.getString(R.string.YumiRenameInterfacePreset))
                .setView(YumiorFormControls.dialogInput(input, tideDialogProvider(), false, false))
                .setNegativeButton(YumiLocale.getString(R.string.Cancel), null)
                .setPositiveButton(YumiLocale.getString(R.string.Save), (dialog, which) -> {
                    if (!modal.accepts(dialog)) return;
                    boolean renamed = YumiConfig.renameUiStylePreset(preset.id, input.getText().toString());
                    Toast.makeText(context, YumiLocale.getString(renamed
                            ? R.string.YumiInterfacePresetRenamed : R.string.YumiInterfacePresetSaveFailed), Toast.LENGTH_SHORT).show();
                    updateList();
                }));
    }

    private void showYumiSpaceNameDialog(MessagesController.DialogFilter filter) {
        Context context = getParentActivity();
        if (context == null || filter == null || !canEditSpace(filter.id)) return;
        AppearanceDialogOwner modal = new AppearanceDialogOwner(context);
        if (!modal.current()) return;
        int account = currentAccount;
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
        modal.show(new org.telegram.ui.ActionBar.AlertDialog.Builder(context, tideDialogProvider())
                .setTitle(YumiLocale.formatString("YumiRenameSpace", R.string.YumiRenameSpace, filter.name))
                .setView(YumiorFormControls.dialogInput(input, tideDialogProvider(), false, false))
                .setNegativeButton(YumiLocale.getString(R.string.Cancel), null)
                .setPositiveButton(YumiLocale.getString(R.string.Save), (dialog, which) -> {
                    if (!modal.accepts(dialog)) return;
                    if (!canEditSpace(filter.id)) return;
                    String previousName = org.telegram.messenger.yumigram.style.YumiSpaceLabels.get(account, filter.id, "");
                    String newName = org.telegram.messenger.yumigram.style.YumiSpaceLabels.sanitize(input.getText().toString());
                    org.telegram.messenger.yumigram.style.YumiSpaceLabels.set(account, filter.id,
                            newName);
                    if (!previousName.equals(newName)) {
                        org.telegram.messenger.yumigram.settings.YumiSettingsRegistry.recordNamedChange(
                                R.string.YumiSpacesTitle,
                                YumiLocale.getString(previousName.isEmpty()
                                        ? R.string.YumiHistoryDefaultValue : R.string.YumiHistoryCustomValue),
                                YumiLocale.getString(newName.isEmpty()
                                        ? R.string.YumiHistoryDefaultValue : R.string.YumiHistoryUpdatedValue));
                    }
                    updateList();
                    refreshYumiSpaces();
                }));
    }

    private void showYumiSpaceIconDialog(MessagesController.DialogFilter filter) {
        Context context = getParentActivity();
        if (context == null || filter == null || !canEditSpace(filter.id)) return;
        AppearanceDialogOwner modal = new AppearanceDialogOwner(context);
        if (!modal.current()) return;
        int account = currentAccount;
        String[] icons = org.telegram.messenger.yumigram.style.YumiSpaceIcons.choices();
        CharSequence[] choices = new CharSequence[icons.length];
        choices[0] = YumiLocale.getString(R.string.YumiSpaceNoIcon);
        for (int i = 1; i < icons.length; i++) {
            choices[i] = icons[i];
        }
        modal.show(new org.telegram.ui.ActionBar.AlertDialog.Builder(context, tideDialogProvider())
                .setTitle(YumiLocale.formatString("YumiSpaceIconTitle", R.string.YumiSpaceIconTitle, filter.name))
                .setItems(choices, (dialog, which) -> {
                    if (!modal.accepts(dialog)) return;
                    if (canEditSpace(filter.id) && which >= 0 && which < icons.length) {
                        String previous = org.telegram.messenger.yumigram.style.YumiSpaceIcons.get(account, filter.id);
                        org.telegram.messenger.yumigram.style.YumiSpaceIcons.set(account, filter.id, icons[which]);
                        if (!previous.equals(icons[which])) {
                            org.telegram.messenger.yumigram.settings.YumiSettingsRegistry.recordNamedChange(
                                    R.string.YumiSpacesTitle,
                                    previous.isEmpty() ? YumiLocale.getString(R.string.YumiHistoryDefaultValue) : previous,
                                    icons[which].isEmpty() ? YumiLocale.getString(R.string.YumiHistoryDefaultValue) : icons[which]);
                        }
                        updateList();
                        refreshYumiSpaces();
                    }
                }));
    }
}
