package community.masterforge.smeltery;

import community.masterforge.registry.ModBlocks;
import community.masterforge.MasterForge;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.SlabType;
import net.minecraft.world.level.material.Fluids;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.transfer.fluid.FluidResource;
import net.neoforged.neoforge.transfer.item.ItemResource;
import net.neoforged.neoforge.transfer.transaction.Transaction;

public final class SearedFurnaceCheck {
    private SearedFurnaceCheck() {}

    public static void run(ServerLevel level) {
        var origin = new BlockPos(3, 180, 3);
        var panel = origin.north();
        var tank = origin.north().west();
        var masonry = ModBlocks.SEARED_BRICKS.get().defaultBlockState();
        var slab = BuiltInRegistries.BLOCK.getValue(Identifier.fromNamespaceAndPath(MasterForge.MOD_ID, "seared_brick_slab"));
        for(int x = 0; x < 4; x++) {
            for(int z = 0; z < 3; z++) level.setBlockAndUpdate(origin.offset(x, -1, z), masonry);
        }
        for(int y = 0; y < 2; y++) {
            for(int x = -1; x <= 4; x++) {
                for(int z = -1; z <= 3; z++) {
                    if(x == -1 || x == 4 || z == -1 || z == 3) level.setBlockAndUpdate(origin.offset(x, y, z), masonry);
                }
            }
        }
        level.setBlockAndUpdate(panel, ModBlocks.SEARED_FURNACE.get().defaultBlockState());
        var device = (SearedFurnaceEntity)level.getBlockEntity(panel);
        level.setBlockAndUpdate(tank, ModBlocks.SEARED_TANK.get().defaultBlockState());
        var storage = (SearedTankEntity)level.getBlockEntity(tank);
        device.refreshStructure(level);
        check(device.capacity() == 0 && device.structureCheck().problem() == ClosedFoundryStructure.Problem.ROOF, "missing roof diagnostic");
        for(int x = 0; x < 4; x++) {
            for(int z = 0; z < 3; z++) level.setBlockAndUpdate(origin.offset(x, 2, z), slab.defaultBlockState());
        }
        device.refreshStructure(level);
        check(device.capacity() == 81, "expected 81 slots for a 4x3x2 furnace");
        var facing = BlockStateProperties.HORIZONTAL_FACING;
        level.setBlockAndUpdate(panel, device.getBlockState().setValue(facing, Direction.SOUTH));
        device.refreshStructure(level);
        check(device.structureCheck().problem() == ClosedFoundryStructure.Problem.FACING, "wrong-facing controller diagnostic");
        level.setBlockAndUpdate(panel, device.getBlockState().setValue(facing, Direction.NORTH));
        device.refreshStructure(level);
        BlockPos roof = origin.above(2);
        level.setBlockAndUpdate(roof, slab.defaultBlockState().setValue(BlockStateProperties.SLAB_TYPE, SlabType.TOP));
        device.refreshStructure(level);
        check(device.structureCheck().problem() == ClosedFoundryStructure.Problem.ROOF, "top slab should not close roof");
        level.setBlockAndUpdate(roof, slab.defaultBlockState());
        device.refreshStructure(level);

        var handler = level.getCapability(Capabilities.Item.BLOCK, panel, Direction.NORTH);
        check(handler != null && handler.size() == 81, "automation inventory capacity");
        var iron = ItemResource.of(Items.RAW_IRON);
        try(var tx = Transaction.openRoot()) {
            check(handler.insert(0, iron, 3, tx) == 3, "input was not accepted");
            check(handler.extract(0, iron, 1, tx) == 0, "automation extracted uncooked input");
            tx.commit();
        }
        device.inventory().setItem(80, new ItemStack(Items.SAND, 2));
        device.heatBatch(level);
        check(device.progress(0) == 0 && device.progress(80) == 0, "unfueled furnace heated");
        try(var tx = Transaction.openRoot()) {
            check(storage.fluids().insert(0, FluidResource.of(Fluids.LAVA), 1000, tx) == 1000, "lava fill");
            tx.commit();
        }
        for(int pulse = 0; pulse < 40; pulse++) device.heatBatch(level);
        var fuel = RecipeValues.lava(level);
        int remaining = Math.ceilDiv(fuel.duration(), 4) - 40;
        check(storage.amount() == 1000 - fuel.amount() && device.burnRemaining() == remaining, "one shared pulse should heat both batches");
        check(device.progress(0) > 0 && device.progress(80) == 500, "parallel heat progress: iron=" + device.progress(0) + ", sand=" + device.progress(80)
            + ", iron stack=" + device.inventory().getItem(0) + ", sand stack=" + device.inventory().getItem(80));
        var saved = device.saveWithFullMetadata(level.registryAccess());
        var oldSave = saved.copy();
        oldSave.remove("heat_scale");
        var oldSlots = oldSave.getListOrEmpty("items");
        for(int i = 0; i < oldSlots.size(); i++) {
            var oldSlot = oldSlots.getCompoundOrEmpty(i);
            oldSlot.putInt("heat", oldSlot.getIntOr("heat", 0) / 8);
        }
        var oldRestored = (SearedFurnaceEntity)BlockEntity.loadStatic(panel, device.getBlockState(), oldSave, level.registryAccess());
        oldRestored.setLevel(level);
        check(oldRestored.progress(80) == 500, "old save did not retain the fraction of completed heating");

        var restored = (SearedFurnaceEntity)BlockEntity.loadStatic(panel, device.getBlockState(), saved, level.registryAccess());
        restored.setLevel(level);
        restored.refreshStructure(level);
        check(restored.progress(80) == 500 && restored.burnRemaining() == remaining, "heating state did not persist");
        for(int pulse = 0; pulse < 80; pulse++) {
            device.heatBatch(level);
            restored.heatBatch(level);
        }
        check(device.ready(0) && device.inventory().getItem(0).is(Items.IRON_INGOT)
            && device.inventory().getItem(0).getCount() == 3, "iron batch result");
        check(restored.ready(80) && restored.inventory().getItem(80).is(Items.GLASS)
            && restored.inventory().getItem(80).getCount() == 2, "far slot result after reload");

        level.setBlockAndUpdate(origin.offset(4, 0, 1), Blocks.AIR.defaultBlockState());
        device.refreshStructure(level);
        check(device.capacity() == 0 && device.extent() == 81, "damaged structure lost hidden inventory");
        try(var tx = Transaction.openRoot()) {
            check(handler.extract(0, ItemResource.of(Items.IRON_INGOT), 3, tx) == 3, "completed batch cannot be removed");
            tx.commit();
        }
        check(device.inventory().getItem(0).isEmpty() && device.inventory().getItem(80).is(Items.GLASS), "extraction touched another slot");
        checkMaximum(level);
        System.out.println("SEARED_FURNACE_CHECK_PASSED: closed cuboid, shared fuel, parallel cooking, final page at maximum size, reload and automation");
    }

