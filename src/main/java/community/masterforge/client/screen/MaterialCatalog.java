package community.masterforge.client.screen;

import com.mojang.blaze3d.platform.InputConstants;
import community.masterforge.registry.ModGuidebookPages;
import community.masterforge.tool.Material;
import community.masterforge.tool.MaterialTraits;
import community.masterforge.tool.ModularArmor;
import community.masterforge.tool.ProjectileMaterials;
import community.masterforge.tool.ToolPartItem.Kind;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.WeakHashMap;
import net.aquiferic.diversitycore.client.screen.GuidebookScreen;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.navigation.ScreenRectangle;
import net.minecraft.network.chat.Component;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.client.event.ScreenEvent;
import net.neoforged.neoforge.common.NeoForge;

final class MaterialCatalog {
    private static final int ROWS = 3;
    private static final int SLOT_SIZE = 26;
    private static final int INK = 0xFF372710;
    private static final int BORDER = 0xFF896315;
    private static final int PAPER = 0xFFFFF1C8;
    private static final String KEY = "book.masterforge.material_catalog.";
    private static final Cell NOT_APPLICABLE = new Cell(Component.translatable(KEY + "not_applicable"), 0xFFA0A0A0, null);
    private static final Map<GuidebookScreen, MaterialCatalog> SCREENS = new WeakHashMap<>();

    private record Entry(Material material, ItemStack icon) {}
    private record Control(ScreenRectangle bounds, Runnable press) {}
    private record Cell(Component text, int color, Component tooltip) {
        Cell(Component text) {
            this(text, INK, null);
        }
    }
    private record Row(Component label, List<Cell> values) {}
    private record TextRun(FormattedCharSequence text, int x, int y, Cell cell) {}
    private record TableRow(int y, int height, List<TextRun> text) {}
    private record Table(List<TableRow> rows, int height) {}

    private final List<Entry> entries;
    private final List<Control> controls = new ArrayList<>();
    private final Map<Material, List<Row>> traitRows = new HashMap<>();
    private enum Section {
        MELEE, RANGED, ARMOR;

        boolean includes(MaterialTraits.PartRole role) {
            return this == switch (role) {
                case HEAD, HANDLE, OTHER -> MELEE;
                case HELMET_CORE, CHESTPLATE_CORE, LEGGINGS_CORE, BOOTS_CORE, ARMOR_PLATING, ARMOR_TRIM -> ARMOR;
                case BOW_LIMB, BOWSTRING, BOW_GRIP, ARROW_SHAFT, FLETCHING -> RANGED;
            };
        }
    }

    private Section section = Section.MELEE;
    private int selected;
    private int firstRow;
    private int maxFirstRow;
    private ScreenRectangle gridBounds;
    private int scroll;
    private int maxScroll;
    private ScreenRectangle detailBounds;
    private static int mouseX;
    private static int mouseY;

    private MaterialCatalog() {
        var level = Minecraft.getInstance().level;
        entries = Material.available(level == null ? null : level.registryAccess()).stream()
            .map(material -> new Entry(material, material.ingredients().findFirst().orElse(ItemStack.EMPTY)))
            .toList();
    }

