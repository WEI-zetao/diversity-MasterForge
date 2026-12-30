package community.masterforge.client;

import community.masterforge.MasterForge;
import community.masterforge.client.armory.ArmoryClient;
import community.masterforge.client.render.ClientRenderers;
import community.masterforge.client.screen.ClientScreens;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.common.Mod;

@Mod(value = MasterForge.MOD_ID, dist = Dist.CLIENT)
public final class ClientEvents {
    private static final net.minecraft.client.KeyMapping NIGHT_VISION = new net.minecraft.client.KeyMapping(
        "key.masterforge.night_vision", com.mojang.blaze3d.platform.InputConstants.KEY_N,
        net.minecraft.client.KeyMapping.Category.GAMEPLAY);

    public ClientEvents(IEventBus bus, net.neoforged.fml.ModContainer container) {
        ClientScreens.register(bus);
        ClientRenderers.register(bus);
        ArmoryClient.register(bus, container);
        community.masterforge.tool.ModularEquipment.setTooltipDetails(() ->
            com.mojang.blaze3d.platform.InputConstants.isKeyDown(com.mojang.blaze3d.platform.InputConstants.KEY_LSHIFT)
            || com.mojang.blaze3d.platform.InputConstants.isKeyDown(com.mojang.blaze3d.platform.InputConstants.KEY_RSHIFT));
        bus.addListener((net.neoforged.neoforge.client.event.RegisterKeyMappingsEvent event) -> event.register(NIGHT_VISION));
        net.neoforged.neoforge.common.NeoForge.EVENT_BUS.addListener((net.neoforged.neoforge.client.event.ClientTickEvent.Post event) -> {
            ArmoryClient.tick();
            if (net.minecraft.client.Minecraft.getInstance().getConnection() == null) return;
            while (NIGHT_VISION.consumeClick()) {
                net.neoforged.neoforge.client.network.ClientPacketDistributor.sendToServer(community.masterforge.tool.ArmorVisionPayload.TOGGLE);
            }
        });
    }
}
