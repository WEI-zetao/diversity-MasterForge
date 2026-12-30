package community.masterforge.tool;

import net.minecraft.resources.Identifier;
import net.minecraft.core.RegistryAccess;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.MinecraftServer;
import community.masterforge.registry.ModFluids.Metal;
import community.masterforge.IngredientItems;
import com.mojang.serialization.Codec;
import net.minecraft.util.StringRepresentable;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.ToolMaterial;

public final class Material implements StringRepresentable {
    public static final Material WOOD = new Material("wood");
    public static final Material STONE = new Material("stone");
    public static final Material FLINT = new Material("flint");
    public static final Material BONE = new Material("bone");
    public static final Material IRON = new Material("iron");
    public static final Material CACTUS = new Material("cactus");
    public static final Material PAPER = new Material("paper");
    public static final Material SPONGE = new Material("sponge");
    public static final Material COPPER = new Material("copper");
    public static final Material BRONZE = new Material("bronze");
    public static final Material OBSIDIAN = new Material("obsidian");
    public static final Material PRISMARINE = new Material("prismarine");
    public static final Material NETHERRACK = new Material("netherrack");
    public static final Material ENDSTONE = new Material("endstone");
    public static final Material SLIME = new Material("slime");
    public static final Material BLUESLIME = new Material("blueslime");
    public static final Material MAGMASLIME = new Material("magmaslime");
    public static final Material FIREWOOD = new Material("firewood");
    public static final Material COBALT = new Material("cobalt");
    public static final Material MANYULLYN = new Material("manyullyn");
    public static final Material PIGIRON = new Material("pigiron");
    public static final Material KNIGHTSLIME = new Material("knightslime");
    public static final Material STRING = new Material("string");
    public static final Material FEATHER = new Material("feather");
    public static final Material VINE = new Material("vine");
    public static final Material LEAF = new Material("leaf");
    public static final Material SLIMEVINE_BLUE = new Material("slimevine_blue");
    public static final Material SLIMEVINE_PURPLE = new Material("slimevine_purple");
    public static final Material SLIMELEAF_BLUE = new Material("slimeleaf_blue");
    public static final Material SLIMELEAF_ORANGE = new Material("slimeleaf_orange");
    public static final Material SLIMELEAF_PURPLE = new Material("slimeleaf_purple");
    public static final Material BLAZE = new Material("blaze");
    public static final Material REED = new Material("reed");
    public static final Material ICE = new Material("ice");
    public static final Material END_ROD = new Material("end_rod");

    private static final Material[] BUILTINS = { WOOD, STONE, FLINT, BONE, IRON, CACTUS, PAPER, SPONGE, COPPER, BRONZE, OBSIDIAN, PRISMARINE, NETHERRACK, ENDSTONE, SLIME, BLUESLIME, MAGMASLIME, FIREWOOD, COBALT, MANYULLYN, PIGIRON, KNIGHTSLIME, STRING, FEATHER, VINE, LEAF, SLIMEVINE_BLUE, SLIMEVINE_PURPLE, SLIMELEAF_BLUE, SLIMELEAF_ORANGE, SLIMELEAF_PURPLE, BLAZE, REED, ICE, END_ROD };
    public static Material[] available() {
        var access = registries();
        if (access != null && access.lookup(PackMaterial.KEY).isPresent())
            return java.util.Arrays.stream(BUILTINS).filter(m -> m.data() != null).toArray(Material[]::new);
        if (Metal.BRONZE.hasIngotCast()) return values();
        return java.util.Arrays.stream(BUILTINS).filter(m -> m != BRONZE).toArray(Material[]::new);
    }

    public static java.util.List<Material> available(net.minecraft.core.HolderLookup.Provider registries) {
        if (registries == null || registries.lookup(PackMaterial.KEY).isEmpty())
            return java.util.List.of(available());
        return PackMaterial.definitions(registries)
            .map(entry -> fromPack(entry.key().identifier(), entry.value()))
            .sorted(java.util.Comparator.comparingInt((Material m) -> m.fromPack() ? BUILTINS.length : java.util.Arrays.asList(BUILTINS).indexOf(m))
                .thenComparing(m -> m.id))
            .toList();
    }

    public static Material[] values() { return BUILTINS.clone(); }

    private record Definition(net.minecraft.resources.Identifier id, PackMaterial material) {
        private static final Codec<Definition> CODEC = com.mojang.serialization.codecs.RecordCodecBuilder.create(fields -> fields.group(
            net.minecraft.resources.Identifier.CODEC.fieldOf("id").forGetter(Definition::id),
            Codec.lazyInitialized(() -> PackMaterial.CODEC).fieldOf("definition").forGetter(Definition::material),
            Codec.BOOL.optionalFieldOf("speed_is_level", false).forGetter(snapshot -> true)
        ).apply(fields, (id, data, ranked) -> new Definition(id, ranked ? data : data.upgradeSpeedPercent())));
    }

