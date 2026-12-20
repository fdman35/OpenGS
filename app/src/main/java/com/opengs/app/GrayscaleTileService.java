package com.opengs.app;

import android.annotation.SuppressLint;
import android.app.PendingIntent;
import android.content.Intent;
import android.os.Build;
import android.service.quicksettings.Tile;
import android.service.quicksettings.TileService;

/**
 * Passive Quick Settings tile for toggling grayscale mode directly from
 * HyperOS Control Center without keeping any background service alive.
 */
public class GrayscaleTileService extends TileService {

    @Override
    public void onStartListening() {
        super.onStartListening();
        updateTile();
    }

    @Override
    public void onClick() {
        super.onClick();
        if (!GrayscaleController.hasAnyPermission(this)) {
            openSetupScreen();
            return;
        }
        GrayscaleController.toggle(this);
        updateTile();
    }

    private void updateTile() {
        Tile tile = getQsTile();
        if (tile == null) {
            return;
        }

        if (!GrayscaleController.hasAnyPermission(this)) {
            tile.setState(Tile.STATE_INACTIVE);
            setTileSubtitle(tile, getString(R.string.tile_subtitle_setup));
        } else if (GrayscaleController.isGrayscaleEnabled(this)) {
            tile.setState(Tile.STATE_ACTIVE);
            setTileSubtitle(tile, getString(R.string.status_on));
        } else {
            tile.setState(Tile.STATE_INACTIVE);
            setTileSubtitle(tile, getString(R.string.status_off));
        }

        tile.setLabel(getString(R.string.tile_label));
        tile.updateTile();
    }

    private void setTileSubtitle(Tile tile, CharSequence subtitle) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            tile.setSubtitle(subtitle);
        }
    }

    private void openSetupScreen() {
        Intent intent = new Intent(this, MainActivity.class)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            PendingIntent pendingIntent = PendingIntent.getActivity(
                    this,
                    0,
                    intent,
                    PendingIntent.FLAG_IMMUTABLE | PendingIntent.FLAG_UPDATE_CURRENT
            );
            startActivityAndCollapse(pendingIntent);
        } else {
            launchActivityLegacy(intent);
        }
    }

    @SuppressLint("StartActivityAndCollapseDeprecated")
    @SuppressWarnings("deprecation")
    private void launchActivityLegacy(Intent intent) {
        startActivityAndCollapse(intent);
    }
}
