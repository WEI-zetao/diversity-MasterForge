package community.masterforge.compat;

import community.masterforge.registry.ModParts;
import community.masterforge.tool.Material;
import community.masterforge.tool.ModularArmor;
import mezz.jei.api.constants.VanillaTypes;
import mezz.jei.api.recipe.RecipeIngredientRole;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.CraftingInput;
import mezz.jei.api.IModPlugin;
import mezz.jei.api.JeiPlugin;
import mezz.jei.api.runtime.IJeiRuntime;
import net.minecraft.resources.Identifier;
import java.util.List;

@JeiPlugin
public final class GalleryJei implements IModPlugin {
    private static IJeiRuntime runtime;
    @Override public Identifier getPluginUid() { return Identifier.fromNamespaceAndPath("masterforge","gallery_test"); }
    @Override public void onRuntimeAvailable(IJeiRuntime value) { runtime=value; }

    public static boolean checkArmor() {
        if (runtime == null) return false;
        var manager = runtime.getRecipeManager();
        var factory = runtime.getJeiHelpers().getFocusFactory();
        var category = manager.getRecipeCategory(ToolAssemblyCategory.ARMOR);
        var visible = runtime.getIngredientFilter().getFilteredItemStacks().stream()
            .filter(stack -> stack.getItem() instanceof ModularArmor).toList();
        var materials = Material.available(net.minecraft.client.Minecraft.getInstance().level.registryAccess());
        int tested = 0, parts = 0;
        for (int slot = 0; slot < ModularArmor.CORES.size(); slot++) {
            var core = ModularArmor.CORES.get(slot);
            for (var material : materials) {
                if (!core.supports(material)) continue;
                var expected = ModularArmor.example(slot, material, materials);
                var armor = visible.stream().filter(stack -> ItemStack.isSameItemSameComponents(stack, expected))
                    .findFirst().orElseThrow(() -> new AssertionError("Missing or incorrect JEI armor " + material.id + " " + core));
                var focus = factory.createFocus(RecipeIngredientRole.OUTPUT, VanillaTypes.ITEM_STACK, armor);
                var recipes = manager.createRecipeLookup(ToolAssemblyCategory.ARMOR).limitFocus(List.of(focus)).get().toList();
                if (recipes.size() != 1) throw new AssertionError("Expected one recipe for " + armor + ", got " + recipes.size());
                var view = manager.createRecipeLayoutDrawable(category, recipes.getFirst(),
                    factory.createFocusGroup(List.of(focus))).orElseThrow().getRecipeSlotsView();
                var inputs = view.getSlotViews(RecipeIngredientRole.INPUT).stream()
                    .map(part -> part.getDisplayedItemStack().orElseThrow()).toList();
                var output = view.getSlotViews(RecipeIngredientRole.OUTPUT).getFirst().getDisplayedItemStack().orElseThrow();
                if (!ItemStack.isSameItemSameComponents(expected, output) || !ItemStack.isSameItemSameComponents(expected,
                        ModularArmor.assembleAtStation(CraftingInput.of(3, 1, inputs), slot)))
                    throw new AssertionError("Incorrect displayed assembly " + armor);
                tested++;
            }
            for (var kind : ModularArmor.parts(slot)) {
                if (slot > 0 && !kind.isCore()) continue;
                for (var material : materials) {
                    if (!kind.supports(material)) continue;
                    var part = ModParts.part(material, kind);
                    var focus = factory.createFocus(RecipeIngredientRole.INPUT, VanillaTypes.ITEM_STACK, part);
                    long uses = manager.createRecipeLookup(ToolAssemblyCategory.ARMOR).limitFocus(List.of(focus)).get().count();
                    if (uses != (kind.isCore() ? 1 : 4)) throw new AssertionError("Unexpected uses for " + part + ": " + uses);
                    parts++;
                }
            }
        }
        if (tested < 4 || tested != visible.size()) throw new AssertionError("Unexpected JEI armor count " + visible.size());
        System.out.println("ARMOR_JEI_CHECK_PASSED armor=" + tested + " parts=" + parts);
        return true;
    }

    public static void show(boolean forge) {
        if(runtime==null) throw new AssertionError("JEI runtime unavailable");
        int tested=0;
        for(var build:ToolAssemblyCategory.builds(forge)) {
            if(!(build.example().getItem() instanceof community.masterforge.tool.ModularTool tool)) continue;
            var input=build.parts().stream().map(List::getFirst).toList();
            var output=community.masterforge.tool.AssemblyRecipe.assembleAtStation(
                    net.minecraft.world.item.crafting.CraftingInput.of(input.size(),1,input),tool.type);
            if(!net.minecraft.world.item.ItemStack.isSameItemSameComponents(build.example(),output))
                throw new AssertionError("Invalid assembly "+build.id());
            tested++;
        }
        if(tested==0) throw new AssertionError("Missing tool recipes");
        System.out.println("ARMORY JEI forge="+forge+" builds="+tested);
        runtime.getRecipesGui().showTypes(List.of(forge ? ToolAssemblyCategory.FORGE : ToolAssemblyCategory.STATION));
    }
}
