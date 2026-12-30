package community.masterforge.tool;

import com.mojang.serialization.Codec;
import com.mojang.serialization.DataResult;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import community.masterforge.MasterForge;
import community.masterforge.tool.ToolPartItem.Kind;
import java.util.List;
import java.util.Map;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.tags.TagKey;
import net.minecraft.world.level.block.Block;
import net.neoforged.neoforge.registries.NewDatapackRegistryEvent;

/** Ordered inputs use the same slot indices as ToolComposition, including repeated parts. */
public record ToolDefinition(List<Part> parts, boolean requiresForge, BaseStats baseStats, Multipliers multipliers,
                             Slots modifierSlots, List<TagKey<Block>> mineable, int miningDepth, boolean melee,
                             Map<Identifier, Integer> traits) implements EquipmentDefinition {
    public static final ResourceKey<Registry<EquipmentDefinition>> KEY = ResourceKey.createRegistryKey(
        Identifier.fromNamespaceAndPath(MasterForge.MOD_ID, "tool_definition"));

    public record Part(Kind item, int x, int y, float scale, boolean primary, boolean repair, boolean attack) {
        static final Codec<Part> CODEC = RecordCodecBuilder.create(f -> f.group(
            PackMaterial.PART.fieldOf("item").forGetter(Part::item),
            Codec.intRange(4, 72).fieldOf("x").forGetter(Part::x),
            Codec.intRange(14, 68).fieldOf("y").forGetter(Part::y),
            Codec.floatRange(0, 100).fieldOf("scale").forGetter(Part::scale),
            Codec.BOOL.fieldOf("primary").forGetter(Part::primary),
            Codec.BOOL.fieldOf("repair").forGetter(Part::repair),
            Codec.BOOL.optionalFieldOf("attack", true).forGetter(Part::attack)
        ).apply(f, Part::new));
    }

    public record BaseStats(float attackDamage, float attackSpeed) {
        static final Codec<BaseStats> CODEC = RecordCodecBuilder.create(f -> f.group(
            Codec.floatRange(-100, 100).fieldOf("attack_damage").forGetter(BaseStats::attackDamage),
            Codec.floatRange(0.01F, 100).fieldOf("attack_speed").forGetter(BaseStats::attackSpeed)
        ).apply(f, BaseStats::new));
    }

    public record Multipliers(float attackDamage, float durability, float miningSpeed) {
        static final Codec<Multipliers> CODEC = RecordCodecBuilder.create(f -> f.group(
            Codec.floatRange(0, 100).fieldOf("attack_damage").forGetter(Multipliers::attackDamage),
            Codec.floatRange(0.01F, 100).fieldOf("durability").forGetter(Multipliers::durability),
            Codec.floatRange(0, 100).fieldOf("mining_speed").forGetter(Multipliers::miningSpeed)
        ).apply(f, Multipliers::new));
    }

    public record Slots(int upgrades, int abilities) {
        static final Codec<Slots> CODEC = RecordCodecBuilder.create(f -> f.group(
            Codec.intRange(0, 100).fieldOf("upgrades").forGetter(Slots::upgrades),
            Codec.intRange(0, 100).fieldOf("abilities").forGetter(Slots::abilities)
        ).apply(f, Slots::new));
    }

    public static final Codec<ToolDefinition> CODEC = RecordCodecBuilder.<ToolDefinition>create(f -> f.group(
        Part.CODEC.listOf(2, 4).fieldOf("parts").forGetter(ToolDefinition::parts),
        Codec.BOOL.fieldOf("requires_forge").forGetter(ToolDefinition::requiresForge),
        BaseStats.CODEC.fieldOf("base_stats").forGetter(ToolDefinition::baseStats),
        Multipliers.CODEC.fieldOf("multipliers").forGetter(ToolDefinition::multipliers),
        Slots.CODEC.fieldOf("modifier_slots").forGetter(ToolDefinition::modifierSlots),
        TagKey.codec(Registries.BLOCK).listOf(0, 16).fieldOf("mineable").forGetter(ToolDefinition::mineable),
        Codec.intRange(0, 16).fieldOf("mining_depth").forGetter(ToolDefinition::miningDepth),
        Codec.BOOL.fieldOf("melee").forGetter(ToolDefinition::melee),
        Codec.unboundedMap(PackTrait.TRAIT_ID, Codec.intRange(1, 100))
            .optionalFieldOf("traits", Map.of()).forGetter(ToolDefinition::traits)
    ).apply(f, ToolDefinition::new)).validate(def -> {
        if (def.parts.stream().noneMatch(p -> p.scale > 0 && p.attack) || def.parts.stream().noneMatch(Part::repair)
                || !def.parts.get(1).primary)
            return DataResult.error(() -> "A tool needs a weighted attack part, a repair part and a primary head at index 1");
        for (var part : def.parts) {
            if (part.item.isArmor() || part.item == Kind.SHARD || part.item == Kind.REPAIR_KIT)
                return DataResult.error(() -> "Invalid tool part " + part.item);
        }
        return DataResult.success(def);
    });

    public static void register(NewDatapackRegistryEvent event) {
        Codec<EquipmentDefinition> definitions = Codec.either(CODEC, ArmorDefinition.CODEC).xmap(
            either -> either.map(tool -> tool, armor -> armor),
            value -> value instanceof ToolDefinition tool ? com.mojang.datafixers.util.Either.left(tool)
                : com.mojang.datafixers.util.Either.right((ArmorDefinition) value));
        event.worldRegistry(KEY, definitions, definitions);
    }
}