    static final Codec<Material> BUILTIN_CODEC = Codec.STRING.comapFlatMap(
        id -> java.util.Arrays.stream(BUILTINS).filter(material -> material.id.equals(id)).findFirst()
            .map(com.mojang.serialization.DataResult::success)
            .orElseGet(() -> com.mojang.serialization.DataResult.error(() -> "Unknown material " + id)),
        material -> material.id);
    public static final Codec<Material> CODEC = Codec.either(BUILTIN_CODEC, Definition.CODEC).xmap(
        either -> either.map(material -> material, definition -> fromPack(definition.id(), definition.material())),
        material -> material.definition == null ? com.mojang.datafixers.util.Either.left(material)
            : com.mojang.datafixers.util.Either.right(material.definition));

    // Keep canonical handles for saved item IDs, static part registration and native effects.
    // Numeric properties always come from the current world's synchronized registry.
    private static volatile RegistryAccess client;
    private static volatile MinecraftServer server;
    static void server(MinecraftServer current) { server = current; }
    public static void clientRegistries(RegistryAccess registries) { client = registries; }

    static RegistryAccess registries() {
        var current = server;
        return current != null && (current.isDedicatedServer() || current.isSameThread()) ? current.registryAccess() : client;
    }

    public final String id;
    private final Definition definition;
    private final ResourceKey<PackMaterial> key;
    private volatile PackMaterial.Properties bundledProperties;
    private java.util.List<PackTrait> bundledTraits;
    private java.util.Set<ToolPartItem.Kind> bundledParts;
    private java.util.Set<ToolPartItem.Kind> legacyParts;

    private Material(String id) { this(id, null); }

    private Material(String id, Definition definition) {
        this.id = id;
        this.definition = definition;
        this.key = ResourceKey.create(PackMaterial.KEY, definition == null
            ? Identifier.fromNamespaceAndPath("masterforge", id) : definition.id());
    }

    private static final java.util.Map<Identifier, Material> HANDLES = java.util.Arrays.stream(BUILTINS)
        .collect(java.util.stream.Collectors.toUnmodifiableMap(m -> m.key.identifier(), m -> m));

    static boolean legacy(Identifier id) { return HANDLES.containsKey(id); }

    private PackMaterial data() {
        return definition == null ? registered() : definition.material();
    }

    private PackMaterial registered() {
        var access = registries();
        if (access == null) return null;
        return access.lookup(PackMaterial.KEY).flatMap(registry -> registry.get(key))
            .map(net.minecraft.core.Holder::value).orElse(null);
    }

    // Static item registration and menu previews can run before any world exists.
    private PackMaterial.Properties properties() {
        var data = data();
        if (data != null) return data.properties();
        return defaults();
    }

    private PackMaterial.Properties defaults() {
        if (bundledProperties == null) {
            String path = "/data/masterforge/masterforge/tool_material/" + id + ".json";
            try (var stream = Material.class.getResourceAsStream(path)) {
                if (stream == null) throw new IllegalStateException("Missing " + path);
                var json = com.google.gson.JsonParser.parseReader(new java.io.InputStreamReader(stream,
                    java.nio.charset.StandardCharsets.UTF_8));
                var ops = com.mojang.serialization.JsonOps.INSTANCE;
                bundledParts = PackMaterial.PARTS.parse(ops, json.getAsJsonObject().get("parts")).getOrThrow();
                var legacy = json.getAsJsonObject().get("legacy_parts");
                legacyParts = legacy == null ? java.util.Set.of() : PackMaterial.PARTS.parse(ops, legacy).getOrThrow();
                var traits = json.getAsJsonObject().get("traits");
                bundledTraits = traits == null ? java.util.List.of() : PackTrait.CODEC.listOf()
                    .parse(com.mojang.serialization.JsonOps.INSTANCE, traits).getOrThrow();
                bundledProperties = PackMaterial.Properties.CODEC.codec()
                    .parse(com.mojang.serialization.JsonOps.INSTANCE, json).getOrThrow();
            } catch (java.io.IOException e) {
                throw new java.io.UncheckedIOException(e);
            }
        }
        return bundledProperties;
    }

