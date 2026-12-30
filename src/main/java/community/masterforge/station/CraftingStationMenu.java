package community.masterforge.station;

import community.masterforge.registry.ModBlocks;
import community.masterforge.registry.ModMenus;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.Container;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ContainerInput;
import net.minecraft.world.inventory.ContainerLevelAccess;
import net.minecraft.world.inventory.DataSlot;
import net.minecraft.world.inventory.ResultContainer;
import net.minecraft.world.inventory.ResultSlot;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.RecipeMap;
import net.minecraft.world.item.crafting.RecipeType;

public final class CraftingStationMenu extends AbstractContainerMenu {
    private final EquipmentSlots equipment;
    public static final int GRID_START = 1;
    public static final int PLAYER_START = 10;
    private static final int PLAYER_END = 46;
    private final Player owner;
    private final CraftingStationEntity station;
    private final CraftingStationEntity.Grid grid;
    private final ResultContainer result = new ResultContainer();
    private final Container chest;
    private final ContainerLevelAccess access;
    private final DataSlot tabs = DataSlot.standalone();
    private long revision = -1;
    private RecipeMap lastRecipes;

    public CraftingStationMenu(int id, Inventory inventory, RegistryFriendlyByteBuf buffer) {
        this(id, inventory, null, new SimpleContainer(Math.clamp(buffer.readVarInt(), 0, 54)), ContainerLevelAccess.NULL);
    }

    CraftingStationMenu(int id, Inventory inventory, CraftingStationEntity station, Container chest,
            ContainerLevelAccess access) {
        super(ModMenus.CRAFTING_STATION_MENU.get(), id);
        this.owner = inventory.player;
        this.station = station;
        this.grid = station == null ? new CraftingStationEntity.Grid(null) : station.grid;
        this.chest = chest == null ? new SimpleContainer(0) : chest;
        this.access = access;
        int offset = mainX();
        addSlot(new ResultSlot(owner, grid, result, 0, offset + 124, 35));
        for(int i = 0; i < 9; i++) addSlot(new Slot(grid, i, offset + 30 + i % 3 * 18, 17 + i / 3 * 18));
        addStandardInventorySlots(inventory, offset + 8, 84);
        for(int i = 0; i < chestSlots(); i++) addSlot(new Slot(this.chest, i, 8 + i % 9 * 18, 18 + i / 9 * 18));
        equipment = new EquipmentSlots(inventory, getSlot(PLAYER_START), this::addSlot);
        addDataSlot(tabs);
        tabs.set(StationTabs.mask(access));
        refresh();
    }

    public int chestSlots() { return chest.getContainerSize(); }
    public int mainX() { return chestSlots() > 0 ? 176 : 0; }
    public int stationTabs() { return tabs.get(); }

    @Override public boolean clickMenuButton(Player player, int id) {
        return stillValid(player) && StationTabs.open(access, player, id - StationTabs.FIRST_BUTTON);
    }

    @Override public boolean stillValid(Player player) {
        return stillValid(access, player, ModBlocks.CRAFTING_STATION.get()) && chest.stillValid(player);
    }

    private boolean refresh() {
        if(station == null || !(owner instanceof ServerPlayer player) || !(player.level() instanceof ServerLevel level)) return false;
        var recipes = level.recipeAccess().recipeMap();
        if(revision == station.revision && recipes == lastRecipes) return false;
        revision = station.revision;
        lastRecipes = recipes;
        var input = grid.asCraftInput();
        var recipe = level.recipeAccess().getRecipeFor(RecipeType.CRAFTING, input, level);
        ItemStack output = ItemStack.EMPTY;
        if(recipe.isPresent() && result.setRecipeUsed(player, recipe.get())) {
            var item = recipe.get().value().assemble(input);
            if(item.isItemEnabled(level.enabledFeatures())) output = item;
        }
        result.setItem(0, output);
        return true;
    }

    @Override public void broadcastChanges() {
        refresh();
        super.broadcastChanges();
    }

    @Override public void clicked(int slot, int button, ContainerInput type, Player player) {
        if(slot == 0 && refresh()) {
            broadcastChanges();
            return;
        }
        super.clicked(slot, button, type, player);
        refresh();
    }

    @Override public boolean canTakeItemForPickAll(ItemStack carried, Slot target) {
        return target.container != result && super.canTakeItemForPickAll(carried, target);
    }

    @Override public ItemStack quickMoveStack(Player player, int index) {
        var gearMove = equipment.quickMove(player, getSlot(index), this::moveItemStackTo);
        if (gearMove != null) return gearMove;
        refresh();
        var slot = slots.get(index);
        if(!slot.hasItem() || !slot.mayPickup(player)) return ItemStack.EMPTY;
        ItemStack stack = slot.getItem();
        ItemStack original = stack.copy();
        if(index < PLAYER_START || index >= PLAYER_END) {
            if(!moveItemStackTo(stack, PLAYER_START, PLAYER_END, index == 0)) return ItemStack.EMPTY;
            if(index == 0) slot.onQuickCraft(stack, original);
        } else if(!moveItemStackTo(stack, GRID_START, PLAYER_START, false)) {
            int hotbar = PLAYER_END - 9;
            if(!moveItemStackTo(stack, index < hotbar ? hotbar : PLAYER_START, index < hotbar ? PLAYER_END : hotbar, false)) {
                return ItemStack.EMPTY;
            }
        }
        if(stack.isEmpty()) slot.setByPlayer(ItemStack.EMPTY);
        else slot.setChanged();
        if(stack.getCount() == original.getCount()) return ItemStack.EMPTY;
        slot.onTake(player, stack);
        if(index == 0 && !stack.isEmpty()) player.drop(stack, false, net.minecraft.util.Prediction.PREDICTED);
        refresh();
        return original;
    }
}
