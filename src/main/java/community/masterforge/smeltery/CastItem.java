package community.masterforge.smeltery;

import community.masterforge.registry.ModFluids.Metal;
import community.masterforge.tool.ToolPartItem.Kind;
import net.minecraft.world.item.Item;

public final class CastItem extends Item {
    public static final int CLAY_VOLUME = 2 * Metal.CLAY.unitVolume();
    public final Kind kind;
    public final boolean disposable;
    public CastItem(Properties properties, Kind kind, boolean disposable) {
        super(properties.stacksTo(disposable ? 16 : 64));
        this.kind = kind;
        this.disposable = disposable;
    }
}
