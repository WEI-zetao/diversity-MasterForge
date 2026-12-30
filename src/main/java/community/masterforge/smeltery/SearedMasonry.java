package community.masterforge.smeltery;

import community.masterforge.building.MasonryShapes;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.tags.TagKey;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.material.MapColor;
import net.neoforged.neoforge.registries.DeferredBlock;
import net.neoforged.neoforge.registries.DeferredItem;
import net.neoforged.neoforge.registries.DeferredRegister;

public final class SearedMasonry {
    static final TagKey<Block> FULL_BLOCKS = TagKey.create(Registries.BLOCK,
        Identifier.fromNamespaceAndPath("masterforge", "seared_masonry"));

    public final DeferredItem<BlockItem> stone;
    private final List<DeferredItem<BlockItem>> variants = new ArrayList<>();

    public SearedMasonry(DeferredRegister.Blocks blocks, DeferredRegister.Items items, DeferredBlock<Block> bricks) {
        // TEXTURE_REWORK[masterforge:seared_stone], TEXTURE_REWORK[masterforge:seared_stone_slab], TEXTURE_REWORK[masterforge:seared_stone_stairs]: revise the shared surface.
        stone = add(blocks, items, "seared_stone");
        // TEXTURE_REWORK[masterforge:seared_cobblestone], TEXTURE_REWORK[masterforge:seared_cobblestone_slab], TEXTURE_REWORK[masterforge:seared_cobblestone_stairs]: revise the shared surface.
        add(blocks, items, "seared_cobblestone");
        // TEXTURE_REWORK[masterforge:seared_paver], TEXTURE_REWORK[masterforge:seared_paver_slab], TEXTURE_REWORK[masterforge:seared_paver_stairs]: revise the shared surface.
        add(blocks, items, "seared_paver");
        // TEXTURE_REWORK[masterforge:seared_brick_slab], TEXTURE_REWORK[masterforge:seared_brick_stairs]: revise together with seared_bricks.
        addShapes(blocks, items, "seared_brick", bricks);
        // TEXTURE_REWORK[masterforge:cracked_seared_bricks], TEXTURE_REWORK[masterforge:cracked_seared_brick_slab], TEXTURE_REWORK[masterforge:cracked_seared_brick_stairs]: revise the shared surface.
        add(blocks, items, "cracked_seared_bricks", "cracked_seared_brick");
        // TEXTURE_REWORK[masterforge:smooth_seared_bricks], TEXTURE_REWORK[masterforge:smooth_seared_brick_slab], TEXTURE_REWORK[masterforge:smooth_seared_brick_stairs]: revise the shared surface.
        add(blocks, items, "smooth_seared_bricks", "smooth_seared_brick");
        // TEXTURE_REWORK[masterforge:chiseled_seared_bricks], TEXTURE_REWORK[masterforge:chiseled_seared_brick_slab], TEXTURE_REWORK[masterforge:chiseled_seared_brick_stairs]: revise the shared surface.
        add(blocks, items, "chiseled_seared_bricks", "chiseled_seared_brick");
        // TEXTURE_REWORK[masterforge:seared_road], TEXTURE_REWORK[masterforge:seared_road_slab], TEXTURE_REWORK[masterforge:seared_road_stairs]: revise the shared surface.
        add(blocks, items, "seared_road");
        // TEXTURE_REWORK[masterforge:creeper_seared_bricks], TEXTURE_REWORK[masterforge:creeper_seared_brick_slab], TEXTURE_REWORK[masterforge:creeper_seared_brick_stairs]: revise the shared surface.
        add(blocks, items, "creeper_seared_bricks", "creeper_seared_brick");
        // TEXTURE_REWORK[masterforge:triangular_seared_bricks], TEXTURE_REWORK[masterforge:triangular_seared_brick_slab], TEXTURE_REWORK[masterforge:triangular_seared_brick_stairs]: revise the shared surface.
        add(blocks, items, "triangular_seared_bricks", "triangular_seared_brick");
        // TEXTURE_REWORK[masterforge:small_seared_bricks], TEXTURE_REWORK[masterforge:small_seared_brick_slab], TEXTURE_REWORK[masterforge:small_seared_brick_stairs]: revise the shared surface.
        add(blocks, items, "small_seared_bricks", "small_seared_brick");
        // TEXTURE_REWORK[masterforge:seared_tiles], TEXTURE_REWORK[masterforge:seared_tile_slab], TEXTURE_REWORK[masterforge:seared_tile_stairs]: revise the shared surface.
        add(blocks, items, "seared_tiles", "seared_tile");
    }

    private DeferredItem<BlockItem> add(DeferredRegister.Blocks blocks, DeferredRegister.Items items, String id) {
        return add(blocks, items, id, id);
    }

    private DeferredItem<BlockItem> add(DeferredRegister.Blocks blocks, DeferredRegister.Items items, String id, String shapeId) {
        var cube = blocks.registerSimpleBlock(id, SearedMasonry::properties);
        var item = items.registerSimpleBlockItem(id, cube);
        variants.add(item);
        addShapes(blocks, items, shapeId, cube);
        return item;
    }

    private void addShapes(DeferredRegister.Blocks blocks, DeferredRegister.Items items, String id,
                           DeferredBlock<Block> parent) {
        variants.addAll(MasonryShapes.register(blocks, items, id, parent, SearedMasonry::properties));
    }

    private static BlockBehaviour.Properties properties(BlockBehaviour.Properties properties) {
        return properties.mapColor(MapColor.COLOR_BLACK).strength(3F, 20F).sound(SoundType.METAL)
            .requiresCorrectToolForDrops();
    }

    public void addCreativeItems(CreativeModeTab.Output output) {
        variants.forEach(item -> output.accept(item.get()));
    }
}
