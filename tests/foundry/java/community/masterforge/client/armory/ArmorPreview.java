package community.masterforge.client.armory;

import community.masterforge.registry.ModDataComponents;
import community.masterforge.registry.ModParts;
import community.masterforge.registry.ModItems;
import net.minecraft.world.item.Items;
import community.masterforge.registry.ModBlocks;
import community.masterforge.client.screen.ToolStationScreen;
import community.masterforge.client.screen.WorkshopPreview;
import community.masterforge.station.ToolStationMenu;
import community.masterforge.tool.Material;
import community.masterforge.tool.ModularArmor;
import community.masterforge.tool.ToolPartItem.Kind;
import community.masterforge.tool.ToolStacks;
import community.masterforge.tool.ToolType;
import java.io.IOException;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Screenshot;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.renderer.entity.state.AvatarRenderState;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.inventory.ContainerLevelAccess;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.CraftingInput;
import net.minecraft.world.item.enchantment.Enchantments;
import org.joml.Quaternionf;
import org.joml.Vector3f;

/** Render the worn layers, both item states and their palettes without equipping the test player. */
final class ArmorPreview extends Screen {
    private record Set(Material core, Material plate, Material trim, int angle) {
        ItemStack piece(Kind kind) {
            return ModularArmor.assemble(CraftingInput.of(3, 1, List.of(ModParts.part(core, kind),
                ModParts.part(plate, Kind.ARMOR_PLATING), ModParts.part(trim, Kind.ARMOR_TRIM))));
        }
    }

    private static final List<Set> SETS = List.of(
        new Set(Material.MANYULLYN, Material.MANYULLYN, Material.MANYULLYN, 180),
        new Set(Material.COBALT, Material.IRON, Material.COPPER, 158),
        new Set(Material.IRON, Material.MANYULLYN, Material.WOOD, 218),
        new Set(Material.MANYULLYN, Material.COPPER, Material.COBALT, 18));
    private final List<Set> sets;
    private final List<List<ItemStack>> armor;
    private final boolean compareGlint;
    private final List<List<ItemStack>> tools = SETS.stream()
        .map(set -> List.of(ToolType.SWORD, ToolType.PICKAXE, ToolType.AXE, ToolType.SHOVEL).stream()
            .map(type -> sampleTool(type, set.core, set.trim, set.plate)).toList()).toList();
    private int frames;

    static ItemStack sampleTool(ToolType type, Material head, Material handle, Material binding) {
        var stack = ToolStacks.toolItem(type).getDefaultInstance();
        stack.set(ModDataComponents.COMPOSITION.get(), type.composition(head, handle, binding));
        return stack;
    }

    private ArmorPreview(Minecraft game, boolean compareGlint) {
        super(Component.literal("MasterForge"));
        this.compareGlint = compareGlint;
        var iron = new Set(Material.IRON, Material.IRON, Material.IRON, 180);
        sets = compareGlint ? List.of(iron, iron, SETS.get(1), SETS.get(1)) : SETS;
        armor = sets.stream().map(set -> ModularArmor.CORES.stream().map(set::piece).toList()).toList();
        if (compareGlint) {
            var protection = game.level.registryAccess().lookupOrThrow(Registries.ENCHANTMENT).getOrThrow(Enchantments.PROTECTION);
            for (int i = 1; i < armor.size(); i += 2) {
                for (var stack : armor.get(i)) stack.enchant(protection, 1);
            }
        }
    }

    private static int stationTicks;
    private static volatile boolean finished;

