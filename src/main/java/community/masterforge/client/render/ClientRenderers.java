package community.masterforge.client.render;

import community.masterforge.registry.ModBlockEntities;
import community.masterforge.registry.ModEntities;
import net.neoforged.bus.api.IEventBus;

public final class ClientRenderers {
    private ClientRenderers() {}

    public static void register(IEventBus bus) {
        bus.addListener(ClientRenderers::renderers);
        bus.addListener(MoltenSprites::register);
    }

    private static void renderers(net.neoforged.neoforge.client.event.EntityRenderersEvent.RegisterRenderers event) {
        event.registerEntityRenderer(ModEntities.PIGGYBACK_CARRIER.get(), net.minecraft.client.renderer.entity.NoopRenderer::new);
        event.registerEntityRenderer(ModEntities.FANCY_FRAME_ENTITY.get(), FancyFrameRenderer::new);
        event.registerEntityRenderer(ModEntities.MODULAR_PROJECTILE.get(), ModularProjectileRenderer::new);
        event.registerEntityRenderer(ModEntities.GLOWBALL_PROJECTILE.get(),
            context -> new net.minecraft.client.renderer.entity.ThrownItemRenderer<>(context, .8F, true));
        event.registerEntityRenderer(ModEntities.BLUE_SLIME.get(), ctx -> new IslandSlimeRenderer(ctx, "sky_slime", "steel_slime"));
        event.registerEntityRenderer(ModEntities.ENDER_SLIME.get(), ctx -> new IslandSlimeRenderer(ctx, "ender_slime", "knightmetal_slime"));
        event.registerEntityRenderer(ModEntities.TERRACUBE.get(), ctx -> new IslandSlimeRenderer(ctx, "terracube", null));
        event.registerBlockEntityRenderer(ModBlockEntities.CASTING_ENTITY.get(), CastingRenderer::new);
        event.registerBlockEntityRenderer(ModBlockEntities.FAUCET_ENTITY.get(), FaucetRenderer::new);
        event.registerBlockEntityRenderer(ModBlockEntities.RACK_ENTITY.get(), RackRenderer::new);
        event.registerBlockEntityRenderer(ModBlockEntities.SMELTERY_ENTITY.get(), SmelteryRenderer::new);
        event.registerBlockEntityRenderer(ModBlockEntities.SEARED_TANK_ENTITY.get(), SearedTankRenderer::new);
        event.registerBlockEntityRenderer(ModBlockEntities.TINKER_TANK_ENTITY.get(), TinkerTankRenderer::new);
        event.registerBlockEntityRenderer(ModBlockEntities.FLUID_CHANNEL_ENTITY.get(), FluidChannelRenderer::new);
    }
}
