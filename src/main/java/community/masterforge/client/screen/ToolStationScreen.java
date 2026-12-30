package community.masterforge.client.screen;

import community.masterforge.station.EquipmentSlots;
import community.masterforge.registry.ModDataComponents;
import community.masterforge.registry.ModParts;
import community.masterforge.tool.ArmorDefinition;
import community.masterforge.tool.Material;
import community.masterforge.tool.ModularArmor;
import community.masterforge.tool.ModularTool;
import community.masterforge.tool.ToolComposition;
import community.masterforge.tool.ToolPartItem;
import community.masterforge.tool.ToolStacks;
import community.masterforge.MasterForge;
import community.masterforge.station.ToolStationMenu;
import community.masterforge.tool.ToolType;
import net.aquiferic.diversitycore.util.Chroma;
import net.aquiferic.diversitycore.client.screen.widgets.ChoiceGrid;
import net.minecraft.network.chat.Style;
import net.minecraft.core.component.DataComponents;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.client.renderer.Rect2i;
import java.util.List;
import net.minecraft.resources.Identifier;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.ItemStack;
import net.minecraft.client.renderer.entity.state.AvatarRenderState;
import net.minecraft.world.entity.EntityTypes;
import org.joml.Quaternionf;
import org.joml.Vector3f;

public final class ToolStationScreen extends AbstractContainerScreen<ToolStationMenu> {
    private int nameX;
    private ChoiceGrid<Integer> selector;
    private float previewYaw = 165;
    private int scroll, maxScroll;
    private int lastMode = -1;
    private net.minecraft.world.item.Item lastItem;

    @Override public boolean keyPressed(KeyEvent event) {
        return selector.startNavigation(this, event) || super.keyPressed(event);
    }

    @Override public boolean mouseScrolled(double x, double y, double sx, double sy) {
        if (selector.mouseScrolled(x, y, sx, sy)) return true;
        if (sy != 0 && overPreview(x, y)) {
            previewYaw = (previewYaw + (float) sy * 15) % 360;
            return true;
        }
        if (maxScroll == 0 || sy == 0 || !isHovering(179, 0, panelWidth(), imageHeight, x, y))
            return super.mouseScrolled(x, y, sx, sy);
        scroll = Math.clamp(scroll + (sy > 0 ? -1 : 1), 0, maxScroll);
        return true;
    }

    public ToolStationScreen(ToolStationMenu menu, Inventory inventory, Component title) {
        super(menu, inventory, title, 176, 174 + EquipmentSlots.HEIGHT);
    }

    @Override protected void init() {
        super.init();
        nameX = Math.clamp(font.width(title) + 12, 67, 110);
        var name = new EditBox(font, leftPos + nameX + 5, topPos + 8, 160 - nameX, 10,
            Component.translatable("gui.masterforge.station.name"));
        name.setBordered(false);
        name.setMaxLength(50);
        name.setHint(Component.translatable("gui.masterforge.station.name").withColor(0xACB2C1));
        name.setResponder(value -> net.neoforged.neoforge.client.network.ClientPacketDistributor.sendToServer(
            new community.masterforge.station.StationNamePayload(menu.containerId, value)));
        addRenderableWidget(name);
        selector = addRenderableWidget(ToolSelector.create(menu, minecraft, leftPos, topPos));
    }

