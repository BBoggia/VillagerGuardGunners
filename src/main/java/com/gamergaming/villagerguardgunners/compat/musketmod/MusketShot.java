package com.gamergaming.villagerguardgunners.compat.musketmod;

import com.gamergaming.villagerguardgunners.combat.GuardFriendlyFireSafety;
import com.gamergaming.villagerguardgunners.combat.aim.GuardShotAim;
import com.gamergaming.villagerguardgunners.guns.managed.ManagedGunStats;
import com.gamergaming.villagerguardgunners.init.ModConfigs;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.server.level.ServerLevel;
import net.neoforged.neoforge.event.entity.EntityJoinLevelEvent;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;
import tallestegg.guardvillagers.common.entities.Guard;

/** Only the synchronous native fire call made by this driver belongs to the current action. */
public final class MusketShot {
    public interface NativeImpact {}

    private static final ThreadLocal<MusketShot> ACTIVE = new ThreadLocal<>();
    private final Guard guard;
    private final LivingEntity target;
    private final ItemStack gun;
    private final GuardShotAim aim;
    private final ManagedGunStats stats;
    private final List<Projectile> checked = new ArrayList<>();
    private int attempted;

    private MusketShot(Guard guard, ItemStack gun, GuardShotAim aim, ManagedGunStats stats) {
        this.guard = guard;
        this.target = guard.getTarget();
        this.gun = gun;
        this.aim = aim;
        this.stats = stats;
    }

    static boolean fire(MusketAccess access, Guard guard, ItemStack gun, GuardShotAim aim, ManagedGunStats stats) {
        if (ACTIVE.get() != null || guard.getTarget() == null) return false;
        var action = new MusketShot(guard, gun, aim, stats);
        ACTIVE.set(action);
        try {
            access.discharge(guard, gun, aim.direction());
        } catch (RuntimeException | LinkageError failure) {
            // A later native effect can fail after an earlier projectile entered the world.
            if (action.checked.isEmpty()) return false;
        } finally {
            ACTIVE.remove();
        }
        // The native method ignores the result of entity insertion. Other mods can cancel it.
        if (!(guard.level() instanceof ServerLevel level)
                || action.checked.stream().noneMatch(shot -> level.getEntity(shot.getUUID()) == shot)) return false;
        try {
            access.playSound(guard, gun);
        } catch (RuntimeException | LinkageError ignored) {
            // Cosmetic failures must never grant another free use.
        }
        return true;
    }

    static void onJoin(EntityJoinLevelEvent event) {
        if (!(event.getEntity() instanceof NativeImpact) || !(event.getEntity() instanceof Projectile shot)) return;
        var action = ACTIVE.get();
        if (action == null || shot.getOwner() != action.guard) return;
        if (!action.clear(shot.getDeltaMovement())) {
            event.setCanceled(true);
            return;
        }
        shot.setPos(action.aim.projectileOrigin());
        action.checked.add(shot);
    }

    private boolean clear(Vec3 velocity) {
        if (++attempted > stats.pellets() || guard.getMainHandItem() != gun || guard.getTarget() != target
                || Math.abs(velocity.length() - stats.ballistics().speed()) > 0.001) return false;
        var direction = velocity.normalize();
        float yaw = (float) Math.toDegrees(Math.atan2(-direction.x, direction.z));
        float pitch = (float) Math.toDegrees(Math.atan2(-direction.y, direction.horizontalDistance()));
        var actual = new GuardShotAim(aim.gameTick(), aim.shotIndex(), aim.aimOrigin(), aim.projectileOrigin(),
                aim.targetPoint(), direction, yaw, pitch);
        return GuardFriendlyFireSafety.diagnoseShot(guard, target, actual, stats.ballistics(),
                ModConfigs.GUARD_GUNNERS.safety.baseClearance.get(), false).clear();
    }

    public static boolean protect(Projectile shot, Entity victim) {
        return !shot.level().isClientSide() && shot.getOwner() instanceof Guard guard
                && GuardFriendlyFireSafety.isProtected(guard, victim);
    }
}
