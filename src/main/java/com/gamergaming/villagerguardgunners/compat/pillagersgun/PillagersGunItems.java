package com.gamergaming.villagerguardgunners.compat.pillagersgun;

import com.gamergaming.villagerguardgunners.guns.OptionalGunMods;

import com.gamergaming.villagerguardgunners.guns.GuardWeaponControlAccess;

import com.gamergaming.villagerguardgunners.combat.GuardFriendlyFireSafety;
import com.gamergaming.villagerguardgunners.guns.GuardActionPolicy.Build;
import com.gamergaming.villagerguardgunners.guns.GunProviders;
import com.mojang.logging.LogUtils;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraftforge.event.entity.ProjectileImpactEvent;
import net.minecraftforge.event.entity.living.LivingAttackEvent;
import net.minecraftforge.common.MinecraftForge;
import tallestegg.guardvillagers.entities.Guard;

public final class PillagersGunItems {
    private static volatile PillagersGunBackend backend;

    private PillagersGunItems() {}

    public static void register() {
        Build build = PillagersGunCompatibility.build();
        if (build != Build.FORGE_GUARDS) return;
        try {
            backend = new PillagersGunBackend(new PillagersGunNative());
        } catch (ReflectiveOperationException | RuntimeException | LinkageError failure) {
            LogUtils.getLogger().warn("Cannot bind Pillager’s Gun {} items", PillagersGunCompatibility.version(), failure);
            return;
        }
        MinecraftForge.EVENT_BUS.addListener(PillagersGunItems::impact);
        MinecraftForge.EVENT_BUS.addListener(PillagersGunItems::damage);
        MinecraftForge.EVENT_BUS.addListener(PillagersGunItems::drops);
        GunProviders.register(new PillagersGunProvider(backend));
    }

    private static final String ISSUED = "villagerguardgunners:pillagers_gun_issued";

    /** Native selection switches affect new issues and offers, never items already owned by players. */
    public static boolean available(net.minecraft.resources.ResourceLocation id) {
        if (backend == null || !OptionalGunMods.PILLAGERS_GUN.equals(id.getNamespace())) return false;
        try {
            String field = switch (id.getPath()) {
                case "pistol" -> "GUARD_PISTOL_CHANCE";
                case "shotgun" -> "GUARD_SHOTGUN_CHANCE";
                case "assault_rifle" -> "GUARD_ASSAULT_CHANCE";
                case "snipers_rifle" -> "GUARD_SNIPERS_RIFLE_CHANCE";
                default -> null;
            };
            if (field == null) return false;
            var config = PillagersGunCompatibility.type("config.CommonConfig");
            var value = (net.minecraftforge.common.ForgeConfigSpec.ConfigValue<?>) config.getField(field).get(null);
            return value.get() instanceof Number number && number.doubleValue() > 0;
        } catch (ReflectiveOperationException | RuntimeException | LinkageError ignored) {
            return false;
        }
    }

    public static boolean availableAmmo(net.minecraft.resources.ResourceLocation ammo) {
        if (!ammo.getPath().endsWith("_ammo")) return false;
        var gun = net.minecraft.resources.ResourceLocation.tryBuild(ammo.getNamespace(),
                ammo.getPath().substring(0, ammo.getPath().length() - 5));
        return gun != null && available(gun) && GunProviders.byId(OptionalGunMods.PILLAGERS_GUN)
                .filter(provider -> provider.knowsAmmoId(ammo) && provider.knowsGunId(gun)).isPresent();
    }

    /** Tag only newly assigned native items. A player-supplied replacement retains its own drop behavior. */
    public static void markIssued(ItemStack item) {
        if (!isNativeGun(item) || !OptionalGunMods.PILLAGERS_GUN.equals(PillagersGunProvider.key(item).getNamespace())) return;
        item.getOrCreateTag().putBoolean(ISSUED, true);
    }

    private static void drops(net.minecraftforge.event.entity.living.LivingDropsEvent event) {
        if (!(event.getEntity() instanceof Guard)) return;
        event.getDrops().removeIf(drop -> {
            var stack = drop.getItem();
            if (!isNativeGun(stack)) return false;
            var tag = stack.getTag();
            return tag != null && tag.getBoolean(ISSUED);
        });
    }

    public static boolean isNativeGun(ItemStack stack) {
        return backend != null && !stack.isEmpty() && backend.access.gun.isInstance(stack.getItem());
    }

    /** Called only for this mod's namespace on verified builds. */
    public static boolean unsupported(ItemStack stack) {
        return backend == null || backend.verified(stack) == null;
    }

    static void assign(Guard guard, Runnable assign) {
        var previous = guard.getMainHandItem();
        float previousDropChance = ((GuardWeaponControlAccess) guard).villagerGuardGunners$mainHandDropChance();
        try {
            assign.run();
        } finally {
            // Never replace player equipment or disturb a TaCZ handoff.
            var held = guard.getMainHandItem();
            if (held != previous && !held.isEmpty()
                    && PillagersGunProvider.ID.equals(PillagersGunProvider.key(held).getNamespace())
                    && unsupported(held)) {
                guard.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND, previous);
                guard.setDropChance(net.minecraft.world.entity.EquipmentSlot.MAINHAND, previousDropChance);
            } else if (held != previous) {
                markIssued(held);
            }
        }
    }

    private static boolean protectedHit(Entity direct, Entity victim) {
        return direct instanceof Projectile shot && !shot.level().isClientSide()
                && backend.access.projectile.isInstance(shot) && shot.getOwner() instanceof Guard guard
                && GuardFriendlyFireSafety.isProtected(guard, victim);
    }

    private static void impact(ProjectileImpactEvent event) {
        if (event.getRayTraceResult() instanceof EntityHitResult hit
                && protectedHit(event.getProjectile(), hit.getEntity())) {
            event.setImpactResult(ProjectileImpactEvent.ImpactResult.STOP_AT_CURRENT_NO_DAMAGE);
        }
    }

    private static void damage(LivingAttackEvent event) {
        if (protectedHit(event.getSource().getDirectEntity(), event.getEntity())) event.setCanceled(true);
    }
}
