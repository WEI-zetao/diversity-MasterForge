package community.masterforge.registry;

import community.masterforge.MasterForge;
import community.masterforge.smeltery.MeltingPoint;
import community.masterforge.smeltery.MoltenFluidBlock;
import java.util.EnumMap;
import java.util.Locale;
import java.util.Map;
import java.util.function.Supplier;
import java.util.stream.Stream;
import net.aquiferic.diversitycore.api.registry.ContentRegistry;
import net.aquiferic.diversitycore.api.registry.FluidEntry;
import net.minecraft.core.Direction;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.MoverType;
import net.minecraft.world.item.BucketItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.material.FlowingFluid;
import net.minecraft.world.level.material.Fluid;
import net.minecraft.world.level.material.Fluids;
import net.minecraft.world.level.material.PushReaction;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.common.NeoForgeMod;
import net.neoforged.neoforge.common.SoundActions;
import net.neoforged.neoforge.fluids.FluidType;
import net.neoforged.neoforge.transfer.fluid.FluidResource;

public final class ModFluids {
    public static final int INGOT = 90;
    public static final int GEM = 100;

    public enum Metal implements net.minecraft.util.StringRepresentable {
        IRON(0xFFA81212, () -> Items.IRON_INGOT, () -> Items.IRON_BLOCK, () -> Items.RAW_IRON),
        GOLD(0xFFF6D609, () -> Items.GOLD_INGOT, () -> Items.GOLD_BLOCK, () -> Items.RAW_GOLD),
        COPPER(0xFFD97939, () -> Items.COPPER_INGOT, () -> Items.COPPER_BLOCK.weathering().unaffected(), () -> Items.RAW_COPPER),
        TIN(0xFFC8D4DE),
        BRONZE(0xFFCB903D),
        COBALT(0xFF2376DD, () -> ModItems.COBALT_INGOT.get(), () -> ModItems.COBALT_BLOCK_ITEM.get(), () -> ModItems.RAW_COBALT.get()),
        DEBRIS(0xFF5d342c, () -> Items.NETHERITE_SCRAP, () -> Items.AIR, () -> Items.ANCIENT_DEBRIS),
        REDSTONE(0xFFEC1010, () -> Items.REDSTONE, () -> Items.AIR, () -> Items.REDSTONE),
        ELECTRUM(0xFFFFE67A),
        ENERGIZED_ELECTRUM(0xFFFFB828, () -> ModItems.ENERGIZED_ELECTRUM_INGOT.get(), () -> ModItems.ENERGIZED_ELECTRUM_BLOCK_ITEM.get(), () -> Items.AIR),
        MANYULLYN(0xFFA76CD7, () -> ModItems.MANYULLYN_INGOT.get(), () -> ModItems.MANYULLYN_BLOCK_ITEM.get(), () -> ModItems.MANYULLYN_INGOT.get()),
        PIGIRON(0xFFEF9E9B, () -> ModItems.PIGIRON_INGOT.get(), () -> ModItems.PIGIRON_BLOCK_ITEM.get(), () -> ModItems.PIGIRON_INGOT.get()),
        KNIGHTSLIME(0xFF8c44ff, () -> ModItems.KNIGHTSLIME_INGOT.get(), () -> ModItems.KNIGHTSLIME_BLOCK_ITEM.get(), () -> ModItems.KNIGHTSLIME_INGOT.get()),
        BLOOD(0xFFAD2539, () -> Items.AIR, () -> Items.AIR, () -> Items.ROTTEN_FLESH),
        CLAY(0xFF9C6254, () -> Items.BRICK, () -> Items.TERRACOTTA, () -> Items.CLAY_BALL),
        PURPLE_SLIME(0xFF992FBD, () -> ModItems.PURPLE_SLIMEBALL.get(), () -> Items.AIR, () -> ModItems.PURPLE_SLIMEBALL.get()),
        SEARED_STONE(0xFF52555C, () -> ModItems.SEARED_BRICK.get(), () -> ModBlocks.MASONRY.stone.get(), () -> Items.COBBLESTONE),
        BLUE_SLIME(0xFF58CACC, () -> ModItems.BLUE_SLIMEBALL.get(), () -> Items.AIR, () -> ModItems.BLUE_SLIMEBALL.get()),
        ALUMINUM(0xFFCCD9DD),
        ALUBRASS(0xFFE4BB66, () -> ModItems.ALUBRASS_INGOT.get(), () -> ModItems.ALUBRASS_BLOCK_ITEM.get(), () -> ModItems.ALUBRASS_INGOT.get()),
        OBSIDIAN(0xFF3F2C57, () -> Items.OBSIDIAN, () -> Items.OBSIDIAN, () -> Items.OBSIDIAN),
        EMERALD(0xFF48E478, () -> Items.EMERALD, () -> Items.EMERALD_BLOCK, () -> Items.EMERALD_ORE),
        GLASS(0xFFABD4D8, () -> Items.GLASS_PANE, () -> ModItems.CLEAR_GLASS_ITEM.get(), () -> Items.SAND),
        WATER(0xFF456FC7, () -> Items.WATER_BUCKET, () -> Items.AIR, () -> Items.ICE),
        LAVA(0xFFFFFFFF, () -> Items.LAVA_BUCKET, () -> Items.AIR, () -> Items.LAVA_BUCKET),
        MILK(0xFFF6EFE0, () -> Items.MILK_BUCKET, () -> Items.AIR, () -> Items.MILK_BUCKET),
        BLAZING_BLOOD(0xffffbd01, () -> Items.AIR, () -> Items.AIR, () -> Items.BLAZE_ROD),
        ROSE_GOLD(0xFFF3A384, () -> ModItems.ROSE_GOLD_INGOT.get(), () -> ModItems.ROSE_GOLD_BLOCK_ITEM.get(), () -> ModItems.ROSE_GOLD_INGOT.get()),
        OSMIUM(0xFF8BB4DD),
        LEAD(0xFF827598),
        SILVER(0xFFD6E2F0),
        NICKEL(0xFFCEC392),
        ZINC(0xFF98B9A3),
        STEEL(0xFF727F91);

