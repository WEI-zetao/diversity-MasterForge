package community.masterforge.parts;

import community.masterforge.station.EquipmentSlots;
import community.masterforge.registry.ModBlocks;
import community.masterforge.registry.ModItems;
import community.masterforge.registry.ModMenus;
import community.masterforge.registry.ModParts;
import community.masterforge.station.StationTabs;
import community.masterforge.tool.ToolPartItem.Kind;
import net.minecraft.core.Direction;
import net.minecraft.world.Container;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ContainerLevelAccess;
import net.minecraft.world.inventory.DataSlot;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;

public final class PartTableMenu extends AbstractContainerMenu {
    private final EquipmentSlots equipment;
    public final boolean stencil;
    private final net.minecraft.world.inventory.DataSlot stationTabs = net.minecraft.world.inventory.DataSlot.standalone();
    public int stationTabs() { return stationTabs.get(); }

    private final ContainerLevelAccess access;
    private final Player owner;
    private final DataSlot availablePatterns = DataSlot.standalone();
    private final DataSlot selection = DataSlot.standalone();
    private final SimpleContainer output = new SimpleContainer(1);
    private final SimpleContainer input;
    private final boolean persistent;
    private final SimpleContainer temporary = new SimpleContainer(2) {
        @Override public void setChanged() {
            super.setChanged();
            slotsChanged(this);
        }
    };
    private final int resultIndex;

    public PartTableMenu(int id, Inventory inventory, ContainerLevelAccess access, boolean stencil) {
        super(stencil ? ModMenus.STENCIL_MENU.get() : ModMenus.PART_BUILDER_MENU.get(), id);
        this.access = access;
        addDataSlot(stationTabs);
        stationTabs.set(StationTabs.mask(access));
        this.owner = inventory.player;
        this.stencil = stencil;
        input = stencil ? access.evaluate((level,pos) -> level.getBlockEntity(pos) instanceof StencilTableBlock.Storage storage
                ? storage.blanks : temporary, temporary) : temporary;
        persistent = input != temporary;
        resultIndex = stencil ? 1 : 2;
        addDataSlot(selection);
        addDataSlot(availablePatterns);
        selection.set(-1);
        addSlot(new Slot(input, 0, stencil ? 48 : 26, 25) {
            @Override public boolean mayPlace(ItemStack stack) {
                return stencil ? canShapePattern(stack) : canChooseWith(stack) || stack.getItem() instanceof PatternItem;
            }
        });
        if(!stencil) addSlot(new Slot(input, 1, 48, 25) {
            @Override public boolean mayPlace(ItemStack stack) { return PartProduction.stock(owner.level().registryAccess(), stack) != null; }
        });
        addSlot(new Slot(output, 0, 106, 25) {
            @Override public boolean mayPlace(ItemStack stack) { return false; }
            @Override public boolean mayPickup(Player player) {
                ItemStack expected = preview();
                return !expected.isEmpty() && ItemStack.isSameItemSameComponents(getItem(), expected);
            }

            @Override public void onTake(Player player, ItemStack stack) {
                if(stencil) {
                    input.removeItem(0, 1);
                } else {
                    Kind kind = activePattern();
                    PartProduction.Cut cut = kind == null ? null : PartProduction.cut(owner.level().registryAccess(), kind, input.getItem(1));
                    if(cut != null) {
                        if(hasBlankPattern()) input.removeItem(0, 1);
                        input.removeItem(1, cut.consumed());
                        if(cut.offcuts() > 0 && !player.level().isClientSide()) {
                            player.getInventory().placeItemBackInInventory(cut.offcutStack(), net.minecraft.util.Prediction.SERVER_ONLY);
                        }
                    }
                }
                super.onTake(player, stack);
            }
        });
        addStandardInventorySlots(inventory, 8, 84);
        equipment = new EquipmentSlots(inventory, getSlot(resultIndex + 1), this::addSlot);
        refreshAdjacentPatterns();
    }

    private static boolean canChooseWith(ItemStack stack) { return stack.is(ModItems.BLANK_PATTERN.get()); }

    public static boolean canShapePattern(ItemStack stack) {
        return canChooseWith(stack)
            || stack.getItem() instanceof PatternItem && community.masterforge.CommunityConfig.REUSE_STENCIL.get();
    }

    public boolean hasBlankPattern() { return canChooseWith(input.getItem(0)); }

    public int selection() { return selection.get(); }

    public boolean hasStoredPattern(Kind kind) {
        return (availablePatterns.get() & (1 << kind.ordinal())) != 0;
    }