    private static void checkMaximum(ServerLevel level) {
        var origin = new BlockPos(3, 230, 5);
        var controller = origin.north();
        var fuel = origin.north().west();
        var brick = ModBlocks.SEARED_BRICKS.get().defaultBlockState();
        for(int y = -1; y <= 64; y++) {
            for(int x = -1; x <= 9; x++) {
                for(int z = -1; z <= 9; z++) {
                    if(y == -1 || y == 64 || x == -1 || x == 9 || z == -1 || z == 9) {
                        level.setBlockAndUpdate(origin.offset(x, y, z), brick);
                    }
                }
            }
        }
        level.setBlockAndUpdate(controller, ModBlocks.SEARED_FURNACE.get().defaultBlockState());
        level.setBlockAndUpdate(fuel, ModBlocks.SEARED_TANK.get().defaultBlockState());
        var furnace = (SearedFurnaceEntity)level.getBlockEntity(controller);
        furnace.refreshStructure(level);
        int capacity = 9 + 3 * 9 * 9 * 64;
        check(furnace.capacity() == capacity, "maximum furnace capacity");
        furnace.inventory().setItem(capacity - 1, new ItemStack(Items.SAND, 11));
        var player = net.neoforged.neoforge.common.util.FakePlayerFactory.getMinecraft(level);
        player.setPos(controller.getX() + .5, controller.getY(), controller.getZ() - .5);
        var menu = new SearedFurnaceMenu(17, player.getInventory(),
            net.minecraft.world.inventory.ContainerLevelAccess.create(level, controller), furnace);
        check(menu.maxPage() > 0 && menu.clickMenuButton(player, menu.maxPage()), "maximum furnace page");
        check(menu.getSlot(SearedFurnaceMenu.VISIBLE - 1).getItem().getCount() == 11, "maximum furnace final cell");
        check(!menu.clickMenuButton(player, menu.maxPage() + 1), "out-of-range page");
    }

    private static void check(boolean condition, String detail) {
        if(!condition) throw new AssertionError(detail);
    }
}
