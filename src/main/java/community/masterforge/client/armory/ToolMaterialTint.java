package community.masterforge.client.armory;

import community.masterforge.registry.ModDataComponents;
import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import community.masterforge.tool.Material;
import community.masterforge.tool.TraitLevels;
import community.masterforge.tool.ToolModifiers;
import community.masterforge.tool.ToolPartItem;
import net.aquiferic.diversitycore.util.Chroma;
import net.minecraft.client.color.item.ItemTintSource;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import org.jspecify.annotations.Nullable;

record ToolMaterialTint(int layer, int mask, int zone, int shade) implements ItemTintSource {
    ToolMaterialTint(int layer, int mask, int zone) {
        this(layer, mask, zone, -1);
    }

    static final MapCodec<ToolMaterialTint> CODEC = com.mojang.serialization.codecs.RecordCodecBuilder.mapCodec(instance -> instance.group(
        Codec.intRange(0, 3).fieldOf("layer").forGetter(ToolMaterialTint::layer),
        Codec.intRange(-1, 15).optionalFieldOf("mask", -1).forGetter(ToolMaterialTint::mask),
        Codec.intRange(0, 4).optionalFieldOf("zone", 0).forGetter(ToolMaterialTint::zone),
        Codec.intRange(-1, 4).optionalFieldOf("shade", -1).forGetter(ToolMaterialTint::shade)
    ).apply(instance, ToolMaterialTint::new));

    @Override public int calculate(ItemStack stack, @Nullable ClientLevel level, @Nullable LivingEntity owner) {
        var composition = stack.get(ModDataComponents.COMPOSITION.get());
        Material material;
        if (stack.getItem() instanceof ToolPartItem part) {
            material = ToolPartItem.materialOf(stack, part.material);
        } else if (composition != null) {
            material = switch (layer) {
                case 0 -> composition.handle();
                case 1 -> composition.binding();
                case 3 -> composition.fourth().orElse(stack.getItem() instanceof community.masterforge.tool.ModularBow
                    ? composition.handle() : composition.binding());
                default -> composition.head();
            };
        } else {
            material = stack.getOrDefault(ModDataComponents.PACK_PART_MATERIAL.get(), Material.WOOD);
        }
        var finish = ArmoryVisuals.finish(material);
        long tick = level == null ? 0 : level.getGameTime();
        if (shade >= 0) {
            int color = ArmoryVisuals.palette(finish, shade, tick);
            int tone = Math.clamp(shade, 1, 3);
            if (zone != 0 && shade != 0) {
                int region = layer == 2 && tone < 3 ? 4 : zone;
                color = ArmoryInlays.indexed(stack, region, tone, color, tick);
                if (shade == 1 && ArmoryVisuals.DAMAGE.get() && stack.isDamaged()) {
                    color = Chroma.mix(color, finish.shadow(), stack.getDamageValue() / (double) stack.getMaxDamage());
                }
                if (shade == 4 && ArmoryVisuals.GLOW.get() && TraitLevels.of(stack).points(ToolModifiers.Upgrade.GLOWING) > 0) {
                    color = Chroma.mix(color, 0xffd875, 0.65);
                }
            }
            return ArmoryVisuals.surface(finish, color, tone, tick);
        }
        if (ArmoryVisuals.classic()) {
            if (mask < 0 || !ArmoryVisuals.TEXTURES.get()) return 0xff000000 | material.color();
            int base = ArmoryVisuals.classicShade(finish, mask, tick);
            return 0xff000000 | ArmoryInlays.apply(stack, zone, mask, base, tick);
        }
        if (mask < 0) return 0xff000000 | ArmoryVisuals.shade(finish, 2, tick);
        int tone = ArmoryVisuals.tone(finish, mask);
        int color = ArmoryVisuals.shade(finish, tone, tick);
        if (tone == 0 || zone == 0) return ArmoryVisuals.surface(finish, color, tone, tick);
        // Only one inlay color per layer and tone, including procedurally moved highlights.
        int region = layer == 2 ? (tone == 3 ? 2 : 4) : zone;
        int decorated = ArmoryInlays.indexed(stack, region, tone, color, tick);
        return ArmoryVisuals.surface(finish, decorated, tone, tick);
    }

    @Override public MapCodec<? extends ItemTintSource> type() { return CODEC; }
}
