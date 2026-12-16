package com.gamergaming.villagerguardgunners.qa;

import com.gamergaming.villagerguardgunners.entity.GuardGunnerContainer;
import com.gamergaming.villagerguardgunners.orders.GuardOrders;
import java.nio.file.Files;
import java.nio.file.Path;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Screenshot;
import net.minecraft.client.gui.screens.TitleScreen;
import net.minecraft.client.gui.screens.ConnectScreen;
import net.minecraft.client.multiplayer.ServerData;
import net.minecraft.client.multiplayer.resolver.ServerAddress;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import tallestegg.guardvillagers.entities.Guard;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.sound.PlaySoundEvent;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

/** Drives normal interactions on the two installed clients in the isolated village gun suite. */
@Mod.EventBusSubscriber(modid = "vgg_core_qa", value = Dist.CLIENT)
public final class VillageGunClient {
    private static final String ROLE = System.getProperty("vgg.village.role");
    private static int ticks, start;
    private static String last = "";
    private static boolean done, connecting;

    private static String key(ItemStack stack) {
        return BuiltInRegistries.ITEM.getKey(stack.getItem()).toString();
    }

    @SubscribeEvent
    public static void sound(PlaySoundEvent event) {
        if (ROLE == null || event.getSound() == null) return;
        var id = event.getSound().getLocation();
        if (id.getNamespace().equals("pillagers_gun") || id.getNamespace().equals("musketmod")) {
            System.out.println("VGG_AUDIO " + ticks + " " + id);
        }
    }

    @SubscribeEvent
    public static void tick(TickEvent.ClientTickEvent event) {
        if (event.phase != TickEvent.Phase.END) return;
        if (ROLE == null || done) return;
        Minecraft mc = Minecraft.getInstance();
        ticks++;
        Path folder = Path.of(System.getProperty("vgg.village.results"));
        try {
            Path input = folder.resolve(ROLE + ".txt");
            String address = System.getProperty("vgg.village.address");
            if (!connecting && address != null && mc.screen instanceof TitleScreen && mc.player == null) {
                connecting = true;
                ConnectScreen.startConnecting(new TitleScreen(), mc, ServerAddress.parseString(address),
                        new ServerData("Local test", address, false), false);
                return;
            }
            if (!Files.exists(input)) return;
            String action = Files.readString(input).trim();
            if (action.equals("quit exit")) {
                done = true;
                mc.stop();
                return;
            }
            if (!last.equals(action)) {
                start = ticks;
                last = action;
                System.out.println("VGG_ACTION " + action);
            }
            String[] parts = action.split(" ");
            String id = ROLE + "-" + parts[0];
            Path result = folder.resolve(id + ".done");
            if (!Files.exists(result) && ticks - start == 70) {
                System.out.println("VGG_WAIT " + mc.screen + " " + (mc.player == null ? "no player" :
                        mc.player.containerMenu.slots.stream().limit(10).map(s -> s.getItem().toString()).toList()));
                try (var image = Screenshot.takeScreenshot(mc.getMainRenderTarget())) {
                    image.writeToFile(folder.resolve(id + "-waiting.png"));
                }
            }
            if (Files.exists(result) || mc.player == null || mc.level == null || mc.gameMode == null) return;
            var player = mc.player;
            int elapsed = ticks - start;
            if (parts[1].equals("ready")) {
                if (mc.screen != null || elapsed < 20) return;
            } else if (parts[1].equals("use")) {
                if (!key(player.getMainHandItem()).equals(parts[2])) return;
                mc.gameMode.useItem(player, InteractionHand.MAIN_HAND);
            } else if (parts[1].equals("release")) {
                mc.gameMode.releaseUsingItem(player);
            } else if (parts[1].equals("close")) {
                player.closeContainer();
            } else {
                var guard = mc.level.getEntitiesOfClass(Guard.class, player.getBoundingBox().inflate(12)).stream()
                        .filter(g -> key(g.getMainHandItem()).equals(parts[2])).findFirst().orElse(null);
                if (guard == null) return;
                var d = guard.position().add(0, .9, 0).subtract(player.getEyePosition());
                player.setYRot((float) (Math.toDegrees(Math.atan2(d.z, d.x)) - 90));
                player.setXRot((float) -Math.toDegrees(Math.atan2(d.y, Math.sqrt(d.x*d.x + d.z*d.z))));
                if (elapsed < 12) return;
                if (parts[1].equals("open")) {
                    mc.gameMode.interact(player, guard, InteractionHand.MAIN_HAND);
                } else if (parts[1].equals("order") || parts[1].equals("check")) {
                    if (!(player.containerMenu instanceof GuardGunnerContainer menu) || mc.screen == null) return;
                    var slots = player.containerMenu;
                    if (!key(slots.getSlot(5).getItem()).equals(parts[2])) return;
                    ItemStack reserve = slots.getSlot(GuardGunnerContainer.GUARD_SLOT_COUNT).getItem();
                    if (!key(reserve).equals(parts[3]) || reserve.getCount() != 3) return;
                    var field = GuardOrders.OrderField.ENGAGEMENT;
                    if (parts[1].equals("order")) {
                        if (!menu.getOrders().equals(GuardOrders.DEFAULT)) return;
                        mc.gameMode.handleInventoryButtonClick(slots.containerId, field.buttonId());
                    } else if (!menu.getOrders().equals(GuardOrders.DEFAULT.cycle(field))) return;
                } else if (!parts[1].equals("view")) throw new IllegalArgumentException(action);
            }
            try (var image = Screenshot.takeScreenshot(mc.getMainRenderTarget())) {
                image.writeToFile(folder.resolve(id + ".png"));
            }
            Files.writeString(result, action + " " + ticks);
        } catch (Exception error) {
            done = true;
            throw new IllegalStateException("Village gun client " + ROLE + " failed at " + last, error);
        }
    }
}