    private static void showStation(Minecraft game) {
        var inventory = game.player.getInventory();
        var menu = new ToolStationMenu(92, inventory, ContainerLevelAccess.NULL, true);
        menu.setData(0, 127);
        var screen = new ToolStationScreen(menu, inventory, ModBlocks.TOOL_FORGE.get().getName());
        game.gui.setScreen(screen);
        for (int mode : new int[]{ToolStationMenu.FIRST_ARMOR_MODE, 0, ToolStationMenu.LAST_ARMOR_MODE,
                ToolType.SWORD.ordinal() + 1, ToolStationMenu.FIRST_ARMOR_MODE + 1}) {
            if (!menu.clickMenuButton(game.player, mode)) throw new AssertionError("Cannot switch to " + mode);
            var area = screen.jeiExtraAreas().getFirst();
            int x = area.getX() + area.getWidth() / 2;
            int y = area.getY() + 160;
            if (area.contains(x, y) != menu.armorMode() || screen.mouseScrolled(x, y, 0, 1) != menu.armorMode())
                throw new AssertionError("Unexpected preview bounds or scroll input in mode " + mode);
            if (menu.armorMode()) screen.mouseScrolled(x, y, 0, -1);
        }
        var materials = List.of(Material.COBALT, Material.IRON, Material.COPPER);
        var parts = ModularArmor.parts(1);
        for (int i = 0; i < parts.size(); i++) menu.getSlot(i).set(ModParts.part(materials.get(i), parts.get(i)));
        if (!menu.getSlot(menu.inputCount()).getItem().is(ModularArmor.item(1)))
            throw new AssertionError("Armor preview has no result");
        System.out.println("STATION_TRY_ON_PASSED");
    }

    private static void showRepair(Minecraft game, ToolStationScreen screen) {
        var menu = screen.getMenu();
        var result = menu.getSlot(menu.inputCount());
        var armor = result.getItem().copy();
        menu.clickMenuButton(game.player, 0);
        for (int i = 0; i < menu.visibleInputCount(); i++) menu.getSlot(i).set(ItemStack.EMPTY);
        var area = screen.jeiExtraAreas().getFirst();
        int x = area.getX() + area.getWidth() / 2;
        int y = area.getY() + 160;
        var worn = armor.copy();
        worn.setDamageValue(80);
        menu.getSlot(3).set(worn);
        if (!screen.mouseScrolled(x, y, 0, 1) || !screen.jeiExtraAreas().getFirst().contains(x, y))
            throw new AssertionError("Armor in secondary repair slot not previewed");
        screen.mouseScrolled(x, y, 0, -1);
        menu.getSlot(1).set(ModItems.COBALT_INGOT.get().getDefaultInstance());
        if (!result.getItem().is(armor.getItem()) || result.getItem().getDamageValue() >= worn.getDamageValue())
            throw new AssertionError("Missing repair preview result");
        stationTicks = 0;
        System.out.println("STATION_REPAIR_PASSED");
    }

    private static void showUpgrade(ToolStationScreen screen) {
        var menu = screen.getMenu();
        var result = menu.getSlot(menu.inputCount());
        var armor = result.getItem().copy();
        var area = screen.jeiExtraAreas().getFirst();
        int x = area.getX() + area.getWidth() / 2;
        int y = area.getY() + 160;
        menu.getSlot(1).set(ItemStack.EMPTY);
        if (result.hasItem() || !screen.jeiExtraAreas().getFirst().contains(x, y))
            throw new AssertionError("Removing repair reagent should keep only the original preview");
        menu.getSlot(3).set(ItemStack.EMPTY);
        if (screen.mouseScrolled(x, y, 0, 1) || screen.jeiExtraAreas().getFirst().contains(x, y))
            throw new AssertionError("Preview did not close on removing armor");
        menu.getSlot(0).set(armor);
        menu.getSlot(1).set(Items.IRON_BLOCK.getDefaultInstance());
        var upgraded = result.getItem();
        var slot = ((ModularArmor) armor.getItem()).armorSlot();
        if (!upgraded.is(armor.getItem()) || (ArmoryVisuals.ARMOR.get()
                && ForgedShells.model(armor, slot) == ForgedShells.model(upgraded, slot)))
            throw new AssertionError("Protection should add arm guards to the result");
        stationTicks = 0;
        System.out.println("STATION_UPGRADE_PASSED");
    }

