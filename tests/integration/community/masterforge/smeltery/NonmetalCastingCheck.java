package community.masterforge.smeltery;

import community.masterforge.registry.ModFluids.Metal;
import community.masterforge.registry.ModBlocks;
import community.masterforge.parts.PartProduction;
import community.masterforge.registry.ModFluids;
import community.masterforge.registry.ModItems;
import community.masterforge.registry.ModParts;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.material.Fluids;
import net.neoforged.neoforge.transfer.fluid.FluidResource;
import net.neoforged.neoforge.transfer.transaction.Transaction;

public final class NonmetalCastingCheck {
    public static void run(ServerLevel level) {
        var center = new BlockPos(8, 168, 8);
        var controller = center.north(2);
        var tankPos = center.west(2);
        var bricks = ModBlocks.SEARED_BRICKS.get().defaultBlockState();
        for(int x = -2; x <= 2; x++) {
            for(int z = -2; z <= 2; z++) {
                boolean wall = Math.abs(x) == 2 || Math.abs(z) == 2;
                if(Math.abs(x) == 2 && Math.abs(z) == 2) continue;
                level.setBlockAndUpdate(center.offset(x, wall ? 0 : -1, z), bricks);
            }
        }
        level.setBlockAndUpdate(controller, ModBlocks.SMELTERY_CONTROLLER.get().defaultBlockState());
        level.setBlockAndUpdate(tankPos, ModBlocks.SEARED_TANK.get().defaultBlockState()
            .setValue(BlockStateProperties.HORIZONTAL_FACING, Direction.WEST));
        var furnace = (SmelteryEntity)level.getBlockEntity(controller);
        furnace.refreshStructure(level, controller);
        check(furnace.center() != null, "small smeltery fixture did not form");
        var obsidian = RecipeValues.alloy(level, Metal.OBSIDIAN, Metal.WATER, Metal.LAVA);
        int water = RecipeValues.amount(obsidian, Metal.WATER);
        int lava = RecipeValues.amount(obsidian, Metal.LAVA);
        int output = obsidian.result().amount();
        int accepted;
        try(var tx = Transaction.openRoot()) {
            accepted = furnace.liquids().insert(Metal.WATER.ordinal(), FluidResource.of(Fluids.WATER), water, tx);
            accepted += furnace.liquids().insert(Metal.LAVA.ordinal(), FluidResource.of(Fluids.LAVA), lava, tx);
            tx.commit();
        }
        check(accepted == water + lava, "smeltery rejected canonical vanilla water or lava");
        check(furnace.alloy(), "missing obsidian alloy");
        check(furnace.amountMb(Metal.OBSIDIAN) == output && furnace.totalMb() == output, "obsidian ratio or capacity is wrong");

        var pig = EntityTypes.PIG.create(level, EntitySpawnReason.COMMAND);
        pig.setPos(center.getX() + .5, center.getY() + .02, center.getZ() + .5);
        level.addFreshEntity(pig);
        var charge = new ItemEntity(level, center.getX() + .5, center.getY() + .02, center.getZ() + .5, Items.SAND.getDefaultInstance());
        level.addFreshEntity(charge);
        furnace.tickStructure(level, controller);
        check(pig.getHealth() < pig.getMaxHealth() && furnace.amountMb(Metal.BLOOD) == 20, "hot furnace did not melt a living entity: health=" + pig.getHealth() + ", blood=" + furnace.amountMb(Metal.BLOOD));
        check(!charge.isAlive() && furnace.input().getItem(0).is(Items.SAND), "meltable item dropped into the furnace was not collected");
        pig.discard();

        var basinPos = tankPos.west().below();
        level.setBlockAndUpdate(basinPos, ModBlocks.CASTING_BASIN.get().defaultBlockState());
        var basin = (CastingEntity)level.getBlockEntity(basinPos);
        furnace.select(Metal.OBSIDIAN);
        check(basin.pour(furnace) && furnace.amountMb(Metal.OBSIDIAN) == output - basin.targetVolume(), "obsidian did not enter the empty basin");
        finish(basin);
        check(basin.take().is(Items.OBSIDIAN), "empty basin did not yield obsidian");

        var tank = (SearedTankEntity)level.getBlockEntity(tankPos);
        try(var tx = Transaction.openRoot()) {
            check(tank.fluids().insert(0, FluidResource.of(Fluids.LAVA), 1000, tx) == 1000, "lava fuel could not be stored");
            tx.commit();
        }
        var faucetState = ModBlocks.FAUCET.get().defaultBlockState().setValue(BlockStateProperties.HORIZONTAL_FACING, Direction.WEST);
        level.setBlock(basinPos.above(), faucetState, Block.UPDATE_ALL);
        check(basin.place(Items.OAK_PLANKS.getDefaultInstance()), "plank was rejected from the basin");
        var faucet = (FaucetEntity)level.getBlockEntity(basinPos.above());
        int step = FaucetEntity.FLOW_PER_TICK;
        int woodCost = RecipeValues.casting(level, Items.OAK_PLANKS.getDefaultInstance(), FluidResource.of(Fluids.LAVA), true);
        int partial = Math.max(1, woodCost / (2 * step)) * step;
        check(faucet.toggle(level) && tank.amount() == 1000 - step, "faucet did not start with exactly one flow step");
        for(int sent = step; sent < partial; sent += step) faucet.tick(level);
        check(basin.visibleRecipeFluid().getAmount() == partial && Math.abs(basin.fill(0) - (float)partial / woodCost) < .01F,
            "partial fill or visible height was incorrect");
        var oldBasin = basin.saveWithoutMetadata(level.registryAccess());
        oldBasin.remove("target_volume");
        basin.loadWithComponents(net.minecraft.world.level.storage.TagValueInput.create(
            net.minecraft.util.ProblemReporter.DISCARDING, level.registryAccess(), oldBasin));
        basin.tick();
        check(Math.abs(basin.fill(0) - (float)partial / woodCost) < .01F, "surviving old partial cast did not restore its fluid height");
        var flowing = (FaucetEntity)net.minecraft.world.level.block.entity.BlockEntity.loadStatic(basinPos.above(), faucetState,
            faucet.saveWithFullMetadata(level.registryAccess()), level.registryAccess());
        flowing.setLevel(level);
        check(faucet.toggle(level), "faucet could not stop");
        faucet.tick(level);
        check(tank.amount() == 1000 - partial && !flowing.visibleFluid().isEmpty(), "paused faucet lost remaining liquid or failed to save flow");
        while(!flowing.visibleFluid().isEmpty()) flowing.tick(level);
        check(tank.amount() == 1000 - woodCost && basin.visibleRecipeFluid().getAmount() == woodCost, "wrong resumed faucet volume");
        basin.tick();
        finish(basin);
        check(basin.take().is(ModItems.LAVAWOOD_ITEM.get()) && basin.take().isEmpty(), "lavawood did not consume the plank");

        check(basin.place(Items.DYED_TERRACOTTA.blue().getDefaultInstance()), "dyed terracotta was rejected from the basin");
        int washCost = RecipeValues.casting(level, Items.DYED_TERRACOTTA.blue().getDefaultInstance(), FluidResource.of(Fluids.WATER), true);
        var fluid = basin.fluids(Direction.UP);
        try(var tx = Transaction.openRoot()) {
            check(fluid.insert(0, FluidResource.of(Fluids.WATER), washCost + 1, tx) == washCost, "washing overfilled the basin");
            tx.commit();
        }
        basin.tick();
        finish(basin);
        check(basin.take().is(Items.TERRACOTTA), "washing did not remove dye");
        checkBucketMold(level, basinPos.west());
        checkClayCast(level, basinPos.west(2));
        checkMoltenBuckets(level, basinPos.west(3));
        checkLayers(level, furnace, controller);
        furnace.input().setItem(1, Items.SNOWBALL.getDefaultInstance());
        furnace.tickStructure(level, controller);
        var fuel = RecipeValues.lava(level);
        int sandTicks = furnace.progress(0);
        int snowTicks = furnace.progress(1);
        check(snowTicks > 0 && snowTicks < sandTicks && snowTicks < fuel.duration(),
            "snow should melt before sand within one burn");
        for(int i = 0; i < snowTicks; i++) furnace.tick();
        int remaining = sandTicks - snowTicks;
        check(furnace.amountMb(Metal.WATER) == RecipeValues.melting(level, Items.SNOWBALL.getDefaultInstance()).result().amount() && furnace.progress(0) == remaining
            && furnace.remainingPercent(0) == Math.ceilDiv(100 * remaining, sandTicks),
            "short charge could not finish before a slower one");
        check(tank.amount() == 1000 - woodCost - fuel.amount() && furnace.burnTicks() == fuel.duration() - snowTicks,
            "parallel heating did not use one shared fuel charge");
        var tag = furnace.saveWithFullMetadata(level.registryAccess());
        tag.remove("fuel_credits");
        tag.putInt("burn_ticks", 1);
        var paused = (SmelteryEntity)net.minecraft.world.level.block.entity.BlockEntity.loadStatic(
            controller, furnace.getBlockState(), tag, level.registryAccess());
        paused.setLevel(level);
        paused.tick();
        paused.tick();
        check(paused.progress(0) == remaining - 1 && paused.burnTicks() == 0, "unfueled progress should stop after the last shared tick");
        paused.refreshStructure(level, controller);
        paused.tick();
        check(paused.progress(0) == remaining - 2 && tank.amount() == 1000 - woodCost - 2 * fuel.amount(),
            "refueling after loading did not resume from the exact paused progress");
        System.out.println("NONMETAL_CASTING_CHECK_PASSED: obsidian from native fluids, item collection, melting damage and basin recipes");
    }