    static void register() {
        GuidebookScreen.registerPageRenderer(ModGuidebookPages.MATERIAL_CATALOG, (page, graphics, x, y, width, height) -> {
            if (Minecraft.getInstance().gui.screen() instanceof GuidebookScreen screen) {
                SCREENS.computeIfAbsent(screen, ignored -> new MaterialCatalog()).render(graphics, x, y, width, height);
            }
        });
        NeoForge.EVENT_BUS.addListener((ScreenEvent.Render.Pre event) -> {
            if (!(event.getScreen() instanceof GuidebookScreen screen)) return;
            var catalog = SCREENS.get(screen);
            if (catalog != null) {
                catalog.controls.clear();
                catalog.gridBounds = null;
                catalog.detailBounds = null;
            }
            mouseX = event.getMouseX();
            mouseY = event.getMouseY();
        });
        NeoForge.EVENT_BUS.addListener((ScreenEvent.MouseButtonPressed.Pre event) -> {
            var catalog = SCREENS.get(event.getScreen());
            if (catalog == null || event.getButton() != InputConstants.MOUSE_BUTTON_LEFT) return;
            for (var control : catalog.controls) {
                if (control.bounds().containsPoint((int) Math.floor(event.getMouseX()), (int) Math.floor(event.getMouseY()))) {
                    control.press().run();
                    event.setCanceled(true);
                    break;
                }
            }
        });
        NeoForge.EVENT_BUS.addListener((ScreenEvent.MouseScrolled.Pre event) -> {
            var catalog = SCREENS.get(event.getScreen());
            if (catalog == null || event.getScrollDeltaY() == 0) return;
            int x = (int) Math.floor(event.getMouseX());
            int y = (int) Math.floor(event.getMouseY());
            if (catalog.gridBounds != null && catalog.gridBounds.containsPoint(x, y)) {
                int rows = (int) Math.signum(event.getScrollDeltaY())
                    * Math.max(1, (int) Math.round(Math.abs(event.getScrollDeltaY())));
                catalog.firstRow = Math.clamp(catalog.firstRow - rows, 0, catalog.maxFirstRow);
            } else if (catalog.detailBounds != null && catalog.detailBounds.containsPoint(x, y) && catalog.maxScroll > 0) {
                catalog.scroll = Math.clamp(catalog.scroll - (int) Math.round(event.getScrollDeltaY() * 18), 0, catalog.maxScroll);
            } else {
                return;
            }
            event.setCanceled(true);
        });
    }

    private void render(GuiGraphicsExtractor graphics, int x, int y, int width, int height) {
        int gridHeight = SLOT_SIZE * ROWS;
        if (entries.isEmpty() || width < 44 || height < gridHeight) return;
        var font = Minecraft.getInstance().font;
        int gridWidth = entries.size() > width / SLOT_SIZE * ROWS ? width - 4 : width;
        int columns = gridWidth / SLOT_SIZE;
        int left = x + (gridWidth - SLOT_SIZE * columns) / 2;
        maxFirstRow = Math.max(0, Math.ceilDiv(entries.size(), columns) - ROWS);
        firstRow = Math.min(firstRow, maxFirstRow);
        if (maxFirstRow > 0) {
            gridBounds = new ScreenRectangle(x, y, width, gridHeight);
            int thumb = Math.max(1, gridHeight * ROWS / (maxFirstRow + ROWS));
            int top = y + (gridHeight - thumb) * firstRow / maxFirstRow;
            graphics.fill(x + width - 3, top, x + width - 1, top + thumb, BORDER);
        }
        for (int slot = 0; slot < columns * ROWS; slot++) {
            int index = firstRow * columns + slot;
            int sx = left + slot % columns * SLOT_SIZE;
            int sy = y + slot / columns * SLOT_SIZE;
            var bounds = new ScreenRectangle(sx, sy, SLOT_SIZE, SLOT_SIZE);
            boolean filled = index < entries.size();
            boolean hovered = filled && bounds.containsPoint(mouseX, mouseY);
            box(graphics, sx, sy, SLOT_SIZE, SLOT_SIZE, index == selected ? 0xFFE1BC6C : hovered ? 0xFFF5D895 : PAPER);
            if (!filled) continue;
            var entry = entries.get(index);
            if (entry.icon().isEmpty()) {
                graphics.fill(sx + SLOT_SIZE / 4, sy + SLOT_SIZE / 4, sx + SLOT_SIZE * 3 / 4, sy + SLOT_SIZE * 3 / 4,
                    0xFF000000 | entry.material().color());
            } else {
                graphics.item(entry.icon(), sx + (SLOT_SIZE - 16) / 2, sy + (SLOT_SIZE - 16) / 2);
            }
            if (hovered) graphics.setTooltipForNextFrame(font, entry.material().displayName(), mouseX, mouseY);
            controls.add(new Control(bounds, () -> select(index)));
        }
        int detailsY = y + gridHeight + 2;
        if (detailsY < y + height) {
            renderDetails(graphics, entries.get(selected).material(), x, detailsY, width, y + height - detailsY);
        }
    }

