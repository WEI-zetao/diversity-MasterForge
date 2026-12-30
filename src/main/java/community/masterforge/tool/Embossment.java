package community.masterforge.tool;

import community.masterforge.registry.ModDataComponents;
import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import java.util.List;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.CraftingInput;

/** A permanent additional part's traits, independent of the installed parts. */
public record Embossment(Material material, ToolPartItem.Kind part) {
    public static final Codec<Embossment> CODEC = RecordCodecBuilder.<Embossment>create(fields -> fields.group(
        Material.CODEC.fieldOf("material").forGetter(Embossment::material),
        ToolPartItem.Kind.CODEC.fieldOf("part").forGetter(Embossment::part)
    ).apply(fields, Embossment::new));

    public static List<Item> ingredients() {
        return ModifierRecipe.get("embossment").variants().stream().limit(1)
            .flatMap(v -> v.inputs().stream()).map(i -> community.masterforge.IngredientItems.stream(i)
                .findFirst().orElseThrow().value()).toList();
    }

    public static ItemStack assemble(CraftingInput input) {
        ItemStack tool = ItemStack.EMPTY;
        ToolPartItem donor = null;
        Material material = null;
        var recipe = ModifierRecipe.get("embossment");
        var reagents = new java.util.ArrayList<ItemStack>();
        for(ItemStack stack : input.items()) {
            if(stack.isEmpty()) continue;
            if(stack.getItem() instanceof ModularTool) {
                if(stack.getCount() != 1 || !tool.isEmpty() || stack.has(ModDataComponents.EMBOSSMENT.get())) return ItemStack.EMPTY;
                tool = stack;
            } else if(stack.getItem() instanceof ToolPartItem part) {
                if(donor != null || !recipe.acceptsPart(stack)) return ItemStack.EMPTY;
                donor = part;
                material = ToolPartItem.materialOf(stack, part.material);
            } else {
                reagents.add(stack);
            }
        }
        if(!recipe.accepts(reagents) || donor == null || !(tool.getItem() instanceof ModularTool modular)
            || !recipe.supports(tool) || !modular.type.parts().contains(donor.kind) || !donor.kind.supports(material)) return ItemStack.EMPTY;
        var composition = tool.get(ModDataComponents.COMPOSITION.get());
        if(composition == null) return ItemStack.EMPTY;
        var result = tool.copy();
        result.set(ModDataComponents.EMBOSSMENT.get(), new Embossment(material, donor.kind));
        if(!ToolModifiers.of(result).fits(result, composition, tool)
            || TraitLevels.forParts(result, composition).rank("autosmelt") > 0 && ToolModifiers.hasSilkTouch(tool)
            || result.getDamageValue() >= modular.durability(result, composition)) return ItemStack.EMPTY;
        if(TraitLevels.forParts(result, composition).rank("squeaky") > 0
            && tool.getTagEnchantments().keySet().stream().anyMatch(enchantment ->
                enchantment.is(net.minecraft.world.item.enchantment.Enchantments.FORTUNE)
                    || enchantment.is(net.minecraft.world.item.enchantment.Enchantments.LOOTING))) return ItemStack.EMPTY;
        ToolStacks.applyComposition(result, composition);
        return result;
    }
}
