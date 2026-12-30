package community.masterforge.smeltery;

import community.masterforge.registry.ModFluids.Metal;
import community.masterforge.registry.ModBlocks;
import community.masterforge.registry.ModDataComponents;
import community.masterforge.registry.ModFluids;
import community.masterforge.registry.ModItems;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.material.Fluids;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.transfer.fluid.FluidResource;
import net.neoforged.neoforge.transfer.transaction.Transaction;

public final class TinkerTankCheck {
    private TinkerTankCheck() {}

    public static void run(ServerLevel level) {
        BlockPos origin = new BlockPos(5, 201, 5);
        BlockPos controller = origin.north();
        BlockPos drain = origin.west();
        var brick = ModBlocks.SEARED_BRICKS.get().defaultBlockState();
        for(var pos : BlockPos.betweenClosed(origin.offset(-1, -1, -1), origin.offset(1, 1, 1))) {
            if(!pos.equals(origin)) level.setBlockAndUpdate(pos, brick);
        }
        level.setBlockAndUpdate(controller, ModBlocks.TINKER_TANK.get().defaultBlockState());
        level.setBlockAndUpdate(drain, ModBlocks.SMELTERY_DRAIN.get().defaultBlockState());
        var tank = (TinkerTankEntity)level.getBlockEntity(controller);
        tank.refresh(level);
        check(tank.capacity() == 108000, "outer dimensions determine capacity");
        var water = FluidResource.of(Fluids.WATER);
        var lava = FluidResource.of(Fluids.LAVA);
        var handler = level.getCapability(Capabilities.Fluid.BLOCK, drain, Direction.WEST);
        check(handler == tank.fluids(), "drain capability did not link");
        try(var tx = Transaction.openRoot()) {
            check(handler.insert(0, water, 60000, tx) == 60000, "water amount");
            check(handler.insert(1, lava, 60000, tx) == 48000, "shared capacity");
            check(handler.insert(2, water, 1, tx) == 0, "duplicate liquid");
            tx.commit();
        }
        try(var tx = Transaction.openRoot()) {
            check(handler.extract(0, water, 1000, tx) == 1000, "could not extract");
        }
        check(tank.total() == 108000, "rollback lost fluid");
        check(ModBlocks.TINKER_TANK.get().getAnalogOutputSignal(tank.getBlockState(), level, controller, Direction.NORTH) == 15,
            "full tank comparator signal");
        check(tank.prioritize(1) && handler.getResource(0).equals(lava)
            && handler.getAmountAsInt(0) == 48000 && tank.total() == 108000, "reordering changed tank volume");
        var restored = (TinkerTankEntity)BlockEntity.loadStatic(controller, tank.getBlockState(),
            tank.saveWithFullMetadata(level.registryAccess()), level.registryAccess());
        check(restored.total() == 108000, "reloaded fluid");
        var drops = Block.getDrops(tank.getBlockState(), level, controller, tank, null, Items.IRON_PICKAXE.getDefaultInstance());
        check(drops.size() == 1 && drops.getFirst().has(ModDataComponents.STORED_TANK_FLUIDS.get()), "controller drop lost fluids");
        var outlet = drain.west();
        var faucet = ModBlocks.FAUCET.get().defaultBlockState()
            .setValue(net.minecraft.world.level.block.state.properties.BlockStateProperties.HORIZONTAL_FACING, Direction.WEST);
        level.setBlockAndUpdate(outlet, faucet);
        level.setBlockAndUpdate(outlet.below(), ModBlocks.CASTING_TABLE.get().defaultBlockState());
        var table = (CastingEntity)level.getBlockEntity(outlet.below());
        var pasta = ModItems.HARD_SPAGHETTI.get().getDefaultInstance();
        var recipe = RecipeValues.castingRecipe(level, pasta, FluidResource.of(Fluids.WATER), false);
        int waterCost = recipe.fluid().amount();
        int waterBefore = handler.getAmountAsInt(1);
        check(table.place(pasta)
            && FoundryPortBlock.pour(level, outlet, faucet), "tank faucet did not deliver the casting charge");
        check(table.visibleRecipeFluid().getAmount() == waterCost && handler.getAmountAsInt(1) == waterBefore - waterCost
            && handler.getAmountAsInt(0) == 48000, "faucet did not fill the recipe volume or consumed the wrong fluid");
        check(!FoundryPortBlock.pour(level, outlet, faucet), "full casting table accepted another pour");
        table.tick();
        check(table.cooling() == recipe.ticks(), "faucet did not start the timed cast");
        checkTransferFromSmeltery(level, tank, origin);
        level.setBlockAndUpdate(origin.east(), Blocks.AIR.defaultBlockState());
        tank.refresh(level);
        check(level.getCapability(Capabilities.Fluid.BLOCK, drain, Direction.WEST) == null, "open tank still linked");
        check(tank.total() == 108000 - waterCost - 1000 + 137, "dismantling lost volume");
        System.out.println("TINKER_TANK_CHECK_PASSED: two liquids, shared capacity, drain, rollback, save and controller drop");
    }

