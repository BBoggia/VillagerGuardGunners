package com.gamergaming.villagerguardgunners.compat.musketmod;

import java.lang.reflect.Method;
import java.lang.reflect.Modifier;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;
import org.apache.commons.lang3.tuple.Pair;
import tallestegg.guardvillagers.entities.Guard;

/** Musket Mod is optional. Resolve all required methods before registering any items. */
final class MusketAccess {
    final Class<? extends Item> gun = type("GunItem").asSubclass(Item.class);
    final Class<? extends Item> cartridge = type("CartridgeItem").asSubclass(Item.class);
    private final Method loaded = bind(true, "isLoaded", boolean.class, ItemStack.class);
    private final Method stage = bind(true, "getLoadingStage", int.class, ItemStack.class);
    private final Method writeLoaded = bind(true, "setLoaded", void.class, ItemStack.class, boolean.class);
    private final Method writeStage = bind(true, "setLoadingStage", void.class, ItemStack.class, int.class);
    private final Method infinity = bind(true, "hasInfinity", boolean.class, ItemStack.class);
    private final Method duration = bind(true, "getLoadingDuration", Pair.class, ItemStack.class);
    private final Method speed = bind(false, "bulletSpeed", float.class);
    private final Method count = bind(false, "pelletCount", int.class);
    private final Method spread = bind(false, "bulletStdDev", float.class);
    private final Method drop = bind(false, "bulletDropReduction", float.class);
    private final Method offset = bind(false, "smokeOffsetFor", Vec3.class, LivingEntity.class, InteractionHand.class);
    private final Method sound = bind(false, "fireSound", SoundEvent.class, ItemStack.class);
    private final Method fire = bind(false, "fire", void.class, LivingEntity.class, ItemStack.class, Vec3.class, Vec3.class);

    MusketAccess() throws ReflectiveOperationException {
        if (!MusketShot.NativeImpact.class.isAssignableFrom(type("BulletEntity"))) {
            throw new IllegalStateException("Musket Mod projectile hooks unavailable");
        }
    }

    private static Class<?> type(String name) throws ClassNotFoundException {
        return Class.forName("ewewukek.musketmod." + name, false, MusketAccess.class.getClassLoader());
    }

    private Method bind(boolean isStatic, String name, Class<?> result, Class<?>... arguments)
            throws NoSuchMethodException {
        var method = gun.getMethod(name, arguments);
        if (Modifier.isStatic(method.getModifiers()) != isStatic || method.getReturnType() != result) {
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

    boolean loaded(ItemStack stack) {
        // The Forge getters call getOrCreateTag. Keep inventory reads side-effect free.
        if (!stack.hasTag()) return false;
        return (boolean) call(loaded, null, stack);
    }

    int stage(ItemStack stack) {
        if (!stack.hasTag()) return 0;
        return (int) call(stage, null, stack);
    }

    boolean infinite(ItemStack stack) {
        return (boolean) call(infinity, null, stack);
    }

    MusketReload reload(ItemStack stack) {
        var data = stack.getTag();
        if (data != null && ((data.contains("loaded") && (!data.contains("loaded", net.minecraft.nbt.Tag.TAG_BYTE)
                || data.getByte("loaded") < 0 || data.getByte("loaded") > 1))
                || data.contains("loadingStage") && !data.contains("loadingStage", net.minecraft.nbt.Tag.TAG_INT))) {
            throw new IllegalArgumentException("Invalid Musket Mod item data");
        }
        var times = (Pair<?, ?>) call(duration, null, stack);
        return new MusketReload((int) times.getLeft(), (int) times.getRight(), stage(stack), loaded(stack));
    }

    void setLoaded(ItemStack stack, boolean value) {
        call(writeLoaded, null, stack, value);
        call(writeStage, null, stack, 0);
    }

    int pellets(Item item) { return (int) call(count, item); }
    float speed(Item item) { return (float) call(speed, item) / 20F; }
    float spread(Item item) { return (float) call(spread, item); }
    float dropReduction(Item item) { return (float) call(drop, item); }

    void discharge(Guard guard, ItemStack stack, Vec3 direction) {
        var item = stack.getItem();
        var smoke = (Vec3) call(offset, item, guard, InteractionHand.MAIN_HAND);
        // fire owns the native enchantment, projectile and smoke effects. mobUse also mutates the stack.
        call(fire, item, guard, stack, direction, smoke);
    }

    void playSound(Guard guard, ItemStack stack) {
        guard.playSound((SoundEvent) call(sound, stack.getItem(), stack), 3.5F, 1F);
    }
}
