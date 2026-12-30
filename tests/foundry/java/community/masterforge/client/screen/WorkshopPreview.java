package community.masterforge.client.screen;

import com.mojang.blaze3d.platform.InputConstants;
import community.masterforge.registry.ModDataComponents;
import community.masterforge.station.ToolStationMenu;
import community.masterforge.tool.ToolComposition;
import community.masterforge.tool.ToolStacks;
import community.masterforge.parts.PartStorageMenu;
import community.masterforge.parts.PartTableMenu;
import community.masterforge.registry.ModBlocks;
import community.masterforge.registry.ModItems;
import community.masterforge.registry.ModParts;
import community.masterforge.station.CraftingStationMenu;
import community.masterforge.tool.Material;
import community.masterforge.tool.ToolPartItem.Kind;
import community.masterforge.tool.ToolType;
import io.netty.buffer.Unpooled;
import java.io.IOException;
import net.aquiferic.diversitycore.client.screen.widgets.ChoiceGrid;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Screenshot;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.client.input.MouseButtonInfo;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.inventory.ContainerLevelAccess;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

/** Client fixtures use local menus and do not send container actions to the server. */
public final class WorkshopPreview {
    private static final String[] PAGES = {"tools", "stencil", "builder", "patterns", "parts", "crafting", "katana", "part-tooltip"};
    private static int page = -1, ticks;
    private static volatile boolean saved;

    public static boolean active() { return page >= 0; }

    public static void start(Minecraft game, ToolStationScreen screen) {
        var area = screen.jeiExtraAreas().getFirst();
        int x = area.getX() + area.getWidth() - 5, y = area.getY() + 6;
        var buttons = grid(screen).children();
        var first = buttons.getFirst();
        var last = buttons.getLast();
        if (!first.visible || last.visible || !screen.mouseScrolled(x - 10, y, 0, -1) || first.visible || first.active)
            throw new AssertionError("Scrolled-out repair button still available");
        if (!screen.mouseScrolled(x - 10, y, 0, 1) || !first.visible || !first.active)
            throw new AssertionError("Cannot scroll back to repair");
        checkNavigation(game, screen);
        var down = new MouseButtonEvent(x, y, new MouseButtonInfo(InputConstants.MOUSE_BUTTON_LEFT, 0));
        var end = new MouseButtonEvent(x, y + 100, down.buttonInfo());
        if (!screen.mouseClicked(down, false) || !screen.mouseDragged(end, 0, 100)
                || !screen.mouseReleased(end) || !last.visible || first.visible)
            throw new AssertionError("Cannot drag to the last armor recipe");
        var menu = screen.getMenu();
        var armor = menu.getSlot(0).getItem();
        var icons = ToolStationScreen.partIcons(armor, armor.get(ModDataComponents.COMPOSITION.get()));
        if (icons.size() != 3 || !icons.get(0).is(ModParts.part(Material.COBALT, Kind.CHESTPLATE_CORE).getItem())
                || !icons.get(1).is(ModParts.part(Material.IRON, Kind.ARMOR_PLATING).getItem())
                || !icons.get(2).is(ModParts.part(Material.COPPER, Kind.ARMOR_TRIM).getItem()))
            throw new AssertionError("Incorrect armor part order or materials");
        var two = new ToolComposition(Material.IRON, Material.WOOD, Material.WOOD);
        if (ToolStationScreen.partIcons(ToolStacks.createTool(two, ToolType.FRY_PAN), two).size() != 2)
            throw new AssertionError("A two-part tool should not display a binding");
        menu.getSlot(0).set(ItemStack.EMPTY);
        menu.getSlot(1).set(ItemStack.EMPTY);
        if (!menu.clickMenuButton(game.player, ToolType.PICKAXE.ordinal() + 1))
            throw new AssertionError("Cannot select pickaxe");
        page = 0;
        System.out.println("WORKSHOP_SCROLL_PASSED");
    }

    private static ChoiceGrid<?> grid(Screen screen) {
        for (var child : screen.children()) if (child instanceof ChoiceGrid<?> grid) return grid;
        throw new AssertionError("No choice grid on " + screen);
    }

    private static void move(Screen screen, int key, Button expected) {
        // SDL navigation keys use the scancode with the keycode mask.
        if (!screen.keyPressed(new KeyEvent(key, key | (1 << 30), 0)) || screen.getFocused() != grid(screen) || grid(screen).getFocused() != expected
                || !expected.visible || !expected.active || !expected.isFocused())
            throw new AssertionError("Unexpected grid focus after key " + key + ", expected " + expected.getMessage());
    }

