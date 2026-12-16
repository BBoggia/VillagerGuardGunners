package com.gamergaming.villagerguardgunners.mixin;

import com.gamergaming.villagerguardgunners.mixin.accessor.VillagePoolElementAccessor;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.NbtOps;
import net.minecraft.resources.RegistryOps;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.StructureManager;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.chunk.ChunkGenerator;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.level.levelgen.structure.PoolElementStructurePiece;
import net.minecraft.world.level.levelgen.structure.pools.LegacySinglePoolElement;
import net.minecraft.world.level.levelgen.structure.pools.SinglePoolElement;
import net.minecraft.world.level.levelgen.structure.pools.StructurePoolElement;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;
import tallestegg.guardvillagers.configuration.GuardConfig;

@Mixin(PoolElementStructurePiece.class)
public abstract class GuardSpawnPieceMixin {
    @Unique private StructurePoolElement villagerGuardGunners$placementElement;

    // Guard Villagers can store its one-time spawn flag on a shared pool entry.
    // Give each eligible piece its own entry, reused across that piece's chunk passes.
    @Redirect(method = "place", at = @At(value = "FIELD", target =
            "Lnet/minecraft/world/level/levelgen/structure/PoolElementStructurePiece;element:Lnet/minecraft/world/level/levelgen/structure/pools/StructurePoolElement;"))
    private StructurePoolElement villagerGuardGunners$guardSpawnElement(PoolElementStructurePiece piece,
            WorldGenLevel level, StructureManager manager, ChunkGenerator generator, RandomSource random,
            BoundingBox bounds, BlockPos pivot, boolean keepJigsaws) {
        StructurePoolElement original = piece.getElement();
        if (original.getClass() != SinglePoolElement.class && original.getClass() != LegacySinglePoolElement.class) {
            return original;
        }
        var id = ((VillagePoolElementAccessor) original).villagerGuardGunners$template().left();
        if (id.isEmpty() || !GuardConfig.COMMON.structuresThatSpawnGuards.get().contains(id.get().toString())) {
            return original;
        }
        synchronized (this) {
            if (villagerGuardGunners$placementElement == null) {
                villagerGuardGunners$placementElement = villagerGuardGunners$copyForPlacement(original, level);
            }
            return villagerGuardGunners$placementElement;
        }
    }

    @Unique
    private static StructurePoolElement villagerGuardGunners$copyForPlacement(StructurePoolElement original, WorldGenLevel level) {
        // Use the same codec as a saved piece to retain projection and processor settings.
        var ops = RegistryOps.create(NbtOps.INSTANCE, level.registryAccess());
        return StructurePoolElement.CODEC.encodeStart(ops, original)
                .flatMap(tag -> StructurePoolElement.CODEC.parse(ops, tag))
                .result().orElse(original);
    }
}
