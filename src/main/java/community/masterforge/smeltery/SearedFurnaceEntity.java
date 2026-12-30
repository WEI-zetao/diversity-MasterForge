package community.masterforge.smeltery;

import community.masterforge.registry.ModBlockEntities;
import java.util.BitSet;
import java.util.stream.IntStream;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.Containers;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.WorldlyContainer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.RecipeManager;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.item.crafting.SingleRecipeInput;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.neoforged.neoforge.transfer.item.WorldlyContainerWrapper;
import net.neoforged.neoforge.transfer.transaction.RootCommitJournal;
import net.neoforged.neoforge.transfer.transaction.TransactionContext;

public final class SearedFurnaceEntity extends BlockEntity {
    static final int BURN_PULSES = 100;
    private static final int HEAT_PER_PULSE = 10;
    private static final int HEAT_SCALE = 8;
    private static final int MAX_SAVED_HEAT = 50 * 99 * HEAT_SCALE;
    private final int[] heat = new int[ClosedFoundryStructure.MAX_SLOTS];
    private final int[] heatingCount = new int[ClosedFoundryStructure.MAX_SLOTS];
    private final BitSet occupied = new BitSet();
    private final BitSet cooked = new BitSet();
    private final RecipeManager.CachedCheck<SingleRecipeInput, net.minecraft.world.item.crafting.SmeltingRecipe> recipes =
        RecipeManager.createCheck(RecipeType.SMELTING);
    private final FurnaceInventory inventory = new FurnaceInventory();
    private final WorldlyContainerWrapper items = new WorldlyContainerWrapper(inventory, Direction.UP);
    private ClosedFoundryStructure.Check check;
    private long nextInspection;
    private int burn;
    private int burnLength = BURN_PULSES;

    public SearedFurnaceEntity(BlockPos pos, BlockState state) {
        super(ModBlockEntities.SEARED_FURNACE_ENTITY.get(), pos, state);
    }

    private final class FurnaceInventory extends SimpleContainer implements WorldlyContainer {
        private int[] exposed = new int[0];

        FurnaceInventory() { super(ClosedFoundryStructure.MAX_SLOTS); }

        @Override public int[] getSlotsForFace(Direction side) {
            int count = isRemoved() ? 0 : Math.max(capacity(), occupied.length());
            if(exposed.length != count) exposed = IntStream.range(0, count).toArray();
            return exposed;
        }

        @Override public boolean canPlaceItem(int slot, ItemStack stack) {
            return !isRemoved() && slot < capacity() && !cooked.get(slot) && !result(stack).isEmpty();
        }

        @Override public boolean canPlaceItemThroughFace(int slot, ItemStack stack, Direction side) {
            return canPlaceItem(slot, stack);
        }

        @Override public boolean canTakeItemThroughFace(int slot, ItemStack stack, Direction side) {
            return !isRemoved() && cooked.get(slot);
        }

        @Override public void onTransfer(int slot, int amount, TransactionContext transaction) {
            new RootCommitJournal(() -> {
                boolean empty = getItem(slot).isEmpty();
                occupied.set(slot, !empty);
                heat[slot] = 0;
                if(empty) cooked.clear(slot);
            }).updateSnapshots(transaction);
        }

        @Override public void setItem(int slot, ItemStack stack) {
            if(!ItemStack.matches(getItem(slot), stack)) {
                heat[slot] = 0;
                cooked.clear(slot);
            }
            super.setItem(slot, stack);
            occupied.set(slot, !stack.isEmpty());
        }

        @Override public ItemStack removeItem(int slot, int amount) {
            var taken = super.removeItem(slot, amount);
            if(!taken.isEmpty()) {
                heat[slot] = 0;
                occupied.set(slot, !getItem(slot).isEmpty());
                if(getItem(slot).isEmpty()) cooked.clear(slot);
            }
            return taken;
        }

        @Override public ItemStack removeItemNoUpdate(int slot) {
            var removed = super.removeItemNoUpdate(slot);
            occupied.clear(slot);
            cooked.clear(slot);
            heat[slot] = 0;
            return removed;
        }

        @Override public void setChanged() {
            super.setChanged();
            SearedFurnaceEntity.this.setChanged();
        }
    }

    SimpleContainer inventory() { return inventory; }
    public WorldlyContainerWrapper items() { return items; }
    ClosedFoundryStructure.Check structureCheck() { return check; }
    int extent() { return Math.max(capacity(), occupied.length()); }
    int capacity() { return check == null || check.structure() == null ? 0 : check.structure().slots(); }
    int burnLength() { return burnLength; }
    int burnRemaining() { return burn; }
    boolean ready(int slot) { return cooked.get(slot); }
    boolean mayPlace(int slot, ItemStack stack) { return inventory.canPlaceItem(slot, stack); }

    int progress(int slot) {
        if(cooked.get(slot)) return 1000;
        var stack = inventory.getItem(slot);
        if(stack.isEmpty() || heat[slot] == 0) return 0;
        return Math.min(999, heat[slot] * 1000 / requiredHeat(stack, result(stack)));
    }

    int lavaAmount() {
        if(check == null || check.structure() == null || level == null) return 0;
        int total = 0;
        for(var pos : check.structure().tanks()) {
            if(level.getBlockEntity(pos) instanceof SearedTankEntity tank) total += tank.amount();
        }
        return total;
    }

    int lavaCapacity() { return capacity() == 0 ? 0 : check.structure().tanks().size() * SearedTankEntity.CAPACITY; }

    void refreshStructure(ServerLevel world) {
        check = ClosedFoundryStructure.inspect(world, worldPosition, ClosedFoundryStructure.Layout.FURNACE);
    }

