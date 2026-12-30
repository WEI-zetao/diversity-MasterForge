package community.masterforge.tool;

import community.masterforge.registry.ModDataComponents;
import java.util.ArrayList;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.CropBlock;
import net.minecraft.world.level.block.NetherWartBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.gameevent.GameEvent;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.CommonHooks;

final class CropTools {
    private CropTools() {}

    static InteractionResult reap(UseOnContext context, ToolType type) {
        var level = context.getLevel();
        BlockPos origin = context.getClickedPos();
        if(!isCrop(level.getBlockState(origin))) return InteractionResult.PASS;
        if(!(context.getPlayer() instanceof ServerPlayer player) || !(level instanceof ServerLevel server)) {
            return InteractionResult.SUCCESS;
        }
        int size = player.isShiftKeyDown() ? 1 : type == ToolType.SCYTHE ? 3 : 1;
        var modifiers = player.isShiftKeyDown() ? TraitLevels.EMPTY : TraitLevels.of(context.getItemInHand());
        int width = size + modifiers.additionalWidth(type);
        int height = size + modifiers.additionalHeight(type);
        int vertical = size / 2;
        var look = player.getDirection().getAxis();
        var sideways = look == net.minecraft.core.Direction.Axis.X
            ? net.minecraft.core.Direction.Axis.Z : net.minecraft.core.Direction.Axis.X;
        int u = start(width, context, sideways);
        int v = start(height, context, look);
        var minimum = origin.relative(sideways, u).relative(look, v).below(vertical);
        var maximum = origin.relative(sideways, u + width - 1).relative(look, v + height - 1).above(vertical);
        boolean harvested = false;
        var targets = BlockPos.betweenClosedStream(minimum, maximum)
            .map(BlockPos::immutable).sorted(java.util.Comparator.comparingInt((BlockPos pos) -> pos.getY()).reversed()).toList();
        for(BlockPos pos : targets) {
            var tool = context.getItemInHand();
            if(tool.getOrDefault(ModDataComponents.BROKEN.get(), false)) break;
            if(!server.isLoaded(pos) || !server.mayInteract(player, pos) || !player.isWithinBlockInteractionRange(pos, 1)) continue;
            var state = server.getBlockState(pos);
            if(!isRipe(server, pos, state)) continue;
            harvested |= harvestCrop(server, player, pos, state, context);
        }
        if(!harvested) return InteractionResult.PASS;
        level.playSound(null, origin, SoundEvents.PLAYER_ATTACK_SWEEP, SoundSource.PLAYERS, 0.8F, 1F);
        server.sendParticles(net.minecraft.core.particles.ParticleTypes.SWEEP_ATTACK,
            origin.getX() + 0.5, origin.getY() + 0.5, origin.getZ() + 0.5, 1, 0, 0, 0, 0);
        return InteractionResult.SUCCESS_SERVER;
    }

    private static boolean harvestCrop(ServerLevel server, ServerPlayer player, BlockPos pos, BlockState state, UseOnContext context) {
        if(state.is(Blocks.SUGAR_CANE)) return player.gameMode.destroyBlock(pos) && !server.getBlockState(pos).is(Blocks.SUGAR_CANE);
        var tool = context.getItemInHand();
        var seed = state.getCloneItemStack(server, pos, false);
        var drops = new ArrayList<>(Block.getDrops(state, server, pos, null, player, tool));
        var forPlanting = drops.stream().filter(drop -> drop.is(seed.getItem())).findFirst();
        BlockState young = state.getBlock() instanceof CropBlock crop
            ? crop.getStateForAge(0) : state.setValue(NetherWartBlock.AGE, 0);
        if(forPlanting.isEmpty() || !young.canSurvive(server, pos)) {
            return player.gameMode.destroyBlock(pos) && !server.getBlockState(pos).is(state.getBlock());
        }
        if(CommonHooks.fireBlockBreak(server, player.gameMode.getGameModeForPlayer(), player, pos, state).isCanceled()
            || player.blockActionRestricted(server, pos, player.gameMode.getGameModeForPlayer())) return false;
        if(!server.setBlockAndUpdate(pos, young)) return false;
        forPlanting.get().shrink(1);
        if(!player.hasInfiniteMaterials()) {
            drops.forEach(drop -> Block.popResource(server, pos, drop));
            tool.hurtAndBreak(1, player, context.getHand().asEquipmentSlot());
        }
        server.gameEvent(GameEvent.BLOCK_CHANGE, pos, GameEvent.Context.of(player, young));
        return true;
    }

    private static int start(int size, UseOnContext context, net.minecraft.core.Direction.Axis axis) {
        double center = Vec3.atCenterOf(context.getClickedPos()).get(axis);
        return -(size / 2) + (size % 2 == 0 && context.getClickLocation().get(axis) > center ? 1 : 0);
    }

    private static boolean isCrop(BlockState state) {
        return state.getBlock() instanceof CropBlock || state.is(Blocks.NETHER_WART) || state.is(Blocks.SUGAR_CANE);
    }

    private static boolean isRipe(ServerLevel level, BlockPos pos, BlockState state) {
        if(state.getBlock() instanceof CropBlock crop) return crop.isMaxAge(state);
        if(state.is(Blocks.NETHER_WART)) return state.getValue(NetherWartBlock.AGE) == NetherWartBlock.MAX_AGE;
        return state.is(Blocks.SUGAR_CANE) && level.getBlockState(pos.below()).is(Blocks.SUGAR_CANE);
    }

    static InteractionResult shear(ItemStack stack, Player player, LivingEntity target, InteractionHand hand, boolean wide) {
        if(stack.getOrDefault(ModDataComponents.BROKEN.get(), false)) return InteractionResult.PASS;
        var result = Items.SHEARS.interactLivingEntity(stack, player, target, hand);
        if(!result.consumesAction() || !wide || player.isShiftKeyDown() || !(target.level() instanceof ServerLevel level)) return result;
        for(var other : level.getEntitiesOfClass(LivingEntity.class, target.getBoundingBox().inflate(1.5),
                entity -> entity != player && entity != target && entity.isAlive())) {
            if(stack.getOrDefault(ModDataComponents.BROKEN.get(), false)) break;
            if(!player.isWithinEntityInteractionRange(other, 1)) continue;
            var permission = CommonHooks.onInteractEntity(player, other, hand, Vec3.ZERO);
            if(permission == null) Items.SHEARS.interactLivingEntity(stack, player, other, hand);
        }
        return result;
    }
}
