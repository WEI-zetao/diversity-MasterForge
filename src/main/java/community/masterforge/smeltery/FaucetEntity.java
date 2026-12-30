package community.masterforge.smeltery;

import community.masterforge.registry.ModBlockEntities;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.transfer.fluid.FluidResource;

public final class FaucetEntity extends BlockEntity {
    static final int FLOW_PER_TICK = 12;
    private FluidResource fluid = FluidResource.EMPTY;
    private FluidResource filter = FluidResource.EMPTY;
    private boolean manual;
    
    void setFilter(ServerLevel world, FluidResource resource) {
        filter = resource;
        fluid = FluidResource.EMPTY;
        setChanged();
        world.sendBlockUpdated(worldPosition, getBlockState(), getBlockState(), 2);
    }

    public FluidResource filter() { return filter; }

    private int flowRate(ServerLevel level) {
        int rate = FLOW_PER_TICK;
        for (var direction : net.minecraft.core.Direction.Plane.HORIZONTAL) {
            var support = level.getBlockState(worldPosition.relative(direction));
            if (support.is(net.minecraft.world.level.block.Blocks.GOLD_BLOCK)) rate = Math.max(rate, 48);
            else if (support.is(net.minecraft.core.registries.BuiltInRegistries.BLOCK.getValue(net.minecraft.resources.Identifier.withDefaultNamespace("copper_block")))) rate = Math.max(rate, 24);
        }
        return rate;
    }

    public FaucetEntity(BlockPos pos, BlockState state) {
        super(ModBlockEntities.FAUCET_ENTITY.get(), pos, state);
    }

    public FluidStack visibleFluid() { return fluid.isEmpty() ? FluidStack.EMPTY : fluid.toStack(1); }

    boolean toggle(ServerLevel world) {
        manual = !manual;
        tick(world);
        return !manual || !fluid.isEmpty();
    }

    void tick(ServerLevel world) {
        boolean powered = getBlockState().getValue(net.minecraft.world.level.block.state.properties.BlockStateProperties.POWERED);
        if (!manual && !powered) {
            setFluid(world, FluidResource.EMPTY);
            return;
        }
        var moved = FoundryPortBlock.flow(world, worldPosition, getBlockState(), filter.isEmpty() ? fluid : filter, flowRate(world));
        if (moved.isEmpty() && !powered) manual = false;
        setFluid(world, moved);
    }

    private void setFluid(ServerLevel world, FluidResource next) {
        if(next.equals(fluid)) return;
        fluid = next;
        setChanged();
        world.sendBlockUpdated(worldPosition, getBlockState(), getBlockState(), 2);
    }

    @Override protected void saveAdditional(ValueOutput output) {
        super.saveAdditional(output);
        output.putBoolean("manual", manual);
        if (!filter.isEmpty()) output.store("filter", FluidResource.CODEC, filter);
        if(!fluid.isEmpty()) output.store("flowing", FluidResource.CODEC, fluid);
    }

    @Override protected void loadAdditional(ValueInput input) {
        super.loadAdditional(input);
        fluid = input.read("flowing", FluidResource.CODEC).orElse(FluidResource.EMPTY);
        filter = input.read("filter", FluidResource.CODEC).orElse(FluidResource.EMPTY);
        manual = input.getBooleanOr("manual", !fluid.isEmpty());
    }

    @Override public ClientboundBlockEntityDataPacket getUpdatePacket() {
        return ClientboundBlockEntityDataPacket.create(this);
    }

    @Override public CompoundTag getUpdateTag(HolderLookup.Provider registries) {
        return saveWithoutMetadata(registries);
    }
}