    private static void checkClayCast(ServerLevel level, BlockPos pos) {
        var state = ModBlocks.CASTING_TABLE.get().defaultBlockState();
        level.setBlockAndUpdate(pos, state);
        var table = (CastingEntity)level.getBlockEntity(pos);
        var kind = community.masterforge.tool.ToolPartItem.Kind.HEAD;
        var sample = ModParts.part(community.masterforge.tool.Material.STONE, kind);
        check(table.place(sample), "clay cast master could not be placed");
        try(var tx = Transaction.openRoot()) {
            int added = table.fluids(Direction.UP).insert(0, ModFluids.resource(Metal.CLAY), CastItem.CLAY_VOLUME + 1, tx);
            check(added == CastItem.CLAY_VOLUME, "cast creation used the wrong amount of clay");
            tx.commit();
        }
        table.tick();
        finish(table);
        var cast = table.take();
        check(cast.is(ModParts.clayCast(kind).getItem()) && table.take().isEmpty(), "clay casting retained the master");
        check(table.place(cast), "clay cast could not be placed");
        try(var tx = Transaction.openRoot()) {
            int added = table.fluids(Direction.UP).insert(0, ModFluids.resource(Metal.IRON), PartProduction.castingVolume(kind) + 1, tx);
            check(added == PartProduction.castingVolume(kind), "clay cast used the wrong amount of iron");
            tx.commit();
        }
        table.tick();
        finish(table);
        check(table.take().is(ModParts.part(community.masterforge.tool.Material.IRON, kind).getItem())
            && table.take().isEmpty(), "single-use cast did not disappear");
        var shard = community.masterforge.tool.ToolPartItem.Kind.SHARD;
        check(table.place(ModParts.cast(shard)), "shard cast could not be placed");
        try(var tx = Transaction.openRoot()) {
            int accepted = table.fluids(Direction.UP).insert(0, ModFluids.resource(Metal.COBALT), PartProduction.castingVolume(shard) + 1, tx);
            check(accepted == PartProduction.castingVolume(shard), "wrong shard casting cost");
            tx.commit();
        }
        table.tick();
        finish(table);
        check(table.take().is(ModParts.part(community.masterforge.tool.Material.COBALT, shard).getItem())
            && table.take().is(ModParts.cast(shard).getItem()), "cobalt shard or reusable cast lost");

    }

