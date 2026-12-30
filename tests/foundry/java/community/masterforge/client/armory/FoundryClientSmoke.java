package community.masterforge.client.armory;

import community.masterforge.MasterForge;
import community.masterforge.registry.ModItems;
import community.masterforge.registry.ModDataComponents;
import net.minecraft.world.entity.EquipmentSlot;
import community.masterforge.tool.ToolModifiers;
import community.masterforge.tool.ToolType;
import community.masterforge.tool.Material;
import community.masterforge.tool.ModularArmor;
import community.masterforge.registry.ModParts;
import community.masterforge.registry.ModFluids;
import community.masterforge.registry.ModFluids.Metal;
import community.masterforge.tool.ToolPartItem.Kind;
import net.aquiferic.diversitycore.util.Chroma;
import net.minecraft.client.Minecraft;
import net.minecraft.client.resources.model.EquipmentClientInfo;
import net.minecraft.client.renderer.texture.TextureAtlas;
import net.minecraft.client.resources.model.sprite.SpriteId;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.world.item.ItemStack;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientTickEvent;

@EventBusSubscriber(modid = "masterforge", value = Dist.CLIENT)
public final class FoundryClientSmoke {
    private static int worldWait;
    private static boolean armorChecked;
    @SubscribeEvent
    public static void tick(ClientTickEvent.Post event) {
        var game = Minecraft.getInstance();
        if(!Boolean.getBoolean("masterforge.foundryClientSmoke") || !game.isGameLoadFinished() || !game.isRunning()) return;
        if(Boolean.getBoolean("masterforge.armorJei")) {
            if(game.gui.screen() instanceof net.minecraft.client.gui.screens.AccessibilityOnboardingScreen screen)
                screen.onClose();
            if(++worldWait > 900) throw new AssertionError("JEI world not ready: " + game.gui.screen());
            if (game.level == null || game.player == null) return;
            if (!armorChecked) {
                if (!community.masterforge.compat.GalleryJei.checkArmor()) return;
                verifyArmorModels();
                verifyArmorPalette(game);
                armorChecked = true;
            }
            if (Boolean.getBoolean("masterforge.armorPreview")) ArmorPreview.advance(game);
            else game.stop();
            return;
        }
        if(Boolean.getBoolean("masterforge.jadeWorld")) {
            if(++worldWait > 800) throw new AssertionError("Jade world not loaded: " + game.gui.screen());
            if(game.level == null || game.player == null) return;
            community.masterforge.compat.JadeViewCheck.verify();
            game.stop();
            return;
        }
        if(Boolean.getBoolean("masterforge.armoryGallery")) {
            ArmoryGallery.advance(game);
            return;
        }
        for(var metal : Metal.values()) {
            if(metal == Metal.WATER || metal == Metal.LAVA || metal == Metal.MILK || ModFluids.isIslandSlime(metal)) continue;
            var fluid = ModFluids.source(metal);
            var model = game.getModelManager().getFluidStateModelSet().get(fluid.defaultFluidState());
            if (metal == Metal.BLOOD) {
                // Blood uses DiversityCore's tinted thin fluid, outside the molten metal atlas.
                if (!model.stillMaterial().sprite().contents().name().equals(Identifier.parse("diversitycore:block/fluid/thin_fluid_still"))
                        || !model.flowingMaterial().sprite().contents().name().equals(Identifier.parse("diversitycore:block/fluid/thin_fluid_flow")))
                    throw new AssertionError("Missing thin fluid sprites for blood");
                continue;
            }
            for(var sprite : java.util.List.of(model.stillMaterial().sprite(), model.flowingMaterial().sprite())) {
                var sheet = sprite.contents();
                if(!sheet.isAnimated() || !sheet.name().getPath().startsWith("block/molten/" + metal.id() + "_"))
                    throw new AssertionError("Missing Chroma animation for " + metal + ": " + sheet.name());
            }
            if(model.fluidTintSource() != null && model.fluidTintSource().colorAsStack(
                    net.neoforged.neoforge.fluids.FluidStack.EMPTY) != 0xFFFFFFFF)
                throw new AssertionError("Double tint on " + metal);
        }
        System.out.println("CHROMA FLUID ATLAS PASSED");
        if(game.options.languageCode.equals("en_us")) community.masterforge.client.screen.FluidAmountCheck.verify();
        verifyPaletteItems(game);
        var gui = net.minecraft.world.item.ItemDisplayContext.GUI;
        for (var id : java.util.List.of("rose_gold_ingot", "rose_gold_nugget", "raw_cobalt"))
            verifyPaletteModel(game, id, gui, "item/" + id);
        for (var id : java.util.List.of("rose_gold_block", "raw_cobalt_block"))
            verifyPaletteModel(game, id, gui, "block/" + id);
        for (var metal : Metal.values()) {
            var fluid = ModFluids.source(metal);
            var id = BuiltInRegistries.ITEM.getKey(fluid.getBucket());
            if (id.getNamespace().equals(MasterForge.MOD_ID)) verifyBucket(game, id, fluid);
        }
        for(var kind : Kind.values()) {
            if(!kind.castable()) continue;
            verify(game, kind.id() + "_cast");
            verify(game, kind.id() + "_clay_cast");
        }
        for(String cast : new String[]{"ingot_cast", "nugget_cast", "gem_cast", "gear_cast", "plate_cast"}) {
            verify(game, cast);
        }
        for(var metal : new Metal[]{Metal.BLAZING_BLOOD, Metal.GOLD, Metal.OSMIUM}) {
            var name = ModFluids.source(metal).getFluidType().getDescription().getString();
            if(name.contains("fluid_type.") || name.contains("masterforge:")) throw new AssertionError(name);
            System.out.println("FLUID NAME " + metal + ": " + name);
        }
        System.out.println("MASTERFORGE CLIENT ASSERTIONS PASSED: cast sprites, cavity transparency, translated fluid names");
        game.stop();
    }

