package com.gamergaming.villagerguardgunners.guns;

import me.fzzyhmstrs.fzzy_config.util.EnumTranslatable;

public enum GuardControlMode implements EnumTranslatable {
    AUTOMATIC,
    VILLAGER_GUARD_GUNNERS,
    EXTERNAL_MOD;

    @Override
    public String prefix() {
        return "config.villagerguardgunners.guard_control_mode";
    }
}
