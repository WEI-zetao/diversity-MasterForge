package community.masterforge.client.screen;

import com.mojang.blaze3d.platform.InputConstants;
import community.masterforge.registry.ModGuidebookPages;
import community.masterforge.registry.ModItems;
import community.masterforge.client.recipe.UpgradeRecipeView;
import community.masterforge.tool.ModularArmor;
import community.masterforge.tool.ModularTool;
import net.minecraft.world.item.ItemStack;
import community.masterforge.tool.ToolModifiers.Upgrade;
import community.masterforge.tool.ModifierRecipe;
import community.masterforge.tool.TraitRegistry;
import community.masterforge.tool.GuideTrait;
import java.util.function.Supplier;
import java.util.List;
import java.util.Map;
import java.util.WeakHashMap;
import java.util.function.Predicate;
import net.aquiferic.diversitycore.client.screen.GuidebookScreen;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.navigation.ScreenRectangle;
import net.minecraft.network.chat.Component;
import net.neoforged.neoforge.client.event.ScreenEvent;
import net.neoforged.neoforge.common.NeoForge;

public final class UpgradeCatalog {
    private static final String KEY = "book.masterforge.upgrade_catalog.";
    private static final int INK = 0xFF372710;
    private static final int BORDER = 0xFF896315;
    private static final Map<GuidebookScreen, UpgradeCatalog> SCREENS = new WeakHashMap<>();
    private static Predicate<String> lookup;
    private static int mouseX, mouseY;

    private record Entry(String recipeId, GuideTrait guideTrait, ModifierRecipe recipe,
                         Supplier<List<UpgradeRecipeView>> examples) {
        Component cost() {
            if (recipe.slot().equals("none")) return Component.translatable(KEY + "free");
            boolean once = recipe.once() || recipe.maxLevel() == 1;
            String key = recipe.slot().equals("upgrade") ? (once ? "once" : "upgrade")
                : (once ? "ability" : "ability_per_level");
            return Component.translatable(KEY + key, recipe.count());
        }

        static Entry of(Upgrade upgrade) {
            return new Entry("upgrade/" + upgrade.id, upgrade.guideTrait(), upgrade.recipe(),
                () -> UpgradeRecipeView.examples(upgrade));
        }
    }

    private final List<Entry> entries = new java.util.ArrayList<>();
    private ScreenRectangle list, detail, button;
    private int first, selected, rows, rowHeight, scroll, maxScroll;
    private boolean missingRecipe;
    private record Preview(List<UpgradeRecipeView> recipes, int inputCount) {
        static Preview load(Entry entry) {
            var recipes = entry.examples().get();
            return new Preview(recipes, recipes.stream().mapToInt(v -> v.materials().size() + 1).max().orElse(0));
        }
    }

    private final Map<Entry, Preview> previews = new java.util.IdentityHashMap<>();
    private long nextCycle;
    private int variant;

    public static void invalidate() { SCREENS.clear(); }

    private UpgradeCatalog() {
        var recipes = ModifierRecipe.active();
        TraitRegistry.upgrades().stream().filter(u -> recipes.containsKey(u.id)).forEach(upgrade -> entries.add(Entry.of(upgrade)));
        if (recipes.containsKey("embossment")) entries.add(new Entry("embossment", new GuideTrait(Component.translatable("book.masterforge.embossment.title"),
            Component.translatable(KEY + "embossment"), 0x735011), recipes.get("embossment"), UpgradeRecipeView::embossments));
        if (recipes.containsKey("fortify")) entries.add(new Entry("fortify", new GuideTrait(Component.translatable(KEY + "fortify_title"),
            Component.translatable(KEY + "fortify"), 0x735011), recipes.get("fortify"), UpgradeRecipeView::fortifications));
    }

    // Only the optional plugin holds JEI types. The book remains usable without it.
    public static void setRecipeLookup(Predicate<String> recipes) { lookup = recipes; }

    static void register() {
        GuidebookScreen.registerPageRenderer(ModGuidebookPages.UPGRADE_CATALOG, (page, graphics, x, y, width, height) -> {
            if (Minecraft.getInstance().gui.screen() instanceof GuidebookScreen screen)
                SCREENS.computeIfAbsent(screen, ignored -> new UpgradeCatalog()).render(graphics, x, y, width, height);
        });
        NeoForge.EVENT_BUS.addListener((ScreenEvent.Render.Pre event) -> {
            if (!(event.getScreen() instanceof GuidebookScreen screen)) return;
            var catalog = SCREENS.get(screen);
            if (catalog != null) catalog.list = catalog.detail = catalog.button = null;
            mouseX = event.getMouseX();
            mouseY = event.getMouseY();
        });
        NeoForge.EVENT_BUS.addListener((ScreenEvent.MouseButtonPressed.Pre event) -> {
            var catalog = SCREENS.get(event.getScreen());
            if (catalog == null || event.getButton() != InputConstants.MOUSE_BUTTON_LEFT) return;
            if (catalog.click((int) event.getMouseX(), (int) event.getMouseY())) event.setCanceled(true);
        });
        NeoForge.EVENT_BUS.addListener((ScreenEvent.MouseScrolled.Pre event) -> {
            var catalog = SCREENS.get(event.getScreen());
            if (catalog == null || catalog.list == null || event.getScrollDeltaY() == 0) return;
            int x = (int) event.getMouseX(), y = (int) event.getMouseY();
            int delta = (int) Math.signum(event.getScrollDeltaY()) * Math.max(1, (int) Math.round(Math.abs(event.getScrollDeltaY())));
            if (catalog.list.containsPoint(x, y)) {
                catalog.first = Math.clamp(catalog.first - delta, 0, catalog.entries.size() - catalog.rows);
            } else if (catalog.detail.containsPoint(x, y)) {
                catalog.scroll = Math.clamp(catalog.scroll - delta * 16, 0, catalog.maxScroll);
            } else return;
            event.setCanceled(true);
        });
    }

