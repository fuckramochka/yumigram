package org.telegram.messenger.yumigram.style;

/** Structural choices that make an interface recognizable independently of its theme. */
public final class InterfaceLayout {

    public enum Navigation { TELEGRAM, LABELED_BAR, FLOATING_BAR, YUMI_DOCK }
    public enum ChatList { TELEGRAM_ROWS, STRUCTURED_ROWS, FLOATING_SURFACE, SPACES }
    public enum ProfileHeader { TELEGRAM, IDENTITY_CARD, COLLAPSING_MEDIA, YUMI_IDENTITY }
    public enum MessageGrouping { TELEGRAM, GROUPED, CONTINUOUS, MODULAR }

    public final Navigation navigation;
    public final ChatList chatList;
    public final ProfileHeader profileHeader;
    public final MessageGrouping messageGrouping;
    public final boolean spacesEnabled;
    public final boolean floatingComposer;

    public InterfaceLayout(Navigation navigation, ChatList chatList, ProfileHeader profileHeader,
                          MessageGrouping messageGrouping, boolean spacesEnabled,
                          boolean floatingComposer) {
        this.navigation = navigation;
        this.chatList = chatList;
        this.profileHeader = profileHeader;
        this.messageGrouping = messageGrouping;
        this.spacesEnabled = spacesEnabled;
        this.floatingComposer = floatingComposer;
    }

    public static InterfaceLayout telegram() {
        return new InterfaceLayout(Navigation.TELEGRAM, ChatList.TELEGRAM_ROWS,
                ProfileHeader.TELEGRAM, MessageGrouping.TELEGRAM, false, false);
    }

    public static InterfaceLayout md3() {
        return new InterfaceLayout(Navigation.LABELED_BAR, ChatList.STRUCTURED_ROWS,
                ProfileHeader.IDENTITY_CARD, MessageGrouping.GROUPED, false, false);
    }

    public static InterfaceLayout glass() {
        return new InterfaceLayout(Navigation.FLOATING_BAR, ChatList.FLOATING_SURFACE,
                ProfileHeader.COLLAPSING_MEDIA, MessageGrouping.CONTINUOUS, false, true);
    }

    public static InterfaceLayout yumi() {
        return new InterfaceLayout(Navigation.YUMI_DOCK, ChatList.SPACES,
                ProfileHeader.YUMI_IDENTITY, MessageGrouping.MODULAR, true, false);
    }
}
