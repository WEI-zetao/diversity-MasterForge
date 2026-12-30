package community.masterforge.tool;

import community.masterforge.registry.ModDataComponents;
import community.masterforge.MasterForge;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;

@EventBusSubscriber(modid = MasterForge.MOD_ID)
final class OceanUpgrade {
    @SubscribeEvent
    static void breathe(PlayerTickEvent.Post event) {
        var player = event.getEntity();
        if (player.level().isClientSide() || !player.isUnderWater() || player.getAirSupply() >= player.getMaxAirSupply()) return;
        for (var slot : net.minecraft.world.entity.EquipmentSlot.values()) {
            if (!slot.isArmor() && slot != net.minecraft.world.entity.EquipmentSlot.MAINHAND) continue;
            var stack = player.getItemBySlot(slot);
            if (!stack.isEmpty() && !stack.getOrDefault(ModDataComponents.BROKEN.get(), false)
                    && TraitLevels.of(stack).strength(ToolModifiers.Upgrade.OCEAN) > 0) {
                player.setAirSupply(player.getMaxAirSupply());
                return;
            }
        }
    }
}
