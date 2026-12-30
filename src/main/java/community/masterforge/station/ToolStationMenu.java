package community.masterforge.station;

import community.masterforge.registry.ModBlocks;
import community.masterforge.registry.ModDataComponents;
import community.masterforge.registry.ModItems;
import community.masterforge.registry.ModMenus;
import community.masterforge.tool.AssemblyRecipe;
import community.masterforge.tool.RepairRecipe;
import community.masterforge.tool.ToolType;
import community.masterforge.tool.ModularArmor;
import net.minecraft.world.inventory.DataSlot;
import net.minecraft.world.Container;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ContainerLevelAccess;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.CraftingInput;
import java.util.ArrayList;

public final class ToolStationMenu extends AbstractContainerMenu {
    private final EquipmentSlots equipment;
    private final net.minecraft.world.inventory.DataSlot stationTabs = net.minecraft.world.inventory.DataSlot.standalone();
    public int stationTabs() { return stationTabs.get(); }

    private final ContainerLevelAccess access;
    private final boolean forge;
    private final boolean armorForge;
    private final SimpleContainer input;
    private boolean consuming;
    private String toolName = "";
    private static final int[][] REPAIR_POSITIONS = {{41,38},{13,25},{13,51},{69,25},{69,51},{41,61}};

    private int[][] positions() {
        if (armorForge) return new int[][] {{41,38},{15,38},{67,38},{41,61}};
        if(mode() == 0) return REPAIR_POSITIONS;
        var parts = armorMode() ? ModularArmor.item(mode() - FIRST_ARMOR_MODE).definition().parts()
            : ToolType.values()[mode() - 1].definition().parts();
        return parts.stream()
            .map(part -> new int[] {part.x(), part.y()}).toArray(int[][]::new);
    }

    public void setToolName(String value) {
        toolName = net.minecraft.util.StringUtil.filterText(value).strip();
        slotsChanged(input);
    }
    private final DataSlot mode = DataSlot.standalone();
    private final SimpleContainer result = new SimpleContainer(1);

    public ToolStationMenu(int id, Inventory inventory) { this(id, inventory, ContainerLevelAccess.NULL, false); }

    public ToolStationMenu(int id, Inventory inventory, ContainerLevelAccess access, boolean forge) {
        this(id, inventory, access, forge, false);
    }

    public ToolStationMenu(int id, Inventory inventory, ContainerLevelAccess access, boolean forge, boolean armorForge) {
        super(armorForge ? ModMenus.ARMOR_FORGE_MENU.get()
            : forge ? ModMenus.TOOL_FORGE_MENU.get() : ModMenus.TOOL_STATION_MENU.get(), id);
        this.access = access;
        this.forge = forge;
        this.armorForge = armorForge;
        input = new SimpleContainer(armorForge ? 4 : REPAIR_POSITIONS.length) {
            @Override public void setChanged() { super.setChanged(); ToolStationMenu.this.slotsChanged(this); }
        };
        addDataSlot(stationTabs);
        stationTabs.set(StationTabs.mask(access));
        addDataSlot(mode);
        var coordinates = positions();
        for(int i = 0; i < inputCount(); i++) {
            addSlot(new Slot(input, i, coordinates[i][0], coordinates[i][1]) {
                @Override public boolean isActive() { return getContainerSlot() < visibleInputCount(); }
                @Override public boolean mayPickup(Player player) { return isActive(); }
                @Override public boolean mayPlace(ItemStack stack) { return isActive(); }
            });
        }
        addSlot(new Slot(result, 0, 124, 38) {
            @Override public boolean mayPlace(ItemStack stack) { return false; }
            @Override public boolean mayPickup(Player player) { return !calculateResult().isEmpty(); }
            @Override public void onTake(Player player, ItemStack stack) {
                consuming = true;
                try {
                    for(int i = 0; i < visibleInputCount(); i++) {
                        var spent = input.removeItem(i, 1);
                        if(spent.is(net.minecraft.world.item.Items.DRAGON_BREATH) && !player.level().isClientSide()) {
                            player.getInventory().placeItemBackInInventory(net.minecraft.world.item.Items.GLASS_BOTTLE.getDefaultInstance(),
                                net.minecraft.util.Prediction.SERVER_ONLY);
                        }
                        if(stack.is(ModItems.MOMS_SPAGHETTI.get()) && spent.is(net.minecraft.world.item.Items.BEETROOT_SOUP)
                            && !player.level().isClientSide()) {
                            player.getInventory().placeItemBackInInventory(net.minecraft.world.item.Items.BOWL.getDefaultInstance(),
                                net.minecraft.util.Prediction.SERVER_ONLY);
                        }
                    }
                } finally {
                    consuming = false;
                }
                slotsChanged(input);
                super.onTake(player, stack);
            }
        });
        addStandardInventorySlots(inventory, 8, 92);
        equipment = new EquipmentSlots(inventory, getSlot(inputCount() + 1), this::addSlot);
    }

