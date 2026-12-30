package community.masterforge.smeltery;

import community.masterforge.registry.ModFluids;
import community.masterforge.registry.ModFluids.Metal;
import community.masterforge.registry.ModRecipes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.SingleRecipeInput;
import net.neoforged.neoforge.transfer.fluid.FluidResource;

final class RecipeValues {
    private RecipeValues() {}

    static SmelteryFuel lava(ServerLevel level) {
        return SmelteryFuel.find(level.registryAccess(), net.minecraft.world.level.material.Fluids.LAVA);
    }

    static Melting melting(ServerLevel level, ItemStack input) {
        return level.getServer().getRecipeManager().getRecipeFor(ModRecipes.MELTING.type().get(),
            new SingleRecipeInput(input), level).orElseThrow(() -> new AssertionError("Missing melting recipe: " + input)).value();
    }

    static int casting(ServerLevel level, ItemStack mold, FluidResource fluid, boolean basin) {
        return castingRecipe(level, mold, fluid, basin).fluid().amount();
    }

    static TableCastingRecipe castingRecipe(ServerLevel level, ItemStack mold, FluidResource fluid, boolean basin) {
        var input = new TableCastingRecipe.Input(mold, fluid, basin);
        return level.getServer().getRecipeManager().getRecipeFor(ModRecipes.TABLE_CASTING.type().get(), input, level)
            .orElseThrow(() -> new AssertionError("Missing casting recipe: " + input)).value();
    }

    // These fixtures use distinct fluids, one per ingredient.
    static Alloy alloy(ServerLevel level, Metal output, Metal... inputs) {
        return level.getServer().getRecipeManager().recipeMap().byType(ModRecipes.ALLOY.type().get()).stream()
            .map(holder -> holder.value())
            .filter(recipe -> ModFluids.metal(recipe.result().fluid().value()) == output)
            .filter(recipe -> recipe.ingredients().size() == inputs.length && java.util.Arrays.stream(inputs)
                .allMatch(input -> amount(recipe, input) > 0))
            .findFirst().orElseThrow(() -> new AssertionError("Missing alloy recipe: " + output));
    }

    static int amount(Alloy recipe, Metal input) {
        return recipe.ingredients().stream().filter(part -> part.test(ModFluids.resource(input).toStack(part.amount())))
            .mapToInt(part -> part.amount()).sum();
    }
}
