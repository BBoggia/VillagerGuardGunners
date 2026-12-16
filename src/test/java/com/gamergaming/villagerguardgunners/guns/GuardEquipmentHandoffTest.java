package com.gamergaming.villagerguardgunners.guns;

import static org.junit.jupiter.api.Assertions.*;

import com.gamergaming.villagerguardgunners.guns.GuardActionPolicy.Decision;
import java.util.concurrent.atomic.AtomicInteger;
import org.junit.jupiter.api.Test;

final class GuardEquipmentHandoffTest {
    @Test
    void inspectionNeverSpendsTheRollAndCallbacksCannotRepeatIt() {
        for (Decision owner : new Decision[]{Decision.EXTERNAL_MODE, Decision.EXTERNAL_ROLL}) {
            var count = new AtomicInteger();
            var handoff = new GuardEquipmentHandoff(owner, count::incrementAndGet);
            assertEquals(owner, handoff.decision());
            assertEquals(0, count.get());
            handoff.finish(true);
            handoff.finish(true);
            assertEquals(1, count.get());
            assertEquals(owner, handoff.decision());
        }
    }

    @Test
    void editedHandPermanentlyDiscardsTheExternalAssignment() {
        var handoff = new GuardEquipmentHandoff(Decision.EXTERNAL_ROLL, () -> fail("overwrote a replacement"));
        handoff.finish(false);
        handoff.finish(true);
    }

    @Test
    void missedRollNeverReopensLocalSelection() {
        var handoff = new GuardEquipmentHandoff(Decision.EXTERNAL_ROLL, null);
        handoff.finish(true);
        assertFalse(handoff.decision().managed());
    }

    @Test
    void localAndUnverifiedDecisionsDoNotRunExternalWork() {
        for (Decision owner : new Decision[]{Decision.MANAGED, Decision.EXCLUSIVE_CONTROL, Decision.UNVERIFIED_BUILD}) {
            new GuardEquipmentHandoff(owner, () -> fail("unexpected assignment")).finish(true);
        }
    }

    @Test
    void failedAssignmentIsNotRetried() {
        var handoff = new GuardEquipmentHandoff(Decision.EXTERNAL_ROLL, () -> { throw new IllegalStateException(); });
        assertThrows(IllegalStateException.class, () -> handoff.finish(true));
        assertDoesNotThrow(() -> handoff.finish(true));
    }
}
