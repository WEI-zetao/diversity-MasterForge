package community.masterforge.world;

import community.masterforge.MasterForge;
import community.masterforge.registry.ModBlocks;
import community.masterforge.registry.ModEntities;
import community.masterforge.registry.ModItems;
import community.masterforge.registry.ModFluids;
import community.masterforge.registry.ModFluids.Metal;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.item.crafting.CraftingInput;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.entity.SpawnPlacements;
import net.minecraft.world.entity.monster.cubemob.Slime;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.SpawnEggItem;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.NaturalSpawner;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.common.util.FakePlayerFactory;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

import java.util.ArrayList;
import java.util.List;

@EventBusSubscriber(modid = MasterForge.MOD_ID)
public final class SlimeCheck {
    private static void check(boolean ok, String message) {
        if (!ok) throw new AssertionError(message);
    }

    private static Identifier id(String path) {
        return Identifier.fromNamespaceAndPath(MasterForge.MOD_ID, path);
    }

    private static void checkFluids() {
        for (var metal : Metal.values()) {
            if (metal == Metal.WATER || metal == Metal.LAVA || metal == Metal.MILK) continue;
            var source = ModFluids.source(metal);
            var flow = ModFluids.flowing(metal);
            String path = "molten_" + metal.id();
            boolean slime = ModFluids.isIslandSlime(metal);
            check(id(path).equals(BuiltInRegistries.FLUID.getKey(source)), path);
            check(id("flowing_" + path).equals(BuiltInRegistries.FLUID.getKey(flow)), "flow " + path);
            check(source.isSame(flow) && ModFluids.metal(source) == metal, "pair " + path);
            var block = source.defaultFluidState().createLegacyBlock().getBlock();
            check(id(slime ? metal.id() + "_liquid" : path).equals(BuiltInRegistries.BLOCK.getKey(block)), "block " + path);
            check(id((slime ? metal.id() : path) + "_bucket").equals(BuiltInRegistries.ITEM.getKey(source.getBucket())), "bucket " + path);
        }
        System.out.println("FLUID_REGISTRATION_PASS");
    }

    @SubscribeEvent
    public static void tick(ServerTickEvent.Post event) {
        var server = event.getServer();
        if (server.getTickCount() == 1) {
            checkFluids();
            server.clockManager().setTotalTicks(server.overworld().dimensionType().defaultClock().orElseThrow(), 18000);
            for (ServerLevel world : List.of(server.overworld(), server.getLevel(Level.END))) {
                for (int x : new int[]{-1, 0}) for (int z : new int[]{-1, 0}) world.setChunkForced(x, z, true);
                for (int x : new int[]{8, 14}) world.setChunkForced(x, 8, true);
            }
        }
        if (server.getTickCount() != 65) return;
        var level = server.overworld();
        var end = server.getLevel(Level.END);
        var sky = ModEntities.BLUE_SLIME.get();
        var purple = ModEntities.ENDER_SLIME.get();
        var clay = ModEntities.TERRACUBE.get();
        for (var recipe : List.of("melting/steel_shard", "ender_slime_crystal",
                "ender_slimy_mud", "slime_sling_terracube", "slime_boots_terracube")) {
            check(server.getRecipeManager().byKey(ResourceKey.create(Registries.RECIPE, id(recipe))).isPresent(), recipe);
        }
        check(!BuiltInRegistries.ITEM.containsKey(id("blood_slimeball")), "obsolete material");
        checkGear(level, "green", Items.SLIME_BALL, BuiltInRegistries.BLOCK.getValue(id("congealed_green_slime")));
        checkGear(level, "blue", ModItems.BLUE_SLIMEBALL.get(), ModBlocks.CONGEALED_BLUE_SLIME_BLOCK.get());
        checkGear(level, "purple", ModItems.PURPLE_SLIMEBALL.get(), ModBlocks.CONGEALED_PURPLE_SLIME_BLOCK.get());
        checkGear(level, "terracube", Items.CLAY_BALL, Blocks.CLAY);
        checkGear(level, "magma", ModItems.MAGMA_SLIMEBALL.get(), ModBlocks.CONGEALED_MAGMA_SLIME_BLOCK.get());
        for (var removed : List.of("steel_nugget", "knightmetal_ingot", "knightmetal_nugget", "knightmetal_shard")) {
            check(!BuiltInRegistries.ITEM.containsKey(id(removed)), removed);
        }
        System.out.println("SLIME_CRAFTING_PASS");
        checkMob(level, sky, ModItems.SKY_EGG.get(), ModItems.BLUE_SLIMEBALL.get(), ModItems.STEEL_SHARD.get());
        checkMob(end, purple, ModItems.ENDER_EGG.get(), ModItems.PURPLE_SLIMEBALL.get(), ModItems.PURPLE_SLIMEBALL.get());
        checkMob(level, clay, ModItems.TERRA_EGG.get(), Items.CLAY_BALL, null);
        checkSpawns(level, sky, ModBlocks.SLIMY_SOIL.get(), 128);
        checkSpawns(end, purple, ModBlocks.ENDER_SLIMY_MUD.get(), 128);
        checkClayIsland(level, clay);
        System.out.println("SLIME_ECOLOGY_PASS");
        server.halt(false);
    }