    private void select(int index) {
        selected = index;
        scroll = 0;
        controls.clear();
        detailBounds = null;
    }

    private void sectionArrow(GuiGraphicsExtractor graphics, int x, int y, int direction) {
        var bounds = new ScreenRectangle(x, y, 16, 15);
        box(graphics, x, y, 16, 15, bounds.containsPoint(mouseX, mouseY) ? 0xFFF5D895 : PAPER);
        graphics.text(Minecraft.getInstance().font, direction < 0 ? "←" : "→", x + 4, y + 3, INK, false);
        controls.add(new Control(bounds, () -> {
            var sections = Section.values();
            section = sections[Math.floorMod(section.ordinal() + direction, sections.length)];
            traitRows.clear();
            select(selected);
        }));
    }

    private void renderDetails(GuiGraphicsExtractor graphics, Material material, int x, int y, int width, int height) {
        var font = Minecraft.getInstance().font;
        int nameHeight = Math.max(17, font.lineHeight + 6);
        if (height <= nameHeight) return;
        var label = Component.translatable(KEY + "section." + section.name().toLowerCase(java.util.Locale.ROOT));
        int selectorWidth = Math.max(84, font.width(label) + 44);
        int left = x + width - selectorWidth;
        graphics.text(font, font.split(material.displayName(), Math.max(1, left - x - 4)).getFirst(), x, y + 3, INK, false);
        sectionArrow(graphics, left, y, -1);
        graphics.text(font, label, left + (selectorWidth - font.width(label)) / 2, y + 3, INK, false);
        sectionArrow(graphics, x + width - 16, y, 1);
        y += nameHeight;
        height -= nameHeight;

        int separatorGap = 4;
        int tablesWidth = width - 5 - (separatorGap * 2 + 1);
        int statsWidth = tablesWidth * 47 / 100;
        int traitsWidth = tablesWidth - statsWidth;
        int dividerX = x + statsWidth + separatorGap;
        var stats = layoutTable(font, statsWidth, statsWidth * 7 / 10, statsRows(material));
        var traits = layoutTable(font, traitsWidth, traitsWidth * 2 / 5,
            traitRows.computeIfAbsent(material, this::traitsRows));
        int contentHeight = Math.max(stats.height(), traits.height());
        detailBounds = new ScreenRectangle(x, y, width, height);
        maxScroll = Math.max(0, contentHeight - height);
        scroll = Math.min(scroll, maxScroll);
        graphics.enableScissor(x, y, x + width, y + height);
        try {
            int top = y - scroll;
            drawTable(graphics, font, stats, x, top, statsWidth);
            graphics.fill(dividerX, top, dividerX + 1, top + contentHeight, BORDER);
            drawTable(graphics, font, traits, dividerX + separatorGap + 1, top, traitsWidth);
        } finally {
            graphics.disableScissor();
        }
        if (maxScroll > 0) {
            int thumb = Math.max(1, height * height / contentHeight);
            int top = y + (height - thumb) * scroll / maxScroll;
            graphics.fill(x + width - 3, top, x + width - 1, top + thumb, BORDER);
        }
    }

    private static String percent(float value) { return Math.round(value * 100) + "%"; }

