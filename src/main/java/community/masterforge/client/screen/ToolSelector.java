package community.masterforge.client.screen;

import community.masterforge.registry.ModDataComponents;
import community.masterforge.station.ToolStationMenu;
import community.masterforge.tool.Material;
import community.masterforge.tool.ToolComposition;
import community.masterforge.tool.ToolStacks;
import community.masterforge.tool.ToolType;
import java.util.ArrayList;
import net.aquiferic.diversitycore.client.screen.widgets.ChoiceGrid;
import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;

/** Only the forge's available modes, icons and menu actions belong here. */
final class ToolSelector {
    private ToolSelector() {}

    static ChoiceGrid<Integer> create(ToolStationMenu menu, Minecraft game, int left, int top) {
        int width = Math.min(112, left);
        int columns = Math.clamp((width - 12) / 18, 1, 5);
        var entries = new ArrayList<ChoiceGrid.Entry<Integer>>();
        if (!menu.armorForge()) {
            entries.add(new ChoiceGrid.Entry<>(0, Component.translatable("gui.masterforge.station.repair"),
                (g, x, y) -> MsfWidgets.forgeIcon(g, MsfWidgets.ANVIL, x, y)));
            var types = ToolType.values();
            for (int mode = 1; mode <= ToolStationMenu.LAST_ARMOR_MODE; mode++) {
                if (!menu.supportsMode(mode)) continue;
                var icon = mode >= ToolStationMenu.FIRST_ARMOR_MODE
                    ? ToolStationMenu.armorIcon(mode) : ToolStacks.toolItem(types[mode - 1]).getDefaultInstance();
                var label = icon.getHoverName();
                icon.set(ModDataComponents.COMPOSITION.get(), new ToolComposition(Material.IRON, Material.COBALT, Material.COPPER));
                entries.add(new ChoiceGrid.Entry<>(mode, label, (g, x, y) -> g.item(icon, x, y)));
            }
        }
        return new ChoiceGrid<>(left - width, top, width, columns, 4, entries, menu::mode, mode -> {
            if (menu.clickMenuButton(game.player, mode)) game.gameMode.handleInventoryButtonClick(menu.containerId, mode);
        }, MsfWidgets.GRID_SKIN);
    }
}
