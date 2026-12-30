package community.masterforge.station;

import java.util.List;
import java.util.function.Function;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.ArmorSlot;
import net.minecraft.world.inventory.InventoryMenu;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import org.jspecify.annotations.Nullable;

/** Appended after all original menu slots so existing recipe and storage indices stay stable. */
public final class EquipmentSlots {
    private static final List<EquipmentSlot> ORDER = List.of(EquipmentSlot.HEAD, EquipmentSlot.CHEST,
        EquipmentSlot.LEGS, EquipmentSlot.FEET, EquipmentSlot.OFFHAND);
    private static final List<Identifier> ICONS = List.of(InventoryMenu.EMPTY_ARMOR_SLOT_HELMET,
        InventoryMenu.EMPTY_ARMOR_SLOT_CHESTPLATE, InventoryMenu.EMPTY_ARMOR_SLOT_LEGGINGS, InventoryMenu.EMPTY_ARMOR_SLOT_BOOTS);
    public static final int COUNT = ORDER.size();
    public static final int HEIGHT = 22;
    public static final int ROW_X = 42;
    private final int inventoryStart;
    private final Slot[] gear = new Slot[COUNT];

    public EquipmentSlots(Inventory inventory, Slot firstInventorySlot, Function<Slot, Slot> add) {
        inventoryStart = firstInventorySlot.index;
        int x = firstInventorySlot.x - 8 + ROW_X;
        int y = firstInventorySlot.y + 80;
        for (int i = 0; i < ICONS.size(); i++) {
            var type = ORDER.get(i);
            gear[i] = add.apply(new ArmorSlot(inventory, inventory.player, type,
                type.getIndex(Inventory.INVENTORY_SIZE), x + 18 * i, y, ICONS.get(i)));
        }
        gear[4] = add.apply(new Slot(inventory, Inventory.SLOT_OFFHAND, x + 76, y) {
            @Override public Identifier getNoItemIcon() { return InventoryMenu.EMPTY_ARMOR_SLOT_SHIELD; }
            @Override public void setByPlayer(ItemStack stack, ItemStack previous) {
                inventory.player.onEquipItem(EquipmentSlot.OFFHAND, previous, stack);
                super.setByPlayer(stack, previous);
            }
        });
    }

    public int inventoryEnd() { return inventoryStart + Inventory.INVENTORY_SIZE; }

    @FunctionalInterface
    public interface Move {
        boolean transfer(ItemStack stack, int start, int end, boolean backwards);
    }

    /** Null delegates an ordinary inventory or machine transfer back to the owning menu. */
    public @Nullable ItemStack quickMove(Player player, Slot source, Move move) {
        int start, end;
        if (source.index >= gear[0].index && source.index <= gear[COUNT - 1].index) {
            start = inventoryStart;
            end = inventoryEnd();
        } else {
            if (source.index < inventoryStart || source.index >= inventoryEnd() || !source.hasItem()) return null;
            int target = ORDER.indexOf(player.getEquipmentSlotForItem(source.getItem()));
            if (target < 0 || gear[target].hasItem() || !gear[target].isActive()
                    || !gear[target].mayPlace(source.getItem())) return null;
            start = gear[target].index;
            end = start + 1;
        }
        if (!source.isActive() || !source.hasItem() || !source.mayPickup(player)) return ItemStack.EMPTY;
        var original = source.getItem();
        var remainder = original.copy();
        if (!move.transfer(remainder, start, end, false)) return ItemStack.EMPTY;
        source.setByPlayer(remainder.isEmpty() ? ItemStack.EMPTY : remainder, original);
        source.onTake(player, original.copyWithCount(original.getCount() - remainder.getCount()));
        return original;
    }
}