        public final int color;
        private final Supplier<Item> ingot, block, raw;

        Metal(int color) {
            this(color, () -> Items.AIR, () -> Items.AIR, () -> Items.AIR);
        }

        public boolean external() {
            return switch (this) {
                case TIN, BRONZE, ALUMINUM, OSMIUM, LEAD, SILVER, NICKEL, ZINC, STEEL, ELECTRUM -> true;
                default -> false;
            };
        }

        public net.minecraft.tags.TagKey<Item> ingotTag() {
            return tag("ingots");
        }

        private net.minecraft.tags.TagKey<Item> tag(String path) {
            return net.minecraft.tags.TagKey.create(net.minecraft.core.registries.Registries.ITEM,
                net.minecraft.resources.Identifier.fromNamespaceAndPath("c", path + "/" + id()));
        }

        private Item tagged(String path) {
            var items = net.minecraft.core.registries.BuiltInRegistries.ITEM.getTagOrEmpty(tag(path)).iterator();
            return items.hasNext() ? items.next().value() : Items.AIR;
        }

        Metal(int color, Supplier<Item> ingot, Supplier<Item> block, Supplier<Item> raw) {
            this.color = color;
            this.ingot = ingot;
            this.block = block;
            this.raw = raw;
        }

        public String id() { return name().toLowerCase(Locale.ROOT); }
        @Override public String getSerializedName() { return id(); }

        public community.masterforge.tool.Material toolMaterial() {
            return switch(this) {
                case IRON -> community.masterforge.tool.Material.IRON;
                case COPPER -> community.masterforge.tool.Material.COPPER;
                case BRONZE -> hasIngotCast() ? community.masterforge.tool.Material.BRONZE : null;
                case COBALT -> community.masterforge.tool.Material.COBALT;
                case MANYULLYN -> community.masterforge.tool.Material.MANYULLYN;
                case PIGIRON -> community.masterforge.tool.Material.PIGIRON;
                case KNIGHTSLIME -> community.masterforge.tool.Material.KNIGHTSLIME;
                default -> null;
            };
        }

        public community.masterforge.tool.Material toolMaterial(net.minecraft.core.RegistryAccess registries) {
            if (registries == null) return toolMaterial();
            if (external() && !hasIngotCast()) return null;
            if (!external() && this != ROSE_GOLD && this != ENERGIZED_ELECTRUM) return toolMaterial();
            var id = net.minecraft.resources.Identifier.fromNamespaceAndPath(MasterForge.MOD_ID, id());
            return registries.lookupOrThrow(community.masterforge.tool.PackMaterial.KEY)
                .get(net.minecraft.resources.ResourceKey.create(community.masterforge.tool.PackMaterial.KEY, id))
                .map(entry -> community.masterforge.tool.Material.fromPack(id, entry.value())).orElseGet(this::toolMaterial);
        }

        public static boolean isIngot(ItemStack stack) {
            for(Metal metal : values()) if(metal.hasIngotCast() && (stack.is(metal.ingot()) || stack.is(metal.ingotTag()))) return true;
            return false;
        }

