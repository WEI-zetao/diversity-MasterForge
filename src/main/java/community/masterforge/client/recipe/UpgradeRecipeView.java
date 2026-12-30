package community.masterforge.client.recipe;

import community.masterforge.registry.ModParts;
import community.masterforge.tool.*;
import community.masterforge.tool.ToolModifiers.Upgrade;
import community.masterforge.tool.ToolPartItem.Kind;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.CraftingInput;

/** Real station previews shared by the handbook and optional recipe viewers. */
public record UpgradeRecipeView(ItemStack equipment, List<ItemStack> materials, ItemStack result) {
    public static List<UpgradeRecipeView> examples(Upgrade upgrade) {
        var variants = new ArrayList<UpgradeRecipeView>();
        for (var type : ToolType.values()) {
            if (!upgrade.supports(type)) continue;
            var tool = ToolStacks.createTool(type.composition(Material.IRON, Material.WOOD, Material.WOOD), type);
            add(variants, upgrade, tool);
        }
        for (int slot = 0; slot < ModularArmor.CORES.size(); slot++) {
            var armor = ModularArmor.assembleAtStation(CraftingInput.of(3, 1, armorParts(slot)), slot);
            if (armor.getItem() instanceof ModularArmor && upgrade.supports(armor))
                add(variants, upgrade, armor);
        }
        return List.copyOf(variants);
    }

    public static List<UpgradeRecipeView> embossments() {
        var donors = new ArrayList<List<UpgradeRecipeView>>();
        for (var reagents : materials(ModifierRecipe.get("embossment"))) {
            for(ToolType type : ToolType.values()) {
                var variants = new ArrayList<UpgradeRecipeView>();
                donors.add(variants);
                var base = type.composition(Material.IRON, Material.WOOD, Material.WOOD);
                var standard = ToolStacks.createTool(base, type);
                for(var kind : new java.util.LinkedHashSet<>(type.parts())) {
                    for(var material : kind.materials()) {
                        // Keep iron and wood donors searchable by swapping the sample tool's materials.
                        var tool = standard;
                        if (base.contains(material)) {
                            var alternate = type.composition(Material.STONE, Material.BONE, Material.BONE);
                            if (alternate.contains(material)) continue;
                            tool = ToolStacks.createTool(alternate, type);
                        }
                        var donor = ModParts.part(material, kind);
                        var inputs = new ArrayList<>(List.of(tool, donor));
                        inputs.addAll(reagents);
                        var result = Embossment.assemble(CraftingInput.of(inputs.size(), 1, inputs));
                        if (!result.isEmpty()) variants.add(new UpgradeRecipeView(tool,
                            List.copyOf(inputs.subList(1, inputs.size())), result));
                    }
                }
            }
        }
        // Interleave tool types so long material lists do not monopolize the rotation.
        var embossments = new ArrayList<UpgradeRecipeView>();
        int longest = donors.stream().mapToInt(List::size).max().orElse(0);
        for (int i = 0; i < longest; i++) {
            for (var variants : donors) if (i < variants.size()) embossments.add(variants.get(i));
        }
        return List.copyOf(embossments);
    }

    public static List<UpgradeRecipeView> fortifications() {
        var recipe = ModifierRecipe.get("fortify");
        var views = new ArrayList<UpgradeRecipeView>();
        for (var reagents : materials(recipe)) {
            for (var material : Kind.REPAIR_KIT.materials()) {
                for (var type : ToolType.values()) {
                    if (!recipe.supports(type)) continue;
                    var tool = ToolStacks.createTool(type.composition(Material.WOOD, Material.WOOD, Material.WOOD), type);
                    var inputs = new ArrayList<>(List.of(tool, ModParts.part(material, Kind.REPAIR_KIT)));
                    inputs.addAll(reagents);
                    var result = ToolModifiers.assemble(CraftingInput.of(inputs.size(), 1, inputs));
                    if (!result.isEmpty()) views.add(new UpgradeRecipeView(tool,
                        List.copyOf(inputs.subList(1, inputs.size())), result));
                }
            }
        }
        return List.copyOf(views);
    }

    public static List<ItemStack> armorParts(int slot) {
        return ModularArmor.parts(slot).stream().map(kind ->
            ModParts.part(kind.defaultMaterial(kind == Kind.ARMOR_TRIM ? Material.WOOD : Material.IRON), kind)).toList();
    }

    private static void add(List<UpgradeRecipeView> variants, Upgrade upgrade, ItemStack gear) {
        for (var materials : materials(upgrade.recipe())) preview(variants, upgrade, gear, materials);
    }

    public static List<List<ItemStack>> materials(ModifierRecipe recipe) {
        var result = new ArrayList<List<ItemStack>>();
        for (var variant : recipe.variants()) {
            var inputs = variant.inputs().stream().map(i -> community.masterforge.IngredientItems.stream(i)
                .map(ItemStack::new).toList()).toList();
            if (inputs.stream().anyMatch(List::isEmpty)) continue;
            int size = inputs.stream().mapToInt(List::size).max().orElse(0);
            for (int i = 0; i < size; i++) {
                int index = i;
                result.add(inputs.stream().map(options -> options.get(index % options.size())).toList());
            }
        }
        return result;
    }

    private static void preview(List<UpgradeRecipeView> variants, Upgrade upgrade, ItemStack gear, List<ItemStack> materials) {
        var inputs = new ArrayList<ItemStack>();
        inputs.add(gear);
        inputs.addAll(materials);
        var input = CraftingInput.of(inputs.size(), 1, inputs);
        var output = gear.getItem() instanceof ModularTool ? ToolModifiers.assemble(input)
            : ModularArmor.applyArmorUpgrade(input);
        if (!output.isEmpty() && ToolModifiers.of(output).points(upgrade) > 0)
            variants.add(new UpgradeRecipeView(gear, materials, output));
    }
}
