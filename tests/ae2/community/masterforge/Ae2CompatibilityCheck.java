package community.masterforge;

import appeng.api.config.Actionable;
import appeng.api.networking.security.IActionSource;
import appeng.api.stacks.AEFluidKey;
import appeng.api.stacks.AEItemKey;
import appeng.api.storage.StorageCells;
import community.masterforge.registry.ModDataComponents;
import community.masterforge.registry.ModFluids;
import community.masterforge.registry.ModFluids.Metal;
import community.masterforge.tool.Embossment;
import community.masterforge.tool.Material;
import community.masterforge.tool.ToolComposition;
import community.masterforge.tool.ToolModifiers;
import community.masterforge.tool.ToolPartItem;
import community.masterforge.tool.ToolStacks;
import community.masterforge.tool.ToolType;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.ChargedProjectiles;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.server.ServerStartedEvent;

@EventBusSubscriber(modid = MasterForge.MOD_ID)
public final class Ae2CompatibilityCheck {
    @SubscribeEvent public static void checkStorage(ServerStartedEvent event) {
        var cellItem = BuiltInRegistries.ITEM.getValue(Identifier.fromNamespaceAndPath("ae2", "item_storage_cell_1k"));
        var stack = cellItem.getDefaultInstance();
        var cell = StorageCells.getCellInventory(stack, null);
        if(cell == null) throw new AssertionError("AE2 item cell was not registered");

        var composition = new ToolComposition(Material.BRONZE, Material.WOOD, Material.PAPER, java.util.Optional.of(Material.IRON));
        var tool = ToolStacks.createTool(composition, ToolType.HAMMER);
        var modifiers = new ToolModifiers(java.util.Map.of(ToolModifiers.Upgrade.DIAMOND, 1, ToolModifiers.Upgrade.HASTE, 9));
        tool.set(ModDataComponents.MODIFIERS.get(), modifiers);
        ToolStacks.applyComposition(tool, composition);
        tool.setDamageValue(25);

        var key = AEItemKey.of(tool);
        var source = IActionSource.empty();
        if(cell.insert(key, 1, Actionable.MODULATE, source) != 1) throw new AssertionError("AE2 rejected upgraded tool");
        var differentPlate = composition.withFourth(Material.OBSIDIAN);
        var differentTool = tool.copy();
        ToolStacks.applyComposition(differentTool, differentPlate);
        if(cell.insert(AEItemKey.of(differentTool), 1, Actionable.MODULATE, source) != 1) {
            throw new AssertionError("AE2 rejected a second plate variant");
        }
        var bow = ToolStacks.createTool(ToolType.CROSSBOW.composition(Material.COBALT, Material.WOOD, Material.STRING),
            ToolType.CROSSBOW);
        var loaded = bow.copy();
        var arrow = ToolStacks.createTool(ToolType.ARROW.composition(Material.MANYULLYN, Material.ICE, Material.FEATHER),
            ToolType.ARROW);
        arrow.set(ModDataComponents.EMBOSSMENT.get(), new Embossment(Material.IRON, ToolPartItem.Kind.ARROW_HEAD));
        arrow.setDamageValue(10);
        arrow.set(ModDataComponents.SHOT_WEAR.get(), 64);
        loaded.set(DataComponents.CHARGED_PROJECTILES, ChargedProjectiles.ofNonEmpty(java.util.List.of(arrow)));
        for(var weapon : java.util.List.of(bow, loaded)) {
            if(cell.insert(AEItemKey.of(weapon), 1, Actionable.MODULATE, source) != 1) {
                throw new AssertionError("AE2 rejected crossbow");
            }
        }
        cell.persist();
        var reloaded = StorageCells.getCellInventory(stack.copy(), null);
        if(reloaded.getAvailableStacks().keySet().size() != 4) {
            throw new AssertionError("AE2 merged hammers or crossbows with different components");
        }
        for(var expected : java.util.List.of(composition, differentPlate)) {
            var savedKey = reloaded.getAvailableStacks().keySet().stream()
                .filter(item -> item instanceof AEItemKey saved && expected.equals(saved.toStack().get(ModDataComponents.COMPOSITION.get())))
                .findFirst().orElseThrow();
            if(!(savedKey instanceof AEItemKey saved) || reloaded.extract(saved, 1, Actionable.MODULATE, source) != 1) {
                throw new AssertionError("AE2 did not return stored tool");
            }
            var restored = saved.toStack();
            if(!modifiers.equals(restored.get(ModDataComponents.MODIFIERS.get())) || restored.getDamageValue() != 25) {
                throw new AssertionError("AE2 storage altered tool data");
            }
        }
        for(var weapon : java.util.List.of(bow, loaded)) {
            var saved = reloaded.getAvailableStacks().keySet().stream()
                .filter(item -> item instanceof AEItemKey savedKey && ItemStack.matches(savedKey.toStack(), weapon))
                .findFirst().orElseThrow();
            if(reloaded.extract(saved, 1, Actionable.MODULATE, source) != 1) {
                throw new AssertionError("AE2 did not return the crossbow with its original ammunition data");
            }
        }
        System.out.println("AE2_COMPAT_PASSED: fourth parts, modifiers, wear and embossed arrows inside crossbows retained in a 1k cell");
        var fluidCell = BuiltInRegistries.ITEM.getValue(Identifier.fromNamespaceAndPath("ae2", "fluid_storage_cell_1k")).getDefaultInstance();
        var fluids = StorageCells.getCellInventory(fluidCell, null);
        var amounts = java.util.Map.of(
            Metal.GOLD, 37, Metal.COBALT, 241, Metal.BLOOD, 40, Metal.CLAY, 72, Metal.PURPLE_SLIME, 125,
            Metal.BLUE_SLIME, 137, Metal.KNIGHTSLIME, 72, Metal.MILK, 333, Metal.IRON, 72);
        if(fluids == null) throw new AssertionError("AE2 fluid cell was not registered");
        amounts.forEach((material, volume) -> {
            var fluid = AEFluidKey.of(ModFluids.source(material));
            if(fluids.insert(fluid, volume, Actionable.MODULATE, source) != volume) {
                throw new AssertionError("AE2 rejected " + material + " at " + volume + " mB");
            }
        });
        fluids.persist();
        var savedFluids = StorageCells.getCellInventory(fluidCell.copy(), null);
        if(savedFluids == null || savedFluids.getAvailableStacks().keySet().size() != amounts.size()) {
            throw new AssertionError("AE2 merged foundry fluids");
        }
        amounts.forEach((material, volume) -> {
            var fluid = AEFluidKey.of(ModFluids.source(material));
            if(savedFluids.extract(fluid, volume, Actionable.MODULATE, source) != volume) {
                throw new AssertionError("AE2 changed " + material + " volume");
            }
        });
        System.out.println("AE2_MOLTEN_CHECK_PASSED: nine registered fluids retain distinct identities and exact mB amounts");
        event.getServer().halt(false);
    }
}
