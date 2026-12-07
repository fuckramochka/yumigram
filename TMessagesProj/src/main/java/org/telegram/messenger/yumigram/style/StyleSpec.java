package org.telegram.messenger.yumigram.style;

/**
 * Complete description of one interface style.
 *
 * <p>A style only changes geometry, sizes, materials, typography and motion — never the
 * color theme or accent chosen by the user.</p>
 */
public final class StyleSpec {

    public final InterfaceStyle style;
    public final ShapeTokens shapes;
    public final MaterialTokens material;
    public final TypeTokens type;
    public final MotionTokens motion;
    public final InterfaceLayout layout;
    public final SpacingTokens spacing;
    public final ChatListMetrics chatList;
    public final ComposerMetrics composer;
    public final PlayerMetrics player;
    public final FilterTabsMetrics filterTabs;
    public final ProfileMetrics profile;
    public final SettingsMetrics settings;
    public final MenuMetrics menu;
    public final AppBarMetrics appBar;
    public final IconTokens icons;
    public final ReactionMetrics reactions;
    public final MessageMetrics messages;

    public StyleSpec(InterfaceStyle style, ShapeTokens shapes, MaterialTokens material,
                     TypeTokens type, MotionTokens motion, InterfaceLayout layout,
                     SpacingTokens spacing, ChatListMetrics chatList, ComposerMetrics composer,
                     PlayerMetrics player, FilterTabsMetrics filterTabs, ProfileMetrics profile,
                     SettingsMetrics settings, MenuMetrics menu, AppBarMetrics appBar,
                     IconTokens icons, ReactionMetrics reactions, MessageMetrics messages) {
        this.style = style;
        this.shapes = shapes;
        this.material = material;
        this.type = type;
        this.motion = motion;
        this.layout = layout;
        this.spacing = spacing;
        this.chatList = chatList;
        this.composer = composer;
        this.player = player;
        this.filterTabs = filterTabs;
        this.profile = profile;
        this.settings = settings;
        this.menu = menu;
        this.appBar = appBar;
        this.icons = icons;
        this.reactions = reactions;
        this.messages = messages;
    }

    public static StyleSpec of(InterfaceStyle style) {
        switch (style) {
            case MD3_PIXEL:
                return new StyleSpec(style, ShapeTokens.md3(), MaterialTokens.md3(),
                        TypeTokens.md3(), MotionTokens.md3(), InterfaceLayout.md3(),
                        SpacingTokens.md3(), ChatListMetrics.md3(), ComposerMetrics.md3(),
                        PlayerMetrics.md3(), FilterTabsMetrics.md3(), ProfileMetrics.md3(),
                        SettingsMetrics.md3(), MenuMetrics.md3(), AppBarMetrics.md3(),
                        IconTokens.md3(), ReactionMetrics.md3(), MessageMetrics.md3());
            case LIQUID_GLASS_IOS:
                return new StyleSpec(style, ShapeTokens.glass(), MaterialTokens.glass(),
                        TypeTokens.glass(), MotionTokens.glass(), InterfaceLayout.glass(),
                        SpacingTokens.glass(), ChatListMetrics.glass(), ComposerMetrics.glass(),
                        PlayerMetrics.glass(), FilterTabsMetrics.glass(), ProfileMetrics.glass(),
                        SettingsMetrics.glass(), MenuMetrics.glass(), AppBarMetrics.glass(),
                        IconTokens.glass(), ReactionMetrics.glass(), MessageMetrics.glass());
            case STANDARD_TELEGRAM:
                return new StyleSpec(style, ShapeTokens.telegram(), MaterialTokens.plain(),
                        TypeTokens.telegram(), MotionTokens.telegram(), InterfaceLayout.telegram(),
                        SpacingTokens.telegram(), ChatListMetrics.telegram(), ComposerMetrics.telegram(),
                        PlayerMetrics.telegram(), FilterTabsMetrics.telegram(), ProfileMetrics.telegram(),
                        SettingsMetrics.telegram(), MenuMetrics.telegram(), AppBarMetrics.telegram(),
                        IconTokens.telegram(), ReactionMetrics.telegram(), MessageMetrics.telegram());
            case YUMI:
            default:
                return new StyleSpec(InterfaceStyle.YUMI, ShapeTokens.yumi(), MaterialTokens.plain(),
                        TypeTokens.yumi(), MotionTokens.yumi(), InterfaceLayout.yumi(),
                        SpacingTokens.yumi(), ChatListMetrics.yumi(), ComposerMetrics.yumi(),
                        PlayerMetrics.yumi(), FilterTabsMetrics.yumi(), ProfileMetrics.yumi(),
                        SettingsMetrics.yumi(), MenuMetrics.yumi(), AppBarMetrics.yumi(),
                        IconTokens.yumi(), ReactionMetrics.yumi(), MessageMetrics.yumi());
        }
    }
}