    private static void checkGear(ServerLevel level, String color, Item ball, Block block) {
        var b = ball.getDefaultInstance();
        var c = block.asItem().getDefaultInstance();
        var s = Items.STRING.getDefaultInstance();
        var empty = ItemStack.EMPTY;
        craft(level, "slime_boots_" + color, CraftingInput.of(3, 2, List.of(b, empty, b, c, empty, c)));
        craft(level, "slime_sling_" + color, CraftingInput.of(3, 3, List.of(s, c, s, b, empty, b, empty, b, empty)));
    }

    private static void craft(ServerLevel level, String name, CraftingInput input) {
        var result = level.getServer().getRecipeManager().getRecipeFor(RecipeType.CRAFTING, input, level)
            .orElseThrow().value().assemble(input);
        check(result.is(BuiltInRegistries.ITEM.getValue(id(name))), "unexpected output for " + name);
    }

    private static void checkMob(ServerLevel level, EntityType<Slime> type, Item egg, Item drop, Item shard) {
        check(SpawnEggItem.getType(egg.getDefaultInstance()) == type, "wrong egg " + type);
        var pos = new BlockPos(0, 160, 0);
        level.getChunk(pos);
        level.setBlockAndUpdate(pos.below(), Blocks.STONE.defaultBlockState());
        var hit = new BlockHitResult(new Vec3(.5, 160, .5), Direction.UP, pos.below(), false);
        var stackInHand = egg.getDefaultInstance();
        egg.useOn(new UseOnContext(level, null, InteractionHand.MAIN_HAND, stackInHand, hit));
        check(stackInHand.isEmpty(), "egg not consumed");
        var mob = (IslandSlime) level.getEntities(type, e -> e.distanceToSqr(.5, 160, .5) < 4).getFirst();
        check(mob.isAlive(), "spawn " + type);
        var frog = EntityTypes.FROG.create(level, EntitySpawnReason.COMMAND);
        var drops = new ArrayList<Item>();
        for (int i = 0; i < 160 && (i == 0 || shard != null && !mob.isMetal()); i++) {
            mob.finalizeSpawn(level, level.getCurrentDifficultyAt(pos), EntitySpawnReason.NATURAL, null);
            mob.setSize(1, true);
            drops.clear();
            mob.dropFromLootTable(level, level.damageSources().mobAttack(frog), false, mob.getLootTable().orElseThrow(),
                stack -> { if (!stack.isEmpty()) drops.add(stack.getItem()); });
            var expected = shard == null ? ModItems.SEARED_LAMP.get() : mob.isMetal() ? shard : drop;
            check(drops.equals(List.of(expected)), "frog " + type + " got " + drops);
        }
        check(shard == null || mob.isMetal(), "no metal variant");
        var normal = (IslandSlime) type.create(level, EntitySpawnReason.COMMAND);
        normal.setPos(0.5, 160, 0.5);
        normal.setSize(shard == null ? 2 : 1, true);
        drops.clear();
        for (int i = 0; i < 128; i++) {
            normal.dropFromLootTable(level, level.damageSources().generic(), false, normal.getLootTable().orElseThrow(),
                stack -> { if (!stack.isEmpty()) drops.add(stack.getItem()); });
        }
        check(drops.contains(drop) && drops.stream().allMatch(item -> item == drop), "normal loot " + type + drops.stream().distinct().toList());
        if (shard == null) {
            normal.igniteForSeconds(10);
            drops.clear();
            for (int i = 0; i < 128; i++) {
                normal.dropFromLootTable(level, level.damageSources().generic(), false, normal.getLootTable().orElseThrow(),
                    stack -> { if (!stack.isEmpty()) drops.add(stack.getItem()); });
            }
            check(drops.contains(Items.BRICK), "burning clay");
        }
        mob.setSize(4, true);
        if (type != ModEntities.TERRACUBE.get()) {
            check(mob.spawnHelmet().is(ModItems.FORGED_HELMET.get()), "forged helmet");
        }
        mob.setDeltaMovement(0, -1, 0);
        if (type == ModEntities.ENDER_SLIME.get()) {
            for (BlockPos floor : BlockPos.betweenClosed(pos.offset(-10,-1,-10), pos.offset(10,-1,10))) {
                level.setBlock(floor, ModBlocks.ENDER_SLIMY_MUD.get().defaultBlockState(), 2);
            }
            check(level.getBlockState(pos.below()).is(net.minecraft.tags.BlockTags.ENTITIES_CAN_TELEPORT_TO), "mud teleport surface");
            var origin = mob.position();
            mob.hurtServer(level, level.damageSources().generic(), 2);
            check(origin.distanceToSqr(mob.position()) > 0, "ender teleport");
            mob.setPos(origin);
        } else {
            check(!mob.causeFallDamage(10, 1, level.damageSources().fall()), "fall immunity");
            mob.move(net.minecraft.world.entity.MoverType.SELF, Vec3.ZERO);
            if (type == ModEntities.BLUE_SLIME.get()) check(mob.getDeltaMovement().y > 0, "sky rebound");
        }
        mob.setHealth(0);
        mob.remove(net.minecraft.world.entity.Entity.RemovalReason.KILLED);
        var children = level.getEntities(type, child -> child.isAlive() && child.getSize() == 2);
        check(children.size() >= 2 && children.stream().allMatch(child -> ((IslandSlime) child).isMetal() == mob.isMetal()), "split " + type + " children=" + children.size());
        children.forEach(Slime::discard);
        System.out.println("EGG_LOOT_SPLIT_PASS " + type);
    }

