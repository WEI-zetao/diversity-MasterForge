package community.masterforge.tool;

import community.masterforge.registry.ModDataComponents;
import community.masterforge.MasterForge;
import java.util.Map;
import java.util.WeakHashMap;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;
import net.neoforged.neoforge.event.level.BlockDropsEvent;

@EventBusSubscriber(modid = MasterForge.MOD_ID)
final class PlaneMining {
    private record Target(BlockPos pos, Direction face, Vec3 hit, ItemStack held) {}
    private static final Map<ServerPlayer, Target> TARGETS = new WeakHashMap<>();

    private PlaneMining() {}

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void aim(PlayerInteractEvent.LeftClickBlock event) {
        if(!(event.getEntity() instanceof ServerPlayer player)) return;
        switch(event.getAction()) {
            case START -> {
                ItemStack held = player.getMainHandItem();
                if(held.getItem() instanceof ModularTool tool && hasArea(held, tool.type)
                    && !event.getUseItem().isFalse() && event.getFace() != null) {
                    var pos = event.getPos().immutable();
                    var picked = player.pick(player.blockInteractionRange(), 1F, false);
                    Vec3 hit = picked instanceof BlockHitResult block && block.getBlockPos().equals(pos) ? block.getLocation() : Vec3.atCenterOf(pos);
                    TARGETS.put(player, new Target(pos, event.getFace(), hit, held));
                } else TARGETS.remove(player);
            }
            case ABORT -> TARGETS.remove(player);
            default -> {}
        }
    }

    @SubscribeEvent
    public static void harvest(BlockDropsEvent event) {
        if(!(event.getBreaker() instanceof ServerPlayer player) || !(event.getTool().getItem() instanceof ModularTool tool) || !hasArea(event.getTool(), tool.type)) return;
        Target target = TARGETS.get(player);
        if(target == null || !target.pos().equals(event.getPos())) return;
        // Consuming the target before the extra breaks prevents recursive mining.
        TARGETS.remove(player);
        ItemStack held = player.getMainHandItem();
        if(held != target.held() || held.getOrDefault(ModDataComponents.BROKEN.get(), false)
            || !canMine(event.getState(), tool.type) || player.isShiftKeyDown()) return;
        var level = event.getLevel();
        if(tool.type == ToolType.LUMBERAXE && LumberChopping.start(player, held, target.pos(), event.getState())) return;
        float originalHardness = event.getState().getDestroySpeed(level, target.pos());
        float originalSpeed = held.getDestroySpeed(event.getState());
        var modifiers = TraitLevels.of(held);
        int originalSize = tool.type.miningDepth() > 0 ? 3 : 1;
        int width = originalSize + modifiers.additionalWidth(tool.type);
        int height = originalSize + modifiers.additionalHeight(tool.type);
        Direction.Axis normal = target.face().getAxis();
        Direction.Axis vertical = normal == Direction.Axis.Y ? player.getDirection().getAxis() : Direction.Axis.Y;
        Direction.Axis horizontal = normal != Direction.Axis.X && vertical != Direction.Axis.X ? Direction.Axis.X : Direction.Axis.Z;
        int firstWidth = startOffset(width, target, horizontal);
        int firstHeight = startOffset(height, target, vertical);
        for(int depth = 0; depth < Math.max(1, tool.type.miningDepth()); depth++) {
            BlockPos center = target.pos().relative(target.face().getOpposite(), depth);
            for(int u = firstWidth; u < firstWidth + width; u++) {
                for(int v = firstHeight; v < firstHeight + height; v++) {
                    if(depth == 0 && u == 0 && v == 0) continue;
                    if(!canContinue(player, held)) return;
                    BlockPos pos = center.relative(horizontal, u).relative(vertical, v);
                    if(!level.isLoaded(pos) || !level.mayInteract(player, pos)
                        || !player.isWithinBlockInteractionRange(pos, 1)) continue;
                    var state = level.getBlockState(pos);
                    if(!canMine(state, tool.type) || !state.canHarvestBlock(level, pos, player)) continue;
                    float hardness = state.getDestroySpeed(level, pos);
                    if(hardness < 0 || hardness * originalSpeed > 10 * originalHardness * held.getDestroySpeed(state)) continue;
                    player.gameMode.destroyBlock(pos);
                }
            }
        }
    }

    private static boolean hasArea(ItemStack tool, ToolType type) {
        var modifiers = TraitLevels.of(tool);
        return !type.mineable().isEmpty() && (type.miningDepth() > 0 || modifiers.additionalWidth(type) > 0 || modifiers.additionalHeight(type) > 0);
    }

    private static boolean canMine(net.minecraft.world.level.block.state.BlockState state, ToolType type) {
        return type.mineable().stream().anyMatch(state::is);
    }

    private static int startOffset(int size, Target target, Direction.Axis axis) {
        double center = Vec3.atCenterOf(target.pos()).get(axis);
        return -(size / 2) + (size % 2 == 0 && target.hit().get(axis) > center ? 1 : 0);
    }

    static boolean canContinue(ServerPlayer player, ItemStack held) {
        return player.isAlive() && !player.isRemoved() && player.getMainHandItem() == held
            && !held.getOrDefault(ModDataComponents.BROKEN.get(), false);
    }
}
