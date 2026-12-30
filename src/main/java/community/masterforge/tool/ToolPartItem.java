package community.masterforge.tool;

import community.masterforge.registry.ModDataComponents;
import java.util.function.Consumer;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.component.TooltipDisplay;

public class ToolPartItem extends Item {
    public enum Kind implements net.minecraft.util.StringRepresentable {
        HEAD, HANDLE, BINDING, AXE_HEAD, SHOVEL_HEAD, SMALL_BLADE, REPAIR_KIT, HAMMER_HEAD,
        TOUGH_HANDLE, LARGE_PLATE, EXCAVATOR_HEAD, TOUGH_BINDING, BROAD_AXE_HEAD, LARGE_BLADE,
        KAMA_HEAD, CROSS_GUARD, SIGN_HEAD, PAN_HEAD, BOW_LIMB, BOWSTRING, ARROW_SHAFT, ARROW_HEAD,
        FLETCHING, KNIFE_BLADE, SHARD, HELMET_CORE, CHESTPLATE_CORE, LEGGINGS_CORE, BOOTS_CORE,
        ARMOR_PLATING, ARMOR_TRIM, BOW_GRIP;

        private final net.minecraft.resources.Identifier identifier =
            net.minecraft.resources.Identifier.fromNamespaceAndPath("masterforge", id());

        public net.minecraft.resources.Identifier identifier() { return identifier; }
        public boolean supports(Material material) { return material.supports(this); }

        public java.util.List<Material> materials() {
            return Material.available(Material.registries()).stream().filter(this::supports).toList();
        }

        public Material defaultMaterial(Material preferred) {
            if(supports(preferred)) return preferred;
            for (var material : Material.available()) if (supports(material)) return material;
            return materials().stream().findFirst().orElse(preferred);
        }

        public boolean isCore() {
            return this == HELMET_CORE || this == CHESTPLATE_CORE || this == LEGGINGS_CORE || this == BOOTS_CORE;
        }

        public boolean isArmor() { return isCore() || this == ARMOR_PLATING || this == ARMOR_TRIM; }

        public boolean castable() { return this != BOWSTRING && this != FLETCHING && this != ARROW_SHAFT; }

        public String id() { return name().toLowerCase(java.util.Locale.ROOT); }
        @Override public String getSerializedName() { return id(); }
        public static final com.mojang.serialization.Codec<Kind> CODEC = net.minecraft.util.StringRepresentable.fromEnum(Kind::values);
    }
    public static Material materialOf(ItemStack stack, Material fallback) {
        return stack.getOrDefault(ModDataComponents.PACK_PART_MATERIAL.get(), fallback);
    }

    public final Material material;
    public final Kind kind;

    public ToolPartItem(Properties properties, Material material, Kind kind) {
        super(properties);
        this.material = material;
        this.kind = kind;
    }

    public static MutableComponent partName(Material material, Kind kind) {
        if (material == Material.WOOD && kind == Kind.SHARD) return Component.translatable("item.masterforge.wood_shard");
        return Component.translatable("item.masterforge.material_equipment", material.displayName(),
            Component.translatable("part.masterforge." + kind.id()));
    }

    @Override
    public Component getName(ItemStack stack) {
        if (stack.hasNonDefault(DataComponents.ITEM_NAME)) return super.getName(stack);
        return partName(materialOf(stack, material), kind);
    }

    @Override public void appendHoverText(ItemStack stack, TooltipContext context, TooltipDisplay display,
            Consumer<Component> output, TooltipFlag flag) {
        var actual = materialOf(stack, material);
        var stats = ProjectileMaterials.stats(kind, actual);
        if(!stats.getString().isEmpty()) output.accept(stats);
        MaterialTraits.addPartNames(actual, kind, output);
    }
}
