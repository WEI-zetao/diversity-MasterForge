package community.masterforge.client.recipe;

import community.masterforge.registry.ModRecipes;
import community.masterforge.MasterForge;
import community.masterforge.gadget.DryingRecipe;
import community.masterforge.smeltery.TableCastingRecipe;
import community.masterforge.smeltery.Alloy;
import community.masterforge.smeltery.Melting;
import net.minecraft.world.item.ItemStack;
import java.util.List;
import net.minecraft.world.item.crafting.RecipeHolder;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientPlayerNetworkEvent;
import net.neoforged.neoforge.client.event.RecipesReceivedEvent;

@EventBusSubscriber(modid = MasterForge.MOD_ID, value = Dist.CLIENT)
public final class FoundryRecipeView {
    private static List<RecipeHolder<Alloy>> alloys = List.of();
    private static List<RecipeHolder<Melting>> melting = List.of();
    private static List<RecipeHolder<DryingRecipe>> drying = List.of();
    private static List<RecipeHolder<TableCastingRecipe>> tableCasting = List.of();

    private FoundryRecipeView() {}

    public static List<RecipeHolder<Melting>> melting() { return melting; }
    public static boolean canMelt(ItemStack stack) {
        return !stack.isEmpty() && melting.stream().anyMatch(recipe -> recipe.value().accepts(stack));
    }

    public static List<RecipeHolder<Alloy>> alloys() { return alloys; }
    public static List<RecipeHolder<DryingRecipe>> drying() { return drying; }
    public static List<RecipeHolder<TableCastingRecipe>> tableCasting() { return tableCasting; }

    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public static void recipes(RecipesReceivedEvent event) {
        var connection = net.minecraft.client.Minecraft.getInstance().getConnection();
        community.masterforge.tool.Material.clientRegistries(connection == null ? null : connection.registryAccess());
        community.masterforge.tool.ModifierRecipe.sync(event.getRecipeMap());
        community.masterforge.client.screen.UpgradeCatalog.invalidate();
        alloys = List.copyOf(event.getRecipeMap().byType(ModRecipes.ALLOY.type().get()));
        melting = List.copyOf(event.getRecipeMap().byType(ModRecipes.MELTING.type().get()));
        drying = List.copyOf(event.getRecipeMap().byType(ModRecipes.DRYING.type().get()));
        tableCasting = List.copyOf(event.getRecipeMap().byType(ModRecipes.TABLE_CASTING.type().get()));
        TableCastingRecipe.setClientRecipes(tableCasting);
    }

    @SubscribeEvent
    public static void disconnect(ClientPlayerNetworkEvent.LoggingOut event) {
        community.masterforge.tool.Material.clientRegistries(null);
        community.masterforge.tool.ModifierRecipe.sync(null);
        community.masterforge.client.screen.UpgradeCatalog.invalidate();
        alloys = List.of();
        melting = List.of();
        drying = List.of();
        tableCasting = List.of();
        TableCastingRecipe.setClientRecipes(tableCasting);
    }
}
