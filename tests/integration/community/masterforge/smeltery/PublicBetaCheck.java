package community.masterforge.smeltery;

import community.masterforge.registry.ModFluids.Metal;
import community.masterforge.registry.ModBlocks;
import community.masterforge.registry.ModItems;
import community.masterforge.registry.ModParts;
import community.masterforge.parts.PartProduction;
import community.masterforge.station.ToolStationMenu;
import community.masterforge.tool.Material;
import community.masterforge.tool.ToolModifiers;
import community.masterforge.tool.ToolPartItem.Kind;
import community.masterforge.tool.ToolType;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.inventory.ContainerInput;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.material.Fluids;
import net.neoforged.neoforge.common.util.FakePlayerFactory;
import net.neoforged.neoforge.transfer.fluid.FluidResource;
import net.neoforged.neoforge.transfer.transaction.Transaction;

public final class PublicBetaCheck {
    private PublicBetaCheck() {}

    public static void run(ServerLevel level) {
        var center = new BlockPos(8, 160, 8);
        var controller = center.north();
        var drain = center.south();
        var tankPos = center.west();
        var faucetPos = drain.south();
        var brick = ModBlocks.SEARED_BRICKS.get().defaultBlockState();
        level.setBlockAndUpdate(center.below(), brick);
        level.setBlockAndUpdate(center.east(), brick);
        level.setBlockAndUpdate(controller, ModBlocks.SMELTERY_CONTROLLER.get().defaultBlockState()
            .setValue(BlockStateProperties.HORIZONTAL_FACING, Direction.NORTH));
        level.setBlockAndUpdate(tankPos, ModBlocks.SEARED_TANK.get().defaultBlockState()
            .setValue(BlockStateProperties.HORIZONTAL_FACING, Direction.WEST));
        level.setBlockAndUpdate(drain, ModBlocks.SMELTERY_DRAIN.get().defaultBlockState()
            .setValue(BlockStateProperties.HORIZONTAL_FACING, Direction.SOUTH));
        level.setBlockAndUpdate(faucetPos, ModBlocks.FAUCET.get().defaultBlockState()
            .setValue(BlockStateProperties.HORIZONTAL_FACING, Direction.SOUTH));
        level.setBlockAndUpdate(faucetPos.below(), ModBlocks.CASTING_TABLE.get().defaultBlockState());
        var furnace = (SmelteryEntity)level.getBlockEntity(controller);
        var tank = (SearedTankEntity)level.getBlockEntity(tankPos);
        var faucet = (FaucetEntity)level.getBlockEntity(faucetPos);
        var table = (CastingEntity)level.getBlockEntity(faucetPos.below());
        furnace.refreshStructure(level, controller);
        check(furnace.center() != null, "fixture failed to form the furnace");
        try(var tx = Transaction.openRoot()) {
            check(tank.fluids().insert(0, FluidResource.of(Fluids.LAVA), 1000, tx) == 1000, "fuel transfer");
            tx.commit();
        }

        check(table.place(ModParts.cast(Kind.HEAD)), "reusable cast placement");
        var iron = Items.IRON_INGOT.getDefaultInstance();
        var melting = RecipeValues.melting(level, iron);
        int cost = PartProduction.castingVolume(Kind.HEAD);
        int count = Math.ceilDiv(cost, melting.result().amount());
        int total = count * melting.result().amount();
        int timeout = count * (1 + melting.heatingTicks(melting.requiredTemperature(level.registryAccess())));
        furnace.input().setItem(0, iron.copyWithCount(count));
        for(int i = 0; i < timeout && furnace.amountMb(Metal.IRON) < total; i++) furnace.tickStructure(level, controller);
        check(furnace.amountMb(Metal.IRON) == total && furnace.input().getItem(0).isEmpty(), "wrong iron yield");
        check(faucet.toggle(level), "formed drain did not start the faucet");
        for(int i = 0; i <= Math.ceilDiv(cost, FaucetEntity.FLOW_PER_TICK) && !faucet.visibleFluid().isEmpty(); i++) {
            faucet.tick(level);
            table.tick();
        }
        check(furnace.amountMb(Metal.IRON) == total - cost, "wrong head casting cost");
        for(int i = table.cooling(); i > 0; i--) table.tick();
        var head = table.take();
        check(head.is(ModParts.part(Material.IRON, Kind.HEAD).getItem()), "cast head missing");
        check(table.take().is(ModParts.cast(Kind.HEAD).getItem()), "reusable cast was lost");

        var handle = PartProduction.cut(Kind.HANDLE, Items.OAK_PLANKS.getDefaultInstance());
        var binding = PartProduction.cut(Kind.BINDING, Items.OAK_PLANKS.getDefaultInstance());
        var player = FakePlayerFactory.getMinecraft(level);
        var station = new ToolStationMenu(70, player.getInventory());
        check(station.clickMenuButton(player, ToolType.PICKAXE.ordinal() + 1), "pickaxe mode");
        station.getSlot(0).set(handle.part());
        station.getSlot(1).set(head);
        station.getSlot(2).set(binding.part());
        int result = station.inputCount();
        check(station.getSlot(result).getItem().is(ModItems.PICKAXE.get()), "cast part could not enter pickaxe assembly");
        station.clicked(result, 0, ContainerInput.PICKUP, player);
        ItemStack tool = station.getCarried();
        int durability = tool.getMaxDamage();
        check(durability > 0 && station.getSlot(0).getItem().isEmpty()
            && station.getSlot(1).getItem().isEmpty() && station.getSlot(2).getItem().isEmpty(),
            "assembled tool or deduction failed");
        station.setCarried(ItemStack.EMPTY);
        check(station.clickMenuButton(player, 0), "upgrade mode");
        station.getSlot(0).set(tool);
        station.getSlot(1).set(Items.DIAMOND.getDefaultInstance());
        station.clicked(result, 0, ContainerInput.PICKUP, player);
        var upgraded = station.getCarried();
        check(upgraded.getMaxDamage() == durability + 2500
            && ToolModifiers.of(upgraded).points(ToolModifiers.Upgrade.DIAMOND)
                == community.masterforge.tool.ModifierValues.modifierPoints(ToolModifiers.Upgrade.DIAMOND, Items.DIAMOND)
            && station.getSlot(1).getItem().isEmpty(), "upgrade result or deduction failed");
        System.out.println("PUBLIC_BETA_CHAIN_PASSED: iron melting, faucet, reusable cast, assembly and diamond upgrade");
    }

    private static void check(boolean value, String reason) {
        if(!value) throw new AssertionError(reason);
    }
}
