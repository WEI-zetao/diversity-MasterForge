package community.masterforge.compat;

import community.masterforge.registry.ModDataComponents;
import community.masterforge.registry.ModItems;
import community.masterforge.registry.ModParts;
import community.masterforge.MasterForge;
import community.masterforge.tool.AssemblyRecipe;
import community.masterforge.tool.Material;
import community.masterforge.tool.ModularArmor;
import community.masterforge.tool.ModularTool;
import community.masterforge.tool.PackTrait;
import community.masterforge.tool.ArmorDefinition;
import community.masterforge.tool.ToolType;
import java.util.ArrayList;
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
import net.minecraft.world.item.crafting.CraftingInput;

final class ToolAssemblyCategory implements IRecipeCategory<ToolAssemblyCategory.Build> {
    static final IRecipeType<Build> STATION = IRecipeType.create(MasterForge.MOD_ID, "tool_station", Build.class);
    static final IRecipeType<Build> FORGE = IRecipeType.create(MasterForge.MOD_ID, "tool_forge", Build.class);
    static final IRecipeType<Build> ARMOR = IRecipeType.create(MasterForge.MOD_ID, "armor_forge", Build.class);

    record Build(Identifier id, List<List<ItemStack>> parts, ItemStack example) {}

    private final IRecipeType<Build> type;
    private final IDrawable icon;
    private final IDrawable arrow;

    ToolAssemblyCategory(IGuiHelper gui, IRecipeType<Build> type) {
        this.type = type;
        icon = gui.createDrawableItemLike(type == ARMOR ? ModItems.FORGED_CHESTPLATE.get()
            : type == FORGE ? ModItems.TOOL_FORGE_ITEM.get() : ModItems.TOOL_STATION_ITEM.get());
        arrow = gui.getRecipeArrow();
    }

    static List<Build> armorBuilds(boolean forge) {
        var entries = new ArrayList<Build>();
        var level = Minecraft.getInstance().level;
        var materials = Material.available(level == null ? null : level.registryAccess());
        for (int slot = 0; slot < ModularArmor.CORES.size(); slot++) {
            if (ModularArmor.item(slot).definition().requiresForge() != forge) continue;
            var kinds = ModularArmor.parts(slot);
            var choices = kinds.stream().map(kind -> materials.stream().filter(kind::supports)
                .map(material -> ModParts.part(material, kind)).toList()).toList();
            if (choices.stream().anyMatch(List::isEmpty)) continue;
            for (var core : materials) {
                var example = ModularArmor.example(slot, core, materials);
                if (example.isEmpty()) continue;
                var id = Identifier.fromNamespaceAndPath(MasterForge.MOD_ID, "armor/assembly/" + slot);
                entries.add(new Build(id, choices, example));
                break;
            }
        }
        return entries;
    }

    static List<Build> builds(boolean forge) {
        var entries = new ArrayList<Build>();
        var level = Minecraft.getInstance().level;
        var materials = Material.available(level == null ? null : level.registryAccess());
        for(ToolType type : ToolType.values()) {
            if(type.requiresForge() != forge) continue;
            heads: for(Material head : materials) {
                if(!type.head().supports(head)) continue;
                var slots = new ArrayList<List<ItemStack>>();
                for(int i = 0; i < type.parts().size(); i++) {
                    var kind = type.parts().get(i);
                    if(i == 1) {
                        slots.add(List.of(ModParts.part(head, kind)));
                        continue;
                    }
                    var choices = new ArrayList<ItemStack>();
                    Material example = kind.defaultMaterial(i == 0 ? Material.WOOD : Material.STONE);

                    for(Material material : materials) {
                        if(kind.supports(material) && (!PackTrait.has(head, type, 1, "squeaky") || !PackTrait.has(material, type, i, "autosmelt"))
                            && (!PackTrait.has(head, type, 1, "autosmelt") || !PackTrait.has(material, type, i, "squeaky"))) {
                            var stack = ModParts.part(material, kind);
                            if (example.equals(material)) choices.addFirst(stack);
                            else choices.add(stack);
                        }
                    }
                    if (choices.isEmpty()) continue heads;
                    slots.add(List.copyOf(choices));
                }
                var inputs = slots.stream().map(List::getFirst).toList();
                var result = AssemblyRecipe.assembleAtStation(CraftingInput.of(inputs.size(), 1, inputs), type);
                if(!result.isEmpty()) {
                    var id = Identifier.fromNamespaceAndPath(MasterForge.MOD_ID, (forge ? "forge/" : "station/") + type.id + "/" + head.id.replace(':', '/'));
                    entries.add(new Build(id, List.copyOf(slots), result));
                }
            }
        }
        if (forge) entries.addAll(armorBuilds(true));
        return entries;
    }

