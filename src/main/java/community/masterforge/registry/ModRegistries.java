package community.masterforge.registry;

import community.masterforge.MasterForge;
import community.masterforge.compat.AeRouting;
import community.masterforge.station.StationNamePayload;
import community.masterforge.tool.ArmorVisionPayload;
import community.masterforge.tool.PackMaterial;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.block.DispenserBlock;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.ModList;
import net.neoforged.fml.event.lifecycle.FMLCommonSetupEvent;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.common.NeoForgeMod;
import net.neoforged.neoforge.event.level.BlockEvent;
import net.neoforged.neoforge.registries.DeferredRegister;

public final class ModRegistries {
    static final DeferredRegister.Items ITEMS = DeferredRegister.createItems(MasterForge.MOD_ID);
    static final DeferredRegister.Blocks BLOCKS = DeferredRegister.createBlocks(MasterForge.MOD_ID);

    private ModRegistries() {}

    public static void register(IEventBus bus) {
        // Populate the shared registers before binding the bus.
        ModBlocks.init();
        ModItems.init();
        ModParts.init();
        ModRecipes.init();
        registerListeners(bus);

        ModCreativeTabs.register();
        ModFluids.register(bus);
        ModFeatures.FEATURES.register(bus);
        ModFeatures.STRUCTURES.register(bus);
        ModFeatures.PIECES.register(bus);
        ModMenus.MENUS.register(bus);
        ModMobEffects.EFFECTS.register(bus);
        ModDataComponents.COMPONENTS.register(bus);
        ModAttachments.ATTACHMENTS.register(bus);
        ModRecipes.register(bus);
        NeoForgeMod.enableMilkFluid();
        BLOCKS.register(bus);
        ModBlockEntities.BLOCK_ENTITIES.register(bus);
        ModEntities.ENTITIES.register(bus);
        ITEMS.register(bus);
        ModCreativeTabs.TABS.register(bus);
    }

    private static void registerListeners(IEventBus bus) {
        ModEntities.registerAttributesAndSpawns(bus);
        bus.addListener(ModCapabilities::register);
        bus.addListener((FMLCommonSetupEvent event) -> event.enqueueWork(
            () -> DispenserBlock.registerProjectileBehavior(ModItems.GLOWBALL.get())));
        bus.addListener(PackMaterial::register);
        bus.addListener(community.masterforge.tool.ToolDefinition::register);
        bus.addListener(community.masterforge.smeltery.SmelteryFuel::register);
        bus.addListener(community.masterforge.smeltery.MeltingPoint::register);
        if (ModList.get().isLoaded("ae2")) AeRouting.register();
        bus.addListener(StationNamePayload::register);
        bus.addListener(ArmorVisionPayload::register);
        bus.addListener(community.masterforge.smeltery.FluidOrderPayload::register);
        NeoForge.EVENT_BUS.addListener(
            (BlockEvent.FarmlandTrampleEvent event) -> {
                if (event.getEntity() instanceof Player) event.setCanceled(true);
            });
    }
}
