package com.gamergaming.villagerguardgunners.compat.musketmod;

import com.gamergaming.villagerguardgunners.ammunition.AmmoCompatibility;
import com.gamergaming.villagerguardgunners.ammunition.GuardAmmoSummary;
import com.gamergaming.villagerguardgunners.guns.FeedKind;
import com.gamergaming.villagerguardgunners.guns.GunDescriptor;
import com.gamergaming.villagerguardgunners.guns.GunProvider;
import com.gamergaming.villagerguardgunners.guns.GunRef;
import com.gamergaming.villagerguardgunners.guns.WeaponDriver;
import com.gamergaming.villagerguardgunners.guns.managed.ManagedDrivers;
import com.gamergaming.villagerguardgunners.guns.managed.ManagedWeaponDriver;
import java.util.Optional;
import javax.annotation.Nullable;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.items.IItemHandler;
import tallestegg.guardvillagers.common.entities.Guard;

/** Registry identities are the same on both loaders. Only verified ordinary items are eligible. */
final class MusketProvider implements GunProvider {
    static final String ID = com.gamergaming.villagerguardgunners.guns.OptionalGunMods.MUSKET_MOD;
    private final MusketBackend backend;

    MusketProvider(MusketBackend backend) {
        this.backend = backend;
    }

    @Override public String id() { return ID; }

    static String category(ResourceLocation id) {
        if (id == null || !ID.equals(id.getNamespace())) return null;
        return switch (id.getPath()) {
            case "musket", "musket_with_bayonet" -> "rifle";
            case "musket_with_scope" -> "sniper";
            case "pistol" -> "pistol";
            case "blunderbuss" -> "shotgun";
            default -> null;
        };
    }

    static final ResourceLocation CARTRIDGE = ResourceLocation.tryBuild(ID, "cartridge");

    static ResourceLocation key(ItemStack stack) {
        return BuiltInRegistries.ITEM.getKey(stack.getItem());
    }

    @Override public boolean isGun(ItemStack stack) {
        return stack != null && !stack.isEmpty() && backend.access.gun.isInstance(stack.getItem())
                && category(key(stack)) != null;
    }

    @Override public boolean isAmmoItem(ItemStack stack) {
        return stack != null && !stack.isEmpty() && backend.access.cartridge.isInstance(stack.getItem())
                && CARTRIDGE.equals(key(stack));
    }

    @Override public Optional<GunRef> ref(ItemStack stack) {
        return isGun(stack) ? Optional.of(new GunRef(ID, key(stack))) : Optional.empty();
    }

    @Override public Optional<GunDescriptor> describe(ItemStack stack) {
        if (!isGun(stack)) return Optional.empty();
        var id = key(stack);
        return Optional.of(new GunDescriptor(new GunRef(ID, id), category(id), CARTRIDGE, backend.stats(stack).isPresent()));
    }

    @Override public Optional<Boolean> isExplosive(Guard guard, ItemStack stack) {
        return isGun(stack) ? Optional.of(false) : Optional.empty();
    }

    @Override public Optional<ResourceLocation> ammoId(ItemStack stack) {
        return isAmmoItem(stack) ? Optional.of(key(stack)) : Optional.empty();
    }

    @Override public AmmoCompatibility.Assessment assessAmmo(ItemStack gun, ItemStack candidate) {
        if (!isAmmoItem(candidate)) return AmmoCompatibility.Assessment.notAmmunition();
        var loose = AmmoCompatibility.AmmoKind.LOOSE;
        if (!isGun(gun)) return AmmoCompatibility.Assessment.incompatible(loose);
        if (backend.stats(gun).isEmpty()) return AmmoCompatibility.Assessment.unknown(loose);
        return new AmmoCompatibility.Assessment(AmmoCompatibility.Compatibility.COMPATIBLE,
                loose, candidate.getCount(), false);
    }

    @Override public GuardAmmoSummary.Snapshot captureAmmo(ItemStack gunStack, @Nullable IItemHandler reserveHandler) {
        var gunId = key(gunStack);
        var stats = backend.stats(gunStack);
        if (stats.isEmpty()) {
            return GuardAmmoSummary.Snapshot.unavailable(GuardAmmoSummary.Status.UNREADABLE_GUN, gunId);
        }
        int loaded = backend.loaded(gunStack);
        int capacity = stats.get().magazineCapacity();
        GuardAmmoSummary.ReserveScan reserve = GuardAmmoSummary.scanPhysicalReserve(gunStack, reserveHandler);
        return GuardAmmoSummary.Snapshot.ready(
                gunId,
                FeedKind.MANUAL,
                loaded,
                capacity,
                false,
                false,
                reserve.units() + (backend.access.reload(gunStack).prepaid() ? 1L : 0L),
                reserve.infinite() || backend.access.infinite(gunStack),
                GuardAmmoSummary.ReserveSource.PHYSICAL,
                reserve.compatibleStacks(),
                reserve.incompatibleAmmoStacks(),
                reserve.unknownAmmoStacks(),
                reserve.complete());
    }

    @Override
    public boolean knowsGunId(ResourceLocation gunId) {
        return category(gunId) != null && BuiltInRegistries.ITEM.getOptional(gunId)
                .filter(backend.access.gun::isInstance).isPresent();
    }

    @Override
    public boolean knowsAmmoId(ResourceLocation ammoId) {
        return CARTRIDGE.equals(ammoId) && BuiltInRegistries.ITEM.getOptional(ammoId)
                .filter(backend.access.cartridge::isInstance).isPresent();
    }

    @Override
    public Optional<ItemStack> createGun(ResourceLocation gunId, @Nullable HolderLookup.Provider registries,
            boolean loaded) {
        if (!knowsGunId(gunId)) {
            return Optional.empty();
        }
        ItemStack gun = new ItemStack(BuiltInRegistries.ITEM.get(gunId));

        var stats = backend.stats(gun);
        if (stats.isEmpty()) return Optional.empty();
        if (loaded) backend.setLoaded(gun, stats.get().magazineCapacity());
        return Optional.of(gun);
    }

    @Override
    public Optional<ItemStack> createAmmo(ResourceLocation ammoId, int count) {
        ItemStack ammo = knowsAmmoId(ammoId) ? new ItemStack(BuiltInRegistries.ITEM.get(ammoId)) : ItemStack.EMPTY;
        if (ammo.isEmpty() || count < 1 || count > ammo.getMaxStackSize()) {
            return Optional.empty();
        }
        ammo.setCount(count);
        return Optional.of(ammo);
    }

    @Override
    public boolean usesGenericHeldPose() {
        return true;
    }

    @Override
    public WeaponDriver createDriver(Guard guard) {
        return new ManagedWeaponDriver(guard, this, backend);
    }

    @Override
    public void interrupt(Guard guard) {
        ManagedDrivers.find(guard, ID).ifPresent(ManagedWeaponDriver::interrupt);
    }

    @Override
    public boolean isAiming(Guard guard) {
        return ManagedDrivers.find(guard, ID).map(ManagedWeaponDriver::isAiming).orElse(false);
    }

    @Override
    public boolean isWeaponBusy(Guard guard) {
        return ManagedDrivers.find(guard, ID).map(ManagedWeaponDriver::isBusy).orElse(false);
    }
}
