package community.masterforge.registry;

import static community.masterforge.registry.ModRegistries.ITEMS;

import community.masterforge.gadget.FancyFrame;
import community.masterforge.gadget.Glowball;
import community.masterforge.gadget.MomsSpaghetti;
import community.masterforge.gadget.PiggybackCarrier;
import community.masterforge.gadget.SlimeGadgets;
import community.masterforge.parts.MaterialShardItem;
import community.masterforge.power.PowerCell;
import community.masterforge.registry.ModFluids.Metal;
import community.masterforge.smeltery.SearedTankItem;
import community.masterforge.station.ToolStationForgeBlock;
import community.masterforge.tool.Material;
import community.masterforge.tool.MendingMoss;
import community.masterforge.tool.ModularAmmo;
import community.masterforge.tool.ModularArmor;
import community.masterforge.tool.ModularBow;
import community.masterforge.tool.ModularTool;
import community.masterforge.tool.ToolType;
import java.util.EnumMap;
import java.util.List;
import java.util.Optional;
import net.aquiferic.diversitycore.content.item.GuidebookItem;
import net.minecraft.core.Direction;
import net.minecraft.core.Holder;
import net.minecraft.core.component.DataComponents;
import net.minecraft.resources.Identifier;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.food.FoodProperties;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.BucketItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.StandingAndWallBlockItem;
import net.minecraft.world.item.ToolMaterial;
import net.minecraft.world.item.component.BlocksAttacks;
import net.minecraft.world.item.component.Consumable;
import net.minecraft.world.item.component.UseEffects;
import net.minecraft.world.item.consume_effects.ApplyStatusEffectsConsumeEffect;
import net.minecraft.world.item.equipment.ArmorType;
import net.neoforged.neoforge.registries.DeferredItem;

public final class ModItems {
    private ModItems() {}

    public static final DeferredItem<BlockItem> CRAFTING_STATION_ITEM = ITEMS.registerSimpleBlockItem(ModBlocks.CRAFTING_STATION);
    public static final DeferredItem<BlockItem> ARMOR_FORGE_ITEM = ITEMS.registerSimpleBlockItem(ModBlocks.ARMOR_FORGE);
    public static final DeferredItem<BlockItem> TOOL_FORGE_ITEM = ITEMS.registerItem("tool_forge",
        properties -> new ToolStationForgeBlock.Item(ModBlocks.TOOL_FORGE.get(), properties.useBlockDescriptionPrefix()));
    public static final DeferredItem<BlockItem> TOOL_STATION_ITEM = ITEMS.registerSimpleBlockItem(ModBlocks.TOOL_STATION);
    public static final DeferredItem<BlockItem> STENCIL_TABLE_ITEM = ITEMS.registerSimpleBlockItem(ModBlocks.STENCIL_TABLE);
    public static final DeferredItem<BlockItem> PART_BUILDER_ITEM = ITEMS.registerSimpleBlockItem(ModBlocks.PART_BUILDER);
    public static final DeferredItem<MaterialShardItem> WOOD_SHARD = ITEMS.registerItem("wood_shard",
        properties -> new MaterialShardItem(properties, Material.WOOD));
    public static final DeferredItem<Item> BLANK_PATTERN = ITEMS.registerSimpleItem("blank_pattern");
    public static final DeferredItem<BlockItem> PATTERN_CHEST_ITEM = ITEMS.registerSimpleBlockItem(ModBlocks.PATTERN_CHEST);
    public static final DeferredItem<BlockItem> PART_CHEST_ITEM = ITEMS.registerSimpleBlockItem(ModBlocks.PART_CHEST);
    public static final DeferredItem<BlockItem> GROUT = ITEMS.registerSimpleBlockItem(ModBlocks.GROUT_BLOCK);
    public static final DeferredItem<Item> SEARED_BRICK = ITEMS.registerSimpleItem("seared_brick");
    public static final DeferredItem<BlockItem> SEARED_BRICKS_ITEM = ITEMS.registerSimpleBlockItem(ModBlocks.SEARED_BRICKS);
    public static final DeferredItem<BlockItem> SEARED_GLASS_ITEM = ITEMS.registerSimpleBlockItem(ModBlocks.SEARED_GLASS);
    public static final DeferredItem<BlockItem> CLEAR_GLASS_ITEM = ITEMS.registerSimpleBlockItem(ModBlocks.CLEAR_GLASS);

