package community.masterforge.client.screen;

import community.masterforge.station.EquipmentSlots;
import community.masterforge.client.render.MoltenGeometry;

import com.mojang.blaze3d.platform.InputConstants;
import static community.masterforge.smeltery.SearedFurnaceMenu.PANEL_X;
import community.masterforge.smeltery.SearedFurnaceMenu;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.player.Inventory;

final class SearedFurnaceScreen extends AbstractContainerScreen<SearedFurnaceMenu> {
    private static final Identifier FRAME = Identifier.fromNamespaceAndPath("masterforge", "textures/gui/generic.png");
    private static final int SCROLL_X = 7 + 22 * SearedFurnaceMenu.COLUMNS;
    private static final int SCROLL_TRAVEL = 18 * SearedFurnaceMenu.ROWS - 17;
    private boolean dragging;

    SearedFurnaceScreen(SearedFurnaceMenu menu, Inventory inventory, Component title) {
        super(menu, inventory, title, PANEL_X + 176, 166 + EquipmentSlots.HEIGHT);
    }

    @Override public void extractBackground(GuiGraphicsExtractor g, int mouseX, int mouseY, float partialTick) {
        super.extractBackground(g, mouseX, mouseY, partialTick);
        g.fill(leftPos + PANEL_X, topPos, leftPos + imageWidth, topPos + imageHeight, 0xFF343F41);
        g.fill(leftPos + PANEL_X + 1, topPos + 1, leftPos + imageWidth - 1, topPos + 3, 0xFFAD8B50);
        for(int slot = SearedFurnaceMenu.VISIBLE; slot < menu.slots.size(); slot++) {
            var cell = menu.getSlot(slot);
            StationArt.slot(g, leftPos + cell.x, topPos + cell.y);
        }
        int rows = Math.clamp(menu.inputRows(), 1, SearedFurnaceMenu.ROWS);
        int gridHeight = rows * 18;
        int body = SCROLL_X - 7 + (menu.maxPage() == 0 ? 0 : 12);
        frame(g, 0, 0, 0, 0, 7, 7, 7, 7);
        frame(g, 7, 0, 7, 0, body, 7, 50, 7);
        frame(g, body + 7, 0, 57, 0, 7, 7, 7, 7);
        frame(g, 0, 7, 0, 7, 7, gridHeight, 7, 50);
        frame(g, body + 7, 7, 57, 7, 7, gridHeight, 7, 50);
        frame(g, 0, gridHeight + 7, 0, 57, 7, 7, 7, 7);
        frame(g, 7, gridHeight + 7, 7, 57, body, 7, 50, 7);
        frame(g, body + 7, gridHeight + 7, 57, 57, 7, 7, 7, 7);
        for(int i = 0; i < rows * SearedFurnaceMenu.COLUMNS; i++) {
            var slot = menu.getSlot(i);
            if(slot.isActive()) StationArt.slot(g, leftPos + slot.x, topPos + slot.y);
            int progress = menu.progress(i);
            if(!slot.hasItem()) continue;
            int bar = Math.max(1, progress * 16 / 1000);
            int color = progress >= 1000 ? 0xFF72CE9F : menu.burnFraction() <= 0 ? 0xFF899899 : 0xFFFFA647;
            g.fill(leftPos + slot.x - 4, topPos + slot.y + 16 - bar, leftPos + slot.x - 1, topPos + slot.y + 16, color);
        }
        if(menu.maxPage() > 0) {
            frame(g, SCROLL_X, 7, 43, 7, 12, 1, 12, 1);
            frame(g, SCROLL_X, 8, 43, 8, 12, gridHeight - 2, 12, 30);
            frame(g, SCROLL_X, gridHeight + 6, 43, 38, 12, 1, 12, 1);
            int thumb = menu.page() * SCROLL_TRAVEL / menu.maxPage();
            frame(g, SCROLL_X + 1, 8 + thumb, dragging ? 27 : 7, 25, 10, 15, 10, 15);
        }
        int heat = (int)Math.ceil(46 * menu.burnFraction());
        g.fill(leftPos + PANEL_X + 8, topPos + 53, leftPos + PANEL_X + 54, topPos + 56, 0xFF20292A);
        if(heat > 0) g.fill(leftPos + PANEL_X + 8, topPos + 53, leftPos + PANEL_X + 8 + heat, topPos + 56, 0xFFFFA647);
        g.fill(leftPos + PANEL_X + 70, topPos + 15, leftPos + PANEL_X + 84, topPos + 69, 0xFF20292A);
        int fuelBar = (int)(52L * menu.fuel() / Math.max(1, menu.fuelCapacity()));
        if(fuelBar > 0) {
            int x = leftPos + PANEL_X + 71;
            int bottom = topPos + 68;
            g.enableScissor(x, bottom - fuelBar, x + 12, bottom);
            var sprite = minecraft.getAtlasManager().get(MoltenGeometry.LAVA);
            for(int dy = 16; dy < fuelBar + 16; dy += 16) {
                g.blitSprite(RenderPipelines.GUI_TEXTURED, sprite, x, bottom - dy, 16, 16, 0xFFFFFFFF);
            }
            g.disableScissor();
        }
        if(menu.capacity() == 0) {
            g.textWithWordWrap(font, menu.diagnostic(), leftPos + PANEL_X + 8, topPos + 19, 60, 0xFFFFC291, false);
            if(isHovering(PANEL_X + 8, 18, 60, 48, mouseX, mouseY)) g.setTooltipForNextFrame(menu.diagnostic(), mouseX, mouseY);
        }
        if(isHovering(PANEL_X + 71, 16, 12, 52, mouseX, mouseY)) {
            g.setTooltipForNextFrame(Component.translatable("gui.masterforge.smeltery.fuel", menu.fuel(), menu.fuelCapacity()), mouseX, mouseY);
        }
    }

