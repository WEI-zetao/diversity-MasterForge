package community.masterforge.registry;

import community.masterforge.smeltery.CastingEntity;
import community.masterforge.smeltery.FluidChannelEntity;
import community.masterforge.smeltery.FoundryPortBlock;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.capabilities.RegisterCapabilitiesEvent;

final class ModCapabilities {
    static void register(RegisterCapabilitiesEvent event) {
        for (var entry : ModRegistries.ITEMS.getEntries()) {
            var item = entry.get();
            if (item instanceof community.masterforge.tool.ModularEquipment) {
                event.registerItem(Capabilities.Energy.ITEM, (stack, access) -> {
                    int capacity = community.masterforge.power.PowerCell.capacitorCapacity(stack);
                    return capacity == 0 ? null : new net.neoforged.neoforge.transfer.energy.ItemAccessEnergyHandler(
                        access, ModDataComponents.CAPACITOR_ENERGY.get(), capacity, capacity, 0);
                }, item);
            }
        }
        event.registerBlockEntity(Capabilities.Energy.BLOCK,
            ModBlockEntities.POWER_CELL_ENTITY.get(), (cell, side) -> cell.handler);
        var capability = Capabilities.Item.BLOCK;
        event.registerBlockEntity(capability, ModBlockEntities.SEARED_FURNACE_ENTITY.get(), (furnace, side) -> furnace.items());
        event.registerBlockEntity(capability, ModBlockEntities.SMELTERY_ENTITY.get(), (furnace, side) -> furnace.items());
        event.registerBlockEntity(capability, ModBlockEntities.CASTING_ENTITY.get(), CastingEntity::items);
        event.registerBlockEntity(capability, ModBlockEntities.RACK_ENTITY.get(), (rack, side) -> rack.automation());
        event.registerBlockEntity(capability, ModBlockEntities.WOODEN_HOPPER_ENTITY.get(), (hopper, side) -> hopper.items());
        event.registerBlockEntity(Capabilities.Fluid.BLOCK,
            ModBlockEntities.SEARED_TANK_ENTITY.get(), (tank, side) -> tank.fluids());
        event.registerBlockEntity(Capabilities.Fluid.BLOCK,
            ModBlockEntities.TINKER_TANK_ENTITY.get(), (tank, side) -> tank.fluids());
        event.registerBlockEntity(Capabilities.Fluid.BLOCK,
            ModBlockEntities.FLUID_CHANNEL_ENTITY.get(), FluidChannelEntity::fluids);
        event.registerBlockEntity(Capabilities.Fluid.BLOCK,
            ModBlockEntities.CASTING_ENTITY.get(), CastingEntity::fluids);
        event.registerBlock(Capabilities.Fluid.BLOCK,
            (level, pos, state, entity, side) -> FoundryPortBlock.fluidAt(level, pos),
            ModBlocks.SMELTERY_DRAIN.get());
    }
}