    public static final DeferredItem<BlockItem> SMELTERY_CONTROLLER_ITEM = ITEMS.registerSimpleBlockItem(ModBlocks.SMELTERY_CONTROLLER);
    public static final DeferredItem<BlockItem> CASTING_TABLE_ITEM = ITEMS.registerSimpleBlockItem(ModBlocks.CASTING_TABLE);
    public static final DeferredItem<SearedTankItem> SEARED_GAUGE_ITEM = ITEMS.registerItem("seared_gauge",
        properties -> new SearedTankItem(ModBlocks.SEARED_GAUGE.get(), properties.useBlockDescriptionPrefix()));
    public static final DeferredItem<SearedTankItem> SEARED_WINDOW_ITEM = ITEMS.registerItem("seared_window",
        properties -> new SearedTankItem(ModBlocks.SEARED_WINDOW.get(), properties.useBlockDescriptionPrefix()));
    public static final DeferredItem<BlockItem> CASTING_BASIN_ITEM = ITEMS.registerSimpleBlockItem(ModBlocks.CASTING_BASIN);
    public static final DeferredItem<BlockItem> SMELTERY_DRAIN_ITEM = ITEMS.registerSimpleBlockItem(ModBlocks.SMELTERY_DRAIN);
    public static final DeferredItem<SearedTankItem> SEARED_TANK_ITEM = ITEMS.registerItem("seared_tank",
        properties -> new SearedTankItem(ModBlocks.SEARED_TANK.get(), properties.useBlockDescriptionPrefix()));
    public static final DeferredItem<BlockItem> FAUCET_ITEM = ITEMS.registerSimpleBlockItem(ModBlocks.FAUCET);

    public static final DeferredItem<GuidebookItem> WORKSHOP_GUIDE = ITEMS.registerItem("workshop_guide", GuidebookItem::new);
    public static final Identifier WORKSHOP_BOOK = WORKSHOP_GUIDE.getId();

    public static ItemStack workshopGuide() {
        return WORKSHOP_GUIDE.get().getDefaultInstance();
    }

    public static final DeferredItem<BlockItem> FLUID_CHANNEL_ITEM = ITEMS.registerSimpleBlockItem(ModBlocks.FLUID_CHANNEL);
    public static final DeferredItem<BlockItem> TINKER_TANK_ITEM = ITEMS.registerSimpleBlockItem(ModBlocks.TINKER_TANK);
    public static final DeferredItem<BlockItem> SEARED_FURNACE_ITEM = ITEMS.registerSimpleBlockItem(ModBlocks.SEARED_FURNACE);
    public static final DeferredItem<Item> ROSE_GOLD_INGOT = ITEMS.registerSimpleItem("rose_gold_ingot");
    public static final DeferredItem<Item> ROSE_GOLD_NUGGET = ITEMS.registerSimpleItem("rose_gold_nugget");
    public static final DeferredItem<BlockItem> ROSE_GOLD_BLOCK_ITEM = ITEMS.registerSimpleBlockItem(ModBlocks.ROSE_GOLD_BLOCK);
    public static final DeferredItem<Item> RAW_COBALT = ITEMS.registerSimpleItem("raw_cobalt");
    public static final DeferredItem<BlockItem> RAW_COBALT_BLOCK_ITEM = ITEMS.registerSimpleBlockItem(ModBlocks.RAW_COBALT_BLOCK);
    public static final DeferredItem<Item> ALUBRASS_INGOT = ITEMS.registerSimpleItem("alubrass_ingot");
    public static final DeferredItem<BlockItem> ALUBRASS_BLOCK_ITEM = ITEMS.registerSimpleBlockItem(ModBlocks.ALUBRASS_BLOCK);

