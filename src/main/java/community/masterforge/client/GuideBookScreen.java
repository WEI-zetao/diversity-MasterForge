package community.masterforge.client;

import com.mojang.blaze3d.platform.InputConstants;
import community.masterforge.guide.BookLoader;
import community.masterforge.guide.BookDefinition;
import java.io.IOException;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.world.item.ItemStack;

public final class GuideBookScreen extends Screen {
    private static final int INK = 0xFF312D25;
    private static final int ROWS = 7;
    private static final String MATERIAL_CATALOG = "material_catalog";
    private static final int MATERIAL_CELL = 23;
    private static final int MATERIAL_ROWS = 4;
    private static final java.util.Map<String, PageRenderer> PAGE_RENDERERS = new java.util.HashMap<>();

    @FunctionalInterface
    public interface PageRenderer {
        void draw(GuideBookScreen screen, GuiGraphicsExtractor graphics, PageArea area, BookDefinition.PageContent content);
    }

    public record PageArea(int left, int top, int width, int height, int mouseX, int mouseY) {}

    public static void registerPageRenderer(String type, PageRenderer renderer) {
        if(PAGE_RENDERERS.putIfAbsent(type, renderer) != null) {
            throw new IllegalArgumentException("Duplicate book page renderer " + type);
        }
    }

    static {
        registerPageRenderer("text", (screen, graphics, area, content) ->
            screen.drawArticle(graphics, area.mouseX(), area.mouseY(), area.left(), content));
        registerPageRenderer("material", GuideBookScreen::drawMaterial);
        registerPageRenderer(MATERIAL_CATALOG, (screen, graphics, area, content) ->
            screen.drawMaterialCatalog(graphics, area, content));
        registerPageRenderer("structure", (screen, graphics, area, content) ->
            screen.drawStructure(graphics, area.mouseX(), area.mouseY(), area.left(), content));
    }

    private final BookDefinition book;
    private final java.nio.file.Path bookmarkFile;
    private final java.util.List<Integer> materialPages;
    private java.util.List<Integer> filteredMaterials;
    private net.minecraft.client.gui.components.EditBox materialSearch;
    private String materialQuery = "";
    private int catalogScroll;
    private final int materialCatalogPage;
    private int chapter;
    private int indexPage;
    private int sectionPage;
    private boolean sectionContents;
    private int bodyScroll;
    private int structureLayer;
    private static final int BODY_ROWS = 9;
    private int left, top, spread;

    private GuideBookScreen(BookDefinition book, java.nio.file.Path bookmarkFile) {
        super(Component.translatable(book.title()));
        this.book = book;
        this.bookmarkFile = bookmarkFile;
        var pages = book.pages();
        materialPages = java.util.stream.IntStream.range(0, pages.size())
            .filter(index -> pages.get(index).type().equals("material")).boxed().toList();
        filteredMaterials = materialPages;
        materialCatalogPage = java.util.stream.IntStream.range(0, pages.size())
            .filter(index -> pages.get(index).type().equals(MATERIAL_CATALOG)).findFirst().orElse(-1);
        // 仅在打开新书时恢复一次，避免缩放窗口或从配方界面返回时覆盖当前状态。
        var saved = GuideBookmark.read(bookmarkFile);
        if (saved == null) return;
        int target = saved.findPage(book);
        if (target < 0) return;
        chapter = target;
        sectionContents = saved.sectionContents();
        indexPage = Math.clamp(saved.indexPage(), 0, (book.sections().size() - 1) / ROWS);
        sectionPage = Math.clamp(saved.sectionPage(), 0, (sectionEnd() - sectionStart() - 1) / ROWS);
        bodyScroll = saved.bodyScroll();
        structureLayer = Math.clamp(saved.structureLayer(), 0, Math.max(0, pages.get(chapter).content().layers().size() - 1));
        if (materialCatalogPage >= 0) {
            filterMaterials(saved.materialQuery());
            catalogScroll = saved.catalogScroll();
        }
    }

