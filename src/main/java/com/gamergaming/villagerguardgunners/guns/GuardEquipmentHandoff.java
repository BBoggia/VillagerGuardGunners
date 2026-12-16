package com.gamergaming.villagerguardgunners.guns;

import com.gamergaming.villagerguardgunners.guns.GuardActionPolicy.Decision;
import com.gamergaming.villagerguardgunners.guns.GuardActionPolicy.Owner;

/** Captures one join decision, including a missed roll. Only the live spawn callback can spend it. */
public final class GuardEquipmentHandoff {
    private final Decision decision;
    private Runnable assignment;

    public GuardEquipmentHandoff(Decision decision, Runnable assignment) {
        this.decision = decision;
        this.assignment = decision.owner() == Owner.EXTERNAL ? assignment : null;
    }

    public Decision decision() {
        return decision;
    }

    public void finish(boolean handUnchanged) {
        Runnable pending = assignment;
        assignment = null;
        if (handUnchanged && pending != null) pending.run();
    }
}