    private List<Row> statsRows(Material material) {
        var rows = new ArrayList<Row>();
        rows.add(header("metric", "value"));
        var s = material.stats();
        if (section == Section.MELEE) {
            if (MaterialTraits.PartRole.HEAD.supports(material)) {
                rows.add(stat("head_durability", material.headDurability()));
                var tier = List.of("wood", "stone", "iron", "tier_diamond", "tier_netherite")
                    .get(community.masterforge.tool.ToolModifiers.harvestRank(material.harvestMaterial()));
                rows.add(stat("mining_level", Component.translatable("material.masterforge." + tier).getString()));
                rows.add(stat("mining_speed", material.speed()));
                rows.add(stat("attack", material.attack()));
            }
            if (MaterialTraits.PartRole.HANDLE.supports(material)) {
                rows.add(stat("handle_multiplier", percent(material.handleMultiplier() - 1)));
                if (material.handleDurability() != 0) rows.add(stat("handle_bonus", material.handleDurability()));
                rows.add(stat("handle_damage", percent(s.damage())));
                rows.add(stat("handle_speed", percent(s.attackSpeed())));
                rows.add(stat("handle_mining", percent(s.miningSpeed())));
            }
            if (MaterialTraits.PartRole.OTHER.supports(material) && material.extraDurability() != 0)
                rows.add(stat("binding_bonus", material.extraDurability()));
        } else if (section == Section.ARMOR) {
            var armor = material.armorStats();
            if (ModularArmor.CORES.stream().anyMatch(kind -> kind.supports(material))) {
                for (int slot = 0; slot < ModularArmor.CORES.size(); slot++) {
                    var kind = ModularArmor.CORES.get(slot);
                    if (!kind.supports(material)) continue;
                    var durability = s.coreDurability().isEmpty()
                        ? armor.coreDurability().orElse(material.headDurability() * .048F) : s.coreDurability().get(slot);
                    var value = Component.translatable(KEY + "core_values", durability,
                        s.coreArmor().isEmpty() ? "–" : s.coreArmor().get(slot));
                    rows.add(new Row(Component.translatable("part.masterforge." + kind.id()), List.of(new Cell(value))));
                }
                rows.add(stat("core_toughness", s.coreToughness()));
                rows.add(stat("core_resistance", s.coreResistance()));
            }
            if (Kind.ARMOR_PLATING.supports(material)) {
                rows.add(stat("plating_durability", armor.platingDurability().orElse(null)));
                rows.add(stat("plating_armor", armor.platingArmor().orElse(null)));
                rows.add(stat("plating_toughness", armor.platingToughness().orElse(null)));
            }
            if (Kind.ARMOR_TRIM.supports(material)) {
                rows.add(stat("trim_durability", armor.trimDurability().orElse(null)));
                rows.add(stat("trim_toughness", armor.trimToughness().orElse(0F)));
                rows.add(stat("trim_multiplier", s.trimDurability().map(MaterialCatalog::percent).orElse(null)));
                rows.add(stat("trim_resistance", armor.trimKnockbackResistance()));
            }
        } else if (section == Section.RANGED) {
            addRangedStats(rows, material);
        }
        if (rows.size() == 1) rows.add(stat("unavailable", null));
        return rows;
    }

    private static void addRangedStats(List<Row> rows, Material material) {
        var s = material.stats();
        if (Kind.BOW_LIMB.supports(material)) {
            var limb = ProjectileMaterials.limb(material);
            rows.add(stat("limb_durability", material.limbDurability()));
            rows.add(stat("draw_speed", percent(limb.drawSpeed() - 1)));
            rows.add(stat("velocity", percent(limb.range() - 1)));
            rows.add(stat("limb_accuracy", s.limbAccuracy()));
            rows.add(stat("limb_damage", limb.damage()));
        } else {
            rows.add(stat("role.bow_limb", null));
        }
        if (Kind.BOW_GRIP.supports(material)) {
            rows.add(stat("grip_durability", percent(s.gripDurability())));
            rows.add(stat("grip_accuracy", s.gripAccuracy()));
            rows.add(stat("grip_damage", s.gripDamage().orElse(material.attack())));
        }
        rows.add(stat("bowstring_efficiency", Kind.BOWSTRING.supports(material) ? "100%" : null));
        if (Kind.ARROW_SHAFT.supports(material)) {
            var shaft = ProjectileMaterials.shaft(material);
            rows.add(stat("shaft_durability", Math.round(shaft.multiplier() * 100) + "%"));
            rows.add(stat("bonus_rounds", shaft.bonusRounds()));
        }
        if (Kind.FLETCHING.supports(material)) {
            var fletching = ProjectileMaterials.fletching(material);
            rows.add(stat("fletching_accuracy", Math.round(fletching.accuracy() * 100) + "%"));
            rows.add(stat("fletching_durability", Math.round(fletching.multiplier() * 100) + "%"));
        }
    }

