package com.gamergaming.villagerguardgunners.guns;

import com.gamergaming.villagerguardgunners.api.GuardEquipmentServiceAccess;
import com.gamergaming.villagerguardgunners.api.GuardSidearmAccess;
import com.gamergaming.villagerguardgunners.medical.TransportRuntime;
import com.gamergaming.villagerguardgunners.sidearm.GuardSidearmTransactions;
import com.gamergaming.villagerguardgunners.sidearm.SidearmState;
import com.gamergaming.villagerguardgunners.combat.GuardCombatStatus;
import com.gamergaming.villagerguardgunners.combat.GuardShotSafety;
import com.gamergaming.villagerguardgunners.combat.WeaponReadiness;
import java.util.Objects;
import java.util.Optional;
import java.util.function.BooleanSupplier;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;
import tallestegg.guardvillagers.common.entities.Guard;

/**
 * The combat goal's single handle on a guard's weapon.
 *
 * <p>Every call is forwarded to the driver whose provider owns the stack in the
 * guard's main hand at that moment. A guard can therefore be handed a gun from
 * a different mod, or swap to a sidearm from one, without the goal noticing.</p>
 */
public final class GuardWeaponControl implements WeaponDriver {
    private final Guard guard;
    private final DriverSwitch drivers;
    private final WeaponDriver unboundDiagnostics;
    private ItemStack resolvedStack;
    private boolean externalGoal;
    private boolean gatedGoal;
    private GuardEquipmentHandoff equipmentHandoff;

    public GuardEquipmentHandoff equipmentHandoff() {
        return equipmentHandoff;
    }

    public void reserveEquipment(GuardEquipmentHandoff handoff) {
        if (equipmentHandoff == null) equipmentHandoff = Objects.requireNonNull(handoff);
    }

    public boolean externalGoalGated() {
        return gatedGoal;
    }

    public boolean externalGoalInstalled() {
        return externalGoal;
    }

    public void externalGoalInstalled(boolean installed) {
        externalGoalInstalled(installed, false);
    }

    public void externalGoalInstalled(boolean installed, boolean gated) {
        externalGoal = installed;
        gatedGoal = installed && gated;
        if (installed) mayControl();
    }

    /** Re-evaluate ownership even if the main hand still references the same stack. */
    public boolean mayControl() {
        if (GuardOwnership.canControl(guard)) return true;
        release();
        return false;
    }

    /** Only the selector can restore a saved pair after releasing the old driver.
     * The gated external goal cannot run until the primary is back in place. */
    public void restoreBeforeHandoff() {
        if (gatedGoal && drivers.current() == unboundDiagnostics && !guard.isUsingItem()
                && GuardSidearmAccess.getState(guard) == SidearmState.SIDEARM_ACTIVE
                && GuardEquipmentServiceAccess.get(guard).readable() && !TransportRuntime.busy(guard)) {
            GuardSidearmTransactions.returnPrimary(guard, true);
        }
    }

    private void release() {
        resolvedStack = null;
        if (drivers.current() != unboundDiagnostics) drivers.select(Optional.empty());
    }

    public GuardWeaponControl(Guard guard) {
        this.guard = Objects.requireNonNull(guard, "guard");
        this.unboundDiagnostics = NoGunProvider.INSTANCE.createDriver(guard);
        // The fallback driver exists from construction, as the goal's controller always has.
        this.drivers = new DriverSwitch(
                GunProviders.fallback(), provider -> provider.createDriver(guard), unboundDiagnostics);
        ((GuardWeaponControlAccess) guard).villagerGuardGunners$setWeaponControl(this);
    }

    /** Gun ownership is independent of any driver's retry or refresh timers. */
    public boolean canUseGunGoal(ItemStack heldStack) {
        return GuardOwnership.combat(guard, heldStack).managed();
    }

    /** The driver for the stack currently in the guard's main hand. */
    public WeaponDriver active() {
        ItemStack held = guard.getMainHandItem();
        if (held.isEmpty() || !GuardOwnership.canControl(guard)) {
            release();
            return unboundDiagnostics;
        }
        if (held != resolvedStack) {
            drivers.select(GunProviders.find(held));
            resolvedStack = held;
        }
        return drivers.current();
    }

    /** A driver this guard has already created, for callers that need one provider's own detail. */
    public <T extends WeaponDriver> Optional<T> driver(Class<T> type) {
        return drivers.driver(type);
    }

    /** Existing held-weapon driver only. Inspection must never select or create a driver. */
    public WeaponDriver observedDriver() {
        ItemStack held = guard.getMainHandItem();
        if (held.isEmpty() || held != resolvedStack || !GuardOwnership.canControl(guard)) {
            return unboundDiagnostics;
        }
        return GunProviders.find(held)
                .flatMap(provider -> drivers.driver(provider.id())).orElse(unboundDiagnostics);
    }

