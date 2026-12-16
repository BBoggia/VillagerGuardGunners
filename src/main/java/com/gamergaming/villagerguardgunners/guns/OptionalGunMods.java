package com.gamergaming.villagerguardgunners.guns;

import com.gamergaming.villagerguardgunners.compat.pillagersgun.PillagersGunItems;

/** Mod identifiers of the supported gun mods. Each is used when installed; none is required. */
public final class OptionalGunMods {
    public static final String TACZ = "tacz";
    public static final String CGM = "cgm";
    public static final String MUSKET_MOD = "musketmod";
    public static final String PILLAGERS_GUN = "pillagers_gun";
    /** Shared by Vic's Point Blank and Point Blank: Jelly. */
    public static final String POINT_BLANK = "pointblank";

    private static final java.util.Set<String> ALL = java.util.Set.of(TACZ, CGM, POINT_BLANK, PILLAGERS_GUN, MUSKET_MOD);

    /** Only the verified integrations may automatically issue these two mods' native items. */
    public static boolean loadoutAvailable(net.minecraft.resources.ResourceLocation id) {
        String namespace = id.getNamespace();
        if (isAbsent(namespace)) return false;
        if ((!PILLAGERS_GUN.equals(namespace) && !MUSKET_MOD.equals(namespace))
                || net.minecraftforge.fml.ModList.get() == null) return true;
        return (!PILLAGERS_GUN.equals(namespace) || PillagersGunItems.available(id))
                && GunProviders.byId(namespace).filter(provider -> provider.knowsGunId(id)).isPresent();
    }

    private OptionalGunMods() {
    }

    /**
     * True when the namespace belongs to a supported gun mod that is not
     * installed. Shipped data for such a mod is skipped quietly.
     */
    public static boolean isAbsent(String namespace) {
        if (!ALL.contains(namespace)) {
            return false;
        }
        net.minecraftforge.fml.ModList mods = net.minecraftforge.fml.ModList.get();
        // Before mods are loaded, as in unit tests, nothing is known to be absent.
        return mods != null && !mods.isLoaded(namespace);
    }
}
