package community.masterforge.registry;

import community.masterforge.MasterForge;
import com.mojang.serialization.DataResult;
import net.aquiferic.diversitycore.api.datapack.GuidebookPageTypes;
import net.minecraft.resources.Identifier;

public final class ModGuidebookPages {
    public static final Identifier MATERIAL_CATALOG =
        Identifier.fromNamespaceAndPath(MasterForge.MOD_ID, "material_catalog");

    public static final Identifier UPGRADE_CATALOG =
        Identifier.fromNamespaceAndPath(MasterForge.MOD_ID, "upgrade_catalog");

    private ModGuidebookPages() {}

    public static void register() {
        GuidebookPageTypes.register(MATERIAL_CATALOG, DataResult::success);
        GuidebookPageTypes.register(UPGRADE_CATALOG, DataResult::success);
    }
}