    private List<Row> traitsRows(Material material) {
        var rows = new ArrayList<Row>();
        rows.add(header("part", "trait"));
        for (var group : MaterialTraits.guideTraitsByPart(material)) {
            if (!section.includes(group.role())) continue;
            var values = group.traits().stream()
                .map(trait -> new Cell(trait.name(), 0xFF000000 | trait.color(), trait.description())).toList();
            if (values.isEmpty()) {
                values = List.of(group.supported() ? new Cell(Component.translatable(KEY + "no_traits")) : NOT_APPLICABLE);
            }
            rows.add(new Row(group.role().label(), values));
        }
        return rows;
    }

    private static Row header(String label, String value) {
        return new Row(Component.translatable(KEY + label).withStyle(net.minecraft.ChatFormatting.BOLD),
            List.of(new Cell(Component.translatable(KEY + value).withStyle(net.minecraft.ChatFormatting.BOLD))));
    }

    private static Row stat(String label, Object value) {
        var cell = value == null ? NOT_APPLICABLE : new Cell(Component.literal(value.toString()));
        return new Row(Component.translatable(KEY + label), List.of(cell));
    }

    private static Table layoutTable(Font font, int width, int valueX, List<Row> rows) {
        int lineHeight = font.lineHeight + 2;
        int top = 0;
        var positionedRows = new ArrayList<TableRow>();
        int valueWidth = Math.max(1, width - valueX - 4);
        for (var row : rows) {
            var text = new ArrayList<TextRun>();
            var labels = font.split(row.label(), Math.max(1, valueX - 8));
            int labelY = 3;
            for (var label : labels) {
                text.add(new TextRun(label, 4, labelY, new Cell(row.label())));
                labelY += lineHeight;
            }

            int offsetX = 0;
            int valueY = 3;
            for (var cell : row.values()) {
                var lines = font.split(cell.text(), valueWidth);
                int firstWidth = font.width(lines.getFirst());
                if (offsetX > 0 && (lines.size() > 1 || offsetX + firstWidth > valueWidth)) {
                    offsetX = 0;
                    valueY += lineHeight;
                }
                for (int line = 0; line < lines.size(); line++) {
                    if (line > 0) {
                        offsetX = 0;
                        valueY += lineHeight;
                    }
                    var display = lines.get(line);
                    text.add(new TextRun(display, valueX + offsetX, valueY, cell));
                    offsetX += font.width(display) + 8;
                }
            }
            int rowHeight = Math.max(labelY, valueY + lineHeight) + 2;
            positionedRows.add(new TableRow(top, rowHeight, text));
            top += rowHeight;
        }
        return new Table(positionedRows, top);
    }

    private static void drawTable(GuiGraphicsExtractor graphics, Font font, Table table, int x, int y, int width) {
        for (int index = 0; index < table.rows().size(); index++) {
            var row = table.rows().get(index);
            int top = y + row.y();
            if (index == 0 || index % 2 == 0) {
                graphics.fill(x, top, x + width, top + row.height(), index == 0 ? 0x30896315 : 0x16896315);
            }
            for (var run : row.text()) {
                int tx = x + run.x();
                int ty = top + run.y();
                graphics.text(font, run.text(), tx, ty, run.cell().color(), false);
                var tooltip = run.cell().tooltip();
                if (tooltip != null && graphics.containsPointInScissor(mouseX, mouseY)
                    && new ScreenRectangle(tx, ty, font.width(run.text()), font.lineHeight).containsPoint(mouseX, mouseY)
                    && !tooltip.getString().isEmpty()) {
                    graphics.setTooltipForNextFrame(font.split(tooltip, 220), mouseX, mouseY);
                }
            }
        }
    }

    private static void box(GuiGraphicsExtractor graphics, int x, int y, int width, int height, int color) {
        graphics.fill(x, y, x + width, y + height, BORDER);
        graphics.fill(x + 1, y + 1, x + width - 1, y + height - 1, color);
    }
}