    private static void checkClayIsland(ServerLevel level, EntityType<Slime> type) {
        var outside = new BlockPos(232, 170, 136);
        level.setBlockAndUpdate(outside.below(), Blocks.WATER.defaultBlockState());
        level.setBlockAndUpdate(outside, Blocks.WATER.defaultBlockState());
        check(!SpawnPlacements.isSpawnPositionOk(type, level, outside), "ordinary water allowed terracubes");
        level.setBlockAndUpdate(outside, Blocks.AIR.defaultBlockState());
        level.setBlockAndUpdate(outside.below(), Blocks.CLAY.defaultBlockState());
        var manager = level.structureManager();
        var generator = level.getChunkSource().getGenerator();
        check(generator.getMobsAt(level, manager, MobCategory.MONSTER, outside).unwrap().stream()
            .noneMatch(e -> e.value().type() == type), "terracube remains in biome spawns");
        check(!SpawnPlacements.checkSpawnRules(type, level, EntitySpawnReason.NATURAL, outside, level.getRandom()),
            "ordinary clay allowed terracubes");
        var island = level.registryAccess().lookupOrThrow(Registries.STRUCTURE).getOrThrow(ClayIslandStructure.KEY);
        var located = level.findNearestMapStructure(net.minecraft.core.HolderSet.direct(island), BlockPos.ZERO, 24, false);
        check(located != null, "no clay island found");
        level.getChunk(located);
        var start = manager.startsForStructure(located.getX() >> 4, located.getZ() >> 4, island.value()).getFirst();
        var box = start.getBoundingBox();
        int clay = 0;
        var sites = new ArrayList<BlockPos>();
        for(var pos : BlockPos.betweenClosed(box.minX(), box.minY(), box.minZ(), box.maxX(), box.maxY(), box.maxZ())) {
            var state = level.getBlockState(pos);
            if(state.is(Blocks.CLAY)) clay++;
            check(!state.is(Blocks.STRUCTURE_BLOCK), "island marker leaked");
            if(state.isAir() && level.getBlockState(pos.below()).is(Blocks.GRASS_BLOCK)
                && SpawnPlacements.isSpawnPositionOk(type, level, pos)
                && generator.getMobsAt(level, manager, MobCategory.MONSTER, pos).unwrap().stream()
                    .anyMatch(e -> e.value().type() == type)) sites.add(pos.immutable());
        }
        check(clay > 0 && !sites.isEmpty(), "missing island clay or spawn sites");
        var player = FakePlayerFactory.get(level, new com.mojang.authlib.GameProfile(java.util.UUID.randomUUID(), "ClayTest"));
        var center = box.getCenter();
        player.setPos(center.getX() + 48, center.getY(), center.getZ());
        level.addNewPlayer(player);
        for(var site : sites) {
            NaturalSpawner.spawnCategoryForPosition(MobCategory.MONSTER, level, site);
            if(!level.getEntities(type, e -> e.isAlive() && box.isInside(e.blockPosition())).isEmpty()) break;
        }
        check(!level.getEntities(type, e -> e.isAlive() && box.isInside(e.blockPosition())).isEmpty(),
            "no natural terracubes on clay island at night");
        level.removePlayerImmediately(player, net.minecraft.world.entity.Entity.RemovalReason.DISCARDED);
        System.out.println("CLAY_ISLAND_PASS " + box + " clay=" + clay + " sites=" + sites.size());
    }

