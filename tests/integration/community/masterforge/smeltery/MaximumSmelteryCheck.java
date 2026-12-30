package community.masterforge.smeltery;

import community.masterforge.registry.ModFluids.Metal;
import community.masterforge.registry.ModBlocks;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.ContainerLevelAccess;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.material.Fluids;
import net.neoforged.neoforge.transfer.fluid.FluidResource;
import net.neoforged.neoforge.transfer.item.ItemResource;
import net.neoforged.neoforge.transfer.transaction.Transaction;

public final class MaximumSmelteryCheck {
    private MaximumSmelteryCheck() {}

    public static void run(ServerLevel level, Player viewer) {
        var origin = new BlockPos(403, -32, 409);
        int side = FurnaceStructure.MAX_WIDTH;
        for (int x = (origin.getX() - 1) >> 4; x <= (origin.getX() + side) >> 4; x++) {
            for (int z = (origin.getZ() - 1) >> 4; z <= (origin.getZ() + side) >> 4; z++) {
                level.getChunk(x, z);
            }
        }
        // The production GameTest dimension can contain terrain above its minimum Y.
        var top = origin.offset(side - 1, FurnaceStructure.MAX_HEIGHT - 1, side - 1);
        for(var cell : BlockPos.betweenClosed(origin, top)) {
            if(!level.isEmptyBlock(cell)) level.setBlock(cell, net.minecraft.world.level.block.Blocks.AIR.defaultBlockState(), Block.UPDATE_CLIENTS);
        }
        var controller = origin.west();
        var tankPos = controller.south();
        var brick = ModBlocks.SEARED_BRICKS.get().defaultBlockState();
        for(int x = 0; x < side; x++) {
            for(int z = 0; z < side; z++) level.setBlock(origin.offset(x, -1, z), brick, Block.UPDATE_CLIENTS);
        }
        for(int y = 0; y < FurnaceStructure.MAX_HEIGHT; y++) {
            for(int offset = 0; offset < side; offset++) {
                level.setBlock(origin.offset(-1, y, offset), brick, Block.UPDATE_CLIENTS);
                level.setBlock(origin.offset(side, y, offset), brick, Block.UPDATE_CLIENTS);
                level.setBlock(origin.offset(offset, y, -1), brick, Block.UPDATE_CLIENTS);
                level.setBlock(origin.offset(offset, y, side), brick, Block.UPDATE_CLIENTS);
            }
        }
        level.setBlockAndUpdate(controller, ModBlocks.SMELTERY_CONTROLLER.get().defaultBlockState()
            .setValue(BlockStateProperties.HORIZONTAL_FACING, Direction.WEST));
        level.setBlockAndUpdate(tankPos, ModBlocks.SEARED_TANK.get().defaultBlockState());
        var device = (SmelteryEntity)level.getBlockEntity(controller);
        device.refreshStructure(level, controller);
        check(device.center() != null && device.width() == side && device.depth() == side
            && device.height() == FurnaceStructure.MAX_HEIGHT && device.inputCount() == SmelteryMenu.MAX_INPUT,
            "maximum chamber did not form: " + FurnaceStructure.inspect(level, controller));
        long[] samples = new long[9];
        for(int i = 0; i < samples.length; i++) {
            long start = System.nanoTime();
            var structure = FurnaceStructure.find(level, controller);
            samples[i] = System.nanoTime() - start;
            check(structure != null && structure.height() == FurnaceStructure.MAX_HEIGHT, "unstable chamber scan");
        }
        java.util.Arrays.sort(samples);
        System.out.printf(java.util.Locale.ROOT, "60x60x256 inspection median %.2f ms, max %.2f ms%n",
            samples[4] / 1e6, samples[8] / 1e6);
        var obstacle = origin.offset(side / 2, 127, side / 2);
        level.setBlock(obstacle, brick, Block.UPDATE_CLIENTS);
        check(FurnaceStructure.find(level, controller).height() == 127, "missed interior obstruction");
        level.setBlock(obstacle, net.minecraft.world.level.block.Blocks.AIR.defaultBlockState(), Block.UPDATE_CLIENTS);
        check(FurnaceStructure.find(level, controller).height() == FurnaceStructure.MAX_HEIGHT, "stale interior state");
        var tank = (SearedTankEntity)level.getBlockEntity(tankPos);
        var rawGold = ItemResource.of(Items.RAW_GOLD);
        int fuelCost = RecipeValues.lava(level).amount();
        int goldYield = RecipeValues.melting(level, Items.RAW_GOLD.getDefaultInstance()).result().amount();
        int last = SmelteryMenu.MAX_INPUT - 1;
        try(var tx = Transaction.openRoot()) {
            check(device.items().insert(last, rawGold, 2, tx) == 1, "would not simulate insertion into final slot");
        }
        check(device.occupiedInputExtent() == 0, "aborted insertion left the final slot occupied");
        try(var tx = Transaction.openRoot()) {
            check(device.items().insert(last, rawGold, 2, tx) == 1, "would not insert into final slot");
            check(tank.fluids().insert(0, FluidResource.of(Fluids.LAVA), fuelCost, tx) == fuelCost, "fuel setup failed");
            tx.commit();
        }
        viewer.setPos(controller.getX() - .5, controller.getY(), controller.getZ() + .5);
        var menu = new SmelteryMenu(99, viewer.getInventory(), ContainerLevelAccess.create(level, controller), device);
        int finalPage = menu.maxPage();
        check(menu.clickMenuButton(viewer, SmelteryMenu.PAGE_BUTTON_START + finalPage)
            && menu.getSlot(last - menu.firstVisibleSlot()).getItem().is(Items.RAW_GOLD), "last page did not display the final slot");
        // Legacy saves can contain multiple items queued in one slot.
        device.input().setItem(last, Items.RAW_GOLD.getDefaultInstance().copyWithCount(2));
        device.tickStructure(level, controller);
        device.tick();
        var restored = (SmelteryEntity)BlockEntity.loadStatic(controller, device.getBlockState(),
            device.saveWithFullMetadata(level.registryAccess()), level.registryAccess());
        restored.setLevel(level);
        int remaining = device.progress(last);
        check(remaining > 0 && restored.progress(last) == remaining, "last slot heating progress changed on reload");
        for(int i = 0; i < remaining; i++) restored.tick();
        check(restored.amountMb(Metal.GOLD) == goldYield && restored.input().getItem(last).getCount() == 1
            && restored.occupiedInputExtent() == SmelteryMenu.MAX_INPUT, "last slot progress or material lost on reload");
        var lastSlot = menu.getSlot(last - menu.firstVisibleSlot());
        check(lastSlot.getMaxStackSize() == 1 && device.progress(last) > 0, "slot limit or active charge is wrong");
        check(lastSlot.safeTake(1, 64, viewer).is(Items.RAW_GOLD) && device.progress(last) == 0
            && device.input().getItem(last).getCount() == 1, "taking the charge lost or duplicated the queued item");
        check(lastSlot.safeTake(1, 64, viewer).is(Items.RAW_GOLD) && lastSlot.getItem().isEmpty(),
            "queued item could not be taken");
        System.out.println("MAXIMUM_SMELTERY_CHECK_PASSED: 60x60x256, item rollback, last page and saved heating");
    }

    private static void check(boolean expected, String failure) {
        if(!expected) throw new AssertionError(failure);
    }
}
