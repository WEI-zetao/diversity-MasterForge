package community.masterforge.client;

import community.masterforge.registry.ModItems;
import community.masterforge.tool.ToolStacks;
import community.masterforge.MasterForge;
import community.masterforge.tool.Material;
import community.masterforge.tool.ModularAmmo;
import community.masterforge.tool.ModularBow;
import community.masterforge.tool.ModularProjectile;
import community.masterforge.tool.ToolType;
import java.util.Set;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Screenshot;
import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponents;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.AABB;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

@EventBusSubscriber(modid = MasterForge.MOD_ID, value = Dist.CLIENT)
public final class RangedClientCheck {
    public static final boolean ENABLED = Boolean.getBoolean("masterforge.ranged.check");
    private static final BlockPos PLATFORM = new BlockPos(0, 148, 0);
    private static volatile boolean chilled;
    private static volatile boolean clientReady;
    private static volatile ToolType serverChargeType;
    private static volatile int serverChargeTicks;
    private static Mob target;
    private static int stage;
    private static int ticks;
    private static int ammunitionBefore;
    private static int finishAt;
    private static boolean screenshot;

    private RangedClientCheck() {}

    @SubscribeEvent
    public static void observe(ServerTickEvent.Post event) {
        if(!ENABLED) return;
        var player = event.getServer().getPlayerList().getPlayers().stream().findFirst().orElse(null);
        clientReady = player != null && player.connection.hasClientLoaded();
        if(player != null && player.getUseItem().getItem() instanceof ModularBow bow && player.isUsingItem()) {
            serverChargeType = bow.type;
            serverChargeTicks = player.getTicksUsingItem();
        } else {
            serverChargeType = null;
            serverChargeTicks = 0;
        }
        if(target == null) return;
        if(target.getHealth() < target.getMaxHealth() && target.hasEffect(MobEffects.SLOWNESS)) chilled = true;
    }

