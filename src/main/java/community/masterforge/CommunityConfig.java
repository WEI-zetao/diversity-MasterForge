package community.masterforge;

import community.masterforge.registry.ModAttachments;
import community.masterforge.registry.ModItems;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.common.ModConfigSpec;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;

@EventBusSubscriber(modid = MasterForge.MOD_ID)
public final class CommunityConfig {
    public static final ModConfigSpec SPEC;
    public static final ModConfigSpec.BooleanValue CHESTS_KEEP_INVENTORY;
    public static final ModConfigSpec.BooleanValue SLIME_ISLANDS;
    public static final ModConfigSpec.BooleanValue SLIME_ISLANDS_IN_FLAT_WORLDS;
    public static final ModConfigSpec.BooleanValue LIMIT_PIGGYBACK_PACK;
    public static final ModConfigSpec.BooleanValue REUSE_STENCIL;
    public static final ModConfigSpec.BooleanValue CRAFT_CASTABLE_MATERIALS;
    public static final ModConfigSpec.BooleanValue CLAY_CASTS;
    private static final ModConfigSpec.BooleanValue SPAWN_WITH_BOOK;

    public static final ModConfigSpec.ConfigValue<String> INGOT_PRIORITY;

    static {
        var builder = new ModConfigSpec.Builder();
        SPAWN_WITH_BOOK = builder.comment("Give each player the workshop guide once per world.")
            .define("spawnWithBook", true);
        CHESTS_KEEP_INVENTORY = builder.comment("Keep contents in broken pattern and part chests.")
            .define("chestsKeepInventory", true);
        SLIME_ISLANDS = builder.comment("Generate slime, clay and magma islands in new chunks.")
            .define("genSlimeIslands", true);
        SLIME_ISLANDS_IN_FLAT_WORLDS = builder.comment("Generate floating slime islands in superflat worlds.")
            .define("genIslandsInSuperflat", false);
        LIMIT_PIGGYBACK_PACK = builder.comment("Restrict piggyback packs to players and leashable mobs.")
            .define("limitPiggybackPack", false);
        REUSE_STENCIL = builder.comment("Allow the Stencil Table to reshape existing patterns.")
            .define("reuseStencils", true);
        CRAFT_CASTABLE_MATERIALS = builder.comment("Also allow metal parts to be made in the Part Builder.")
            .define("craftCastableMaterials", false);
        CLAY_CASTS = builder.comment("Allow molten clay to make new single-use casts.")
            .define("clayCasts", true);
        INGOT_PRIORITY = builder.comment("Comma-separated mod namespaces in casting output priority order.")
            .define("preferredMetalNamespaces", "");
        SPEC = builder.build();
    }

    private CommunityConfig() {}

    @SubscribeEvent
    public static void giveStartingGuide(PlayerEvent.PlayerLoggedInEvent event) {
        if(!(event.getEntity() instanceof ServerPlayer player) || !SPAWN_WITH_BOOK.get()
                || player.getData(ModAttachments.RECEIVED_GUIDE.get())) return;
        var inventory = player.getInventory();
        if (!inventory.contains(stack -> stack.is(ModItems.WORKSHOP_GUIDE.get()))) {
            int slot = inventory.getFreeSlot();
            if(slot >= 0) {
                inventory.setItem(slot, ModItems.workshopGuide());
                inventory.setChanged();
                player.connection.send(inventory.createInventoryUpdatePacket(slot));
            } else if(player.drop(ModItems.workshopGuide(), false, net.minecraft.util.Prediction.SERVER_ONLY) == null) {
                return;
            }
        }
        player.setData(ModAttachments.RECEIVED_GUIDE.get(), true);
    }
}
