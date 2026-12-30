package community.masterforge.world;

import com.mojang.serialization.MapCodec;
import community.masterforge.CommunityConfig;
import community.masterforge.MasterForge;
import community.masterforge.registry.ModFeatures;
import java.util.HashSet;
import java.util.Optional;
import java.util.Set;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.ServerLevelAccessor;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.levelgen.FlatLevelSource;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.level.levelgen.structure.Structure;
import net.minecraft.world.level.levelgen.structure.StructureType;
import net.minecraft.world.level.levelgen.structure.TemplateStructurePiece;
import net.minecraft.world.level.levelgen.structure.pieces.StructurePieceSerializationContext;
import net.minecraft.world.level.levelgen.structure.templatesystem.BlockIgnoreProcessor;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructurePlaceSettings;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplateManager;

public final class ClayIslandStructure extends Structure {
    public static final MapCodec<ClayIslandStructure> CODEC = simpleCodec(ClayIslandStructure::new);
    public static final ResourceKey<Structure> KEY = ResourceKey.create(Registries.STRUCTURE,
        Identifier.fromNamespaceAndPath(MasterForge.MOD_ID, "clay_island"));
    private static final String[] TEMPLATES = {"0x1x0", "2x2x4", "4x1x6", "8x1x11", "11x1x11"};

    private ClayIslandStructure(StructureSettings settings) { super(settings); }

    @Override public StructureType<?> type() { return ModFeatures.CLAY_ISLAND.get(); }

    @Override public Optional<GenerationStub> findGenerationPoint(GenerationContext context) {
        var generator = context.chunkGenerator();
        if(!CommunityConfig.SLIME_ISLANDS.get()
            || generator instanceof FlatLevelSource && !CommunityConfig.SLIME_ISLANDS_IN_FLAT_WORLDS.get()
            || !context.couldValidBiomeExistOnTopOfChunkCenter()) return Optional.empty();

        int x = context.chunkPos().getMiddleBlockX(), z = context.chunkPos().getMiddleBlockZ();
        int surface = generator.getFirstOccupiedHeight(x, z, Heightmap.Types.WORLD_SURFACE_WG,
            context.heightAccessor(), context.randomState());
        var random = context.random();
        int y = surface + 60 + random.nextInt(50);
        if(y + 20 > context.heightAccessor().getMaxY()) return Optional.empty();
        var center = new BlockPos(x, y, z);
        return Optional.of(new GenerationStub(center, builder -> {
            var id = Identifier.fromNamespaceAndPath(MasterForge.MOD_ID,
                "clay_island/" + TEMPLATES[random.nextInt(TEMPLATES.length)]);
            var manager = context.structureTemplateManager();
            var size = manager.getOrCreate(id).getSize();
            var rotation = Rotation.getRandom(random);
            var offset = new BlockPos(size.getX() / 2, 0, size.getZ() / 2).rotate(rotation);
            builder.addPiece(new Piece(manager, id, center.subtract(offset), rotation));
        }));
    }

    public static final class Piece extends TemplateStructurePiece {
        private final Set<BlockPos> trees = new HashSet<>();
        private final String species;

        private Piece(StructureTemplateManager manager, Identifier id, BlockPos pos, Rotation rotation) {
            super(ModFeatures.CLAY_ISLAND_PIECE.get(), 0, manager, id, id.toString(), settings(rotation), pos);
            species = planTrees();
        }

        public Piece(StructurePieceSerializationContext context, CompoundTag tag) {
            super(ModFeatures.CLAY_ISLAND_PIECE.get(), tag, context.structureTemplateManager(),
                id -> settings(tag.read("rotation", Rotation.CODEC).orElse(Rotation.NONE)));
            species = planTrees();
        }

        private static StructurePlaceSettings settings(Rotation rotation) {
            return new StructurePlaceSettings().setRotation(rotation).addProcessor(BlockIgnoreProcessor.STRUCTURE_AND_AIR);
        }

        @Override protected void addAdditionalSaveData(StructurePieceSerializationContext context, CompoundTag tag) {
            super.addAdditionalSaveData(context, tag);
            tag.store("rotation", Rotation.CODEC, getRotation());
        }

        // Choose the same three candidate sites across chunk boundaries and after a reload.
        private String planTrees() {
            var random = RandomSource.create(templatePosition.asLong());
            for(var marker : template.filterBlocks(templatePosition, placeSettings, Blocks.STRUCTURE_BLOCK)) {
                if(marker.nbt() != null && "tconstruct:slime_tree".equals(marker.nbt().getStringOr("metadata", ""))
                    && random.nextBoolean()) trees.add(marker.pos());
                if(trees.size() == 3) break;
            }
            return switch(random.nextInt(11)) {
                case 0, 1, 2, 3 -> "oak";
                case 4, 5, 6 -> "birch";
                case 7, 8 -> "spruce";
                case 9 -> "acacia";
                default -> "jungle_tree_no_vine";
            };
        }

        @Override protected void handleDataMarker(String marker, BlockPos pos, ServerLevelAccessor level,
                                                  RandomSource random, BoundingBox chunk) {
            if(!level.getBlockState(pos).isAir()) return;
            if(trees.contains(pos) && level instanceof WorldGenLevel world) {
                var key = ResourceKey.create(Registries.FEATURE, Identifier.withDefaultNamespace(species));
                level.registryAccess().lookupOrThrow(Registries.FEATURE).getOrThrow(key).value()
                    .place(world, level.getLevel().getChunkSource().getGenerator(), random, pos);
            } else if(marker.equals("tconstruct:slime_tall_grass") && random.nextBoolean()) {
                var plant = (random.nextInt(8) == 0 ? Blocks.FERN : Blocks.SHORT_GRASS).defaultBlockState();
                if(plant.canSurvive(level, pos)) level.setBlock(pos, plant, 2);
            }
        }
    }
}
