package community.masterforge.station;

import community.masterforge.registry.ModBlockEntities;
import net.minecraft.core.BlockPos;
import net.minecraft.world.Containers;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.entity.player.StackedItemContents;
import net.minecraft.world.inventory.CraftingContainer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;

public final class CraftingStationEntity extends BlockEntity {
    final Grid grid = new Grid(this);
    long revision;

    public CraftingStationEntity(BlockPos pos, BlockState state) {
        super(ModBlockEntities.CRAFTING_STATION_ENTITY.get(), pos, state);
    }

    static final class Grid extends SimpleContainer implements CraftingContainer {
        private final CraftingStationEntity owner;

        Grid(CraftingStationEntity owner) {
            super(9);
            this.owner = owner;
        }

        @Override public int getWidth() { return 3; }
        @Override public int getHeight() { return 3; }

        @Override public void fillStackedContents(StackedItemContents contents) {
            for(int slot = 0; slot < 9; slot++) contents.accountSimpleStack(getItem(slot));
        }

        @Override public void setChanged() {
            super.setChanged();
            if(owner != null) {
                owner.revision++;
                owner.setChanged();
            }
        }
    }

    @Override protected void saveAdditional(ValueOutput out) {
        super.saveAdditional(out);
        var entries = out.childrenList("items");
        for(int slot = 0; slot < grid.getContainerSize(); slot++) {
            var stack = grid.getItem(slot);
            if(stack.isEmpty()) continue;
            var entry = entries.addChild();
            entry.putInt("slot", slot);
            entry.store("stack", ItemStack.CODEC, stack);
        }
    }

    @Override protected void loadAdditional(ValueInput in) {
        super.loadAdditional(in);
        var items = grid.getItems();
        items.clear();
        in.childrenList("items").ifPresentOrElse(entries -> {
            for(var entry : entries) {
                int slot = entry.getIntOr("slot", -1);
                if(slot < 0 || slot >= items.size() || !items.get(slot).isEmpty()) continue;
                entry.read("stack", ItemStack.CODEC).ifPresent(stack -> items.set(slot, stack));
            }
        }, () -> {
            // Older saves stored all nine slots in order, including empty stacks.
            var legacy = in.read("grid", ItemStack.OPTIONAL_CODEC.listOf()).orElse(java.util.List.of());
            for(int slot = 0; slot < Math.min(items.size(), legacy.size()); slot++)
                items.set(slot, legacy.get(slot));
        });
        grid.setChanged();
    }

    @Override public void preRemoveSideEffects(BlockPos pos, BlockState state) {
        if(level != null) Containers.dropContents(level, pos, grid);
        super.preRemoveSideEffects(pos, state);
    }
}