    public Kind activePattern() {
        if(input.getItem(0).getItem() instanceof PatternItem pattern) return pattern.kind;
        int index = selection.get();
        if(stencil || index < 0) return null;
        Kind kind = Kind.values()[index];
        return hasBlankPattern() || hasStoredPattern(kind) ? kind : null;
    }

    @Override public boolean clickMenuButton(Player player, int id) {
        if(!stillValid(player)) return false;
        if(id >= StationTabs.FIRST_BUTTON) {
            return StationTabs.open(access, player, id - StationTabs.FIRST_BUTTON);
        }
        if(id < 0 || id >= Kind.values().length) return false;
        if(!stencil) {
            refreshAdjacentPatterns();
            if(!hasBlankPattern() && (!hasStoredPattern(Kind.values()[id]) || !input.getItem(0).isEmpty())) return false;
        }
        selection.set(id);
        slotsChanged(input);
        return true;
    }

    private void refreshAdjacentPatterns() {
        availablePatterns.set(findAdjacentPatterns());
    }

    private int findAdjacentPatterns() {
        if(stencil) return 0;
        return access.evaluate((level, pos) -> {
            int mask = 0;
            for(Direction direction : Direction.Plane.HORIZONTAL) {
                if(level.getBlockEntity(pos.relative(direction)) instanceof PartStorageEntity storage && storage.storesPatterns()
                    && storage.canOpen(owner)) {
                    for(int slot = 0; slot < storage.getContainerSize(); slot++) {
                        if(storage.getItem(slot).getItem() instanceof PatternItem pattern) mask |= 1 << pattern.kind.ordinal();
                    }
                }
            }
            return mask;
        }, availablePatterns.get());
    }

    private ItemStack preview() {
        if(stencil) {
            int index = selection.get();
            return index >= 0 && canShapePattern(input.getItem(0))
                ? ModParts.pattern(Kind.values()[index]) : ItemStack.EMPTY;
        }
        Kind kind = activePattern();
        if(kind == null || (input.getItem(0).isEmpty() && (findAdjacentPatterns() & (1 << kind.ordinal())) == 0)) {
            return ItemStack.EMPTY;
        }
        PartProduction.Cut cut = PartProduction.cut(owner.level().registryAccess(), kind, input.getItem(1));
        return cut == null ? ItemStack.EMPTY : cut.part();
    }

    @Override public void slotsChanged(Container container) {
        refreshAdjacentPatterns();
        output.setItem(0, preview());
        super.broadcastChanges();
    }

    @Override public void broadcastChanges() {
        int mask = findAdjacentPatterns();
        if(persistent || mask != availablePatterns.get()) {
            availablePatterns.set(mask);
            output.setItem(0, preview());
        }
        super.broadcastChanges();
    }

    @Override public boolean stillValid(Player player) {
        return stillValid(access, player, stencil ? ModBlocks.STENCIL_TABLE.get() : ModBlocks.PART_BUILDER.get());
    }

    @Override public void removed(Player player) {
        super.removed(player);
        if(!persistent && !player.level().isClientSide()) clearContainer(player, input);
    }

    @Override public ItemStack quickMoveStack(Player player, int index) {
        var gearMove = equipment.quickMove(player, getSlot(index), this::moveItemStackTo);
        if (gearMove != null) return gearMove;
        Slot slot = slots.get(index);
        if(!slot.hasItem() || !slot.mayPickup(player)) return ItemStack.EMPTY;
        ItemStack stack = slot.getItem();
        ItemStack original = stack.copy();
        if(index <= resultIndex) {
            if(!moveItemStackTo(stack, resultIndex + 1, equipment.inventoryEnd(), index == resultIndex)) return ItemStack.EMPTY;
        } else {
            boolean moved = slots.getFirst().mayPlace(stack) && moveItemStackTo(stack, 0, 1, false);
            if(!moved && !stencil && slots.get(1).mayPlace(stack)) {
                moved = moveItemStackTo(stack, 1, 2, false);
            }
            if(!moved) return ItemStack.EMPTY;
        }
        if(stack.getCount() == original.getCount()) return ItemStack.EMPTY;
        if(stack.isEmpty()) slot.setByPlayer(ItemStack.EMPTY);
        else slot.setChanged();
        slot.onTake(player, stack);
        return original;
    }

    @Override public boolean canTakeItemForPickAll(ItemStack carried, Slot slot) {
        return slot.container != output && super.canTakeItemForPickAll(carried, slot);
    }
}
