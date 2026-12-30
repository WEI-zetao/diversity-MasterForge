package community.masterforge.tool;

import community.masterforge.registry.ModAttachments;
import community.masterforge.MasterForge;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.Prediction;
import net.minecraft.world.item.ItemStack;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.common.util.FakePlayer;
import net.neoforged.neoforge.event.entity.living.LivingDropsEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import java.util.ArrayList;
import java.util.List;

@EventBusSubscriber(modid = MasterForge.MOD_ID)
public final class SoulboundTools {
    private SoulboundTools() {}

    @SubscribeEvent public static void keep(LivingDropsEvent event) {
        if(!(event.getEntity() instanceof ServerPlayer player) || player instanceof FakePlayer) return;
        var retained = new ArrayList<>(player.getExistingData(ModAttachments.SOULBOUND_TOOLS).orElse(List.of()));
        var drops = event.getDrops().iterator();
        while(drops.hasNext()) {
            var stack = drops.next().getItem();
            if((stack.getItem() instanceof ModularTool || stack.getItem() instanceof ModularArmor)
                    && TraitLevels.of(stack).strength(ToolModifiers.Upgrade.SOULBOUND) > 0) {
                retained.add(stack.copy());
                drops.remove();
            }
        }
        if(!retained.isEmpty()) player.setData(ModAttachments.SOULBOUND_TOOLS, List.copyOf(retained));
    }

    @SubscribeEvent public static void restore(PlayerEvent.Clone event) {
        if(!event.isWasDeath() || !(event.getEntity() instanceof ServerPlayer player)) return;
        var retained = event.getOriginal().removeData(ModAttachments.SOULBOUND_TOOLS);
        if(retained == null) return;
        for(ItemStack stack : retained) player.getInventory().placeItemBackInInventory(stack, Prediction.SERVER_ONLY);
    }
}
