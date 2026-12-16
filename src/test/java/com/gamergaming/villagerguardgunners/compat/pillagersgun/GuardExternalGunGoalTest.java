package com.gamergaming.villagerguardgunners.compat.pillagersgun;

import static org.junit.jupiter.api.Assertions.*;

import java.util.EnumSet;
import java.util.concurrent.atomic.AtomicBoolean;
import net.minecraft.util.profiling.InactiveProfiler;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.ai.goal.GoalSelector;
import org.junit.jupiter.api.Test;

final class GuardExternalGunGoalTest {
    private static class NativeGoal extends Goal {
        int checks;
        int starts;
        int ticks;
        int stops;

        NativeGoal() { setFlags(EnumSet.of(Flag.LOOK, Flag.MOVE)); }
        @Override public boolean canUse() { checks++; return true; }
        @Override public void start() { starts++; }
        @Override public void tick() { ticks++; }
        @Override public void stop() { stops++; }
        @Override public boolean requiresUpdateEveryTick() { return true; }
        @Override public boolean isInterruptable() { return false; }
    }

    @Test
    void onlyTheExactGoalIsGatedAndRepeatJoinsKeepOneCopy() {
        var selector = new GoalSelector(() -> InactiveProfiler.INSTANCE);
        var unrelated = new NativeGoal() {};
        selector.addGoal(3, unrelated);
        assertFalse(GuardExternalGunGoal.install(selector, NativeGoal.class, () -> true));
        var nativeGoal = new NativeGoal();
        selector.addGoal(1, nativeGoal);
        assertTrue(GuardExternalGunGoal.install(selector, NativeGoal.class, () -> true));
        selector.addGoal(1, new NativeGoal());
        assertTrue(GuardExternalGunGoal.install(selector, NativeGoal.class, () -> true));
        assertEquals(2, selector.getAvailableGoals().size());
        assertTrue(selector.getAvailableGoals().stream().anyMatch(entry -> entry.getGoal() == unrelated));
        var entry = selector.getAvailableGoals().stream().filter(g -> g.getGoal() != unrelated).findFirst().orElseThrow();
        assertEquals(1, entry.getPriority());
        var gate = assertInstanceOf(GuardExternalGunGoal.class, entry.getGoal());
        assertEquals(nativeGoal.getFlags(), gate.getFlags());
        assertTrue(gate.requiresUpdateEveryTick());
        assertFalse(gate.isInterruptable());
        assertTrue(gate.canUse());
        assertEquals(1, nativeGoal.checks);
    }

    @Test
    void handoffBetweenSelectorUpdatesStopsTheDelegateExactlyOnce() {
        var permitted = new AtomicBoolean();
        var delegate = new NativeGoal();
        var goal = new GuardExternalGunGoal(delegate, permitted::get);
        assertFalse(goal.canUse());
        assertEquals(0, delegate.checks);
        goal.start();
        assertEquals(0, delegate.starts);
        permitted.set(true);
        assertTrue(goal.canUse());
        goal.start();
        goal.tick();
        permitted.set(false);
        assertFalse(goal.canContinueToUse());
        goal.tick();
        goal.stop();
        assertEquals(1, delegate.stops);
        assertEquals(1, delegate.ticks);
        permitted.set(true);
        goal.tick();
        assertEquals(1, delegate.ticks);
        goal.start();
        goal.tick();
        assertEquals(2, delegate.starts);
        assertEquals(2, delegate.ticks);
    }
}
