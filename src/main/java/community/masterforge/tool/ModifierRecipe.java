package community.masterforge.tool;

import community.masterforge.registry.ModRecipes;
import community.masterforge.tool.ToolModifiers.Upgrade;
import com.mojang.serialization.Codec;
import com.mojang.serialization.DataResult;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import java.util.*;
import java.util.function.Predicate;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.resources.Identifier;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.tags.TagKey;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemInstance;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.*;
import net.minecraft.world.level.Level;
import net.neoforged.neoforge.server.ServerLifecycleHooks;

/** One station recipe per effect. Variants are alternative, unordered bundles of inputs. */
public record ModifierRecipe(Identifier result, List<TagKey<Item>> targets, Optional<TagKey<Item>> part,
        int maxLevel, int perLevel,
        int increment, boolean requireFull, String slot, int count, boolean once, List<Variant> variants)
        implements Recipe<CraftingInput> {
    public record Variant(List<Ingredient> inputs, int points) {
        static final Codec<Variant> CODEC = RecordCodecBuilder.create(f -> f.group(
            Ingredient.CODEC.listOf(1, 5).fieldOf("inputs").forGetter(Variant::inputs),
            Codec.intRange(1, 1000000).fieldOf("points").forGetter(Variant::points)
        ).apply(f, Variant::new));

        // Try all assignments so a broad tag cannot steal the only match for a narrower input.
        boolean assign(List<ItemStack> items, int index, int mask, java.util.function.IntPredicate done) {
            if (index == inputs.size()) return done.test(mask);
            for (int i = 0; i < items.size(); i++) {
                if ((mask & (1 << i)) != 0 && inputs.get(index).test(items.get(i))
                        && assign(items, index + 1, mask ^ (1 << i), done)) return true;
            }
            return false;
        }
    }

    public static final MapCodec<ModifierRecipe> CODEC = RecordCodecBuilder.<ModifierRecipe>mapCodec(f -> f.group(
        Identifier.CODEC.fieldOf("result").forGetter(ModifierRecipe::result),
        TagKey.hashedCodec(Registries.ITEM).listOf(1, 128).fieldOf("targets").forGetter(ModifierRecipe::targets),
        TagKey.hashedCodec(Registries.ITEM).optionalFieldOf("part").forGetter(ModifierRecipe::part),
        Codec.intRange(1, 100).fieldOf("max_level").forGetter(ModifierRecipe::maxLevel),
        Codec.intRange(1, 10000).fieldOf("per_level").forGetter(ModifierRecipe::perLevel),
        Codec.intRange(0, 10000).optionalFieldOf("increment", 0).forGetter(ModifierRecipe::increment),
        Codec.BOOL.optionalFieldOf("require_full", false).forGetter(ModifierRecipe::requireFull),
        Codec.STRING.fieldOf("slot").forGetter(ModifierRecipe::slot),
        Codec.intRange(1, 100).optionalFieldOf("slot_count", 1).forGetter(ModifierRecipe::count),
        Codec.BOOL.optionalFieldOf("once", false).forGetter(ModifierRecipe::once),
        Variant.CODEC.listOf(1, 64).fieldOf("variants").forGetter(ModifierRecipe::variants)
    ).apply(f, ModifierRecipe::new)).validate(r -> {
        boolean special = r.result.getNamespace().equals("masterforge")
            && Set.of("embossment", "fortify").contains(r.result.getPath());
        if (!special && TraitRegistry.upgrade(r.result) == null)
            return DataResult.error(() -> "Unknown modifier " + r.result);
        if (special != r.part.isPresent())
            return DataResult.error(() -> "Only part transfers require a part tag");
        if (!Set.of("none", "ability", "upgrade").contains(r.slot))
            return DataResult.error(() -> "Invalid modifier slot " + r.slot);
        if (special && (r.maxLevel != 1 || r.perLevel != 1 || r.variants.stream()
                .anyMatch(v -> v.inputs.size() > 4 || v.points != 1)))
            return DataResult.error(() -> "Part transfers require one level and up to four reagents");
        return DataResult.success(r);
    });
    public static final StreamCodec<RegistryFriendlyByteBuf, ModifierRecipe> STREAM_CODEC =
        ByteBufCodecs.fromCodecWithRegistries(CODEC.codec());

    private static final ModifierRecipe MISSING = new ModifierRecipe(Identifier.fromNamespaceAndPath("masterforge", "missing"),
        List.of(), Optional.empty(), 1, 1, 0, false, "none", 1, false, List.of());
    private static volatile Map<String, ModifierRecipe> client = Map.of();
    private static RecipeMap serverSource;
    private static Map<String, ModifierRecipe> server = Map.of();

    private static Map<String, ModifierRecipe> index(RecipeMap recipes) {
        var result = new LinkedHashMap<String, ModifierRecipe>();
        recipes.byType(ModRecipes.MODIFIER.type().get()).stream()
            .sorted(Comparator.comparing(h -> h.id().toString()))
            .forEach(h -> result.putIfAbsent(h.value().result.getPath(), h.value()));
        return Collections.unmodifiableMap(result);
    }

    public static void sync(RecipeMap recipes) { client = recipes == null ? Map.of() : index(recipes); }

    public static Map<String, ModifierRecipe> active() {
        var current = ServerLifecycleHooks.getCurrentServer();
        if (current == null || !current.isSameThread()) return client;
        var source = current.getRecipeManager().recipeMap();
        if (source != serverSource) {
            server = index(source);
            serverSource = source;
        }
        return server;
    }

    // Recompute cached equipment attributes after a pack changes progression or target rules.
    private record Version(Map<String, ModifierRecipe> rules, Object materials, Object tools, int value) {}
    private static final ThreadLocal<Version> LAST_VERSION = new ThreadLocal<>();
    static int statsVersion() {
        var rules = active();
        var last = LAST_VERSION.get();
        var access = Material.registries();
        var materials = access == null ? null : access.lookup(PackMaterial.KEY).orElse(null);
        var tools = access == null ? null : access.lookup(ToolDefinition.KEY).orElse(null);
        if (last != null && last.tools == tools && last.rules == rules && last.materials == materials) return last.value;
        int value = 4;
        for (var type : ToolType.values()) {
            // Enum identities are JVM-local. Hash the serialized definition for persisted stacks.
            var json = ToolDefinition.CODEC.encodeStart(com.mojang.serialization.JsonOps.INSTANCE, type.definition()).getOrThrow();
            value = 31 * value + json.hashCode();
        }
        for (int i = 0; i < ModularArmor.CORES.size(); i++) {
            var json = ArmorDefinition.CODEC.encodeStart(com.mojang.serialization.JsonOps.INSTANCE, ModularArmor.item(i).definition()).getOrThrow();
            value = 31 * value + json.hashCode();
        }
        if (materials != null) {
            for (var material : Material.values()) {
                var data = materials.getValue(Identifier.fromNamespaceAndPath("masterforge", material.id));
                if (data != null) value = 31 * value + Objects.hash(data.properties(), data.traits());
            }
        }
        for (var r : rules.values()) {
            value = 31 * value + Objects.hash(r.result, r.maxLevel, r.perLevel, r.increment, r.requireFull);
            for (var tag : r.targets) {
                for (var item : BuiltInRegistries.ITEM.getTagOrEmpty(tag))
                    value = 31 * value + BuiltInRegistries.ITEM.getKey(item.value()).hashCode();
            }
        }
        value = (value & 0x3fffffff) + 3;
        LAST_VERSION.set(new Version(rules, materials, tools, value));
        return value;
    }

    public static ModifierRecipe get(String id) { return active().getOrDefault(id, MISSING); }

    public boolean supports(ItemInstance equipment) {
        for (var tag : targets) if (equipment.typeHolder().is(tag)) return true;
        return false;
    }

    @SuppressWarnings("deprecation")
    public boolean supports(ToolType type) {
        var item = ToolStacks.toolItem(type).builtInRegistryHolder();
        for (var tag : targets) if (item.is(tag)) return true;
        return false;
    }

    boolean acceptsPart(ItemStack stack) {
        return part.isPresent() && stack.is(part.get());
    }

    public int fullPoints(int rank) {
        int n = Math.clamp(rank, 0, maxLevel);
        return n * perLevel + increment * n * (n - 1) / 2;
    }

    public int level(int points) {
        if (points <= 0) return 0;
        if (increment == 0) return Math.min(maxLevel, requireFull ? points / perLevel : Math.ceilDiv(points, perLevel));
        int n = 0;
        while (n < maxLevel && (requireFull ? points >= fullPoints(n + 1) : points > fullPoints(n))) n++;
        return n;
    }

    public int cost(String kind, int points) {
        return points <= 0 || !slot.equals(kind) ? 0 : count * (once ? 1 : Math.max(1, level(points)));
    }

    boolean accepts(List<ItemStack> items) {
        return variants.stream().anyMatch(v -> v.inputs.size() == items.size()
            && v.assign(items, 0, (1 << items.size()) - 1, mask -> mask == 0));
    }

    private record Choice(Upgrade upgrade, Variant variant) {}

    static Map<Upgrade, Integer> match(List<ItemStack> items, Predicate<Upgrade> supported) {
        if (items.isEmpty() || items.size() > 5) return Map.of();
        var choices = new ArrayList<Choice>();
        for (var upgrade : TraitRegistry.upgrades()) {
            if (!supported.test(upgrade)) continue;
            for (var variant : upgrade.recipe().variants)
                if (variant.inputs.size() <= items.size()) choices.add(new Choice(upgrade, variant));
        }
        choices.sort(Comparator.comparingInt((Choice c) -> c.variant.inputs.size()).reversed());
        var added = new EnumMap<Upgrade, Integer>(Upgrade.class);
        if (cover(items, (1 << items.size()) - 1, choices, added)) return added;
        return Map.of();
    }

    private static boolean cover(List<ItemStack> items, int mask, List<Choice> choices, Map<Upgrade, Integer> added) {
        if (mask == 0) return true;
        for (var choice : choices) {
            if (choice.variant.assign(items, 0, mask, rest -> (rest & Integer.lowestOneBit(mask)) == 0
                    && cover(items, rest, choices, added))) {
                added.merge(choice.upgrade, choice.variant.points, Integer::sum);
                return true;
            }
        }
        return false;
    }

    @Override public boolean matches(CraftingInput input, Level level) { return !assemble(input).isEmpty(); }
    @Override public ItemStack assemble(CraftingInput input) {
        if (result.getPath().equals("embossment")) return Embossment.assemble(input);
        var output = ToolModifiers.assemble(input);
        if (output.isEmpty()) output = ModularArmor.applyArmorUpgrade(input);
        if (output.isEmpty()) return output;
        var upgrade = TraitRegistry.upgrade(result);
        if (upgrade == null) {
            var component = community.masterforge.registry.ModDataComponents.FORTIFIED_MATERIAL.get();
            for (var stack : input.items())
                if (stack.getItem() == output.getItem() && output.has(component)
                        && output.get(component) != stack.get(component)) return output;
            return ItemStack.EMPTY;
        }
        for (var stack : input.items())
            if (stack.getItem() == output.getItem() && ToolModifiers.of(output).points(upgrade) > ToolModifiers.of(stack).points(upgrade))
                return output;
        return ItemStack.EMPTY;
    }
    @Override public boolean isSpecial() { return true; }
    @Override public boolean showNotification() { return false; }
    @Override public String group() { return ""; }
    @Override public RecipeSerializer<ModifierRecipe> getSerializer() { return ModRecipes.MODIFIER.serializer().get(); }
    @Override public RecipeType<ModifierRecipe> getType() { return ModRecipes.MODIFIER.type().get(); }
    @Override public PlacementInfo placementInfo() { return PlacementInfo.NOT_PLACEABLE; }
    @Override public RecipeBookCategory recipeBookCategory() { return RecipeBookCategories.CRAFTING_MISC; }
}
