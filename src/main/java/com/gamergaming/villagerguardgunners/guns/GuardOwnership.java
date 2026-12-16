package com.gamergaming.villagerguardgunners.guns;

import com.gamergaming.villagerguardgunners.compat.pillagersgun.PillagersGunItems;

import com.gamergaming.villagerguardgunners.api.GuardNaturalLoadoutAccess;
import com.gamergaming.villagerguardgunners.compat.pillagersgun.PillagersGunCompatibility;
import com.gamergaming.villagerguardgunners.guns.GuardActionPolicy.Action;
import com.gamergaming.villagerguardgunners.guns.GuardActionPolicy.Build;
import com.gamergaming.villagerguardgunners.guns.GuardActionPolicy.Decision;
import com.gamergaming.villagerguardgunners.init.ModConfigs;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.item.ItemStack;
import tallestegg.guardvillagers.entities.Guard;

/** Server policy for an individual guard. Reading a decision never binds a driver or consumes a roll. */
public final class GuardOwnership {
    private GuardOwnership() {}

    public static GuardControlMode mode() {
        return ModConfigs.GUARD_GUNNERS.compatibility.pillagersGun.get();
    }

    public static Decision equipment(Guard guard, boolean handUnchanged) {
        if (!handUnchanged) return Decision.HAND_CHANGED;
        Build build = PillagersGunCompatibility.build();
        if (build == Build.ABSENT || build == Build.PILLAGERS_ONLY) return Decision.NO_GUARD_HOOK;
        GuardEquipmentHandoff handoff = GuardWeaponControlAccess.control(guard)
                .map(GuardWeaponControl::equipmentHandoff).orElse(null);
        if (handoff != null) return handoff.decision();
        return GuardActionPolicy.decide(build, mode(), Action.INITIAL_EQUIPMENT,
                PillagersGunCompatibility.claimsEquipment(guard), false, true);
    }

    /** Only call after claiming the live spawn source, never from inspection or issuance checks. */
    public static Decision finishEquipment(Guard guard, boolean handUnchanged) {
        Decision decision = equipment(guard, handUnchanged);
        GuardWeaponControlAccess.control(guard).map(GuardWeaponControl::equipmentHandoff)
                .ifPresent(handoff -> handoff.finish(handUnchanged));
        return decision;
    }

    public static Decision combat(Guard guard, ItemStack stack) {
        Decision control = item(guard, stack, Action.COMBAT);
        return control.managed() && !GunProviders.isGun(stack) ? Decision.UNRECOGNIZED : control;
    }

    public static Decision supplies(Guard guard, ItemStack stack) {
        return item(guard, stack, Action.SUPPLIES);
    }

    public static boolean canSupply(Guard guard) {
        return supplies(guard, guard.getMainHandItem()).managed();
    }

    /** Retain vanilla and empty-hand lifecycle cleanup when the guard has no competing controller. */
    public static boolean canControl(Guard guard) {
        return item(guard, guard.getMainHandItem(), Action.COMBAT).managed();
    }

    private static Decision item(Guard guard, ItemStack stack, Action action) {
        Build build = PillagersGunCompatibility.build();
        if (build == Build.ABSENT) return Decision.NO_GUARD_HOOK;
        if (stack == null || stack.isEmpty()) return Decision.MANAGED;
        boolean nativeItem = OptionalGunMods.PILLAGERS_GUN.equals(
                BuiltInRegistries.ITEM.getKey(stack.getItem()).getNamespace());
        if (nativeItem && build != Build.UNKNOWN && PillagersGunItems.unsupported(stack)) {
            return Decision.UNSUPPORTED_ITEM;
        }
        if (build == Build.PILLAGERS_ONLY) return Decision.NO_GUARD_HOOK;
        // The 3.2.2 port only adds TaCZ support to pillagers. Forge's guard goal also handles TaCZ.
        boolean shared = nativeItem || (build != Build.NEO_GUARDS && GunProviders.find(stack)
                .map(provider -> OptionalGunMods.TACZ.equals(provider.id())).orElse(false));
        if (!shared) return Decision.MANAGED;
        GuardWeaponControl control = GuardWeaponControlAccess.control(guard).orElse(null);
        boolean installed = build == Build.UNKNOWN || control == null || control.externalGoalInstalled();
        boolean exclusive = installed && control != null && control.externalGoalGated()
                && GunProviders.isGun(stack);
        Decision decision = GuardActionPolicy.sharedItem(build, mode(), action, installed, exclusive, !nativeItem);
        return GuardActionPolicy.applyCombatSetting(decision, nativeItem, ModConfigs.GUARD_GUNNERS.enabled.get());
    }

    public static String describe(Guard guard) {
        ItemStack held = guard.getMainHandItem();
        return "Pillager’s Gun " + PillagersGunCompatibility.version() + " (" + PillagersGunCompatibility.build()
                + "), mode=" + mode() + ", new loadouts=" + describeEquipment(guard)
                + ", combat=" + describe(combat(guard, held)) + ", supplies=" + describe(supplies(guard, held));
    }

    private static String describeEquipment(Guard guard) {
        var build = PillagersGunCompatibility.build();
        if ((build == Build.FORGE_GUARDS || build == Build.NEO_GUARDS)
                && GuardWeaponControlAccess.control(guard).map(GuardWeaponControl::equipmentHandoff).isEmpty()
                && !((GuardNaturalLoadoutAccess) guard).villagerGuardGunners$hasPendingNaturalLoadout()) {
            return "already settled";
        }
        return describe(equipment(guard, true));
    }

    private static String describe(Decision decision) {
        return decision.owner() + " (" + decision + ")";
    }
}
