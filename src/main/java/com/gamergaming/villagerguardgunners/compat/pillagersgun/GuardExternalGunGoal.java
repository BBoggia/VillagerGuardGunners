package com.gamergaming.villagerguardgunners.compat.pillagersgun;

import com.gamergaming.villagerguardgunners.api.GuardEquipmentServiceAccess;
import com.gamergaming.villagerguardgunners.api.GuardSidearmAccess;
import com.gamergaming.villagerguardgunners.combat.engagement.GuardRulesOfEngagement;
import com.gamergaming.villagerguardgunners.guns.GuardActionPolicy;
import com.gamergaming.villagerguardgunners.guns.GuardOwnership;
import com.gamergaming.villagerguardgunners.medical.GuardLifeRuntime;
import com.gamergaming.villagerguardgunners.medical.MedicRuntime;
import com.gamergaming.villagerguardgunners.medical.TransportRuntime;
import com.gamergaming.villagerguardgunners.sidearm.SidearmState;
import java.util.EnumSet;
import java.util.List;
import java.util.function.BooleanSupplier;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.ai.goal.GoalSelector;
import tallestegg.guardvillagers.common.entities.Guard;

/** Keep the native goal for its own items. Recheck even on ticks without a selector update. */
public final class GuardExternalGunGoal extends Goal {
    private final Goal delegate;
    private final BooleanSupplier permitted;
    private boolean started;

    GuardExternalGunGoal(Goal delegate, BooleanSupplier permitted) {
        this.delegate = delegate;
        this.permitted = permitted;
        setFlags(delegate.getFlags());
    }

    static boolean install(Guard guard, Class<?> goalClass) {
        boolean gated = install(guard.goalSelector, goalClass,
                () -> guard.getTarget() != null && ownsItem(guard) && permitted(guard, guard.getTarget()));
        if (gated && guard.goalSelector.getAvailableGoals().stream()
                .noneMatch(entry -> entry.getGoal() instanceof HoldPosition)) {
            guard.goalSelector.addGoal(2, new HoldPosition(guard));
        }
        return gated;
    }

    private static boolean ownsItem(Guard guard) {
        return GuardOwnership.combat(guard, guard.getMainHandItem()).owner() == GuardActionPolicy.Owner.EXTERNAL;
    }

    // Delegating an item never delegates guard orders or permission to leave recovery.
    private static boolean permitted(Guard guard, LivingEntity target) {
        return guard.isAlive() && !guard.isRemoved()
                && GuardSidearmAccess.getState(guard) == SidearmState.PRIMARY_ACTIVE
                && GuardEquipmentServiceAccess.get(guard).readable()
                && !GuardLifeRuntime.blocked(guard) && !TransportRuntime.busy(guard)
                && !MedicRuntime.retreating(guard)
                && GuardRulesOfEngagement.mayEngage(guard, target);
    }

    /** Guard Villagers can otherwise start melee or kick even with the external goal stopped. */
    public static boolean blocksFallback(Guard guard, LivingEntity target) {
        if (target == null || guard.level().isClientSide()
                || PillagersGunCompatibility.build() == GuardActionPolicy.Build.ABSENT) return false;
        var decision = GuardOwnership.combat(guard, guard.getMainHandItem());
        return decision == GuardActionPolicy.Decision.UNSUPPORTED_ITEM
                || (decision.owner() == GuardActionPolicy.Owner.EXTERNAL && !permitted(guard, target));
    }

    private static final class HoldPosition extends Goal {
        private final Guard guard;

        HoldPosition(Guard guard) {
            this.guard = guard;
            setFlags(EnumSet.of(Flag.MOVE, Flag.LOOK));
        }

        @Override public boolean canUse() { return blocksFallback(guard, guard.getTarget()); }
        @Override public void start() { guard.getNavigation().stop(); }
    }

    static boolean install(GoalSelector selector, Class<?> goalClass, BooleanSupplier permitted) {
        // Forge adds another copy when the same entity joins a second time.
        var entries = List.copyOf(selector.getAvailableGoals());
        boolean gated = entries.stream().anyMatch(entry -> entry.getGoal() instanceof GuardExternalGunGoal);
        for (var entry : entries) {
            if (entry.getGoal().getClass() != goalClass) continue;
            selector.removeGoal(entry.getGoal());
            if (!gated) {
                selector.addGoal(entry.getPriority(), new GuardExternalGunGoal(entry.getGoal(), permitted));
                gated = true;
            }
        }
        return gated;
    }

    @Override public boolean canUse() {
        return permitted.getAsBoolean() && delegate.canUse();
    }

    @Override public boolean canContinueToUse() {
        return started && permitted.getAsBoolean() && delegate.canContinueToUse();
    }

    @Override public void start() {
        if (!started && permitted.getAsBoolean()) {
            delegate.start();
            started = true;
        }
    }

    @Override public void tick() {
        if (!started) return;
        if (permitted.getAsBoolean()) delegate.tick();
        else stop();
    }

    @Override public void stop() {
        if (started) {
            started = false;
            delegate.stop();
        }
    }

    @Override public boolean requiresUpdateEveryTick() {
        return delegate.requiresUpdateEveryTick();
    }

    @Override public boolean isInterruptable() {
        return delegate.isInterruptable();
    }
}
