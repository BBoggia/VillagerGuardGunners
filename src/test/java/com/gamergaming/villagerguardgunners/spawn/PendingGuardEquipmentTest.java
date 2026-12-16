package com.gamergaming.villagerguardgunners.spawn;

import static org.junit.jupiter.api.Assertions.*;
import com.gamergaming.villagerguardgunners.spawn.PendingGuardEquipment.Stage;
import com.gamergaming.villagerguardgunners.guns.GuardActionPolicy.Build;
import net.minecraft.nbt.CompoundTag;
import org.junit.jupiter.api.Test;

class PendingGuardEquipmentTest {
    @Test void legacyOrUnreadableMetadataProtectsPopulatedHands() {
        CompoundTag data = new CompoundTag();
        CompoundTag hand = new CompoundTag();
        assertEquals(Stage.FRESH, PendingGuardEquipment.readStage(data, hand));
        hand.putString("id", "minecraft:iron_sword");
        assertEquals(Stage.PRESERVE, PendingGuardEquipment.readStage(data, hand));
        data.putString("villagerguardgunners:pending_equipment", "unexpected");
        assertEquals(Stage.PRESERVE, PendingGuardEquipment.readStage(data, new CompoundTag()));
    }

    @Test void resumingRequiresTheOriginalItemAndKnownStage() {
        var hand = new CompoundTag();
        hand.putString("id", "minecraft:crossbow");
        var data = new CompoundTag();
        var state = new CompoundTag();
        state.put("Expected", hand.copy());
        state.putBoolean("Ready", true);
        data.put("villagerguardgunners:pending_equipment", state);
        for (Stage stage : Stage.values()) {
            state.putString("Stage", stage.name());
            assertEquals(stage, PendingGuardEquipment.readStage(data, hand));
            var renamed = hand.copy();
            renamed.putString("Name", "Keepsake");
            assertEquals(Stage.PRESERVE, PendingGuardEquipment.readStage(data, renamed));
        }
        state.putString("Stage", "NEWER_VERSION");
        assertEquals(Stage.PRESERVE, PendingGuardEquipment.readStage(data, hand));
    }

    @Test void aReservedRollCannotBecomeAnotherRollAfterChangingProviders() {
        for (var stage : new Stage[]{Stage.FORGE_MISSED, Stage.FORGE_WON, Stage.NEO_PENDING}) {
            var work = new PendingGuardEquipment();
            work.reserve(stage);
            work.reserve(Stage.LOCAL);
            assertEquals(stage, work.stage());
            assertFalse(work.canResume(Build.ABSENT));
            assertFalse(work.canResume(Build.UNKNOWN));
            assertEquals(stage == Stage.NEO_PENDING, work.canResume(Build.NEO_GUARDS));
            assertEquals(stage != Stage.NEO_PENDING, work.canResume(Build.FORGE_GUARDS));
        }
    }

    @Test void customNameDoesNotOverrideExplicitInventoryOrRestoredData() {
        var supplied = new CompoundTag();
        supplied.putString("CustomName", "New Guard");
        assertTrue(PendingGuardEquipment.freshCommand(supplied));
        for (var key : new String[]{"HandItems","UUID","ForgeData","NeoForgeData","villagerguardgunners:orders"}) {
            var saved = supplied.copy();
            saved.put(key, new CompoundTag());
            assertFalse(PendingGuardEquipment.freshCommand(saved));
        }
    }
}
