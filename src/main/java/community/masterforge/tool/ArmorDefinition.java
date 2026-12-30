package community.masterforge.tool;

import com.mojang.serialization.Codec;
import com.mojang.serialization.DataResult;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import community.masterforge.tool.ToolDefinition.Part;
import community.masterforge.tool.ToolDefinition.Slots;
import community.masterforge.tool.ToolPartItem.Kind;
import java.util.List;
import java.util.Map;
import net.minecraft.resources.Identifier;

/** Physical parts can be reordered without changing the material slots of saved armor. */
public record ArmorDefinition(List<Part> parts, boolean requiresForge, Stats baseStats, Stats multipliers,
                              Slots modifierSlots, Map<Identifier, Integer> traits) implements EquipmentDefinition {
    public record Stats(float durability, float armor, float toughness, float knockbackResistance) {
        static final Codec<Stats> CODEC = RecordCodecBuilder.create(f -> f.group(
            Codec.floatRange(0, 1000000).fieldOf("durability").forGetter(Stats::durability),
            Codec.floatRange(0, 100).fieldOf("armor").forGetter(Stats::armor),
            Codec.floatRange(0, 100).fieldOf("toughness").forGetter(Stats::toughness),
            Codec.floatRange(0, 100).fieldOf("knockback_resistance").forGetter(Stats::knockbackResistance)
        ).apply(f, Stats::new));
    }

    public static final Codec<ArmorDefinition> CODEC = RecordCodecBuilder.<ArmorDefinition>create(f -> f.group(
        Part.CODEC.listOf(3, 3).fieldOf("parts").forGetter(ArmorDefinition::parts),
        Codec.BOOL.fieldOf("requires_forge").forGetter(ArmorDefinition::requiresForge),
        Stats.CODEC.fieldOf("base_stats").forGetter(ArmorDefinition::baseStats),
        Stats.CODEC.fieldOf("multipliers").forGetter(ArmorDefinition::multipliers),
        Slots.CODEC.fieldOf("modifier_slots").forGetter(ArmorDefinition::modifierSlots),
        Codec.unboundedMap(PackTrait.TRAIT_ID, Codec.intRange(1, 100))
            .optionalFieldOf("traits", Map.of()).forGetter(ArmorDefinition::traits)
    ).apply(f, ArmorDefinition::new)).validate(def -> {
        if (def.parts.stream().noneMatch(p -> p.item().isCore() && p.primary())
                || def.parts.stream().noneMatch(p -> p.item() == Kind.ARMOR_PLATING)
                || def.parts.stream().noneMatch(p -> p.item() == Kind.ARMOR_TRIM)
                || def.parts.stream().noneMatch(Part::repair) || def.multipliers.durability <= 0)
            return DataResult.error(() -> "Armor needs a primary core, plating, trim, a repair source and positive durability multiplier");
        return DataResult.success(def);
    });

    public Kind core() {
        for (var part : parts) if (part.item().isCore()) return part.item();
        throw new IllegalStateException("Missing armor core");
    }

    public Part part(Kind kind) {
        for (var part : parts) if (part.item() == kind) return part;
        throw new IllegalArgumentException("Missing armor part " + kind);
    }

    public static int materialSlot(Kind kind) {
        return switch (kind) {
            case ARMOR_TRIM -> 0;
            case HELMET_CORE, CHESTPLATE_CORE, LEGGINGS_CORE, BOOTS_CORE -> 1;
            case ARMOR_PLATING -> 2;
            default -> throw new IllegalArgumentException("Not an armor part " + kind);
        };
    }

    public static Material material(ToolComposition composition, Kind kind) {
        return composition.material(materialSlot(kind));
    }
}