    public static final DeferredItem<BlockItem> COBALT_ORE_ITEM = ITEMS.registerSimpleBlockItem(ModBlocks.COBALT_ORE);
    public static final DeferredItem<Item> COBALT_INGOT = ITEMS.registerSimpleItem("cobalt_ingot");
    public static final DeferredItem<Item> MANYULLYN_INGOT = ITEMS.registerSimpleItem("manyullyn_ingot");
    public static final DeferredItem<Item> ENERGIZED_ELECTRUM_INGOT = ITEMS.registerSimpleItem("energized_electrum_ingot");
    public static final DeferredItem<BlockItem> COBALT_BLOCK_ITEM = ITEMS.registerSimpleBlockItem(ModBlocks.COBALT_BLOCK);
    public static final DeferredItem<BlockItem> MANYULLYN_BLOCK_ITEM = ITEMS.registerSimpleBlockItem(ModBlocks.MANYULLYN_BLOCK);
    public static final DeferredItem<BlockItem> ENERGIZED_ELECTRUM_BLOCK_ITEM = ITEMS.registerSimpleBlockItem(ModBlocks.ENERGIZED_ELECTRUM_BLOCK);

    public static final DeferredItem<Item> PIGIRON_INGOT = ITEMS.registerSimpleItem("pigiron_ingot");
    public static final DeferredItem<BlockItem> PIGIRON_BLOCK_ITEM = ITEMS.registerSimpleBlockItem(ModBlocks.PIGIRON_BLOCK);
    public static final DeferredItem<Item> KNIGHTSLIME_INGOT = ITEMS.registerSimpleItem("knightslime_ingot");
    public static final DeferredItem<BlockItem> KNIGHTSLIME_BLOCK_ITEM = ITEMS.registerSimpleBlockItem(ModBlocks.KNIGHTSLIME_BLOCK);
    public static final DeferredItem<BlockItem> SEARED_LAMP = ITEMS.registerSimpleBlockItem(ModBlocks.SEARED_LAMP);
    public static final DeferredItem<Item> STEEL_SHARD = ITEMS.registerSimpleItem("steel_shard");
    public static final DeferredItem<Item> ENDER_SLIME_CRYSTAL = ITEMS.registerSimpleItem("ender_slime_crystal");
    public static final DeferredItem<BlockItem> ENDER_SLIMY_MUD = ITEMS.registerSimpleBlockItem(ModBlocks.ENDER_SLIMY_MUD);
    public static final DeferredItem<Item> SKY_EGG = egg("sky_slime_spawn_egg", ModEntities.BLUE_SLIME);
    public static final DeferredItem<Item> ENDER_EGG = egg("ender_slime_spawn_egg", ModEntities.ENDER_SLIME);
    public static final DeferredItem<Item> TERRA_EGG = egg("terracube_spawn_egg", ModEntities.TERRACUBE);

    private static DeferredItem<Item> egg(String name, java.util.function.Supplier<? extends net.minecraft.world.entity.EntityType<?>> type) {
        return ITEMS.registerItem(name, props -> new net.minecraft.world.item.SpawnEggItem(props.spawnEgg(type.get())));
    }