    @Override public void removed() {
        super.removed();
        new GuideBookmark(book.sections().get(sectionForPage(chapter)).name(), chapterId(), indexPage,
            sectionPage, sectionContents, bodyScroll, structureLayer, materialQuery, catalogScroll).write(bookmarkFile);
    }

    private static BookDefinition withPackMaterials(BookDefinition book, Minecraft minecraft) {
        if (minecraft.level == null || book.pages().stream().noneMatch(page -> page.type().equals(MATERIAL_CATALOG))) {
            return book;
        }
        var pages = new java.util.ArrayList<>(book.pages());
        int start = pages.size();
        community.masterforge.tool.PackMaterial.definitions(minecraft.level.registryAccess())
            .sorted(java.util.Comparator.comparing(entry -> entry.key().identifier().toString()))
            .forEach(entry -> {
                var id = entry.key().identifier();
                var material = entry.value();
                var ingredients = material.ingredient().items()
                    .map(item -> BuiltInRegistries.ITEM.getKey(item.value())).toList();
                if (!ingredients.isEmpty()) {
                    pages.add(new BookDefinition.Page(id.toString(), "material",
                        new PackMaterialPage(id, material, ingredients)));
                }
            });
        if (pages.size() == start) return book;
        var sections = new java.util.ArrayList<>(book.sections());
        sections.add(new BookDefinition.Section("pack_materials", "book.masterforge.pack_materials",
            Identifier.withDefaultNamespace("amethyst_shard"), start));
        return new BookDefinition(book.title(), book.background(), java.util.List.copyOf(sections), java.util.List.copyOf(pages));
    }

    private record PackMaterialPage(Identifier id, community.masterforge.tool.PackMaterial material,
                                    java.util.List<Identifier> items) implements BookDefinition.PageContent {
        @Override public String title() { return "material." + id.getNamespace() + "." + id.getPath().replace('/', '.'); }
        @Override public String text() { return "book.masterforge.material." + material.base().id; }
        @Override public community.masterforge.tool.Material displayMaterial() {
            return community.masterforge.tool.Material.fromPack(id, material);
        }
        @Override public Component body() {
            var input = Component.empty();
            for (var item : items) {
                if (!input.getSiblings().isEmpty()) input.append(", ");
                input.append(new ItemStack(BuiltInRegistries.ITEM.getValue(item)).getHoverName());
            }
            return Component.translatable("book.masterforge.pack_material_input", input, material.unitsPerItem())
                .append("\n").append(Component.translatable("book.masterforge.pack_material_base",
                    Component.translatable("material.masterforge." + material.base().id),
                    String.format(java.util.Locale.ROOT, "#%06X", material.color())))
                .append("\n").append(Component.translatable("book.masterforge.pack_material_stats",
                    material.headDurability(), material.speed(), material.attack()))
                .append("\n").append(Component.translatable("book.masterforge.material_handle",
                    material.handleMultiplier(), material.handleDurability(), material.extraDurability()));
        }
    }

    private static Component pageTitle(BookDefinition.PageContent page) {
        if (page instanceof PackMaterialPage pack) {
            return Component.translatableWithFallback(pack.title(),
                new ItemStack(BuiltInRegistries.ITEM.getValue(pack.items().getFirst())).getHoverName().getString());
        }
        return Component.translatable(page.title());
    }

    static void open(Identifier bookId) {
        var minecraft = Minecraft.getInstance();
        try {
            var book = BookLoader.load(minecraft.getResourceManager(), bookId, minecraft.getLanguageManager().getSelected());
            minecraft.gui.setScreen(new GuideBookScreen(withPackMaterials(book, minecraft), GuideBookmark.file(minecraft, bookId)));
        } catch(IOException | RuntimeException error) {
            com.mojang.logging.LogUtils.getLogger().error("Could not open workshop book {}", bookId, error);
            if(minecraft.player != null) minecraft.player.sendOverlayMessage(Component.translatable("book.masterforge.open_error"));
        }
    }

