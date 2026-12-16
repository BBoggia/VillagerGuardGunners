package com.gamergaming.villagerguardgunners.compat.pillagersgun;

import static com.gamergaming.villagerguardgunners.compat.pillagersgun.PillagersGunCompatibility.type;

import java.lang.reflect.Method;
import java.lang.reflect.Modifier;
import net.minecraft.nbt.ListTag;
import net.minecraft.world.item.ArrowItem;
import net.minecraft.nbt.Tag;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.world.entity.projectile.AbstractArrow;
import net.minecraft.world.item.ItemStack;
import tallestegg.guardvillagers.entities.Guard;

/** Resolve the complete optional API before publishing a provider. Never call player use or reload. */
final class PillagersGunNative {
    record Definition(int capacity, int reload, int cooldown, int count, float speed, SoundEvent sound, Object type) {}

    final Class<?> gun = type("item.gun.GunItem");
    final Class<?> ammo = type("item.ammo.AmmoItem").asSubclass(ArrowItem.class);
    final Class<?> projectile = type("entity.projectile.Ammo").asSubclass(AbstractArrow.class);
    private final Method capacity = getter(gun, "getAmmoCount", int.class);
    private final Method cooldown = getter(gun, "getCooldownTime", int.class);
    private final Method count = getter(gun, "getShotCount", int.class);
    private final Method sound = getter(gun, "getFireSound", SoundEvent.class);
    private final Method supply = getter(gun, "getAmmo", ammo);
    private final Method speed = getter(ammo, "getSpeed", float.class);
    private final Method reload = staticMethod("getChargeDuration", int.class, ItemStack.class);
    private final Method read = staticMethod("getCurrentAmmoCount", int.class, ItemStack.class);

    Definition definition(ItemStack stack) {
        var item = stack.getItem();
        ArrowItem source = (ArrowItem) call(supply, item);
        if (!PillagersGunProvider.supply(PillagersGunProvider.key(stack))
                .equals(net.minecraft.core.registries.BuiltInRegistries.ITEM.getKey(source))) return null;
        return new Definition((int) call(capacity, item), (int) call(reload, null, stack),
                (int) call(cooldown, item), (int) call(count, item), (float) call(speed, source),
                (SoundEvent) call(sound, item), source);
    }

    boolean valid(ItemStack stack, Definition definition) {
        var data = stack.getTag();
        if (data == null) return true;
        if ((data.contains("ammo") && !data.contains("ammo", Tag.TAG_INT))
                || (data.contains("Charged") && !data.contains("Charged", Tag.TAG_BYTE))
                || (data.contains("ChargedProjectiles") && !data.contains("ChargedProjectiles", Tag.TAG_LIST))) {
            return false;
        }
        int rounds = loaded(stack);
        if (rounds < 0 || rounds > definition.capacity() || data.getBoolean("Charged") != (rounds > 0)) return false;
        var entries = (ListTag) data.get("ChargedProjectiles");
        if (entries == null || entries.isEmpty()) return rounds == 0;
        // Random initial equipment can have one entry even for a multi-projectile item.
        if (rounds == 0 || (entries.size() != 1 && entries.size() != definition.count())) return false;
        String expected = net.minecraft.core.registries.BuiltInRegistries.ITEM.getKey((ArrowItem) definition.type()).toString();
        for (int i = 0; i < entries.size(); i++) {
            var stored = entries.getCompound(i);
            if (!expected.equals(stored.getString("id")) || !stored.contains("Count", Tag.TAG_BYTE)
                    || stored.getByte("Count") != 1 || (stored.contains("tag") && !stored.contains("tag", Tag.TAG_COMPOUND))) {
                return false;
            }
        }
        return true;
    }

    void write(ItemStack stack, int rounds, ItemStack source) {
        ListTag entries = null;
        if (rounds == 0) {
            entries = new ListTag();
        } else if (loaded(stack) == 0) {
            var def = definition(stack);
            ItemStack single = source.isEmpty() ? new ItemStack((ArrowItem) def.type()) : source.copyWithCount(1);
            if (single.getItem() != def.type()) throw new IllegalArgumentException("Unexpected Pillager’s Gun supply");
            entries = new ListTag();
            for (int i = 0; i < def.count(); i++) {
                entries.add(single.save(new net.minecraft.nbt.CompoundTag()));
            }
        }
        // Keep charged item data intact when spending a round or topping up virtual ammo.
        var data = stack.getOrCreateTag();
        if (entries != null) data.put("ChargedProjectiles", entries);
        data.putBoolean("Charged", rounds > 0);
        data.putInt("ammo", rounds);
    }

    AbstractArrow create(Guard guard, ItemStack stack, Definition definition, int index) {
        var entries = stack.getTag().getList("ChargedProjectiles", Tag.TAG_COMPOUND);
        var source = ItemStack.of(entries.getCompound(index % entries.size()));
        if (source.getItem() != definition.type()) throw new IllegalStateException("Invalid charged item");
        var arrow = ((ArrowItem) definition.type()).createArrow(guard.level(), source, guard);
        arrow.setCritArrow(true);
        return arrow;
    }

    PillagersGunNative() throws ReflectiveOperationException {}

    int loaded(ItemStack stack) {
        return (int) call(read, null, stack);
    }

    private Method staticMethod(String name, Class<?> result, Class<?>... parameters) throws NoSuchMethodException {
        var method = gun.getMethod(name, parameters);
        if (!Modifier.isStatic(method.getModifiers()) || method.getReturnType() != result) {
            throw new NoSuchMethodException(name);
        }
        return method;
    }

    private static Method getter(Class<?> type, String name, Class<?> result) throws NoSuchMethodException {
        var method = type.getMethod(name);
        if (Modifier.isStatic(method.getModifiers()) || method.getReturnType() != result) {
            throw new NoSuchMethodException(name);
        }
        return method;
    }

    private static Object call(Method method, Object receiver, Object... args) {
        try {
            return method.invoke(receiver, args);
        } catch (ReflectiveOperationException failure) {
            throw new IllegalStateException(failure);
        }
    }
}
