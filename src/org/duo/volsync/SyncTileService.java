package org.duo.volsync;

import android.service.quicksettings.Tile;
import android.service.quicksettings.TileService;

/** Quick settings tile that toggles volume sync. */
public class SyncTileService extends TileService {
    @Override
    public void onStartListening() {
        refresh();
    }

    @Override
    public void onClick() {
        VolSync.setEnabled(this, !VolSync.isEnabled(this), "tile");
        refresh();
    }

    void refresh() {
        Tile t = getQsTile();
        if (t == null) return;
        t.setState(VolSync.isEnabled(this) ? Tile.STATE_ACTIVE : Tile.STATE_INACTIVE);
        t.updateTile();
    }
}
