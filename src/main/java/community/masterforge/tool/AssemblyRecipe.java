package community.masterforge.tool;

import community.masterforge.registry.ModRecipes;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.util.Unit;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.CraftingInput;
import net.minecraft.world.item.crafting.CustomRecipe;
import net.minecraft.world.item.crafting.RecipeSerializer;
import net.minecraft.world.level.Level;

public final class AssemblyRecipe extends CustomRecipe {
    // Stateless recipes may be recreated on each data pack reload.
    public static final StreamCodec<RegistryFriendlyByteBuf, AssemblyRecipe> STREAM_CODEC =
        StreamCodec.<RegistryFriendlyByteBuf, Unit>unit(Unit.INSTANCE)
            .map(ignored -> new AssemblyRecipe(), ignored -> Unit.INSTANCE);

    private record Parts(ToolType type, ToolComposition composition) {}

    private Parts parts(CraftingInput input) {
        for(ToolType type : ToolType.values()) {
            if(type.requiresForge()) continue;
            ToolComposition composition = composition(input, type);
            if(composition != null) return new Parts(type, composition);
        }
        return null;
    }

    public static ItemStack assembleAtStation(CraftingInput input, ToolType type) {
        ToolComposition composition = composition(input, type);
        return composition == null ? ItemStack.EMPTY : ToolStacks.createTool(composition, type);
    }

    private static ToolComposition composition(CraftingInput input, ToolType type) {
        if(input.ingredientCount() != type.parts().size()) return null;
        var materials = new Material[type.parts().size()];
        for(int slot = 0; slot < input.size(); slot++) {
            ItemStack stack = input.getItem(slot);
            if(stack.isEmpty()) continue;
            if(!(stack.getItem() instanceof ToolPartItem part)) return null;
            int index = 0;
            while(index < materials.length && (materials[index] != null || type.parts().get(index) != part.kind)) index++;
            if(index == materials.length) return null;
            materials[index] = ToolPartItem.materialOf(stack, part.material);
            if(!part.kind.supports(materials[index])) return null;
        }
        var composition = new ToolComposition(materials[1], materials[0], materials.length > 2 ? materials[2] : materials[0],
                materials.length > 3 ? java.util.Optional.of(materials[3]) : java.util.Optional.empty());
        return ToolModifiers.EMPTY.fits(ToolStacks.toolItem(type).getDefaultInstance(), composition) ? composition : null;
    }

    @Override
    public boolean matches(CraftingInput input, Level level) { return parts(input) != null; }

    @Override
    public ItemStack assemble(CraftingInput input) {
        Parts parts = parts(input);
        return parts == null ? ItemStack.EMPTY : ToolStacks.createTool(parts.composition(), parts.type());
    }

    @Override
    public RecipeSerializer<AssemblyRecipe> getSerializer() { return ModRecipes.ASSEMBLY.get(); }
}
