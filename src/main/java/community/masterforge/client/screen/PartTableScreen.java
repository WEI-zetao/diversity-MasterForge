package community.masterforge.client.screen;

import community.masterforge.station.EquipmentSlots;
import community.masterforge.registry.ModParts;
import community.masterforge.parts.PartTableMenu;
import community.masterforge.parts.PartProduction;
import community.masterforge.tool.ToolPartItem.Kind;
import net.aquiferic.diversitycore.client.screen.GuiSprites;
import net.aquiferic.diversitycore.client.screen.widgets.ChoiceGrid;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;

public final class PartTableScreen extends AbstractContainerScreen<PartTableMenu> {
    public PartTableScreen(PartTableMenu menu, Inventory inventory, Component title) {
        super(menu, inventory, title, 176, 166 + EquipmentSlots.HEIGHT);
    }

    private ChoiceGrid<Kind> patterns;

    @Override protected void init() {
        super.init();
        int width = Math.min(92, leftPos);
        var entries = java.util.Arrays.stream(Kind.values())
            .map(kind -> ChoiceGrid.Entry.item(kind, ModParts.pattern(kind))).toList();
        patterns = addRenderableWidget(new ChoiceGrid<>(leftPos - width, topPos, width, 4, 8, entries,
            () -> menu.selection() < 0 ? null : Kind.values()[menu.selection()], kind -> {
                int id = kind.ordinal();
                if (menu.clickMenuButton(minecraft.player, id))
                    minecraft.gameMode.handleInventoryButtonClick(menu.containerId, id);
            }, MsfWidgets.GRID_SKIN));
        updatePatterns();
    }

    @Override protected void containerTick() {
        super.containerTick();
        updatePatterns();
    }

    private void updatePatterns() {
        boolean showAll = menu.stencil || menu.hasBlankPattern();
        patterns.filter(kind -> showAll || menu.hasStoredPattern(kind), showAll || !menu.getSlot(0).hasItem());
    }

    @Override public boolean keyPressed(KeyEvent event) {
        return patterns.startNavigation(this, event) || super.keyPressed(event);
    }

    @Override public boolean mouseScrolled(double x, double y, double sx, double sy) {
        return patterns.mouseScrolled(x, y, sx, sy) || super.mouseScrolled(x, y, sx, sy);
    }

    @Override protected boolean hasClickedOutside(double x, double y, int left, int top) {
        return !isHovering(-patterns.getWidth(), 0, patterns.getWidth(), patterns.getHeight(), x, y)
            && super.hasClickedOutside(x, y, left, top);
    }

    @Override public boolean mouseClicked(net.minecraft.client.input.MouseButtonEvent event, boolean doubleClick) {
        return StationArt.clickTab(minecraft, menu.containerId, menu.stationTabs(), menu.stencil ? 0 : 1,
            leftPos + 4, topPos - 20, event) || super.mouseClicked(event, doubleClick);
    }

    @Override public void extractBackground(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float partialTick) {
        super.extractBackground(graphics, mouseX, mouseY, partialTick);
        StationArt.tabs(graphics, leftPos + 4, topPos - 20, menu.stationTabs(), menu.stencil ? 0 : 1, mouseX, mouseY);
        StationArt.panel(graphics, menu, leftPos, topPos, 0, imageHeight);
        int result = menu.stencil ? 1 : 2;
        StationArt.slots(graphics, menu, leftPos, topPos, 0, result);
        StationArt.result(graphics, menu.getSlot(result), leftPos, topPos);
        MsfWidgets.inset(graphics, leftPos + 6, topPos + 50, 164, 19);
        var kind = menu.stencil ? null : menu.activePattern();
        var cut = kind == null ? null : PartProduction.cut(minecraft.level.registryAccess(), kind, menu.getSlot(1).getItem());
        var hint = hint(kind, cut);
        boolean clipped = font.width(hint) > 151;
        var text = clipped ? font.plainSubstrByWidth(hint.getString(), 151 - font.width("...")) + "..." : hint.getString();
        graphics.text(font, text, leftPos + 88 - font.width(text) / 2, topPos + 56, 0xFFFFE3A2, false);
        if (clipped && isHovering(6, 50, 164, 19, mouseX, mouseY))
            graphics.setTooltipForNextFrame(hint, mouseX, mouseY);
        if (cut != null && cut.offcuts() > 0) {
            var offcuts = cut.offcutStack();
            MsfWidgets.region(graphics, GuiSprites.SLOT, leftPos + 131, topPos + 24);
            graphics.item(offcuts, leftPos + 132, topPos + 25);
            graphics.itemDecorations(font, offcuts, leftPos + 132, topPos + 25);
            if (isHovering(132, 25, 16, 16, mouseX, mouseY))
                graphics.setTooltipForNextFrame(font, offcuts, mouseX, mouseY);
        }
    }

    @Override protected void extractLabels(GuiGraphicsExtractor g, int x, int y) {
        g.text(font, title, 8, 6, StationArt.INK, false);
        g.text(font, playerInventoryTitle, 8, 73, StationArt.INK, false);
    }

    public java.util.List<net.minecraft.client.renderer.Rect2i> jeiExtraAreas() {
        return java.util.List.of(new net.minecraft.client.renderer.Rect2i(leftPos - patterns.getWidth(), topPos, patterns.getWidth(), patterns.getHeight()),
                new net.minecraft.client.renderer.Rect2i(leftPos,topPos-21,176,21));
    }

    private Component hint(Kind kind, PartProduction.Cut cut) {
        if(menu.stencil) {
            if(!menu.getSlot(0).hasItem()) return Component.translatable("gui.masterforge.stencil.blank");
            return menu.selection() < 0 ? Component.translatable("gui.masterforge.stencil.choose")
                : ModParts.pattern(Kind.values()[menu.selection()]).getHoverName();
        }
        if(kind == null) return Component.translatable(menu.hasBlankPattern() || patterns.getHeight() > 0
            ? "gui.masterforge.stencil.choose" : "gui.masterforge.builder.help");
        if (cut == null) {
            var stock = PartProduction.stock(minecraft.level.registryAccess(), kind, menu.getSlot(1).getItem());
            return stock == null ? Component.translatable("gui.masterforge.builder.material_slot")
                : Component.translatable("gui.masterforge.builder.need", PartProduction.count(kind, stock));
        }
        if (cut.offcuts() > 0)
            return Component.translatable("gui.masterforge.builder.offcut", cut.consumed(), cut.offcuts());
        return Component.translatable(menu.hasBlankPattern() ? "gui.masterforge.builder.blank_cost"
            : "gui.masterforge.builder.cost", cut.consumed());
    }
}