    public static final DeferredItem<Item> PURPLE_SLIMEBALL = ITEMS.registerSimpleItem("purple_slimeball");
    public static final DeferredItem<Item> BACON = ITEMS.registerSimpleItem("bacon",
        properties -> properties.food(new FoodProperties.Builder().nutrition(3).saturationModifier(.5F).build()));
    public static final DeferredItem<BlockItem> POWER_CELL_ITEM = ITEMS.registerSimpleBlockItem(ModBlocks.POWER_CELL);
    public static final DeferredItem<PowerCell.Portable> PORTABLE_POWER_CELL = ITEMS.registerItem("portable_power_cell",
        PowerCell.Portable::new);
    public static final DeferredItem<Item> CERTUS_UPGRADE = ITEMS.registerSimpleItem("certus_upgrade");
    public static final DeferredItem<Item> FLUIX_UPGRADE = ITEMS.registerSimpleItem("fluix_upgrade");
    public static final DeferredItem<Item> HARD_SPAGHETTI = ITEMS.registerSimpleItem("hard_spaghetti");
    public static final DeferredItem<Item> WET_SPAGHETTI = ITEMS.registerSimpleItem("wet_spaghetti");
    public static final DeferredItem<Item> COLD_SPAGHETTI = ITEMS.registerSimpleItem("cold_spaghetti");
    public static final DeferredItem<MomsSpaghetti> MOMS_SPAGHETTI = ITEMS.registerItem("moms_spaghetti", MomsSpaghetti::new);
    public static final DeferredItem<BlockItem> FIREWOOD_ITEM = ITEMS.registerSimpleBlockItem(ModBlocks.FIREWOOD);
    public static final DeferredItem<BlockItem> LAVAWOOD_ITEM = ITEMS.registerSimpleBlockItem(ModBlocks.LAVAWOOD);
    public static final DeferredItem<Item> GLOWING_INGREDIENT = ITEMS.registerSimpleItem("glowing_ingredient");
    public static final DeferredItem<Glowball.ThrowableItem> GLOWBALL = ITEMS.registerItem("glowball", Glowball.ThrowableItem::new);
    public static final DeferredItem<BlockItem> PUNJI_STICKS = ITEMS.registerSimpleBlockItem(ModBlocks.PUNJI_BLOCK);
    public static final DeferredItem<Item> STONE_STICK = ITEMS.registerSimpleItem("stone_stick");
    public static final DeferredItem<BlockItem> STONE_LADDER_ITEM = ITEMS.registerSimpleBlockItem(ModBlocks.STONE_LADDER);
    public static final DeferredItem<StandingAndWallBlockItem> STONE_TORCH_ITEM = ITEMS.registerItem(
        "stone_torch", props -> new StandingAndWallBlockItem(ModBlocks.STONE_TORCH.get(), ModBlocks.WALL_STONE_TORCH.get(),
            Direction.DOWN, props.useBlockDescriptionPrefix()));
    public static final DeferredItem<BlockItem> DRYING_RACK_ITEM = ITEMS.registerSimpleBlockItem(ModBlocks.DRYING_RACK);
    public static final DeferredItem<BlockItem> ITEM_RACK_ITEM = ITEMS.registerSimpleBlockItem(ModBlocks.ITEM_RACK);
    public static final DeferredItem<BlockItem> WOODEN_HOPPER_ITEM = ITEMS.registerSimpleBlockItem(ModBlocks.WOODEN_HOPPER);
    public static final DeferredItem<BlockItem> WOOD_RAIL_ITEM = ITEMS.registerSimpleBlockItem(ModBlocks.WOOD_RAIL);
    public static final DeferredItem<BlockItem> WOOD_RAIL_TRAPDOOR_ITEM = ITEMS.registerSimpleBlockItem(ModBlocks.WOOD_RAIL_TRAPDOOR);
    static final EnumMap<FancyFrame.Style, DeferredItem<FancyFrame.FrameItem>> FRAME_ITEMS = new EnumMap<>(FancyFrame.Style.class);
    static {
        registerFrame(FancyFrame.Style.JEWEL);
        registerFrame(FancyFrame.Style.COBALT);
        registerFrame(FancyFrame.Style.MANYULLYN);
        registerFrame(FancyFrame.Style.GOLD);
        registerFrame(FancyFrame.Style.CLEAR);
        registerFrame(FancyFrame.Style.ALUBRASS);
    }
    public static final DeferredItem<Item> COBALT_NUGGET = ITEMS.registerSimpleItem("cobalt_nugget");
    public static final DeferredItem<Item> MANYULLYN_NUGGET = ITEMS.registerSimpleItem("manyullyn_nugget");
    public static final DeferredItem<Item> ENERGIZED_ELECTRUM_NUGGET = ITEMS.registerSimpleItem("energized_electrum_nugget");
    public static final DeferredItem<Item> NUGGET_CAST = ITEMS.registerSimpleItem("nugget_cast");
    public static final DeferredItem<Item> PLATE_CAST = ITEMS.registerSimpleItem("plate_cast");
    public static final DeferredItem<Item> GEAR_CAST = ITEMS.registerSimpleItem("gear_cast");
    static final List<DeferredItem<Item>> METAL_FORMS = ModMetalForms.register(ITEMS);

    private static void registerFrame(FancyFrame.Style style) {
        FRAME_ITEMS.put(style, ITEMS.registerItem("fancy_frame_" + style.getSerializedName(), props -> new FancyFrame.FrameItem(props, style)));
    }

