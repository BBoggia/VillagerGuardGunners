package com.gamergaming.villagerguardgunners.compat.pillagersgun;

import com.gamergaming.villagerguardgunners.guns.InstalledTargetMixinPlugin;

/** The two ports share the event class. Only the guard-aware port has this second class. */
public final class PillagersGunMixinPlugin extends InstalledTargetMixinPlugin {
    @Override
    public boolean shouldApplyMixin(String target, String mixin) {
        if (mixin.endsWith("GuardCrossbowGoalMixin")) {
            return super.shouldApplyMixin(target, mixin)
                    && super.shouldApplyMixin("com.scarasol.pillagers_gun.item.GunItem", mixin);
        }
        return super.shouldApplyMixin(target, mixin)
                && super.shouldApplyMixin("com.scarasol.pillagers_gun.compat.guardvillagers.GuardVillagersCompat", mixin);
    }
}
