package community.masterforge.tool;

import community.masterforge.registry.ModDataComponents;
import com.mojang.serialization.Codec;
import com.mojang.serialization.DataResult;
import java.util.EnumMap;
import java.util.Map;
import net.minecraft.util.StringRepresentable;
import java.util.function.Consumer;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemInstance;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.ToolMaterial;
import net.minecraft.world.item.crafting.CraftingInput;

/** Only progress installed by recipes. Use TraitLevels.of for gameplay effects. */
public record ToolModifiers(Map<Upgrade, Integer> progress) {
    public ToolModifiers {
        var active = new EnumMap<Upgrade, Integer>(Upgrade.class);
        progress.forEach((upgrade, points) -> {
            if(points > 0) active.put(upgrade, points);
        });
        progress = Map.copyOf(active);
    }

    public static final ToolModifiers EMPTY = new ToolModifiers(Map.of());
    public static final Codec<ToolModifiers> CODEC = Codec.unboundedMap(
        StringRepresentable.fromEnum(Upgrade::values), Codec.INT
    ).comapFlatMap(values -> {
        for(var entry : values.entrySet()) {
            if(entry.getValue() < 0) {
                return DataResult.error(() -> "Invalid progress for " + entry.getKey().id);
            }
        }
        return DataResult.success(new ToolModifiers(values));
    }, ToolModifiers::progress);

    public enum Upgrade implements StringRepresentable, TraitRegistry.Definition {
        DIAMOND("diamond"),
        EMERALD("emerald"),
        NETHERITE("netherite"),
        HASTE("haste"),
        SHARPNESS("sharpness"),
        REINFORCED("reinforced"),
        FIERY("fiery"),
        WEBBED("webbed"),
        SHULKING("shulking"),
        KNOCKBACK("knockback"),
        NECROTIC("necrotic"),
        LUCK("luck"),
        SILKTOUCH("silktouch"),
        MENDING_MOSS("mending_moss"),
        BANE("bane_of_arthopods"),
        SMITE("smite"),
        BEHEADING("beheading"),
        GLOWING("glowing"),
        SOULBOUND("soulbound"),
        BLASTING("blasting"),
        FINS("fins"),
        HARVEST_WIDTH("harvestwidth"),
        HARVEST_HEIGHT("harvestheight"),
        HIGH_STEP("high_step"),
        FALL_CUSHION("fall_cushion"),
        NIGHT_VISION("night_vision"),
        RESPIRATION("respiration"),
        AQUA_AFFINITY("aqua_affinity"),
        DEPTH_STRIDER("depth_strider"),
        SWIFTNESS("swiftness"),
        PROTECTION("protection"),
        FIRE_PROTECTION("fire_protection"),
        BLAST_PROTECTION("blast_protection"),
        PROJECTILE_PROTECTION("projectile_protection"),
        FROST_WALKER("frost_walker"),
        SOCKET("socket"),
        ABILITY("ability"),
        OCEAN("ocean"),
        CREATIVE("creative");

        public final String id;
        Upgrade(String id) { this.id = id; }

        @Override public String getSerializedName() { return id; }
        public ModifierRecipe recipe() { return ModifierRecipe.get(id); }
        public int perLevel() { return recipe().perLevel(); }
        public int levels() { return recipe().maxLevel(); }
        public int maximum() { return fullPoints(levels()); }
        public int slots(int points) { return recipe().cost("upgrade", points); }
        public int abilitySlots(int points) { return recipe().cost("ability", points); }
        public int level(int points) { return recipe().level(points); }
        int fullPoints(int rank) { return recipe().fullPoints(rank); }

        @Override public GuideTrait guideTrait(int level) { return guideTrait().withLevel(level); }

        public GuideTrait guideTrait() {
            return new GuideTrait(Component.translatable("modifier.masterforge." + id),
                Component.translatable("book.masterforge.upgrade." + id), GuideTrait.defaultColor(id));
        }

        public boolean supports(ToolType type) { return recipe().supports(type); }
        public boolean supports(ItemInstance stack) { return recipe().supports(stack); }
    }

    public static ToolModifiers of(ItemInstance stack) {
        return stack.getOrDefault(ModDataComponents.MODIFIERS.get(), EMPTY);
    }

    public static int capacity(ToolComposition composition) {
        int writable = PackTrait.of(composition, ToolPartItem.Kind.HEAD).filter(t -> t.id().getPath().equals("writable"))
            .mapToInt(PackTrait::level).sum();
        return 3 + writable + enhancedSlots(composition);
    }

    public int points(Upgrade upgrade) { return progress.getOrDefault(upgrade, 0); }

    public int used() {
        int used = 0;
        for(var entry : progress.entrySet()) used += entry.getKey().slots(entry.getValue());
        return used;
    }

