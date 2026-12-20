package com.opengs.app;

import android.Manifest;
import android.app.AutomaticZenRule;
import android.app.NotificationManager;
import android.content.ComponentName;
import android.content.ContentResolver;
import android.content.Context;
import android.content.pm.PackageManager;
import android.net.Uri;
import android.os.Build;
import android.provider.Settings;
import android.service.notification.Condition;
import android.service.notification.ZenDeviceEffects;
import android.service.quicksettings.TileService;

import java.util.Map;

/**
 * Stateless helper for reading and toggling system-wide grayscale mode with
 * zero background footprint.
 *
 * <p>On Android 15+ (API 35+), uses the official {@link ZenDeviceEffects} API via
 * {@link AutomaticZenRule} with {@link NotificationManager#INTERRUPTION_FILTER_ALL},
 * which requires only a one-tap on-device permission ({@code ACCESS_NOTIFICATION_POLICY})
 * and does not silence calls or notifications.
 *
 * <p>If {@code WRITE_SECURE_SETTINGS} is granted (or on Android 10-14), falls back to
 * {@link Settings.Secure} daltonizer monochromacy directly.
 */
public final class GrayscaleController {

    public static final String KEY_DALTONIZER_ENABLED = "accessibility_display_daltonizer_enabled";
    public static final String KEY_DALTONIZER_MODE = "accessibility_display_daltonizer";
    public static final int DALTONIZER_MONOCHROMACY = 0;

    public static final String ADB_GRANT_COMMAND =
            "adb shell pm grant com.opengs.app android.permission.WRITE_SECURE_SETTINGS";

    static final String ZEN_RULE_PATH = "grayscale";

    public enum ToggleResult {
        ENABLED,
        DISABLED,
        PERMISSION_DENIED
    }

    /**
     * Abstraction over Settings.Secure so core toggle logic can be unit-tested on the JVM.
     */
    interface SettingsStore {
        int getInt(String key, int defaultValue);

        void putInt(String key, int value);
    }

    /**
     * Abstraction over Android 15+ AutomaticZenRule / ZenDeviceEffects operations for JVM tests.
     */
    interface ZenGrayscaleBackend {
        boolean isAccessGranted();

        boolean isGrayscaleActive();

        boolean setGrayscaleActive(boolean enable);
    }

    private GrayscaleController() {
    }

    public static boolean supportsZenGrayscale() {
        return Build.VERSION.SDK_INT >= Build.VERSION_CODES.VANILLA_ICE_CREAM;
    }

    public static boolean hasWriteSecureSettingsPermission(Context context) {
        return context.checkSelfPermission(Manifest.permission.WRITE_SECURE_SETTINGS)
                == PackageManager.PERMISSION_GRANTED;
    }

    public static boolean hasNotificationPolicyAccess(Context context) {
        NotificationManager nm = context.getSystemService(NotificationManager.class);
        return nm != null && nm.isNotificationPolicyAccessGranted();
    }

    public static boolean hasAnyPermission(Context context) {
        if (hasWriteSecureSettingsPermission(context)) {
            return true;
        }
        return supportsZenGrayscale() && hasNotificationPolicyAccess(context);
    }

    public static boolean isGrayscaleEnabled(Context context) {
        if (hasWriteSecureSettingsPermission(context)) {
            return isGrayscaleEnabled(fromContext(context));
        }
        if (supportsZenGrayscale() && hasNotificationPolicyAccess(context)) {
            return createZenBackend(context).isGrayscaleActive();
        }
        return isGrayscaleEnabled(fromContext(context));
    }

    static boolean isGrayscaleEnabled(SettingsStore store) {
        int enabled = store.getInt(KEY_DALTONIZER_ENABLED, 0);
        int mode = store.getInt(KEY_DALTONIZER_MODE, -1);
        return enabled == 1 && mode == DALTONIZER_MONOCHROMACY;
    }

