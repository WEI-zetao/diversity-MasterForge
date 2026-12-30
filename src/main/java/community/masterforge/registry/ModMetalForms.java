package community.masterforge.registry;

import community.masterforge.registry.ModFluids.Metal;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.world.item.Item;
import net.neoforged.neoforge.registries.DeferredItem;
import net.neoforged.neoforge.registries.DeferredRegister;

final class ModMetalForms {
    static List<DeferredItem<Item>> register(DeferredRegister.Items registry) {
        var items = new ArrayList<DeferredItem<Item>>();
        for(var metal : Metal.values()) {
            if (metal == Metal.IRON || metal == Metal.GOLD || metal == Metal.COPPER) continue;
            if(!metal.canForge() && metal != Metal.ENERGIZED_ELECTRUM) continue;
            items.add(registry.registerSimpleItem(metal.id() + "_plate"));
            items.add(registry.registerSimpleItem(metal.id() + "_gear"));
            switch(metal) {
                case PIGIRON, KNIGHTSLIME, ALUBRASS ->
                    items.add(registry.registerSimpleItem(metal.id() + "_nugget"));
                default -> { }
            }
        }
        return List.copyOf(items);
    }
}