    public static FancyFrame.FrameItem frameItem(FancyFrame.Style style) {
        return FRAME_ITEMS.get(style).get();
    }

    static final List<DeferredItem<Item>> DRIED_FOODS = List.of(
        slimeDrop("green", 1, 1F, MobEffects.SPEED, 2),
        slimeDrop("blue", 3, 1F, MobEffects.JUMP_BOOST, 2),
        slimeDrop("purple", 3, 2F, MobEffects.LUCK, 0),
        slimeDrop("magma", 6, 1F, MobEffects.FIRE_RESISTANCE, 0));

    private static DeferredItem<Item> slimeDrop(String color, int nutrition, float saturation,
            Holder<MobEffect> effect, int amplifier) {
        var consumable = Consumable.builder().onConsume(
            new ApplyStatusEffectsConsumeEffect(
                new MobEffectInstance(effect, 1800, amplifier))).build();
        return ITEMS.registerSimpleItem("slimedrop_" + color,
            properties -> properties.food(driedNutrition(nutrition, saturation), consumable));
    }

    private static FoodProperties driedNutrition(int nutrition, float saturation) {
        return new FoodProperties.Builder().nutrition(nutrition).saturationModifier(saturation).build();
    }
    public static final DeferredItem<BlockItem> GRAVEYARD_SOIL_ITEM = ITEMS.registerSimpleBlockItem(ModBlocks.GRAVEYARD_SOIL);
    public static final DeferredItem<BlockItem> CONSECRATED_SOIL_ITEM = ITEMS.registerSimpleBlockItem(ModBlocks.CONSECRATED_SOIL);
    public static final DeferredItem<PiggybackCarrier.PackItem> PIGGYBACK_PACK =
        ITEMS.registerItem("piggyback_pack", PiggybackCarrier.PackItem::new);
    public static final DeferredItem<Item> GREEN_SLIME_CRYSTAL = ITEMS.registerSimpleItem("green_slime_crystal");
    public static final DeferredItem<Item> BLUE_SLIME_CRYSTAL = ITEMS.registerSimpleItem("blue_slime_crystal");
    public static final DeferredItem<Item> MAGMA_SLIME_CRYSTAL = ITEMS.registerSimpleItem("magma_slime_crystal");
    public static final DeferredItem<BlockItem> GREEN_SLIMY_MUD = ITEMS.registerSimpleBlockItem(ModBlocks.GREEN_SLIMY_MUD_BLOCK);
    public static final DeferredItem<BlockItem> BLUE_SLIMY_MUD = ITEMS.registerSimpleBlockItem(ModBlocks.BLUE_SLIMY_MUD_BLOCK);
    public static final DeferredItem<BlockItem> MAGMA_SLIMY_MUD = ITEMS.registerSimpleBlockItem(ModBlocks.MAGMA_SLIMY_MUD_BLOCK);
    public static final DeferredItem<Item> BLUE_SLIMEBALL = ITEMS.registerSimpleItem("blue_slimeball");
    public static final DeferredItem<Item> MAGMA_SLIMEBALL = ITEMS.registerSimpleItem("magma_slimeball");
    public static final DeferredItem<BlockItem> CONGEALED_BLUE_SLIME =
        ITEMS.registerSimpleBlockItem(ModBlocks.CONGEALED_BLUE_SLIME_BLOCK);
    public static final DeferredItem<BlockItem> SLIMY_SOIL_ITEM = ITEMS.registerSimpleBlockItem(ModBlocks.SLIMY_SOIL);
    public static final DeferredItem<BlockItem> CONGEALED_PURPLE_SLIME =
        ITEMS.registerSimpleBlockItem(ModBlocks.CONGEALED_PURPLE_SLIME_BLOCK);
    public static final DeferredItem<BlockItem> CONGEALED_MAGMA_SLIME =
        ITEMS.registerSimpleBlockItem(ModBlocks.CONGEALED_MAGMA_SLIME_BLOCK);
    static final DeferredItem<BlockItem> CONGEALED_GREEN_SLIME =
        ITEMS.registerSimpleBlockItem(ModBlocks.CONGEALED_GREEN_SLIME_BLOCK);