    private static void checkNavigation(Minecraft game, ToolStationScreen screen) {
        var buttons = grid(screen).children();
        var name = screen.children().stream().filter(EditBox.class::isInstance).findFirst().orElseThrow();
        screen.setFocused(name);
        screen.keyPressed(new KeyEvent(InputConstants.KEY_RIGHT, 1073741903, 0));
        if (!buttons.getFirst().visible || screen.getFocused() != name) throw new AssertionError("Arrow left name box");
        screen.setFocused(null);
        move(screen, InputConstants.KEY_RIGHT, buttons.get(1));
        move(screen, InputConstants.KEY_LEFT, buttons.getFirst());
        move(screen, InputConstants.KEY_LEFT, buttons.getFirst());
        move(screen, InputConstants.KEY_UP, buttons.getFirst());
        int columns = (int) buttons.stream().filter(b -> b.visible && b.getY() == buttons.getFirst().getY()).count();
        for (int row = 1; row < 4; row++) move(screen, InputConstants.KEY_DOWN, buttons.get(row * columns));
        if (!buttons.getFirst().visible) throw new AssertionError("Paged before leaving the bottom row");
        move(screen, InputConstants.KEY_DOWN, buttons.get(4 * columns));
        if (buttons.getFirst().visible) throw new AssertionError("Failed to page down at the bottom edge");
        for (int row = 3; row >= 1; row--) move(screen, InputConstants.KEY_UP, buttons.get(row * columns));
        if (buttons.getFirst().visible) throw new AssertionError("Paged before leaving the top row");
        move(screen, InputConstants.KEY_UP, buttons.getFirst());
        grid(screen).setFocused(buttons.get(4 * columns - 1));
        move(screen, InputConstants.KEY_RIGHT, buttons.get(4 * columns - 1));
        move(screen, InputConstants.KEY_DOWN, buttons.getLast());
        move(screen, InputConstants.KEY_DOWN, buttons.getLast());
        move(screen, InputConstants.KEY_PAGEUP, buttons.get((buttons.size() - 1) % columns));
        move(screen, InputConstants.KEY_PAGEDOWN, buttons.getLast());
        move(screen, InputConstants.KEY_PAGEUP, buttons.get((buttons.size() - 1) % columns));
        if (screen.getMenu().mode() != 0) throw new AssertionError("Browsing changed the active recipe");
        screen.setFocused(null);

        var narrow = ToolSelector.create(screen.getMenu(), game, 72, 0);
        checkMove(narrow, 11, InputConstants.KEY_DOWN, 14);
        if (narrow.children().get(11).visible) throw new AssertionError("Previous page still visible");
        checkMove(narrow, 14, InputConstants.KEY_UP, 11);
        checkMove(narrow, 4, InputConstants.KEY_PAGEDOWN, 16);
        var single = ToolSelector.create(new ToolStationMenu(97, game.player.getInventory()), game, 112, 0);
        if (!single.children().getLast().visible) throw new AssertionError("Single-page layout");
        checkMove(single, 4, InputConstants.KEY_RIGHT, 4);
        checkMove(single, 0, InputConstants.KEY_DOWN, 5);
        System.out.println("WORKSHOP_NAVIGATION_PASSED");
    }

    private static void checkMove(ChoiceGrid<?> grid, int from, int key, int to) {
        grid.setFocused(grid.children().get(from));
        if (!grid.keyPressed(new KeyEvent(key, key | (1 << 30), 0)) || grid.getFocused() != grid.children().get(to)
                || !grid.children().get(to).isActive()) throw new AssertionError("Cannot navigate " + from + " -> " + to);
    }

    public static boolean advance(Minecraft game) {
        if (saved) {
            saved = false;
            if (++page == PAGES.length) return true;
            open(game);
            ticks = 0;
        }
        if (++ticks == 7) {
            var path = game.gameDirectory.toPath().resolve("workshop-" + PAGES[page] + ".png");
            Screenshot.takeScreenshot(game.gameRenderer.mainRenderTarget(), image -> {
                try (image) {
                    image.writeToFile(path);
                    saved = true;
                } catch (IOException e) {
                    throw new IllegalStateException(e);
                }
            });
        }
        return false;
    }