    void tick(ServerLevel world) {
        long now = world.getGameTime();
        if(check == null || now >= nextInspection) {
            refreshStructure(world);
            nextInspection = now + 10;
        }
        if(capacity() == 0) {
            updateLit(world, false);
            return;
        }
        if(now % 20 == 0) clearHostiles(world);
        if(now % 4 == 0) heatBatch(world);
    }

    void heatBatch(ServerLevel world) {
        boolean heated = false;
        int capacity = capacity();
        for(int slot = occupied.nextSetBit(0); slot >= 0 && slot < capacity; slot = occupied.nextSetBit(slot + 1)) {
            if(cooked.get(slot)) continue;
            var stack = inventory.getItem(slot);
            var result = result(stack);
            if(heatingCount[slot] != stack.getCount()) {
                heat[slot] = 0;
                heatingCount[slot] = stack.getCount();
            }
            int yield = stack.getCount() * result.getCount();
            if(yield == 0 || yield > result.getMaxStackSize()) continue;
            if(burn == 0 && !startBurn(world)) break;
            heated = true;
            heat[slot] += HEAT_PER_PULSE;
            if(heat[slot] >= requiredHeat(stack, result)) {
                inventory.setItem(slot, result.copyWithCount(yield));
                cooked.set(slot);
            }
        }
        if(heated) {
            burn--;
            setChanged();
        }
        updateLit(world, heated);
    }

    private void clearHostiles(ServerLevel world) {
        var structure = check.structure();
        BlockPos min = structure.interior();
        var chamber = new net.minecraft.world.phys.AABB(min.getX(), min.getY(), min.getZ(),
            min.getX() + structure.width(), min.getY() + structure.height(), min.getZ() + structure.depth());
        for(var mob : world.getEntitiesOfClass(net.minecraft.world.entity.monster.Monster.class, chamber,
                entity -> entity.isAlive() && chamber.contains(entity.position()))) {
            mob.discard();
        }
    }

    private boolean startBurn(ServerLevel world) {
        if (community.masterforge.power.PowerCell.power(world, worldPosition, 2400, false)) {
            burn = burnLength = BURN_PULSES;
            return true;
        }
        for(BlockPos pos : check.structure().tanks()) {
            if(!(world.getBlockEntity(pos) instanceof SearedTankEntity tank)) continue;
            var fuel = tank.fuel();
            if(fuel != null && tank.burn(fuel.amount())) {
                burn = burnLength = Math.ceilDiv(fuel.duration(), 4);
                return true;
            }
        }
        return false;
    }

    private void updateLit(ServerLevel world, boolean lit) {
        BlockState state = getBlockState();
        if(state.getValue(BlockStateProperties.LIT) != lit) {
            world.setBlock(worldPosition, state.setValue(BlockStateProperties.LIT, lit), 3);
        }
    }

    private ItemStack result(ItemStack stack) {
        if(stack.isEmpty() || !(level instanceof ServerLevel server)) return ItemStack.EMPTY;
        var input = new SingleRecipeInput(stack);
        return recipes.getRecipeFor(input, server).map(recipe -> recipe.value().assemble(input)).orElse(ItemStack.EMPTY);
    }

    private static int requiredHeat(ItemStack stack, ItemStack result) {
        return Math.max(1, stack.getCount() * (result.has(net.minecraft.core.component.DataComponents.FOOD) ? 40 : 50) * HEAT_SCALE);
    }

    @Override protected void saveAdditional(ValueOutput out) {
        super.saveAdditional(out);
        out.putInt("burn", burn);
        out.putInt("burn_length", burnLength);
        out.putInt("heat_scale", HEAT_SCALE);
        var entries = out.childrenList("items");
        for(int slot = occupied.nextSetBit(0); slot >= 0; slot = occupied.nextSetBit(slot + 1)) {
            var stack = inventory.getItem(slot);
            if(stack.isEmpty()) continue;
            var entry = entries.addChild();
            entry.putInt("slot", slot);
            entry.store("stack", ItemStack.CODEC, stack);
            entry.putInt("heat", heatingCount[slot] == stack.getCount() ? heat[slot] : 0);
            entry.putBoolean("cooked", cooked.get(slot));
        }
    }

    @Override protected void loadAdditional(ValueInput in) {
        super.loadAdditional(in);
        for(int slot = occupied.nextSetBit(0); slot >= 0; slot = occupied.nextSetBit(slot + 1)) {
            inventory.removeItemNoUpdate(slot);
        }
        burnLength = Math.clamp(in.getIntOr("burn_length", BURN_PULSES), 1, SmelteryFuel.MAX_DURATION / 4);
        burn = Math.clamp(in.getIntOr("burn", 0), 0, burnLength);
        int savedHeatScale = in.getIntOr("heat_scale", 1) == HEAT_SCALE ? HEAT_SCALE : 1;
        for(var entry : in.childrenListOrEmpty("items")) {
            int slot = entry.getIntOr("slot", -1);
            if(slot < 0 || slot >= inventory.getContainerSize()) continue;
            var stack = entry.read("stack", ItemStack.CODEC).orElse(ItemStack.EMPTY);
            if(stack.isEmpty()) continue;
            inventory.setItem(slot, stack);
            heatingCount[slot] = stack.getCount();
            heat[slot] = Math.clamp(entry.getIntOr("heat", 0), 0, MAX_SAVED_HEAT * savedHeatScale / HEAT_SCALE)
                * HEAT_SCALE / savedHeatScale;
            cooked.set(slot, entry.getBooleanOr("cooked", false));
        }
    }

    @Override public void preRemoveSideEffects(BlockPos pos, BlockState state) {
        if(level != null) Containers.dropContents(level, pos, inventory);
        super.preRemoveSideEffects(pos, state);
    }
}