    @Override public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
        if (getFocused() instanceof EditBox name && !name.isMouseOver(event.x(), event.y())) setFocused(null);
        return (!menu.armorForge() && StationArt.clickTab(minecraft, menu.containerId, menu.stationTabs(), menu.activeTab(),
            leftPos + 4, topPos - 20, event)) || super.mouseClicked(event, doubleClick);
    }

    @Override public void extractBackground(GuiGraphicsExtractor g, int mouseX, int mouseY, float tick) {
        super.extractBackground(g, mouseX, mouseY, tick);
        if (!menu.armorForge()) StationArt.tabs(g, leftPos + 4, topPos - 20, menu.stationTabs(), menu.activeTab(), mouseX, mouseY);
        StationArt.panel(g, menu, leftPos, topPos, 0, imageHeight);
        MsfWidgets.inset(g, leftPos + nameX, topPos + 3, 170 - nameX, 17);
        if (menu.mode() == 0) {
            var slot = menu.getSlot(0);
            MsfWidgets.selected(g, leftPos + slot.x - 3, topPos + slot.y - 3, 22, 22);
        }
        StationArt.slots(g, menu, leftPos, topPos, 0, menu.visibleInputCount());
        var result = menu.getSlot(menu.inputCount());
        StationArt.result(g, result, leftPos, topPos);
        drawData(g, dataStack(), mouseX, mouseY);
        if (showPreview()) drawTryOn(g, result.getItem(), mouseX, mouseY);
        if(menu.mode() > 0) {
            ToolType type = menu.armorMode() ? null : ToolType.values()[menu.mode() - 1];
            var kinds = type == null ?
                ModularArmor.parts(menu.mode() - ToolStationMenu.FIRST_ARMOR_MODE) : type.parts();
            for(int i = 0; i < menu.visibleInputCount(); i++) {
                var slot = menu.getSlot(i);
                if(!slot.hasItem()) {
                    var texture = Identifier.fromNamespaceAndPath(MasterForge.MOD_ID, "textures/item/parts/" + kinds.get(i).id() + ".png");
                    g.blit(RenderPipelines.GUI_TEXTURED, texture, leftPos + slot.x, topPos + slot.y,
                        0, 0, 16, 16, 16, 16, 0x80FFFFFF);
                }
            }
        }
    }

    private ItemStack armorInput() {
        if (menu.mode() != 0) return ItemStack.EMPTY;
        for (int i = 0; i < menu.visibleInputCount(); i++) {
            var stack = menu.getSlot(i).getItem();
            var equip = stack.get(DataComponents.EQUIPPABLE);
            if (equip != null && equip.slot().getType() == EquipmentSlot.Type.HUMANOID_ARMOR
                    && equip.assetId().isPresent()) return stack;
        }
        return ItemStack.EMPTY;
    }

    private boolean showPreview() { return menu.armorMode() || !armorInput().isEmpty(); }

    private int previewTop() { return menu.armorForge() ? 0 : selector.getHeight() + 2; }

    private boolean overPreview(double x, double y) {
        return showPreview() && isHovering(-selector.getWidth(), previewTop(), selector.getWidth(), imageHeight - previewTop(), x, y);
    }

    @Override protected boolean hasClickedOutside(double x, double y, int left, int top) {
        if (overPreview(x, y) || isHovering(-selector.getWidth(), 0, selector.getWidth(), selector.getHeight(), x, y)) return false;
        if (showData() && isHovering(179, 0, panelWidth(), imageHeight, x, y)) return false;
        return super.hasClickedOutside(x, y, left, top);
    }

    private ItemStack tryOnStack(ItemStack output) {
        var armor = ModularArmor.item(menu.mode() - ToolStationMenu.FIRST_ARMOR_MODE);
        if (output.is(armor)) return output;
        // Fill only missing parts with iron. No placeholder ever enters a menu slot.
        var parts = new ToolComposition(Material.IRON, Material.IRON, Material.IRON);
        for (int i = 0; i < menu.visibleInputCount(); i++) {
            var stack = menu.getSlot(i).getItem();
            if (stack.getItem() instanceof ToolPartItem part && part.kind.isArmor()
                    && (!part.kind.isCore() || part.kind == armor.coreKind())) {
                parts = parts.replace(ArmorDefinition.materialSlot(part.kind), ToolPartItem.materialOf(stack, part.material));
            }
        }
        var sample = armor.getDefaultInstance();
        sample.set(ModDataComponents.COMPOSITION.get(), parts);
        return sample;
    }

    private void drawTryOn(GuiGraphicsExtractor g, ItemStack output, int mouseX, int mouseY) {
        int x = leftPos - selector.getWidth(), y = topPos + previewTop(), h = imageHeight - previewTop();
        MsfWidgets.inset(g, x, y, selector.getWidth(), h);
        var current = armorInput();
        if (menu.armorMode()) {
            drawModel(g, tryOnStack(output), x, y, selector.getWidth(), h);
        } else if (output.is(current.getItem())) {
            int half = selector.getWidth() / 2;
            drawModel(g, current, x, y, half, h - 12);
            drawModel(g, output, x + half, y, selector.getWidth() - half, h - 12);
            g.centeredText(font, Component.translatable("gui.masterforge.station.before"),
                x + half / 2, y + h - 15, 0xFFD1D7E4);
            g.centeredText(font, Component.translatable("gui.masterforge.station.after"),
                x + half + (selector.getWidth() - half) / 2, y + h - 15, 0xFFFFDA80);
        } else {
            drawModel(g, current, x, y, selector.getWidth(), h);
        }
        if (overPreview(mouseX, mouseY) && menu.getCarried().isEmpty()) {
            g.setTooltipForNextFrame(Component.translatable(menu.armorMode() && output.isEmpty() ?
                "gui.masterforge.station.preview_partial" : "gui.masterforge.station.preview"), mouseX, mouseY);
        }
    }

    private void drawModel(GuiGraphicsExtractor g, ItemStack sample, int x, int y, int width, int height) {
        var avatar = new AvatarRenderState();
        avatar.entityType = EntityTypes.PLAYER;
        avatar.skin = minecraft.player.getSkin();
        avatar.boundingBoxHeight = 2;
        avatar.bodyRot = previewYaw;
        var selected = sample.get(DataComponents.EQUIPPABLE).slot();
        var player = minecraft.player;
        avatar.headEquipment = selected == EquipmentSlot.HEAD ? sample : player.getItemBySlot(EquipmentSlot.HEAD);
        avatar.chestEquipment = selected == EquipmentSlot.CHEST ? sample : player.getItemBySlot(EquipmentSlot.CHEST);
        avatar.legsEquipment = selected == EquipmentSlot.LEGS ? sample : player.getItemBySlot(EquipmentSlot.LEGS);
        avatar.feetEquipment = selected == EquipmentSlot.FEET ? sample : player.getItemBySlot(EquipmentSlot.FEET);
        float scale = Math.min((height - 8) * .47F, (width - 5) * .72F);
        g.entity(avatar, scale, new Vector3f(0, 1, 0), new Quaternionf().rotateZ((float)Math.PI),
            new Quaternionf(), x, y, x + width, y + height);
    }

    private boolean showData() { return menu.armorForge() || menu.mode() != 0 || !dataStack().isEmpty(); }

    private void drawData(GuiGraphicsExtractor g, ItemStack stack, int mouseX, int mouseY) {
        if (lastMode != menu.mode() || lastItem != stack.getItem()) scroll = 0;
        lastMode = menu.mode();
        lastItem = stack.getItem();
        maxScroll = 0;
        if (stack.isEmpty() && menu.mode() == 0 && !menu.armorForge()) return;

        int x = leftPos + 179, y = topPos, w = panelWidth();
        boolean armor = menu.armorForge() || menu.armorMode() || stack.getItem() instanceof ModularArmor;
        MsfWidgets.inset(g, x, y, w, imageHeight);
        var lines = new java.util.ArrayList<Component>();
        List<ItemStack> parts = List.of();
        int partIndex = -1;
        Component label;
        if (!stack.isEmpty()) label = stack.getHoverName();
        else if (armor) label = menu.armorMode() ? ToolStationMenu.armorIcon(menu.mode()).getHoverName()
            : Component.translatable("screen.masterforge.forge_armor");
        else label = ToolStacks.toolItem(ToolType.values()[menu.mode() - 1]).getDefaultInstance().getHoverName();
        lines.add(label.copy().withColor(0xF4DB9A));
        if (stack.isEmpty()) {
            lines.add(Component.translatable(armor
                ? (menu.armorMode() ? "screen.masterforge.armor_parts_hint" : "screen.masterforge.forge_armor_hint")
                : "gui.masterforge.station.tool." + ToolType.values()[menu.mode() - 1].id));
        } else {
            if (stack.getMaxDamage() > 0) lines.add(Component.translatable("tooltip.masterforge.durability",
                stack.getMaxDamage() - stack.getDamageValue(), stack.getMaxDamage()));
            if (stack.getItem() instanceof ModularArmor) addComparison(lines, stack);
            var composition = stack.get(ModDataComponents.COMPOSITION.get());
            if (composition != null) {
                var modifiers = community.masterforge.tool.ToolModifiers.of(stack);
                lines.add(modifiers.slots(stack, composition));
                lines.add(modifiers.abilitySlots(stack).copy().withColor(0x91E8FF));
                if (menu.slotWarning() != null) lines.add(menu.slotWarning().copy().withStyle(net.minecraft.ChatFormatting.RED));
                partIndex = lines.size();
                parts = partIcons(stack, composition);
                community.masterforge.tool.TraitLevels.of(stack).displayUpgrades(lines::add);
                community.masterforge.tool.MaterialTraits.addTooltips(stack, composition, lines::add);
                community.masterforge.power.PowerCell.tooltip(stack, lines::add);
            }
            if (!(stack.getItem() instanceof ModularArmor)) addComparison(lines, stack);
        }

        var rows = new java.util.ArrayList<net.minecraft.util.FormattedCharSequence>();
        int partRow = 0;
        for (int i = 0; i < lines.size(); i++) {
            if (i == partIndex) partRow = rows.size();
            rows.addAll(font.split(panelText(lines.get(i)), w - 17));
        }
        if (partIndex == lines.size()) partRow = rows.size();

        // Each icon row occupies two text lines. Clip icons and their hover bounds together.
        int columns = Math.max(1, (w - 15) / PART_SPACING);
        int partLines = 2 * Math.ceilDiv(parts.size(), columns);
        int total = rows.size() + partLines;
        int step = font.lineHeight + 2;
        int innerHeight = imageHeight - 16;
        int visible = innerHeight / step;
        maxScroll = Math.max(0, total - visible);
        scroll = Math.min(scroll, maxScroll);
        for (int row = scroll; row < Math.min(total, scroll + visible); row++) {
            if (row >= partRow && row < partRow + partLines) continue;
            int index = row < partRow ? row : row - partLines;
            g.text(font, rows.get(index), x + 7, y + 8 + (row - scroll) * step, 0xFFFFFFFF, false);
        }
        if (!parts.isEmpty()) {
            g.enableScissor(x + 7, y + 8, x + w - 10, y + 8 + visible * step);
            ItemStack hovered = ItemStack.EMPTY;
            for (int i = 0; i < parts.size(); i++) {
                int px = x + 7 + i % columns * PART_SPACING;
                int py = y + 9 + (partRow + 2 * (i / columns) - scroll) * step;
                boolean over = mouseX >= px && mouseX < px + 20 && mouseY >= py && mouseY < py + 20
                    && g.containsPointInScissor(mouseX, mouseY);
                MsfWidgets.choice(g, px, py, 20, over, false);
                g.item(parts.get(i), px + 2, py + 2);
                if (over) hovered = parts.get(i);
            }
            g.disableScissor();
            if (!hovered.isEmpty()) g.setTooltipForNextFrame(font, hovered, mouseX, mouseY);
        }
        if (maxScroll > 0) {
            int h = Math.max(10, innerHeight * visible / total);
            int top = y + 8 + (innerHeight - h) * scroll / maxScroll;
            g.fill(x + w - 8, y + 8, x + w - 5, y + imageHeight - 8, 0xFF151821);
            g.fill(x + w - 8, top, x + w - 5, top + h, 0xFFF4DB9A);
        }
    }

    private static final int PART_SPACING = 22;

    static List<ItemStack> partIcons(ItemStack stack, ToolComposition composition) {
        if (stack.getItem() instanceof ModularArmor armor) {
            return armor.definition().parts().stream().map(part ->
                ModParts.part(ArmorDefinition.material(composition, part.item()), part.item())).toList();
        }
        if (!(stack.getItem() instanceof ModularTool tool)) return List.of();
        var kinds = tool.type.parts();
        var icons = new java.util.ArrayList<ItemStack>(kinds.size());
        // Show the head first, as in the equipment tooltip. Assembly slots start with the handle.
        icons.add(ModParts.part(composition.head(), kinds.get(1)));
        icons.add(ModParts.part(composition.handle(), kinds.getFirst()));
        for (int i = 2; i < kinds.size(); i++) icons.add(ModParts.part(composition.material(i), kinds.get(i)));
        return icons;
    }

    // Material and trait colors are also used on light backgrounds. Lift dark runs only on the inset.
    private static Component panelText(Component line) {
        var text = Component.empty();
        line.visit((style, run) -> {
            if (style.getColor() != null) {
                int rgb = style.getColor().getValue();
                double brightness = .299 * (rgb >> 16 & 255) + .587 * (rgb >> 8 & 255) + .114 * (rgb & 255);
                if (brightness < 158) style = style.withColor(Chroma.lighten(rgb, (158 - brightness) / (255 - brightness)));
            }
            text.append(Component.literal(run).setStyle(style));
            return java.util.Optional.empty();
        }, Style.EMPTY);
        return text;
    }

    private void addComparison(List<Component> lines, ItemStack stack) {
        for(int k=0;k<menu.visibleInputCount();k++) {
            var old = menu.getSlot(k).getItem();
            if(old.isEmpty() || old.getItem()!=stack.getItem() || old==stack) continue;
            if (stack.getItem() instanceof ModularArmor) {
                int before = old.getMaxDamage() - old.getDamageValue();
                int after = stack.getMaxDamage() - stack.getDamageValue();
                if (before != after) compare(lines, Component.translatable("gui.masterforge.preview.remaining"), before, after);
                if (old.getMaxDamage() != stack.getMaxDamage())
                    compare(lines, Component.translatable("gui.masterforge.preview.durability"), old.getMaxDamage(), stack.getMaxDamage());
                for (var attr : List.of(net.minecraft.world.entity.ai.attributes.Attributes.ARMOR,
                        net.minecraft.world.entity.ai.attributes.Attributes.ARMOR_TOUGHNESS,
                        net.minecraft.world.entity.ai.attributes.Attributes.KNOCKBACK_RESISTANCE)) {
                    float a = armorValue(old, attr), b = armorValue(stack, attr);
                    if (a != b) compare(lines, Component.translatable(attr.value().getDescriptionId()), a, b);
                }
                return;
            }
            lines.add(Component.translatable("gui.masterforge.preview.compare"));
            compare(lines, Component.translatable("gui.masterforge.preview.durability"), old.getMaxDamage(), stack.getMaxDamage());
            if(stack.getItem() instanceof ModularTool tool) {
                var a = old.get(ModDataComponents.COMPOSITION.get());
                var b = stack.get(ModDataComponents.COMPOSITION.get());
                if(a!=null && b!=null) {
                    var before = community.masterforge.tool.TraitLevels.of(old);
                    var after = community.masterforge.tool.TraitLevels.of(stack);
                    compare(lines,Component.translatable("gui.masterforge.preview.attack"),before.attack(tool.type.attack(a)),after.attack(tool.type.attack(b)));
                    compare(lines,Component.translatable("gui.masterforge.preview.mining"),before.miningSpeed(tool.type.miningSpeed(a)),after.miningSpeed(tool.type.miningSpeed(b)));
                    compare(lines,Component.translatable("gui.masterforge.preview.speed"),before.attackSpeed(tool.type),after.attackSpeed(tool.type));
                }
            }
            break;
        }
    }

    private static float armorValue(ItemStack stack,
            net.minecraft.core.Holder<net.minecraft.world.entity.ai.attributes.Attribute> attribute) {
        var modifiers = stack.getOrDefault(net.minecraft.core.component.DataComponents.ATTRIBUTE_MODIFIERS,
                net.minecraft.world.item.component.ItemAttributeModifiers.EMPTY);
        return (float) modifiers.modifiers().stream().filter(entry -> entry.attribute().equals(attribute))
                .mapToDouble(entry -> entry.modifier().amount()).sum();
    }

    private static void compare(List<Component> lines, Component stat, float a, float b) {
        var fmt = net.minecraft.world.item.component.ItemAttributeModifiers.ATTRIBUTE_MODIFIER_FORMAT;
        lines.add(stat.copy().append("  " + fmt.format(a) + " → " + fmt.format(b))
            .withStyle(b>a ? net.minecraft.ChatFormatting.GREEN : b<a ? net.minecraft.ChatFormatting.RED : net.minecraft.ChatFormatting.GRAY));
    }

    public List<Rect2i> jeiExtraAreas() {
        var areas = new java.util.ArrayList<Rect2i>();
        if (showPreview() || !menu.armorForge()) areas.add(new Rect2i(leftPos - selector.getWidth(), topPos,
            selector.getWidth(), showPreview() ? imageHeight : selector.getHeight()));
        if (showData()) {
            areas.add(new Rect2i(leftPos + 179, topPos, panelWidth(), imageHeight));
        }
        return areas;
    }

    private int panelWidth() { return Math.clamp(width - leftPos - 179, 68, 125); }

    private ItemStack dataStack() {
        var output = menu.getSlot(menu.inputCount()).getItem();
        if(!output.isEmpty() || menu.mode() != 0) return output;
        for(int slot = 0; slot < menu.visibleInputCount(); slot++) {
            var input = menu.getSlot(slot).getItem();
            if(input.getItem() instanceof ModularTool
                || input.getItem() instanceof ModularArmor) return input;
        }
        return ItemStack.EMPTY;
    }

    @Override protected void extractLabels(GuiGraphicsExtractor g, int x, int y) {
        g.text(font, font.plainSubstrByWidth(title.getString(), nameX - 10), 7, 8, StationArt.INK, false);
        g.text(font, playerInventoryTitle, 8, 81, StationArt.INK, false);
    }
}
