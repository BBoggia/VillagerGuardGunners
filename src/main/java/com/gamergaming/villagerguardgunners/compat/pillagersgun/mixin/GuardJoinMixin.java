package com.gamergaming.villagerguardgunners.compat.pillagersgun.mixin;

import com.gamergaming.villagerguardgunners.compat.pillagersgun.PillagersGunCompatibility;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import net.minecraft.world.entity.Mob;
import tallestegg.guardvillagers.common.entities.Guard;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;

/** Only the 3.2.2 guard equipment calls. Goal registration and pillager initialization still run. */
@Pseudo
@Mixin(targets = "com.scarasol.pillagers_gun.event.ModEntityEvents", remap = false)
public abstract class GuardJoinMixin {
    // The port also rolls ammo independently for empty items on every join.
    // Fresh assignments already initialize their own stack.
    @WrapOperation(
            method = "onEntityLoad(Lnet/neoforged/neoforge/event/entity/EntityJoinLevelEvent;)V",
            at = @At(value = "INVOKE", target = "Lcom/scarasol/pillagers_gun/logic/GunMobHooks;initializeHeldGun(Lnet/minecraft/world/entity/Mob;)Z"),
            require = 0)
    private static boolean villagerGuardGunners$preserveGuardAmmo(Mob mob, Operation<Boolean> original) {
        if (mob instanceof Guard && PillagersGunCompatibility.build()
                == com.gamergaming.villagerguardgunners.guns.GuardActionPolicy.Build.NEO_GUARDS) return false;
        return original.call(mob);
    }

    @WrapOperation(
            method = "onEntityLoad(Lnet/neoforged/neoforge/event/entity/EntityJoinLevelEvent;)V",
            at = @At(value = "INVOKE", target = "Lcom/scarasol/pillagers_gun/compat/guardvillagers/GuardVillagersCompat;equipGuardIfNeeded(Lnet/minecraft/world/entity/Mob;)Z"),
            require = 0)
    private static boolean villagerGuardGunners$deferGuardRoll(Mob mob, Operation<Boolean> original) {
        if (PillagersGunCompatibility.deferEquipment(mob, () -> original.call(mob))) return false;
        return original.call(mob);
    }
}