    ToolModifiers with(Upgrade upgrade, int points) {
        var next = new EnumMap<Upgrade, Integer>(Upgrade.class);
        next.putAll(progress);
        next.put(upgrade, points);
        return new ToolModifiers(next);
    }

    public static ItemStack assemble(CraftingInput input) {
        return assemble(input, ignored -> {});
    }

    public static ItemStack assemble(CraftingInput input, Consumer<Component> warning) {
        ItemStack fortified = fortify(input);
        if(!fortified.isEmpty()) return fortified;
        ItemStack tool = ItemStack.EMPTY;
        var materials = new java.util.ArrayList<ItemStack>();
        for (var stack : input.items()) {
            if (stack.isEmpty()) continue;
            if (stack.getItem() instanceof ModularTool) {
                if (!tool.isEmpty() || stack.getCount() != 1) return ItemStack.EMPTY;
                tool = stack;
            } else materials.add(stack);
        }
        if (!(tool.getItem() instanceof ModularTool)) return ItemStack.EMPTY;
        var equipment = tool;
        var added = ModifierRecipe.match(materials, u -> u.supports(equipment));
        if (added.isEmpty()) return ItemStack.EMPTY;
        var composition = tool.get(ModDataComponents.COMPOSITION.get());
        if(composition == null) return ItemStack.EMPTY;
        var old = of(tool);
        var inherent = TraitLevels.resolve(tool, composition, EMPTY);
        var updated = new EnumMap<Upgrade, Integer>(Upgrade.class);
        updated.putAll(old.progress);
        for (var entry : added.entrySet()) {
            Upgrade upgrade = entry.getKey();
            int limit = upgrade.fullPoints(upgrade.levels() - inherent.rank(upgrade.id));
            if (old.points(upgrade) > limit - entry.getValue()) return ItemStack.EMPTY;
            updated.put(upgrade, old.points(upgrade) + entry.getValue());
        }
        var next = new ToolModifiers(updated);
        next.checkRoom(tool, composition, warning);
        if(!next.fits(tool, composition)
            || TraitLevels.forParts(tool, composition).rank("autosmelt") > 0 && hasSilkTouch(tool)) return ItemStack.EMPTY;
        ItemStack result = tool.copy();
        result.set(ModDataComponents.MODIFIERS.get(), next);
        ToolStacks.applyComposition(result, composition);
        return result;
    }

    private static ItemStack fortify(CraftingInput input) {
        ItemStack tool = ItemStack.EMPTY;
        Material material = null;
        var recipe = ModifierRecipe.get("fortify");
        var materials = new java.util.ArrayList<ItemStack>();
        for(ItemStack stack : input.items()) {
            if(stack.isEmpty()) continue;
            if(stack.getItem() instanceof ModularTool && recipe.supports(stack) && stack.getCount() == 1 && tool.isEmpty()) {
                tool = stack;
            } else if(stack.getItem() instanceof ToolPartItem part && part.kind == ToolPartItem.Kind.REPAIR_KIT && recipe.acceptsPart(stack) && material == null) {
                material = ToolPartItem.materialOf(stack, part.material);
                if (!part.kind.supports(material)) return ItemStack.EMPTY;
            } else materials.add(stack);
        }
        if(!recipe.accepts(materials) || material == null || tool.isEmpty() || tool.get(ModDataComponents.FORTIFIED_MATERIAL.get()) == material) return ItemStack.EMPTY;
        var composition = tool.get(ModDataComponents.COMPOSITION.get());
        if(composition == null || harvestRank(material.harvestMaterial()) <= harvestRank(harvestLevel(tool, composition))) {
            return ItemStack.EMPTY;
        }
        ItemStack result = tool.copy();
        result.set(ModDataComponents.FORTIFIED_MATERIAL.get(), material);
        if (!of(result).fits(result, composition, tool)) return ItemStack.EMPTY;
        ToolStacks.applyComposition(result, composition);
        return result;
    }

    public static int harvestRank(ToolMaterial material) {
        if(material == ToolMaterial.NETHERITE) return 4;
        if(material == ToolMaterial.DIAMOND) return 3;
        if(material == ToolMaterial.IRON) return 2;
        return material == ToolMaterial.STONE ? 1 : 0;
    }

    public static ToolMaterial harvestLevel(ItemStack stack, ToolComposition composition) {
        return harvestLevel(stack, composition.head());
    }

    public static ToolMaterial harvestLevel(ItemStack stack, Material head) {
        var base = TraitLevels.of(stack).harvest(head.harvestMaterial());
        var fortified = stack.get(ModDataComponents.FORTIFIED_MATERIAL.get());
        return fortified != null && harvestRank(fortified.harvestMaterial()) > harvestRank(base) ? fortified.harvestMaterial() : base;
    }

