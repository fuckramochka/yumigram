package com.exteragram.messenger.utils.network;

import com.exteragram.messenger.utils.chats.ChatUtils;

import org.telegram.messenger.AccountInstance;
import org.telegram.messenger.AndroidUtilities;
import org.telegram.messenger.MessagesController;
import org.telegram.messenger.Utilities;
import org.telegram.tgnet.ConnectionsManager;
import org.telegram.tgnet.TLRPC;

import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicReference;

/** Telegram channel search used by the signed plugin SDK update source. */
public final class RemoteUtils {
    private static final long CHANNEL_ID = 2227431611L;
    private static final String CHANNEL_USERNAME = "XS6GEcz5ZXMu82UvXQc";
    private static final int MAX_ATTEMPTS = 3;

    private RemoteUtils() {
    }

    public static void searchMessages(int account, int limit, String query,
                                      TLRPC.MessagesFilter filter,
                                      Utilities.Callback2<TLRPC.messages_Messages, TLRPC.TL_error> callback,
                                      int timeoutMillis) {
        if (callback == null) {
            return;
        }
        AccountInstance accountInstance = AccountInstance.getInstance(account);
        TLRPC.TL_messages_search request = new TLRPC.TL_messages_search();
        request.q = query;
        request.offset_id = 0;
        request.limit = limit;
        request.filter = filter;

        AtomicBoolean completed = new AtomicBoolean();
        AtomicInteger attempts = new AtomicInteger();
        AtomicInteger requestId = new AtomicInteger();
        AtomicReference<Runnable> timeoutCheck = new AtomicReference<>(() -> { });

        Runnable failTimeout = () -> {
            if (completed.compareAndSet(false, true)) {
                TLRPC.TL_error error = new TLRPC.TL_error();
                error.code = 408;
                error.text = "REQUEST_TIMEOUT";
                callback.run(null, error);
            }
        };

        Runnable send = () -> {
            if (completed.get()) {
                return;
            }
            attempts.incrementAndGet();
            requestId.set(accountInstance.getConnectionsManager().sendRequest(request, (response, error) -> {
                if (!completed.compareAndSet(false, true)) {
                    return;
                }
                AndroidUtilities.cancelRunOnUIThread(timeoutCheck.get());
                if (error != null || !(response instanceof TLRPC.messages_Messages)) {
                    callback.run(null, error);
                } else {
                    callback.run((TLRPC.messages_Messages) response, null);
                }
            }));
        };

        timeoutCheck.set(() -> {
            if (completed.get()) {
                return;
            }
            accountInstance.getConnectionsManager().cancelRequest(requestId.get(), false);
            if (attempts.get() < MAX_ATTEMPTS) {
                AndroidUtilities.runOnUIThread(send);
                AndroidUtilities.runOnUIThread(timeoutCheck.get(), timeoutMillis);
            } else {
                failTimeout.run();
            }
        });

        AndroidUtilities.runOnUIThread(() -> {
            TLRPC.InputPeer cached = MessagesController.getInstance(account).getInputPeer(-CHANNEL_ID);
            if (cached != null && cached.access_hash != 0L) {
                request.peer = cached;
                send.run();
                AndroidUtilities.runOnUIThread(timeoutCheck.get(), timeoutMillis);
                return;
            }
            ChatUtils.getInstance(account).resolveChannel(CHANNEL_USERNAME, chat -> {
                if (chat == null || chat.id != CHANNEL_ID) {
                    if (completed.compareAndSet(false, true)) {
                        TLRPC.TL_error error = new TLRPC.TL_error();
                        error.code = 400;
                        error.text = "CHANNEL_RESOLVE_FAILED";
                        callback.run(null, error);
                    }
                    return;
                }
                TLRPC.TL_inputPeerChannel peer = new TLRPC.TL_inputPeerChannel();
                peer.channel_id = chat.id;
                peer.access_hash = chat.access_hash;
                request.peer = peer;
                send.run();
                AndroidUtilities.runOnUIThread(timeoutCheck.get(), timeoutMillis);
            });
        });
    }
}
