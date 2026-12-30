package community.masterforge.tool;

import community.masterforge.registry.ModDataComponents;
import community.masterforge.MasterForge;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.world.item.ItemStack;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.level.BlockDropsEvent;

@EventBusSubscriber(modid = MasterForge.MOD_ID)
final class BlastingTools {
    private BlastingTools() {}

    @SubscribeEvent public static void speed(PlayerEvent.BreakSpeed event) {
        var tool = event.getEntity().getMainHandItem();
        int strength = strength(tool);
        if(strength == 0 || event.getPosition().isEmpty()) return;
        var pos = event.getPosition().orElseThrow();
        float hardness = event.getState().getDestroySpeed(event.getEntity().level(), pos);
        if(hardness <= 0F) return;
        float targetSpeed = tool.getDestroySpeed(event.getState()) * hardness / switch(strength) {
            case 1 -> 10F;
            case 2 -> 5F;
            default -> 1.1F;
        };
        float weight = strength / 3F;
        event.setNewSpeed(targetSpeed * weight + event.getNewSpeed() * (1F - weight));
    }

    @SubscribeEvent public static void drops(BlockDropsEvent event) {
        int strength = strength(event.getTool());
        if(strength == 0) return;
        var level = event.getLevel();
        event.getDrops().removeIf(drop -> level.getRandom().nextFloat() < strength / 3F);
        var pos = event.getPos();
        level.sendParticles(ParticleTypes.EXPLOSION, pos.getX() + .5, pos.getY() + .5, pos.getZ() + .5, 1, 0, 0, 0, 0);
    }

    private static int strength(ItemStack stack) {
        return stack.getItem() instanceof ModularTool && !stack.getOrDefault(ModDataComponents.BROKEN.get(), false)
            ? TraitLevels.of(stack).strength(ToolModifiers.Upgrade.BLASTING) : 0;
    }
}
