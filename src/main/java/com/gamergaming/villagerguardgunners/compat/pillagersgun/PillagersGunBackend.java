package com.gamergaming.villagerguardgunners.compat.pillagersgun;

import com.gamergaming.villagerguardgunners.combat.GuardShotEnvelope;
import com.gamergaming.villagerguardgunners.combat.aim.GuardShotAim;
import com.gamergaming.villagerguardgunners.guns.managed.ManagedGunBackend;
import com.gamergaming.villagerguardgunners.guns.managed.ManagedGunStats;
import com.mojang.logging.LogUtils;
import java.util.Optional;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.function.Predicate;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.projectile.AbstractArrow;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;
import tallestegg.guardvillagers.entities.Guard;

/** VGG owns the action. The mod provides the native stack format, sound and projectile. */
final class PillagersGunBackend implements ManagedGunBackend {
    final PillagersGunNative access;
    private final AtomicBoolean warned = new AtomicBoolean();

    PillagersGunBackend(PillagersGunNative access) {
        this.access = access;
    }

    private static float spread(int count) {
        return count > 1 ? 0.65F : 0.0F;
    }

    PillagersGunNative.Definition verified(ItemStack stack) {
        if (stack.getCount() != 1 || !access.gun.isInstance(stack.getItem())
                || PillagersGunProvider.category(PillagersGunProvider.key(stack)) == null) return null;
        try {
            var def = access.definition(stack);
            if (def == null || def.capacity() < 1 || def.count() < 1
                    || def.count() > com.gamergaming.villagerguardgunners.combat.tactics.WeaponTacticalTraits.MAX_PROJECTILE_COUNT
                    || def.reload() < 0 || !(def.speed() > 0) || !Float.isFinite(def.speed())
                    || !access.valid(stack, def)) return null;
            return def;
        } catch (RuntimeException | LinkageError failure) {
            warn(failure);
            return null;
        }
    }

    @Override public Optional<ManagedGunStats> stats(ItemStack stack) {
        var def = verified(stack);
        if (def == null) return Optional.empty();
        try {
            var flight = new GuardShotEnvelope.Ballistics(def.speed(), 80, 0, 0.01, spread(def.count()),
                    Vec3.ZERO, 0, Integer.MAX_VALUE);
            return Optional.of(new ManagedGunStats(Math.multiplyExact(50, Math.max(1, def.cooldown())),
                    false, def.capacity(), def.reload(), def.capacity(), def.count(), 32F, false, 0, flight, false));
        } catch (RuntimeException | LinkageError failure) {
            warn(failure);
            return Optional.empty();
        }
    }

    @Override public boolean fullRefillPerItem() { return true; }
    @Override public int loaded(ItemStack gun) { return access.loaded(gun); }
    @Override public void setLoaded(ItemStack gun, int rounds) { access.write(gun, rounds, ItemStack.EMPTY); }
    @Override public void load(ItemStack gun, int rounds, ItemStack supply) {
        access.write(gun, loaded(gun) + rounds, supply);
    }

    @Override public void afterShot(Guard guard, ItemStack gun) {
        gun.hurtAndBreak(1, guard, entity -> entity.broadcastBreakEvent(net.minecraft.world.InteractionHand.MAIN_HAND));
    }

    @Override public Outcome fire(Guard guard, ItemStack gun, GuardShotAim aim, Predicate<Entity> mayHit) {
        boolean accepted = false;
        try {
            var def = verified(gun);
            if (def == null || loaded(gun) <= 0) return Outcome.FAILED;
            Vec3 direction = aim.direction();
            for (int i = 0; i < def.count(); i++) {
                var shot = access.create(guard, gun, def, i);
                if (!access.projectile.isInstance(shot) || shot.getOwner() != guard) break;
                shot.pickup = AbstractArrow.Pickup.CREATIVE_ONLY;
                shot.setPos(aim.projectileOrigin());
                shot.shoot(direction.x, direction.y, direction.z, def.speed(), spread(def.count()));
                accepted |= guard.level().addFreshEntity(shot);
            }
            if (accepted) {
                guard.level().playSound(null, guard.getX(), guard.getY(), guard.getZ(),
                        def.sound(), SoundSource.HOSTILE, 1F, 1F);
            }
        } catch (RuntimeException | LinkageError failure) {
            // Charge exactly once even when a later projectile or the sound failed.
            warn(failure);
        }
        return accepted ? Outcome.FIRED : Outcome.FAILED;
    }

    private void warn(Throwable failure) {
        if (warned.compareAndSet(false, true)) LogUtils.getLogger().warn("Cannot use Pillager’s Gun item", failure);
    }
}
