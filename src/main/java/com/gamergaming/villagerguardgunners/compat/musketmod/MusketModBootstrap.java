package com.gamergaming.villagerguardgunners.compat.musketmod;

import com.gamergaming.villagerguardgunners.guns.GunProviders;
import com.gamergaming.villagerguardgunners.guns.OptionalGunMods;
import com.mojang.logging.LogUtils;
import net.minecraftforge.fml.ModList;

public final class MusketModBootstrap {
    private MusketModBootstrap() {}

    public static void register() {
        String version = ModList.get().getModContainerById(OptionalGunMods.MUSKET_MOD)
                .map(mod -> mod.getModInfo().getVersion().toString()).orElse("unknown");
        MusketProvider provider;
        try {
            if (!MusketMixinPlugin.SUPPORTED_VERSION.equals(version)) {
                throw new IllegalStateException("unverified version");
            }
            provider = new MusketProvider(new MusketBackend(new MusketAccess()));
        } catch (ReflectiveOperationException | RuntimeException | LinkageError failure) {
            LogUtils.getLogger().warn("Skipping Musket Mod {} guard support ({})", version, failure.toString());
            return;
        }
        net.minecraftforge.common.MinecraftForge.EVENT_BUS.addListener(
                net.minecraftforge.eventbus.api.EventPriority.LOWEST, MusketShot::onJoin);
        GunProviders.register(provider);
    }
}