    public static boolean setGrayscaleEnabled(Context context, boolean enable) {
        if (hasWriteSecureSettingsPermission(context)) {
            return setGrayscaleEnabled(fromContext(context), enable);
        }
        if (supportsZenGrayscale() && hasNotificationPolicyAccess(context)) {
            return createZenBackend(context).setGrayscaleActive(enable);
        }
        return false;
    }

    static boolean setGrayscaleEnabled(SettingsStore store, boolean enable) {
        try {
            if (enable) {
                store.putInt(KEY_DALTONIZER_MODE, DALTONIZER_MONOCHROMACY);
                store.putInt(KEY_DALTONIZER_ENABLED, 1);
            } else {
                store.putInt(KEY_DALTONIZER_ENABLED, 0);
            }
            return true;
        } catch (SecurityException e) {
            return false;
        }
    }

    public static ToggleResult toggle(Context context) {
        if (hasWriteSecureSettingsPermission(context)) {
            return toggle(fromContext(context));
        }
        if (supportsZenGrayscale() && hasNotificationPolicyAccess(context)) {
            return toggleZen(createZenBackend(context));
        }
        return ToggleResult.PERMISSION_DENIED;
    }

    static ToggleResult toggle(SettingsStore store) {
        boolean targetState = !isGrayscaleEnabled(store);
        if (!setGrayscaleEnabled(store, targetState)) {
            return ToggleResult.PERMISSION_DENIED;
        }
        return targetState ? ToggleResult.ENABLED : ToggleResult.DISABLED;
    }

    static ToggleResult toggleZen(ZenGrayscaleBackend backend) {
        if (!backend.isAccessGranted()) {
            return ToggleResult.PERMISSION_DENIED;
        }
        boolean targetState = !backend.isGrayscaleActive();
        if (!backend.setGrayscaleActive(targetState)) {
            return ToggleResult.PERMISSION_DENIED;
        }
        return targetState ? ToggleResult.ENABLED : ToggleResult.DISABLED;
    }

    /**
     * Ensures our AutomaticZenRule exists on Android 15+ as soon as policy access is granted.
     */
    public static void ensureZenRuleReady(Context context) {
        if (supportsZenGrayscale()
                && !hasWriteSecureSettingsPermission(context)
                && hasNotificationPolicyAccess(context)) {
            findOrCreateZenRule(context);
        }
    }

    public static void requestTileSync(Context context) {
        TileService.requestListeningState(
                context.getApplicationContext(),
                new ComponentName(context, GrayscaleTileService.class)
        );
    }

    private static ZenGrayscaleBackend createZenBackend(final Context context) {
        return new ZenGrayscaleBackend() {
            @Override
            public boolean isAccessGranted() {
                return hasNotificationPolicyAccess(context);
            }

            @Override
            public boolean isGrayscaleActive() {
                return isZenGrayscaleActive(context);
            }

            @Override
            public boolean setGrayscaleActive(boolean enable) {
                return setZenGrayscaleActive(context, enable);
            }
        };
    }

