package community.masterforge.tool;

import community.masterforge.registry.ModDataComponents;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.CraftingInput;

/** Station-only replacement: preview never mutates or consumes input stacks. */
public final class PartReplacement {
    private PartReplacement() {}

    public static ItemStack assemble(CraftingInput input) {
        ItemStack tool = ItemStack.EMPTY;
        for(int slot = 0; slot < input.size(); slot++) {
            ItemStack stack = input.getItem(slot);
            if(stack.getItem() instanceof ModularTool) {
                if(!tool.isEmpty() || stack.getCount() != 1) return ItemStack.EMPTY;
                tool = stack;
            }
        }
        ToolComposition original = tool.get(ModDataComponents.COMPOSITION.get());
        if(original == null || tool.getOrDefault(ModDataComponents.BROKEN.get(), false)) return ItemStack.EMPTY;
        var type = ((ModularTool) tool.getItem()).type;
        ToolComposition changed = original;
        var replaced = new boolean[type.parts().size()];
        for(int slot = 0; slot < input.size(); slot++) {
            ItemStack stack = input.getItem(slot);
            if(stack.isEmpty() || stack == tool) continue;
            if(!(stack.getItem() instanceof ToolPartItem part)) return ItemStack.EMPTY;
            int index = type.parts().indexOf(part.kind);
            // The fourth forge input can target the fourth part when its shape is duplicated.
            if(slot < type.parts().size() && type.parts().get(slot) == part.kind
                && type.parts().lastIndexOf(part.kind) != index) index = slot;
            if(index < 0 || replaced[index]) return ItemStack.EMPTY;
            replaced[index] = true;
            var material = ToolPartItem.materialOf(stack, part.material);
            if(!part.kind.supports(material)) return ItemStack.EMPTY;
            ToolComposition next = changed.replace(index, material);
            if(next.equals(changed)) return ItemStack.EMPTY;
            changed = next;
        }
        if(changed.equals(original)) return ItemStack.EMPTY;
        if(type.parts().size() == 2) changed = type.composition(changed.head(), changed.handle(), changed.handle());
        var modifiers = ToolModifiers.of(tool);
        if(!modifiers.fits(tool, changed) || TraitLevels.forParts(tool, changed).rank("autosmelt") > 0
            && ToolModifiers.hasSilkTouch(tool)) return ItemStack.EMPTY;

        ItemStack result = tool.copy();
        ToolStacks.applyComposition(result, changed);
        ToolStacks.preserveWear(tool, result);
        return result;
    }
}
