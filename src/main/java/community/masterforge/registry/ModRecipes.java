package community.masterforge.registry;

import com.mojang.serialization.MapCodec;
import community.masterforge.MasterForge;
import community.masterforge.gadget.DryingRecipe;
import community.masterforge.tool.ModifierRecipe;
import community.masterforge.smeltery.Alloy;
import community.masterforge.smeltery.Melting;
import community.masterforge.smeltery.TagBlasting;
import community.masterforge.smeltery.TableCastingRecipe;
import community.masterforge.tool.AssemblyRecipe;
import community.masterforge.tool.RepairRecipe;
import java.util.function.Supplier;
import net.aquiferic.diversitycore.api.recipe.RecipeRegistry;
import net.aquiferic.diversitycore.api.recipe.RecipeTypeEntry;
import net.minecraft.core.registries.Registries;
import net.minecraft.world.item.crafting.RecipeSerializer;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.registries.DeferredRegister;

public final class ModRecipes {
    private ModRecipes() {}

    private static final RecipeRegistry RECIPES = new RecipeRegistry(MasterForge.MOD_ID);
    private static final DeferredRegister<RecipeSerializer<?>> SERIALIZERS = DeferredRegister.create(Registries.RECIPE_SERIALIZER, MasterForge.MOD_ID);

    public static final RecipeTypeEntry<Alloy> ALLOY = RECIPES.registerType("alloy", () -> new RecipeSerializer<>(Alloy.CODEC, Alloy.STREAM_CODEC), true);
    public static final RecipeTypeEntry<Melting> MELTING = RECIPES.registerType("melting", () -> new RecipeSerializer<>(Melting.CODEC, Melting.STREAM_CODEC), true);
    public static final RecipeTypeEntry<ModifierRecipe> MODIFIER = RECIPES.registerType("modifier", () -> new RecipeSerializer<>(ModifierRecipe.CODEC, ModifierRecipe.STREAM_CODEC), true);
    public static final RecipeTypeEntry<DryingRecipe> DRYING = RECIPES.registerType("drying", () -> new RecipeSerializer<>(DryingRecipe.CODEC, DryingRecipe.STREAM_CODEC), true);
    public static final RecipeTypeEntry<TableCastingRecipe> TABLE_CASTING = RECIPES.registerType("table_casting", () -> new RecipeSerializer<>(TableCastingRecipe.CODEC, TableCastingRecipe.STREAM_CODEC), true);

    public static final Supplier<RecipeSerializer<net.minecraft.world.item.crafting.BlastingRecipe>> TAG_BLASTING =
        SERIALIZERS.register("tag_blasting", TagBlasting::serializer);

    public static final Supplier<RecipeSerializer<AssemblyRecipe>> ASSEMBLY = SERIALIZERS.register("assembly",
        () -> new RecipeSerializer<>(MapCodec.unit(AssemblyRecipe::new), AssemblyRecipe.STREAM_CODEC));
    public static final Supplier<RecipeSerializer<RepairRecipe>> REPAIR = SERIALIZERS.register("repair",
        () -> new RecipeSerializer<>(MapCodec.unit(RepairRecipe::new), RepairRecipe.STREAM_CODEC));

    static void init() {
        RECIPES.smelting("smelting/cobalt_ingot_from_raw", ModItems.COBALT_INGOT).input("#c:raw_materials/cobalt").experience(0.2f).register();
        RECIPES.smelting("smelting/cobalt_ingot_from_ore", ModItems.COBALT_INGOT).input("#c:ores/cobalt").experience(0.2f).register();
    }

    static void register(IEventBus bus) {
        SERIALIZERS.register(bus);
        RECIPES.register(bus);
    }
}
