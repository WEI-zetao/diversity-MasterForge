package community.masterforge.smeltery;

import community.masterforge.registry.ModFluids;
import community.masterforge.registry.ModFluids.Metal;
import java.util.List;
import java.util.ArrayList;
import net.minecraft.world.level.storage.ValueInput;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.transfer.fluid.FluidResource;
import net.neoforged.neoforge.transfer.fluid.FluidStacksResourceHandler;
import net.neoforged.neoforge.transfer.transaction.Transaction;
import net.neoforged.neoforge.transfer.transaction.TransactionContext;

/** Stable metal slots for automation, independently ordered layers for the controller and drains. */
final class SmelteryLiquids extends FluidStacksResourceHandler {
    private static final Metal[] MATERIALS = Metal.values();
    private final SmelteryEntity owner;
    private final List<Metal> liquidOrder = new ArrayList<>();

    SmelteryLiquids(SmelteryEntity owner) {
        super(MATERIALS.length, 0);
        this.owner = owner;
    }

    @Override protected int getCapacity(int index, FluidResource resource) {
        return getAmountAsInt(index) + owner.transferSpace();
    }

    @Override public long getCapacityAsLong(int index, FluidResource resource) {
        return isValid(index, resource) ? getCapacity(index, resource) : 0;
    }

    @Override public boolean isValid(int index, FluidResource resource) {
        return !owner.isRemoved() && owner.center() != null && (resource.isEmpty() || ModFluids.resource(MATERIALS[index]).equals(resource));
    }

    @Override public int extract(int index, FluidResource resource, int volume, TransactionContext transaction) {
        return isValid(index, resource) ? super.extract(index, resource, volume, transaction) : 0;
    }

    void restore(Metal metal, int volume) {
        stacks.set(metal.ordinal(), volume == 0 ? FluidStack.EMPTY : ModFluids.resource(metal).toStack(volume));
        updateLayer(metal);
    }

    @Override protected void onContentsChanged(int index, FluidStack previous) {
        updateLayer(MATERIALS[index]);
        owner.synchronize();
    }

    void load(ValueInput in, int maxVolume) {
        liquidOrder.clear();
        for(int index = 0; index < MATERIALS.length; index++) stacks.set(index, FluidStack.EMPTY);
        long space = maxVolume;
        var saved = in.read("liquids", FluidStack.CODEC.listOf());
        if(saved.isEmpty()) {
            for(Metal metal : MATERIALS) {
                int units = Math.clamp(in.getIntOr(metal.id(), 0), 0, SmelteryEntity.CAPACITY * SmelteryMenu.MAX_INPUT);
                int remainder = Math.clamp(in.getIntOr(metal.id() + "_remainder", 0), 0, ModFluids.INGOT - 1);
                int volume = (int)Math.min(space, (long)units * ModFluids.INGOT + remainder);
                if(volume > 0) restore(metal, volume);
                space -= volume;
            }
        }
        for(var stack : saved.orElse(List.of())) {
            Metal metal = ModFluids.metal(stack.getFluid());
            if(metal == null || amountMb(metal) != 0 || space <= 0) continue;
            int volume = (int)Math.min(space, stack.getAmount());
            restore(metal, volume);
            space -= volume;
        }
        Metal preferred = Metal.read(in.getStringOr("selected", ""));
        if(preferred != null && liquidOrder.remove(preferred)) liquidOrder.addFirst(preferred);
    }

    public Metal selected() {
        return liquidOrder.isEmpty() ? Metal.IRON : liquidOrder.getFirst();
    }

    Metal layer(int index) {
        return index >= 0 && index < liquidOrder.size() ? liquidOrder.get(index) : null;
    }

    private void updateLayer(Metal material) {
        if(amountMb(material) == 0) liquidOrder.remove(material);
        else if(!liquidOrder.contains(material)) liquidOrder.add(material);
    }

    public int amountMb(Metal metal) { return getAmountAsInt(metal.ordinal()); }

    // Transactions must see uncommitted inserts and extracts when checking shared capacity.
    public int totalMb() {
        int amount = 0;
        for(int slot = 0; slot < size(); slot++) amount += getAmountAsInt(slot);
        return amount;
    }

    // Accept only a complete permutation of the fluids still present in this controller.
    boolean reorder(List<Integer> order) {
        if(order.size() != liquidOrder.size()) return false;
        var next = new ArrayList<Metal>(order.size());
        for(int id : order) {
            if(id < 0 || id >= MATERIALS.length) return false;
            Metal metal = MATERIALS[id];
            if(!liquidOrder.contains(metal) || next.contains(metal)) return false;
            next.add(metal);
        }
        if(next.equals(liquidOrder)) return false;
        liquidOrder.clear();
        liquidOrder.addAll(next);
        owner.synchronize();
        return true;
    }

    void select(Metal metal) {
        if(metal != selected() && liquidOrder.remove(metal)) {
            liquidOrder.addFirst(metal);
            owner.synchronize();
        }
    }

    void cycleMetal() {
        if(liquidOrder.size() > 1) {
            liquidOrder.addLast(liquidOrder.removeFirst());
            owner.synchronize();
        }
    }

    boolean drainVolume(Metal metal, int volume) {
        if(volume <= 0 || amountMb(metal) < volume) return false;
        try(var transaction = Transaction.openRoot()) {
            if(extract(metal.ordinal(), ModFluids.resource(metal), volume, transaction) != volume) return false;
            transaction.commit();
        }
        return true;
    }

    public List<FluidStack> visibleFluids() {
        return liquidOrder.stream().map(metal -> ModFluids.resource(metal).toStack(amountMb(metal))).toList();
    }

}
