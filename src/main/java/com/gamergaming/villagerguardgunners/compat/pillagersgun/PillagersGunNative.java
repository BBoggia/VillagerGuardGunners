package com.gamergaming.villagerguardgunners.compat.pillagersgun;

import static com.gamergaming.villagerguardgunners.compat.pillagersgun.PillagersGunCompatibility.type;

import java.lang.reflect.Constructor;
import java.lang.reflect.Method;
import java.lang.reflect.Modifier;
import net.minecraft.core.component.DataComponents;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.Level;
import net.minecraft.nbt.Tag;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.world.entity.projectile.AbstractArrow;
import net.minecraft.world.item.ItemStack;
import tallestegg.guardvillagers.common.entities.Guard;

/** Resolve the complete optional API before publishing a provider. Never call player use or reload. */
final class PillagersGunNative {
    record Definition(int capacity, int reload, int cooldown, int count, float speed, SoundEvent sound, Object type) {}

    final Class<?> gun = type("item.GunItem");
    final Class<?> ammo = type("item.AmmoItem");
    final Class<? extends AbstractArrow> projectile = type("entity.projectile.BulletEntity").asSubclass(AbstractArrow.class);
    private final Class<?> kind = type("item.GunType");
    private final Method gunType = getter(gun, "gunType", kind);
    private final Method id = getter(kind, "id", String.class);
    private final Method capacity = getter(kind, "magazineSize", int.class);
    private final Method reload = getter(kind, "reloadTicks", int.class);
    private final Method cooldown = getter(kind, "cooldownTicks", int.class);
    private final Method count = getter(kind, "burstCount", int.class);
    private final Method speed = getter(kind, "velocity", float.class);
    private final Method sound = getter(kind, "fireSound", SoundEvent.class);
    private final Method read = staticMethod("getLoadedAmmo", int.class, ItemStack.class);
    private final Method write = staticMethod("setLoadedAmmo", void.class, ItemStack.class, int.class);
    private final Constructor<? extends AbstractArrow> factory =
            projectile.getConstructor(Level.class, LivingEntity.class, kind);

    // Both supported ports keep the definition on a fixed GunType enum.
    private final java.util.Map<Object, Definition> definitions = new java.util.concurrent.ConcurrentHashMap<>();

    Definition definition(ItemStack stack) {
        return definitions.computeIfAbsent(stack.getItem(), item -> readDefinition(stack));
    }

    private Definition readDefinition(ItemStack stack) {
        var type = call(gunType, stack.getItem());
        if (!PillagersGunProvider.key(stack).getPath().equals(call(id, type))) return null;
        return new Definition((int) call(capacity, type), (int) call(reload, type), (int) call(cooldown, type),
                (int) call(count, type), (float) call(speed, type), (SoundEvent) call(sound, type), type);
    }

    boolean valid(ItemStack stack, Definition definition) {
        var data = stack.getOrDefault(DataComponents.CUSTOM_DATA, CustomData.EMPTY).copyTag();
        if (!data.contains("GunData")) return true;
        if (!data.contains("GunData", Tag.TAG_COMPOUND)) return false;
        var gunData = data.getCompound("GunData");
        if (gunData.contains("LoadedAmmo") && !gunData.contains("LoadedAmmo", Tag.TAG_INT)) return false;
        int rounds = gunData.getInt("LoadedAmmo");
        return rounds >= 0 && rounds <= definition.capacity();
    }

    void write(ItemStack stack, int rounds, ItemStack source) {
        call(write, null, stack, rounds);
    }

    AbstractArrow create(Guard guard, ItemStack stack, Definition definition, int index) {
        try {
            return factory.newInstance(guard.level(), guard, definition.type());
        } catch (ReflectiveOperationException failure) {
            throw new IllegalStateException(failure);
        }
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