    void checkRoom(ItemStack stack, ToolComposition parts, Consumer<Component> warning) {
        var old = of(stack);
        var traits = TraitLevels.resolve(stack, parts, this);
        int total = totalSlots(stack, parts, traits);
        int free = total - old.used() - specialCost(stack, "upgrade");
        int abilities = Math.max(0, baseAbilities(stack, traits) - old.usedAbilities() - specialCost(stack, "ability"));
        if(used() - old.used() > free)
            warning.accept(Component.translatable("gui.masterforge.need_upgrade",used()-old.used(),Math.max(0,free)));
        else if(usedAbilities()-old.usedAbilities()>abilities)
            warning.accept(Component.translatable("gui.masterforge.need_ability",usedAbilities()-old.usedAbilities(),abilities));
    }

    public boolean fits(ToolComposition composition) {
        return fits(ItemStack.EMPTY, composition);
    }

    public boolean fits(ItemStack stack, ToolComposition composition) {
        return fits(stack, composition, stack);
    }

    private static int specialCost(ItemStack stack, String slot) {
        return (stack.has(ModDataComponents.EMBOSSMENT.get()) ? ModifierRecipe.get("embossment").cost(slot, 1) : 0)
            + (stack.has(ModDataComponents.FORTIFIED_MATERIAL.get()) ? ModifierRecipe.get("fortify").cost(slot, 1) : 0);
    }

    boolean fits(ItemStack stack, ToolComposition composition, ItemStack previous) {
        var traits = TraitLevels.resolve(stack, composition, this);
        int existing = of(previous).usedAbilities() + specialCost(previous, "ability");
        return used() + specialCost(stack, "upgrade") <= totalSlots(stack, composition, traits)
            && usedAbilities() + specialCost(stack, "ability") <= Math.max(baseAbilities(stack, traits), existing)
            && traits.compatible(stack);
    }

    static boolean hasSilkTouch(ItemStack tool) {
        return tool.getTagEnchantments().keySet().stream().anyMatch(e -> e.is(net.minecraft.world.item.enchantment.Enchantments.SILK_TOUCH))
            && !tool.getOrDefault(ModDataComponents.SPONGE_SILK_TOUCH.get(), false);
    }

    static void rewardLuck(ItemStack tool, net.minecraft.util.RandomSource random, int attempts) {
        var modifiers = of(tool);
        int points = modifiers.points(Upgrade.LUCK);
        if(points <= 0) return;
        int start = points;
        int innate = TraitLevels.of(tool).rank("luck") - Upgrade.LUCK.level(points);
        int maximum = Upgrade.LUCK.fullPoints(Upgrade.LUCK.levels() - innate);
        for(int i = 0; i < attempts && points < maximum; i++) {
            if(random.nextFloat() < 0.03F) points++;
        }
        if(points != start) tool.set(ModDataComponents.MODIFIERS.get(), modifiers.with(Upgrade.LUCK, points));
    }

    private static ToolDefinition.Slots baseSlots(ItemStack stack) {
        if (stack.getItem() instanceof ModularEquipment item) return item.definition().modifierSlots();
        return new ToolDefinition.Slots(3, 1);
    }

    private static int totalSlots(ItemStack stack, ToolComposition composition, TraitLevels traits) {
        int base = baseSlots(stack).upgrades();
        return base + traits.rank("writable") + enhancedSlots(composition)
            + traits.strength(Upgrade.CREATIVE) + traits.strength(Upgrade.SOCKET);
    }

    private static int enhancedSlots(ToolComposition composition) {
        return java.util.stream.Stream.concat(
            java.util.stream.Stream.of(composition.head(), composition.handle(), composition.binding()),
            composition.fourth().stream()).distinct().mapToInt(Material::extraUpgradeSlots).sum();
    }


    private int usedAbilities() {
        return progress.entrySet().stream().mapToInt(entry -> entry.getKey().abilitySlots(entry.getValue())).sum();
    }

    private static int baseAbilities(ItemStack stack, TraitLevels traits) {
        return baseSlots(stack).abilities() + traits.strength(Upgrade.ABILITY);
    }

    public Component abilitySlots(ItemStack stack) {
        int used = usedAbilities() + specialCost(stack, "ability");
        int total = Math.max(baseAbilities(stack, TraitLevels.of(stack)), used);
        return Component.translatable("tooltip.masterforge.ability_slots", total - used, total);
    }

    public Component slots(ItemStack stack, ToolComposition composition) {
        int total = totalSlots(stack, composition, TraitLevels.of(stack));
        return Component.translatable("tooltip.masterforge.modifier_slots", total - used() - specialCost(stack, "upgrade"), total);
    }

}