    public int mode() { return mode.get(); }
    public static final int FIRST_ARMOR_MODE = ToolType.values().length + 1;
    public static final int LAST_ARMOR_MODE = FIRST_ARMOR_MODE + 3;
    public boolean armorMode() { return mode() >= FIRST_ARMOR_MODE; }
    public static ItemStack armorIcon(int mode) {
        return mode < FIRST_ARMOR_MODE || mode > LAST_ARMOR_MODE ? ItemStack.EMPTY
            : ModularArmor.item(mode - FIRST_ARMOR_MODE).getDefaultInstance();
    }
    public int inputCount() { return input.getContainerSize(); }
    public int visibleInputCount() { return mode() == 0 ? inputCount() : armorMode() ? ModularArmor.parts(mode() - FIRST_ARMOR_MODE).size() : ToolType.values()[mode() - 1].parts().size(); }
    public boolean forge() { return forge; }
    public boolean armorForge() { return armorForge; }

    public int activeTab() { return forge ? StationTabs.TOOL_FORGE : StationTabs.TOOL_STATION; }

    public boolean supportsMode(int id) {
        if (id < 0 || id > LAST_ARMOR_MODE) return false;
        if (id == 0 || forge) return true;
        return id >= FIRST_ARMOR_MODE ? !ModularArmor.item(id - FIRST_ARMOR_MODE).definition().requiresForge()
            : !ToolType.values()[id - 1].requiresForge();
    }

    @Override public boolean clickMenuButton(Player player, int id) {
        if (armorForge) return false;
        if(id >= StationTabs.FIRST_BUTTON) {
            return stillValid(player) && StationTabs.open(access, player, id - StationTabs.FIRST_BUTTON);
        }
        if (!supportsMode(id) || !stillValid(player)) return false;
        mode.set(id);
        positionParts();
        slotsChanged(input);
        return true;
    }

    private void positionParts() {
        var coordinates = positions();
        for(int i = 0; i < inputCount(); i++) {
            getSlot(i).x = i < coordinates.length ? coordinates[i][0] : 0;
            getSlot(i).y = i < coordinates.length ? coordinates[i][1] : 0;
        }
    }

    @Override public void setData(int id, int value) {
        super.setData(id, value);
        positionParts();
    }

    private net.minecraft.network.chat.Component slotWarning;
    public net.minecraft.network.chat.Component slotWarning() { return slotWarning; }

    private ItemStack calculateResult() {
        slotWarning = null;
        var contents = new ArrayList<ItemStack>(visibleInputCount());
        for(int i = 0; i < visibleInputCount(); i++) contents.add(input.getItem(i));
        CraftingInput crafting = CraftingInput.of(contents.size(), 1, contents);
        if (armorMode()) return named(ModularArmor.assembleAtStation(crafting, mode() - FIRST_ARMOR_MODE));
        if(mode() != 0) {
            return named(AssemblyRecipe.assembleAtStation(crafting, ToolType.values()[mode() - 1]));
        }
        ItemStack shielded = applyOverslime(contents);
        if (!shielded.isEmpty()) return named(shielded);
        if (armorForge || contents.stream().anyMatch(stack -> stack.getItem() instanceof ModularArmor)) {
            var armor = ModularArmor.assemble(crafting);
            if (!armor.isEmpty()) {
                if (!armorForge && !forge && ((ModularArmor) armor.getItem()).definition().requiresForge()) return ItemStack.EMPTY;
                return named(armor);
            }
            var armorUpgrade = ModularArmor.applyArmorUpgrade(crafting, message -> slotWarning = message);
            if (!armorUpgrade.isEmpty()) return named(armorUpgrade);
            return named(ModularArmor.repair(crafting));
        }
        if (forge) {
            if (net.neoforged.fml.ModList.get().isLoaded("ae2")) {
                var routing = community.masterforge.compat.AeRouting.install(crafting);
                if (!routing.isEmpty()) return named(routing);
            }
            var battery = community.masterforge.power.PowerCell.install(crafting);
            if (!battery.isEmpty()) return named(battery);
        }
        var spaghetti = community.masterforge.gadget.MomsSpaghetti.maintain(crafting);
        if(!spaghetti.isEmpty()) return named(spaghetti);
        ItemStack embossed = community.masterforge.tool.Embossment.assemble(crafting);
        if(!embossed.isEmpty()) return named(embossed);
        ItemStack replaced = community.masterforge.tool.PartReplacement.assemble(crafting);
        if(!replaced.isEmpty()) return named(replaced);
        ItemStack upgraded = community.masterforge.tool.ToolModifiers.assemble(crafting, message -> slotWarning = message);
        return named(upgraded.isEmpty() ? new RepairRecipe().assemble(crafting) : upgraded);
    }