    static void advance(Minecraft game) {
        // The screenshot callback can run in the middle of drawing the world. Exit on the next tick.
        if (finished) {
            game.disconnectFromWorld(Component.literal("Preview complete"));
            game.stop();
            return;
        }
        if (WorkshopPreview.active()) {
            if (WorkshopPreview.advance(game)) {
                System.out.println("ARMOR_PREVIEW_SAVED");
                finished = true;
            }
            return;
        }
        if (game.gui.screen() instanceof ToolStationScreen screen) {
            if (++stationTicks != 12) return;
            boolean assembly = screen.getMenu().armorMode();
            boolean repairing = !assembly && screen.getMenu().getSlot(3).hasItem();
            Screenshot.takeScreenshot(game.gameRenderer.mainRenderTarget(), image -> {
                try (image) {
                    image.writeToFile(game.gameDirectory.toPath().resolve(assembly ? "armor-station.png" : repairing ? "armor-repair.png" : "armor-upgrade.png"));
                } catch (IOException e) {
                    throw new IllegalStateException(e);
                }
                if (assembly) game.execute(() -> showRepair(game, screen));
                else if (repairing) game.execute(() -> showUpgrade(screen));
                else game.execute(() -> WorkshopPreview.start(game, screen));
            });
            return;
        }
        if (game.gui.screen() == null) game.gui.setScreen(new ArmorPreview(game, false));
        if (!(game.gui.screen() instanceof ArmorPreview preview) || preview.frames < 15) return;
        preview.frames = Integer.MIN_VALUE;
        Screenshot.takeScreenshot(game.gameRenderer.mainRenderTarget(), image -> {
            try (image) {
                String file = preview.compareGlint ? "armor-glint.png" : "armor-preview.png";
                image.writeToFile(game.gameDirectory.toPath().resolve(file));
            } catch (IOException e) {
                throw new IllegalStateException(e);
            }
            if (preview.compareGlint) game.execute(() -> showStation(game));
            else game.execute(() -> game.gui.setScreen(new ArmorPreview(game, true)));
        });
    }

    @Override public boolean isPauseScreen() { return false; }

    @Override public void extractRenderState(GuiGraphicsExtractor g, int mouseX, int mouseY, float partial) {
        frames++;
        g.fill(0, 0, width, height, 0xff12151e);
        int w = (width - 8) / sets.size();
        int size = (w - 12) / 4;
        int rows = compareGlint ? 1 : 3;
        int bottom = height - size * rows - 12;
        long tick = minecraft.level.getGameTime();
        for (int i = 0; i < sets.size(); i++) {
            var set = sets.get(i);
            var pieces = armor.get(i);
            int x = (width - w * sets.size()) / 2 + i * w;
            g.fill(x + 2, 6, x + w - 2, height - 6, 0xff242b39);
            int y = 12;
            if (compareGlint) {
                boolean foil = pieces.getFirst().hasFoil();
                g.text(font, foil ? "Protection I" : "Unenchanted", x + 8, y, foil ? 0xffdfacff : 0xffe9ecf3, false);
                y += 14;
            }
            for (var material : List.of(set.core, set.plate, set.trim)) {
                g.text(font, material.displayName(), x + 8, y, 0xffe9ecf3, false);
                int step = Math.max(4, (w - 70) / 5);
                for (int shade = 0; shade < 5; shade++) {
                    int left = x + w - 8 - step * (5 - shade);
                    g.fill(left, y, left + step, y + 7, 0xff000000 | ArmoryVisuals.palette(ArmoryVisuals.finish(material), shade, tick));
                }
                y += 11;
            }
            var avatar = new AvatarRenderState();
            avatar.entityType = EntityTypes.PLAYER;
            avatar.boundingBoxHeight = 2;
            avatar.headEquipment = pieces.get(0);
            avatar.chestEquipment = pieces.get(1);
            avatar.legsEquipment = pieces.get(2);
            avatar.feetEquipment = pieces.get(3);
            avatar.bodyRot = set.angle;
            g.entity(avatar, Math.min(w * .67F, (bottom - y) * .44F), new Vector3f(0, 1, 0),
                new Quaternionf().rotateZ((float)Math.PI), new Quaternionf(), x, y, x + w, bottom);
            for (int row = 0; row < rows; row++) {
                for (int k = 0; k < pieces.size(); k++) {
                    var piece = row == 2 ? tools.get(i).get(k) : pieces.get(k).copy();
                    if (row == 1) piece.set(ModDataComponents.BROKEN.get(), true);
                    int left = x + (w - 4 * size) / 2 + k * size;
                    int top = bottom + row * size;
                    g.fill(left + 1, top + 1, left + size, top + size, 0xff161c29);
                    g.pose().pushMatrix();
                    g.pose().translate(left + 2, top + 2);
                    g.pose().scale((size - 4) / 16F);
                    g.item(piece, 0, 0);
                    g.pose().popMatrix();
                }
            }
        }
    }
}
