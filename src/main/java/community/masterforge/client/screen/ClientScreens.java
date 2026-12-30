package community.masterforge.client.screen;

import community.masterforge.registry.ModMenus;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.client.event.RegisterMenuScreensEvent;

public final class ClientScreens {
    private ClientScreens() {}

    public static void register(IEventBus bus) {
        MaterialCatalog.register();
        UpgradeCatalog.register();
        bus.addListener(ClientScreens::screens);
    }

    private static void screens(RegisterMenuScreensEvent event) {
        event.register(ModMenus.WOODEN_HOPPER_MENU.get(), WoodenHopperScreen::new);
        event.register(ModMenus.PATTERN_CHEST_MENU.get(), PartStorageScreen::new);
        event.register(ModMenus.PART_CHEST_MENU.get(), PartStorageScreen::new);
        event.register(ModMenus.SMELTERY_MENU.get(), SmelteryScreen::new);
        event.register(ModMenus.SEARED_FURNACE_MENU.get(), SearedFurnaceScreen::new);
        event.register(ModMenus.TINKER_TANK_MENU.get(), TinkerTankScreen::new);
        event.register(ModMenus.STENCIL_MENU.get(), PartTableScreen::new);
        event.register(ModMenus.PART_BUILDER_MENU.get(), PartTableScreen::new);
        event.register(ModMenus.CRAFTING_STATION_MENU.get(), CraftingStationScreen::new);
        event.register(ModMenus.TOOL_STATION_MENU.get(), ToolStationScreen::new);
        event.register(ModMenus.TOOL_FORGE_MENU.get(), ToolStationScreen::new);
        event.register(ModMenus.ARMOR_FORGE_MENU.get(), ToolStationScreen::new);
    }
}
