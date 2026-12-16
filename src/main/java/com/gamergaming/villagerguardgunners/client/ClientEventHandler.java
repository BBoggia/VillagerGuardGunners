package com.gamergaming.villagerguardgunners.client;

import com.gamergaming.villagerguardgunners.guns.GunProviders;
import com.gamergaming.villagerguardgunners.guns.OptionalGunMods;
import com.gamergaming.villagerguardgunners.init.ModMenus;
import net.minecraft.client.renderer.item.ItemProperties;
import net.minecraft.client.renderer.item.ItemPropertyFunction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import tallestegg.guardvillagers.common.entities.Guard;

import net.minecraft.client.gui.screens.MenuScreens;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.Mod;
import net.neoforged.fml.event.lifecycle.FMLClientSetupEvent;

import com.gamergaming.villagerguardgunners.VillagerGuardGunners;

@net.neoforged.fml.common.EventBusSubscriber(modid = VillagerGuardGunners.MODID, bus = net.neoforged.fml.common.EventBusSubscriber.Bus.MOD, value = Dist.CLIENT)
public final class ClientEventHandler {

    @SubscribeEvent
    public static void onClientSetup(final net.neoforged.neoforge.client.event.RegisterMenuScreensEvent event) {

                    event.register(
                            ModMenus.GUARD_GUNNER_CONTAINER.get(),
                            GuardGunnerInventoryScreen::new);
                    event.register(ModMenus.ARMORY.get(), ArmoryScreen::new);
                    event.register(ModMenus.QUARTERMASTER.get(), QuartermasterScreen::new);
                    event.register(ModMenus.QUARTERMASTER_MANAGEMENT.get(), QuartermasterManagementScreen::new);

    }

    // Musket Mod installs its item predicates during client setup. Keep its predicate for
    // players, other mobs, inventory previews and offhand items.
    @SubscribeEvent
    public static void onLoadComplete(net.neoforged.fml.event.lifecycle.FMLLoadCompleteEvent event) {
        event.enqueueWork(() -> GunProviders.byId(OptionalGunMods.MUSKET_MOD).ifPresent(provider -> {
            var aiming = ResourceLocation.fromNamespaceAndPath(OptionalGunMods.MUSKET_MOD, "aiming");
            for (var id : BuiltInRegistries.ITEM.keySet()) {
                if (!OptionalGunMods.MUSKET_MOD.equals(id.getNamespace()) || !provider.knowsGunId(id)) continue;
                var item = BuiltInRegistries.ITEM.get(id);
                var original = ItemProperties.getProperty(item.getDefaultInstance(), aiming);
                if (original == null) continue;
                ItemPropertyFunction pose = (stack, level, entity, seed) ->
                        entity instanceof Guard guard && guard.getMainHandItem() == stack
                                ? 1.0F : original.call(stack, level, entity, seed);
                ItemProperties.register(item, aiming, pose);
            }
        }));
    }

    private ClientEventHandler() {}
}
