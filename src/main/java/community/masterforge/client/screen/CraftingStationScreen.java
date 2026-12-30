package community.masterforge.client.screen;

import community.masterforge.station.EquipmentSlots;
import community.masterforge.station.CraftingStationMenu;
import community.masterforge.station.StationTabs;
import net.aquiferic.diversitycore.client.screen.GuiSprites;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;

final class CraftingStationScreen extends AbstractContainerScreen<CraftingStationMenu> {
    CraftingStationScreen(CraftingStationMenu menu, Inventory inventory, Component title) {
        super(menu, inventory, title, 176 + menu.mainX(), 166 + EquipmentSlots.HEIGHT);
        inventoryLabelY -= EquipmentSlots.HEIGHT;
        titleLabelX += menu.mainX();
        inventoryLabelX += menu.mainX();
    }

    @Override public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
        return StationArt.clickTab(minecraft, menu.containerId, menu.stationTabs(), StationTabs.CRAFTING_STATION,
            leftPos + menu.mainX() + 4, topPos - 20, event) || super.mouseClicked(event, doubleClick);
    }

    @Override public void extractBackground(GuiGraphicsExtractor g, int mouseX, int mouseY, float time) {
        super.extractBackground(g, mouseX, mouseY, time);
        int main = leftPos + menu.mainX();
        StationArt.tabs(g, main + 4, topPos - 20, menu.stationTabs(), StationTabs.CRAFTING_STATION, mouseX, mouseY);
        StationArt.panel(g, menu, leftPos, topPos, menu.mainX(), imageHeight);
        StationArt.slots(g, menu, leftPos, topPos, CraftingStationMenu.GRID_START, 9);
        StationArt.result(g, menu.getSlot(0), leftPos, topPos);
        if (menu.chestSlots() > 0) {
            int height = 26 + 18 * Math.ceilDiv(menu.chestSlots(), 9);
            MsfWidgets.slice(g, GuiSprites.PANEL, leftPos, topPos, 176, height);
            g.text(font, Component.translatable("container.chest"), leftPos + 8, topPos + 6, StationArt.INK, false);
            StationArt.slots(g, menu, leftPos, topPos, CraftingStationMenu.PLAYER_START + Inventory.INVENTORY_SIZE, menu.chestSlots());
        }
    }

    @Override protected void extractLabels(GuiGraphicsExtractor g, int x, int y) {
        g.text(font, title, titleLabelX, titleLabelY, StationArt.INK, false);
        g.text(font, playerInventoryTitle, inventoryLabelX, inventoryLabelY, StationArt.INK, false);
    }
}