    public static final DeferredItem<ModularArmor> FORGED_HELMET = forgedArmor("forged_helmet", ArmorType.HELMET);
    public static final DeferredItem<ModularArmor> FORGED_CHESTPLATE = forgedArmor("forged_chestplate", ArmorType.CHESTPLATE);
    public static final DeferredItem<ModularArmor> FORGED_LEGGINGS = forgedArmor("forged_leggings", ArmorType.LEGGINGS);
    public static final DeferredItem<ModularArmor> FORGED_BOOTS = forgedArmor("forged_boots", ArmorType.BOOTS);

    private static DeferredItem<ModularArmor> forgedArmor(String id, ArmorType type) {
        return ITEMS.registerItem(id, properties -> new ModularArmor(properties, type));
    }

    static final List<DeferredItem<? extends Item>> SLIME_GADGETS = List.of(
        ITEMS.registerItem("slime_sling_green", SlimeGadgets.Sling::new),
        ITEMS.registerItem("slime_sling_blue", SlimeGadgets.Sling::new),
        ITEMS.registerItem("slime_sling_purple", SlimeGadgets.Sling::new),
        ITEMS.registerItem("slime_sling_magma", SlimeGadgets.Sling::new),
        ITEMS.registerItem("slime_sling_terracube", SlimeGadgets.Sling::new),
        ITEMS.registerItem("slime_boots_green", props -> new SlimeGadgets.Boots(props, "green")),
        ITEMS.registerItem("slime_boots_blue", props -> new SlimeGadgets.Boots(props, "blue")),
        ITEMS.registerItem("slime_boots_purple", props -> new SlimeGadgets.Boots(props, "purple")),
        ITEMS.registerItem("slime_boots_magma", props -> new SlimeGadgets.Boots(props, "magma")),
        ITEMS.registerItem("slime_boots_terracube", props -> new SlimeGadgets.Boots(props, "terracube")));
    public static final DeferredItem<BlockItem> MAGMA_SLIMY_SOIL_ITEM = ITEMS.registerSimpleBlockItem(ModBlocks.MAGMA_SLIMY_SOIL);
    public static final DeferredItem<BlockItem> SLIMY_DIRT_ITEM = ITEMS.registerSimpleBlockItem(ModBlocks.SLIMY_DIRT);
    public static final DeferredItem<BlockItem> MAGMA_SLIMY_DIRT_ITEM = ITEMS.registerSimpleBlockItem(ModBlocks.MAGMA_SLIMY_DIRT);
    public static final DeferredItem<BlockItem> PURPLE_SLIME_FOLIAGE_ITEM = ITEMS.registerSimpleBlockItem(ModBlocks.PURPLE_SLIME_FOLIAGE);
    public static final DeferredItem<BlockItem> BLUE_SLIME_FOLIAGE_ITEM = ITEMS.registerSimpleBlockItem(ModBlocks.BLUE_SLIME_FOLIAGE);
    public static final DeferredItem<BlockItem> ORANGE_SLIME_FOLIAGE_ITEM = ITEMS.registerSimpleBlockItem(ModBlocks.ORANGE_SLIME_FOLIAGE);
    public static final DeferredItem<BlockItem> BLUE_SLIME_SAPLING_ITEM = ITEMS.registerSimpleBlockItem(ModBlocks.BLUE_SLIME_SAPLING);
    public static final DeferredItem<BlockItem> PURPLE_SLIME_SAPLING_ITEM = ITEMS.registerSimpleBlockItem(ModBlocks.PURPLE_SLIME_SAPLING);
    public static final DeferredItem<BlockItem> MAGMA_SLIME_SAPLING_ITEM = ITEMS.registerSimpleBlockItem(ModBlocks.MAGMA_SLIME_SAPLING);
    public static final DeferredItem<BucketItem> BLUE_SLIME_BUCKET = slimeBucket(
        "blue_slime_bucket", Metal.BLUE_SLIME);
    public static final DeferredItem<BucketItem> PURPLE_SLIME_BUCKET = slimeBucket(
        "purple_slime_bucket", Metal.PURPLE_SLIME);

