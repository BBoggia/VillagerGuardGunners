package com.gamergaming.villagerguardgunners.spawn;

import com.gamergaming.villagerguardgunners.api.GuardNaturalLoadoutAccess;
import com.gamergaming.villagerguardgunners.guns.GuardActionPolicy.Build;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;
import net.minecraft.world.item.ItemStack;
import tallestegg.guardvillagers.common.entities.Guard;

/** Only lives until the spawn callback claims the source. No saved stack is ever issued as an item. */
public final class PendingGuardEquipment {
    private static final String KEY = "villagerguardgunners:pending_equipment";
    public enum Stage { FRESH, LOCAL, FORGE_WON, FORGE_MISSED, NEO_PENDING, PRESERVE }

    private Stage stage = Stage.FRESH;
    private ItemStack original;
    private ItemStack snapshot;

    public static PendingGuardEquipment of(Guard guard) {
        return ((GuardNaturalLoadoutAccess) guard).villagerGuardGunners$pendingEquipment();
    }

    public Stage stage() {
        return stage;
    }

    public void reserve(Stage decision) {
        if (stage == Stage.FRESH) stage = decision;
    }

    public boolean ready() {
        return original != null || stage == Stage.PRESERVE;
    }

    /** Keep the first readiness snapshot through duplicate joins and queued callbacks. */
    public ItemStack capture(ItemStack hand) {
        if (original == null) {
            original = hand;
            snapshot = hand.copy();
        }
        return snapshot;
    }

    private boolean unchanged(ItemStack hand) {
        return original == null || (original == hand && ItemStack.matches(snapshot, hand));
    }

    public boolean matches(ItemStack hand, ItemStack expected, Build build) {
        return original != null && snapshot == expected && unchanged(hand) && canResume(build);
    }

    boolean canResume(Build build) {
        return switch (stage) {
            case PRESERVE -> false;
            case FORGE_WON, FORGE_MISSED -> build == Build.FORGE_GUARDS;
            case NEO_PENDING -> build == Build.NEO_GUARDS;
            case FRESH, LOCAL -> true;
        };
    }

    public void reset() {
        stage = Stage.FRESH;
        original = null;
        snapshot = null;
    }

    private static Tag encode(Guard guard) {
        var hand = guard.getMainHandItem();
        return hand.isEmpty() ? new CompoundTag() : hand.save(guard.registryAccess());
    }

    public void save(Guard guard, CompoundTag entity) {
        var saved = new CompoundTag();
        saved.putString("Stage", (unchanged(guard.getMainHandItem()) ? stage : Stage.PRESERVE).name());
        saved.putBoolean("Ready", original != null);
        saved.put("Expected", encode(guard));
        entity.put(KEY, saved);
    }

    public static void clear(CompoundTag entity) {
        entity.remove(KEY);
    }

    /** Only the command hook has positive evidence of creation. Never infer it from a join. */
    public static boolean freshCommand(CompoundTag supplied) {
        return !supplied.contains("HandItems") && !supplied.contains("UUID")
                && !supplied.contains("ForgeData") && !supplied.contains("NeoForgeData")
                && supplied.getAllKeys().stream().noneMatch(key -> key.startsWith("villagerguardgunners:"));
    }

    static Stage readStage(CompoundTag entity, Tag hand) {
        // Older saves have no evidence that an existing item is still the spawn item.
        if (!entity.contains(KEY)) return hand.equals(new CompoundTag()) ? Stage.FRESH : Stage.PRESERVE;
        var saved = entity.getCompound(KEY);
        if (!saved.contains("Ready", Tag.TAG_BYTE) || !hand.equals(saved.get("Expected"))) {
            return Stage.PRESERVE;
        }
        try {
            return Stage.valueOf(saved.getString("Stage"));
        } catch (IllegalArgumentException unknown) {
            return Stage.PRESERVE;
        }
    }

    /** Called after Guard Villagers restores equipment, before either join listener can run. */
    public void load(Guard guard, CompoundTag entity) {
        reset();
        stage = readStage(entity, encode(guard));
        if (entity.getCompound(KEY).getBoolean("Ready") || !guard.getMainHandItem().isEmpty()) {
            capture(guard.getMainHandItem());
        }
    }
}
