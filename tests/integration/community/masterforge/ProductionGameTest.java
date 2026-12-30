package community.masterforge;

import com.mojang.serialization.MapCodec;
import net.minecraft.gametest.framework.*;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.RegisterGameTestsEvent;

@EventBusSubscriber(modid = MasterForge.MOD_ID)
public final class ProductionGameTest {
    // Override the live registry without replacing the bundled defaults used for static part IDs.
    @SubscribeEvent
    public static void testPack(net.neoforged.neoforge.event.AddPackFindersEvent event) {
        if (!net.neoforged.neoforge.server.loading.ServerModLoader.isGameTestServer()) return;
        event.addPackFinders(Identifier.fromNamespaceAndPath(MasterForge.MOD_ID, "production_fixture"),
            net.minecraft.server.packs.PackType.SERVER_DATA, Component.literal("Production fixtures"),
            net.minecraft.server.packs.repository.PackSource.BUILT_IN, true,
            net.minecraft.server.packs.repository.Pack.Position.TOP);
    }

    @SubscribeEvent
    public static void register(RegisterGameTestsEvent event) {
        if(!net.neoforged.neoforge.server.loading.ServerModLoader.isGameTestServer()) return;
        var id = Identifier.fromNamespaceAndPath(MasterForge.MOD_ID, "part_production");
        var env = event.registerEnvironment(id);
        event.registerTest(id, new GameTestInstance(new TestData<>(env, id, 200, 0, true)) {
            @Override public void run(GameTestHelper helper) {
                var level = helper.getLevel();
                for(int x = -1; x <= 1; x++) for(int z = -1; z <= 1; z++) level.getChunk(x, z);
                PartProductionCheck.run(level);
                checkIsland(level, false, 160);
                checkIsland(level, true, 208);
                helper.succeed();
            }
            @Override public MapCodec<? extends GameTestInstance> codec() { return FunctionGameTestInstance.CODEC; }
            @Override protected net.minecraft.network.chat.MutableComponent typeDescription() {
                return Component.literal("Workshop and production");
            }
        });
    }

    private static void checkIsland(net.minecraft.server.level.ServerLevel level, boolean magma, int y) {
        var origin = new net.minecraft.core.BlockPos(96, y, 96);
        var center = origin.offset(8, 0, 8);
        var feature = new community.masterforge.world.SlimeIslandFeature(magma);
        var generator = level.getChunkSource().getGenerator();
        if(!feature.place(level, generator, net.minecraft.util.RandomSource.create(15), origin))
            throw new AssertionError("Slime island placement rejected");
        var surface = magma ? community.masterforge.registry.ModBlocks.MAGMA_SLIMY_SOIL
            : community.masterforge.registry.ModBlocks.SLIMY_SOIL;
        if(!level.getBlockState(center).is(surface.get()) || level.isEmptyBlock(center.north(3)))
            throw new AssertionError("Missing island crust or pool");
        if(feature.place(level, generator, net.minecraft.util.RandomSource.create(15), origin))
            throw new AssertionError("Island overwrote existing blocks");
        System.out.println("SLIME_ISLAND_PASS magma=" + magma);
    }
}
