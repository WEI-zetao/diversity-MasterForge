package community.masterforge.tool;

import community.masterforge.registry.ModDataComponents;
import community.masterforge.registry.ModRecipes;
import community.masterforge.parts.PartProduction;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.util.Unit;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.CraftingInput;
import net.minecraft.world.item.crafting.CustomRecipe;
import net.minecraft.world.item.crafting.RecipeSerializer;
import net.minecraft.world.level.Level;

public final class RepairRecipe extends CustomRecipe {
    // Stateless recipes may be recreated on each data pack reload.
    public static final StreamCodec<RegistryFriendlyByteBuf, RepairRecipe> STREAM_CODEC =
        StreamCodec.<RegistryFriendlyByteBuf, Unit>unit(Unit.INSTANCE)
            .map(ignored -> new RepairRecipe(), ignored -> Unit.INSTANCE);

    @Override
    public boolean matches(CraftingInput input, Level level) { return !assemble(input).isEmpty(); }

    @Override
    public ItemStack assemble(CraftingInput input) {
        ItemStack tool = ItemStack.EMPTY;
        for(int slot = 0; slot < input.size(); slot++) {
            ItemStack stack = input.getItem(slot);
            if(stack.getItem() instanceof ModularTool) {
                if(!tool.isEmpty() || stack.getCount() != 1) return ItemStack.EMPTY;
                tool = stack;
            }
        }
        ToolComposition composition = tool.get(ModDataComponents.COMPOSITION.get());
        if(composition == null || (!tool.isDamaged() && !tool.getOrDefault(ModDataComponents.BROKEN.get(), false))) return ItemStack.EMPTY;
        var type = ((ModularTool) tool.getItem()).type;
        var repairMaterials = type.repairMaterials(composition);
        int repair = 0;
        int units = 0;
        for(int slot = 0; slot < input.size(); slot++) {
            ItemStack stack = input.getItem(slot);
            if(stack.isEmpty() || stack == tool) continue;
            if(stack.getItem() instanceof ToolPartItem part && part.kind == ToolPartItem.Kind.REPAIR_KIT) {
                if(!part.kind.supports(ToolPartItem.materialOf(stack, part.material)) || !repairMaterials.contains(ToolPartItem.materialOf(stack, part.material))) return ItemStack.EMPTY;
                repair += ToolPartItem.materialOf(stack, part.material).headDurability() * 2;
                continue;
            }
            var stock = PartProduction.stock(stack);
            if(stock != null && repairMaterials.contains(stock.material())) {
                units += stock.units() * Math.max(1, stock.material().headDurability() / 3);
                continue;
            }
            Material matching = repairMaterials.stream().filter(material -> material.acceptsRepairMaterial(stack)).findFirst().orElse(null);
            if(matching == null) return ItemStack.EMPTY;
            // One item per occupied slot. Accumulate before division for fractional ingredients.
            units += (matching.stockUnits(stack)) * Math.max(1, matching.headDurability() / 3);
        }
        if(units == 0 && repair == 0) return ItemStack.EMPTY;
        ItemStack result = tool.copy();
        int damage = tool.getOrDefault(ModDataComponents.BROKEN.get(), false) ? tool.getMaxDamage() : tool.getDamageValue();
        if(units > 0) repair += Math.max(1, units / PartProduction.UNITS_PER_MATERIAL);
        result.setDamageValue(Math.max(0, damage - MaterialTraits.repair(tool, composition, repair)));
        result.set(ModDataComponents.BROKEN.get(), false);
        ((ModularTool) result.getItem()).updateAttack(result, composition, false);
        return result;
    }

    @Override
    public RecipeSerializer<RepairRecipe> getSerializer() { return ModRecipes.REPAIR.get(); }
}
