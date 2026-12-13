package org.telegram.ui;

import android.annotation.TargetApi;
import android.content.ComponentName;
import android.content.Context;
import android.os.Build;
import android.service.quicksettings.Tile;
import android.service.quicksettings.TileService;

import org.telegram.messenger.R;
import org.telegram.messenger.UserConfig;
import org.telegram.messenger.yumigram.YumiGhostController;
import org.telegram.messenger.yumigram.util.YumiLocale;

/** Quick Settings control for the active Yumigram account's Ghost Mode. */
@TargetApi(24)
public final class YumiGhostTileService extends TileService {

    @Override
    public void onStartListening() {
        super.onStartListening();
        if (hasActiveAccount()) YumiGhostController.selected().scheduleTileRefresh();
        refreshTile();
    }

    @Override
    public void onClick() {
        super.onClick();
        if (!hasActiveAccount()) {
            refreshTile();
            return;
        }
        YumiGhostController ghost = YumiGhostController.selected();
        ghost.enable(!ghost.active(), 0);
        refreshTile();
    }

    private boolean hasActiveAccount() {
        int account = UserConfig.selectedAccount;
        return account >= 0 && account < UserConfig.MAX_ACCOUNT_COUNT
                && UserConfig.getInstance(account).isClientActivated();
    }

    private void refreshTile() {
        Tile tile = getQsTile();
        if (tile == null) return;
        boolean available = hasActiveAccount();
        boolean active = available && YumiGhostController.selected().active();
        tile.setLabel(YumiLocale.getString(R.string.YumiGhostTileTitle));
        tile.setState(!available ? Tile.STATE_UNAVAILABLE : active ? Tile.STATE_ACTIVE : Tile.STATE_INACTIVE);
        if (Build.VERSION.SDK_INT >= 29) {
            String subtitle = YumiLocale.getString(!available ? R.string.YumiGhostTileUnavailable
                    : active ? R.string.YumiGhostTileOn : R.string.YumiGhostTileOff);
            if (available && active) {
                int hidden = Integer.bitCount(YumiGhostController.selected().mask());
                subtitle = YumiLocale.formatString("YumiGhostTileHidden", R.string.YumiGhostTileHidden, hidden, 5);
            }
            tile.setSubtitle(subtitle);
        }
        tile.updateTile();
    }

    /** Ask Android to refresh a tile already listening after an in-app setting change. */
    public static void requestRefresh(Context context) {
        if (Build.VERSION.SDK_INT < 24 || context == null) return;
        try {
            TileService.requestListeningState(context,
                    new ComponentName(context, YumiGhostTileService.class));
        } catch (RuntimeException ignored) {
        }
    }
}
