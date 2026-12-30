package community.masterforge.client.armory;

import com.mojang.serialization.MapCodec;
import community.masterforge.tool.TraitLevels;
import community.masterforge.tool.ToolModifiers;
import java.util.Optional;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.item.properties.numeric.RangeSelectItemModelProperty;
import net.minecraft.util.StringRepresentable;
import net.minecraft.world.entity.ItemOwner;
import net.minecraft.world.item.ItemStack;
import org.jspecify.annotations.Nullable;

record ArmoryState(Optional<ToolModifiers.Upgrade> upgrade) implements RangeSelectItemModelProperty {
    static final MapCodec<ArmoryState> CODEC = StringRepresentable.fromEnum(ToolModifiers.Upgrade::values)
        .optionalFieldOf("upgrade").xmap(ArmoryState::new, ArmoryState::upgrade);

    @Override public float get(ItemStack stack, @Nullable ClientLevel level, @Nullable ItemOwner owner, int seed) {
        if(upgrade.isPresent()) {
            var mod = upgrade.get();
            if(!ArmoryVisuals.GLOW.get() && mod == ToolModifiers.Upgrade.GLOWING) return 0;
            int points = TraitLevels.of(stack).points(mod);
            return points == 0 ? 0 : Math.min(3, Math.max(1, mod.level(points)));
        }
        if(!ArmoryVisuals.DAMAGE.get() || stack.getMaxDamage() <= 0) return 0;
        return stack.getDamageValue() / (float)stack.getMaxDamage();
    }

    @Override public MapCodec<ArmoryState> type() { return CODEC; }
}