    private static void checkMoltenBuckets(ServerLevel level, BlockPos pos) {
        var state = ModBlocks.CASTING_TABLE.get().defaultBlockState();
        level.setBlockAndUpdate(pos, state);
        var table = (CastingEntity)level.getBlockEntity(pos);
        check(table.place(ModItems.INGOT_CAST.get().getDefaultInstance())
            && table.canInteractWithFluidContainer(), "reusable ingot cast rejected a handheld fluid container");
        check(table.take().is(ModItems.INGOT_CAST.get()), "reusable cast could not be removed");
        var fluid = ModFluids.source(Metal.IRON);
        check(table.place(Items.BUCKET.getDefaultInstance()), "empty bucket rejected from metal casting");
        fillBucket(level, table, FluidResource.of(fluid));
        var packed = table.take();
        check(packed.is(fluid.getBucket()) && table.take().isEmpty(), "iron bucket recipe lost or duplicated the bucket");
        var placement = pos.west(2);
        check(((net.minecraft.world.item.BucketItem)packed.getItem()).emptyContents(null, level, placement, null, packed)
            && level.getFluidState(placement).getType() == fluid, "molten iron bucket did not place a source");
        var source = (net.minecraft.world.level.block.LiquidBlock)level.getBlockState(placement).getBlock();
        check(source.pickupBlock(null, level, placement, level.getBlockState(placement)).is(packed.getItem())
            && level.getFluidState(placement).isEmpty(), "picking up molten iron did not conserve the source");
        check(table.place(Items.BUCKET.getDefaultInstance()), "empty bucket rejected from milk casting");
        fillBucket(level, table, ModFluids.resource(Metal.MILK));
        check(table.take().is(Items.MILK_BUCKET), "native milk casting lost its fluid identity");
        System.out.println("MOLTEN_BUCKETS_CHECK_PASSED: casting, source placement, pickup and NeoForge milk");
    }

