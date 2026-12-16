package com.gamergaming.villagerguardgunners.compat.pillagersgun;

import static org.junit.jupiter.api.Assertions.*;

import java.util.List;
import net.minecraft.resources.ResourceLocation;
import org.junit.jupiter.api.Test;

class PillagersGunProviderTest {
    @Test void ordinaryItemsHaveDistinctMatchingSupplies() {
        for (String path : List.of("pistol", "shotgun", "assault_rifle", "snipers_rifle")) {
            ResourceLocation gun = ResourceLocation.tryParse("pillagers_gun:" + path);
            assertNotNull(PillagersGunProvider.category(gun));
            assertEquals(ResourceLocation.tryParse(gun + "_ammo"), PillagersGunProvider.supply(gun));
        }
    }

    @Test void specialItemsUnknownItemsAndOtherProvidersCannotClaimSupplies() {
        assertNull(PillagersGunProvider.supply(null));
        for (String path : List.of("pillagers_gun:bazooka", "pillagers_gun:rocket", "pillagers_gun:pistol_ammo",
                "pillagers_gun:unknown", "pillagers_gun:sniper_rifle", "other:pistol", "cgm:shotgun")) {
            ResourceLocation id = ResourceLocation.tryParse(path);
            assertNull(PillagersGunProvider.category(id));
            assertNull(PillagersGunProvider.supply(id));
        }
    }
}
