package com.gamergaming.villagerguardgunners.guns;

/** A claim is specific to one action. An external spawn roll never grants control of other items. */
public final class GuardActionPolicy {
    private GuardActionPolicy() {}

    /** A guard TaCZ session must be owned by VGG even for externally issued items. */
    static Decision sharedItem(Build build, GuardControlMode mode, Action action,
            boolean installed, boolean exclusive, boolean tacz) {
        if (build == Build.FORGE_GUARDS && installed && exclusive && tacz
                && mode == GuardControlMode.EXTERNAL_MOD && action != Action.INITIAL_EQUIPMENT) {
            return Decision.TACZ_SESSION_REQUIRED;
        }
        return decide(build, mode, action, installed, exclusive, true);
    }

    public enum Build { ABSENT, FORGE_GUARDS, NEO_GUARDS, PILLAGERS_ONLY, UNKNOWN }
    public enum Action { INITIAL_EQUIPMENT, COMBAT, SUPPLIES }
    public enum Owner { VGG, EXTERNAL, NONE }

    public enum Decision {
        MANAGED(Owner.VGG),
        NO_GUARD_HOOK(Owner.VGG),
        EXCLUSIVE_CONTROL(Owner.VGG),
        TACZ_SESSION_REQUIRED(Owner.VGG),
        EXTERNAL_ROLL(Owner.EXTERNAL),
        EXTERNAL_MODE(Owner.EXTERNAL),
        EXTERNAL_COMBAT_DISABLED(Owner.EXTERNAL),
        EXTERNAL_GOAL(Owner.EXTERNAL),
        TAKEOVER_UNAVAILABLE(Owner.EXTERNAL),
        UNVERIFIED_BUILD(Owner.NONE),
        HAND_CHANGED(Owner.NONE),
        UNSUPPORTED_ITEM(Owner.NONE),
        UNRECOGNIZED(Owner.NONE);

        private final Owner owner;

        Decision(Owner owner) {
            this.owner = owner;
        }

        public Owner owner() {
            return owner;
        }

        public boolean managed() {
            return owner == Owner.VGG;
        }
    }

    /** Only a verified, gated Pillager's Gun goal can resume its own item.
     * Leave spawn rolls, unrelated providers and Forge TaCZ sessions alone. */
    static Decision applyCombatSetting(Decision decision, boolean nativeItem, boolean enabled) {
        return !enabled && nativeItem && decision == Decision.EXCLUSIVE_CONTROL
                ? Decision.EXTERNAL_COMBAT_DISABLED : decision;
    }

    /**
     * The external claim includes a missed or zero-percent roll. Exclusive control
     * requires proof that the external action was suppressed for this guard.
     */
    public static Decision decide(Build build, GuardControlMode mode, Action action,
            boolean overlaps, boolean exclusive, boolean handUnchanged) {
        if (action == Action.INITIAL_EQUIPMENT && !handUnchanged) return Decision.HAND_CHANGED;
        if (build == Build.ABSENT || build == Build.PILLAGERS_ONLY) return Decision.NO_GUARD_HOOK;
        if (!overlaps) return Decision.MANAGED;
        if (build == Build.UNKNOWN) return Decision.UNVERIFIED_BUILD;
        if (mode == GuardControlMode.EXTERNAL_MOD) return Decision.EXTERNAL_MODE;
        if (action == Action.INITIAL_EQUIPMENT && mode == GuardControlMode.AUTOMATIC) {
            return Decision.EXTERNAL_ROLL;
        }
        if (exclusive) return Decision.EXCLUSIVE_CONTROL;
        return mode == GuardControlMode.VILLAGER_GUARD_GUNNERS
                ? Decision.TAKEOVER_UNAVAILABLE : Decision.EXTERNAL_GOAL;
    }
}
