package com.gamergaming.villagerguardgunners.mixin;

import com.gamergaming.villagerguardgunners.api.GuardNaturalLoadoutAccess;
import com.gamergaming.villagerguardgunners.compat.pillagersgun.PillagersGunCompatibility;
import com.gamergaming.villagerguardgunners.guns.GuardActionPolicy.Build;
import com.gamergaming.villagerguardgunners.spawn.NaturalGuardSpawnIntegration;
import com.gamergaming.villagerguardgunners.spawn.NaturalGuardSpawnSource;
import com.gamergaming.villagerguardgunners.spawn.PendingGuardEquipment;
import net.minecraft.core.BlockPos;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.core.Holder;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.commands.SummonCommand;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import org.spongepowered.asm.mixin.injection.callback.LocalCapture;
import tallestegg.guardvillagers.common.entities.Guard;

/** /summon with custom data skips finalizeSpawn and Guard Villagers' initial equipment pass. */
@Mixin(SummonCommand.class)
public abstract class GuardSummonMixin {
    @Inject(method = "createEntity", locals = LocalCapture.CAPTURE_FAILSOFT,
            at = @At(value = "INVOKE",
            target = "Lnet/minecraft/server/level/ServerLevel;tryAddFreshEntityWithPassengers(Lnet/minecraft/world/entity/Entity;)Z"))
    private static void villagerGuardGunners$markNewCommandGuard(CommandSourceStack source,
            Holder.Reference<EntityType<?>> type, Vec3 position, CompoundTag supplied, boolean finalizeSpawn,
            CallbackInfoReturnable<Entity> callback, BlockPos pos, CompoundTag entityData,
            ServerLevel level, Entity entity) {
        if (!finalizeSpawn && entity instanceof Guard guard && guard.getMainHandItem().isEmpty()
                && PillagersGunCompatibility.build() == Build.NEO_GUARDS
                && !((GuardNaturalLoadoutAccess) guard).villagerGuardGunners$hasPendingNaturalLoadout()
                && PendingGuardEquipment.freshCommand(supplied) && PillagersGunCompatibility.claimsEquipment(guard)) {
            NaturalGuardSpawnIntegration.markInitialSpawn(guard, NaturalGuardSpawnSource.COMMAND);
            PendingGuardEquipment.of(guard).capture(guard.getMainHandItem());
        }
    }
}
