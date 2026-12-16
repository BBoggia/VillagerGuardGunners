package com.gamergaming.villagerguardgunners.guns;

import static com.gamergaming.villagerguardgunners.guns.GuardActionPolicy.decide;
import static com.gamergaming.villagerguardgunners.guns.GuardControlMode.*;
import static org.junit.jupiter.api.Assertions.*;

import com.gamergaming.villagerguardgunners.guns.GuardActionPolicy.Action;
import com.gamergaming.villagerguardgunners.guns.GuardActionPolicy.Build;
import com.gamergaming.villagerguardgunners.guns.GuardActionPolicy.Decision;
import org.junit.jupiter.api.Test;

class GuardActionPolicyTest {
    @Test
    void disablingCombatOnlyHandsBackAnExclusiveNativeItem() {
        for (Decision decision : Decision.values()) {
            assertSame(decision, GuardActionPolicy.applyCombatSetting(decision, true, true));
            assertSame(decision, GuardActionPolicy.applyCombatSetting(decision, false, false));
            var actual = GuardActionPolicy.applyCombatSetting(decision, true, false);
            if (decision == Decision.EXCLUSIVE_CONTROL) {
                assertEquals(Decision.EXTERNAL_COMBAT_DISABLED, actual);
                assertEquals(GuardActionPolicy.Owner.EXTERNAL, actual.owner());
            } else {
                assertSame(decision, actual);
            }
        }
    }

    @Test void externalModeKeepsOnlyVerifiedSharedTaCZSessions() {
        for (var action : new Action[]{Action.COMBAT, Action.SUPPLIES}) {
            assertEquals(Decision.TACZ_SESSION_REQUIRED, GuardActionPolicy.sharedItem(
                    Build.FORGE_GUARDS, EXTERNAL_MOD, action, true, true, true));
            assertEquals(Decision.EXTERNAL_MODE, GuardActionPolicy.sharedItem(
                    Build.FORGE_GUARDS, EXTERNAL_MOD, action, true, true, false));
            assertEquals(Decision.EXTERNAL_MODE, GuardActionPolicy.sharedItem(
                    Build.FORGE_GUARDS, EXTERNAL_MOD, action, true, false, true));
            assertEquals(Decision.UNVERIFIED_BUILD, GuardActionPolicy.sharedItem(
                    Build.UNKNOWN, EXTERNAL_MOD, action, true, true, true));
        }
        assertEquals(Decision.EXTERNAL_MODE, GuardActionPolicy.sharedItem(
                Build.FORGE_GUARDS, EXTERNAL_MOD, Action.INITIAL_EQUIPMENT, true, true, true));
    }

    @Test
    void noGuardHooksLeaveExistingProvidersAlone() {
        for (var build : new Build[]{Build.ABSENT, Build.PILLAGERS_ONLY}) {
            for (var mode : GuardControlMode.values()) {
                for (var action : Action.values()) {
                    assertEquals(Decision.NO_GUARD_HOOK, decide(build, mode, action, false, false, true));
                }
            }
        }
    }

    @Test
    void aRollIsOwnedEvenWhenItMissesAndDoesNotDetermineLaterActions() {
        for (var build : new Build[]{Build.FORGE_GUARDS, Build.NEO_GUARDS}) {
            assertEquals(Decision.EXTERNAL_ROLL, decide(build, AUTOMATIC, Action.INITIAL_EQUIPMENT, true, false, true));
            assertEquals(Decision.MANAGED, decide(build, AUTOMATIC, Action.INITIAL_EQUIPMENT, false, false, true));
            assertEquals(Decision.MANAGED, decide(build, AUTOMATIC, Action.COMBAT, false, false, true));
            assertEquals(Decision.MANAGED, decide(build, EXTERNAL_MOD, Action.SUPPLIES, false, false, true));
        }
    }

    @Test
    void preferenceNeverOverridesAnExternalActionWithoutExclusiveControl() {
        for (var action : Action.values()) {
            assertEquals(Decision.TAKEOVER_UNAVAILABLE,
                    decide(Build.FORGE_GUARDS, VILLAGER_GUARD_GUNNERS, action, true, false, true));
            assertEquals(Decision.EXCLUSIVE_CONTROL,
                    decide(Build.FORGE_GUARDS, VILLAGER_GUARD_GUNNERS, action, true, true, true));
            assertEquals(Decision.EXTERNAL_MODE,
                    decide(Build.NEO_GUARDS, EXTERNAL_MOD, action, true, false, true));
            assertEquals(Decision.UNVERIFIED_BUILD,
                    decide(Build.UNKNOWN, AUTOMATIC, action, true, false, true));
            assertTrue(decide(Build.UNKNOWN, AUTOMATIC, action, false, false, true).managed());
        }
    }

    @Test
    void everyModePreservesAnEditedHandEvenOnARepeatCallback() {
        for (var build : Build.values()) {
            for (var mode : GuardControlMode.values()) {
                assertEquals(Decision.HAND_CHANGED,
                        decide(build, mode, Action.INITIAL_EQUIPMENT, true, true, false));
            }
        }
    }
}
