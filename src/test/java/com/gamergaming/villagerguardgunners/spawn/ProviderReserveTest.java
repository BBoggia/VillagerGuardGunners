package com.gamergaming.villagerguardgunners.spawn;

import static org.junit.jupiter.api.Assertions.*;

import com.gamergaming.villagerguardgunners.ammunition.AmmoCompatibility.AmmoKind;
import com.gamergaming.villagerguardgunners.ammunition.AmmoCompatibility.Assessment;
import com.gamergaming.villagerguardgunners.ammunition.AmmoCompatibility.Compatibility;
import org.junit.jupiter.api.Test;

class ProviderReserveTest {
    @Test
    void wholeRefillsRequireFiniteCorrectlyScaledSupplies() {
        var refill = new Assessment(Compatibility.COMPATIBLE, AmmoKind.BOX, 16, false);
        assertTrue(ProviderLoadoutAnalysis.validSupply(refill, true, 2, 8));
        assertFalse(ProviderLoadoutAnalysis.validSupply(refill, true, 1, 8));
        assertFalse(ProviderLoadoutAnalysis.validSupply(refill, false, 16, 1));
        assertFalse(ProviderLoadoutAnalysis.validSupply(new Assessment(Compatibility.COMPATIBLE,
                AmmoKind.BOX, 16, true), true, 2, 8));
        assertFalse(ProviderLoadoutAnalysis.validSupply(Assessment.unknown(AmmoKind.BOX), true, 2, 8));
    }

    @Test
    void looseItemsStillSupplyOneRoundEach() {
        var loose = new Assessment(Compatibility.COMPATIBLE, AmmoKind.LOOSE, 64, false);
        assertTrue(ProviderLoadoutAnalysis.validSupply(loose, false, 64, 1));
        assertFalse(ProviderLoadoutAnalysis.validSupply(loose, true, 8, 8));
        assertFalse(ProviderLoadoutAnalysis.validSupply(loose, false, 8, 8));
    }
}
