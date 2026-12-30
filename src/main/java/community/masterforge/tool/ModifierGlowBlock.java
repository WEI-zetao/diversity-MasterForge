package community.masterforge.tool;

import community.masterforge.registry.ModBlocks;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.ScheduledTickAccess;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.neoforged.neoforge.common.util.BlockSnapshot;
import net.neoforged.neoforge.event.EventHooks;

public final class ModifierGlowBlock extends Block {
    private static final Direction[] SUPPORTS = Direction.values();

    public ModifierGlowBlock(Properties properties) {
        super(properties);
        registerDefaultState(stateDefinition.any().setValue(BlockStateProperties.FACING, Direction.DOWN));
    }

    @Override protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(BlockStateProperties.FACING);
    }

    @Override protected net.minecraft.world.phys.shapes.VoxelShape getShape(BlockState state,
            net.minecraft.world.level.BlockGetter level, BlockPos pos, net.minecraft.world.phys.shapes.CollisionContext context) {
        return switch(state.getValue(BlockStateProperties.FACING)) {
            case DOWN -> box(5, 0, 5, 11, 1, 11);
            case UP -> box(5, 15, 5, 11, 16, 11);
            case NORTH -> box(5, 5, 0, 11, 11, 1);
            case SOUTH -> box(5, 5, 15, 11, 11, 16);
            case WEST -> box(0, 5, 5, 1, 11, 11);
            case EAST -> box(15, 5, 5, 16, 11, 11);
        };
    }

    @Override protected boolean canSurvive(BlockState state, LevelReader level, BlockPos pos) {
        var facing = state.getValue(BlockStateProperties.FACING);
        var support = pos.relative(facing);
        return level.getBlockState(support).isFaceSturdy(level, support, facing.getOpposite());
    }

    @Override protected BlockState updateShape(BlockState state, LevelReader level, ScheduledTickAccess ticks,
            BlockPos pos, Direction direction, BlockPos neighbourPos, BlockState neighbourState, RandomSource random) {
        return canSurvive(state, level, pos) ? state : Blocks.AIR.defaultBlockState();
    }

    static void illuminate(ItemStack tool, ServerLevel level, LivingEntity owner) {
        if(TraitLevels.of(tool).strength(ToolModifiers.Upgrade.GLOWING) == 0) return;
        var origin = owner.blockPosition();
        if(level.getMaxLocalRawBrightness(origin) >= 8) return;
        if(place(level, origin, Direction.DOWN, owner)) {
            tool.hurtAndBreak(1, owner, EquipmentSlot.MAINHAND);
            return;
        }
        for(var offset : SUPPORTS) {
            if(place(level, origin.relative(offset), Direction.DOWN, owner)) {
                tool.hurtAndBreak(1, owner, EquipmentSlot.MAINHAND);
                return;
            }
        }
    }

    public static boolean place(ServerLevel level, BlockPos pos, Direction preferredSupport, Entity owner) {
        if(!level.isLoaded(pos) || !level.getWorldBorder().isWithinBounds(pos)) return false;
        if(owner != null && !level.mayInteract(owner, pos)) return false;
        var replaced = level.getBlockState(pos);
        if(!replaced.canBeReplaced() || !replaced.getFluidState().isEmpty() || replaced.hasBlockEntity()) return false;
        var glow = ModBlocks.MODIFIER_GLOW.get().defaultBlockState();
        var state = glow.setValue(BlockStateProperties.FACING, preferredSupport);
        if(state.canSurvive(level, pos)) return placeOnSupport(level, pos, state, replaced, owner);
        for(var support : SUPPORTS) {
            state = glow.setValue(BlockStateProperties.FACING, support);
            if(state.canSurvive(level, pos)) return placeOnSupport(level, pos, state, replaced, owner);
        }
        return false;
    }

    private static boolean placeOnSupport(ServerLevel level, BlockPos pos, BlockState glow, BlockState replaced, Entity owner) {
        var snapshot = BlockSnapshot.create(level.dimension(), level, pos);
        if(!level.setBlock(pos, glow, Block.UPDATE_SKIP_ALL_SIDEEFFECTS)) return false;
        if(EventHooks.onBlockPlace(owner, snapshot, glow.getValue(BlockStateProperties.FACING).getOpposite())) {
            snapshot.restore(Block.UPDATE_SKIP_ALL_SIDEEFFECTS);
            return false;
        }
        level.markAndNotifyBlock(pos, level.getChunkAt(pos), replaced, glow, Block.UPDATE_ALL, Block.UPDATE_LIMIT);
        return true;
    }
}
