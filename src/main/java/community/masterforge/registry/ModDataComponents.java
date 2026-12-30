package community.masterforge.registry;

import com.mojang.serialization.Codec;
import community.masterforge.MasterForge;
import community.masterforge.smeltery.SearedTankEntity;
import community.masterforge.smeltery.TinkerTankMenu;
import community.masterforge.tool.AlienGrowth;
import community.masterforge.tool.Embossment;
import community.masterforge.tool.Material;
import community.masterforge.tool.ToolComposition;
import community.masterforge.tool.ToolModifiers;
import java.util.List;
import java.util.function.Supplier;
import net.minecraft.core.GlobalPos;
import net.minecraft.core.component.DataComponentType;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.util.ExtraCodecs;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.registries.DeferredRegister;

public final class ModDataComponents {
    private ModDataComponents() {}

    static final DeferredRegister.DataComponents COMPONENTS = DeferredRegister.createDataComponents(Registries.DATA_COMPONENT_TYPE, MasterForge.MOD_ID);
    public static final Supplier<DataComponentType<Integer>> MATERIAL_STATS_VERSION = COMPONENTS.registerComponentType("material_stats_version",
        builder -> builder.persistent(ExtraCodecs.NON_NEGATIVE_INT).networkSynchronized(ByteBufCodecs.VAR_INT));
    public static final Supplier<DataComponentType<Boolean>> ARMOR_DURABILITY_UPGRADED = COMPONENTS.registerComponentType("armor_durability_upgraded",
        builder -> builder.persistent(Codec.BOOL)
            .networkSynchronized(ByteBufCodecs.BOOL));
    public static final Supplier<DataComponentType<Integer>> CAPACITOR_ENERGY = COMPONENTS.registerComponentType("capacitor_energy",
        builder -> builder.persistent(Codec.intRange(0, 4_000_000)).networkSynchronized(ByteBufCodecs.VAR_INT));
    public static final Supplier<DataComponentType<Integer>> TOOL_ENERGY = COMPONENTS.registerComponentType("tool_energy",
        builder -> builder.persistent(Codec.intRange(0, 1_000_000)).networkSynchronized(ByteBufCodecs.VAR_INT));
    public static final Supplier<DataComponentType<Integer>> AE_UPGRADE = COMPONENTS.registerComponentType("ae_upgrade",
        builder -> builder.persistent(Codec.intRange(0, 2)).networkSynchronized(ByteBufCodecs.VAR_INT));
    public static final Supplier<DataComponentType<GlobalPos>> AE_TARGET = COMPONENTS.registerComponentType("ae_target",
        builder -> builder.persistent(GlobalPos.CODEC)
            .networkSynchronized(GlobalPos.STREAM_CODEC));
    public static final Supplier<DataComponentType<ToolComposition>> COMPOSITION = COMPONENTS.registerComponentType("composition",
        builder -> builder.persistent(ToolComposition.CODEC)
            .networkSynchronized(ByteBufCodecs.fromCodecWithRegistries(ToolComposition.CODEC)));
    public static final Supplier<DataComponentType<Integer>> SPAGHETTI_TOPPINGS = COMPONENTS.registerComponentType("spaghetti_toppings",
        builder -> builder.persistent(ExtraCodecs.intRange(0, 3))
            .networkSynchronized(ByteBufCodecs.VAR_INT));
    public static final Supplier<DataComponentType<Integer>> SHOT_WEAR = COMPONENTS.registerComponentType("shot_wear",
        builder -> builder.persistent(ExtraCodecs.NON_NEGATIVE_INT)
            .networkSynchronized(ByteBufCodecs.VAR_INT));
    public static final Supplier<DataComponentType<Material>> PACK_PART_MATERIAL = COMPONENTS.registerComponentType("pack_part_material",
        builder -> builder.persistent(Material.CODEC)
            .networkSynchronized(ByteBufCodecs.fromCodecWithRegistries(Material.CODEC)));

    public static final Supplier<DataComponentType<Material>> FORTIFIED_MATERIAL = COMPONENTS.registerComponentType("fortified_material",
        builder -> builder.persistent(Material.CODEC)
            .networkSynchronized(ByteBufCodecs.fromCodecWithRegistries(Material.CODEC)));
    public static final Supplier<DataComponentType<Embossment>> EMBOSSMENT = COMPONENTS.registerComponentType("embossment",
        builder -> builder.persistent(Embossment.CODEC)
            .networkSynchronized(ByteBufCodecs.fromCodec(Embossment.CODEC)));
    public static final Supplier<DataComponentType<ToolModifiers>> MODIFIERS = COMPONENTS.registerComponentType("modifiers",
        builder -> builder.persistent(ToolModifiers.CODEC)
            .networkSynchronized(ByteBufCodecs.fromCodec(ToolModifiers.CODEC)));
    public static final Supplier<DataComponentType<AlienGrowth>> ALIEN_GROWTH =
        COMPONENTS.registerComponentType("alien_growth",
        builder -> builder.persistent(AlienGrowth.CODEC));
    public static final Supplier<DataComponentType<Integer>> OVERSLIME = COMPONENTS.registerComponentType("overslime",
        builder -> builder.persistent(Codec.intRange(0, ToolComposition.MAX_OVERSLIME))
            .networkSynchronized(ByteBufCodecs.VAR_INT));
    public static final Supplier<DataComponentType<Boolean>> ARMOR_VISION = COMPONENTS.registerComponentType("armor_vision",
        builder -> builder.persistent(Codec.BOOL)
            .networkSynchronized(ByteBufCodecs.BOOL));
    public static final Supplier<DataComponentType<Boolean>> BROKEN = COMPONENTS.registerComponentType("broken",
        builder -> builder.persistent(Codec.BOOL)
            .networkSynchronized(ByteBufCodecs.BOOL));
    public static final Supplier<DataComponentType<List<FluidStack>>> STORED_TANK_FLUIDS =
        COMPONENTS.registerComponentType("stored_tank_fluids",
        builder -> builder.persistent(FluidStack.OPTIONAL_CODEC.listOf(0, TinkerTankMenu.FLUID_SLOTS))
            .networkSynchronized(FluidStack.OPTIONAL_STREAM_CODEC.apply(ByteBufCodecs.list(TinkerTankMenu.FLUID_SLOTS))));
    public static final Supplier<DataComponentType<Integer>> STORED_LAVA = COMPONENTS.registerComponentType("stored_lava",
        builder -> builder.persistent(Codec.intRange(0, SearedTankEntity.CAPACITY))
            .networkSynchronized(ByteBufCodecs.VAR_INT));
    public static final Supplier<DataComponentType<Integer>> MOSS_XP = COMPONENTS.registerComponentType("moss_xp",
        builder -> builder.persistent(Codec.intRange(0, 900))
            .networkSynchronized(ByteBufCodecs.VAR_INT));
    public static final Supplier<DataComponentType<Long>> MOSS_LAST_REPAIR = COMPONENTS.registerComponentType("moss_last_repair",
        builder -> builder.persistent(Codec.LONG)
            .networkSynchronized(ByteBufCodecs.VAR_LONG));
    public static final Supplier<DataComponentType<Boolean>> TRAIT_MENDING = COMPONENTS.registerComponentType("trait_mending",
        builder -> builder.persistent(Codec.BOOL)
            .networkSynchronized(ByteBufCodecs.BOOL));
    public static final Supplier<DataComponentType<Boolean>> SPONGE_SILK_TOUCH = COMPONENTS.registerComponentType("sponge_silk_touch",
        builder -> builder.persistent(Codec.BOOL)
            .networkSynchronized(ByteBufCodecs.BOOL));
}
