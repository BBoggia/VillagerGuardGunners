package com.gamergaming.villagerguardgunners.compat.musketmod.mixin;

import com.gamergaming.villagerguardgunners.compat.musketmod.MusketShot;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.phys.EntityHitResult;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Intercept before ignition or deferred multi-projectile damage, even if an ally moved after launch. */
@Pseudo
@Mixin(targets = "ewewukek.musketmod.BulletEntity", remap = false)
public abstract class MusketBulletMixin implements MusketShot.NativeImpact {
    @Inject(method = {"m_5790_(Lnet/minecraft/world/phys/EntityHitResult;)V",
            "onHitEntity(Lnet/minecraft/world/phys/EntityHitResult;)V"}, at = @At("HEAD"),
            cancellable = true, require = 1)
    private void villagerGuardGunners$protectAlly(EntityHitResult hit, CallbackInfo ci) {
        var shot = (Projectile) (Object) this;
        if (MusketShot.protect(shot, hit.getEntity())) {
            shot.discard();
            ci.cancel();
        }
    }
}
