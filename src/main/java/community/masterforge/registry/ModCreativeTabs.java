package community.masterforge.registry;

import community.masterforge.MasterForge;
import community.masterforge.registry.ModFluids.Metal;
import community.masterforge.station.ToolStationForgeBlock;
import community.masterforge.tool.Material;
import community.masterforge.tool.ModularArmor;
import community.masterforge.tool.ToolStacks;
import community.masterforge.tool.ToolPartItem;
import community.masterforge.tool.ToolType;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.CreativeModeTab;
import net.neoforged.neoforge.registries.DeferredRegister;

public final class ModCreativeTabs {
    private ModCreativeTabs() {}

    static final DeferredRegister<CreativeModeTab> TABS = DeferredRegister.create(Registries.CREATIVE_MODE_TAB, MasterForge.MOD_ID);

    static void register() {
        TABS.register("main", () -> CreativeModeTab.builder()
            .title(Component.translatable("itemGroup.masterforge"))
            .icon(() -> ModItems.SEARED_BRICK.get().getDefaultInstance())
            .displayItems((parameters, output) -> {
                output.accept(ModItems.WORKSHOP_GUIDE.get());
                output.accept(ModItems.CERTUS_UPGRADE.get());
                output.accept(ModItems.FLUIX_UPGRADE.get());
                output.accept(ModItems.POWER_CELL_ITEM.get());
                output.accept(ModItems.PORTABLE_POWER_CELL.get());
                output.accept(ModItems.STENCIL_TABLE_ITEM.get());
                output.accept(ModItems.PART_BUILDER_ITEM.get());
                output.accept(ModItems.PATTERN_CHEST_ITEM.get());
                output.accept(ModItems.PART_CHEST_ITEM.get());
                output.accept(ModItems.TOOL_STATION_ITEM.get());
                output.accept(ModItems.CRAFTING_STATION_ITEM.get());
                for(var metal : Metal.values()) if(metal.canForge()) output.accept(ToolStationForgeBlock.stack(metal));
                output.accept(ModItems.BLANK_PATTERN.get());
                ModParts.PATTERNS.values().forEach(pattern -> output.accept(pattern.get()));
                output.accept(ModItems.GROUT.get());
                output.accept(ModItems.SEARED_BRICK.get());
                output.accept(ModItems.SEARED_BRICKS_ITEM.get());
                ModBlocks.MASONRY.addCreativeItems(output);
                output.accept(ModItems.SEARED_GLASS_ITEM.get());
                output.accept(ModItems.CLEAR_GLASS_ITEM.get());
                ModBlocks.CLEAR_GLASS_COLORS.forEach(item -> output.accept(item.get()));
                output.accept(ModItems.SMELTERY_CONTROLLER_ITEM.get());
                output.accept(ModItems.SEARED_FURNACE_ITEM.get());
                output.accept(ModItems.TINKER_TANK_ITEM.get());
                output.accept(ModItems.FLUID_CHANNEL_ITEM.get());
                ModBlocks.SLIME_CHANNELS.forEach(item -> output.accept(item.get()));
                output.accept(ModItems.CASTING_TABLE_ITEM.get());
                output.accept(ModItems.CASTING_BASIN_ITEM.get());
                output.accept(ModItems.ALUBRASS_INGOT.get());
                output.accept(ModItems.ALUBRASS_BLOCK_ITEM.get());
                output.accept(ModItems.ROSE_GOLD_INGOT.get());
                output.accept(ModItems.ROSE_GOLD_NUGGET.get());
                output.accept(ModItems.ROSE_GOLD_BLOCK_ITEM.get());
                output.accept(ModItems.COBALT_ORE_ITEM.get());
                output.accept(ModItems.RAW_COBALT.get());
                output.accept(ModItems.RAW_COBALT_BLOCK_ITEM.get());
                output.accept(ModItems.COBALT_INGOT.get());
                output.accept(ModItems.MANYULLYN_INGOT.get());
                output.accept(ModItems.ENERGIZED_ELECTRUM_INGOT.get());
                output.accept(ModItems.COBALT_BLOCK_ITEM.get());
                output.accept(ModItems.MANYULLYN_BLOCK_ITEM.get());
                output.accept(ModItems.ENERGIZED_ELECTRUM_BLOCK_ITEM.get());
                output.accept(ModItems.PIGIRON_INGOT.get());
                output.accept(ModItems.PIGIRON_BLOCK_ITEM.get());
                output.accept(ModItems.KNIGHTSLIME_INGOT.get());
                output.accept(ModItems.KNIGHTSLIME_BLOCK_ITEM.get());
                output.accept(ModItems.PURPLE_SLIMEBALL.get());
                output.accept(ModItems.STEEL_SHARD.get());
                output.accept(ModItems.SEARED_LAMP.get());
                output.accept(ModItems.ENDER_SLIMY_MUD.get());
                output.accept(ModItems.ENDER_SLIME_CRYSTAL.get());
                output.accept(ModItems.SKY_EGG.get());
                output.accept(ModItems.ENDER_EGG.get());
                output.accept(ModItems.TERRA_EGG.get());
                output.accept(ModItems.BACON.get());
                output.accept(ModItems.SMELTERY_DRAIN_ITEM.get());
                output.accept(ModItems.SEARED_TANK_ITEM.get());
                output.accept(ModItems.SEARED_GAUGE_ITEM.get());
                output.accept(ModItems.SEARED_WINDOW_ITEM.get());
                output.accept(ModItems.FAUCET_ITEM.get());
                output.accept(ModItems.INGOT_CAST.get());
                output.accept(ModItems.GEM_CAST.get());
                output.accept(ModItems.BLANK_GOLD_CAST.get());
                output.accept(ModItems.BLAZE_HEAD.get());
                output.accept(ModItems.REINFORCEMENT.get());
                output.accept(ModItems.NECROTIC_BONE.get());
                output.accept(ModItems.SILKY_CLOTH.get());
                output.accept(ModItems.SILKY_JEWEL.get());
                output.accept(ModItems.BALL_OF_MOSS.get());
                output.accept(ModItems.MENDING_MOSS.get());
                output.accept(ModItems.GLOWING_INGREDIENT.get());
                output.accept(ModItems.GLOWBALL.get());
                output.accept(ModItems.PUNJI_STICKS.get());
                output.accept(ModItems.STONE_STICK.get());
                output.accept(ModItems.STONE_LADDER_ITEM.get());
                output.accept(ModItems.STONE_TORCH_ITEM.get());
                output.accept(ModItems.DRYING_RACK_ITEM.get());
                output.accept(ModItems.ITEM_RACK_ITEM.get());
                output.accept(ModItems.WOODEN_HOPPER_ITEM.get());
                output.accept(ModItems.WOOD_RAIL_ITEM.get());
                output.accept(ModItems.WOOD_RAIL_TRAPDOOR_ITEM.get());
                ModItems.FRAME_ITEMS.values().forEach(item -> output.accept(item.get()));
                output.accept(ModItems.COBALT_NUGGET.get());
                output.accept(ModItems.MANYULLYN_NUGGET.get());
                output.accept(ModItems.ENERGIZED_ELECTRUM_NUGGET.get());
                output.accept(ModItems.NUGGET_CAST.get());
                output.accept(ModItems.PLATE_CAST.get());
                output.accept(ModItems.GEAR_CAST.get());
                ModItems.METAL_FORMS.forEach(item -> output.accept(item.get()));
                ModItems.DRIED_FOODS.forEach(item -> output.accept(item.get()));
                output.accept(ModItems.BLASTING_CHARGE.get());
                output.accept(ModItems.CREATIVE_MODIFIER.get());
                output.accept(ModItems.EXPANDER_WIDTH.get());
                output.accept(ModItems.EXPANDER_HEIGHT.get());
                output.accept(ModItems.GREEN_SLIME_CRYSTAL.get());
                output.accept(ModItems.BLUE_SLIME_CRYSTAL.get());
                output.accept(ModItems.MAGMA_SLIME_CRYSTAL.get());
                output.accept(ModItems.GREEN_SLIMY_MUD.get());
                output.accept(ModItems.BLUE_SLIMY_MUD.get());
                output.accept(ModItems.MAGMA_SLIMY_MUD.get());
                output.accept(ModItems.BLUE_SLIMEBALL.get());
                output.accept(ModItems.MAGMA_SLIMEBALL.get());
                output.accept(ModItems.CONGEALED_BLUE_SLIME.get());
                output.accept(ModItems.SLIMY_SOIL_ITEM.get());
                output.accept(ModItems.MAGMA_SLIMY_SOIL_ITEM.get());
                output.accept(ModItems.SLIMY_DIRT_ITEM.get());
                output.accept(ModItems.MAGMA_SLIMY_DIRT_ITEM.get());
                output.accept(ModItems.CONGEALED_PURPLE_SLIME.get());
                output.accept(ModItems.CONGEALED_MAGMA_SLIME.get());
                output.accept(ModItems.CONGEALED_GREEN_SLIME.get());
                ModBlocks.FULL_SLIME_BLOCKS.forEach(item -> output.accept(item.get()));
                ModItems.SLIME_GADGETS.forEach(item -> output.accept(item.get()));
                output.accept(ModItems.PIGGYBACK_PACK.get());
                output.accept(ModItems.BLUE_SLIME_SAPLING_ITEM.get());
                output.accept(ModItems.PURPLE_SLIME_SAPLING_ITEM.get());
                output.accept(ModItems.MAGMA_SLIME_SAPLING_ITEM.get());
                output.accept(ModItems.BLUE_SLIME_BUCKET.get());
                output.accept(ModItems.PURPLE_SLIME_BUCKET.get());
                ModFluids.buckets().forEach(output::accept);
                output.accept(ModItems.PURPLE_SLIME_FOLIAGE_ITEM.get());
                output.accept(ModItems.BLUE_SLIME_FOLIAGE_ITEM.get());
                output.accept(ModItems.ORANGE_SLIME_FOLIAGE_ITEM.get());
                output.accept(ModItems.BLUE_SLIME_GRASS_ITEM.get());
                output.accept(ModItems.BLUE_SLIME_FERN_ITEM.get());
                output.accept(ModItems.PURPLE_SLIME_GRASS_ITEM.get());
                output.accept(ModItems.PURPLE_SLIME_FERN_ITEM.get());
                output.accept(ModItems.ORANGE_SLIME_GRASS_ITEM.get());
                output.accept(ModItems.ORANGE_SLIME_FERN_ITEM.get());
                output.accept(ModItems.BLUE_SLIME_VINE_ITEM.get());
                output.accept(ModItems.PURPLE_SLIME_VINE_ITEM.get());
                output.accept(ModItems.LAVAWOOD_ITEM.get());
                output.accept(ModItems.FIREWOOD_ITEM.get());
                ModBlocks.FIREWOOD_SHAPES.forEach(item -> output.accept(item.get()));
                ModBlocks.LAVAWOOD_SHAPES.forEach(item -> output.accept(item.get()));
                output.accept(ModItems.GRAVEYARD_SOIL_ITEM.get());
                output.accept(ModItems.CONSECRATED_SOIL_ITEM.get());
                ModParts.CASTS.values().forEach(cast -> output.accept(cast.get()));
                ModParts.CLAY_CASTS.values().forEach(cast -> output.accept(cast.get()));
                var materials = Material.available(parameters.holders());
                for (Material material : materials) {
                    for (var kind : ToolPartItem.Kind.values()) {
                        if (kind.supports(material)) output.accept(ModParts.part(material, kind));
                    }
                    for (int slot = 0; slot < ModularArmor.CORES.size(); slot++) {
                        var armor = ModularArmor.example(slot, material, materials);
                        if (!armor.isEmpty()) output.accept(armor);
                    }
                    for(ToolType type : ToolType.values()) {
                        if (!type.head().supports(material) || type.parts().stream()
                                .anyMatch(kind -> materials.stream().noneMatch(kind::supports))) continue;
                        var handle = type.handle().defaultMaterial(material);
                        output.accept(ToolStacks.createTool(type.composition(material, handle, material), type));
                    }
                }
            }).build());
    }
}
