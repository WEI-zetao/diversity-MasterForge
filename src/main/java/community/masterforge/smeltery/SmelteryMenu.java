package community.masterforge.smeltery;

import community.masterforge.station.EquipmentSlots;
import community.masterforge.registry.ModFluids.Metal;
import community.masterforge.registry.ModBlocks;
import community.masterforge.registry.ModMenus;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.world.level.material.Fluid;
import net.minecraft.world.level.material.Fluids;
import net.minecraft.world.Container;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ContainerLevelAccess;
import net.minecraft.world.inventory.DataSlot;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;

public final class SmelteryMenu extends AbstractContainerMenu {
    private final EquipmentSlots equipment;
    private static final Metal[] METALS = Metal.values();
    public static final int MAX_INPUT = 65536;
    public static final int COLUMNS = 6, ROWS = 5, VISIBLE = COLUMNS * ROWS;
    public static final int PANEL_X = 108, INPUT_Y = 17, INVENTORY_Y = 126;
    public static final int PAGE_BUTTON_START = 128;
    public static final int CYCLE_FUEL = 100;
    public static final int TOGGLE_ALLOY = 101;
    private final DataSlot alloyEnabled = DataSlot.standalone();
    public boolean alloyEnabled() { return alloyEnabled.get() != 0; }
    private final DataSlot fuelId = DataSlot.standalone();
    private final DataSlot nextFuelId = DataSlot.standalone();
    private static int fuelIndex(SmelteryEntity.Fuel fuel) {
        if(fuel == SmelteryEntity.Fuel.NONE) return 0;
        if(SmelteryEntity.POWER.equals(fuel.id())) return -1;
        var id = Identifier.tryParse(fuel.id());
        int index = id == null ? 0 : BuiltInRegistries.FLUID.getId(BuiltInRegistries.FLUID.getValue(id));
        return index > 0 ? index : -2; // A paid burn can outlive its data pack.
    }

    public boolean hasNextFuel() { return nextFuelId.get() != 0; }
    public boolean nextPowered() { return nextFuelId.get() == -1; }
    public Fluid nextFuelFluid() { return nextFuelId.get() <= 0 ? Fluids.EMPTY : BuiltInRegistries.FLUID.byId(nextFuelId.get()); }
    public boolean powered() { return fuelId.get() == -1; }
    public Fluid fuelFluid() { return fuelId.get() <= 0 ? Fluids.EMPTY : BuiltInRegistries.FLUID.byId(fuelId.get()); }
    private final DataSlot count = DataSlot.standalone();
    private final DataSlot extent = DataSlot.standalone();
    private final DataSlot page = DataSlot.standalone();
    private final ContainerLevelAccess access;
    private final SmelteryEntity furnace;
    private final DataSlot capacity = DataSlot.standalone();
    private final DataSlot problem = DataSlot.standalone();
    private final DataSlot positionX = DataSlot.standalone();
    private final DataSlot positionY = DataSlot.standalone();
    private final DataSlot positionZ = DataSlot.standalone();
    private final DataSlot formed = DataSlot.standalone();
    private final DataSlot[] amounts = new DataSlot[METALS.length];
    private final DataSlot fuel = DataSlot.standalone();
    private final DataSlot fuelCapacity = DataSlot.standalone();
    private final DataSlot burn = DataSlot.standalone();
    private final DataSlot fuelTemperature = DataSlot.standalone();
    public static final int NO_SPACE = -1, UNMELTABLE = -2;
    private final DataSlot[] meltingIssues = new DataSlot[VISIBLE];
    private final DataSlot[] progress = new DataSlot[VISIBLE];
    private final DataSlot[] layers = new DataSlot[METALS.length];

    public SmelteryMenu(int id, Inventory inventory) {
        this(id, inventory, ContainerLevelAccess.NULL, null);
    }

