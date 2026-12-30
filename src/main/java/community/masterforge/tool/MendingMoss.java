package community.masterforge.tool;

import community.masterforge.registry.ModDataComponents;
import community.masterforge.registry.ModItems;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.block.Blocks;
import java.util.ArrayList;

public final class MendingMoss extends Item {
    private static final int LEVEL_COST = 10;
    private static final int REPAIR_INTERVAL = 150;

    public MendingMoss(Properties properties) {
        super(properties);
    }

    @Override public InteractionResult onItemUseFirst(ItemStack stack, UseOnContext context) {
        if(context.getPlayer() == null || !context.getLevel().getBlockState(context.getClickedPos()).is(Blocks.ENCHANTING_TABLE)) {
            return InteractionResult.PASS;
        }
        var player = context.getPlayer();
        if(context.getLevel() instanceof ServerLevel) {
            if(player.experienceLevel >= LEVEL_COST || player.hasInfiniteMaterials()) {
                if(!player.hasInfiniteMaterials()) player.giveExperienceLevels(-LEVEL_COST);
                player.setItemInHand(context.getHand(), net.minecraft.world.item.ItemUtils.createFilledResult(
                    stack, player, ModItems.MENDING_MOSS.get().getDefaultInstance()));
                player.playSound(SoundEvents.EXPERIENCE_ORB_PICKUP);
            } else {
                player.sendOverlayMessage(Component.translatable("item.masterforge.moss.levels", LEVEL_COST));
            }
        }
        return InteractionResult.SUCCESS;
    }

    static int level(ItemStack stack) {
        return TraitLevels.of(stack).strength(ToolModifiers.Upgrade.MENDING_MOSS);
    }

    static int capacity(int level) {
        return switch(level) { case 1 -> 100; case 2 -> 300; case 3 -> 900; default -> 0; };
    }

    /** Spend only this pickup's XP. A merged orb keeps its value for subsequent pickups. */
    public static int consumeEquipmentXp(Player player, int amount) {
        int remaining = store(player.getMainHandItem(), amount);
        remaining = store(player.getOffhandItem(), remaining);
        if (remaining <= 0) return 0;

        var targets = new ArrayList<ItemStack>(6);
        for (var hand : java.util.List.of(player.getMainHandItem(), player.getOffhandItem())) {
            if (hand.getItem() instanceof ModularTool && PackTrait.repairsWithXp(hand)) targets.add(hand);
        }
        for (var slot : ModularArmor.SLOTS) {
            var armor = player.getItemBySlot(slot);
            if (armor.getItem() instanceof ModularArmor && PackTrait.repairsWithXp(armor)) targets.add(armor);
        }
        while (remaining > 0 && !targets.isEmpty()) {
            var stack = targets.remove(player.getRandom().nextInt(targets.size()));
            int repaired = (int) Math.min(stack.getDamageValue(), 2L * remaining);
            stack.setDamageValue(stack.getDamageValue() - repaired);
            remaining -= Math.ceilDiv(repaired, 2);
        }
        return remaining;
    }

    private static int store(ItemStack tool, int incoming) {
        if(!(tool.getItem() instanceof ModularTool) || incoming <= 0) return incoming;
        int stored = tool.getOrDefault(ModDataComponents.MOSS_XP.get(), 0);
        int accepted = Math.max(0, Math.min(incoming, capacity(level(tool)) - stored));
        if(accepted > 0) tool.set(ModDataComponents.MOSS_XP.get(), stored + accepted);
        return incoming - accepted;
    }

    static void repair(ItemStack stack, ServerLevel world, Player player) {
        int stored = stack.getOrDefault(ModDataComponents.MOSS_XP.get(), 0);
        if(stored <= 0 || !stack.isDamaged()) return;
        int level = level(stack);
        if(level <= 0) return;
        boolean hotbar = player.getOffhandItem() == stack;
        for(int i = 0; !hotbar && Inventory.isHotbarSlot(i); i++) hotbar = player.getInventory().getItem(i) == stack;
        if(!hotbar) return;

        long now = world.getGameTime();
        long last = stack.getOrDefault(ModDataComponents.MOSS_LAST_REPAIR.get(), 0L);
        if(last <= now && now - last < REPAIR_INTERVAL) return;
        stack.set(ModDataComponents.MOSS_XP.get(), stored - 1);
        stack.set(ModDataComponents.MOSS_LAST_REPAIR.get(), now);
        stack.setDamageValue(Math.max(0, stack.getDamageValue() - level - 2));
    }
}
