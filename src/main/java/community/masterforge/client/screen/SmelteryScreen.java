package community.masterforge.client.screen;

import community.masterforge.station.EquipmentSlots;
import com.mojang.blaze3d.platform.InputConstants;
import community.masterforge.client.render.MoltenGeometry;
import community.masterforge.registry.ModFluids;
import community.masterforge.smeltery.FluidOrderPayload;
import community.masterforge.registry.ModFluids.Metal;
import community.masterforge.smeltery.SmelteryMenu;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Optional;
import net.aquiferic.diversitycore.client.screen.GuiSprites;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.client.resources.model.sprite.SpriteId;
import net.minecraft.locale.Language;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;
import net.neoforged.neoforge.client.network.ClientPacketDistributor;
import static community.masterforge.smeltery.SmelteryMenu.PANEL_X;

final class SmelteryScreen extends AbstractContainerScreen<SmelteryMenu> {
    private static final int LIQUID_X = 8, WIDTH = 102, TOP = 18, HEIGHT = 160, BOTTOM = TOP + HEIGHT;
    private static final int BUTTON_SIZE = 20, BUTTON_Y = BOTTOM + 3;
    private static final int SCROLL_X = PANEL_X + 7 + SmelteryMenu.COLUMNS * 22;
    private static final int SCROLL_Y = SmelteryMenu.INPUT_Y;
    private static final int GRID_HEIGHT = SmelteryMenu.ROWS * 18, SCROLL_TRAVEL = GRID_HEIGHT - 17;
    private static final int FUEL_X = PANEL_X + 154, FUEL_WIDTH = 14;
    private boolean draggingScrollbar;
    private int listOffset;
    private boolean showList;
    private Metal pressedFluid;
    private boolean draggingFluid;
    private double pressX, pressY;
    private Control cachedSort;
    private Language cachedLanguage;
    private List<Component> cachedSortTip;
    private static final int LIST_ROWS = HEIGHT / 13;

    private static final Control[] CONTROLS = Control.values();
    private static final Metal[] METALS = Metal.values();
    private final Metal[] order = new Metal[METALS.length];
    private final int[] amounts = new int[METALS.length];
    private final List<Metal> layers = new ArrayList<>();
    private final List<Segment> segments = new ArrayList<>();
    private int capacity, total;

    // Read the synced fields once before drawing. Pointer events can also arrive between frames.
    private void updateFluids() {
        boolean changed = capacity != menu.capacity();
        capacity = menu.capacity();
        for(int i = 0; i < METALS.length; i++) {
            Metal metal = menu.layer(i);
            int amount = menu.amount(METALS[i]);
            changed |= order[i] != metal || amounts[i] != amount;
            order[i] = metal;
            amounts[i] = amount;
        }
        if(changed) {
            cachedSort = null;
            rebuildSegments();
            layers.clear();
            for(Segment segment : segments) layers.add(segment.metal());
        }
        listOffset = Math.clamp(listOffset, 0, Math.max(0, segments.size() - LIST_ROWS));
    }

    private void drawList(GuiGraphicsExtractor g) {

        int x = leftPos + LIQUID_X, y = topPos + TOP;
        g.fill(x, y, x + WIDTH, y + HEIGHT, 0xFF302D29);
        for(int row = 0; row < LIST_ROWS && row + listOffset < layers.size(); row++) {
            Metal metal = layers.get(row + listOffset);
            int top = y + row * 13;
            if(metal == menu.layer(0)) g.fill(x, top, x + WIDTH, top + 13, 0xFF685533);
            g.fill(x + 1, top + 2, x + 5, top + 11, metal.color);
            String label = name(metal).getString();
            g.text(font, font.plainSubstrByWidth(label, WIDTH - 9), x + 7, top + 2, 0xFFFFFFFF, false);
        }
    }
    private record Segment(Metal metal, int top, int bottom) {}

    SmelteryScreen(SmelteryMenu menu, Inventory inventory, Component title) {
        super(menu, inventory, title, PANEL_X + 176, 208 + EquipmentSlots.HEIGHT);
    }

