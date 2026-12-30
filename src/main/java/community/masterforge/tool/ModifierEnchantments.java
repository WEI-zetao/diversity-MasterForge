package community.masterforge.tool;

import community.masterforge.registry.ModDataComponents;
import community.masterforge.registry.ModItems;
import community.masterforge.MasterForge;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.item.enchantment.Enchantment;
import net.minecraft.world.item.enchantment.Enchantments;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.enchanting.GetEnchantmentLevelEvent;

@EventBusSubscriber(modid = MasterForge.MOD_ID)
final class ModifierEnchantments {
    private ModifierEnchantments() {}

    @SubscribeEvent public static void apply(GetEnchantmentLevelEvent event) {
        var stack = event.getStack();
        if (stack.getOrDefault(ModDataComponents.BROKEN.get(), false)) return;
        if (stack.is(ModItems.FORGED_BOOTS.get())) {
            int frostWalker = TraitLevels.of(stack).strength(ToolModifiers.Upgrade.FROST_WALKER);
            if (frostWalker > 0) enchant(event, Enchantments.FROST_WALKER, frostWalker);
            return;
        }
        if (!(stack.typeHolder().value() instanceof ModularTool tool)) return;
        var modifiers = TraitLevels.of(stack);
        if(modifiers.strength(ToolModifiers.Upgrade.SILKTOUCH) > 0) {
            enchant(event, Enchantments.SILK_TOUCH, 1);
        }
        int luck = modifiers.rank("luck");
        if(luck > 0) {
            if(!tool.type.mineable().isEmpty()) enchant(event, Enchantments.FORTUNE, luck);
            if(tool.type.isMeleeWeapon()) enchant(event, Enchantments.LOOTING, luck);
        }
    }

    private static void enchant(GetEnchantmentLevelEvent event, ResourceKey<Enchantment> key, int level) {
        if(event.isTargetting(key)) event.getHolder(key).ifPresent(holder -> event.getEnchantments().upgrade(holder, level));
    }
}