    private boolean click(int x, int y) {
        if (list == null) return false;
        if (list.containsPoint(x, y)) {
            if (x >= list.right() - 5 && entries.size() > rows) {
                first = Math.clamp((y - list.top()) * entries.size() / list.height() - rows / 2, 0, entries.size() - rows);
            } else {
                variant = 0;
                nextCycle = 0;
                selected = first + (y - list.top()) / rowHeight;
                scroll = 0;
                missingRecipe = false;
            }
            return true;
        }
        if (lookup == null || !button.containsPoint(x, y)) return false;
        missingRecipe = !lookup.test(entries.get(selected).recipeId());
        return true;
    }

    private void render(GuiGraphicsExtractor g, int x, int y, int width, int height) {
        var font = Minecraft.getInstance().font;
        rowHeight = font.lineHeight + 7;
        if (entries.isEmpty() || width < 90 || height < rowHeight * 2) return;
        int leftWidth = Math.min(132, width * 2 / 5);
        rows = Math.min(entries.size(), height / rowHeight);
        first = Math.min(first, entries.size() - rows);
        list = new ScreenRectangle(x, y, leftWidth, rows * rowHeight);
        for (int i = 0; i < rows; i++) {
            int index = first + i;
            var trait = entries.get(index).guideTrait();
            int top = y + i * rowHeight;
            boolean hover = list.containsPoint(mouseX, mouseY) && mouseY >= top && mouseY < top + rowHeight;
            int color = index == selected ? 0xFFE1BC6C : hover ? 0xFFF5D895 : i % 2 == 0 ? 0x16896315 : 0x00000000;
            g.fill(x, top, list.right() - 5, top + rowHeight - 1, color);
            if (index == selected) g.fill(x, top, x + 2, top + rowHeight - 1, BORDER);
            var lines = font.split(trait.name(), leftWidth - 12);
            g.text(font, lines.getFirst(), x + 4, top + 3, INK, false);
            if (hover && lines.size() > 1) g.setTooltipForNextFrame(font, trait.name(), mouseX, mouseY);
        }
        scrollbar(g, list, first, entries.size() - rows, rows);
        int dx = list.right() + 7, dw = x + width - dx;
        int buttonHeight = lookup == null ? 0 : rowHeight + 2;
        detail = new ScreenRectangle(dx, y, dw, height - buttonHeight - 4);
        var entry = entries.get(selected);
        var trait = entry.guideTrait();
        int line = font.lineHeight + 3;
        var title = font.split(trait.name(), dw - 5);
        var textBody = trait.description().copy();
        var rule = entry.recipe();
        if (rule.increment() > 0 || rule.requireFull()) {
            String thresholds = java.util.stream.IntStream.rangeClosed(1, rule.maxLevel())
                .mapToObj(n -> Integer.toString(rule.fullPoints(n))).collect(java.util.stream.Collectors.joining(" / "));
            textBody.append("\n").append(Component.translatable(KEY + "thresholds", thresholds));
        } else if (rule.perLevel() > 1) {
            textBody.append("\n").append(Component.translatable(KEY + "points", rule.perLevel()));
        }
        var description = font.split(textBody, dw - 5);
        var preview = previews.computeIfAbsent(entry, Preview::load);
        var recipes = preview.recipes();
        int columns = Math.max(1, (dw - 43) / 19);
        int recipeHeight = recipes.isEmpty() ? 0 : 32 + 19 * Math.ceilDiv(preview.inputCount(), columns);
        int titleHeight = title.size() * line + 7;
        int split = (dw - 5) * 2 / 5;
        var headers = List.of(Component.translatable(KEY + "level"), Component.translatable(KEY + "slot"));
        var values = List.of(Component.literal(Integer.toString(entry.recipe().maxLevel())), entry.cost());
        int headerHeight = line * Math.max(font.split(headers.getFirst(), split - 4).size(),
            font.split(headers.getLast(), dw - split - 9).size()) + 3;
        int valueHeight = line * font.split(values.getLast(), dw - split - 9).size() + 3;
        int tableHeight = headerHeight + valueHeight + 6;
        maxScroll = Math.max(0, tableHeight + titleHeight + description.size() * line + recipeHeight - detail.height());
        scroll = Math.min(scroll, maxScroll);
        g.enableScissor(dx, y, x + width, detail.bottom());
        int top = y - scroll;
        for (var text : title) {
            g.text(font, text, dx, top + 1, 0xFF000000 | trait.color(), false);
            top += line;
        }
        g.fill(dx, top + 1, x + width - 5, top + 2, BORDER);
        top += 7;
        for (var text : description) {
            g.text(font, text, dx, top, INK, false);
            top += line;
        }
        top += 4;
        g.fill(dx, top, dx + dw - 5, top + headerHeight, 0x40896315);
        g.fill(dx, top + headerHeight, dx + dw - 5, top + headerHeight + valueHeight, 0x16896315);
        g.fill(dx + split, top, dx + split + 1, top + headerHeight + valueHeight, 0x60896315);
        for (int i = 0; i < 2; i++) {
            int start = dx + (i == 0 ? 0 : split);
            int cellWidth = i == 0 ? split : dw - 5 - split;
            g.textWithWordWrap(font, headers.get(i), start + 3, top + 3, cellWidth - 4, INK, false);
            g.textWithWordWrap(font, values.get(i), start + 3, top + headerHeight + 3, cellWidth - 4, INK, false);
        }
        top += tableHeight - 4;
        if (!recipes.isEmpty()) drawRecipe(g, recipes, dx, top + 6, dw - 5);
        g.disableScissor();
        scrollbar(g, detail, scroll, maxScroll, detail.height());
        if (lookup == null) return;
        int by = y + height - buttonHeight;
        button = new ScreenRectangle(dx, by, dw, buttonHeight);
        boolean hover = button.containsPoint(mouseX, mouseY);
        g.fill(dx, by, x + width, y + height, BORDER);
        g.fill(dx + 1, by + 1, x + width - 1, y + height - 1, hover ? 0xFFF5D895 : 0xFFFFF1C8);
        var label = Component.translatable(KEY + (missingRecipe ? "missing" : "recipes"));
        var text = font.split(label, dw - 6);
        g.text(font, text.getFirst(), dx + (dw - font.width(text.getFirst())) / 2, by + 4, INK, false);
        if (text.size() > 1 && button.containsPoint(mouseX, mouseY)) g.setTooltipForNextFrame(font, label, mouseX, mouseY);
    }

