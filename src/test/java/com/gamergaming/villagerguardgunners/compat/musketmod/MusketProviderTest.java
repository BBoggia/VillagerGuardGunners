package com.gamergaming.villagerguardgunners.compat.musketmod;

import static org.junit.jupiter.api.Assertions.*;

import net.minecraft.resources.ResourceLocation;
import org.junit.jupiter.api.Test;

class MusketProviderTest {
    @Test void classificationRequiresTheExactModAndVariant() {
        assertEquals("rifle", type("musketmod:musket"));
        assertEquals("rifle", type("musketmod:musket_with_bayonet"));
        assertEquals("sniper", type("musketmod:musket_with_scope"));
        assertEquals("pistol", type("musketmod:pistol"));
        assertEquals("shotgun", type("musketmod:blunderbuss"));
        assertNull(type("pillagers_gun:pistol"));
        assertNull(type("musketmod:unknown"));
        assertNull(type("musketmod:cartridge"));
        assertEquals("musketmod:cartridge", MusketProvider.CARTRIDGE.toString());
    }

    @Test void stageOneHasNotSpentTheCartridge() {
        for (int stage : new int[]{0, 1}) {
            var reload = new MusketReload(3, 15, stage, false);
            assertFalse(reload.prepaid());
            assertEquals(45, reload.fullTicks());
            assertEquals(45, reload.remainingTicks());
        }
    }

    @Test void interruptedPlayerReloadFinishesOnlyTheRemainingStages() {
        var partial = new MusketReload(3, 15, 2, false);
        assertTrue(partial.prepaid());
        assertEquals(30, partial.remainingTicks());
        assertEquals(15, new MusketReload(3, 15, 3, false).remainingTicks());
        assertEquals(5, new MusketReload(2, 5, 2, false).remainingTicks());
        assertFalse(new MusketReload(3, 15, 2, true).prepaid());
    }

    @Test void invalidStageOrDurationCannotCreateFreeSupplies() {
        assertThrows(IllegalArgumentException.class, () -> new MusketReload(3, 15, 4, false));
        assertThrows(IllegalArgumentException.class, () -> new MusketReload(3, 15, -1, false));
        assertThrows(IllegalArgumentException.class, () -> new MusketReload(0, 5, 0, false));
        assertThrows(IllegalArgumentException.class, () -> new MusketReload(3, 0, 0, false));
        assertThrows(IllegalArgumentException.class, () -> new MusketReload(3, Integer.MAX_VALUE, 0, false));
    }

    private static String type(String id) {
        return MusketProvider.category(ResourceLocation.tryParse(id));
    }
}
