package com.gamergaming.villagerguardgunners.compat.pillagersgun;

import com.gamergaming.villagerguardgunners.api.GuardNaturalLoadoutAccess;
import com.gamergaming.villagerguardgunners.guns.GuardActionPolicy;
import com.gamergaming.villagerguardgunners.guns.GuardActionPolicy.Build;
import com.gamergaming.villagerguardgunners.guns.GuardEquipmentHandoff;
import com.gamergaming.villagerguardgunners.guns.GuardOwnership;
import com.gamergaming.villagerguardgunners.guns.GuardWeaponControlAccess;
import com.gamergaming.villagerguardgunners.spawn.PendingGuardEquipment;
import com.gamergaming.villagerguardgunners.spawn.PendingGuardEquipment.Stage;
import com.mojang.logging.LogUtils;
import java.util.concurrent.atomic.AtomicBoolean;
import net.minecraft.world.entity.Mob;
import net.neoforged.fml.ModList;
import net.neoforged.neoforge.event.entity.EntityJoinLevelEvent;
import tallestegg.guardvillagers.common.entities.Guard;

/** Resolve optional hooks once. Join handling is limited to a single server-side guard. */
public final class PillagersGunCompatibility {
    private static final String ID = com.gamergaming.villagerguardgunners.guns.OptionalGunMods.PILLAGERS_GUN;
    private static final String PACKAGE = "com.scarasol.pillagers_gun.";
    private static final AtomicBoolean WARNED = new AtomicBoolean();
    private static volatile Installation installation = new Installation(Build.ABSENT, "absent", guard -> false, null);

    private PillagersGunCompatibility() {}

    @FunctionalInterface
    private interface EquipmentClaim {
        boolean test(Guard guard) throws ReflectiveOperationException;
    }

    private record Installation(Build build, String version, EquipmentClaim equipment, Class<?> goal) {}

    public static void initialize() {
        var mods = ModList.get();
        String version = mods.getModContainerById(ID)
                .map(container -> container.getModInfo().getVersion().toString()).orElse("unknown");
        try {
            Installation detected = detect(version);
            if (detected != null) {
                installation = detected;
                return;
            }
        } catch (ReflectiveOperationException | LinkageError | RuntimeException failure) {
            warn(version, failure);
        }
        installation = new Installation(Build.UNKNOWN, version, guard -> true, null);
        warn(version, null);
    }

    private static void warn(String version, Throwable failure) {
        if (WARNED.compareAndSet(false, true)) {
            String reason = failure == null ? "unrecognized build" : failure.toString();
            LogUtils.getLogger().warn("Cannot verify Pillager’s Gun {} guard settings ({}). Skipping overlapping guard actions.",
                    version, reason);
        }
    }

    static Class<?> type(String name) throws ClassNotFoundException {
        return Class.forName(PACKAGE + name, false, PillagersGunCompatibility.class.getClassLoader());
    }

    private static Class<?> goalType() throws ReflectiveOperationException {
        var goal = type("entity.goal.GunAttackGoal").asSubclass(net.minecraft.world.entity.ai.goal.Goal.class);
        goal.getConstructor(Mob.class, double.class, float.class);
        return goal;
    }

    private static Installation detect(String version) throws ReflectiveOperationException {
        if (!version.equals("3.2.2") && !version.equals("3.3.4")) return null;
        var events = type("event.ModEntityEvents");
        if (version.equals("3.3.4")) {
            events.getMethod("onEntityJoinLevel", EntityJoinLevelEvent.class);
            return new Installation(Build.PILLAGERS_ONLY, version, guard -> false, null);
        }
        var join = events.getMethod("onEntityLoad", EntityJoinLevelEvent.class);
        if (join.getReturnType() != void.class || !java.lang.reflect.Modifier.isStatic(join.getModifiers())) {
            return null;
        }
        var equip = type("compat.guardvillagers.GuardVillagersCompat").getMethod("equipGuardIfNeeded", Mob.class);
        if (equip.getReturnType() != boolean.class || !java.lang.reflect.Modifier.isStatic(equip.getModifiers())) {
            return null;
        }
        var initialize = type("logic.GunMobHooks").getMethod("initializeHeldGun", Mob.class);
        if (initialize.getReturnType() != boolean.class || !java.lang.reflect.Modifier.isStatic(initialize.getModifiers())) {
            return null;
        }
        var allowed = type("logic.GunMobEligibility").getMethod("isAllowedGunMob", Mob.class);
        var values = type("config.PillagersGunConfig").getMethod("values");
        var enabled = values.getReturnType().getMethod("enableGuardGuns");
        return new Installation(Build.NEO_GUARDS, version, guard -> Boolean.TRUE.equals(allowed.invoke(null, guard))
                && Boolean.TRUE.equals(enabled.invoke(values.invoke(null))), goalType());
    }

