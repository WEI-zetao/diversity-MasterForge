package community.masterforge.gadget;

import community.masterforge.station.EquipmentSlots;
import community.masterforge.registry.ModMenus;
import net.minecraft.world.Container;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;

public final class WoodenHopperMenu extends AbstractContainerMenu {
    private final EquipmentSlots equipment;
    private final Container hopper;

    public WoodenHopperMenu(int id, Inventory player) {
        this(id, player, new SimpleContainer(1));
    }

    public WoodenHopperMenu(int id, Inventory player, Container hopper) {
        super(ModMenus.WOODEN_HOPPER_MENU.get(), id);
        this.hopper = hopper;
        checkContainerSize(hopper, 1);
        addSlot(new Slot(hopper, 0, 80, 20));
        addStandardInventorySlots(player, 8, 51);
        equipment = new EquipmentSlots(player, getSlot(1), this::addSlot);
    }

    @Override public boolean stillValid(Player player) { return hopper.stillValid(player); }

    @Override public ItemStack quickMoveStack(Player player, int index) {
        var gearMove = equipment.quickMove(player, getSlot(index), this::moveItemStackTo);
        if (gearMove != null) return gearMove;
        var slot = getSlot(index);
        if(!slot.hasItem()) return ItemStack.EMPTY;
        var stack = slot.getItem();
        var original = stack.copy();
        if(!(index == 0 ? moveItemStackTo(stack, 1, equipment.inventoryEnd(), true) : moveItemStackTo(stack, 0, 1, false))) return ItemStack.EMPTY;
        if(stack.isEmpty()) slot.setByPlayer(ItemStack.EMPTY);
        else slot.setChanged();
        return original;
    }
}
