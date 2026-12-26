/*
 * This is the source code of Telegram for Android v. 5.x.x.
 * It is licensed under GNU GPL v. 2 or later.
 * You should have received a copy of the license in this archive (see LICENSE).
 *
 * Copyright Nikolai Kudashov, 2013-2018.
 */

package org.telegram.messenger;

import android.os.Handler;
import android.os.Looper;

import androidx.annotation.NonNull;

import com.google.firebase.messaging.FirebaseMessagingService;
import com.google.firebase.messaging.RemoteMessage;

import org.telegram.tgnet.ConnectionsManager;

import java.util.Map;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;

public class GcmPushListenerService extends FirebaseMessagingService {

    @Override
    public void onMessageReceived(RemoteMessage message) {
        String from = message.getFrom();
        Map<String, String> data = message.getData();
        long time = message.getSentTime();

        if (BuildVars.LOGS_ENABLED) {
            FileLog.d("FCM received data: " + data + " from: " + from);
        }

        PushListenerController.processRemoteMessage(PushListenerController.PUSH_TYPE_FIREBASE, data.get("p"), time);
    }

    /**
     * Firebase can discard an offline device's queued data messages. There is
     * no payload or account identifier in this callback, so reconcile only
     * the currently activated local accounts via Telegram's existing update
     * difference path. This is one catch-up pass, not a polling loop.
     */
    @Override
    public void onDeletedMessages() {
        final Handler handler = ApplicationLoader.applicationHandler;
        if (handler == null) return;
        final CountDownLatch recoveryStarted = new CountDownLatch(1);
        Runnable initialize = () -> {
            boolean queued = false;
            try {
                ApplicationLoader.postInitApplication();
                queued = Utilities.stageQueue.postRunnable(() -> {
                    try {
                        for (int account = 0; account < UserConfig.MAX_ACCOUNT_COUNT; account++) {
                            try {
                                if (!UserConfig.getInstance(account).isClientActivated()) continue;
                                ConnectionsManager.onInternalPushReceived(account);
                                ConnectionsManager.getInstance(account).resumeNetworkMaybe();
                                // getDifference has its own in-flight guard and
                                // runs on the same stage queue as session sync.
                                MessagesController.getInstance(account).getDifference();
                            } catch (RuntimeException unavailable) {
                                // A retired account must not skip reconciliation
                                // of the other currently activated accounts.
                                if (BuildVars.LOGS_ENABLED) FileLog.d("FCM backlog recovery could not start");
                            }
                        }
                    } finally {
                        recoveryStarted.countDown();
                    }
                });
            } catch (RuntimeException unavailable) {
                if (BuildVars.LOGS_ENABLED) FileLog.d("FCM backlog recovery initialization failed");
            } finally {
                if (!queued) recoveryStarted.countDown();
            }
        };
        // Firebase invokes its callbacks on a worker. Keep it alive briefly
        // until the ordinary catch-up work has been admitted, never while
        // waiting for a server reply. Do not block the application's UI.
        if (Looper.myLooper() == handler.getLooper()) {
            initialize.run();
            return;
        }
        if (!handler.post(initialize)) return;
        try {
            recoveryStarted.await(5, TimeUnit.SECONDS);
        } catch (InterruptedException interrupted) {
            Thread.currentThread().interrupt();
        }
    }

    @Override
    public void onNewToken(@NonNull String token) {
        AndroidUtilities.runOnUIThread(() -> {
            if (BuildVars.LOGS_ENABLED) {
                FileLog.d("Refreshed FCM token: " + token);
            }
            ApplicationLoader.postInitApplication();
            PushListenerController.sendRegistrationToServer(PushListenerController.PUSH_TYPE_FIREBASE, token);
        });
    }
}
