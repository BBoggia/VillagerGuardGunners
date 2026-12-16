package com.gamergaming.villagerguardgunners.quartermaster.service;

import com.gamergaming.villagerguardgunners.ammunition.GuardAmmoSummary;

import com.gamergaming.villagerguardgunners.guns.GuardOwnership;
import com.gamergaming.villagerguardgunners.guns.GunProviders;
import com.gamergaming.villagerguardgunners.ammunition.AmmoCompatibility;
import com.gamergaming.villagerguardgunners.ammunition.GuardInfiniteAmmo;
import java.util.List;
import net.minecraft.world.item.ItemStack;
import tallestegg.guardvillagers.common.entities.Guard;

/** Ammo demand follows each weapon's actual compatible supplies, independent of the box issuance mode. */
final class ServiceAmmoDemand {
    private ServiceAmmoDemand() {}

    /** Used both when allocating stock and when validating the live delivery. */
    static boolean needsPhysicalReserve(Guard guard, ItemStack gun, List<ItemStack> inventory) {
        return GuardOwnership.supplies(guard, gun).managed() && !hasCreativeReserve(gun, inventory);
    }

    static boolean hasCreativeReserve(ItemStack gun, List<ItemStack> inventory) {
        for (int slot = 6; slot < 9; slot++) {
            var ammo = AmmoCompatibility.assess(gun, inventory.get(slot));
            if (ammo.isCompatible() && ammo.infinite()) return true;
        }
        return false;
    }

    /** Rechecked for both pending previews and the final transfer; medical/equipment slots bypass this. */
    static boolean deliveryNeeded(Guard guard, ItemStack ammo) {
        if (!GuardOwnership.canSupply(guard) || GuardInfiniteAmmo.virtualReserve(guard)) return false;
        var inventory = ServiceEquipment.snapshot(guard);
        for (int weapon = 0; weapon < 2; weapon++) {
            var gun = inventory.get(weapon);
            try {
                if (!AmmoCompatibility.assess(gun, ammo).isCompatible() || !needsPhysicalReserve(guard, gun, inventory)) continue;
                // The item definition could have changed since the station prepared this delivery.
                var provider = GunProviders.find(gun).orElse(null);
                if (provider == null) continue;
                var reserve = provider.captureAmmo(gun.copy(), null);
                if (reserve.isReady() && !reserve.infiniteReserve()
                        && reserve.reserveSource() == GuardAmmoSummary.ReserveSource.PHYSICAL) {
                    return true;
                }
            } catch (RuntimeException | LinkageError unavailable) {
                return false;
            }
        }
        return false;
    }
}
