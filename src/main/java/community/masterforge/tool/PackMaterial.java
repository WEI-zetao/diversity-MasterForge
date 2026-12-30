package community.masterforge.tool;

import com.mojang.serialization.Codec;
import community.masterforge.MasterForge;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.core.Registry;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.item.crafting.Ingredient;
import net.neoforged.neoforge.registries.NewDatapackRegistryEvent;

public record PackMaterial(Ingredient ingredient, Properties properties, java.util.List<PackTrait> traits,
                           java.util.Optional<java.util.Set<ToolPartItem.Kind>> parts) {
    static final Codec<ToolPartItem.Kind> PART = Identifier.CODEC.comapFlatMap(id -> {
        for (var kind : ToolPartItem.Kind.values()) {
            if (kind.identifier().equals(id)) return com.mojang.serialization.DataResult.success(kind);
        }
        return com.mojang.serialization.DataResult.error(() -> "Unknown tool part " + id);
    }, ToolPartItem.Kind::identifier);
    // Pre-split material snapshots may be embedded in saved equipment.
    static final Codec<java.util.Set<ToolPartItem.Kind>> PARTS = Identifier.CODEC.listOf().comapFlatMap(values -> {
        var kinds = java.util.EnumSet.noneOf(ToolPartItem.Kind.class);
        for (var id : values) {
            switch (id.toString()) {
                case "masterforge:armor_core" -> { } // Discard the obsolete permission in saved snapshots.
                case "masterforge:armor_plate" -> kinds.add(ToolPartItem.Kind.ARMOR_PLATING);
                case "masterforge:armor_lining" -> kinds.add(ToolPartItem.Kind.ARMOR_TRIM);
                default -> {
                    var part = java.util.Arrays.stream(ToolPartItem.Kind.values()).filter(k -> k.identifier().equals(id)).findFirst();
                    if (part.isEmpty()) return com.mojang.serialization.DataResult.error(() -> "Unknown tool part " + id);
                    kinds.add(part.get());
                }
            }
        }
        return com.mojang.serialization.DataResult.success(java.util.Collections.unmodifiableSet(kinds));
    }, kinds -> kinds.stream().map(ToolPartItem.Kind::identifier).toList());

    static com.mojang.serialization.MapCodec<java.util.Optional<Float>> renamedStat(Codec<Float> codec, String key, String old) {
        return Codec.mapPair(codec.optionalFieldOf(key), codec.optionalFieldOf(old))
            .xmap(pair -> pair.getFirst().or(pair::getSecond),
                value -> com.mojang.datafixers.util.Pair.of(value, java.util.Optional.empty()));
    }

    public record Projectile(float shaftMultiplier, int bonusRounds, float accuracy, float fletchingMultiplier) {
        static final Projectile DEFAULT = new Projectile(1, 0, 1, 1);
        static final Codec<Projectile> CODEC = RecordCodecBuilder.create(f -> f.group(
            Codec.floatRange(0, 100).optionalFieldOf("shaft_multiplier", 1F).forGetter(Projectile::shaftMultiplier),
            Codec.intRange(0, 10000).optionalFieldOf("bonus_rounds", 0).forGetter(Projectile::bonusRounds),
            Codec.floatRange(0, 100).optionalFieldOf("accuracy", 1F).forGetter(Projectile::accuracy),
            Codec.floatRange(0, 100).optionalFieldOf("fletching_multiplier", 1F).forGetter(Projectile::fletchingMultiplier)
        ).apply(f, Projectile::new));
    }

    public record Properties(java.util.Optional<Material> base, int color, int headDurability,
                           float speed, float attack, float handleMultiplier, int handleDurability,
                           int extraDurability, int unitsPerItem, ArmorStats armor, int extraUpgradeSlots, boolean castOnly, PartStats stats,
                           java.util.Optional<Boolean> bowLimb, java.util.Optional<String> harvestLevel,
                             java.util.Optional<Projectile> projectile) {
        static final com.mojang.serialization.MapCodec<Properties> CODEC = RecordCodecBuilder.mapCodec(fields -> fields.group(
            Codec.lazyInitialized(() -> Material.BUILTIN_CODEC).optionalFieldOf("base").forGetter(Properties::base),
            Codec.intRange(0, 0xFFFFFF).fieldOf("color").forGetter(Properties::color),
            Codec.intRange(0, 1000000).fieldOf("head_durability").forGetter(Properties::headDurability),
            Codec.floatRange(0, 10000).fieldOf("speed").forGetter(Properties::speed),
            Codec.floatRange(0, 10000).fieldOf("attack").forGetter(Properties::attack),
            Codec.floatRange(0, 100).optionalFieldOf("handle_multiplier", 1F).forGetter(Properties::handleMultiplier),
            Codec.intRange(-1000000, 1000000).optionalFieldOf("handle_durability", 0).forGetter(Properties::handleDurability),
            Codec.intRange(0, 1000000).optionalFieldOf("extra_durability", 0).forGetter(Properties::extraDurability),
            Codec.intRange(1, 64).optionalFieldOf("units_per_item", 4).forGetter(Properties::unitsPerItem),
            ArmorStats.CODEC.optionalFieldOf("armor", ArmorStats.DEFAULT).forGetter(Properties::armor),
            Codec.intRange(0, 3).optionalFieldOf("extra_upgrade_slots", 0).forGetter(Properties::extraUpgradeSlots),
            Codec.BOOL.optionalFieldOf("cast_only", false).forGetter(Properties::castOnly),
            PartStats.CODEC.optionalFieldOf("part_stats", PartStats.DEFAULT).forGetter(Properties::stats),
            Codec.BOOL.optionalFieldOf("bow_limb").forGetter(Properties::bowLimb),
            Codec.STRING.validate(t -> java.util.Set.of("wood", "stone", "iron", "diamond", "netherite").contains(t)
                ? com.mojang.serialization.DataResult.success(t)
                : com.mojang.serialization.DataResult.error(() -> "Unknown harvest level " + t))
                .optionalFieldOf("harvest_level").forGetter(Properties::harvestLevel),
            Projectile.CODEC.optionalFieldOf("projectile").forGetter(Properties::projectile)
        ).apply(fields, Properties::new));
    }

    public record ArmorStats(java.util.Optional<Float> coreDurability, float coreMultiplier,
                             java.util.Optional<Float> platingArmor, java.util.Optional<Float> platingToughness,
                             java.util.Optional<Float> platingDurability, java.util.Optional<Float> trimToughness,
                             float trimKnockbackResistance, java.util.Optional<Float> trimDurability) {
        private static final Codec<Float> STAT = Codec.floatRange(0, 100000);
        static final ArmorStats DEFAULT = new ArmorStats(java.util.Optional.empty(), 1F,
            java.util.Optional.empty(), java.util.Optional.empty(), java.util.Optional.empty(),
            java.util.Optional.empty(), 0F, java.util.Optional.empty());
        static final Codec<ArmorStats> CODEC = RecordCodecBuilder.create(fields -> fields.group(
            STAT.optionalFieldOf("core_durability").forGetter(ArmorStats::coreDurability),
            Codec.floatRange(0, 10).optionalFieldOf("core_multiplier", 1F).forGetter(ArmorStats::coreMultiplier),
            renamedStat(STAT, "plating_armor", "plates_armor").forGetter(ArmorStats::platingArmor),
            renamedStat(STAT, "plating_toughness", "plates_toughness").forGetter(ArmorStats::platingToughness),
            renamedStat(STAT, "plating_durability", "plates_durability").forGetter(ArmorStats::platingDurability),
            STAT.optionalFieldOf("trim_toughness").forGetter(ArmorStats::trimToughness),
            Codec.floatRange(0, 1).optionalFieldOf("trim_knockback_resistance", 0F).forGetter(ArmorStats::trimKnockbackResistance),
            STAT.optionalFieldOf("trim_durability").forGetter(ArmorStats::trimDurability)
        ).apply(fields, ArmorStats::new));
    }

    public static final ResourceKey<Registry<PackMaterial>> KEY = ResourceKey.createRegistryKey(
        Identifier.fromNamespaceAndPath(MasterForge.MOD_ID, "tool_material"));

    public static java.util.stream.Stream<net.minecraft.core.Holder.Reference<PackMaterial>> definitions(
            net.minecraft.core.HolderLookup.Provider registries) {
        return registries.lookup(KEY).stream().flatMap(lookup -> lookup.listElements())
            .filter(entry -> community.masterforge.IngredientItems.stream(entry.value().ingredient()).findAny().isPresent());
    }

    public static final Codec<PackMaterial> CODEC = RecordCodecBuilder.create(fields -> fields.group(
        Ingredient.CODEC.fieldOf("ingredient").forGetter(PackMaterial::ingredient),
        Properties.CODEC.forGetter(PackMaterial::properties),
        PackTrait.CODEC.listOf(0, 128).optionalFieldOf("traits", java.util.List.of()).forGetter(PackMaterial::traits),
        PARTS.optionalFieldOf("parts").forGetter(PackMaterial::parts)
    ).apply(fields, PackMaterial::new));

    // Only old item snapshots stored mining speed percentages in the level field.
    PackMaterial upgradeSpeedPercent() {
        var speedup = Identifier.parse("masterforge:speedup");
        if (traits.stream().noneMatch(t -> t.id().equals(speedup))) return this;
        var updated = traits.stream().map(t -> t.id().equals(speedup)
            ? new PackTrait(speedup, t.parts(), t.level() <= 30 ? 1 : 2) : t).toList();
        return new PackMaterial(ingredient, properties, updated, parts);
    }

    public java.util.stream.Stream<PackTrait> allTraits() {
        return traits.stream();
    }

    public static java.util.Optional<net.minecraft.core.Holder.Reference<PackMaterial>> find(
            net.minecraft.core.RegistryAccess registries, net.minecraft.world.item.ItemStack ingredient) {
        if (ingredient.isEmpty()) return java.util.Optional.empty();
        return definitions(registries)
            .filter(entry -> entry.value().ingredient().test(ingredient))
            .sorted(java.util.Comparator.<net.minecraft.core.Holder.Reference<PackMaterial>, Boolean>
                comparing(entry -> Material.legacy(entry.key().identifier()))
                .thenComparing(entry -> entry.key().identifier().toString()))
            .findFirst();
    }

    public static net.minecraft.core.Holder<PackMaterial> resolve(
            net.minecraft.core.RegistryAccess registries, Identifier id) {
        return registries.lookupOrThrow(KEY).getOrThrow(ResourceKey.create(KEY, id));
    }

    @net.neoforged.fml.common.EventBusSubscriber(modid = MasterForge.MOD_ID)
    public static final class ServerRegistries {
        @net.neoforged.bus.api.SubscribeEvent
        public static void start(net.neoforged.neoforge.event.server.ServerAboutToStartEvent event) {
            Material.server(event.getServer());
        }

        @net.neoforged.bus.api.SubscribeEvent
        public static void stop(net.neoforged.neoforge.event.server.ServerStoppedEvent event) {
            Material.server(null);
        }
    }

    public static void register(NewDatapackRegistryEvent event) {
        event.worldRegistry(KEY, CODEC, CODEC);
    }
}
