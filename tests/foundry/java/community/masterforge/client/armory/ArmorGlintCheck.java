package community.masterforge.client.armory;

import com.mojang.blaze3d.vertex.PoseStack;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.Model;
import net.minecraft.client.renderer.SubmitNodeCollection;
import net.minecraft.client.renderer.SubmitNodeStorage;
import net.minecraft.client.renderer.entity.layers.EquipmentLayerRenderer;
import net.minecraft.client.renderer.entity.state.HumanoidRenderState;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.texture.UvMapping;
import net.minecraft.client.resources.model.EquipmentAssetManager;
import net.minecraft.client.resources.model.EquipmentClientInfo;
import net.minecraft.client.resources.model.EquipmentClientInfo.LayerType;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.enchantment.Enchantments;
import net.minecraft.world.item.equipment.EquipmentAsset;
import net.minecraft.world.item.equipment.trim.ArmorTrim;
import net.minecraft.world.item.equipment.trim.TrimMaterials;
import net.minecraft.world.item.equipment.trim.TrimPatterns;

/** Inspect the actual render types submitted by the patched vanilla layer renderer. */
final class ArmorGlintCheck extends SubmitNodeStorage {
    private final List<RenderType> passes = new ArrayList<>();
    private final SubmitNodeCollection capture = new SubmitNodeCollection(false, seeThrough()) {
        @Override public <S> void submitModel(Model<? super S> model, S state, PoseStack pose, RenderType type,
                int light, int overlay, int tint, UvMapping uv, int outline) {
            passes.add(type);
        }
    };

    @Override public SubmitNodeCollection order(int order) { return capture; }

    static void verify(Minecraft game, EquipmentClientInfo equipment, ItemStack stack) {
        var assets = new EquipmentAssetManager() {
            @Override public EquipmentClientInfo get(ResourceKey<EquipmentAsset> id) { return equipment; }
        };
        var renderer = new EquipmentLayerRenderer(assets, game.getPalettedTextureManager());
        var probe = new ArmorGlintCheck();
        var registries = game.level.registryAccess();
        var slot = stack.get(DataComponents.EQUIPPABLE).slot();
        var adult = slot == EquipmentSlot.LEGS ? LayerType.HUMANOID_LEGGINGS : LayerType.HUMANOID;
        var trim = new ArmorTrim(registries.lookupOrThrow(Registries.TRIM_MATERIAL).getOrThrow(TrimMaterials.GOLD),
            registries.lookupOrThrow(Registries.TRIM_PATTERN).getOrThrow(TrimPatterns.SENTRY));
        for (var type : List.of(adult, LayerType.HUMANOID_BABY)) {
            var piece = stack.copy();
            var layers = equipment.getLayers(type);
            probe.check(renderer, type, layers, piece, false, false);
            piece.enchant(registries.lookupOrThrow(Registries.ENCHANTMENT).getOrThrow(Enchantments.PROTECTION), 1);
            probe.check(renderer, type, layers, piece, true, false);
            piece.set(DataComponents.ENCHANTMENT_GLINT_OVERRIDE, false);
            probe.check(renderer, type, layers, piece, false, false);
            piece.remove(DataComponents.ENCHANTMENT_GLINT_OVERRIDE);
            piece.set(DataComponents.TRIM, trim);
            probe.check(renderer, type, layers, piece, type == LayerType.HUMANOID_BABY, type == adult);
        }
        System.out.println("ARMOR_GLINT_PASSED " + slot);
    }

    private void check(EquipmentLayerRenderer renderer, LayerType type, List<EquipmentClientInfo.Layer> layers,
            ItemStack piece, boolean shaderGlint, boolean trimGlint) {
        passes.clear();
        var equip = piece.get(DataComponents.EQUIPPABLE);
        renderer.renderLayers(type, equip.assetId().orElseThrow(), ForgedShells.model(piece, equip.slot()),
            new HumanoidRenderState(), piece, new PoseStack(), this, 0, 0);
        if (passes.size() != layers.size() + (trimGlint ? 2 : 0)
                || (trimGlint && passes.getLast() != RenderTypes.trimmedArmorGlint()))
            throw new AssertionError("Unexpected trim or glint passes for " + piece);
        for (int i = 0; i < layers.size(); i++) {
            var texture = layers.get(i).getTextureLocation(type);
            var expected = shaderGlint ? RenderTypes.armorCutoutNoCullGlint(texture) : RenderTypes.armorCutoutNoCull(texture);
            if (passes.get(i) != expected) throw new AssertionError("Wrong glint on " + texture + " for " + piece);
        }
    }
}