    private static void fillBucket(ServerLevel level, CastingEntity table, FluidResource fluid) {
        int volume = RecipeValues.casting(level, Items.BUCKET.getDefaultInstance(), fluid, false);
        try(var tx = Transaction.openRoot()) {
            check(table.fluids(Direction.UP).insert(0, fluid, volume + 1, tx) == volume, "wrong bucket cost: " + fluid);
            tx.commit();
        }
        table.tick();
        finish(table);
    }

    private static void checkBucketMold(ServerLevel level, BlockPos pos) {
        var block = ModBlocks.CASTING_TABLE.get();
        var state = block.defaultBlockState();
        level.setBlockAndUpdate(pos, state);
        var table = (CastingEntity)level.getBlockEntity(pos);
        var player = net.neoforged.neoforge.common.util.FakePlayerFactory.getMinecraft(level);
        var hand = net.minecraft.world.InteractionHand.MAIN_HAND;
        var bucket = Items.BUCKET.getDefaultInstance();
        player.setItemInHand(hand, bucket);
        var hit = new net.minecraft.world.phys.BlockHitResult(net.minecraft.world.phys.Vec3.atCenterOf(pos), Direction.UP, pos, false);
        check(block.useItemOn(bucket, state, level, pos, player, hand, hit).consumesAction()
            && table.displayedItem().is(Items.BUCKET), "empty bucket could not be placed as a casting mold");
        fillBucket(level, table, FluidResource.of(Fluids.WATER));
        check(table.take().is(Items.WATER_BUCKET), "bucket mold did not yield a filled bucket");
        player.setItemInHand(hand, net.minecraft.world.item.ItemStack.EMPTY);
    }

    private static void checkLayers(ServerLevel level, SmelteryEntity furnace, BlockPos pos) {
        check(furnace.drainVolume(Metal.BLOOD, 20), "could not reset the furnace for sorting");
        try(var tx = Transaction.openRoot()) {
            for(var metal : java.util.List.of(Metal.GLASS, Metal.GOLD, Metal.CLAY)) {
                check(furnace.liquids().insert(metal.ordinal(), ModFluids.resource(metal), 137, tx) == 137,
                    "could not insert liquid layer " + metal);
            }
            tx.commit();
        }
        check(furnace.layer(0) == Metal.GLASS && furnace.layer(1) == Metal.GOLD && furnace.layer(2) == Metal.CLAY,
            "layers were sorted by registry order instead of arrival");
        furnace.select(Metal.CLAY);
        var saved = furnace.saveWithFullMetadata(level.registryAccess());
        var resumed = (SmelteryEntity)net.minecraft.world.level.block.entity.BlockEntity.loadStatic(
            pos, furnace.getBlockState(), saved, level.registryAccess());
        resumed.setLevel(level);
        check(resumed.layer(0) == Metal.CLAY && resumed.layer(1) == Metal.GLASS && resumed.layer(2) == Metal.GOLD,
            "click or reload changed the relative order of the other layers");
        check(resumed.drainVolume(Metal.CLAY, 137) && resumed.selected() == Metal.GLASS,
            "furnace did not switch to the next bottom layer");
    }

    private static void finish(CastingEntity casting) {
        int ticks = casting.cooling();
        for(int i = 0; i < ticks; i++) casting.tick();
    }

    private static void check(boolean expected, String error) {
        if(!expected) throw new AssertionError(error);
    }
}