    private static void open(Minecraft game) {
        var inventory = game.player.getInventory();
        if (page == 6) {
            var menu = new ToolStationMenu(96, inventory, ContainerLevelAccess.NULL, true);
            menu.setData(0, 127);
            var parts = new ToolComposition(Material.MANYULLYN, Material.WOOD, Material.IRON).withFourth(Material.COBALT);
            var katana = ToolStacks.createTool(parts, ToolType.KATANA);
            var icons = ToolStationScreen.partIcons(katana, parts);
            if (icons.size() != 4 || icons.stream().anyMatch(ItemStack::isEmpty)
                    || !icons.getFirst().is(ModParts.part(Material.MANYULLYN, Kind.SMALL_BLADE).getItem())
                    || !icons.getLast().is(ModParts.part(Material.COBALT, Kind.TOUGH_BINDING).getItem()))
                throw new AssertionError("Missing blade or fourth part");
            menu.getSlot(0).set(katana);
            game.gui.setScreen(new ToolStationScreen(menu, inventory, ModBlocks.TOOL_FORGE.get().getName()));
            System.out.println("WORKSHOP_PART_ICONS_PASSED");
        } else if (page == 7) {
            var area = ((ToolStationScreen) game.gui.screen()).jeiExtraAreas().getLast();
            var window = game.getWindow();
            double x = area.getX() + 17;
            double y = area.getY() + 19 + 4 * (game.font.lineHeight + 2);
            game.mouseHandler.onMove(window.handle(), x * window.getScreenWidth() / window.getGuiScaledWidth(),
                y * window.getScreenHeight() / window.getGuiScaledHeight(), 0, 0);
        } else if (page <= 2) {
            boolean stencil = page == 1;
            var menu = new PartTableMenu(93, inventory, ContainerLevelAccess.NULL, stencil);
            menu.setData(0, 127);
            menu.getSlot(0).set(ModItems.BLANK_PATTERN.get().getDefaultInstance());
            if (!stencil) menu.getSlot(1).set(new ItemStack(Items.OAK_PLANKS, 6));
            if (!menu.clickMenuButton(game.player, Kind.HEAD.ordinal())) throw new AssertionError("Cannot select pattern");
            var title = (stencil ? ModBlocks.STENCIL_TABLE : ModBlocks.PART_BUILDER).get().getName();
            var screen = new PartTableScreen(menu, inventory, title);
            game.gui.setScreen(screen);
            var buttons = grid(screen).children();
            move(screen, InputConstants.KEY_RIGHT, buttons.get(1));
            move(screen, InputConstants.KEY_DOWN, buttons.get(5));
            if (menu.selection() != Kind.HEAD.ordinal()) throw new AssertionError("Browsing changed the pattern");
            screen.setFocused(null);
            System.out.println("PATTERN_GRID_PASSED stencil=" + stencil);
        } else if (page <= 4) {
            boolean patterns = page == 3;
            var menu = new PartStorageMenu(94, inventory, new SimpleContainer(27), patterns);
            menu.setData(0, 127);
            int i = 0;
            for (var kind : new Kind[]{Kind.HEAD, Kind.AXE_HEAD, Kind.SMALL_BLADE, Kind.HELMET_CORE})
                menu.getSlot(i++).set(patterns ? ModParts.pattern(kind) : ModParts.part(Material.IRON, kind));
            var title = (patterns ? ModBlocks.PATTERN_CHEST : ModBlocks.PART_CHEST).get().getName();
            game.gui.setScreen(new PartStorageScreen(menu, inventory, title));
        } else {
            var buf = new RegistryFriendlyByteBuf(Unpooled.buffer(), game.level.registryAccess());
            CraftingStationMenu menu;
            try {
                buf.writeVarInt(27);
                menu = new CraftingStationMenu(95, inventory, buf);
            } finally {
                buf.release();
            }
            menu.setData(0, 127);
            menu.getSlot(46).set(new ItemStack(Items.OAK_LOG, 16));
            menu.getSlot(1).set(Items.OAK_LOG.getDefaultInstance());
            menu.getSlot(0).set(new ItemStack(Items.OAK_PLANKS, 4));
            game.gui.setScreen(new CraftingStationScreen(menu, inventory, ModBlocks.CRAFTING_STATION.get().getName()));
        }
    }
}
