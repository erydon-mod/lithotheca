package com.oliver.lithotheca.client;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class AxiomPickerTest {
    @Test
    void releasesTheLegacyBuilderSlot() throws ReflectiveOperationException {
        LegacyManager.active = true;
        AxiomCompat.PickerHooks.resolve(LegacyManager.class).release();
        assertFalse(LegacyManager.active);
    }

    @Test
    void usesAxiomsNormalHotbarSelectionFlagsSinceSixTwo() throws ReflectiveOperationException {
        CurrentManager.active = true;
        CurrentManager.canApply = false;
        AxiomCompat.PickerHooks.resolve(CurrentManager.class).release();
        assertFalse(CurrentManager.active);
        assertTrue(CurrentManager.canApply);
    }

    static class LegacyManager {
        static boolean active;

        public static int getToolSlotSelected() { return 1; }

        public static void setToolSlotActive(boolean enabled) {
            active = enabled;
        }
    }

    static class CurrentManager {
        static boolean active;
        static boolean canApply;

        public static int getToolSlotSelected() { return 1; }

        public static void setToolSlotActive(boolean enabled, boolean apply) {
            active = enabled;
            canApply = apply;
        }
    }
}
