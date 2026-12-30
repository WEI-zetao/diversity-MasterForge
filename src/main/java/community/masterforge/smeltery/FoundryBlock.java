package community.masterforge.smeltery;

import community.masterforge.registry.ModBlockEntities;
import community.masterforge.registry.ModBlocks;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Mirror;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.BaseEntityBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityTicker;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;

public final class FoundryBlock extends BaseEntityBlock {
    private static final VoxelShape TABLE_SHAPE = Shapes.or(Block.box(0, 10, 0, 16, 16, 16),
        Block.box(0, 0, 0, 4, 10, 4), Block.box(12, 0, 0, 16, 10, 4),
        Block.box(0, 0, 12, 4, 10, 16), Block.box(12, 0, 12, 16, 10, 16));
    private final boolean casting;

    public FoundryBlock(Properties properties, boolean casting) {
        super(properties);
        this.casting = casting;
        registerDefaultState(stateDefinition.any().setValue(BlockStateProperties.HORIZONTAL_FACING, Direction.NORTH));
    }


    @Override protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(BlockStateProperties.HORIZONTAL_FACING);
    }

    @Override public BlockState getStateForPlacement(BlockPlaceContext context) {
        return defaultBlockState().setValue(BlockStateProperties.HORIZONTAL_FACING, context.getHorizontalDirection().getOpposite());
    }

    @Override protected BlockState rotate(BlockState state, Rotation rotation) {
        return state.setValue(BlockStateProperties.HORIZONTAL_FACING, rotation.rotate(state.getValue(BlockStateProperties.HORIZONTAL_FACING)));
    }

    @Override protected BlockState mirror(BlockState state, Mirror mirror) {
        return rotate(state, mirror.getRotation(state.getValue(BlockStateProperties.HORIZONTAL_FACING)));
    }

    @Override protected VoxelShape getShape(BlockState state, net.minecraft.world.level.BlockGetter level, BlockPos pos,
            net.minecraft.world.phys.shapes.CollisionContext context) {
        return this == ModBlocks.CASTING_TABLE.get() ? TABLE_SHAPE : Shapes.block();
    }

    @Override public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return casting ? new CastingEntity(pos, state) : new SmelteryEntity(pos, state);
    }

    @Override public <T extends BlockEntity> BlockEntityTicker<T> getTicker(Level level, BlockState state, BlockEntityType<T> type) {
        if(level.isClientSide()) return casting
            ? createTickerHelper(type, ModBlockEntities.CASTING_ENTITY.get(), (world, pos, block, table) -> table.tickVisualCooling())
            : null;
        return casting
            ? createTickerHelper(type, ModBlockEntities.CASTING_ENTITY.get(), (world, pos, block, table) -> table.tick())
            : createTickerHelper(type, ModBlockEntities.SMELTERY_ENTITY.get(), (world, pos, block, furnace) -> {
                furnace.tickStructure(world, pos);
            });
    }

    @Override protected boolean hasAnalogOutputSignal(BlockState state) { return casting; }

    @Override protected int getAnalogOutputSignal(BlockState state, Level level, BlockPos pos, Direction direction) {
        return level.getBlockEntity(pos) instanceof CastingEntity table && table.hasCooledResult() ? 15 : 0;
    }

    @Override protected InteractionResult useItemOn(ItemStack stack, BlockState state, Level level, BlockPos pos,
            Player player, InteractionHand hand, BlockHitResult hit) {
        if(stack.isEmpty()) return InteractionResult.TRY_WITH_EMPTY_HAND;
        if(casting) {
            if(!(level.getBlockEntity(pos) instanceof CastingEntity table)) return InteractionResult.PASS;
            boolean fluidItem = net.neoforged.neoforge.transfer.access.ItemAccess.forPlayerInteraction(player, hand).oneByOne()
                .getCapability(net.neoforged.neoforge.capabilities.Capabilities.Fluid.ITEM) != null;
            if(!table.isBasin() && table.canTake() && (table.hasCooledResult() || !fluidItem)) {
                return useWithoutItem(state, level, pos, player, hit);
            }
            if(level instanceof ServerLevel) {
                boolean mold = table.accepts(stack);
                if(mold && table.place(stack)) {
                    if(!player.hasInfiniteMaterials()) stack.shrink(1);
                    return InteractionResult.SUCCESS;
                }
                var fluidInput = table.fluids(hit.getDirection());
                if(fluidInput != null && fluidItem && table.canInteractWithFluidContainer()) {
                    net.neoforged.neoforge.transfer.fluid.FluidUtil.interactWithFluidHandler(player, hand, pos, fluidInput, null);
                    return InteractionResult.SUCCESS;
                }
                if(!mold) return InteractionResult.PASS;
            } else if(!(!table.isBasin() && CastingEntity.acceptsLegacyMold(stack)) && !TableCastingRecipe.clientAccepts(stack, table.isBasin())
                && !(fluidItem && table.canInteractWithFluidContainer())) {
                return InteractionResult.PASS;
            }
        } else {
            return InteractionResult.TRY_WITH_EMPTY_HAND;
        }
        return InteractionResult.SUCCESS;
    }

    @Override protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player,
            BlockHitResult hit) {
        if(level instanceof ServerLevel) {
            if(casting && level.getBlockEntity(pos) instanceof CastingEntity table) {
                if(!table.isBasin() || player.isShiftKeyDown() || table.hasCooledResult()) {
                    ItemStack taken = table.take();
                    if(!taken.isEmpty()) player.getInventory().placeItemBackInInventory(taken, net.minecraft.util.Prediction.SERVER_ONLY);
                }
            } else if(level.getBlockEntity(pos) instanceof SmelteryEntity furnace) {
                if(player.isShiftKeyDown()) {
                    furnace.cycleMetal();
                    hint(player, "selected", Component.translatable("smeltery.masterforge." + furnace.selected().name().toLowerCase(java.util.Locale.ROOT)));
                } else {
                    player.openMenu(new net.minecraft.world.SimpleMenuProvider((id, inventory, user) ->
                        new SmelteryMenu(id, inventory, net.minecraft.world.inventory.ContainerLevelAccess.create(level, pos), furnace),
                        Component.translatable(getDescriptionId())));
                }
            }
        }
        return InteractionResult.SUCCESS;
    }

    static void hint(Player player, String key, Object... args) {
        player.sendOverlayMessage(Component.translatable("smeltery.masterforge." + key, args));
    }
}
