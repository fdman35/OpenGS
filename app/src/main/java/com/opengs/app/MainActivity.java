package com.opengs.app;

import android.app.Activity;
import android.app.StatusBarManager;
import android.content.ActivityNotFoundException;
import android.content.ClipData;
import android.content.ClipboardManager;
import android.content.ComponentName;
import android.content.Intent;
import android.graphics.Insets;
import android.graphics.drawable.Icon;
import android.os.Build;
import android.os.Bundle;
import android.provider.Settings;
import android.view.HapticFeedbackConstants;
import android.view.View;
import android.view.WindowInsets;
import android.widget.Button;
import android.widget.ImageButton;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

/**
 * Minimalist single-screen UI for toggling grayscale mode, granting one-tap
 * on-device permission on Android 15+, and pinning the tile to Control Center.
 */
public class MainActivity extends Activity {

    private ImageButton btnToggle;
    private TextView txtStatus;
    private TextView txtSubtitle;
    private LinearLayout cardZenPermission;
    private LinearLayout cardAdbPermission;
    private Button btnAddTile;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_main);

        View root = findViewById(R.id.rootContainer);
        applySystemBarInsets(root);

        btnToggle = findViewById(R.id.btnToggle);
        txtStatus = findViewById(R.id.txtStatus);
        txtSubtitle = findViewById(R.id.txtSubtitle);
        cardZenPermission = findViewById(R.id.cardZenPermission);
        cardAdbPermission = findViewById(R.id.cardAdbPermission);
        btnAddTile = findViewById(R.id.btnAddTile);
        Button btnGrantZen = findViewById(R.id.btnGrantZen);
        TextView txtAdbCommand = findViewById(R.id.txtAdbCommand);
        Button btnCopyAdb = findViewById(R.id.btnCopyAdb);

        txtAdbCommand.setText(GrayscaleController.ADB_GRANT_COMMAND);

        btnToggle.setOnClickListener(v -> {
            if (!GrayscaleController.hasAnyPermission(this)) {
                if (GrayscaleController.supportsZenGrayscale()) {
                    openNotificationPolicySettings();
                } else {
                    Toast.makeText(this, R.string.toast_permission_needed, Toast.LENGTH_SHORT).show();
                }
                return;
            }
            GrayscaleController.ToggleResult result = GrayscaleController.toggle(this);
            if (result == GrayscaleController.ToggleResult.PERMISSION_DENIED) {
                Toast.makeText(this, R.string.toast_toggle_failed, Toast.LENGTH_SHORT).show();
                return;
            }
            v.performHapticFeedback(HapticFeedbackConstants.CONTEXT_CLICK);
            refreshUi();
            GrayscaleController.requestTileSync(this);
        });

        btnGrantZen.setOnClickListener(v -> openNotificationPolicySettings());

        btnCopyAdb.setOnClickListener(v -> {
            ClipboardManager clipboard = getSystemService(ClipboardManager.class);
            if (clipboard != null) {
                clipboard.setPrimaryClip(
                        ClipData.newPlainText("OpenGS ADB", GrayscaleController.ADB_GRANT_COMMAND)
                );
                Toast.makeText(this, R.string.toast_copied, Toast.LENGTH_SHORT).show();
            }
        });

        btnAddTile.setOnClickListener(v -> requestAddTile());
    }

    @Override
    protected void onResume() {
        super.onResume();
        GrayscaleController.ensureZenRuleReady(this);
        refreshUi();
        GrayscaleController.requestTileSync(this);
    }

    private void openNotificationPolicySettings() {
        Toast.makeText(this, R.string.toast_enable_in_settings, Toast.LENGTH_LONG).show();
        try {
            startActivity(new Intent(Settings.ACTION_NOTIFICATION_POLICY_ACCESS_SETTINGS));
        } catch (ActivityNotFoundException e) {
            try {
                startActivity(new Intent(Settings.ACTION_SETTINGS));
            } catch (ActivityNotFoundException ignored) {
                // Ignore if device has no Settings activity.
            }
        }
    }

    private void refreshUi() {
        boolean hasPermission = GrayscaleController.hasAnyPermission(this);
        boolean isEnabled = hasPermission && GrayscaleController.isGrayscaleEnabled(this);

        if (isEnabled) {
            btnToggle.setBackgroundResource(R.drawable.bg_toggle_on);
            btnToggle.setColorFilter(getColor(R.color.ink_on_active));
            txtStatus.setText(R.string.status_on);
        } else {
            btnToggle.setBackgroundResource(R.drawable.bg_toggle_off);
            btnToggle.setColorFilter(getColor(R.color.ink_primary));
            txtStatus.setText(R.string.status_off);
        }

        txtSubtitle.setText(hasPermission ? R.string.tap_to_toggle : R.string.tap_to_grant);

        boolean showZenCard = !hasPermission && GrayscaleController.supportsZenGrayscale();
        boolean showAdbCard = !hasPermission && !GrayscaleController.supportsZenGrayscale();
        cardZenPermission.setVisibility(showZenCard ? View.VISIBLE : View.GONE);
        cardAdbPermission.setVisibility(showAdbCard ? View.VISIBLE : View.GONE);

        boolean showAddTile = hasPermission && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU;
        btnAddTile.setVisibility(showAddTile ? View.VISIBLE : View.GONE);
    }

    private void requestAddTile() {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) {
            return;
        }
        StatusBarManager statusBarManager = getSystemService(StatusBarManager.class);
        if (statusBarManager == null) {
            return;
        }
        statusBarManager.requestAddTileService(
                new ComponentName(this, GrayscaleTileService.class),
                getString(R.string.tile_label),
                Icon.createWithResource(this, R.drawable.ic_tile_grayscale),
                getMainExecutor(),
                resultCode -> {
                    if (resultCode == StatusBarManager.TILE_ADD_REQUEST_RESULT_TILE_ADDED) {
                        Toast.makeText(this, R.string.toast_tile_added, Toast.LENGTH_SHORT).show();
                    } else if (resultCode == StatusBarManager.TILE_ADD_REQUEST_RESULT_TILE_ALREADY_ADDED) {
                        Toast.makeText(this, R.string.toast_tile_already_added, Toast.LENGTH_SHORT).show();
                    }
                }
        );
    }

    private void applySystemBarInsets(View root) {
        final int baseLeft = root.getPaddingLeft();
        final int baseTop = root.getPaddingTop();
        final int baseRight = root.getPaddingRight();
        final int baseBottom = root.getPaddingBottom();

        root.setOnApplyWindowInsetsListener((v, windowInsets) -> {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                Insets insets = windowInsets.getInsets(WindowInsets.Type.systemBars());
                v.setPadding(
                        baseLeft + insets.left,
                        baseTop + insets.top,
                        baseRight + insets.right,
                        baseBottom + insets.bottom
                );
            } else {
                applyLegacyInsets(v, windowInsets, baseLeft, baseTop, baseRight, baseBottom);
            }
            return windowInsets;
        });
    }

    @SuppressWarnings("deprecation")
    private void applyLegacyInsets(
            View v, WindowInsets windowInsets,
            int baseLeft, int baseTop, int baseRight, int baseBottom
    ) {
        v.setPadding(
                baseLeft + windowInsets.getSystemWindowInsetLeft(),
                baseTop + windowInsets.getSystemWindowInsetTop(),
                baseRight + windowInsets.getSystemWindowInsetRight(),
                baseBottom + windowInsets.getSystemWindowInsetBottom()
        );
    }
}