    private static boolean isZenGrayscaleActive(Context context) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.VANILLA_ICE_CREAM) {
            return false;
        }
        NotificationManager nm = context.getSystemService(NotificationManager.class);
        if (nm == null || !nm.isNotificationPolicyAccessGranted()) {
            return false;
        }
        try {
            RuleHandle handle = findExistingZenRule(context, nm);
            if (handle == null) {
                return false;
            }
            return nm.getAutomaticZenRuleState(handle.id) == Condition.STATE_TRUE;
        } catch (SecurityException | IllegalArgumentException e) {
            return false;
        }
    }

    private static boolean setZenGrayscaleActive(Context context, boolean enable) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.VANILLA_ICE_CREAM) {
            return false;
        }
        NotificationManager nm = context.getSystemService(NotificationManager.class);
        if (nm == null || !nm.isNotificationPolicyAccessGranted()) {
            return false;
        }
        try {
            RuleHandle handle = findOrCreateZenRule(context);
            if (handle == null) {
                return false;
            }
            Condition condition = new Condition(
                    handle.conditionId,
                    context.getString(enable ? R.string.status_on : R.string.status_off),
                    enable ? Condition.STATE_TRUE : Condition.STATE_FALSE,
                    Condition.SOURCE_USER_ACTION
            );
            nm.setAutomaticZenRuleState(handle.id, condition);
            return true;
        } catch (SecurityException | IllegalArgumentException e) {
            return false;
        }
    }

    private static RuleHandle findExistingZenRule(Context context, NotificationManager nm) {
        Uri expectedId = buildConditionId(context);
        Map<String, AutomaticZenRule> rules = nm.getAutomaticZenRules();
        if (rules == null || rules.isEmpty()) {
            return null;
        }
        RuleHandle fallback = null;
        for (Map.Entry<String, AutomaticZenRule> entry : rules.entrySet()) {
            AutomaticZenRule rule = entry.getValue();
            if (rule == null) {
                continue;
            }
            Uri cid = rule.getConditionId();
            if (expectedId.equals(cid)) {
                return new RuleHandle(entry.getKey(), cid, rule);
            }
            if (fallback == null && cid != null) {
                fallback = new RuleHandle(entry.getKey(), cid, rule);
            }
        }
        return fallback;
    }

    private static RuleHandle findOrCreateZenRule(Context context) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.VANILLA_ICE_CREAM) {
            return null;
        }
        NotificationManager nm = context.getSystemService(NotificationManager.class);
        if (nm == null || !nm.isNotificationPolicyAccessGranted()) {
            return null;
        }
        try {
            RuleHandle existing = findExistingZenRule(context, nm);
            if (existing != null) {
                if (!existing.rule.isEnabled()) {
                    try {
                        AutomaticZenRule reEnabled = new AutomaticZenRule.Builder(existing.rule)
                                .setEnabled(true)
                                .build();
                        nm.updateAutomaticZenRule(existing.id, reEnabled);
                    } catch (RuntimeException ignored) {
                        // On user-managed rules, system may ignore programmatic updates.
                    }
                }
                return existing;
            }

            Uri conditionId = buildConditionId(context);
            ZenDeviceEffects effects = new ZenDeviceEffects.Builder()
                    .setShouldDisplayGrayscale(true)
                    .build();

            AutomaticZenRule rule = new AutomaticZenRule.Builder(
                    context.getString(R.string.app_name),
                    conditionId
            )
                    .setConfigurationActivity(new ComponentName(context, MainActivity.class))
                    .setInterruptionFilter(NotificationManager.INTERRUPTION_FILTER_ALL)
                    .setDeviceEffects(effects)
                    .setType(AutomaticZenRule.TYPE_OTHER)
                    .setIconResId(R.drawable.ic_tile_grayscale)
                    .setManualInvocationAllowed(true)
                    .setEnabled(true)
                    .build();

            String ruleId = nm.addAutomaticZenRule(rule);
            if (ruleId == null) {
                return null;
            }
            return new RuleHandle(ruleId, conditionId, rule);
        } catch (SecurityException | IllegalArgumentException e) {
            return null;
        }
    }

    private static Uri buildConditionId(Context context) {
        return Condition.newId(context)
                .appendPath(ZEN_RULE_PATH)
                .build();
    }

    private static final class RuleHandle {
        final String id;
        final Uri conditionId;
        final AutomaticZenRule rule;

        RuleHandle(String id, Uri conditionId, AutomaticZenRule rule) {
            this.id = id;
            this.conditionId = conditionId;
            this.rule = rule;
        }
    }

    private static SettingsStore fromContext(Context context) {
        final ContentResolver resolver = context.getContentResolver();
        return new SettingsStore() {
            @Override
            public int getInt(String key, int defaultValue) {
                return Settings.Secure.getInt(resolver, key, defaultValue);
            }

            @Override
            public void putInt(String key, int value) {
                Settings.Secure.putInt(resolver, key, value);
            }
        };
    }
}
