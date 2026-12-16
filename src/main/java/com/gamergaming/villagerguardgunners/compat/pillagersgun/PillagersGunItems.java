package com.gamergaming.villagerguardgunners.compat.pillagersgun;

import com.gamergaming.villagerguardgunners.inventory.ItemCustomData;

import com.gamergaming.villagerguardgunners.guns.OptionalGunMods;

import com.gamergaming.villagerguardgunners.combat.GuardFriendlyFireSafety;
import com.gamergaming.villagerguardgunners.guns.GuardActionPolicy.Build;
import com.gamergaming.villagerguardgunners.guns.GunProviders;
import com.mojang.logging.LogUtils;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.EntityHitResult;
import net.neoforged.neoforge.event.entity.ProjectileImpactEvent;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;
import net.neoforged.neoforge.common.NeoForge;
import tallestegg.guardvillagers.common.entities.Guard;

public final class PillagersGunItems {
    private static volatile PillagersGunBackend backend;

    private PillagersGunItems() {}

    public static void register() {
        Build build = PillagersGunCompatibility.build();
        if (build != Build.NEO_GUARDS && build != Build.PILLAGERS_ONLY) return;
        try {
            backend = new PillagersGunBackend(new PillagersGunNative());
        } catch (ReflectiveOperationException | RuntimeException | LinkageError failure) {
            LogUtils.getLogger().warn("Cannot bind Pillager’s Gun {} items", PillagersGunCompatibility.version(), failure);
            return;
        }
        NeoForge.EVENT_BUS.addListener(PillagersGunItems::impact);
        NeoForge.EVENT_BUS.addListener(PillagersGunItems::damage);
        NeoForge.EVENT_BUS.addListener(PillagersGunItems::drops);
        GunProviders.register(new PillagersGunProvider(backend));
    }

    private static final String ISSUED = "villagerguardgunners:pillagers_gun_issued";

    /** Native selection switches affect new issues and offers, never items already owned by players. */
    public static boolean available(net.minecraft.resources.ResourceLocation id) {
        if (backend == null || !OptionalGunMods.PILLAGERS_GUN.equals(id.getNamespace())) return false;
        try {
            String key = switch (id.getPath()) {
                case "pistol" -> "Pistol";
                case "shotgun" -> "Shotgun";
                case "assault_rifle" -> "AssaultRifle";
                case "snipers_rifle" -> "SniperRifle";
                default -> null;
            };
            if (key == null) return false;
            var config = PillagersGunCompatibility.type("config.PillagersGunConfig");
            var settings = config.getMethod("values").invoke(null);
            var values = settings.getClass();
            String weight = Character.toLowerCase(key.charAt(0)) + key.substring(1) + "Weight";
            return Boolean.TRUE.equals(values.getMethod("enable" + key).invoke(settings))
                    && (double) values.getMethod(weight).invoke(settings) > 0;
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
        ItemCustomData.update(item, tag -> tag.putBoolean(ISSUED, true));
    }

    private static void drops(net.neoforged.neoforge.event.entity.living.LivingDropsEvent event) {
        if (!(event.getEntity() instanceof Guard)) return;
        event.getDrops().removeIf(drop -> {
            var stack = drop.getItem();
            if (!isNativeGun(stack)) return false;
            var tag = ItemCustomData.read(stack);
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
        try {
            assign.run();
        } finally {
            // Never replace player equipment or disturb a TaCZ handoff.
            var held = guard.getMainHandItem();
            if (held != previous && !held.isEmpty()
                    && PillagersGunProvider.ID.equals(PillagersGunProvider.key(held).getNamespace())
                    && unsupported(held)) {
                guard.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND, previous);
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
            event.setCanceled(true);
            event.getProjectile().discard();
        }
    }

    private static void damage(LivingIncomingDamageEvent event) {
        if (protectedHit(event.getSource().getDirectEntity(), event.getEntity())) event.setCanceled(true);
    }
}