    @Override protected void init() {
        spread = Math.min(346, width - 12);
        left = (width - spread) / 2;
        top = (height - 172) / 2;
        // 字体、窗口宽度或可用材料可能发生变化，排版后再校正滚动范围。
        if (bodyScroll != 0) bodyScroll = Math.clamp(bodyScroll, 0, Math.max(0, textLines().size() - BODY_ROWS));
        catalogScroll = Math.clamp(catalogScroll, 0, maxCatalogScroll());
        addRenderableWidget(Button.builder(Component.literal("‹"), button -> browse(-1)).bounds(left + 12, top + 145, 21, 18).build());
        addRenderableWidget(Button.builder(Component.literal("›"), button -> browse(1)).bounds(left + spread - 33, top + 145, 21, 18).build());
        addRenderableWidget(Button.builder(Component.literal("≡"), button -> {
            sectionContents = !sectionContents;
            sectionPage = (chapter - sectionStart()) / ROWS;
        }).tooltip(net.minecraft.client.gui.components.Tooltip.create(
            Component.translatable("book.masterforge.section_contents")))
            .bounds(left + spread / 2 - 26, top + 9, 15, 16).build());
        if(book.sections().size() > ROWS || book.pages().size() > ROWS) {
            addRenderableWidget(Button.builder(Component.literal("▲"), button -> browseIndex(-1))
                .bounds(left + spread / 2 - 65, top + 145, 16, 18).build());
            addRenderableWidget(Button.builder(Component.literal("▼"), button -> browseIndex(1))
                .bounds(left + spread / 2 - 47, top + 145, 16, 18).build());
        }
        if(materialCatalogPage >= 0) {
            addRenderableWidget(Button.builder(Component.translatable("book.masterforge.material_catalog.back"),
                button -> select(materialCatalogPage)).bounds(left + 36, top + 145, 70, 18).build());
        }
        if (materialCatalogPage >= 0) {
            var label = Component.translatable("book.masterforge.material_search");
            materialSearch = new net.minecraft.client.gui.components.EditBox(font, left + spread / 2 + 10, top + 30,
                spread - spread / 2 - 21, 15, label);
            materialSearch.setHint(label);
            materialSearch.setValue(materialQuery);
            materialSearch.setResponder(this::filterMaterials);
            addRenderableWidget(materialSearch);
            updateSearchVisibility();
        }
        addRenderableWidget(Button.builder(Component.translatable("gui.done"), button -> onClose())
            .bounds(left + spread / 2 - 39, top + 179, 78, 18).build());
    }

    int visibleStructureLayer() { return structureLayer; }

    String chapterId() { return book.pages().get(chapter).id(); }

    private int sectionStart() { return book.sections().get(sectionForPage(chapter)).firstPage(); }

    private int sectionEnd() {
        int next = sectionForPage(chapter) + 1;
        return next < book.sections().size() ? book.sections().get(next).firstPage() : book.pages().size();
    }

    private int indexSize() { return sectionContents ? sectionEnd() - sectionStart() : book.sections().size(); }

    private void browseIndex(int step) {
        if(sectionContents) {
            sectionPage = Math.clamp(sectionPage + step, 0, (indexSize() - 1) / ROWS);
            return;
        }
        indexPage = Math.clamp(indexPage + step, 0, (book.sections().size() - 1) / ROWS);
    }

    private void browse(int step) { select(Math.clamp(chapter + step, 0, book.pages().size() - 1)); }

    private void select(int target) {
        if(chapter == target) return;
        chapter = target;
        indexPage = sectionForPage(chapter) / ROWS;
        sectionPage = (chapter - sectionStart()) / ROWS;
        bodyScroll = 0;
        structureLayer = 0;
        updateSearchVisibility();
    }

    private void updateSearchVisibility() {
        if (materialSearch == null) return;
        boolean catalog = chapter == materialCatalogPage;
        materialSearch.setVisible(catalog);
        if (!catalog && getFocused() == materialSearch) setFocused(null);
    }

