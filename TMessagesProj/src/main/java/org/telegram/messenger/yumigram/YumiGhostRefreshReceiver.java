package org.telegram.messenger.yumigram;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;

/** Recomputes the selected account's Ghost schedule boundary and refreshes its QS tile. */
public final class YumiGhostRefreshReceiver extends BroadcastReceiver {
    @Override public void onReceive(Context context, Intent intent) {
        if (intent == null || !"org.telegram.yumigram.ghost.REFRESH_TILE".equals(intent.getAction())) return;
        YumiGhostController.handleTileRefresh(context, intent.getIntExtra("account", -1),
                intent.getLongExtra("owner", 0));
    }
}