    public int headDurability() { return properties().headDurability(); }
    public float speed() { return properties().speed(); }
    public float attack() { return properties().attack(); }
    public float handleMultiplier() { return properties().handleMultiplier(); }
    public int handleDurability() { return properties().handleDurability(); }
    public int extraDurability() { return properties().extraDurability(); }
    public int color() { return properties().color(); }
    public boolean castOnly() { return properties().castOnly(); }
    public PartStats stats() { return properties().stats(); }
    public int limbDurability() { return stats().limbDurability().orElse(headDurability()); }
    public PackMaterial.ArmorStats armorStats() { return properties().armor(); }
    public Material base() { return definition == null ? this : properties().base().orElse(this); }

    public ToolMaterial harvestMaterial() {
        var level = properties().harvestLevel();
        if (level.isEmpty() && base() != this) return base().harvestMaterial();
        return switch (level.orElse("wood")) {
            case "stone" -> ToolMaterial.STONE;
            case "iron" -> ToolMaterial.IRON;
            case "diamond" -> ToolMaterial.DIAMOND;
            case "netherite" -> ToolMaterial.NETHERITE;
            default -> ToolMaterial.WOOD;
        };
    }

    PackMaterial.Projectile projectile() {
        return properties().projectile().orElseGet(() -> base() != this ? base().projectile() : PackMaterial.Projectile.DEFAULT);
    }

    public java.util.stream.Stream<PackTrait> packTraits() {
        var data = data();
        if (data != null) return data.allTraits();
        if (registries() != null) return java.util.stream.Stream.empty();
        properties();
        return bundledTraits.stream();
    }

    public net.minecraft.network.chat.Component displayName() {
        if (definition == null) return net.minecraft.network.chat.Component.translatable("material.masterforge." + id);
        var key = definition.id();
        var path = key.getPath();
        var fallback = path.substring(path.lastIndexOf('/') + 1).replace('_', ' ');
        var ingredientName = IngredientItems.stream(definition.material().ingredient())
            .map(item -> new net.minecraft.world.item.ItemStack(item.value()).getHoverName())
            .findFirst();
        return net.minecraft.network.chat.Component.translatableWithFallback(
            "material." + key.getNamespace() + "." + path.replace('/', '.'),
            ingredientName.map(ignored -> "%s").orElse(fallback),
            ingredientName.orElse(net.minecraft.network.chat.Component.literal(fallback)));
    }

    public net.minecraft.network.chat.Component coloredName() {
        return displayName().copy().withColor(color());
    }

    int extraUpgradeSlots() { return properties().extraUpgradeSlots(); }

    public boolean fromPack() { return definition != null; }

    public static Material fromPack(net.minecraft.resources.Identifier id, PackMaterial data) {
        var handle = HANDLES.get(id);
        if (handle != null) return handle;
        return new Material(id.toString(), new Definition(id, data));
    }

    public int stockUnits(ItemStack stack) {
        if (this == BONE && stack.is(Items.BONE_MEAL) || this == PRISMARINE && stack.is(Items.PRISMARINE_SHARD)) return 1;
        return properties().unitsPerItem();
    }

    @Override public boolean equals(Object other) { return other instanceof Material material && id.equals(material.id); }
    @Override public int hashCode() { return id.hashCode(); }

    // Static IDs are fixed before a world loads. Eligibility is evaluated separately.
    public boolean hasStaticPart(ToolPartItem.Kind kind) {
        if (fromPack()) return false;
        defaults();
        return bundledParts.contains(kind) || legacyParts.contains(kind);
    }

    boolean supports(ToolPartItem.Kind kind) {
        // A saved part can carry older stat snapshots. New crafts follow the current whitelist.
        var data = registered();
        if (data == null && definition != null) data = definition.material();
        if (data != null && data.parts().isPresent()) return data.parts().get().contains(kind);
        // Compatibility for pre-whitelist material definitions and saved component snapshots.
        if (data != null && kind == ToolPartItem.Kind.BOW_LIMB && data.properties().bowLimb().isPresent())
            return data.properties().bowLimb().get();
        if (fromPack()) return data.properties().base().map(base -> base.supports(kind)).orElse(false);
        if (data == null && registries() != null) return false;
        defaults();
        return bundledParts.contains(kind);
    }

    public boolean structural() { return supports(ToolPartItem.Kind.HEAD); }

    public boolean acceptsRepairMaterial(ItemStack stack) {
        var data = data();
        return data != null && data.ingredient().test(stack);
    }

    public java.util.stream.Stream<ItemStack> ingredients() {
        var data = data();
        return data == null ? java.util.stream.Stream.empty() : IngredientItems.stream(data.ingredient()).map(ItemStack::new);
    }

    @Override
    public String getSerializedName() { return id; }
}
