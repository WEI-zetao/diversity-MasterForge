package community.masterforge.smeltery;

import community.masterforge.registry.ModFluids.Metal;
import community.masterforge.MasterForge;
import community.masterforge.registry.ModBlocks;
import community.masterforge.registry.ModFluids;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.event.tick.ServerTickEvent;
import net.neoforged.neoforge.transfer.transaction.Transaction;

@EventBusSubscriber(modid = MasterForge.MOD_ID)
public final class FoundrySoakCheck {
    private static final BlockPos RECEIVER = new BlockPos(9, 205, 9);
    private static final BlockPos INPUT = RECEIVER.north(2);
    private static final int START = 80;
    private static final int INTERVAL = 80;
    private static final int ROUNDS = Integer.getInteger("masterforge.soak.rounds", 0);

    private FoundrySoakCheck() {}

    public static boolean enabled() { return ROUNDS > 0; }

    static void prepare(ServerLevel level) {
        var center = RECEIVER.south();
        var block = ModBlocks.SEARED_BRICKS.get().defaultBlockState();
        for(var pos : BlockPos.betweenClosed(center.offset(-1, -1, -1), center.offset(1, 1, 1))) {
            if(!pos.equals(center)) level.setBlockAndUpdate(pos, block);
        }
        level.setBlockAndUpdate(RECEIVER, ModBlocks.TINKER_TANK.get().defaultBlockState());
        var channel = ModBlocks.FLUID_CHANNEL.get().defaultBlockState().setValue(BlockStateProperties.HORIZONTAL_FACING, Direction.SOUTH);
        level.setBlockAndUpdate(INPUT, channel);
        level.setBlockAndUpdate(INPUT.south(), channel);
    }

    @SubscribeEvent
    public static void tick(ServerTickEvent.Post event) {
        if(!enabled()) return;
        int tick = event.getServer().getTickCount();
        var level = event.getServer().overworld();
        if(tick == 61) prepare(level);
        if(tick < START) return;
        int phase = (tick - START) % INTERVAL;
        if(phase != 0 && phase != 24 && phase != 64) return;
        int round = (tick - START) / INTERVAL;
        var metal = ModFluids.resource(Metal.values()[round % Metal.values().length]);
        int quantity = 180 + round % 179;
        var input = level.getCapability(Capabilities.Fluid.BLOCK, INPUT, Direction.UP);
        var receiver = level.getCapability(Capabilities.Fluid.BLOCK, RECEIVER, Direction.NORTH);
        var signal = INPUT.east();
        if(phase == 0) {
            level.setBlockAndUpdate(signal, Blocks.REDSTONE_BLOCK.defaultBlockState());
            try(var tx = Transaction.openRoot()) {
                if(input.insert(0, metal, quantity, tx) != quantity) throw new AssertionError("channel insert at round " + round);
                tx.commit();
            }
        } else if(phase == 24) {
            if(receiver.getAmountAsInt(0) != 0 || input.getAmountAsInt(0) != quantity) throw new AssertionError("redstone lock at " + round);
            level.setBlockAndUpdate(signal, Blocks.AIR.defaultBlockState());
        } else {
            if(input.getAmountAsInt(0) != 0 || receiver.getAmountAsInt(0) != quantity || !receiver.getResource(0).equals(metal)) {
                throw new AssertionError("channel transfer lost volume at " + round);
            }
            try(var tx = Transaction.openRoot()) {
                if(receiver.extract(0, metal, quantity, tx) != quantity) throw new AssertionError("drain at " + round);
            }
            if(receiver.getAmountAsInt(0) != quantity) throw new AssertionError("rollback at " + round);
            try(var tx = Transaction.openRoot()) {
                receiver.extract(0, metal, quantity, tx);
                tx.commit();
            }
            if((round + 1) % 30 == 0) System.out.println("FOUNDRY_SOAK_PROGRESS " + (round + 1) + "/" + ROUNDS);
            if(round + 1 >= ROUNDS) {
                System.out.println("FOUNDRY_SOAK_PASSED: " + ROUNDS + " real-tick redstone, fractional transfer and rollback cycles");
                event.getServer().halt(false);
            }
        }
    }
}