        public Item ingot() { return external() ? tagged("ingots") : ingot.get(); }
        public Item castingIngot() {
            String priority = community.masterforge.CommunityConfig.INGOT_PRIORITY.get();
            if(priority.isBlank() || this == CLAY || this == SEARED_STONE) return ingot();
            var registry = net.minecraft.core.registries.BuiltInRegistries.ITEM;
            var tag = ingotTag();
            for(String namespace : priority.split(",")) {
                var match = java.util.stream.StreamSupport.stream(registry.getTagOrEmpty(tag).spliterator(), false)
                    .filter(holder -> registry.getKey(holder.value()).getNamespace().equals(namespace.strip()))
                    .min(java.util.Comparator.comparing(holder -> registry.getKey(holder.value()).toString()));
                if(match.isPresent()) return match.get().value();
            }
            return ingot();
        }

        public Item block() { return external() ? tagged("storage_blocks") : block.get(); }
        public Item raw() { return external() ? tagged("raw_materials") : raw.get(); }

        public static Metal read(String name) {
            for(Metal metal : values()) if(metal.name().equals(name)) return metal;
            return null;
        }

        public boolean canForge() {
            return switch(this) {
                case TIN, BRONZE, ALUMINUM, ENERGIZED_ELECTRUM, REDSTONE, DEBRIS, ELECTRUM, BLOOD, CLAY, BLUE_SLIME, PURPLE_SLIME, SEARED_STONE,
                    OBSIDIAN, EMERALD, GLASS, WATER, LAVA, MILK, BLAZING_BLOOD, ROSE_GOLD,
                    OSMIUM, LEAD, SILVER, NICKEL, ZINC, STEEL -> false;
                default -> true;
            };
        }

        public boolean hasIngotCast() {
            if (external()) return ingot() != Items.AIR;
            return this == ENERGIZED_ELECTRUM || canForge() || switch(this) {
                case CLAY, SEARED_STONE, ROSE_GOLD -> true;
                default -> false;
            };
        }

        public int unitVolume() {
            return switch (this) {
                case REDSTONE, EMERALD -> 100;
                case CLAY, SEARED_STONE -> 250;
                case OBSIDIAN -> 1000;
                case PURPLE_SLIME, BLUE_SLIME -> 125;
                case BLOOD -> 40;
                default -> ModFluids.INGOT;
            };
        }

        public int ingotCastVolume() { return unitVolume(); }

        public int partVolume(community.masterforge.tool.ToolPartItem.Kind kind) {
            // One obsidian block supplies two casting units, as in the part recipes.
            int unit = this == OBSIDIAN ? unitVolume() / 2 : unitVolume();
            return community.masterforge.parts.PartProduction.costUnits(kind) * unit
                / community.masterforge.parts.PartProduction.UNITS_PER_MATERIAL;
        }

        public int coolingTicks(net.minecraft.core.HolderLookup.Provider registries, int millibuckets) {
            int temperature = MeltingPoint.resolve(registries, ModFluids.source(this));
            return 24 + (int)((temperature - 300) * (long)millibuckets / 1600);
        }

        public int castMetalVolume() {
            return switch(this) {
                case GOLD -> ModFluids.INGOT;
                default -> 0;
            };
        }
        public int basinVolume() {
            return switch(this) {
                case CLAY, SEARED_STONE -> 4 * unitVolume();
                default -> hasIngotCast() && block() != Items.AIR ? ModFluids.INGOT * 9 : 0;
            };
        }

    }

    private static final Map<Metal, FluidEntry> ENTRIES = new EnumMap<>(Metal.class);

    static void register(IEventBus bus) {
        var content = new ContentRegistry(MasterForge.MOD_ID);
        for (var metal : Metal.values()) {
            if (metal == Metal.WATER || metal == Metal.LAVA || metal == Metal.MILK) continue;
            String id = "molten_" + metal.id();
            var builder = content.fluids().createThin(id)
                .type(properties -> configureType(metal, properties.descriptionId("fluid_type." + MasterForge.MOD_ID + "." + id)));
            if (isIslandSlime(metal)) {
                boolean blue = metal == Metal.BLUE_SLIME;
                builder.typeFactory(IslandSlimeFluidType::new)
                    .tickRate(blue ? 12 : 14)
                    .existingBlock(blue ? ModBlocks.BLUE_SLIME_LIQUID : ModBlocks.PURPLE_SLIME_LIQUID)
                    .existingBucket(blue ? ModItems.BLUE_SLIME_BUCKET : ModItems.PURPLE_SLIME_BUCKET)
                    .stillTexture(MasterForge.MOD_ID + ":block/slime_liquid")
                    .flowingTexture(MasterForge.MOD_ID + ":block/slime_liquid_flow")
                    .tintArgb(metal.color);
            } else {
                if (metal == Metal.BLOOD) {
                    // Keep Core's default thin fluid textures.
                    builder.tintArgb(metal.color);
                } else {
                    String texture = MasterForge.MOD_ID + ":block/molten/" + metal.id();
                    builder.stillTexture(texture + "_still").flowingTexture(texture + "_flow");
                }
                builder.tickRate(30)
                    .existingBlock(ModRegistries.BLOCKS.registerBlock(id, properties ->
                        new MoltenFluidBlock((FlowingFluid)source(metal), properties, metal != Metal.BLOOD),
                        properties -> properties.replaceable().noCollision().strength(100F).noLootTable().liquid()
                            .lightLevel(state -> metal == Metal.BLOOD ? 0 : 8)
                            .pushReaction(PushReaction.POPPED).sound(SoundType.EMPTY)));
            }
            ENTRIES.put(metal, builder.register());
        }
        content.register(bus);
    }

