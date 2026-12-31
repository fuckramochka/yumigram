package com.exteragram.messenger.utils.chats;

import org.telegram.messenger.FileLoader;
import org.telegram.messenger.MessagesController;
import org.telegram.messenger.MessageObject;
import org.telegram.messenger.UserConfig;
import org.telegram.tgnet.TLRPC;
import org.telegram.tlgen.*;
import org.telegram.messenger.Utilities;

import java.io.File;

/** File lookup used by plugin installation from a document message. */
public final class ChatUtils {
    private static final ChatUtils INSTANCE = new ChatUtils();
    private final int account;

    private ChatUtils() {
        this(UserConfig.selectedAccount);
    }

    private ChatUtils(int account) {
        this.account = account;
    }

    public static ChatUtils getInstance() {
        return INSTANCE;
    }

    public static ChatUtils getInstance(int account) {
        return new ChatUtils(account);
    }

    public void resolveChannel(String username, Utilities.Callback<TLGen_Chat> callback) {
        MessagesController controller = MessagesController.getInstance(account);
        controller.getUserNameResolver().resolve(username, peerId -> {
            if (peerId == null || peerId == Long.MAX_VALUE || peerId >= 0) {
                callback.run(null);
            } else {
                callback.run(controller.getChat(-peerId));
            }
        });
    }

    public String getPathToMessage(MessageObject messageObject) {
        if (messageObject == null) {
            return null;
        }
        FileLoader loader = FileLoader.getInstance(messageObject.currentAccount);
        TLRPC.Message message = messageObject.messageOwner;
        if (message != null && message.attachPath != null && !message.attachPath.isEmpty()) {
            File attached = new File(message.attachPath);
            if (attached.isFile()) {
                return attached.getAbsolutePath();
            }
        }
        if (message != null) {
            File path = loader.getPathToMessage(message);
            if (path != null && path.isFile()) {
                return path.getAbsolutePath();
            }
        }
        TLRPC.Document document = messageObject.getDocument();
        if (document != null) {
            File path = loader.getPathToAttach(document, false);
            if (path != null && path.isFile()) {
                return path.getAbsolutePath();
            }
            path = loader.getPathToAttach(document, true);
            if (path != null && path.isFile()) {
                return path.getAbsolutePath();
            }
        }
        return null;
    }
}