    private void frame(GuiGraphicsExtractor g, int x, int y, int u, int v, int width, int height, int sw, int sh) {
        g.blit(RenderPipelines.GUI_TEXTURED, FRAME, leftPos + x, topPos + y, u, v, width, height, sw, sh, 64, 64);
    }

    private void setPage(int row) {
        int page = Math.clamp(row, 0, menu.maxPage());
        if(page != menu.page()) minecraft.gameMode.handleInventoryButtonClick(menu.containerId, page);
    }

    private void dragTo(double y) {
        setPage((int)Math.round((y - topPos - 15) * menu.maxPage() / SCROLL_TRAVEL));
    }

    @Override public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
        if(event.button() == InputConstants.MOUSE_BUTTON_LEFT && menu.maxPage() > 0 && isHovering(SCROLL_X, 7, 12, 144, event.x(), event.y())) {
            dragging = true;
            dragTo(event.y());
            return true;
        }
        return super.mouseClicked(event, doubleClick);
    }

    @Override public boolean mouseDragged(MouseButtonEvent event, double dx, double dy) {
        if(!dragging) return super.mouseDragged(event, dx, dy);
        dragTo(event.y());
        return true;
    }

    @Override public boolean mouseReleased(MouseButtonEvent event) {
        if(!dragging) return super.mouseReleased(event);
        dragging = false;
        return true;
    }

    @Override public boolean mouseScrolled(double x, double y, double sx, double sy) {
        if(sy != 0 && menu.maxPage() > 0 && isHovering(0, 0, PANEL_X, 158, x, y)) {
            setPage(menu.page() + (sy < 0 ? 1 : -1));
            return true;
        }
        return super.mouseScrolled(x, y, sx, sy);
    }

    @Override protected void extractLabels(GuiGraphicsExtractor g, int x, int y) {
        g.text(font, title, PANEL_X + 8, 6, 0xFFF4E9D3, false);
        g.text(font, playerInventoryTitle, PANEL_X + 8, 73, 0xFFF4E9D3, false);
    }
}