    private ModFluids() {}

    public static boolean isIslandSlime(Metal material) {
        return material == Metal.BLUE_SLIME || material == Metal.PURPLE_SLIME;
    }

    private static final class IslandSlimeFluidType extends FluidType {
        private IslandSlimeFluidType(Properties properties) {
            super(properties);
        }

        @Override
        public boolean move(LivingEntity entity, Vec3 input, double gravity) {
            // 自定义液体需要显式执行游泳移动，否则不会进入原版水或岩浆的移动分支。
            boolean falling = entity.getDeltaMovement().y <= 0.0;
            double oldY = entity.getY();
            float speed = 0.02F * (float) entity.getAttributeValue(NeoForgeMod.SWIM_SPEED);
            entity.moveRelative(speed, input);
            entity.move(MoverType.SELF, entity.getDeltaMovement());

            Vec3 motion = entity.getDeltaMovement().multiply(0.8, 0.8, 0.8);
            motion = entity.getFluidFallingAdjustedMovement(gravity, falling, motion);
            // 池边有足够空间时抬升实体，使其能越过一格高的池壁。
            if (entity.horizontalCollision && entity.isFree(motion.x, motion.y + 0.6 - entity.getY() + oldY, motion.z)) {
                motion = motion.with(Direction.Axis.Y, 0.3);
            }
            entity.setDeltaMovement(motion);
            return true;
        }
    }

    private static void configureType(Metal material, FluidType.Properties properties) {
        if(isIslandSlime(material)) {
            int viscosity = material == Metal.BLUE_SLIME ? 1500 : 1600;
            properties.temperature(MeltingPoint.bundledTemperature(material)).viscosity(viscosity).density(viscosity)
                .motionScale(.01D).canSwim(true).canDrown(true);
            return;
        }
        properties.temperature(MeltingPoint.bundledTemperature(material)).viscosity(6000).density(3000).lightLevel(material == Metal.BLOOD ? 0 : 8)
            .sound(SoundActions.BUCKET_FILL, SoundEvents.BUCKET_FILL_LAVA)
            .sound(SoundActions.BUCKET_EMPTY, SoundEvents.BUCKET_EMPTY_LAVA);
    }

    public static Stream<BucketItem> buckets() {
        return ENTRIES.entrySet().stream()
            .filter(entry -> !entry.getKey().external() || entry.getKey().hasIngotCast())
            .flatMap(entry -> entry.getValue().bucket().stream())
            .map(bucket -> bucket.get());
    }

    public static Fluid source(Metal metal) {
        return switch(metal) {
            case WATER -> Fluids.WATER;
            case LAVA -> Fluids.LAVA;
            case MILK -> NeoForgeMod.MILK.get();
            default -> ENTRIES.get(metal).source().get();
        };
    }

    public static Fluid flowing(Metal metal) {
        return switch(metal) {
            case WATER -> Fluids.FLOWING_WATER;
            case LAVA -> Fluids.FLOWING_LAVA;
            case MILK -> NeoForgeMod.FLOWING_MILK.get();
            default -> ENTRIES.get(metal).flowing().get();
        };
    }
    public static FluidResource resource(Metal metal) { return FluidResource.of(source(metal)); }

    public static Metal metal(Fluid fluid) {
        if(fluid == Fluids.WATER) return Metal.WATER;
        if(fluid == Fluids.LAVA) return Metal.LAVA;
        if(fluid == NeoForgeMod.MILK.get()) return Metal.MILK;
        for(var entry : ENTRIES.entrySet()) if(entry.getValue().source().get() == fluid) return entry.getKey();
        return null;
    }
}
