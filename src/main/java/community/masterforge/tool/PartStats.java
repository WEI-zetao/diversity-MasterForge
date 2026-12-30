package community.masterforge.tool;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import java.util.List;
import java.util.Optional;

/** Relative bonuses use fractions. Armor lists run from helmet to boots. */
public record PartStats(
    float damage,
    float attackSpeed,
    float miningSpeed,
    Optional<Integer> limbDurability,
    Optional<Float> drawSpeed,
    Optional<Float> velocity,
    Optional<Float> limbDamage,
    float limbAccuracy,
    float gripDurability,
    float gripAccuracy,
    Optional<Float> gripDamage,
    List<Integer> coreDurability,
    List<Integer> coreArmor,
    float coreToughness,
    float coreResistance,
    Optional<Float> trimDurability) {
    static final PartStats DEFAULT = new PartStats(
        0F, 0F, 0F, Optional.empty(), Optional.empty(), Optional.empty(), Optional.empty(), 0F,
        0F, 0F, Optional.empty(), List.of(), List.of(), 0F, 0F, Optional.empty());

    static final Codec<PartStats> CODEC = RecordCodecBuilder.create(fields -> fields.group(
        Codec.floatRange(-0.99F, 100).optionalFieldOf("handle_damage", 0F).forGetter(PartStats::damage),
        Codec.floatRange(-0.99F, 100).optionalFieldOf("handle_attack_speed", 0F).forGetter(PartStats::attackSpeed),
        Codec.floatRange(-0.99F, 100).optionalFieldOf("handle_mining_speed", 0F).forGetter(PartStats::miningSpeed),
        Codec.intRange(1, 1000000).optionalFieldOf("limb_durability").forGetter(PartStats::limbDurability),
        Codec.floatRange(-0.99F, 100).optionalFieldOf("draw_speed").forGetter(PartStats::drawSpeed),
        Codec.floatRange(-0.99F, 100).optionalFieldOf("velocity").forGetter(PartStats::velocity),
        Codec.floatRange(-100, 100).optionalFieldOf("limb_damage").forGetter(PartStats::limbDamage),
        Codec.floatRange(-100, 100).optionalFieldOf("limb_accuracy", 0F).forGetter(PartStats::limbAccuracy),
        Codec.floatRange(-0.99F, 100).optionalFieldOf("grip_durability", 0F).forGetter(PartStats::gripDurability),
        Codec.floatRange(-100, 100).optionalFieldOf("grip_accuracy", 0F).forGetter(PartStats::gripAccuracy),
        Codec.floatRange(-0.99F, 100).optionalFieldOf("grip_damage").forGetter(PartStats::gripDamage),
        Codec.intRange(0, 1000000).listOf(4, 4).optionalFieldOf("core_durability", List.of()).forGetter(PartStats::coreDurability),
        Codec.intRange(0, 1000000).listOf(4, 4).optionalFieldOf("core_armor", List.of()).forGetter(PartStats::coreArmor),
        Codec.floatRange(-0.99F, 100).optionalFieldOf("core_toughness", 0F).forGetter(PartStats::coreToughness),
        Codec.floatRange(0, 1).optionalFieldOf("core_resistance", 0F).forGetter(PartStats::coreResistance),
        PackMaterial.renamedStat(Codec.floatRange(-0.99F, 100), "trim_durability", "lining_durability").forGetter(PartStats::trimDurability)
    ).apply(fields, PartStats::new));
}
