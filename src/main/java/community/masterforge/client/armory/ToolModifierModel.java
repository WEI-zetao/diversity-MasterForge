package community.masterforge.client.armory;

import com.mojang.serialization.MapCodec;
import community.masterforge.tool.TraitLevels;
import community.masterforge.tool.ToolModifiers.Upgrade;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.item.properties.conditional.ConditionalItemModelProperty;
import net.minecraft.util.StringRepresentable;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import org.jspecify.annotations.Nullable;

record ToolModifierModel(Upgrade modifier) implements ConditionalItemModelProperty {
    static final MapCodec<ToolModifierModel> CODEC = StringRepresentable.fromEnum(Upgrade::values).fieldOf("modifier")
        .xmap(ToolModifierModel::new, ToolModifierModel::modifier);

    @Override public boolean get(ItemStack stack, @Nullable ClientLevel level, @Nullable LivingEntity owner,
            int seed, ItemDisplayContext context) {
        return TraitLevels.of(stack).points(modifier) > 0;
    }

    @Override public MapCodec<ToolModifierModel> type() { return CODEC; }
}