    private void filterMaterials(String query) {
        materialQuery = query;
        var terms = normalizeSearch(query).split(" +");
        filteredMaterials = query.isBlank() ? materialPages : materialPages.stream().filter(index -> {
            var page = book.pages().get(index);
            var content = page.content();
            var searchable = new StringBuilder(page.id()).append(' ').append(pageTitle(content).getString());
            for (var id : content.items()) {
                searchable.append(' ').append(id).append(' ')
                    .append(new ItemStack(BuiltInRegistries.ITEM.getValue(id)).getHoverName().getString());
            }
            var text = normalizeSearch(searchable.toString());
            return java.util.Arrays.stream(terms).allMatch(text::contains);
        }).toList();
        catalogScroll = 0;
    }

    private static String normalizeSearch(String text) {
        return text.toLowerCase(java.util.Locale.ROOT).replace('_', ' ').strip();
    }

    @Override public boolean mouseScrolled(double x, double y, double deltaX, double deltaY) {
        int center = left + spread / 2;
        if(x >= left && x < center && y >= top + 30 && y < top + 138 && deltaY != 0
            && indexSize() > ROWS) {
            browseIndex(deltaY < 0 ? 1 : -1);
            return true;
        }
        if(x > center && x < left + spread && y >= top + 31 && y < top + 143 && deltaY != 0) {
            if(chapter == materialCatalogPage) {
                catalogScroll = Math.clamp(catalogScroll + (deltaY < 0 ? 1 : -1), 0, maxCatalogScroll());
                return true;
            }
            var layers = book.pages().get(chapter).content().layers();
            if(!layers.isEmpty()) {
                structureLayer = Math.clamp(structureLayer + (deltaY < 0 ? 1 : -1), 0, layers.size() - 1);
                return true;
            }
            int maximum = Math.max(0, textLines().size() - BODY_ROWS);
            bodyScroll = Math.clamp(bodyScroll + (deltaY < 0 ? 1 : -1), 0, maximum);
            return true;
        }
        return super.mouseScrolled(x, y, deltaX, deltaY);
    }

    private int sectionForPage(int page) {
        int index = 0;
        while(index + 1 < book.sections().size() && book.sections().get(index + 1).firstPage() <= page) index++;
        return index;
    }

    private java.util.List<net.minecraft.util.FormattedCharSequence> textLines() {
        var page = book.pages().get(chapter);
        return font.split(page.content().body(), spread - spread / 2 - 24);
    }

    @Override public boolean mouseClicked(net.minecraft.client.input.MouseButtonEvent event, boolean doubleClick) {
        if(event.button() == InputConstants.MOUSE_BUTTON_LEFT && event.x() >= left + 13 && event.x() < left + spread / 2 - 11) {
            int offset = (int)event.y() - top - 33;
            int target = (sectionContents ? sectionPage : indexPage) * ROWS + offset / 14;
            if(offset >= 0 && offset < 14 * ROWS && target < indexSize()) {
                select(sectionContents ? sectionStart() + target : book.sections().get(target).firstPage());
                return true;
            }
        }
        if(event.button() == InputConstants.MOUSE_BUTTON_LEFT && chapter == materialCatalogPage) {
            int target = materialAt(event.x(), event.y());
            if(target >= 0) {
                select(filteredMaterials.get(target));
                return true;
            }
        }
        return super.mouseClicked(event, doubleClick);
    }

    @Override public void extractRenderState(GuiGraphicsExtractor g, int mouseX, int mouseY, float partialTick) {
        int center = left + spread / 2;
        g.blit(RenderPipelines.GUI_TEXTURED, book.background(), left, top, 0F, 0F, spread, 172, 412, 200, 512, 512);
        g.blit(RenderPipelines.GUI_TEXTURED, book.background(), left + 5, top + 4, 8F, 205F,
            spread - 10, 164, 399, 187, 512, 512);
        drawIndex(g, center, mouseX, mouseY);
        var page = book.pages().get(chapter);
        var entry = page.content();
        g.text(font, pageTitle(entry), center + 10, top + 14, INK, false);
        var area = new PageArea(center, top, spread - spread / 2, 172, mouseX, mouseY);
        var layout = PAGE_RENDERERS.getOrDefault(page.type(), PAGE_RENDERERS.get("text"));
        layout.draw(this, g, area, entry);
        g.text(font, Component.literal((chapter + 1) + " / " + book.pages().size()), center + 12, top + 151, INK, false);
        super.extractRenderState(g, mouseX, mouseY, partialTick);
    }
    private int materialColumns() { return Math.max(1, (spread - spread / 2 - 19) / MATERIAL_CELL); }
    private int maxCatalogScroll() { return Math.max(0, Math.ceilDiv(filteredMaterials.size(), materialColumns()) - MATERIAL_ROWS); }

