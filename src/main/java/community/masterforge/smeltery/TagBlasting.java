package community.masterforge.smeltery;

import com.mojang.datafixers.util.Pair;
import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.DataResult;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.core.HolderSet;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.ItemStackTemplate;
import net.minecraft.world.item.crafting.AbstractCookingRecipe.CookingBookInfo;
import net.minecraft.world.item.crafting.BlastingRecipe;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.item.crafting.Recipe;
import net.minecraft.world.item.crafting.RecipeSerializer;
import net.minecraft.world.item.crafting.SingleRecipeInput;
import net.neoforged.neoforge.common.conditions.ConditionalOps;
import net.neoforged.neoforge.common.conditions.ICondition;

/** Resolve the output at datapack load so furnaces, recipe books and JEI see a vanilla recipe. */
public final class TagBlasting {
    private TagBlasting() {}

    public static RecipeSerializer<BlastingRecipe> serializer() {
        // During reload the new tag contents are available through the condition context before binding.
        MapCodec<Pair<HolderSet<Item>, ICondition.IContext>> output = RecordCodecBuilder.mapCodec(fields ->
            fields.group(Ingredient.NON_AIR_HOLDER_SET_CODEC.fieldOf("result").forGetter(Pair::getFirst),
                ConditionalOps.retrieveContext().forGetter(Pair::getSecond)).apply(fields, Pair::of));
        var result = output.flatXmap(pair -> {
            var items = pair.getFirst();
            var candidates = items.unwrapKey().map(tag -> pair.getSecond().getTag(tag).stream()).orElseGet(items::stream);
            return candidates.findFirst().map(item -> DataResult.success(new ItemStackTemplate(item)))
                .orElseGet(() -> DataResult.error(() -> "Empty blasting output tag"));
        }, (ItemStackTemplate stack) -> DataResult.success(Pair.of(HolderSet.direct(stack.item()), ICondition.IContext.EMPTY)));
        return new RecipeSerializer<>(RecordCodecBuilder.mapCodec(fields -> fields.group(
            Recipe.CommonInfo.MAP_CODEC.forGetter(recipe -> new Recipe.CommonInfo(recipe.showNotification())),
            CookingBookInfo.MAP_CODEC.forGetter(recipe -> new CookingBookInfo(recipe.category(), recipe.group())),
            Ingredient.CODEC.fieldOf("ingredient").forGetter(BlastingRecipe::input),
            result.forGetter(recipe ->
                new ItemStackTemplate(recipe.assemble(new SingleRecipeInput(ItemStack.EMPTY)).getItem())),
            Codec.FLOAT.optionalFieldOf("experience", 0F).forGetter(BlastingRecipe::experience),
            Codec.INT.fieldOf("cookingtime").forGetter(BlastingRecipe::cookingTime)
        ).apply(fields, BlastingRecipe::new)), BlastingRecipe.STREAM_CODEC);
    }
}