    private static void checkTransferFromSmeltery(ServerLevel level, TinkerTankEntity tank, BlockPos target) {
        BlockPos origin = target.west(5);
        var controller = origin.north();
        var drain = origin.east();
        var outlet = drain.east();
        var brick = ModBlocks.SEARED_BRICKS.get().defaultBlockState();
        level.setBlockAndUpdate(origin.below(), brick);
        level.setBlockAndUpdate(origin.west(), ModBlocks.SEARED_TANK.get().defaultBlockState());
        level.setBlockAndUpdate(origin.south(), brick);
        level.setBlockAndUpdate(controller, ModBlocks.SMELTERY_CONTROLLER.get().defaultBlockState());
        level.setBlockAndUpdate(drain, ModBlocks.SMELTERY_DRAIN.get().defaultBlockState());
        var source = (SmelteryEntity)level.getBlockEntity(controller);
        source.refreshStructure(level, controller);
        var east = net.minecraft.world.level.block.state.properties.BlockStateProperties.HORIZONTAL_FACING;
        var faucet = ModBlocks.FAUCET.get().defaultBlockState().setValue(east, Direction.EAST);
        level.setBlockAndUpdate(outlet, faucet);
        var trough = ModBlocks.FLUID_CHANNEL.get().defaultBlockState().setValue(east, Direction.EAST);
        level.setBlockAndUpdate(outlet.below(), trough);
        level.setBlockAndUpdate(outlet.below().east(), trough);
        level.setBlockAndUpdate(target.west().below(), ModBlocks.SMELTERY_DRAIN.get().defaultBlockState());
        tank.refresh(level);

        var manyullyn = ModFluids.resource(Metal.MANYULLYN);
        int index = Metal.MANYULLYN.ordinal();
        try(var tx = Transaction.openRoot()) {
            check(tank.fluids().extract(0, FluidResource.of(Fluids.LAVA), 1000, tx) == 1000, "could not make tank space");
            check(source.liquids().insert(index, manyullyn, 137, tx) == 137, "could not fill smeltery");
            tx.commit();
        }
        check(FoundryPortBlock.pour(level, outlet, faucet), "faucet did not move molten metal to channel");
        check(source.amountMb(Metal.MANYULLYN) == 0, "faucet duplicated molten metal");
        ((FluidChannelEntity)level.getBlockEntity(outlet.below())).transfer(level);
        ((FluidChannelEntity)level.getBlockEntity(outlet.below().east())).transfer(level);

        check(tank.fluids().getResource(2).equals(manyullyn) && tank.fluids().getAmountAsInt(2) == 137,
            "could not route molten metal from smeltery through channel and tank drain");
        System.out.println("FOUNDRY_ROUTE_CHECK_PASSED: smeltery, faucet, two channels and tank drain preserved 137 mB");
    }

    private static void check(boolean ok, String reason) {
        if(!ok) throw new AssertionError(reason);
    }
}
