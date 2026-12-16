package com.gamergaming.villagerguardgunners.compat.pillagersgun;

import com.gamergaming.villagerguardgunners.api.GuardNaturalLoadoutAccess;
import com.gamergaming.villagerguardgunners.guns.GuardActionPolicy;
import com.gamergaming.villagerguardgunners.guns.GuardActionPolicy.Build;
import com.gamergaming.villagerguardgunners.guns.GuardControlMode;
import com.gamergaming.villagerguardgunners.guns.GuardEquipmentHandoff;
import com.gamergaming.villagerguardgunners.guns.GuardOwnership;
import com.gamergaming.villagerguardgunners.guns.GuardWeaponControlAccess;
import com.gamergaming.villagerguardgunners.spawn.PendingGuardEquipment;
import com.gamergaming.villagerguardgunners.spawn.PendingGuardEquipment.Stage;
import com.mojang.logging.LogUtils;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.lang.reflect.Modifier;
import java.util.Map;
import java.util.concurrent.atomic.AtomicBoolean;
import net.minecraft.world.entity.Mob;
import net.minecraftforge.fml.ModList;
import net.minecraftforge.event.entity.EntityJoinLevelEvent;
import tallestegg.guardvillagers.entities.Guard;

/** Resolve optional hooks once. Join handling is limited to a single server-side guard. */
public final class PillagersGunCompatibility {
    private static final String ID = com.gamergaming.villagerguardgunners.guns.OptionalGunMods.PILLAGERS_GUN;
    private static final String PACKAGE = "com.scarasol.pillagers_gun.";
    private static final AtomicBoolean WARNED = new AtomicBoolean();
    private static volatile Installation installation = new Installation(Build.ABSENT, "absent", guard -> false, null, null);

    private PillagersGunCompatibility() {}

    @FunctionalInterface
    private interface EquipmentClaim {
        boolean test(Guard guard) throws ReflectiveOperationException;
    }

    private record Installation(Build build, String version, EquipmentClaim equipment, Class<?> goal,
            EquipmentService service) {}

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
        installation = new Installation(Build.UNKNOWN, version, guard -> true, null, null);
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
        if (!version.equals("4.0.1")) return null;
        type("event.EventHandler").getMethod("onEntityJoin", EntityJoinLevelEvent.class);
        var service = type("util.GunnerEquipmentService");
        var schedule = service.getMethod("scheduleBornWithGun", Mob.class);
        var tick = service.getMethod("tickBornWithGun", Mob.class);
        if (schedule.getReturnType() != void.class || !Modifier.isStatic(schedule.getModifiers())
                || tick.getReturnType() != void.class || !Modifier.isStatic(tick.getModifiers())) return null;
        var tasks = service.getDeclaredField("BORN_WITH_GUN_TASKS");
        var equip = service.getDeclaredMethod("tryEquip", Mob.class, boolean.class);
        if (tasks.getType() != Map.class || equip.getReturnType() != boolean.class
                || !Modifier.isStatic(tasks.getModifiers())
                || !Modifier.isStatic(equip.getModifiers())
                || !tasks.trySetAccessible() || !equip.trySetAccessible()) return null;
        var enabled = type("config.CommonConfig").getField("GUARD_SPAWN_WITH_GUN");
        var tag = net.minecraft.tags.TagKey.create(net.minecraft.core.registries.Registries.ENTITY_TYPE,
                net.minecraft.resources.ResourceLocation.tryBuild("forge", "born_with_gun"));
        return new Installation(Build.FORGE_GUARDS, version, guard -> guard.getType().is(tag)
                && Boolean.TRUE.equals(((java.util.function.Supplier<?>) enabled.get(null)).get()),
                goalType(), new EquipmentService(tasks, equip, schedule));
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

    private static final String CHECKED = "pillagers_gun:born_with_gun_checked";

    private record EquipmentService(Field tasks, Method equip, Method schedule) {
        boolean take(Guard guard) throws IllegalAccessException {
            return ((Map<?, ?>) tasks.get(null)).remove(guard) != null;
        }

        void assign(Guard guard) {
            try {
                equip.invoke(null, guard, true);
            } catch (ReflectiveOperationException | LinkageError | RuntimeException failure) {
                warn(version(), failure);
            }
        }
    }

    /** Reserve only a fresh guard's check. Recruits use the same config, so never change that switch. */
    public static void beforeJoin(EntityJoinLevelEvent event) {
        if (build() != Build.FORGE_GUARDS || event.getLevel().isClientSide() || event.loadedFromDisk()
                || !(event.getEntity() instanceof Guard guard) || guard.tickCount > 1
                || GuardOwnership.mode() != GuardControlMode.VILLAGER_GUARD_GUNNERS
                || !pending(guard) || guard.getPersistentData().getBoolean(CHECKED)
                || GuardWeaponControlAccess.control(guard).isEmpty()) return;
        try {
            // scheduleBornWithGun checks this flag before consuming the shared guard/recruit roll.
            if (installation.equipment().test(guard)) guard.getPersistentData().putBoolean(CHECKED, true);
        } catch (ReflectiveOperationException | LinkageError | RuntimeException failure) {
            warn(version(), failure);
        }
    }

    private static void interceptAssignment(Guard guard, boolean loadedFromDisk) {
        try {
            EquipmentService service = installation.service();
            // Take only this guard's winning task before its first tick. The native one-shot method
            // still chooses and initializes the item, without keeping a copy to restore for 80 ticks.
            boolean won = service.take(guard);
            if (!pending(guard)) return;
            var state = PendingGuardEquipment.of(guard);
            switch (state.stage()) {
                case FORGE_WON -> reserve(guard, GuardActionPolicy.Decision.EXTERNAL_ROLL, () -> PillagersGunItems.assign(guard, () -> service.assign(guard)));
                case LOCAL -> reserve(guard, GuardActionPolicy.Decision.EXCLUSIVE_CONTROL, null);
                case FRESH -> {
                    boolean claimed = won || installation.equipment().test(guard);
                    var decision = GuardActionPolicy.decide(build(), GuardOwnership.mode(),
                            GuardActionPolicy.Action.INITIAL_EQUIPMENT, claimed, true, true);
                    boolean external = decision.owner() == GuardActionPolicy.Owner.EXTERNAL;
                    // A protochunk can reach its first live join via the disk path. Only
                    // resume a proven fresh source that the native service never checked.
                    if (external && loadedFromDisk && !won && !guard.getPersistentData().getBoolean(CHECKED)) {
                        service.schedule().invoke(null, guard);
                        won = service.take(guard);
                    }
                    state.reserve(!external ? Stage.LOCAL : won ? Stage.FORGE_WON : Stage.FORGE_MISSED);
                    reserve(guard, decision, won ? () -> PillagersGunItems.assign(guard, () -> service.assign(guard)) : null);
                }
                case FORGE_MISSED -> reserve(guard, GuardActionPolicy.Decision.EXTERNAL_ROLL, null);
                default -> reserve(guard, GuardActionPolicy.Decision.HAND_CHANGED, null);
            }
        } catch (ReflectiveOperationException | LinkageError | RuntimeException failure) {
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
        if (build() != Build.FORGE_GUARDS || event.getLevel().isClientSide()
                || !(event.getEntity() instanceof Guard guard)) return;
        interceptAssignment(guard, event.loadedFromDisk());
        GuardWeaponControlAccess.control(guard).ifPresent(control -> {
            boolean gated = GuardExternalGunGoal.install(guard, installation.goal());
            control.externalGoalInstalled(gated, gated);
        });
    }
}
