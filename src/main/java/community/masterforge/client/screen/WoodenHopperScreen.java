package community.masterforge.client.screen;

import community.masterforge.station.EquipmentSlots;
import community.masterforge.gadget.WoodenHopperMenu;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;

final class WoodenHopperScreen extends AbstractContainerScreen<WoodenHopperMenu> {
    WoodenHopperScreen(WoodenHopperMenu menu, Inventory inventory, Component title) {
        super(menu, inventory, title, 176, 133 + EquipmentSlots.HEIGHT);
        this.inventoryLabelY = 39;
    }

    @Override public void extractBackground(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float delta) {
        super.extractBackground(graphics, mouseX, mouseY, delta);
        int x = leftPos;
        int y = topPos;
        graphics.fill(x, y, x + imageWidth, y + imageHeight, 0xFF32251B);
        graphics.fill(x + 1, y + 1, x + imageWidth - 1, y + imageHeight - 1, 0xFFD6C4A7);
        for(var slot : getMenu().slots) {
            int sx = x + slot.x;
            int sy = y + slot.y;
            graphics.fill(sx - 1, sy - 1, sx + 17, sy + 17, 0xFF6B5846);
            graphics.fill(sx, sy, sx + 16, sy + 16, 0xFFAF9477);
        }
    }
}