    private static final class ItemColors extends net.minecraft.client.renderer.item.ItemStackRenderState {
        LayerRenderState layer;

        @Override public LayerRenderState newLayer() { return layer = super.newLayer(); }

        ItemColors(Minecraft game, ItemStack stack) {
            game.getModelManager().getItemModel(BuiltInRegistries.ITEM.getKey(stack.getItem())).update(this, stack,
                game.getItemModelResolver(), net.minecraft.world.item.ItemDisplayContext.GUI, game.level, null, 0);
        }
    }

    private static void verifyArmorPalette(Minecraft game) {
        var finish = ArmoryVisuals.finish(Material.MANYULLYN);
        if (Chroma.parse(finish.shadow()).hue() >= Chroma.parse(finish.base()).hue())
            throw new AssertionError("Expected Manyullyn shadows to shift toward blue");
        EquipmentClientInfo equipment;
        var resource = Identifier.fromNamespaceAndPath("masterforge", "equipment/forged_armor.json");
        try (var reader = game.getResourceManager().getResourceOrThrow(resource).openAsReader()) {
            equipment = EquipmentClientInfo.CODEC.parse(com.mojang.serialization.JsonOps.INSTANCE,
                com.google.gson.JsonParser.parseReader(reader)).getOrThrow();
        } catch (java.io.IOException e) {
            throw new AssertionError(e);
        }
        var parts = java.util.List.of("core", "plate", "trim");
        var materials = java.util.List.of(Material.IRON, Material.MANYULLYN, Material.WOOD);
        // Compare with the actual sword blade in the same tick, including animated highlights.
        var blades = materials.stream().map(material -> new ItemColors(game,
            ArmorPreview.sampleTool(ToolType.SWORD, material, material, material)).layer.tintLayers()).toList();
        for (int index = 0; index < ModularArmor.CORES.size(); index++) {
            var stack = ModularArmor.assembleAtStation(net.minecraft.world.item.crafting.CraftingInput.of(3, 1,
                java.util.List.of(ModParts.part(materials.get(0), ModularArmor.CORES.get(index)),
                    ModParts.part(materials.get(1), Kind.ARMOR_PLATING), ModParts.part(materials.get(2), Kind.ARMOR_TRIM))), index);
            var extension = net.neoforged.neoforge.client.extensions.common.IClientItemExtensions.of(stack);
            ArmorGlintCheck.verify(game, equipment, stack.copy());
            for (var type : java.util.List.of(EquipmentClientInfo.LayerType.HUMANOID,
                    EquipmentClientInfo.LayerType.HUMANOID_BABY, EquipmentClientInfo.LayerType.HUMANOID_LEGGINGS)) {
                var layers = equipment.getLayers(type);
                var seen = new java.util.HashSet<String>();
                for (int i = 0; i < layers.size(); i++) {
                    var layer = layers.get(i);
                    if (game.getResourceManager().getResource(layer.getTextureLocation(type)).isEmpty())
                        throw new AssertionError("Missing armor texture " + layer.getTextureLocation(type));
                    var path = layer.textureId().getPath().split("/");
                    int part = parts.indexOf(path[1]);
                    int shade = Integer.parseInt(path[2]);
                    int worn = extension.getArmorLayerTintColor(stack, layer, i, 0);
                    int expected = blades.get(part).getInt(5 + shade);
                    if (worn != expected || (worn >>> 24) == 0)
                        throw new AssertionError("Wrong worn tint " + layer);
                    seen.add(path[1]);
                }
                if (!seen.containsAll(parts)) throw new AssertionError("Missing worn armor parts in " + type);
            }
            for (boolean broken : new boolean[]{false, true}) {
                stack.set(ModDataComponents.BROKEN.get(), broken);
                var state = new ItemColors(game, stack);
                var particle = state.pickParticleMaterial(net.minecraft.util.RandomSource.create(0));
                String expected = broken ? "/broken_core" : "/core";
                if (particle == null || !particle.sprite().contents().name().getPath().endsWith(expected)
                        || state.layer.tintLayers().size() != 15) throw new AssertionError("Wrong armor model " + stack);
                for (int i = 0; i < 3; i++) {
                    var colors = new java.util.HashSet<Integer>();
                    for (int shade = 0; shade < 5; shade++) {
                        int color = state.layer.tintLayers().getInt(i * 5 + shade);
                        if (color != blades.get(i).getInt(5 + shade))
                            throw new AssertionError("Wrong armor palette " + stack + " layer " + i + " shade " + shade);
                        colors.add(color & 0xffffff);
                    }
                    if (colors.size() != 5 || !colors.contains(ArmoryVisuals.finish(materials.get(i)).base()))
                        throw new AssertionError("Expected five tones including the material base " + colors);
                }
            }
        }
        System.out.println("ARMOR_PALETTE_CHECK_PASSED");
    }

