package community.masterforge.client;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.minecraft.util.context.ContextMap;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.display.FurnaceRecipeDisplay;
import net.minecraft.world.item.crafting.display.RecipeDisplay;
import net.minecraft.world.item.crafting.display.ShapedCraftingRecipeDisplay;
import net.minecraft.world.item.crafting.display.ShapelessCraftingRecipeDisplay;
import net.minecraft.world.item.crafting.display.SlotDisplay;
import net.minecraft.world.item.crafting.display.SlotDisplayContext;
import net.minecraft.world.item.crafting.display.StonecutterRecipeDisplay;

/** 工坊指南的只读配方预览。可选的 JEI 插件只在其运行时有效期间接管打开操作。 */
public final class GuideRecipeScreen extends Screen {
    private static final org.slf4j.Logger LOGGER = com.mojang.logging.LogUtils.getLogger();
    private static volatile Consumer<ItemStack> viewer;
    private static final int INK = 0xFF382919;
    private final GuideBookScreen book;
    private List<Preview> recipes = List.of();
    private int page;
    private String message = "loading";

    private GuideRecipeScreen(GuideBookScreen book, ItemStack stack) {
        super(stack.getHoverName());
        this.book = book;
    }

    public static void setViewer(Consumer<ItemStack> handler) {
        viewer = handler;
    }

    static void open(GuideBookScreen book, ItemStack stack) {
        Minecraft game = Minecraft.getInstance();
        if (game.gui.screen() != book || game.player == null || game.level == null || stack.isEmpty()) return;
        var currentViewer = viewer;
        if (currentViewer != null) {
            try {
                currentViewer.accept(stack);
            } catch (RuntimeException error) {
                LOGGER.warn("Could not open the recipe viewer for {}", stack.getItem(), error);
            }
            if (game.gui.screen() != book) return;
        }
        var screen = new GuideRecipeScreen(book, stack);
        game.gui.setScreen(screen);
        screen.lookup(stack.copy());
    }

    private void lookup(ItemStack target) {
        var server = minecraft.getSingleplayerServer();
        var matches = new ArrayList<Preview>();
        if (server == null) {
            // 联机仅使用服务器已发给玩家的配方，不读取本机数据包猜测服务器规则。
            var context = SlotDisplayContext.fromLevel(minecraft.level);
            for (var group : minecraft.player.getRecipeBook().getCollections()) {
                for (var entry : group.getRecipes()) collect(matches, target, entry.display(), context);
            }
            finish(matches, "unknown");
        } else {
            // 单机中未解锁的配方也能查看。只在服务器线程访问配方管理器，返回只读预览。
            server.execute(() -> {
                var context = SlotDisplayContext.fromLevel(server.overworld());
                var manager = server.getRecipeManager();
                for (var holder : manager.getRecipes()) {
                    manager.listDisplaysForRecipe(holder.id(), entry -> collect(matches, target, entry.display(), context));
                }
                minecraft.execute(() -> finish(matches, "missing"));
            });
        }
    }

    private void finish(List<Preview> matches, String emptyMessage) {
        if (minecraft.gui.screen() != this) return; // 查询期间可能已按 Esc 或退出世界。
        recipes = List.copyOf(matches);
        message = emptyMessage;
        if (recipes.size() > 1) rebuildWidgets();
    }

    private record Preview(ItemStack station, List<List<ItemStack>> inputs, int columns,
                           boolean shapeless, ItemStack result) {}

    private static void collect(List<Preview> matches, ItemStack target, RecipeDisplay display, ContextMap context) {
        List<SlotDisplay> inputs;
        int columns;
        switch (display) {
            case ShapedCraftingRecipeDisplay d -> {
                inputs = d.ingredients();
                columns = d.width();
            }
            case ShapelessCraftingRecipeDisplay d -> {
                inputs = d.ingredients();
                columns = Math.min(3, inputs.size());
            }
            case FurnaceRecipeDisplay d -> {
                inputs = List.of(d.ingredient(), d.fuel());
                columns = 1;
            }
            case StonecutterRecipeDisplay d -> {
                inputs = List.of(d.input());
                columns = 1;
            }
            default -> { return; }
        }
        if (columns < 1 || columns > 3 || inputs.size() > columns * 3) return;
        // 第三方模组可以自定义槽位，单个无法解析的配方不应导致整本手册不可用。
        try {
            var result = display.result().resolveForFirstStack(context);
            // 不同底座的锻造台共用物品 ID。只忽略产出数量，保留材料等组件的区别。
            if (result.isEmpty() || !ItemStack.isSameItemSameComponents(result, target)) return;
            matches.add(new Preview(display.craftingStation().resolveForFirstStack(context),
                inputs.stream().map(slot -> slot.resolveForStacks(context)).toList(), columns,
                display instanceof ShapelessCraftingRecipeDisplay, result));
        } catch (RuntimeException error) {
            LOGGER.debug("Could not preview recipe for {}", target.getItem(), error);
        }
    }