    public SmelteryMenu(int id, Inventory inventory, ContainerLevelAccess access, SmelteryEntity furnace) {
        super(ModMenus.SMELTERY_MENU.get(), id);
        this.access = access;
        this.furnace = furnace;
        Container input = furnace == null ? new SimpleContainer(VISIBLE) : new SimpleContainer(VISIBLE) {
            private int index(int cell) { return firstVisibleSlot() + cell; }
            @Override public ItemStack getItem(int cell) {
                return index(cell) < MAX_INPUT ? furnace.displayedInput(index(cell)) : ItemStack.EMPTY;
            }
            @Override public void setItem(int cell, ItemStack stack) {
                if(index(cell) >= MAX_INPUT) return;
                if(stack.isEmpty()) furnace.takeInput(index(cell), Integer.MAX_VALUE);
                else furnace.input().setItem(index(cell), stack);
            }
            @Override public ItemStack removeItem(int cell, int amount) {
                return index(cell) < MAX_INPUT ? furnace.takeInput(index(cell), amount) : ItemStack.EMPTY;
            }
            @Override public ItemStack removeItemNoUpdate(int cell) {
                return index(cell) < MAX_INPUT ? furnace.takeInput(index(cell), Integer.MAX_VALUE) : ItemStack.EMPTY;
            }
            @Override public void setChanged() { furnace.setChanged(); }
        };
        for(int cell = 0; cell < VISIBLE; cell++) {
            progress[cell] = addDataSlot(DataSlot.standalone());
            meltingIssues[cell] = addDataSlot(DataSlot.standalone());
            addSlot(new Slot(input, cell, PANEL_X + 12 + 22 * (cell % COLUMNS), INPUT_Y + 1 + 18 * (cell / COLUMNS)) {
                @Override public boolean isActive() {
                    return firstVisibleSlot() + index < count.get() || hasItem();
                }
                @Override public boolean mayPickup(Player player) { return isActive(); }
                @Override public int getMaxStackSize() { return 1; }
                @Override public boolean mayPlace(ItemStack stack) {
                    return firstVisibleSlot() + index < count.get() && remaining(index) == 0 && canMelt(stack);
                }
            });
        }
        addStandardInventorySlots(inventory, PANEL_X + 8, INVENTORY_Y);
        equipment = new EquipmentSlots(inventory, getSlot(VISIBLE), this::addSlot);
        addDataSlot(alloyEnabled);
        addDataSlot(fuelId);
        addDataSlot(nextFuelId);
        addDataSlot(count);
        addDataSlot(extent);
        addDataSlot(page);
        addDataSlot(problem);
        addDataSlot(positionX);
        addDataSlot(positionY);
        addDataSlot(positionZ);
        addDataSlot(formed);
        addDataSlot(capacity);
        for(Metal metal : METALS) {
            amounts[metal.ordinal()] = addDataSlot(DataSlot.standalone());
            layers[metal.ordinal()] = addDataSlot(DataSlot.standalone());
        }
        addDataSlot(fuel);
        addDataSlot(fuelCapacity);
        addDataSlot(burn);
        addDataSlot(fuelTemperature);
        refresh();
    }

    private void refresh() {
        if(furnace == null) return;
        var check = furnace.structureCheck();
        if(check != null && check.problem() != null) {
            problem.set(check.problem().ordinal() + 1);
            var delta = check.position().subtract(furnace.getBlockPos());
            positionX.set(delta.getX());
            positionY.set(delta.getY());
            positionZ.set(delta.getZ());
        } else problem.set(0);
        alloyEnabled.set(furnace.alloyEnabled() ? 1 : 0);
        capacity.set(furnace.capacityMb());
        int usable = furnace.center() == null ? 0 : furnace.inputCount();
        count.set(usable);
        extent.set(Math.max(usable, furnace.occupiedInputExtent()));
        formed.set(furnace.center() == null ? 0 : 1);
        for(Metal metal : METALS) amounts[metal.ordinal()].set(furnace.amountMb(metal));
        var choices = usable > 0 ? furnace.fuelChoices() : null;
        var current = choices == null ? SmelteryEntity.Fuel.NONE : choices.current();
        fuelId.set(fuelIndex(current));
        nextFuelId.set(choices == null ? 0 : fuelIndex(choices.next()));
        fuel.set(furnace.storedFuel(current.id()));
        fuelCapacity.set(furnace.lavaCapacity());
        burn.set(furnace.burnTicks(current));
        page.set(Math.min(page.get(), maxPage()));
        int temperature = current.temperature();
        fuelTemperature.set(temperature);
        for(int cell = 0; cell < VISIBLE; cell++) {
            progress[cell].set(remaining(cell));
            int slot = firstVisibleSlot() + cell;
            meltingIssues[cell].set(slot < usable ? furnace.meltingIssue(slot, temperature)
                : slot < extent.get() && !furnace.displayedInput(slot).isEmpty() ? UNMELTABLE : 0);
        }
        for(int i = 0; i < layers.length; i++) {
            Metal layer = furnace.layer(i);
            layers[i].set(layer == null ? 0 : layer.ordinal() + 1);
        }
    }

