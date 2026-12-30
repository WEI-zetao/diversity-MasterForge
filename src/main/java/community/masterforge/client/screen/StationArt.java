package community.masterforge.client.screen;

import com.mojang.blaze3d.platform.InputConstants;
import community.masterforge.MasterForge;
import community.masterforge.station.EquipmentSlots;
import net.aquiferic.diversitycore.client.screen.GuiSprites;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.Slot;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.resources.Identifier;

final class StationArt {
    private StationArt() {}

    static final int INK = 0xFF574034;

    // The seared furnace retains its original gray slots.
    static void slot(GuiGraphicsExtractor g, int x, int y) {
        g.blit(RenderPipelines.GUI_TEXTURED, Identifier.fromNamespaceAndPath(MasterForge.MOD_ID, "textures/gui/blank.png"),
            x - 1, y - 1, 7, 83, 18, 18, 256, 256);
    }

    static void panel(GuiGraphicsExtractor g, AbstractContainerMenu menu, int left, int top, int offset, int height) {
        int main = left + offset;
        MsfWidgets.slice(g, GuiSprites.PANEL, main, top, 176, height);
        MsfWidgets.region(g, GuiSprites.PLAYER_INVENTORY, main + 7, top + height - EquipmentSlots.HEIGHT - 83);
        slots(g, menu, left, top, menu.slots.size() - EquipmentSlots.COUNT, EquipmentSlots.COUNT);
    }

    static void slots(GuiGraphicsExtractor g, AbstractContainerMenu menu, int left, int top, int first, int count) {
        for (int i = first; i < first + count; i++) {
            var cell = menu.getSlot(i);
            MsfWidgets.region(g, GuiSprites.SLOT, left + cell.x - 1, top + cell.y - 1);
        }
    }

    static void result(GuiGraphicsExtractor g, Slot slot, int left, int top) {
        int x = left + slot.x, y = top + slot.y;
        MsfWidgets.region(g, GuiSprites.BIG_SLOT, x - 5, y - 5);
        MsfWidgets.forgeIcon(g, slot.hasItem() ? MsfWidgets.READY : MsfWidgets.WAITING, x - 34, y);
    }

    private static final String[] TABS={"stencil","parts","tools","patterns","storage","forge","crafting"};

    static void tabs(GuiGraphicsExtractor g, int x, int y, int mask, int selected, int mx, int my) {
        var blocks = community.masterforge.station.StationTabs.blocks();
        int left = x;
        for(int i = 0; i < blocks.size(); i++) {
            if((mask & (1 << i)) == 0) continue;
            MsfWidgets.slice(g, i == selected ? GuiSprites.TAB_VERTICAL_ACTIVE : GuiSprites.TAB_VERTICAL,
                left, y, 22, 21);
            g.item(new net.minecraft.world.item.ItemStack(blocks.get(i)), left + 3, y + 3);
            if(mx>=left && mx<left+22 && my>=y && my<y+21) {
                g.setComponentTooltipForNextFrame(net.minecraft.client.Minecraft.getInstance().font, java.util.List.of(
                    blocks.get(i).getName(),net.minecraft.network.chat.Component.translatable("gui.masterforge.tab."+TABS[i])
                        .withStyle(net.minecraft.ChatFormatting.GRAY)),mx,my);
            }
            left += 23;
        }
    }

    static boolean clickTab(net.minecraft.client.Minecraft minecraft, int container, int mask, int selected,
            int left, int top, net.minecraft.client.input.MouseButtonEvent event) {
        if(event.button() != InputConstants.MOUSE_BUTTON_LEFT || event.y() < top || event.y() >= top + 21 || event.x() < left) return false;
        int visible = (int)(event.x() - left) / 23;
        for(int index = 0; index < community.masterforge.station.StationTabs.blocks().size(); index++) {
            if((mask & (1 << index)) == 0) continue;
            if(visible-- != 0) continue;
            if(index == selected) return false;
            minecraft.getSoundManager().play(net.minecraft.client.resources.sounds.SimpleSoundInstance.forUI(net.minecraft.sounds.SoundEvents.UI_BUTTON_CLICK,1F));
            minecraft.gameMode.handleInventoryButtonClick(container, community.masterforge.station.StationTabs.FIRST_BUTTON + index);
            return true;
        }
        return false;
    }
}