    private static ItemStack applyOverslime(java.util.List<ItemStack> inputs) {
        var items = inputs.stream().filter(stack -> !stack.isEmpty()).toList();
        if (items.size() != 2) return ItemStack.EMPTY;
        var tool = supportsOverslime(items.getFirst())
            ? items.getFirst() : items.getLast();
        var reagent = tool == items.getFirst() ? items.getLast() : items.getFirst();
        if (!supportsOverslime(tool)
                || !tool.has(ModDataComponents.COMPOSITION.get())
                || tool.getOrDefault(ModDataComponents.BROKEN.get(), false)
                || !reagent.is(net.minecraft.world.item.Items.SLIME_BALL)) return ItemStack.EMPTY;
        int shield = tool.getOrDefault(ModDataComponents.OVERSLIME.get(), 0);
        int capacity = community.masterforge.tool.TraitLevels.of(tool).overslimeCapacity();
        if (shield >= capacity) return ItemStack.EMPTY;
        var result = tool.copyWithCount(1);
        result.set(ModDataComponents.OVERSLIME.get(), Math.min(capacity, shield + 10));
        return result;
    }

    private static boolean supportsOverslime(ItemStack stack) {
        return stack.getItem() instanceof community.masterforge.tool.ModularTool || stack.getItem() instanceof ModularArmor;
    }

    private ItemStack named(ItemStack stack) {
        if(!stack.isEmpty() && !toolName.isEmpty()) {
            stack.set(net.minecraft.core.component.DataComponents.CUSTOM_NAME, net.minecraft.network.chat.Component.literal(toolName));
        }
        return stack;
    }

    @Override public void slotsChanged(Container container) {
        if(!consuming) {
            result.setItem(0, calculateResult());
            broadcastChanges();
        }
    }

    @Override public boolean stillValid(Player player) { return stillValid(access, player, armorForge ? ModBlocks.ARMOR_FORGE.get() : forge ? ModBlocks.TOOL_FORGE.get() : ModBlocks.TOOL_STATION.get()); }

    @Override public void removed(Player player) {
        super.removed(player);
        if(!player.level().isClientSide()) clearContainer(player, input);
    }

    @Override public ItemStack quickMoveStack(Player player, int index) {
        var gearMove = equipment.quickMove(player, getSlot(index), this::moveItemStackTo);
        if (gearMove != null) return gearMove;
        Slot slot = slots.get(index);
        if(!slot.isActive() || !slot.hasItem() || !slot.mayPickup(player)) return ItemStack.EMPTY;
        ItemStack stack = slot.getItem();
        ItemStack original = stack.copy();
        if(index == inputCount()) {
            if(!moveItemStackTo(stack, inputCount() + 1, equipment.inventoryEnd(), true)) return ItemStack.EMPTY;
        } else if(index < inputCount()) {
            if(!moveItemStackTo(stack, inputCount() + 1, equipment.inventoryEnd(), false)) return ItemStack.EMPTY;
        } else {
            boolean gear = stack.getItem() instanceof community.masterforge.tool.ModularTool || stack.getItem() instanceof ModularArmor;
            if (mode() == 0 && gear) {
                if (!moveItemStackTo(stack,0,1,false)) return ItemStack.EMPTY;
            } else if (!moveItemStackTo(stack,mode()==0 ? 1 : 0,visibleInputCount(),false)
                    && !(mode()==0 && moveItemStackTo(stack,0,1,false))) return ItemStack.EMPTY;
        }
        if(stack.getCount() == original.getCount()) return ItemStack.EMPTY;
        if(stack.isEmpty()) slot.setByPlayer(ItemStack.EMPTY); else slot.setChanged();
        // The transfer can empty the live result before its crafting remainders are computed.
        slot.onTake(player, index == inputCount() ? original : stack);
        return original;
    }

    @Override public boolean canTakeItemForPickAll(ItemStack carried, Slot slot) {
        return slot.container != result && super.canTakeItemForPickAll(carried, slot);
    }
}