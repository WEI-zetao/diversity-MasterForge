package community.masterforge.parts;

import community.masterforge.registry.ModFluids;
import community.masterforge.registry.ModParts;
import community.masterforge.tool.Material;
import community.masterforge.tool.ToolPartItem.Kind;
import community.masterforge.tool.ToolPartItem;
import net.minecraft.tags.ItemTags;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

public final class PartProduction {
    public static final int UNITS_PER_MATERIAL = 4;
    public static final int UNITS_PER_SHARD = 2;

    public record Stock(Material material, int units) {}
    public record Cut(ItemStack part, int consumed, int offcuts) {
        public ItemStack offcutStack() {
            return offcuts == 0 ? ItemStack.EMPTY
                : ModParts.part(ToolPartItem.materialOf(part, ((ToolPartItem) part.getItem()).material), Kind.SHARD).copyWithCount(offcuts);
        }
    }

    private PartProduction() {}

    public static int costUnits(Kind kind) {
        return UNITS_PER_SHARD * switch(kind) {
            case BOW_GRIP, HANDLE, BINDING, CROSS_GUARD, BOWSTRING, KNIFE_BLADE, ARMOR_TRIM -> 2;
            case HEAD, AXE_HEAD, SHOVEL_HEAD, SMALL_BLADE, REPAIR_KIT, KAMA_HEAD, ARROW_SHAFT, FLETCHING, ARROW_HEAD -> 4;
            case TOUGH_HANDLE, TOUGH_BINDING, SIGN_HEAD, PAN_HEAD, BOW_LIMB, ARMOR_PLATING -> 6;
            case HAMMER_HEAD, EXCAVATOR_HEAD, LARGE_PLATE, BROAD_AXE_HEAD, LARGE_BLADE -> 16;
            case HELMET_CORE, BOOTS_CORE -> 8;
            case CHESTPLATE_CORE -> 12;
            case LEGGINGS_CORE -> 10;
            case SHARD -> 1;
        };
    }

    public static int castingVolume(Kind kind) {
        return costUnits(kind) * ModFluids.INGOT / UNITS_PER_MATERIAL;
    }

    public static Stock stock(ItemStack stack) {
        if(stack.isEmpty()) return null;
        if(stack.getItem() instanceof MaterialShardItem shard) return new Stock(ToolPartItem.materialOf(stack, shard.material), UNITS_PER_SHARD);
        if(stack.is(ItemTags.LOGS)) return new Stock(Material.WOOD, 4 * UNITS_PER_MATERIAL);
        if(stack.is(Items.STICK)) return new Stock(Material.WOOD, UNITS_PER_SHARD);
        for(Material material : Material.available()) {
            if(availableForBuilder(material) && material.acceptsRepairMaterial(stack)) {
                return new Stock(material, material.stockUnits(stack));
            }
        }
        return null;
    }

    public static Stock stock(net.minecraft.core.RegistryAccess registries, ItemStack stack) {
        if(stack.getItem() instanceof MaterialShardItem) return stock(stack);
        var match = community.masterforge.tool.PackMaterial.find(registries, stack);
        if(match.isEmpty()) return stock(stack);
        var entry = match.get();
        Material material = Material.fromPack(entry.key().identifier(), entry.value());
        return material.fromPack() ? new Stock(material, material.stockUnits(stack)) : stock(stack);
    }

    public static boolean availableForBuilder(Material material) {
        return !material.castOnly() || community.masterforge.CommunityConfig.CRAFT_CASTABLE_MATERIALS.get();
    }

    public static Stock stock(Kind kind, ItemStack stack) {
        return eligible(kind, stock(stack));
    }

    public static Stock stock(net.minecraft.core.RegistryAccess registries, Kind kind, ItemStack stack) {
        return eligible(kind, stock(registries, stack));
    }

    private static Stock eligible(Kind kind, Stock stock) {
        return stock != null && availableForBuilder(stock.material()) && kind.supports(stock.material()) ? stock : null;
    }

    public static int count(Kind kind, Stock stock) {
        int units = costUnits(kind);
        int consumed = (units + stock.units() - 1) / stock.units();
        // Offcuts must be representable by whole shards.
        if(Kind.SHARD.supports(stock.material()) && (consumed * stock.units() - units) % UNITS_PER_SHARD != 0) {
            consumed++;
        }
        return consumed;
    }

    public static Cut cut(Kind kind, ItemStack input) {
        return cut(kind, input, stock(kind, input));
    }

    public static Cut cut(net.minecraft.core.RegistryAccess registries, Kind kind, ItemStack input) {
        return cut(kind, input, stock(registries, kind, input));
    }

    private static Cut cut(Kind kind, ItemStack input, Stock stock) {
        if(stock == null) return null;
        int consumed = count(kind, stock);
        if(input.getCount() < consumed) return null;
        int remaining = consumed * stock.units() - costUnits(kind);
        return new Cut(ModParts.part(stock.material(), kind), consumed, Kind.SHARD.supports(stock.material()) ? remaining / UNITS_PER_SHARD : 0);
    }
}