    private int materialAt(double x, double y) {
        double insetX = x - (left + spread / 2 + 10);
        double insetY = y - (top + 48);
        int columns = materialColumns();
        if(insetX < 0 || insetX >= columns * MATERIAL_CELL || insetY < 0 || insetY >= MATERIAL_ROWS * MATERIAL_CELL) return -1;
        if(insetX % MATERIAL_CELL >= 21 || insetY % MATERIAL_CELL >= 21) return -1;
        int row = (int)insetY / MATERIAL_CELL + catalogScroll;
        int index = row * columns + (int)insetX / MATERIAL_CELL;
        return index < filteredMaterials.size() ? index : -1;
    }

    private void drawMaterialCatalog(GuiGraphicsExtractor g, PageArea area, BookDefinition.PageContent entry) {
        int columns = materialColumns();
        int first = catalogScroll * columns;
        int hovered = materialAt(area.mouseX(), area.mouseY());
        for(int index = first; index < Math.min(first + columns * MATERIAL_ROWS, filteredMaterials.size()); index++) {
            var material = book.pages().get(filteredMaterials.get(index)).content();
            int cell = index - first;
            int x = area.left() + 10 + cell % columns * MATERIAL_CELL;
            int y = area.top() + 48 + cell / columns * MATERIAL_CELL;
            g.fill(x, y, x + 21, y + 21, index == hovered ? 0xFFA09067 : 0xFFBDAE8E);
            g.fill(x + 1, y + 1, x + 20, y + 20, index == hovered ? 0xFFF2E8C8 : 0xFFDED2B4);
            material.items().stream().findFirst().ifPresent(icon ->
                g.item(new ItemStack(BuiltInRegistries.ITEM.getValue(icon)), x + 2, y + 2));
            if(index == hovered) g.setTooltipForNextFrame(pageTitle(material), area.mouseX(), area.mouseY());
        }
        if (filteredMaterials.isEmpty()) {
            g.text(font, Component.translatable("book.masterforge.material_search_empty"),
                area.left() + 10, area.top() + 53, INK, false);
        }
    }

    private void drawIndex(GuiGraphicsExtractor g, int center, int mouseX, int mouseY) {
        int activeSection = sectionForPage(chapter);
        var section = book.sections().get(activeSection);
        var heading = sectionContents ? Component.translatable(section.title()) : title;
        g.enableScissor(left + 12, top + 10, center - 28, top + 28);
        g.text(font, heading, left + 13, top + 14, INK, false);
        g.disableScissor();
        int page = sectionContents ? sectionPage : indexPage;
        for(int row = 0; row < ROWS; row++) {
            int selected = page * ROWS + row;
            if(selected >= indexSize()) break;
            int y = top + 33 + 14 * row;
            int targetPage = sectionContents ? sectionStart() + selected : book.sections().get(selected).firstPage();
            var content = book.pages().get(targetPage).content();
            var label = sectionContents ? pageTitle(content) : Component.translatable(book.sections().get(selected).title());
            boolean selectedRow = sectionContents ? targetPage == chapter : selected == activeSection;
            if(selectedRow) g.fill(left + 10, y - 2, center - 8, y + 11, 0xFFD8CAA7);
            var icon = sectionContents ? content.items().stream().findFirst().orElse(section.icon())
                : book.sections().get(selected).icon();
            g.item(new ItemStack(BuiltInRegistries.ITEM.getValue(icon)), left + 13, y - 3);
            g.enableScissor(left + 33, y, center - 9, y + 10);
            g.text(font, label, left + 34, y, INK, false);
            g.disableScissor();
            if(font.width(label) > center - left - 43 && mouseX >= left + 33 && mouseX < center - 8
                    && mouseY >= y - 2 && mouseY < y + 11) {
                g.setTooltipForNextFrame(label, mouseX, mouseY);
            }
        }
        if(indexSize() > ROWS) {
            var index = Component.literal((page + 1) + " / " + Math.ceilDiv(indexSize(), ROWS));
            g.text(font, index, center - 27, top + 151, INK, false);
        }
    }