    @Override public void onClose() {
        minecraft.gui.setScreen(book);
    }

    @Override protected void init() {
        int x = width / 2, y = height / 2 + 51;
        addRenderableWidget(Button.builder(Component.translatable("book.masterforge.recipe.back"), b -> onClose())
            .bounds(x - 50, y, 100, 20).build());
        if (recipes.size() > 1) {
            addRenderableWidget(Button.builder(Component.literal("‹"), b -> page = Math.floorMod(page - 1, recipes.size()))
                .bounds(x - 94, y, 22, 20).build());
            addRenderableWidget(Button.builder(Component.literal("›"), b -> page = (page + 1) % recipes.size())
                .bounds(x + 72, y, 22, 20).build());
        }
    }

    @Override public void extractRenderState(GuiGraphicsExtractor g, int mouseX, int mouseY, float partialTick) {
        int cx = width / 2, cy = height / 2;
        g.fill(cx - 113, cy - 82, cx + 113, cy + 80, 0xFF574734);
        g.fill(cx - 110, cy - 79, cx + 110, cy + 77, 0xFFFFF7E1);
        g.outline(cx - 107, cy - 76, 214, 150, 0xFFD4C39E);
        g.text(font, font.plainSubstrByWidth(title.getString(), 168), cx - 96, cy - 66, INK, false);
        if (recipes.size() > 1) {
            String count = (page + 1) + "/" + recipes.size();
            g.text(font, count, cx + 96 - font.width(count), cy - 66, INK, false);
        }
        g.fill(cx - 96, cy - 52, cx + 96, cy - 51, 0xFFCDBA93);
        if (recipes.isEmpty()) {
            g.textWithWordWrap(font, Component.translatable("book.masterforge.recipe." + message),
                cx - 92, cy - 20, 184, INK, false);
        } else {
            Preview preview = recipes.get(page);
            int rows = Math.ceilDiv(preview.inputs.size(), preview.columns);
            long tick = net.minecraft.util.Util.getMillis() / 1200;
            for (int i = 0; i < preview.inputs.size(); i++) {
                var variants = preview.inputs.get(i);
                var stack = variants.isEmpty() ? ItemStack.EMPTY : variants.get(Math.floorMod(tick, variants.size()));
                int x = cx - 44 - preview.columns * 11 + (i % preview.columns) * 22;
                int y = cy - 10 - rows * 11 + (i / preview.columns) * 22;
                drawSlot(g, stack, x, y, mouseX, mouseY);
            }
            g.fill(cx + 6, cy - 12, cx + 24, cy - 9, 0xFF815833);
            for (int i = 0; i < 6; i++) {
                g.fill(cx + 23 + i, cy - 16 + i, cx + 24 + i, cy - 5 - i, 0xFF815833);
            }
            drawSlot(g, preview.result, cx + 44, cy - 21, mouseX, mouseY);
            var caption = preview.station.getHoverName().copy();
            if (preview.shapeless) caption.append(" · ").append(Component.translatable("book.masterforge.recipe.shapeless"));
            g.item(preview.station, cx - 78, cy + 27);
            g.text(font, font.plainSubstrByWidth(caption.getString(), 150), cx - 56, cy + 31, INK, false);
        }
        super.extractRenderState(g, mouseX, mouseY, partialTick);
    }

    private void drawSlot(GuiGraphicsExtractor g, ItemStack stack, int x, int y, int mouseX, int mouseY) {
        boolean hovered = mouseX >= x && mouseX < x + 21 && mouseY >= y && mouseY < y + 21;
        g.fill(x, y, x + 21, y + 21, 0xFFAB986F);
        g.fill(x + 1, y + 1, x + 20, y + 20, hovered ? 0xFFFFFBF2 : 0xFFE8DDBF);
        if (stack.isEmpty()) return;
        g.item(stack, x + 2, y + 2);
        g.itemDecorations(font, stack, x + 2, y + 2);
        if (hovered) g.setTooltipForNextFrame(font, stack, mouseX, mouseY);
    }
}
