/*
 * This is the source code of Telegram for Android v. 5.x.x.
 * It is licensed under GNU GPL v. 2 or later.
 * You should have received a copy of the license in this archive (see LICENSE).
 *
 * Copyright Nikolai Kudashov, 2013-2018.
 */

package org.telegram.messenger;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;

public class AppStartReceiver extends BroadcastReceiver {

    static final String ACTION_RESTART_PUSH_SERVICE = "org.telegram.start";

    public void onReceive(Context context, Intent intent) {
        if (intent == null) return;
        final boolean boot = Intent.ACTION_BOOT_COMPLETED.equals(intent.getAction());
        if (!boot && !ACTION_RESTART_PUSH_SERVICE.equals(intent.getAction())) return;
        if (boot) {
            org.telegram.messenger.yumigram.player.YumiPlayerController.restoreSleepTimer(context);
        }
        AndroidUtilities.runOnUIThread(() -> {
            // Only an actual device reboot restores the sleep timer or locks
            // the app. The private service restart must not relock a session.
            if (boot) {
                SharedConfig.loadConfig();
                if (SharedConfig.passcodeHash.length() > 0) {
                    SharedConfig.appLocked = true;
                    SharedConfig.saveConfig();
                }
            }
            ApplicationLoader.startPushService();
        });
    }
}