    private void drawArticle(GuiGraphicsExtractor g, int mouseX, int mouseY, int center, BookDefinition.PageContent entry) {
        var lines = textLines();
        for(int row = 0; row < BODY_ROWS && bodyScroll + row < lines.size(); row++) {
            g.text(font, lines.get(bodyScroll + row), center + 10, top + 33 + row * 9, INK, false);
        }
        if(lines.size() > BODY_ROWS) {
            int x = left + spread - 9;
            int thumb = 68 * bodyScroll / (lines.size() - BODY_ROWS);
            g.fill(x, top + 33, x + 2, top + 109, 0xFFCBBB95);
            g.fill(x, top + 33 + thumb, x + 2, top + 41 + thumb, 0xFF766853);
        }
        var items = entry.items();
        int maximum = (spread - spread / 2 - 16) / 18;
        for(int i = 0; i < Math.min(items.size(), maximum); i++) {
            var item = BuiltInRegistries.ITEM.getValue(items.get(i));
            var stack = new ItemStack(item);
            int x = center + 10 + i * 18;
            g.item(stack, x, top + 123);
            if(mouseX >= x && mouseX < x + 16 && mouseY >= top + 123 && mouseY < top + 139) {
                g.setTooltipForNextFrame(stack.getHoverName(), mouseX, mouseY);
            }
        }
    }

    private void drawMaterial(GuiGraphicsExtractor graphics, PageArea area, BookDefinition.PageContent entry) {
        var material = entry.displayMaterial();
        if (material == null) {
            drawArticle(graphics, area.mouseX(), area.mouseY(), area.left(), entry);
            return;
        }
        int x = area.left() + 12;
        int y = area.top() + 34;
        int second = x + (area.width() - 21) / 2;
        int w = second - x - 2;
        materialStat(graphics, "head", null, x, y, INK, w);
        materialStat(graphics, "durability", material.headDurability, x, y + 11, 0xFF33784E, w);
        materialStat(graphics, "speed", format(material.speed), x, y + 22, 0xFF36658B, w);
        materialStat(graphics, "attack", format(material.attack), x, y + 33, 0xFF993B36, w);
        var harvest = material.harvestMaterial;
        String tier = harvest == net.minecraft.world.item.ToolMaterial.NETHERITE ? "tier_netherite"
            : harvest == net.minecraft.world.item.ToolMaterial.DIAMOND ? "tier_diamond"
            : harvest == net.minecraft.world.item.ToolMaterial.IRON ? "iron"
            : harvest == net.minecraft.world.item.ToolMaterial.STONE ? "stone" : "wood";
        materialStat(graphics, "harvest", Component.translatable("material.masterforge." + tier), x, y + 44, 0xFF33784E, w);
        materialStat(graphics, "handle", null, second, y, INK, w);
        materialStat(graphics, "multiplier", format(material.handleMultiplier), second, y + 11, 0xFF886825, w);
        materialStat(graphics, "durability", material.handleDurability, second, y + 22, 0xFF33784E, w);
        materialStat(graphics, "binding", null, second, y + 35, INK, w);
        materialStat(graphics, "durability", material.extraDurability, second, y + 46, 0xFF33784E, w);

        var traits = new java.util.ArrayList<Component>();
        var stack = new ItemStack(community.masterforge.MasterForge.PICKAXE.get());
        community.masterforge.tool.MaterialTraits.addTooltips(stack,
            new community.masterforge.tool.ToolComposition(material, material, material), traits::add);
        community.masterforge.tool.MaterialTraits.addGuideTraits(material, traits::add);
        int shown = Math.min(traits.size(), 8);
        for (int i = 0; i < shown; i++) {
            var description = traits.get(i);
            String name = description.getString().split(" · |：|: ", 2)[0];
            int tx = i % 2 == 0 ? x : second;
            int ty = y + 62 + 11 * (i / 2);
            var label = Component.literal(font.plainSubstrByWidth(name, w));
            graphics.text(font, label, tx, ty, 0xFF30576A, false);
            int textWidth = font.width(label);
            graphics.fill(tx, ty + 9, tx + textWidth, ty + 10, 0xFF30576A);
            if (area.mouseX() >= tx && area.mouseX() < tx + textWidth
                && area.mouseY() >= ty && area.mouseY() < ty + 11) {
                var tooltip = font.split(description, 220);
                graphics.setTooltipForNextFrame(font, tooltip, area.mouseX(), area.mouseY());
            }
        }
        if(material.structural()) {
            var parts = new community.masterforge.tool.ToolComposition(material, material, material);
            var examples = new ItemStack[] {
                community.masterforge.MasterForge.part(material, community.masterforge.tool.ToolPartItem.Kind.SWORD_BLADE),
                community.masterforge.MasterForge.toolItem(community.masterforge.tool.ToolType.BROADSWORD).getDefaultInstance(),
                community.masterforge.MasterForge.toolItem(community.masterforge.tool.ToolType.PICKAXE).getDefaultInstance(),
                community.masterforge.MasterForge.FORGED_CHESTPLATE.get().getDefaultInstance()
            };
            for(int i=0;i<examples.length;i++) {
                int dx=x+i*20, dy=area.top()+141;
                if(i>0) examples[i].set(community.masterforge.MasterForge.COMPOSITION.get(),parts);
                graphics.item(examples[i],dx,dy);
                if(area.mouseX()>=dx && area.mouseX()<dx+16 && area.mouseY()>=dy && area.mouseY()<dy+16)
                    graphics.setTooltipForNextFrame(examples[i].getHoverName(),area.mouseX(),area.mouseY());
            }
        }
        entry.items().stream().findFirst().ifPresent(item -> graphics.item(
            new ItemStack(BuiltInRegistries.ITEM.getValue(item)), area.left() + area.width() - 29, area.top() + 9));
    }