    @SubscribeEvent
    public static void advance(ClientTickEvent.Post event) {
        if(!ENABLED) return;
        var client = Minecraft.getInstance();
        var server = client.getSingleplayerServer();
        var player = client.player;
        if(server == null || player == null || client.level == null || client.gameMode == null) return;
        if(++ticks > 1200) throw new AssertionError("Ranged client check stalled at stage " + stage);
        switch(stage) {
            case 0 -> {
                if(!clientReady) return;
                var id = player.getUUID();
                server.execute(() -> {
                    var host = server.getPlayerList().getPlayer(id);
                    if(host == null) throw new AssertionError("No test player");
                    host.setGameMode(GameType.SURVIVAL);
                    host.getInventory().setSelectedSlot(8);
                    host.teleportTo(host.level(), .5, 149, .5, Set.of(), 0F, 8F, false);
                    for(BlockPos pos : BlockPos.betweenClosed(PLATFORM.offset(-3, 0, -2), PLATFORM.offset(3, 0, 10))) {
                        host.level().setBlockAndUpdate(pos, Blocks.SMOOTH_STONE.defaultBlockState());
                    }
                    for(BlockPos pos : BlockPos.betweenClosed(PLATFORM.offset(-3, 1, -2), PLATFORM.offset(3, 4, 9))) {
                        host.level().setBlockAndUpdate(pos, Blocks.AIR.defaultBlockState());
                    }
                    for(BlockPos pos : BlockPos.betweenClosed(PLATFORM.offset(-3, 1, 10), PLATFORM.offset(3, 4, 10))) {
                        host.level().setBlockAndUpdate(pos, Blocks.OAK_PLANKS.defaultBlockState());
                    }
                    var command = server.createCommandSourceStack().withSuppressedOutput();
                    server.getCommands().performPrefixedCommand(command, "time set noon");
                    server.getCommands().performPrefixedCommand(command, "weather clear");
                    target = EntityTypes.COW.create(host.level(), EntitySpawnReason.COMMAND);
                    if(target == null) throw new AssertionError("No ranged target");
                    target.setNoAi(true);
                    target.getAttribute(net.minecraft.world.entity.ai.attributes.Attributes.MAX_HEALTH).setBaseValue(60D);
                    target.setHealth(60F);
                    target.setPos(.5, 149, 5);
                    host.level().addFreshEntity(target);
                    equip(host, ToolType.SHORTBOW, ToolType.ARROW);
                });
                stage++;
            }
            case 1 -> {
                if(player.getY() < 148 || !player.getMainHandItem().is(ModItems.SHORTBOW.get())
                    || !player.getOffhandItem().is(ModItems.MODULAR_ARROW.get())) return;
                if(ticks % 10 != 0 || client.gui.screen() != null) return;
                ammunitionBefore = ModularAmmo.remaining(player.getOffhandItem());
                beginUse(client);
                if(player.isUsingItem()) stage++;
            }
            case 2 -> {
                if(!player.isUsingItem()) {
                    stage = 1;
                    return;
                }
                int draw = ((ModularBow)player.getMainHandItem().getItem()).drawTime(player.getMainHandItem());
                if(!screenshot && player.getTicksUsingItem() >= draw * .7F) {
                    screenshot = true;
                    capture(client, "ranged-021-shortbow-draw.png");
                }
                if(serverChargeType == ToolType.SHORTBOW && serverChargeTicks > draw + 2) {
                    client.options.keyUse.setDown(false);
                    client.gameMode.releaseUsingItem(player);
                    stage++;
                }
            }
            case 3 -> {
                if(!chilled || player.getMainHandItem().getDamageValue() != 1
                    || ModularAmmo.remaining(player.getOffhandItem()) != ammunitionBefore - 1) {
                    if(ticks % 150 == 0) System.out.println("RANGED_CLIENT_HIT_WAIT: hit=" + chilled
                        + " wear=" + player.getMainHandItem().getDamageValue()
                        + " ammo=" + ModularAmmo.remaining(player.getOffhandItem()) + "/" + ammunitionBefore);
                    return;
                }
                var id = player.getUUID();
                server.execute(() -> {
                    var host = server.getPlayerList().getPlayer(id);
                    target.discard();
                    target = null;
                    equip(host, ToolType.CROSSBOW, ToolType.ARROW);
                });
                stage++;
            }
            case 4 -> {
                if(!player.getMainHandItem().is(ModItems.CROSSBOW.get()) || !player.getOffhandItem().is(ModItems.MODULAR_ARROW.get())) return;
                if(ticks % 10 != 0) return;
                ammunitionBefore = ModularAmmo.remaining(player.getOffhandItem());
                beginUse(client);
                if(player.isUsingItem()) stage++;
            }
            case 5 -> {
                if(!player.isUsingItem()) {
                    stage = 4;
                    return;
                }
                int draw = ((ModularBow)player.getMainHandItem().getItem()).drawTime(player.getMainHandItem());
                if(serverChargeType == ToolType.CROSSBOW && serverChargeTicks > draw + 2) {
                    client.options.keyUse.setDown(false);
                    client.gameMode.releaseUsingItem(player);
                    stage++;
                }
            }
            case 6 -> {
                if(!player.getMainHandItem().has(DataComponents.CHARGED_PROJECTILES)
                    || ModularAmmo.remaining(player.getOffhandItem()) != ammunitionBefore - 1) return;
                capture(client, "ranged-021-crossbow-loaded.png");
                finishAt = ticks + 10;
                stage++;
            }
            case 7 -> {
                if(ticks < finishAt) return;
                client.gameMode.useItem(player, InteractionHand.MAIN_HAND);
                stage++;
            }
            case 8 -> {
                if(player.getMainHandItem().has(DataComponents.CHARGED_PROJECTILES) || player.getMainHandItem().getDamageValue() != 1
                    || ModularAmmo.remaining(player.getOffhandItem()) != ammunitionBefore - 1) return;
                var id = player.getUUID();
                server.execute(() -> equip(server.getPlayerList().getPlayer(id), ToolType.SHURIKEN, null));
                stage++;
            }
            case 9 -> {
                if(!player.getMainHandItem().is(ModItems.SHURIKEN.get())) return;
                client.gameMode.useItem(player, InteractionHand.MAIN_HAND);
                stage++;
            }
            case 10 -> {
                var thrown = client.level.getEntitiesOfClass(ModularProjectile.class,
                    new AABB(player.blockPosition()).inflate(12), projectile -> projectile.thrownItem().is(ModItems.SHURIKEN.get()));
                if(thrown.isEmpty()) return;
                capture(client, "ranged-021-shuriken.png");
                System.out.println("RANGED_CLIENT_CHECK_PASSED: input packets, charged bow render, icy hit, crossbow preload and synchronized shuriken");
                server.execute(() -> prepareShowcase(server.getPlayerList().getPlayer(player.getUUID())));
                finishAt = ticks + 30;
                stage++;
            }
            case 11 -> {
                if(ticks < finishAt) return;
                var display = player.level().getBlockState(PLATFORM.offset(-3, 1, 0));
                if(!display.is(net.minecraft.core.registries.BuiltInRegistries.BLOCK.getValue(
                    net.minecraft.resources.Identifier.fromNamespaceAndPath(MasterForge.MOD_ID, "seared_stone")))) return;
                player.setYRot(27F);
                player.setXRot(8F);
                finishAt = ticks + 5;
                stage++;
            }
            case 12 -> {
                if(ticks < finishAt) return;
                capture(client, "ranged-021-showcase.png");
                finishAt = ticks + 10;
                stage++;
            }
            case 13 -> {
                if(ticks >= finishAt) client.stop();
            }
            default -> throw new AssertionError("Invalid test stage");
        }
    }