    private void drawRecipe(GuiGraphicsExtractor g, List<UpgradeRecipeView> recipes, int x, int y, int width) {
        var font = Minecraft.getInstance().font;
        long now = System.nanoTime() / 1_000_000L;
        if (nextCycle == 0) nextCycle = now + 2000;
        if (now >= nextCycle) {
            variant = (variant + 1) % recipes.size();
            nextCycle = now + 2000;
        }
        var view = recipes.get(variant);
        var gear = view.equipment();
        var station = gear.getItem() instanceof ModularArmor ? ModItems.ARMOR_FORGE_ITEM.get().getDefaultInstance()
            : gear.getItem() instanceof ModularTool tool && tool.type.requiresForge()
                ? ModItems.TOOL_FORGE_ITEM.get().getDefaultInstance() : ModItems.TOOL_STATION_ITEM.get().getDefaultInstance();
        g.fill(x, y, x + width, y + 1, 0x60896315);
        slot(g, station, x, y + 4);
        g.text(font, font.split(station.getHoverName(), Math.max(1, width - 21)).getFirst(), x + 21, y + 9, INK, false);
        int columns = Math.clamp((width - 38) / 19, 1, view.materials().size() + 1);
        int rows = Math.ceilDiv(view.materials().size() + 1, columns);
        int left = x + Math.max(0, (width - columns * 19 - 38) / 2);
        slot(g, gear, left, y + 26);
        for (int i = 1; i <= view.materials().size(); i++)
            slot(g, view.materials().get(i - 1), left + i % columns * 19, y + 26 + i / columns * 19);
        int center = y + 26 + (rows - 1) * 19 / 2;
        int right = left + columns * 19;
        g.text(font, "→", right + 4, center + 5, INK, false);
        slot(g, view.result(), right + 20, center);
    }

    private void slot(GuiGraphicsExtractor g, ItemStack stack, int x, int y) {
        g.fill(x, y, x + 18, y + 18, 0xFF9BA29A);
        g.fill(x + 1, y + 1, x + 17, y + 17, 0xFFE8EBE6);
        g.item(stack, x + 1, y + 1);
        if (detail.containsPoint(mouseX, mouseY) && new ScreenRectangle(x, y, 18, 18).containsPoint(mouseX, mouseY)) {
            nextCycle = System.nanoTime() / 1_000_000L + 2000;
            g.setTooltipForNextFrame(Minecraft.getInstance().font, stack, mouseX, mouseY);
        }
    }

    private static void scrollbar(GuiGraphicsExtractor g, ScreenRectangle area, int offset, int max, int visible) {
        if (max <= 0) return;
        int thumb = Math.max(4, area.height() * visible / (max + visible));
        int top = area.top() + (area.height() - thumb) * offset / max;
        g.fill(area.right() - 3, area.top(), area.right() - 1, area.bottom(), 0x30896315);
        g.fill(area.right() - 3, top, area.right() - 1, top + thumb, BORDER);
    }
}
