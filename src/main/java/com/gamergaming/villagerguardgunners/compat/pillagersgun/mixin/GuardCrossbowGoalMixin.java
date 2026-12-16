package com.gamergaming.villagerguardgunners.compat.pillagersgun.mixin;

import com.gamergaming.villagerguardgunners.compat.pillagersgun.PillagersGunItems;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import java.util.function.Predicate;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import tallestegg.guardvillagers.common.entities.Guard;

/** Both ports’ items extend CrossbowItem. Starting both goals in the same selector
 * pass clears the target when Guard Villagers stops its lower-priority goal. */
@Mixin(value = Guard.RangedCrossbowAttackPassiveGoal.class, remap = false)
public abstract class GuardCrossbowGoalMixin {
    @WrapOperation(method = "isHoldingCrossbow", require = 0, at = @At(value = "INVOKE",
            target = "Ltallestegg/guardvillagers/common/entities/Guard;isHolding(Ljava/util/function/Predicate;)Z"))
    private boolean villagerGuardGunners$excludeExternalItem(Guard guard, Predicate<ItemStack> predicate,
            Operation<Boolean> original) {
        if (PillagersGunItems.isNativeGun(guard.getMainHandItem())) return false;
        return original.call(guard, predicate);
    }
}