    private void rebuildSegments() {
        segments.clear();
        total = 0;
        int active = 0;
        for(int amount : amounts) {
            total += amount;
            if(amount > 0) active++;
        }
        int scale = Math.max(capacity, total);
        int minimum = Math.min(4, (BOTTOM - TOP) / Math.max(1, active));
        int proportional = (BOTTOM - TOP) - active * minimum;
        int bottom = BOTTOM, used = 0;
        for(Metal metal : order) {
            if(metal == null) break;
            int amount = amounts[metal.ordinal()];
            if(amount == 0) continue;
            int previous = (int)(used * (long)proportional / scale);
            used += amount;
            int top = bottom - minimum - ((int)(used * (long)proportional / scale) - previous);
            if(top < bottom) segments.add(new Segment(metal, top, bottom));
            bottom = top;
        }
    }

    @Override public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
        if(event.button() == InputConstants.MOUSE_BUTTON_LEFT && isHovering(SCROLL_X, SCROLL_Y, 12, SmelteryMenu.ROWS * 18, event.x(), event.y()) && menu.maxPage() > 0) {
            draggingScrollbar = true;
            scrollTo(event.y());
            return true;
        }
        if(event.button() == InputConstants.MOUSE_BUTTON_LEFT) {
            for(Control control : CONTROLS) {
                if(!overControl(control, event.x(), event.y())) continue;
                switch(control) {
                    case VIEW -> { showList = !showList; listOffset = 0; }
                    case AMOUNT, NAME -> sortFluids(control);
                    case FUEL -> minecraft.gameMode.handleInventoryButtonClick(menu.containerId, SmelteryMenu.CYCLE_FUEL);
                    case ALLOY -> minecraft.gameMode.handleInventoryButtonClick(menu.containerId, SmelteryMenu.TOGGLE_ALLOY);
                }
                return true;
            }
        }
        updateFluids();
        Metal hit = liquidAt(event.x(), event.y());
        if(event.button() == InputConstants.MOUSE_BUTTON_LEFT && hit != null && menu.formed() && menu.getCarried().isEmpty()) {
            pressedFluid = hit;
            pressX = event.x();
            pressY = event.y();
            draggingFluid = false;
            return true;
        }
        return super.mouseClicked(event, doubleClick);
    }

    private Comparator<Metal> comparator(Control control) {
        if(control == Control.AMOUNT) return Comparator.comparingInt(menu::amount).reversed();
        var collator = java.text.Collator.getInstance(java.util.Locale.forLanguageTag(
            minecraft.getLanguageManager().getSelected().replace('_', '-')));
        return Comparator.comparing(metal -> name(metal).getString(), collator);
    }

    private boolean sorted(Comparator<Metal> comparator) {
        for(int i = 1; i < layers.size(); i++) {
            if(comparator.compare(layers.get(i - 1), layers.get(i)) > 0) return false;
        }
        return true;
    }

    private void sortFluids(Control control) {
        updateFluids();
        if(layers.size() < 2 || !menu.formed()) return;
        var by = comparator(control);
        var next = new ArrayList<>(layers);
        next.sort(sorted(by) ? by.reversed() : by);
        sendOrder(next);
        listOffset = 0;
    }

    private void sendOrder(List<Metal> next) {
        if(menu.formed() && !next.equals(layers)) {
            ClientPacketDistributor.sendToServer(new FluidOrderPayload(menu.containerId,
                next.stream().map(Metal::ordinal).toList()));
        }
    }

    private void setPage(int page) {
        int id = SmelteryMenu.PAGE_BUTTON_START + Math.clamp(page, 0, menu.maxPage());
        if(id != SmelteryMenu.PAGE_BUTTON_START + menu.page()) {
            minecraft.gameMode.handleInventoryButtonClick(menu.containerId, id);
        }
    }

    private void scrollTo(double y) {
        setPage((int)Math.round((y - topPos - SCROLL_Y - 8) * menu.maxPage() / SCROLL_TRAVEL));
    }

    @Override public boolean mouseScrolled(double x, double y, double sx, double sy) {
        if(sy != 0 && isHovering(LIQUID_X, TOP, WIDTH, HEIGHT, x, y)) {
            updateFluids();
            int max = Math.max(0, segments.size() - LIST_ROWS);
            if(pressedFluid != null) {
                if(showList) {
                    draggingFluid = true;
                    listOffset = Math.clamp(listOffset + (sy < 0 ? 1 : -1), 0, max);
                }
                return true;
            }
            if(!showList) {
                showList = true;
                listOffset = sy < 0 ? 0 : max;
            } else {
                listOffset += sy < 0 ? 1 : -1;
                if(listOffset < 0 || listOffset > max) {
                    showList = false;
                    listOffset = 0;
                }
            }
            return true;
        }
        if(sy != 0 && isHovering(PANEL_X, SCROLL_Y, 152, GRID_HEIGHT, x, y)) {
            setPage(menu.page() + (sy < 0 ? 1 : -1));
            return true;
        }
        return super.mouseScrolled(x, y, sx, sy);
    }

    @Override public boolean mouseDragged(MouseButtonEvent event, double dx, double dy) {
        if(pressedFluid != null) {
            draggingFluid |= Math.abs(event.y() - pressY) >= 2 || Math.abs(event.x() - pressX) >= 2;
            return true;
        }
        if(!draggingScrollbar) return super.mouseDragged(event, dx, dy);
        scrollTo(event.y());
        return true;
    }

    @Override public boolean mouseReleased(MouseButtonEvent event) {
        if(pressedFluid != null && event.button() == InputConstants.MOUSE_BUTTON_LEFT) {
            updateFluids();
            Metal source = pressedFluid;
            pressedFluid = null;
            Metal target = liquidAt(event.x(), event.y());
            if(draggingFluid) {
                draggingFluid = false;
                if(target != null && target != source && layers.contains(source)) {
                    var next = new ArrayList<>(layers);
                    int index = next.indexOf(target);
                    next.remove(source);
                    next.add(index, source);
                    sendOrder(next);
                }
            } else if(source == target && menu.clickMenuButton(minecraft.player, source.ordinal())) {
                minecraft.gameMode.handleInventoryButtonClick(menu.containerId, source.ordinal());
            }
            return true;
        }
        if(!draggingScrollbar) return super.mouseReleased(event);
        draggingScrollbar = false;
        return true;
    }

    private Metal liquidAt(double x, double y) {
        if(!isHovering(LIQUID_X, TOP, WIDTH, HEIGHT, x, y)) return null;
        if(showList) {

            int row = (int)(y - topPos - TOP) / 13;
            if(row < 0 || row >= LIST_ROWS || listOffset + row >= layers.size()) return null;
            return layers.get(listOffset + row);
        }
        for(Segment segment : segments) {
            if(x >= leftPos + LIQUID_X && x < leftPos + LIQUID_X + WIDTH
                && y >= topPos + segment.top() && y < topPos + segment.bottom()) return segment.metal();
        }
        return null;
    }

    @Override public void extractBackground(GuiGraphicsExtractor g, int mouseX, int mouseY, float partialTick) {
        super.extractBackground(g, mouseX, mouseY, partialTick);
        updateFluids();
        drawPanel(g, mouseX, mouseY);
        if(!showList && menu.formed()) drawLayers(g);
        drawFuel(g);
        if(menu.formed() && showList) drawList(g);
        else if(menu.formed() && menu.layer(0) != null) {
            g.fill(leftPos + LIQUID_X - 2, topPos + BOTTOM - 4, leftPos + LIQUID_X, topPos + BOTTOM, 0xFFFFCC44);
        }
        if(!menu.formed()) {
            g.textWithWordWrap(font, menu.diagnostic(), leftPos + LIQUID_X + 2, topPos + TOP + 3, WIDTH - 4, 0xFF641810, false);
            if(isHovering(LIQUID_X, TOP, WIDTH, HEIGHT, mouseX, mouseY)) {
                g.setTooltipForNextFrame(menu.diagnostic(), mouseX, mouseY);
            }
        }
        drawFluidFeedback(g, mouseX, mouseY);
    }

    private void drawLayers(GuiGraphicsExtractor g) {
        for(Segment segment : segments) {
            drawFluid(g, MoltenGeometry.still(segment.metal()), LIQUID_X, segment.top(), WIDTH,
                segment.bottom() - segment.top(), MoltenGeometry.tint(segment.metal()));
        }
        for(int i = 1; i < 16; i++) {
            int y = topPos + BOTTOM - HEIGHT * i / 16;
            g.fill(leftPos + LIQUID_X, y, leftPos + LIQUID_X + (i % 4 == 0 ? 12 : 5), y + 1, 0x990F343A);
        }
    }

    private void drawFuel(GuiGraphicsExtractor g) {
        int fuelHeight = menu.fuel() <= 0 ? 0 : Math.clamp((int)(menu.fuel() * (long)GRID_HEIGHT / Math.max(1, menu.fuelCapacity())), 2, GRID_HEIGHT);
        if(fuelHeight > 0) {
            var fluid = menu.fuelFluid();
            var model = minecraft.getModelManager().getFluidStateModelSet().get(fluid.defaultFluidState());
            int tint = model.fluidTintSource() == null ? 0xFFFFFFFF : model.fluidTintSource().colorAsStack(
                new net.neoforged.neoforge.fluids.FluidStack(fluid, menu.fuel()));
            drawFluid(g, model.stillMaterial().sprite(), FUEL_X, SCROLL_Y + GRID_HEIGHT - fuelHeight,
                FUEL_WIDTH, fuelHeight, tint);
        }
    }

    private void drawFluidFeedback(GuiGraphicsExtractor g, int mouseX, int mouseY) {
        Metal hit = menu.formed() ? liquidAt(mouseX, mouseY) : null;
        if(draggingFluid) {
            if(hit != null) {
                int index = layers.indexOf(hit);
                int y = showList ? TOP + (index - listOffset) * 13 : segments.get(index).top();
                int end = showList ? y + 13 : segments.get(index).bottom();
                int x = leftPos + LIQUID_X;
                g.fill(x, topPos + y, x + WIDTH, topPos + end, 0x66FFD65C);
                // The tank runs bottom to top, while the list runs top to bottom.
                boolean movingLater = index > layers.indexOf(pressedFluid);
                int line = topPos + (movingLater == showList ? end - 1 : y);
                g.fill(x, line, x + WIDTH, line + 1, 0xFFFFDC69);
            }
            return;
        }
        if(hit != null) {
            int amount = menu.amount(hit);
            boolean shift = InputConstants.isKeyDown(InputConstants.KEY_LSHIFT)
                || InputConstants.isKeyDown(InputConstants.KEY_RSHIFT);
            g.setTooltipForNextFrame(font, List.of(name(hit), storedAmount(hit, amount, shift)),
                Optional.empty(), mouseX, mouseY);
        } else if(menu.formed() && isHovering(LIQUID_X, TOP, WIDTH, HEIGHT, mouseX, mouseY)) {
            g.setTooltipForNextFrame(Component.literal(total + "/" + capacity + " mB"), mouseX, mouseY);
        } else if(isHovering(FUEL_X, SCROLL_Y, FUEL_WIDTH, GRID_HEIGHT, mouseX, mouseY)) {
            var lines = new ArrayList<Component>();
            lines.add(currentFuelLabel());
            if(!menu.powered()) lines.add(Component.translatable("gui.masterforge.smeltery.fuel", menu.fuel(), menu.fuelCapacity()));
            lines.add(Component.translatable("gui.masterforge.smeltery.available", menu.fuelTemperature()));
            lines.add(Component.translatable("gui.masterforge.smeltery.burn_ticks", menu.burnTicks()));
            g.setTooltipForNextFrame(font, lines, Optional.empty(), mouseX, mouseY);
        }
    }

    private enum Control {
        VIEW, AMOUNT, NAME, ALLOY, FUEL;

        final int x = LIQUID_X - 1 + ordinal() * (BUTTON_SIZE + 1);
    }

    private boolean overControl(Control control, double x, double y) {
        return isHovering(control.x, BUTTON_Y, BUTTON_SIZE, BUTTON_SIZE, x, y);
    }

    static Component storedAmount(Metal metal, int amount, boolean shift) {
        if(shift) return Component.literal(amount + " mB");
        var text = Component.empty();
        switch(metal) {
            case WATER, LAVA, MILK, BLOOD, BLAZING_BLOOD, BLUE_SLIME, PURPLE_SLIME, REDSTONE -> {}
            case OBSIDIAN, GLASS, CLAY, SEARED_STONE ->
                amount = appendUnit(text, amount, 1000, "block");
            case EMERALD -> {
                amount = appendUnit(text, amount, 9 * ModFluids.GEM, "block");
                amount = appendUnit(text, amount, ModFluids.GEM, "gem");
            }
            default -> {
                amount = appendUnit(text, amount, 9 * ModFluids.INGOT, "block");
                amount = appendUnit(text, amount, ModFluids.INGOT, "ingot");
                amount = appendUnit(text, amount, ModFluids.INGOT / 9, "nugget");
            }
        }
        if(amount > 0 || text.getSiblings().isEmpty()) {
            if(!text.getSiblings().isEmpty()) text.append(" ");
            text.append(amount + " mB");
        }
        return text;
    }

    private static int appendUnit(net.minecraft.network.chat.MutableComponent text, int amount, int size, String unit) {
        int count = amount / size;
        if(count > 0) {
            if(!text.getSiblings().isEmpty()) text.append(" ");
            text.append(Component.translatable("gui.masterforge.smeltery.unit." + unit + (count == 1 ? "" : "s"), count));
        }
        return amount % size;
    }

    private static Component tip(String key) {
        return Component.translatable("gui.masterforge.smeltery." + key);
    }

    private Component currentFuelLabel() {
        if(menu.powered()) return tip("power");
        if(menu.fuelTemperature() == 0) return tip("no_fuel");
        var fluid = menu.fuelFluid();
        if(fluid == net.minecraft.world.level.material.Fluids.EMPTY) return tip("residual_heat");
        return Component.translatable("gui.masterforge.smeltery.current_fuel", fluid.getFluidType().getDescription());
    }

    private Component nextFuelHint() {
        if(!menu.hasNextFuel()) return tip("no_other_fuel");
        var fluid = menu.nextFuelFluid();
        Component next = menu.nextPowered() ? tip("electricity")
            : fluid == net.minecraft.world.level.material.Fluids.EMPTY ? tip("residual_heat")
            : fluid.getFluidType().getDescription();
        return Component.translatable("gui.masterforge.smeltery.fuel_hint", next);
    }

    private List<Component> controlTip(Control control) {
        return switch(control) {
            case VIEW -> List.of(tip(showList ? "list" : "tank"), tip(showList ? "show_tank" : "show_list"));
            case FUEL -> List.of(currentFuelLabel(), nextFuelHint());
            case ALLOY -> List.of(tip(menu.alloyEnabled() ? "alloy_on" : "alloy_off"),
                tip(menu.alloyEnabled() ? "disable_alloy" : "enable_alloy"));
            case AMOUNT, NAME -> {
                if(cachedSort == control && cachedLanguage == Language.getInstance()) yield cachedSortTip;
                var title = tip(control == Control.AMOUNT ? "sort_1" : "sort_2");
                if(layers.size() < 2) yield List.of(title, tip("sort_min"));
                var by = comparator(control);
                boolean forward = sorted(by);
                boolean reverse = sorted(by.reversed());
                String state = forward ? "sorted" : reverse ? "reversed" : "manual";
                String key = control == Control.AMOUNT ? "amount_" : "name_";
                cachedSort = control;
                cachedLanguage = Language.getInstance();
                cachedSortTip = forward && reverse ? List.of(title, tip(key + "equal"))
                    : List.of(title, tip(key + state), tip(key + (forward ? "reverse" : "forward")));
                yield cachedSortTip;
            }
        };
    }

    private void slice(GuiGraphicsExtractor g, GuiSprites.NineSlice sprite, int x, int y, int w, int h) {
        MsfWidgets.slice(g, sprite, leftPos + x, topPos + y, w, h);
    }

    private void region(GuiGraphicsExtractor g, GuiSprites.Region sprite, int x, int y) {
        MsfWidgets.region(g, sprite, leftPos + x, topPos + y);
    }

    private void drawPanel(GuiGraphicsExtractor g, int mouseX, int mouseY) {
        slice(g, GuiSprites.PANEL, 0, 0, imageWidth, imageHeight);
        slice(g, GuiSprites.FLUID_GAUGE, LIQUID_X - 1, TOP - 1, WIDTH + 2, HEIGHT + 2);
        slice(g, GuiSprites.FLUID_GAUGE, FUEL_X - 1, SCROLL_Y - 1, FUEL_WIDTH + 2, GRID_HEIGHT + 2);
        region(g, GuiSprites.PLAYER_INVENTORY, PANEL_X + 7, SmelteryMenu.INVENTORY_Y - 1);
        for (int i = menu.slots.size() - EquipmentSlots.COUNT; i < menu.slots.size(); i++) {
            var gear = menu.getSlot(i);
            region(g, GuiSprites.SLOT, gear.x - 1, gear.y - 1);
        }
        for(int i = 0; i < SmelteryMenu.VISIBLE; i++) {
            var slot = menu.getSlot(i);
            if(slot.isActive()) {
                region(g, GuiSprites.SLOT, slot.x - 1, slot.y - 1);
                int issue = menu.meltingIssue(i);
                var fill = switch(issue) {
                    case SmelteryMenu.NO_SPACE -> MsfWidgets.NO_SPACE;
                    case SmelteryMenu.UNMELTABLE -> MsfWidgets.UNMELTABLE;
                    case 0 -> MsfWidgets.MELTING;
                    default -> MsfWidgets.TOO_COLD;
                };
                int remaining = menu.progress(i);
                int percent = issue != 0 ? 100 : remaining == 0 ? 0 : Math.max(1, 100 - remaining);
                MsfWidgets.progress(g, fill, leftPos + slot.x - 5, topPos + slot.y - 1, percent);
            }
        }
        if(menu.maxPage() > 0) {
            slice(g, GuiSprites.FLUID_GAUGE, SCROLL_X, SCROLL_Y, 12, GRID_HEIGHT);
            int y = SCROLL_Y + 1 + menu.page() * SCROLL_TRAVEL / menu.maxPage();
            boolean hover = draggingScrollbar || isHovering(SCROLL_X, y, 12, 15, mouseX, mouseY);
            slice(g, hover ? GuiSprites.BUTTON_ACTIVE : GuiSprites.BUTTON, SCROLL_X + 1, y, 10, 15);
        }
        for(Control control : CONTROLS) {
            boolean hover = overControl(control, mouseX, mouseY);
            var icon = switch(control) {
                case VIEW -> showList ? MsfWidgets.LIST : MsfWidgets.TANK;
                case AMOUNT -> MsfWidgets.SORT_AMOUNT;
                case NAME -> MsfWidgets.SORT_NAME;
                case ALLOY -> menu.alloyEnabled() ? MsfWidgets.ALLOY_ON : MsfWidgets.ALLOY_OFF;
                case FUEL -> MsfWidgets.CYCLE_FUEL;
            };
            slice(g, hover ? GuiSprites.BUTTON_ACTIVE : GuiSprites.BUTTON, control.x, BUTTON_Y, BUTTON_SIZE, BUTTON_SIZE);
            int x = leftPos + control.x + 2, y = topPos + BUTTON_Y + 2;
            MsfWidgets.region(g, icon, x, y);
            if(hover) g.setTooltipForNextFrame(font, controlTip(control), Optional.empty(), mouseX, mouseY);
        }
    }

    private void drawFluid(GuiGraphicsExtractor g, SpriteId id, int x, int y, int width, int height, int color) {
        if(height <= 0) return;
        drawFluid(g, minecraft.getAtlasManager().get(id), x, y, width, height, color);
    }

    private void drawFluid(GuiGraphicsExtractor g, net.minecraft.client.renderer.texture.TextureAtlasSprite sprite,
                           int x, int y, int width, int height, int color) {
        g.enableScissor(leftPos + x, topPos + y, leftPos + x + width, topPos + y + height);
        for(int dy = height - 16; dy > -16; dy -= 16) {
            for(int dx = 0; dx < width; dx += 16) {
                g.blitSprite(RenderPipelines.GUI_TEXTURED, sprite, leftPos + x + dx, topPos + y + dy, 16, 16, color);
            }
        }
        g.disableScissor();
    }

    @Override protected void extractLabels(GuiGraphicsExtractor g, int x, int y) {
        g.text(font, title, LIQUID_X, 6, 0xFF404040, false);
        g.text(font, playerInventoryTitle, PANEL_X + 7, SmelteryMenu.INVENTORY_Y - 11, 0xFF404040, false);
    }

    @Override protected void extractTooltip(GuiGraphicsExtractor g, int x, int y) {
        if(menu.getCarried().isEmpty()) {
            for(int cell = 0; cell < SmelteryMenu.VISIBLE; cell++) {
                var slot = menu.getSlot(cell);
                int issue = menu.meltingIssue(cell);
                if(issue != 0 && slot.hasItem() && isHovering(slot.x - 5, slot.y - 1, 22, 18, x, y)) {
                    var tip = new ArrayList<>(getTooltipFromContainerItem(slot.getItem()));
                    tip.add(switch(issue) {
                        case SmelteryMenu.NO_SPACE -> Component.translatable("gui.masterforge.smeltery.no_space");
                        case SmelteryMenu.UNMELTABLE -> Component.translatable("gui.masterforge.smeltery.unmeltable");
                        default -> menu.fuelTemperature() == 0
                            ? Component.translatable("gui.masterforge.smeltery.no_fuel")
                            : Component.translatable("gui.masterforge.smeltery.insufficient_heat", issue, menu.fuelTemperature());
                    });
                    g.setTooltipForNextFrame(font, tip, slot.getItem().getTooltipImage(), x, y);
                    return;
                }
            }
        }
        super.extractTooltip(g, x, y);
    }

    private static Component name(Metal metal) {
        return ModFluids.source(metal).getFluidType().getDescription();
    }
}