    private static String format(float value) {
        return java.math.BigDecimal.valueOf(value).setScale(2, java.math.RoundingMode.HALF_UP).stripTrailingZeros().toPlainString();
    }

    private void materialStat(GuiGraphicsExtractor graphics, String key, Object value, int x, int y, int color, int w) {
        String id = "book.masterforge.material_panel." + key;
        var label = value == null ? Component.translatable(id).getString() : Component.translatable(id, value).getString();
        graphics.text(font, Component.literal(font.plainSubstrByWidth(label, w)), x, y, color, false);
    }

    private void drawStructure(GuiGraphicsExtractor g, int mouseX, int mouseY, int center, BookDefinition.PageContent entry) {
        var layer = entry.layers().get(structureLayer);
        g.textWithWordWrap(font, Component.translatable(entry.text()), center + 10, top + 32,
            spread - spread / 2 - 22, INK, false);
        int width = layer.rows().stream().mapToInt(String::length).max().orElse(1);
        int x0 = center + 10;
        int y0 = top + 63;
        int visibleColumns = Math.min(width, (left + spread - x0 - 9) / 18);
        for(int row = 0; row < layer.rows().size(); row++) {
            String line = layer.rows().get(row);
            for(int col = 0; col < Math.min(line.length(), visibleColumns); col++) {
                int x = x0 + col * 18;
                int y = y0 + row * 14;
                var itemId = layer.palette().get(line.substring(col, col + 1));
                g.fill(x, y, x + 16, y + 14, 0xFFDFD4B7);
                if(itemId == null) continue;
                var stack = new ItemStack(BuiltInRegistries.ITEM.getValue(itemId));
                g.item(stack, x, y - 1);
                if(mouseX >= x && mouseX < x + 16 && mouseY >= y && mouseY < y + 14) {
                    g.setTooltipForNextFrame(stack.getHoverName(), mouseX, mouseY);
                }
            }
        }
        g.text(font, Component.translatable(layer.title()), x0, top + 136, INK, false);
    }

}
