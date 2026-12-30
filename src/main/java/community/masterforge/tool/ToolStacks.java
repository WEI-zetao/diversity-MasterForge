package community.masterforge.tool;

import community.masterforge.MasterForge;
import community.masterforge.registry.ModDataComponents;
import community.masterforge.registry.ModItems;
import java.util.ArrayList;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.Tool;

public final class ToolStacks {
    private ToolStacks() {}

    static boolean needsStatUpdate(ItemStack stack) {
        return stack.getOrDefault(ModDataComponents.MATERIAL_STATS_VERSION.get(), 0) != ModifierRecipe.statsVersion();
    }

    static void restoreWear(ItemStack stack, int damage, int previousMax) {
        int max = stack.getMaxDamage();
        long scaled = Math.round((double)damage * max / Math.max(1, previousMax));
        stack.setDamageValue(Math.clamp(scaled, 0, max - 1));
    }

    public static ModularTool toolItem(ToolType type) {
        return switch(type) {
            case PICKAXE -> ModItems.PICKAXE.get();
            case AXE -> ModItems.AXE.get();
            case SHOVEL -> ModItems.SHOVEL.get();
            case SWORD -> ModItems.SWORD.get();
            case HAMMER -> ModItems.HAMMER.get();
            case EXCAVATOR -> ModItems.EXCAVATOR.get();
            case LUMBERAXE -> ModItems.LUMBERAXE.get();
            case CLEAVER -> ModItems.CLEAVER.get();
            case KAMA -> ModItems.KAMA.get();
            case SCYTHE -> ModItems.SCYTHE.get();
            case MATTOCK -> ModItems.MATTOCK.get();
            case KATANA -> ModItems.KATANA.get();
            case RAPIER -> ModItems.RAPIER.get();
            case BATTLE_SIGN -> ModItems.BATTLE_SIGN.get();
            case FRY_PAN -> ModItems.FRY_PAN.get();
            case SHORTBOW -> ModItems.SHORTBOW.get();
            case CROSSBOW -> ModItems.CROSSBOW.get();
            case ARROW -> ModItems.MODULAR_ARROW.get();
            case SHURIKEN -> ModItems.SHURIKEN.get();
        };
    }

    public static ItemStack createTool(ToolComposition composition, ToolType type) {
        ItemStack stack = toolItem(type).getDefaultInstance();
        applyComposition(stack, composition);
        int startingShield = TraitLevels.of(stack).startingOverslime();
        if (startingShield > 0) stack.set(ModDataComponents.OVERSLIME.get(), startingShield);
        stack.set(DataComponents.DAMAGE, 0);
        return stack;
    }

    /** Changing parts preserves fractional wear. Adding upgrades uses its own durability rules. */
    static void preserveWear(ItemStack before, ItemStack after) {
        double wear = (double) before.getDamageValue() / Math.max(1, before.getMaxDamage());
        int maximum = after.getMaxDamage();
        after.setDamageValue((int) Math.clamp(Math.round(wear * maximum), 0L, maximum - 1L));
    }

    public static void applyComposition(ItemStack stack, ToolComposition composition) {
        ModularTool tool = (ModularTool) stack.getItem();
        stack.set(ModDataComponents.COMPOSITION.get(), composition);
        stack.set(ModDataComponents.MATERIAL_STATS_VERSION.get(), ModifierRecipe.statsVersion());
        community.masterforge.power.PowerCell.syncCapacity(stack);
        int shield = stack.getOrDefault(ModDataComponents.OVERSLIME.get(), 0);
        if (shield > TraitLevels.of(stack).overslimeCapacity()) stack.set(ModDataComponents.OVERSLIME.get(), TraitLevels.of(stack).overslimeCapacity());
        stack.set(DataComponents.ITEM_MODEL, Identifier.fromNamespaceAndPath(MasterForge.MOD_ID, tool.type.id));
        var modifiers = TraitLevels.of(stack);
        modifiers.applyNetheriteItemResistance(stack);
        stack.set(DataComponents.MAX_DAMAGE, tool.durability(stack, composition));
        stack.remove(DataComponents.REPAIRABLE);
        tool.updateAttack(stack, composition, stack.getOrDefault(ModDataComponents.BROKEN.get(), false));
        if(!tool.type.mineable().isEmpty()) {
            var rules = new ArrayList<Tool.Rule>();
            if(tool.type != ToolType.MATTOCK) {
                rules.add(Tool.Rule.deniesDrops(BuiltInRegistries.BLOCK.getOrThrow(
                    ToolModifiers.harvestLevel(stack, composition).incorrectBlocksForDrops())));
            }
            float speed = modifiers.miningSpeed(tool.type.miningSpeed(composition))
                + AlienGrowth.speed(stack, composition);
            for (var tag : tool.type.mineable()) {
                BuiltInRegistries.BLOCK.get(tag).ifPresent(blocks -> rules.add(Tool.Rule.minesAndDrops(blocks, speed)));
            }
            stack.set(DataComponents.TOOL, new Tool(rules, 1F, 1, true));
        } else stack.remove(DataComponents.TOOL);
    }
}
