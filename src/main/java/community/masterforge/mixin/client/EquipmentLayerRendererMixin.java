package community.masterforge.mixin.client;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Local;
import community.masterforge.tool.ModularArmor;
import net.minecraft.client.renderer.entity.layers.EquipmentLayerRenderer;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.resources.model.EquipmentClientInfo;
import net.minecraft.core.component.DataComponents;
import net.minecraft.resources.Identifier;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(EquipmentLayerRenderer.class)
abstract class EquipmentLayerRendererMixin {
    // Vanilla gives only the first layer glint. Our masks partition the armor surface,
    // so every visible mask needs the same shader. Vanilla trims have a final glint pass.
    @WrapOperation(method = "renderLayers(Lnet/minecraft/client/resources/model/EquipmentClientInfo$LayerType;"
        + "Lnet/minecraft/resources/ResourceKey;Lnet/minecraft/client/model/Model;Ljava/lang/Object;"
        + "Lnet/minecraft/world/item/ItemStack;Lcom/mojang/blaze3d/vertex/PoseStack;"
        + "Lnet/minecraft/client/renderer/SubmitNodeCollector;ILnet/minecraft/resources/Identifier;II)V",
        at = @At(value = "INVOKE", target = "Lnet/minecraft/client/renderer/rendertype/RenderTypes;"
            + "armorCutoutNoCull(Lnet/minecraft/resources/Identifier;)Lnet/minecraft/client/renderer/rendertype/RenderType;"))
    private RenderType masterforge$glintOnArmorMasks(Identifier texture, Operation<RenderType> original,
            @Local(argsOnly = true) ItemStack stack, @Local(argsOnly = true) EquipmentClientInfo.LayerType type) {
        if (stack.getItem() instanceof ModularArmor && stack.hasFoil()
                && (type == EquipmentClientInfo.LayerType.HUMANOID_BABY || !stack.has(DataComponents.TRIM))) {
            return RenderTypes.armorCutoutNoCullGlint(texture);
        }
        return original.call(texture);
    }
}