    private static DeferredItem<BucketItem> slimeBucket(String id, Metal fluid) {
        return ITEMS.registerItem(id, properties -> new BucketItem(
            ModFluids.source(fluid), properties.stacksTo(1).craftRemainder(Items.BUCKET)));
    }
    public static final DeferredItem<BlockItem> BLUE_SLIME_GRASS_ITEM = ITEMS.registerSimpleBlockItem(ModBlocks.BLUE_SLIME_GRASS);
    public static final DeferredItem<BlockItem> BLUE_SLIME_FERN_ITEM = ITEMS.registerSimpleBlockItem(ModBlocks.BLUE_SLIME_FERN);
    public static final DeferredItem<BlockItem> PURPLE_SLIME_GRASS_ITEM = ITEMS.registerSimpleBlockItem(ModBlocks.PURPLE_SLIME_GRASS);
    public static final DeferredItem<BlockItem> PURPLE_SLIME_FERN_ITEM = ITEMS.registerSimpleBlockItem(ModBlocks.PURPLE_SLIME_FERN);
    public static final DeferredItem<BlockItem> ORANGE_SLIME_GRASS_ITEM = ITEMS.registerSimpleBlockItem(ModBlocks.ORANGE_SLIME_GRASS);
    public static final DeferredItem<BlockItem> ORANGE_SLIME_FERN_ITEM = ITEMS.registerSimpleBlockItem(ModBlocks.ORANGE_SLIME_FERN);
    public static final DeferredItem<BlockItem> BLUE_SLIME_VINE_ITEM = ITEMS.registerSimpleBlockItem(ModBlocks.BLUE_SLIME_VINE);
    public static final DeferredItem<BlockItem> PURPLE_SLIME_VINE_ITEM = ITEMS.registerSimpleBlockItem(ModBlocks.PURPLE_SLIME_VINE);
    public static final DeferredItem<Item> EXPANDER_WIDTH = ITEMS.registerSimpleItem("expander_width");
    public static final DeferredItem<Item> EXPANDER_HEIGHT = ITEMS.registerSimpleItem("expander_height");
    public static final DeferredItem<Item> CREATIVE_MODIFIER = ITEMS.registerSimpleItem("creative_modifier");
    public static final DeferredItem<Item> BLASTING_CHARGE = ITEMS.registerSimpleItem("blasting_charge");
    public static final DeferredItem<Item> REINFORCEMENT = ITEMS.registerSimpleItem("reinforcement");
    public static final DeferredItem<Item> NECROTIC_BONE = ITEMS.registerSimpleItem("necrotic_bone");
    public static final DeferredItem<Item> SILKY_CLOTH = ITEMS.registerSimpleItem("silky_cloth");
    public static final DeferredItem<Item> SILKY_JEWEL = ITEMS.registerSimpleItem("silky_jewel");
    public static final DeferredItem<MendingMoss> BALL_OF_MOSS = ITEMS.registerItem("ball_of_moss",
        MendingMoss::new);
    public static final DeferredItem<Item> MENDING_MOSS = ITEMS.registerSimpleItem("mending_moss");
    public static final DeferredItem<ModularTool> PICKAXE = ITEMS.registerItem("pickaxe",
        properties -> new ModularTool(properties.pickaxe(ToolMaterial.WOOD, 1F, -2.8F), ToolType.PICKAXE));
    public static final DeferredItem<ModularTool> AXE = ITEMS.registerItem("axe",
        properties -> new ModularTool(properties.axe(ToolMaterial.WOOD, 6F, -3.2F), ToolType.AXE));
    public static final DeferredItem<ModularTool> SHOVEL = ITEMS.registerItem("shovel",
        properties -> new ModularTool(properties.shovel(ToolMaterial.WOOD, 1.5F, -3F), ToolType.SHOVEL));
    public static final DeferredItem<ModularTool> SWORD = ITEMS.registerItem("sword",
        properties -> new ModularTool(properties.sword(ToolMaterial.WOOD, 3F, -2.4F), ToolType.SWORD));
    public static final DeferredItem<Item> INGOT_CAST = ITEMS.registerSimpleItem("ingot_cast");
    public static final DeferredItem<Item> BLANK_GOLD_CAST = ITEMS.registerSimpleItem("blank_gold_cast");
    public static final DeferredItem<Item> BLAZE_HEAD = ITEMS.registerSimpleItem("blaze_head");
    public static final DeferredItem<Item> GEM_CAST = ITEMS.registerSimpleItem("gem_cast");

