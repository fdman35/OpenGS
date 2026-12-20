package com.opengs.app;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import com.opengs.app.GrayscaleController.SettingsStore;
import com.opengs.app.GrayscaleController.ToggleResult;
import com.opengs.app.GrayscaleController.ZenGrayscaleBackend;

import org.junit.Test;

import java.util.HashMap;
import java.util.Map;

public class GrayscaleControllerTest {

    private static final class FakeSettingsStore implements SettingsStore {
        private final Map<String, Integer> values = new HashMap<>();
        private boolean throwSecurityExceptionOnWrite = false;

        @Override
        public int getInt(String key, int defaultValue) {
            Integer val = values.get(key);
            return val != null ? val : defaultValue;
        }

        @Override
        public void putInt(String key, int value) {
            if (throwSecurityExceptionOnWrite) {
                throw new SecurityException("WRITE_SECURE_SETTINGS not granted");
            }
            values.put(key, value);
        }
    }

    private static final class FakeZenBackend implements ZenGrayscaleBackend {
        boolean accessGranted = true;
        boolean active = false;
        boolean failSet = false;

        @Override
        public boolean isAccessGranted() {
            return accessGranted;
        }

        @Override
        public boolean isGrayscaleActive() {
            return active;
        }

        @Override
        public boolean setGrayscaleActive(boolean enable) {
            if (failSet) {
                return false;
            }
            active = enable;
            return true;
        }
    }

    @Test
    public void isGrayscaleEnabled_falseWhenUnsetOrDisabled() {
        FakeSettingsStore store = new FakeSettingsStore();
        assertFalse(GrayscaleController.isGrayscaleEnabled(store));

        store.putInt(GrayscaleController.KEY_DALTONIZER_ENABLED, 0);
        store.putInt(GrayscaleController.KEY_DALTONIZER_MODE, GrayscaleController.DALTONIZER_MONOCHROMACY);
        assertFalse(GrayscaleController.isGrayscaleEnabled(store));
    }

    @Test
    public void isGrayscaleEnabled_falseWhenEnabledWithNonMonochromacyMode() {
        FakeSettingsStore store = new FakeSettingsStore();
        store.putInt(GrayscaleController.KEY_DALTONIZER_ENABLED, 1);
        store.putInt(GrayscaleController.KEY_DALTONIZER_MODE, 12);
        assertFalse(GrayscaleController.isGrayscaleEnabled(store));
    }

    @Test
    public void isGrayscaleEnabled_trueOnlyWhenEnabledAndMonochromacy() {
        FakeSettingsStore store = new FakeSettingsStore();
        store.putInt(GrayscaleController.KEY_DALTONIZER_ENABLED, 1);
        store.putInt(GrayscaleController.KEY_DALTONIZER_MODE, GrayscaleController.DALTONIZER_MONOCHROMACY);
        assertTrue(GrayscaleController.isGrayscaleEnabled(store));
    }

    @Test
    public void setGrayscaleEnabled_writesExpectedSettings() {
        FakeSettingsStore store = new FakeSettingsStore();

        assertTrue(GrayscaleController.setGrayscaleEnabled(store, true));
        assertEquals(1, store.getInt(GrayscaleController.KEY_DALTONIZER_ENABLED, -1));
        assertEquals(
                GrayscaleController.DALTONIZER_MONOCHROMACY,
                store.getInt(GrayscaleController.KEY_DALTONIZER_MODE, -1)
        );
        assertTrue(GrayscaleController.isGrayscaleEnabled(store));

        assertTrue(GrayscaleController.setGrayscaleEnabled(store, false));
        assertEquals(0, store.getInt(GrayscaleController.KEY_DALTONIZER_ENABLED, -1));
        assertFalse(GrayscaleController.isGrayscaleEnabled(store));
    }

    @Test
    public void toggle_flipsOffToOnAndBack() {
        FakeSettingsStore store = new FakeSettingsStore();

        assertEquals(ToggleResult.ENABLED, GrayscaleController.toggle(store));
        assertTrue(GrayscaleController.isGrayscaleEnabled(store));

        assertEquals(ToggleResult.DISABLED, GrayscaleController.toggle(store));
        assertFalse(GrayscaleController.isGrayscaleEnabled(store));
    }

    @Test
    public void setAndToggle_catchSecurityException() {
        FakeSettingsStore store = new FakeSettingsStore();
        store.throwSecurityExceptionOnWrite = true;

        assertFalse(GrayscaleController.setGrayscaleEnabled(store, true));
        assertEquals(ToggleResult.PERMISSION_DENIED, GrayscaleController.toggle(store));
    }

    @Test
    public void toggleZen_flipsStateWhenAccessGranted() {
        FakeZenBackend zen = new FakeZenBackend();

        assertEquals(ToggleResult.ENABLED, GrayscaleController.toggleZen(zen));
        assertTrue(zen.active);

        assertEquals(ToggleResult.DISABLED, GrayscaleController.toggleZen(zen));
        assertFalse(zen.active);
    }

    @Test
    public void toggleZen_deniedWhenAccessMissingOrWriteFails() {
        FakeZenBackend zen = new FakeZenBackend();
        zen.accessGranted = false;
        assertEquals(ToggleResult.PERMISSION_DENIED, GrayscaleController.toggleZen(zen));

        zen.accessGranted = true;
        zen.failSet = true;
        assertEquals(ToggleResult.PERMISSION_DENIED, GrayscaleController.toggleZen(zen));
    }
}