    private static void checkSpawns(ServerLevel level, EntityType<Slime> type, Block ground, int x) {
        BlockPos pos = new BlockPos(x + 8, 170, 136);
        if (!level.getBlockState(pos.below()).is(ground)) {
            var feature = level.registryAccess().lookupOrThrow(Registries.FEATURE)
                .getOrThrow(ResourceKey.create(Registries.FEATURE, id("slime_island"))).value();
            check(feature.place(level, level.getChunkSource().getGenerator(), RandomSource.create(47), pos.offset(-8, -1, -8)), "island");
            check(level.getBlockState(pos.below()).is(ground), "island surface");
        }
        for (BlockPos p : BlockPos.betweenClosed(pos.offset(-9,-1,-9), pos.offset(9, 2, 9))) {
            var block = p.getY() < pos.getY() ? ground : Blocks.AIR;
            level.setBlock(p, block.defaultBlockState(), 2);
        }
        check(SpawnPlacements.isSpawnPositionOk(type, level, pos), "placement " + type);
        check(SpawnPlacements.checkSpawnRules(type, level, EntitySpawnReason.NATURAL, pos, level.getRandom()), "rules " + type);
        var player = FakePlayerFactory.get(level, new com.mojang.authlib.GameProfile(java.util.UUID.randomUUID(), "SlimeTest"));
        player.setPos(x + 48, 170, 136);
        level.addNewPlayer(player);
        for (int i = 0; i < 256 && level.getEntities(type, e -> e.isAlive() && e.distanceToSqr(x + 8, 170, 136) < 1024).isEmpty(); i++) {
            NaturalSpawner.spawnCategoryForPosition(MobCategory.MONSTER, level, pos);
        }
        check(!level.getEntities(type, e -> e.isAlive() && e.distanceToSqr(x + 8, 170, 136) < 1024).isEmpty(), "natural spawn " + type);
        level.removePlayerImmediately(player, net.minecraft.world.entity.Entity.RemovalReason.DISCARDED);
        System.out.println("NATURAL_SPAWN_PASS " + type);
    }
}
