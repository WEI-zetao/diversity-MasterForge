package community.masterforge.client.armory;

import community.masterforge.MasterForge;
import community.masterforge.registry.ModItems;
import java.util.HashMap;
import java.util.Map;
import net.minecraft.client.resources.model.EquipmentClientInfo;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.client.extensions.common.IClientItemExtensions;
import net.neoforged.neoforge.client.extensions.common.RegisterClientExtensionsEvent;

final class ArmorLayerTints implements IClientItemExtensions {
    static void register(RegisterClientExtensionsEvent event) {
        event.registerItem(new ArmorLayerTints(), ModItems.FORGED_HELMET.get(), ModItems.FORGED_CHESTPLATE.get(),
            ModItems.FORGED_LEGGINGS.get(), ModItems.FORGED_BOOTS.get());
    }

    @Override
    @SuppressWarnings("rawtypes") // NeoForge declares both model types as raw Model.
    public net.minecraft.client.model.Model getHumanoidArmorModel(ItemStack stack, EquipmentClientInfo.LayerType type,
            net.minecraft.client.model.Model original) {
        var equip = stack.get(net.minecraft.core.component.DataComponents.EQUIPPABLE);
        if(equip == null || !(original instanceof net.minecraft.client.model.HumanoidModel<?>)
                || type != EquipmentClientInfo.LayerType.HUMANOID && type != EquipmentClientInfo.LayerType.HUMANOID_LEGGINGS)
            return original;
        return switch(equip.slot()) {
            case HEAD, CHEST, LEGS, FEET -> ForgedShells.model(stack, equip.slot());
            default -> original;
        };
    }

    // The texture ID, not the layer index, identifies both the material and shade.
    // Equipment variants omit empty masks. Old resource packs have pre-shaded UVs.
    private static final Map<String, ToolMaterialTint> TINTS = new HashMap<>();
    static {
        for (var part : Map.of("core", 2, "plate", 1, "trim", 0).entrySet()) {
            for (int shade = 0; shade < 5; shade++) {
                var tint = new ToolMaterialTint(part.getValue(), -1, 0, shade);
                TINTS.put("forged/" + part.getKey() + "/" + shade, tint);
                if (shade == 2) TINTS.put("forged_" + part.getKey(), tint);
            }
        }
    }

    @Override
    public int getArmorLayerTintColor(ItemStack stack, EquipmentClientInfo.Layer layer, int index, int fallbackColor) {
        if (layer.textureId().getNamespace().equals(MasterForge.MOD_ID)) {
            var tint = TINTS.get(layer.textureId().getPath());
            if (tint != null) return tint.calculate(stack, net.minecraft.client.Minecraft.getInstance().level, null);
        }
        return IClientItemExtensions.super.getArmorLayerTintColor(stack, layer, index, fallbackColor);
    }
}