    private static void verifyArmorModels() {
        var upgrades = new java.util.EnumMap<ToolModifiers.Upgrade, Integer>(ToolModifiers.Upgrade.class);
        for(var upgrade : ToolModifiers.Upgrade.values()) upgrades.put(upgrade, 1);
        for(var slot : java.util.List.of(EquipmentSlot.HEAD, EquipmentSlot.CHEST,
                EquipmentSlot.LEGS, EquipmentSlot.FEET)) {
            var stack = new ItemStack(switch (slot) {
                case HEAD -> ModItems.FORGED_HELMET.get();
                case CHEST -> ModItems.FORGED_CHESTPLATE.get();
                case LEGS -> ModItems.FORGED_LEGGINGS.get();
                case FEET -> ModItems.FORGED_BOOTS.get();
                default -> throw new AssertionError(slot);
            });
            var base = ForgedShells.model(stack, slot);
            stack.set(ModDataComponents.MODIFIERS.get(), new ToolModifiers(upgrades));
            var upgraded = ForgedShells.model(stack, slot);
            if((ArmoryVisuals.ARMOR.get() && base == upgraded) || upgraded != ForgedShells.model(stack, slot))
                throw new AssertionError("Wrong armor cache key for " + slot);
        }
        System.out.println("ARMOR MODELS PASSED");
    }