    @Override public IRecipeType<Build> getRecipeType() { return type; }
    @Override public Component getTitle() {
        return Component.translatable(type == ARMOR ? "book.masterforge.workshop.armory.title"
            : type == FORGE ? "block.masterforge.tool_forge" : "block.masterforge.tool_station");
    }
    @Override public int getWidth() { return 146; }
    @Override public int getHeight() { return 28; }
    @Override public IDrawable getIcon() { return icon; }
    @Override public Identifier getIdentifier(Build build) { return build.id(); }

    @Override
    public void setRecipe(IRecipeLayoutBuilder builder, Build build, IFocusGroup focuses) {
        // A lookup from an actual armor stack should show its exact three materials.
        if (build.example().getItem() instanceof ModularArmor armor) {
            var outputItem = build.example().getItem();
            var target = focuses.getItemStackFocuses(RecipeIngredientRole.OUTPUT)
                .map(focus -> focus.getTypedValue().getIngredient())
                .filter(stack -> stack.is(outputItem)).findFirst().orElse(ItemStack.EMPTY);
            var composition = target.get(ModDataComponents.COMPOSITION.get());
            if (composition != null) {
                var inputs = armor.definition().parts().stream().map(part ->
                    ModParts.part(ArmorDefinition.material(composition, part.item()), part.item())).toList();
                var result = ModularArmor.assemble(CraftingInput.of(3, 1, inputs));
                if (!result.isEmpty()) build = new Build(build.id(), inputs.stream().map(List::of).toList(), result);
            }
        }
        for(int i = 0; i < build.parts().size(); i++) {
            builder.addInputSlot(5 + i * 18, 5).setStandardSlotBackground().addItemStacks(build.parts().get(i));
        }
        builder.addOutputSlot(109, 5).setOutputSlotBackground().add(build.example());
    }

    @Override
    public void onDisplayedIngredientsUpdate(Build build,
            List<mezz.jei.api.gui.ingredient.IRecipeSlotDrawable> slots, IFocusGroup focuses) {
        var inputs = new ArrayList<ItemStack>();
        for(var slot : slots) {
            if(slot.getRole() == RecipeIngredientRole.INPUT)
                inputs.add(slot.getDisplayedItemStack().orElse(ItemStack.EMPTY));
        }
        if(inputs.size() != build.parts().size()) return;
        var input = CraftingInput.of(inputs.size(), 1, inputs);
        var output = build.example().getItem() instanceof ModularTool tool
            ? AssemblyRecipe.assembleAtStation(input, tool.type) : ModularArmor.assemble(input);
        for(var slot : slots) {
            if(slot.getRole() != RecipeIngredientRole.OUTPUT) continue;
            slot.clearDisplayOverrides();
            if(!output.isEmpty()) slot.createDisplayOverrides().add(output);
        }
    }

    @Override
    public void draw(Build build, IRecipeSlotsView slots, GuiGraphicsExtractor graphics, double mouseX, double mouseY) {
        arrow.draw(graphics, 79, 4);
    }
}
