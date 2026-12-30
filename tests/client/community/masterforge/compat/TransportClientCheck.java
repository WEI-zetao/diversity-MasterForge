package community.masterforge.compat;

import community.masterforge.registry.ModBlocks;
import community.masterforge.registry.ModItems;
import community.masterforge.gadget.WoodenHopperMenu;
import java.util.Set;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Screenshot;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.inventory.ContainerInput;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;

final class TransportClientCheck {
    private static final BlockPos HOPPER = new BlockPos(40, 150, 27);
    private static int ticks;
    private static int stage;
    private static int capturedAt;

    private TransportClientCheck() {}

    static void prepare(Minecraft mc) {
        var server = mc.getSingleplayerServer();
        var playerId = mc.player.getUUID();
        server.execute(() -> {
            var host = server.getPlayerList().getPlayer(playerId);
            var level = host.level();
            level.setBlockAndUpdate(HOPPER.below(), Blocks.BARREL.defaultBlockState());
            level.setBlockAndUpdate(HOPPER.west(), Blocks.REDSTONE_BLOCK.defaultBlockState());
            level.setBlockAndUpdate(HOPPER, ModBlocks.WOODEN_HOPPER.get().defaultBlockState());
            var rail = HOPPER.east(3);
            level.setBlockAndUpdate(rail.below(), Blocks.BARREL.defaultBlockState());
            level.setBlockAndUpdate(rail, ModBlocks.WOOD_RAIL_TRAPDOOR.get().defaultBlockState());
            for(int offset : new int[]{-2,-1,1,2}) {
                var segment = rail.offset(0, 0, offset);
                level.setBlockAndUpdate(segment.below(), Blocks.STONE.defaultBlockState());
                level.setBlockAndUpdate(segment, ModBlocks.WOOD_RAIL.get().defaultBlockState());
            }
            host.getInventory().setItem(0, Items.IRON_INGOT.getDefaultInstance().copyWithCount(6));
            host.getInventory().setItem(1, ModItems.WOODEN_HOPPER_ITEM.get().getDefaultInstance());
            host.getInventory().setItem(2, ModItems.WOOD_RAIL_ITEM.get().getDefaultInstance().copyWithCount(16));
            host.getInventory().setItem(3, ModItems.WOOD_RAIL_TRAPDOOR_ITEM.get().getDefaultInstance().copyWithCount(8));
            host.getInventory().setItem(4, Items.HOPPER_MINECART.getDefaultInstance());
            host.teleportTo(level, 40.5, 149, 25, Set.of(), 0F, -3F, false);
        });
    }

    static void tick(Minecraft mc) {
        if(stage == 4) return;
        var player = mc.player;
        if(++ticks > 180) throw new AssertionError("wooden hopper client check timed out at stage " + stage);
        if(stage == 0 && player.getZ() >= 24.9 && mc.level.getBlockState(HOPPER).is(ModBlocks.WOODEN_HOPPER.get())) {
            mc.gameMode.useItemOn(player, InteractionHand.MAIN_HAND,
                new BlockHitResult(new Vec3(40.5, 150.9, 27), Direction.NORTH, HOPPER, false));
            stage = 1;
        }
        if(!(player.containerMenu instanceof WoodenHopperMenu menu)) return;
        if(stage == 1 && menu.getSlot(28).getItem().is(Items.IRON_INGOT)) {
            if(menu.slots.size() != 37 + community.masterforge.station.EquipmentSlots.COUNT) throw new AssertionError("wooden hopper menu did not display exactly one storage slot");
            mc.gameMode.handleContainerInput(menu.containerId, 28, 0, ContainerInput.QUICK_MOVE, player);
            stage = 2;
        } else if(stage == 2 && menu.getSlot(0).getItem().getCount() == 6) {
            if(capturedAt == 0) capturedAt = ticks;
            if(ticks - capturedAt < 7) return;
            Screenshot.grab(mc.gameDirectory, "wooden-hopper-027.png", mc.gameRenderer.mainRenderTarget(), 1,
                message -> System.out.println("WOOD_TRANSPORT_SCREENSHOT: " + message.getString()));
            mc.gameMode.handleContainerInput(menu.containerId, 0, 0, ContainerInput.QUICK_MOVE, player);
            stage = 3;
        } else if(stage == 3 && !menu.getSlot(0).hasItem()) {
            System.out.println("WOOD_TRANSPORT_CLIENT_CHECK_PASSED: right-click opened one-slot menu; live shift clicks moved contents both ways");
            stage = 4;
            player.closeContainer();
            ForgeClientCheck.prepareFrames(mc);
        }
    }
}
