package community.masterforge.compat;

import community.masterforge.MasterForge;
import community.masterforge.registry.ModFluids;
import community.masterforge.registry.ModItems;
import community.masterforge.registry.ModFluids.Metal;
import java.util.List;
import mezz.jei.api.gui.builder.IRecipeLayoutBuilder;
import mezz.jei.api.gui.drawable.IDrawable;
import mezz.jei.api.gui.ingredient.IRecipeSlotsView;
import mezz.jei.api.helpers.IGuiHelper;
import mezz.jei.api.recipe.IFocusGroup;
import mezz.jei.api.recipe.RecipeIngredientRole;
import mezz.jei.api.recipe.category.IRecipeCategory;
import mezz.jei.api.recipe.types.IRecipeType;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.world.item.ItemStack;

final class ProductionCategory implements IRecipeCategory<ProductionCategory.Entry> {
    record Liquid(List<Metal> materials, int amount) {
        Liquid(Metal metal, int amount) { this(List.of(metal), amount); }
        Liquid { materials = List.copyOf(materials); }
        Metal metal() { return materials.getFirst(); }
    }

    record Entry(Identifier id, ItemStack template, List<ItemStack> materials, ItemStack result, ItemStack offcut,
                 ItemStack catalyst, List<Liquid> liquids, Liquid liquidResult, List<ItemStack> required, int heatingTicks,
                 List<Entry> variants) {
        Entry(Identifier id, ItemStack template, List<ItemStack> materials, ItemStack result, ItemStack offcut,
              ItemStack catalyst, List<Liquid> liquids, Liquid liquidResult, List<ItemStack> required, int heatingTicks) {
            this(id, template, materials, result, offcut, catalyst, liquids, liquidResult, required, heatingTicks, List.of());
        }

        boolean embossment() {
            return !variants.isEmpty() && result.has(community.masterforge.registry.ModDataComponents.EMBOSSMENT.get());
        }

        int extraSlots() {
            return variants.isEmpty() ? 0 : variants.getFirst().required.size();
        }

        static Entry cycling(Identifier id, List<Entry> variants) {
            var first = variants.getFirst();
            return new Entry(id, first.template, first.materials, first.result, ItemStack.EMPTY, first.catalyst,
                List.of(), null, List.of(), 0, List.copyOf(variants));
        }

        Entry(Identifier id, ItemStack template, List<ItemStack> materials, ItemStack result, ItemStack offcut) {
            this(id, template, materials, result, offcut, ItemStack.EMPTY);
        }

        Entry(Identifier id, ItemStack template, List<ItemStack> materials, ItemStack result, ItemStack offcut, ItemStack catalyst) {
            this(id, template, materials, result, offcut, catalyst, List.of(), null, List.of(), 0);
        }

        Entry pouring(Metal metal, int volume) {
            return new Entry(id, template, materials, result, offcut, catalyst, List.of(new Liquid(metal, volume)), null, List.of(), 0);
        }

        Entry melting(Metal metal, int volume, int ticks) {
            return new Entry(id, template, materials, result, offcut, catalyst, List.of(), new Liquid(metal, volume), List.of(), ticks);
        }

        Entry requiring(List<ItemStack> items) {
            return new Entry(id, template, materials, result, offcut, catalyst, liquids, liquidResult, List.copyOf(items), heatingTicks);
        }

        Entry alloy(List<Liquid> inputs, Liquid output) {
            return new Entry(id, template, materials, result, offcut, catalyst, List.copyOf(inputs), output, List.of(), 0);
        }
    }

