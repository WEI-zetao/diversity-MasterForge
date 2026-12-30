package community.masterforge.tool;

import java.util.Arrays;
import net.minecraft.world.item.Item;

public final class ModifierValues {
    private ModifierValues() {}

    public static int modifierPoints(ToolModifiers.Upgrade upgrade, Item... ingredients) {
        var stacks = Arrays.stream(ingredients).map(Item::getDefaultInstance).toList();
        return upgrade.recipe().variants().stream()
            .filter(v -> v.inputs().size() == stacks.size()
                && v.assign(stacks, 0, (1 << stacks.size()) - 1, mask -> mask == 0))
            .findFirst().orElseThrow(() -> new AssertionError("Missing " + upgrade + " variant for " + stacks)).points();
    }
}
