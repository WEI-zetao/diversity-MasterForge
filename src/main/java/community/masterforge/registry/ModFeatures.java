package community.masterforge.registry;

import com.mojang.serialization.MapCodec;
import community.masterforge.MasterForge;
import community.masterforge.world.ClayIslandStructure;
import java.util.function.Supplier;
import net.minecraft.world.level.levelgen.structure.StructureType;
import net.minecraft.world.level.levelgen.structure.pieces.StructurePieceType;
import community.masterforge.world.SlimeIslandFeature;
import community.masterforge.world.SlimeTreeFeature;
import net.minecraft.core.registries.Registries;
import net.minecraft.world.level.levelgen.feature.Feature;
import net.neoforged.neoforge.registries.DeferredRegister;

public final class ModFeatures {
    private ModFeatures() {}

    static final DeferredRegister<StructureType<?>> STRUCTURES =
        DeferredRegister.create(Registries.STRUCTURE_TYPE, MasterForge.MOD_ID);
    static final DeferredRegister<StructurePieceType> PIECES =
        DeferredRegister.create(Registries.STRUCTURE_PIECE, MasterForge.MOD_ID);
    public static final Supplier<StructureType<ClayIslandStructure>> CLAY_ISLAND =
        STRUCTURES.register("clay_island", () -> () -> ClayIslandStructure.CODEC);
    public static final Supplier<StructurePieceType> CLAY_ISLAND_PIECE =
        PIECES.register("clay_island", () -> ClayIslandStructure.Piece::new);

    static final DeferredRegister<MapCodec<? extends Feature>> FEATURES =
        DeferredRegister.create(Registries.FEATURE_TYPE, MasterForge.MOD_ID);
    static {
        FEATURES.register("slime_tree", () -> SlimeTreeFeature.CODEC);
        FEATURES.register("slime_island", () -> SlimeIslandFeature.CODEC);
    }
}