    static final IRecipeType<Entry> UPGRADE = IRecipeType.create(MasterForge.MOD_ID, "tool_upgrade", Entry.class);
    static final IRecipeType<Entry> MELTING = IRecipeType.create(MasterForge.MOD_ID, "melting", Entry.class);
    static final IRecipeType<Entry> ALLOY = IRecipeType.create(MasterForge.MOD_ID, "alloying", Entry.class);
    static final IRecipeType<Entry> BASIN = IRecipeType.create(MasterForge.MOD_ID, "basin_casting", Entry.class);
    static final IRecipeType<Entry> CAST_MAKE = IRecipeType.create(MasterForge.MOD_ID, "cast_making", Entry.class);
    static final IRecipeType<Entry> CAST_USE = IRecipeType.create(MasterForge.MOD_ID, "iron_casting", Entry.class);
    static final IRecipeType<Entry> STENCIL = IRecipeType.create(MasterForge.MOD_ID, "stencil_table", Entry.class);
    static final IRecipeType<Entry> BUILDER = IRecipeType.create(MasterForge.MOD_ID, "part_builder", Entry.class);

    private static final int ALLOY_HEIGHT = 36;

    private record TankBackground(int width) implements IDrawable {
        @Override public int getWidth() { return width + 2; }
        @Override public int getHeight() { return ALLOY_HEIGHT + 2; }

        @Override public void draw(GuiGraphicsExtractor graphics, int x, int y) {
            int right = x + getWidth(), bottom = y + getHeight();
            graphics.fill(x, y, right, bottom, 0xFFFFFFFF);
            graphics.fill(x, y, right - 1, bottom - 1, 0xFF373737);
            graphics.fill(x + 1, y + 1, right - 1, bottom - 1, 0xFF8B8B8B);
        }
    }

    private final IRecipeType<Entry> type;
    private final String title;
    private final IDrawable icon;
    private final IDrawable arrow;

    ProductionCategory(IGuiHelper gui, boolean stencil) {
        this(gui, stencil ? STENCIL : BUILDER,
            stencil ? ModItems.STENCIL_TABLE_ITEM.get() : ModItems.PART_BUILDER_ITEM.get(),
            stencil ? "block.masterforge.stencil_table" : "block.masterforge.part_builder");
    }

    ProductionCategory(IGuiHelper gui, IRecipeType<Entry> type, net.minecraft.world.level.ItemLike block,
            String title) {
        this.type = type;
        this.title = title;
        this.icon = gui.createDrawableItemLike(block);
        this.arrow = gui.getRecipeArrow();
    }

    @Override public IRecipeType<Entry> getRecipeType() { return type; }
    @Override public Component getTitle() { return Component.translatable(title); }
    @Override public int getWidth() { return 146; }
    @Override public int getHeight() {
        if (type == ALLOY) return ALLOY_HEIGHT + 8;
        if (type == UPGRADE) return 48;
        return type == MELTING ? 42 : 28;
    }
    @Override public IDrawable getIcon() { return icon; }
    @Override public Identifier getIdentifier(Entry entry) { return entry.id(); }

    @Override public void setRecipe(IRecipeLayoutBuilder builder, Entry entry, IFocusGroup focuses) {
        if (!entry.variants().isEmpty()) {
            cyclingRecipe(builder, entry);
            return;
        }
        if(!entry.required().isEmpty()) {
            builder.addInputSlot(12, 5).setStandardSlotBackground().add(entry.template());
            builder.addInputSlot(32, 5).setStandardSlotBackground().addItemStacks(entry.materials());
            for(int i = 0; i < entry.required().size(); i++) {
                builder.addInputSlot(12 + i * 20, 26).setStandardSlotBackground().add(entry.required().get(i));
            }
            builder.addOutputSlot(112, 15).setOutputSlotBackground().add(entry.result());
            return;
        }
        if (type == ALLOY) {
            var inputs = entry.liquids();
            int capacity = inputs.stream().mapToInt(Liquid::amount).max().orElseThrow();
            int spacing = Math.min(20, 80 / inputs.size());
            int start = 46 - spacing * inputs.size() / 2 + 2;
            var tank = new TankBackground(spacing - 4);
            for (int i = 0; i < inputs.size(); i++) {
                var slot = builder.addInputSlot(start + i * spacing, 4).setBackground(tank, -1, -1);
                slot.setFluidRenderer(capacity, false, tank.width(), ALLOY_HEIGHT);
                addFluids(slot, inputs.get(i));
            }
            fluidSlot(builder.addOutputSlot(118, (getHeight() - 16) / 2).setOutputSlotBackground(), entry.liquidResult());
            builder.addInvisibleIngredients(RecipeIngredientRole.INPUT).add(entry.template()).addItemStacks(entry.materials());
            builder.addInvisibleIngredients(RecipeIngredientRole.OUTPUT).add(entry.result());
            return;
        }
        if(!entry.template().isEmpty()) builder.addInputSlot(13, 5).setStandardSlotBackground().add(entry.template());
        var materialSlot = builder.addInputSlot(entry.template().isEmpty() ? 27 : 41, 5).setStandardSlotBackground();
        if(entry.liquids().isEmpty()) {
            materialSlot.addItemStacks(entry.materials());
        } else {
            fluidSlot(materialSlot, entry.liquids().getFirst());
            builder.addInvisibleIngredients(RecipeIngredientRole.INPUT).addItemStacks(entry.materials());
        }
        if(!entry.catalyst().isEmpty()) builder.addInputSlot(61, 5).setStandardSlotBackground().add(entry.catalyst());
        var output = builder.addOutputSlot(102, 5).setOutputSlotBackground();
        if(entry.liquidResult() == null) output.add(entry.result());
        else fluidSlot(output, entry.liquidResult());
        if(!entry.offcut().isEmpty()) {
            builder.addOutputSlot(123, 5).setStandardSlotBackground().add(entry.offcut());
        }
    }

