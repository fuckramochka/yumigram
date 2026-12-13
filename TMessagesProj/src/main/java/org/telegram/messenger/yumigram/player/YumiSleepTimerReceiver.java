package org.telegram.messenger.yumigram.player;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;

/** Delivers the sleep timer while the application process is idle or has been recreated. */
public final class YumiSleepTimerReceiver extends BroadcastReceiver {
    @Override
    public void onReceive(Context context, Intent intent) {
        if (intent == null || !"org.telegram.yumigram.player.SLEEP_TIMER".equals(intent.getAction())) return;
        YumiPlayerController.onSleepTimerAlarm(intent.getIntExtra("account", -1),
                intent.getLongExtra("owner", 0), intent.getLongExtra("deadline", 0));
    }
}