    private static void prepareShowcase(ServerPlayer player) {
        var types = java.util.List.of(ToolType.SHORTBOW, ToolType.CROSSBOW,
            ToolType.ARROW, ToolType.SHURIKEN);
        for(int slot = 0; slot < types.size(); slot++) {
            var type = types.get(slot);
            player.getInventory().setItem(slot, ToolStacks.createTool(
                type.composition(Material.COBALT, Material.BONE, Material.WOOD), type));
        }
        player.getInventory().setItem(6, ModItems.TOOL_STATION_ITEM.get().getDefaultInstance());
        player.getInventory().setItem(7, community.masterforge.station.ToolStationForgeBlock.stack(community.masterforge.registry.ModFluids.Metal.MANYULLYN));
        player.getInventory().setItem(8, ItemStack.EMPTY);
        player.getInventory().setSelectedSlot(0);

        var displays = java.util.List.of("seared_stone", "seared_glass", "cracked_seared_bricks", "chiseled_seared_bricks", "seared_tiles",
            "seared_tile_slab", "seared_tile_stairs", "cobalt_ore", "manyullyn_block");
        for(int index = 0; index < displays.size(); index++) {
            var block = net.minecraft.core.registries.BuiltInRegistries.BLOCK.getValue(
                net.minecraft.resources.Identifier.fromNamespaceAndPath(MasterForge.MOD_ID, displays.get(index)));
            player.level().setBlockAndUpdate(PLATFORM.offset(-3, 1, index), block.defaultBlockState());
        }
    }

    private static void equip(ServerPlayer player, ToolType launcher, ToolType ammo) {
        player.setItemSlot(EquipmentSlot.MAINHAND,
            ToolStacks.createTool(launcher.composition(Material.IRON, Material.WOOD, Material.WOOD), launcher));
        player.setItemSlot(EquipmentSlot.OFFHAND, ammo == null ? ItemStack.EMPTY
            : ToolStacks.createTool(ammo.composition(Material.STONE, Material.ICE, Material.FEATHER), ammo));
    }

    private static void beginUse(Minecraft client) {
        client.options.keyUse.setDown(true);
        client.gameMode.useItem(client.player, InteractionHand.MAIN_HAND);
    }

    private static void capture(Minecraft client, String filename) {
        Screenshot.grab(client.gameDirectory, filename, client.gameRenderer.mainRenderTarget(), 1,
            result -> System.out.println("RANGED_CLIENT_SCREENSHOT: " + result.getString()));
    }
}