    private static void cyclingRecipe(IRecipeLayoutBuilder builder, Entry entry) {
        int extras = entry.extraSlots();
        boolean rows = extras > 2 || entry.embossment();
        int x = rows ? 25 : 25 - extras * 10;
        int y = rows ? 5 : 15;
        var tool = builder.addInputSlot(x, y).setStandardSlotBackground();
        var material = builder.addInputSlot(x + 20, y).setStandardSlotBackground();
        var result = builder.addOutputSlot(rows ? 114 : 103 + extras * 10, 15).setOutputSlotBackground();
        var first = entry.variants().getFirst();
        if (!entry.embossment()) material.add(first.materials().getFirst());
        for (int i = 0; i < extras; i++) {
            builder.addInputSlot((rows ? 5 : x + 42) + i * 20, rows ? 26 : 15)
                .setStandardSlotBackground().add(first.required().get(i));
        }
        for (var variant : entry.variants()) {
            tool.add(variant.template());
            if (entry.embossment()) material.add(variant.materials().getFirst());
            result.add(variant.result());
        }
        if (entry.embossment()) builder.createFocusLink(tool, material, result);
        else builder.createFocusLink(tool, result);
    }

    private static void fluidSlot(mezz.jei.api.gui.builder.IRecipeSlotBuilder slot, Liquid liquid) {
        slot.setFluidRenderer(liquid.amount(), true, 16, 16);
        addFluids(slot, liquid);
    }

    private static void addFluids(mezz.jei.api.gui.builder.IRecipeSlotBuilder slot, Liquid liquid) {
        for(var material : liquid.materials()) slot.add(ModFluids.source(material), liquid.amount());
    }

    @Override public void draw(Entry entry, IRecipeSlotsView slots, GuiGraphicsExtractor graphics, double mx, double my) {
        if (entry.embossment() || entry.extraSlots() > 2) {
            arrow.draw(graphics, 85, 14);
            return;
        }
        if (!entry.variants().isEmpty()) {
            int extras = entry.extraSlots();
            arrow.draw(graphics, 71 + extras * 10, 14);
            return;
        }
        if(!entry.required().isEmpty()) {
            arrow.draw(graphics, 85, 14);
            return;
        }
        if (type == ALLOY) {
            arrow.draw(graphics, 88, (getHeight() - arrow.getHeight()) / 2);
            return;
        }
        arrow.draw(graphics, entry.catalyst().isEmpty() ? 67 : 78, 4);
        if(entry.heatingTicks() > 0) {
            var duration = Component.translatable("jei.masterforge.melting_time", (entry.heatingTicks() + 19) / 20);
            graphics.text(Minecraft.getInstance().font, duration, 5, 29, 0xFF404040, false);
        }
    }
}