    private static void verifyBucket(Minecraft game, Identifier id, net.minecraft.world.level.material.Fluid fluid) {
        // At the title screen only the model's fallback fluid is available. Inspect the actual baked faces.
        var expected = game.getModelManager().getFluidStateModelSet().get(fluid.defaultFluidState()).stillMaterial().sprite();
        var sprites = new java.util.LinkedHashSet<Identifier>();
        var state = new net.minecraft.client.renderer.item.ItemStackRenderState() {
            @Override public LayerRenderState newLayer() {
                return new LayerRenderState() {
                    @Override public void setQuads(net.minecraft.client.resources.model.geometry.ItemQuads quads) {
                        for (var face : quads.all()) sprites.add(face.materialInfo().sprite().contents().name());
                    }
                };
            }
        };
        game.getModelManager().getItemModel(id).update(state, ItemStack.EMPTY, game.getItemModelResolver(),
            net.minecraft.world.item.ItemDisplayContext.GUI, null, null, 0);
        if (!state.isAnimated() || !sprites.contains(Identifier.withDefaultNamespace("item/bucket"))
                || !sprites.contains(expected.contents().name()))
            throw new AssertionError("Missing bucket or animated fill for " + id + ": " + sprites);
        System.out.println("BUCKET MODEL " + id + " " + sprites);
    }

    private static void verifyPaletteItems(Minecraft game) {
        // The title screen has baked models but no world-bound item components yet.
        for (var tool : community.masterforge.tool.ToolType.values()) {
            verifyPaletteModel(game, tool.id, net.minecraft.world.item.ItemDisplayContext.GUI, "item/" + tool.id + "/");
            verifyPaletteModel(game, tool.id, net.minecraft.world.item.ItemDisplayContext.FIRST_PERSON_RIGHT_HAND,
                    "item/" + tool.id + "/");
        }
        for (var kind : Kind.values()) {
            verifyPaletteModel(game, "pack_part/" + kind.id(), net.minecraft.world.item.ItemDisplayContext.GUI, "item/parts/");
        }
        verifyPaletteModel(game, "iron_axe_head", net.minecraft.world.item.ItemDisplayContext.GUI, "item/parts/axe_head");
        // Include legacy limbs that cannot be crafted or found in the creative tab.
        for (var material : Material.values()) {
            if (material.hasStaticPart(Kind.BOW_LIMB)) {
                verifyPaletteModel(game, material.id + "_bow_limb", net.minecraft.world.item.ItemDisplayContext.GUI,
                    "item/parts/bow_limb");
            }
        }
        var colors = new java.util.HashSet<Integer>();
        for (int shade = 0; shade < 5; shade++) {
            colors.add(new ToolMaterialTint(2, -1, 0, shade).calculate(ItemStack.EMPTY, null, null));
        }
        if (colors.size() != 5) throw new AssertionError("Expected five distinct wood shades: " + colors);
        System.out.println("PALETTE ITEMS PASSED");
    }

    private static void verifyPaletteModel(Minecraft game, String id,
            net.minecraft.world.item.ItemDisplayContext context, String prefix) {
        var state = new net.minecraft.client.renderer.item.ItemStackRenderState();
        game.getModelManager().getItemModel(Identifier.fromNamespaceAndPath("masterforge", id))
                .update(state, ItemStack.EMPTY, game.getItemModelResolver(), context, null, null, 0);
        var particle = state.pickParticleMaterial(net.minecraft.util.RandomSource.create(0));
        if (particle == null || !particle.sprite().contents().name().getPath().startsWith(prefix)
                || state.getModelBoundingBox().getXsize() <= 0) {
            throw new AssertionError("Missing palette model for " + id + " in " + context + ": " + particle);
        }
    }

    private static void verify(Minecraft game, String cast) {
        var id = Identifier.fromNamespaceAndPath("masterforge", cast);
        var sprite = game.getAtlasManager().get(new SpriteId(TextureAtlas.LOCATION_ITEMS,
            Identifier.fromNamespaceAndPath(id.getNamespace(), "item/workshop_molds/" + id.getPath())));
        var mask = sprite.contents();
        int hollow = 0;
        for(int x = 0; x < mask.width(); x++) {
            for(int z = 0; z < mask.height(); z++) {
                if(mask.isTransparent(0, x, z)) hollow++;
            }
        }
        if(hollow == 0 || hollow == mask.width() * mask.height()) throw new AssertionError("Missing mask: " + id);
    }
}
