package community.masterforge.tool;

import java.util.List;
import java.util.Optional;
import java.util.function.ToDoubleFunction;
import net.minecraft.tags.TagKey;
import net.minecraft.world.level.block.Block;

import static community.masterforge.tool.ToolPartItem.Kind.*;

public enum ToolType {
    PICKAXE("pickaxe"),
    AXE("axe"),
    SHOVEL("shovel"),
    SWORD("sword"),
    HAMMER("hammer"),
    EXCAVATOR("excavator"),
    LUMBERAXE("lumberaxe"),
    CLEAVER("cleaver"),
    KAMA("kama"),
    SCYTHE("scythe"),
    MATTOCK("mattock"),
    KATANA("katana"),
    RAPIER("rapier"),
    BATTLE_SIGN("battle_sign"),
    FRY_PAN("fry_pan"),
    SHORTBOW("shortbow"),
    CROSSBOW("crossbow"),
    ARROW("arrow"),
    SHURIKEN("shuriken");

    public final String id;
    private final EquipmentDefinition.Reference<ToolDefinition> definition;
    private record PartList(ToolDefinition source, List<ToolPartItem.Kind> kinds) {}
    private volatile PartList partList;

    ToolType(String id) {
        this.id = id;
        definition = new EquipmentDefinition.Reference<>(id, ToolDefinition.class, ToolDefinition.CODEC);
    }

    public ToolDefinition definition() {
        return definition.get();
    }

    public List<ToolPartItem.Kind> parts() {
        var source = definition();
        var cached = partList;
        if (cached == null || cached.source() != source) {
            cached = new PartList(source, source.parts().stream().map(ToolDefinition.Part::item).toList());
            partList = cached;
        }
        return cached.kinds();
    }

    public ToolPartItem.Kind head() { return definition().parts().get(1).item(); }
    public ToolPartItem.Kind handle() { return definition().parts().getFirst().item(); }
    public ToolPartItem.Kind extra() { return parts().size() > 2 ? parts().get(2) : null; }
    public boolean isHeadPart(ToolPartItem.Kind kind) {
        return definition().parts().stream().anyMatch(p -> p.item() == kind && p.primary());
    }

    public List<TagKey<Block>> mineable() { return definition().mineable(); }
    public int miningDepth() { return definition().miningDepth(); }
    public boolean requiresForge() { return definition().requiresForge(); }
    boolean isMeleeWeapon() { return definition().melee(); }
    public float attackBonus() { return definition().baseStats().attackDamage(); }
    public float attackSpeed() { return definition().baseStats().attackSpeed(); }
    public float damageMultiplier() { return definition().multipliers().attackDamage(); }

    public int durability(ToolComposition composition) {
        int level = PackTrait.forTool(net.minecraft.world.item.ItemStack.EMPTY, composition, this)
            .filter(trait -> trait.id().getPath().equals("cheapskate")).mapToInt(PackTrait::level).sum();
        return TraitLevels.brittleDurability(baseDurability(composition), level);
    }

    int baseDurability(ToolComposition composition) {
        float durabilityMultiplier = definition().multipliers().durability();
        var parts = definition().parts();
        if(this == ARROW) {
            return Math.max(10, Math.round(ProjectileMaterials.durability(composition) * durabilityMultiplier));
        }
        if(this == SHURIKEN) {
            return Math.max(10, Math.round(headStat(composition,
                material -> material.headDurability() + material.extraDurability()) * durabilityMultiplier));
        }
        if(this == SHORTBOW) {
            float limbs = headStat(composition, Material::limbDurability);
            return Math.max(1, Math.round(limbs * durabilityMultiplier * (1 + composition.fourth().map(m -> m.stats().gripDurability()).orElse(0F))));
        }
        if(this == CROSSBOW) {
            return Math.max(1, Math.round(((composition.head().limbDurability() + composition.binding().extraDurability()
                + composition.handle().extraDurability()) * composition.handle().handleMultiplier() + composition.handle().handleDurability()) * durabilityMultiplier));
        }
        if(this == SCYTHE) {
            var handle2 = composition.fourthOrBinding();
            float multiplier = (composition.handle().handleMultiplier() + handle2.handleMultiplier()) / 2;
            float handleBonus = (composition.handle().handleDurability() + handle2.handleDurability()) / 2F;
            float base = headStat(composition, Material::headDurability) + composition.binding().extraDurability();
            return Math.max(1, Math.round((base * multiplier + handleBonus) * durabilityMultiplier));
        }
        float heads = headStat(composition, Material::headDurability);
        for (int i = 2; i < parts.size(); i++) {
            if (parts.get(i).scale() == 0) heads += composition.material(i).extraDurability();
        }
        float base = heads * composition.handle().handleMultiplier() + composition.handle().handleDurability();
        if (parts.size() == 3 && parts.get(2).scale() == 0) base = Math.max(1, Math.round(base));
        return Math.max(1, Math.round(base * durabilityMultiplier));
    }

    public ToolComposition composition(Material head, Material handle, Material extra) {
        var parts = parts();
        return new ToolComposition(parts.get(1).defaultMaterial(head), parts.getFirst().defaultMaterial(handle),
            parts.size() > 2 ? parts.get(2).defaultMaterial(extra) : handle,
            parts.size() > 3 ? Optional.of(parts.get(3).defaultMaterial(this == SHORTBOW ? handle : extra)) : Optional.empty());
    }

    public boolean isAmmo() { return this == ARROW || this == SHURIKEN; }

    public boolean isBow() { return this == SHORTBOW || this == CROSSBOW; }

    public List<Material> repairMaterials(ToolComposition composition) {
        var parts = definition().parts();
        var materials = new java.util.ArrayList<Material>();
        for (int i = 0; i < parts.size(); i++) {
            if (parts.get(i).repair()) materials.add(composition.material(i));
        }
        return List.copyOf(materials);
    }

    public float miningSpeed(ToolComposition composition) {
        return headStat(composition, material -> material.speed()) * definition().multipliers().miningSpeed() * (1 + handleBonus(composition, PartStats::miningSpeed));
    }

    public float attack(ToolComposition composition) {
        if(this == SHORTBOW) return composition.fourth().map(m -> m.stats().gripDamage().orElse(m.attack())).orElse(composition.head().attack());
        return headStat(composition, Material::attack, true) * (1 + handleBonus(composition, PartStats::damage));
    }

    float handleBonus(ToolComposition composition, ToDoubleFunction<PartStats> stat) {
        if(handle() != HANDLE && handle() != TOUGH_HANDLE) return 0;
        double bonus = stat.applyAsDouble(composition.handle().stats());
        if(this == SCYTHE) bonus = (bonus + stat.applyAsDouble(composition.fourthOrBinding().stats())) / 2;
        return (float)bonus;
    }

    private float headStat(ToolComposition composition, ToDoubleFunction<Material> stat) {
        return headStat(composition, stat, false);
    }

    private float headStat(ToolComposition composition, ToDoubleFunction<Material> stat, boolean attack) {
        var parts = definition().parts();
        double total = 0, weights = 0;
        for (int i = 0; i < parts.size(); i++) {
            float scale = parts.get(i).scale();
            if (scale == 0 || attack && !parts.get(i).attack()) continue;
            total += stat.applyAsDouble(composition.material(i)) * scale;
            weights += scale;
        }
        return (float)(total / weights);
    }

    public boolean accepts(ToolPartItem.Kind kind) { return parts().contains(kind); }
}