    /** Common diagnostic state for the currently held weapon. */
    public com.gamergaming.villagerguardgunners.combat.WeaponControllerDiagnostics controllerDiagnostics() {
        return observedDriver().captureControllerDiagnostics()
                .filter(com.gamergaming.villagerguardgunners.combat.WeaponControllerDiagnostics::controllerBound)
                .orElseGet(() ->
                com.gamergaming.villagerguardgunners.combat.WeaponControllerDiagnostics.unavailable(
                com.gamergaming.villagerguardgunners.combat.tactics.WeaponTacticsState
                        .forGuard(guard, com.gamergaming.villagerguardgunners.init.ModConfigs.GUARD_GUNNERS)
                        .snapshot()));
    }

    /** The driver this guard has already created for a provider, for that provider's own lifecycle calls. */
    public Optional<WeaponDriver> driverFor(String providerId) {
        return drivers.driver(providerId);
    }

    @Override
    public void startAiming() {
        active().startAiming();
    }

    @Override
    public void stopAiming() {
        active().stopAiming();
    }

    @Override
    public void deactivate() {
        // No selection here: a weapon may have been removed before the goal stops.
        if (mayControl()) drivers.current().deactivate();
    }

    @Override
    public void tick(LivingEntity target, boolean mayFire, BooleanSupplier safeToFire,
            BooleanSupplier burstSafetyCheck, boolean aimAtTarget) {
        active().tick(target, mayFire, safeToFire, burstSafetyCheck, aimAtTarget);
    }

    @Override
    public WeaponReadiness captureReadiness() {
        return active().captureReadiness();
    }

    @Override
    public boolean hasCurrentWeaponData(ItemStack heldStack) {
        return active().hasCurrentWeaponData(heldStack);
    }

    @Override
    public boolean isCurrentWeaponDryConfirmed() {
        return active().isCurrentWeaponDryConfirmed();
    }

    @Override
    public GuardCombatStatus.WeaponActivity getPlayerFacingActivity() {
        return active().getPlayerFacingActivity();
    }

    @Override
    public double getPreferredApproachDistance() {
        return active().getPreferredApproachDistance();
    }

    @Override
    public double getRetreatDistance() {
        return active().getRetreatDistance();
    }

    @Override
    public int getRequiredVisibleTicks() {
        return active().getRequiredVisibleTicks();
    }

    @Override
    public double getAimToleranceDegrees() {
        return active().getAimToleranceDegrees();
    }

    @Override
    public double getMinimumFiringRange() {
        return active().getMinimumFiringRange();
    }

    @Override
    public float getMaximumFiringRange() {
        return active().getMaximumFiringRange();
    }

    @Override
    public boolean hasValidFiringWindow() {
        return active().hasValidFiringWindow();
    }

    @Override
    public boolean canFireAtDistanceSquared(double distanceSquared) {
        return active().canFireAtDistanceSquared(distanceSquared);
    }

    @Override
    public boolean isCurrentWeaponExplosive() {
        return active().isCurrentWeaponExplosive();
    }

    @Override
    public boolean isWeaponAllowedByOrders() {
        return active().isWeaponAllowedByOrders();
    }

    @Override
    public Vec3 intentionalAimPoint(LivingEntity target) {
        return active().intentionalAimPoint(target);
    }

    @Override
    public GuardShotSafety.Result currentShotSafety(LivingEntity target) {
        return active().currentShotSafety(target);
    }

    @Override
    public GuardShotSafety.Result lastShotSafety() {
        return active().lastShotSafety();
    }

    @Override
    public LivingEntity lastShotTarget() {
        return active().lastShotTarget();
    }

    @Override
    public long lastShotGameTick() {
        return active().lastShotGameTick();
    }

    @Override
    public boolean isEquipmentServiceSafe() {
        return active().isEquipmentServiceSafe();
    }

    @Override
    public boolean isCoverageMovementSafe() {
        return active().isCoverageMovementSafe();
    }

    @Override
    public boolean isSidearmSwapSafe() {
        return active().isSidearmSwapSafe();
    }

    @Override
    public boolean isCurrentWeaponSidearmCompatible() {
        return active().isCurrentWeaponSidearmCompatible();
    }

    @Override
    public void prepareForSidearmTransition() {
        active().prepareForSidearmTransition();
    }

    @Override
    public void refreshAfterSidearmTransaction() {
        active().refreshAfterSidearmTransaction();
    }
}