    public static Build build() {
        return installation.build();
    }

    public static String version() {
        return installation.version();
    }

    /** The switch defines who gets the roll. Its probability and outcome never grant a second roll. */
    public static boolean claimsEquipment(Guard guard) {
        try {
            return installation.equipment().test(guard);
        } catch (ReflectiveOperationException | LinkageError | RuntimeException failure) {
            warn(version(), failure);
            return true;
        }
    }

    /** Called only at the port's join-time equipment call, before it can write a saved hand. */
    public static boolean deferEquipment(Mob mob, Runnable nativeRoll) {
        if (build() != Build.NEO_GUARDS || !(mob instanceof Guard guard)
                || guard.level().isClientSide()) return false;
        if (!pending(guard)) {
            settled(guard);
            return true;
        }
        var state = PendingGuardEquipment.of(guard);
        switch (state.stage()) {
            case LOCAL -> reserve(guard, GuardActionPolicy.Decision.EXCLUSIVE_CONTROL, null);
            case NEO_PENDING -> reserve(guard, GuardActionPolicy.Decision.EXTERNAL_ROLL, () -> PillagersGunItems.assign(guard, () -> runAssignment(nativeRoll)));
            case FRESH -> {
                var decision = GuardActionPolicy.decide(build(), GuardOwnership.mode(),
                        GuardActionPolicy.Action.INITIAL_EQUIPMENT, claimsEquipment(guard), true, true);
                state.reserve(decision.managed() ? Stage.LOCAL : Stage.NEO_PENDING);
                reserve(guard, decision, () -> PillagersGunItems.assign(guard, () -> runAssignment(nativeRoll)));
            }
            default -> reserve(guard, GuardActionPolicy.Decision.HAND_CHANGED, null);
        }
        return true;
    }

    /** Only 3.2.2 uses this one-way marker. Its join handler sets it before checking
     * the equipment switch, chance or held item. A settled guard must also be
     * ineligible on a later load without VGG. Never mark a deferred native roll. */
    public static void settled(Guard guard) {
        if (build() == Build.NEO_GUARDS && !pending(guard)) {
            guard.getPersistentData().putBoolean("pillagers_gun.guard_equipment_rolled", true);
        }
    }

    private static void runAssignment(Runnable nativeRoll) {
        try {
            nativeRoll.run();
        } catch (LinkageError | RuntimeException failure) {
            warn(version(), failure);
        }
    }

    private static boolean pending(Guard guard) {
        return ((GuardNaturalLoadoutAccess) guard).villagerGuardGunners$hasPendingNaturalLoadout();
    }

    private static void reserve(Guard guard, GuardActionPolicy.Decision decision, Runnable assignment) {
        GuardWeaponControlAccess.control(guard).ifPresent(control ->
                control.reserveEquipment(new GuardEquipmentHandoff(decision, assignment)));
    }

    /** Inspect this guard once, after the external handler has registered its goal. */
    public static void afterJoin(EntityJoinLevelEvent event) {
        if (build() != Build.NEO_GUARDS || event.getLevel().isClientSide()
                || !(event.getEntity() instanceof Guard guard)) return;
        GuardWeaponControlAccess.control(guard).ifPresent(control -> {
            if (pending(guard) && control.equipmentHandoff() == null) {
                warn(version(), new IllegalStateException("Missing guard equipment hook"));
            }
            boolean gated = GuardExternalGunGoal.install(guard, installation.goal());
            control.externalGoalInstalled(gated, gated);
        });
    }
}
