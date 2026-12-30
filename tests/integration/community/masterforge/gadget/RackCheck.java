package community.masterforge.gadget;

import community.masterforge.registry.ModBlocks;
import community.masterforge.registry.ModRecipes;
import net.minecraft.world.item.crafting.SingleRecipeInput;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.ProblemReporter;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.storage.TagValueInput;
import net.minecraft.world.phys.AABB;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.transfer.item.ItemResource;
import net.neoforged.neoforge.transfer.transaction.Transaction;

public final class RackCheck {
    private RackCheck() {}

    public static void run(ServerLevel level) {
        var pos = new BlockPos(14, 151, 10);
        var state = ModBlocks.DRYING_RACK.get().defaultBlockState();
        level.setBlockAndUpdate(pos, state);
        var rack = (RackEntity)level.getBlockEntity(pos);
        var automation = level.getCapability(Capabilities.Item.BLOCK, pos, Direction.UP);
        var wetSponge = ItemResource.of(Items.WET_SPONGE);
        try(var tx = Transaction.openRoot()) {
            check(automation.insert(0, wetSponge, 4, tx) == 1, "rack input accepted more than one item");
        }
        check(rack.isEmpty(), "aborted rack transfer left a duplicate item");
        try(var tx = Transaction.openRoot()) {
            check(automation.insert(0, wetSponge, 1, tx) == 1, "rack refused wet sponge");
            check(automation.extract(0, wetSponge, 1, tx) == 0, "hopper extracted unfinished input");
            tx.commit();
        }
        check(state.getAnalogOutputSignal(level, pos, Direction.NORTH) == 0, "comparator triggered on input");
        var input = new SingleRecipeInput(Items.WET_SPONGE.getDefaultInstance());
        int ticks = level.getServer().getRecipeManager().getRecipeFor(ModRecipes.DRYING.type().get(), input, level)
            .orElseThrow().value().ticks();
        int halfway = ticks / 2;
        for(int i = 0; i < halfway; i++) RackEntity.tick(level, pos, state, rack);
        var tag = rack.saveWithoutMetadata(level.registryAccess());
        level.removeBlockEntity(pos);
        rack = new RackEntity(pos, state);
        rack.loadWithComponents(TagValueInput.create(ProblemReporter.DISCARDING, level.registryAccess(), tag));
        level.setBlockEntity(rack);
        for(int i = 0; i < ticks - halfway - 1; i++) RackEntity.tick(level, pos, state, rack);
        check(rack.displayedItem().is(Items.WET_SPONGE) && !rack.outputReady(), "reloaded rack completed before the configured time");
        RackEntity.tick(level, pos, state, rack);
        var sponge = Items.SPONGE;
        check(rack.displayedItem().is(sponge) && state.getAnalogOutputSignal(level, pos, Direction.NORTH) == 15, "reloaded rack lost progress or did not signal output");
        automation = level.getCapability(Capabilities.Item.BLOCK, pos, Direction.DOWN);
        try(var tx = Transaction.openRoot()) {
            check(automation.insert(0, wetSponge, 1, tx) == 0, "occupied rack accepted a second item");
            check(automation.extract(1, ItemResource.of(sponge), 1, tx) == 1, "hopper could not extract dry sponge");
        }
        check(rack.displayedItem().is(sponge), "aborted hopper extraction lost output");
        try(var tx = Transaction.openRoot()) {
            check(automation.extract(1, ItemResource.of(sponge), 1, tx) == 1, "second extraction failed after abort");
            tx.commit();
        }
        check(rack.isEmpty() && state.getAnalogOutputSignal(level, pos, Direction.NORTH) == 0, "completed extraction left output");
        rack.setItem(0, Items.DIAMOND.getDefaultInstance());
        check(rack.outputReady() && rack.displayedItem().is(Items.DIAMOND), "non-recipe item could not be displayed");
        level.destroyBlock(pos, true);
        var drops = level.getEntitiesOfClass(ItemEntity.class, new AABB(pos).inflate(1), item -> item.getItem().is(Items.DIAMOND));
        check(drops.size() == 1 && drops.getFirst().getItem().getCount() == 1, "breaking a rack did not drop contents exactly once");

        level.setBlockAndUpdate(pos, ModBlocks.ITEM_RACK.get().defaultBlockState());
        rack = (RackEntity)level.getBlockEntity(pos);
        rack.setItem(0, Items.BEEF.getDefaultInstance());
        check(rack.outputReady() && rack.displayedItem().is(Items.BEEF), "display-only rack started a drying recipe");
        System.out.println("RACK_CHECK_PASSED: native automation, transaction rollback, exact saved drying time, comparator and safe block drops");
    }

    private static void check(boolean condition, String message) {
        if(!condition) throw new AssertionError(message);
    }
}