    public static final DeferredItem<ModularTool> HAMMER = ITEMS.registerItem("hammer",
        properties -> new ModularTool(properties.pickaxe(ToolMaterial.WOOD, 1F, -3.2F), ToolType.HAMMER));

    public static final DeferredItem<ModularTool> EXCAVATOR = ITEMS.registerItem("excavator",
        properties -> new ModularTool(properties.shovel(ToolMaterial.WOOD, 1F, -3.3F), ToolType.EXCAVATOR));

    public static final DeferredItem<ModularTool> LUMBERAXE = ITEMS.registerItem("lumberaxe",
        properties -> new ModularTool(properties.axe(ToolMaterial.WOOD, 1F, -3.2F), ToolType.LUMBERAXE));

    public static final DeferredItem<ModularTool> CLEAVER = ITEMS.registerItem("cleaver",
        properties -> new ModularTool(properties.sword(ToolMaterial.WOOD, 5F, -3.3F), ToolType.CLEAVER));

    public static final DeferredItem<ModularTool> KAMA = ITEMS.registerItem("kama",
        properties -> new ModularTool(properties.stacksTo(1).durability(100), ToolType.KAMA));

    public static final DeferredItem<ModularTool> SCYTHE = ITEMS.registerItem("scythe",
        properties -> new ModularTool(properties.stacksTo(1).durability(100), ToolType.SCYTHE));

    public static final DeferredItem<ModularTool> MATTOCK = ITEMS.registerItem("mattock",
        properties -> new ModularTool(properties.hoe(ToolMaterial.WOOD, 1F, -3.1F), ToolType.MATTOCK));

    public static final DeferredItem<ModularTool> KATANA = ITEMS.registerItem("katana",
        properties -> new ModularTool(properties.sword(ToolMaterial.WOOD, 3F, -2.2F), ToolType.KATANA));

    public static final DeferredItem<ModularTool> RAPIER = ITEMS.registerItem("rapier",
        properties -> new ModularTool(properties.sword(ToolMaterial.WOOD, 2F, -1F), ToolType.RAPIER));

    public static final DeferredItem<ModularTool> BATTLE_SIGN = ITEMS.registerItem("battle_sign",
        properties -> new ModularTool(properties.sword(ToolMaterial.WOOD, 1F, -2.8F)
            .delayedComponent(DataComponents.BLOCKS_ATTACKS, context -> new BlocksAttacks(
                0.25F, 1F, List.of(new BlocksAttacks.DamageReduction(90F, Optional.empty(), 0F, 0.65F)),
                new BlocksAttacks.ItemDamageFunction(0F, 0F, 0.5F),
                Optional.of(context.getOrThrow(DamageTypeTags.BYPASSES_SHIELD)),
                Optional.of(SoundEvents.SHIELD_BLOCK),
                Optional.of(SoundEvents.SHIELD_BREAK))), ToolType.BATTLE_SIGN));

    public static final DeferredItem<ModularTool> FRY_PAN = ITEMS.registerItem("fry_pan",
        properties -> new ModularTool(properties.sword(ToolMaterial.WOOD, 1F, -2.6F), ToolType.FRY_PAN));

    public static final DeferredItem<ModularTool> SHORTBOW = ITEMS.registerItem("shortbow",
        properties -> new ModularBow(properties.durability(60)
            .component(DataComponents.USE_EFFECTS, new UseEffects(false, true, .5F)), ToolType.SHORTBOW));


    public static final DeferredItem<ModularTool> CROSSBOW = ITEMS.registerItem("crossbow",
        properties -> new ModularBow(properties.durability(70)
            .component(DataComponents.USE_EFFECTS, new UseEffects(false, true, .195F)), ToolType.CROSSBOW));

    public static final DeferredItem<ModularTool> MODULAR_ARROW = ITEMS.registerItem("arrow",
        properties -> new ModularAmmo(properties.durability(80), ToolType.ARROW));

    public static final DeferredItem<ModularTool> SHURIKEN = ITEMS.registerItem("shuriken",
        properties -> new ModularAmmo(properties.durability(80), ToolType.SHURIKEN));


    static void init() {}
}
