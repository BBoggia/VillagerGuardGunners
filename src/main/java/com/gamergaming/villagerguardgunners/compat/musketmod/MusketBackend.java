package com.gamergaming.villagerguardgunners.compat.musketmod;

import com.gamergaming.villagerguardgunners.combat.GuardShotEnvelope;
import com.gamergaming.villagerguardgunners.combat.aim.GuardShotAim;
import com.gamergaming.villagerguardgunners.guns.managed.ManagedGunBackend;
import com.gamergaming.villagerguardgunners.guns.managed.ManagedGunStats;
import java.util.Optional;
import java.util.function.Predicate;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;
import tallestegg.guardvillagers.entities.Guard;

final class MusketBackend implements ManagedGunBackend {
    final MusketAccess access;

    MusketBackend(MusketAccess access) {
        this.access = access;
    }

    @Override public Optional<ManagedGunStats> stats(ItemStack gun) {
        if (gun.getCount() != 1 || !access.gun.isInstance(gun.getItem())
                || MusketProvider.category(MusketProvider.key(gun)) == null) return Optional.empty();
        try {
            var item = gun.getItem();
            var reload = access.reload(gun);
            float speed = access.speed(item);
            float spread = access.spread(item);
            float reduction = access.dropReduction(item);
            int count = access.pellets(item);
            if (!Float.isFinite(speed) || speed <= 0 || !Float.isFinite(spread) || spread < 0
                    || !Float.isFinite(reduction) || reduction > 1 || count < 1 || count > Byte.MAX_VALUE) {
                return Optional.empty();
            }
            // The driver checks the central line. MusketShot checks each native result after spread.
            var flight = new GuardShotEnvelope.Ballistics(speed, 100, 0.05 * (1 - reduction), 0.01,
                    0, Vec3.ZERO, 0, Integer.MAX_VALUE);
            return Optional.of(new ManagedGunStats(1000, false, 1, reload.fullTicks(), 1, count, 32F,
                    false, 0, flight, false));
        } catch (RuntimeException | LinkageError failure) {
            return Optional.empty();
        }
    }

    @Override public int loaded(ItemStack gun) { return access.loaded(gun) ? 1 : 0; }

    @Override public void setLoaded(ItemStack gun, int rounds) {
        access.setLoaded(gun, rounds > 0);
    }

    @Override public boolean canReloadWithoutReserve(ItemStack gun) {
        return access.reload(gun).prepaid() || access.infinite(gun);
    }

    @Override public int remainingReloadTicks(ItemStack gun, int fullTicks) {
        return access.reload(gun).remainingTicks();
    }

    @Override public void afterShot(Guard guard, ItemStack gun) {
        gun.hurtAndBreak(1, guard, entity -> entity.broadcastBreakEvent(net.minecraft.world.InteractionHand.MAIN_HAND));
    }

    @Override public Outcome fire(Guard guard, ItemStack gun, GuardShotAim aim, Predicate<Entity> mayHit) {
        var current = stats(gun);
        if (current.isEmpty() || !access.loaded(gun)) return Outcome.FAILED;
        return MusketShot.fire(access, guard, gun, aim, current.get()) ? Outcome.FIRED : Outcome.FAILED;
    }
}
