package org.telegram.messenger.yumigram.ai;

import org.telegram.messenger.UserConfig;
import org.telegram.messenger.yumigram.YumiConfig;

/** Central account and capability checks for asynchronous agent work. */
public final class AgentPermissionManager {
    private AgentPermissionManager() {}

    public static boolean isCurrentAccount(int account, long owner) {
        return account >= 0 && account < UserConfig.MAX_ACCOUNT_COUNT && owner != 0
                && account == UserConfig.selectedAccount
                && owner == UserConfig.getInstance(account).getClientUserId();
    }

    public static boolean canReadChats(int account, long owner) {
        return isCurrentAccount(account, owner) && YumiConfig.isAiEnabled()
                && YumiConfig.isAiAgentReadChatEnabled();
    }

    public static boolean canSendActions(int account, long owner) {
        return isCurrentAccount(account, owner) && YumiConfig.isAiEnabled()
                && YumiConfig.isAiAgentSendMessagesEnabled();
    }

    /** Settings changes have their own capability and still require per-action confirmation. */
    public static boolean canChangeSettings(int account, long owner) {
        return isCurrentAccount(account, owner) && YumiConfig.isAiEnabled()
                && YumiConfig.isAiAgentChangeSettingsEnabled();
    }

    /** File selection and upload are gated by action permission and a separate confirmation. */
    public static boolean canAccessFiles(int account, long owner) {
        return canSendActions(account, owner) && YumiConfig.isAiAgentAccessFilesEnabled();
    }

    public static boolean canReadSettings(int account, long owner) {
        return isCurrentAccount(account, owner) && YumiConfig.isAiEnabled()
                && YumiConfig.isAiAgentReadSettingsEnabled();
    }

    public static boolean canUseSmartReplies(int account, long owner) {
        return canReadChats(account, owner) && YumiConfig.isAiAgentSmartRepliesEnabled();
    }
}