    public net.minecraft.network.chat.Component diagnostic() {
        if(problem.get() == 0) return net.minecraft.network.chat.Component.translatable("gui.masterforge.smeltery.checking");
        var type = FurnaceStructure.Problem.values()[problem.get() - 1];
        return net.minecraft.network.chat.Component.translatable("gui.masterforge.smeltery.problem." +
            type.name().toLowerCase(java.util.Locale.ROOT), positionX.get(), positionY.get(), positionZ.get());
    }

    public int capacity() { return Math.max(1, capacity.get()); }
    public boolean formed() { return formed.get() != 0; }
    public int amount(Metal metal) { return amounts[metal.ordinal()].get(); }
    public int fuel() { return fuel.get(); }
    public int burnTicks() { return burn.get(); }
    public int fuelCapacity() { return Math.max(SearedTankEntity.CAPACITY, fuelCapacity.get()); }
    public int progress(int cell) { return progress[cell].get(); }

    public int meltingIssue(int cell) { return meltingIssues[cell].get(); }
    public int requiredHeat(int cell) { return Math.max(0, meltingIssue(cell)); }
    public int fuelTemperature() { return fuelTemperature.get(); }

    private int remaining(int cell) {
        return furnace == null ? progress(cell) : furnace.remainingPercent(firstVisibleSlot() + cell);
    }
    public Metal layer(int index) {
        int ordinal = layers[index].get() - 1;
        return ordinal < 0 ? null : METALS[ordinal];
    }

    public int page() { return page.get(); }
    public int firstVisibleSlot() { return page.get() * COLUMNS; }
    public int inputRows() { return (extent.get() + COLUMNS - 1) / COLUMNS; }
    public int maxPage() { return Math.max(0, inputRows() - ROWS); }

    void reorder(java.util.List<Integer> order) {
        if(furnace != null && furnace.center() != null && furnace.reorder(order)) broadcastChanges();
    }

    @Override public boolean clickMenuButton(Player player, int id) {
        if((id == CYCLE_FUEL || id == TOGGLE_ALLOY) && stillValid(player)) {
            if(furnace != null) {
                if(id == TOGGLE_ALLOY) furnace.toggleAlloy();
                else furnace.cycleFuel();
                broadcastChanges();
            }
            return true;
        }
        if(id >= PAGE_BUTTON_START) {
            if(!stillValid(player) || id - PAGE_BUTTON_START > maxPage()) return false;
            page.set(id - PAGE_BUTTON_START);
            if(furnace != null) {
                refresh();
                broadcastFullState();
            }
            return true;
        }
        if(id < 0 || id >= METALS.length || !stillValid(player)) return false;
        if(!formed() || amount(METALS[id]) == 0) return false;
        if(furnace != null) furnace.select(METALS[id]);
        return true;
    }

    @Override public void broadcastChanges() {
        refresh();
        super.broadcastChanges();
    }

    @Override public boolean stillValid(Player player) {
        return stillValid(access, player, ModBlocks.SMELTERY_CONTROLLER.get());
    }

    private boolean canMelt(ItemStack stack) {
        return furnace != null ? furnace.canMelt(stack) : community.masterforge.client.recipe.FoundryRecipeView.canMelt(stack);
    }

    @Override public ItemStack quickMoveStack(Player player, int index) {
        var gearMove = equipment.quickMove(player, getSlot(index), this::moveItemStackTo);
        if (gearMove != null) return gearMove;
        Slot slot = slots.get(index);
        if(!slot.hasItem() || !slot.mayPickup(player)) return ItemStack.EMPTY;
        ItemStack stack = slot.getItem();
        ItemStack original = stack.copy();
        if(index < VISIBLE) {
            ItemStack transfer = stack.copy();
            if(!moveItemStackTo(transfer, VISIBLE, equipment.inventoryEnd(), true)) return ItemStack.EMPTY;
            ItemStack removed = slot.remove(original.getCount() - transfer.getCount());
            slot.onTake(player, removed);
            return original;
        } else if(furnace == null || !furnace.insertInputs(stack, firstVisibleSlot())) {
            return ItemStack.EMPTY;
        }
        if(stack.isEmpty()) slot.setByPlayer(ItemStack.EMPTY);
        else slot.setChanged();
        slot.onTake(player, stack);
        return original;
    }
}
