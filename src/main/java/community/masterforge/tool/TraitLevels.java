package community.masterforge.tool;

import community.masterforge.registry.ModDataComponents;
import community.masterforge.tool.ToolModifiers.Upgrade;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.function.Consumer;
import java.util.stream.Stream;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemInstance;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.ToolMaterial;
import static community.masterforge.tool.ToolModifiers.harvestRank;

/** Effective traits. Only station progress is persisted, never the derived material contributions. */
public final class TraitLevels {
    static final TraitLevels EMPTY = new TraitLevels();
    private final Map<String, Integer> amounts = new LinkedHashMap<>();

    // Rendering can query the same stack for every tint. Compare immutable components by identity
    // because different snapshots of a pack material may have the same material ID.
    private record Snapshot(Object recipes, Object registries, Item item, ToolComposition parts, Embossment donor, ToolModifiers upgrades, TraitLevels levels) {}
    private static final ThreadLocal<Snapshot> LAST = new ThreadLocal<>();

    public static TraitLevels of(ItemInstance stack) {
        var parts = stack.get(ModDataComponents.COMPOSITION.get());
        var upgrades = ToolModifiers.of(stack);
        if (parts == null && upgrades.progress().isEmpty()) return EMPTY;
        var donor = stack.get(ModDataComponents.EMBOSSMENT.get());
        var item = stack.typeHolder().value();
        var last = LAST.get();
        if (last != null && last.recipes == ModifierRecipe.active() && last.registries == Material.registries() && last.item == item && last.parts == parts
                && last.donor == donor && last.upgrades == upgrades) return last.levels;
        var levels = resolve(stack, parts, upgrades);
        LAST.set(new Snapshot(ModifierRecipe.active(), Material.registries(), item, parts, donor, upgrades, levels));
        return levels;
    }

    static TraitLevels forParts(ItemStack stack, ToolComposition parts) {
        return stack.get(ModDataComponents.COMPOSITION.get()) == parts ? of(stack)
            : resolve(stack, parts, ToolModifiers.of(stack));
    }

    static int brittleDurability(int base, int level) {
        for (int i = 0; i < level && base > 1; i++) base = (int) Math.max(1L, base * 80L / 100);
        return base;
    }

    public int startingOverslime() { return Math.min(ToolComposition.MAX_OVERSLIME - 50, 25 * rank("overslime")); }
    public int overslimeCapacity() { return 50 + startingOverslime(); }

    static TraitLevels resolve(ItemInstance stack, ToolComposition parts, ToolModifiers upgrades) {
        var result = new TraitLevels();
        if (parts != null) {
            var inherent = stack.typeHolder().value() instanceof ModularTool tool
                ? PackTrait.forTool(stack, parts, tool.type)
                : stack.typeHolder().value() instanceof ModularArmor armor ? PackTrait.forArmor(parts, armor.definition())
                : PackTrait.of(parts, ToolPartItem.Kind.HEAD);
            inherent.forEach(trait -> {
                var upgrade = TraitRegistry.upgrade(trait.id());
                if (upgrade == null || upgrade.supports(stack)) {
                    result.add(trait.id().getPath(), trait.level());
                }
            });
        }
        upgrades.progress().forEach(result::addPoints);
        return result;
    }

    void add(String id, int rank) {
        if (rank <= 0) return;
        var upgrade = TraitRegistry.upgrade(id);
        if (upgrade == null) amounts.merge(id, limit(id, rank), (a, b) -> limit(id, a + b));
        else addPoints(upgrade, upgrade.fullPoints(rank));
    }

    private void addPoints(Upgrade upgrade, int points) {
        if (upgrade.recipe().variants().isEmpty()) return;
        amounts.merge(upgrade.id, Math.min(points, upgrade.maximum()), (a, b) -> {
            if (!upgrade.recipe().requireFull()) return Math.min(upgrade.maximum(), a + b);
            // Luck has unequal thresholds. Add complete levels before carrying partial progress.
            int left = upgrade.level(a), right = upgrade.level(b);
            int remainder = a - upgrade.fullPoints(left) + b - upgrade.fullPoints(right);
            return Math.min(upgrade.maximum(), upgrade.fullPoints(left + right) + remainder);
        });
    }

    void merge(TraitLevels other) {
        other.amounts.forEach((id, amount) -> {
            var upgrade = TraitRegistry.upgrade(id);
            if (upgrade == null) add(id, amount);
            else addPoints(upgrade, amount);
        });
    }

    public int points(Upgrade upgrade) { return amounts.getOrDefault(upgrade.id, 0); }
    // Effects with continuous scaling use their own units, independent of the ingredient price.
    int strength(Upgrade upgrade) {
        int points = points(upgrade);
        if (points == 0) return 0;
        var rule = upgrade.recipe();
        int rank = rule.level(points);
        int scale = switch (upgrade) {
            case HASTE, SHULKING -> 50;
            case SHARPNESS -> 72;
            case FIERY -> 25;
            case KNOCKBACK -> 10;
            case BANE, SMITE -> 24;
            default -> 1;
        };
        if (scale == 1 || rule.requireFull()) return rank * scale;
        int start = rule.fullPoints(rank - 1);
        return (rank - 1) * scale + Math.ceilDiv((points - start) * scale, rule.fullPoints(rank) - start);
    }

    public int rank(String id) {
        var upgrade = TraitRegistry.upgrade(id);
        return upgrade == null ? amounts.getOrDefault(id, 0) : upgrade.level(points(upgrade));
    }

    record Active(TraitRegistry.Behavior behavior, int level) {}

    Stream<Active> triggered(String trigger) {
        return amounts.entrySet().stream().mapMulti((entry, output) -> {
            if (TraitRegistry.definition(entry.getKey()) instanceof TraitRegistry.Behavior behavior
                    && behavior.trigger().equals(trigger)) output.accept(new Active(behavior, entry.getValue()));
        });
    }

    void displayMaterials(Consumer<Component> output) {
        amounts.forEach((id, rank) -> {
            var definition = TraitRegistry.definition(id);
            if (definition instanceof Upgrade) return;
            var trait = definition == null ? GuideTrait.builtin(id, rank * 5).withLevel(rank) : definition.guideTrait(rank);
            output.accept(trait.coloredName());
        });
    }

    static int limit(String id, int level) {
        var upgrade = TraitRegistry.upgrade(id);
        if (upgrade != null) return level;
        int maxLevel = switch (id) {
            case "xp_mend", "collect", "vein", "autosmelt", "squeaky", "alien",
                 "hovering", "breakable", "freezing", "endspeed", "splitting" -> 1;
            case "guard_always", "guard_projectile", "guard_magic", "guard_fall",
                 "guard_explosion", "guard_melee", "guard_fire" -> 80;
            default -> Integer.MAX_VALUE;
        };
        return Math.min(level, maxLevel);
    }

    boolean compatible(ItemStack stack) {
        int exclusive = Integer.signum(points(Upgrade.SILKTOUCH)) + Integer.signum(points(Upgrade.LUCK))
            + Integer.signum(points(Upgrade.BLASTING));
        return damageModifierTypes() <= Math.max(1, of(stack).damageModifierTypes())
            && exclusive <= 1
            && (exclusive == 0 || rank("squeaky") == 0)
            && (rank("autosmelt") == 0 || rank("squeaky") == 0
                && points(Upgrade.SILKTOUCH) == 0 && points(Upgrade.BLASTING) == 0)
            && enchantmentsCompatible(stack);
    }

    private int damageModifierTypes() {
        return Integer.signum(points(Upgrade.SHARPNESS)) + Integer.signum(points(Upgrade.SMITE))
            + Integer.signum(points(Upgrade.BANE));
    }

    private boolean enchantmentsCompatible(ItemStack tool) {
        var enchantments = tool.getTagEnchantments();
        if((points(Upgrade.LUCK) > 0 || points(Upgrade.BLASTING) > 0) && enchantments.keySet().stream().anyMatch(e ->
            e.is(net.minecraft.world.item.enchantment.Enchantments.SILK_TOUCH))) return false;
        return points(Upgrade.SILKTOUCH) == 0 && points(Upgrade.BLASTING) == 0 || enchantments.keySet().stream().noneMatch(e ->
            e.is(net.minecraft.world.item.enchantment.Enchantments.FORTUNE) || e.is(net.minecraft.world.item.enchantment.Enchantments.LOOTING));
    }

    public int durability(int base) {
        long result = (long) base + strength(Upgrade.DIAMOND) * 500L + strength(Upgrade.EMERALD) * (base / 2L)
            + strength(Upgrade.NETHERITE) * (base / 5L);
        return (int) Math.clamp(result, 1L, Integer.MAX_VALUE);
    }

    public ToolMaterial harvest(ToolMaterial base) {
        if (strength(Upgrade.NETHERITE) > 0) return ToolMaterial.NETHERITE;
        int level = harvestRank(base);
        if(strength(Upgrade.EMERALD) > 0 && level < 2) level++;
        if(strength(Upgrade.DIAMOND) > 0 && level < 3) level++;
        return switch(level) {
            case 4 -> ToolMaterial.NETHERITE;
            case 3 -> ToolMaterial.DIAMOND;
            case 2 -> ToolMaterial.IRON;
            case 1 -> ToolMaterial.STONE;
            default -> base;
        };
    }

    public float miningSpeed(float base) {
        float speed = base * (1F + 0.25F * strength(Upgrade.NETHERITE)) + strength(Upgrade.DIAMOND) * 0.5F;
        int haste = strength(Upgrade.HASTE);
        for(int i = 0; i < haste; i++) {
            speed += speed <= 15F ? 0.15F - 0.05F * speed / 15F
                : speed <= 25F ? 0.1F - 0.05F * (speed - 15F) / 10F : 0.05F;
        }
        speed += (haste / 50) * 0.5F;
        return strength(Upgrade.SILKTOUCH) > 0 ? Math.max(1F, speed - 3F) : speed;
    }

    public float attack(float base) {
        float damage = base * (1F + 0.2F * strength(Upgrade.NETHERITE));
        int sharpness = strength(Upgrade.SHARPNESS);
        for(int i = 0; i < sharpness; i++) {
            damage += damage <= 10F ? 0.05F - 0.025F * damage / 10F
                : damage <= 20F ? 0.025F - 0.01F * damage / 20F : 0.015F;
        }
        damage += (sharpness / 72) * 0.25F + strength(Upgrade.DIAMOND);
        return strength(Upgrade.SILKTOUCH) > 0 ? Math.max(1F, damage - 3F) : damage;
    }

    public void applyNetheriteItemResistance(ItemStack equipment) {
        var component = net.minecraft.core.component.DataComponents.DAMAGE_RESISTANT;
        var resistance = Items.NETHERITE_INGOT.getDefaultInstance().get(component);
        if (resistance == null) return;
        if (strength(Upgrade.NETHERITE) > 0) equipment.set(component, resistance);
        else if (resistance.equals(equipment.get(component))) equipment.remove(component);
    }

    public float attackSpeed(ToolType type) {
        return type.attackSpeed() * (type == ToolType.AXE || type == ToolType.SWORD ? 1F + 0.004F * strength(Upgrade.HASTE) : 1F);
    }

    int additionalWidth(ToolType type) {
        return type == ToolType.MATTOCK ? strength(Upgrade.HARVEST_WIDTH) + strength(Upgrade.HARVEST_HEIGHT)
            : strength(Upgrade.HARVEST_WIDTH) * (type.miningDepth() > 0 ? 2 : 1);
    }

    int additionalHeight(ToolType type) {
        return type == ToolType.MATTOCK ? strength(Upgrade.HARVEST_WIDTH) + strength(Upgrade.HARVEST_HEIGHT)
            : strength(Upgrade.HARVEST_HEIGHT) * (type.miningDepth() > 0 ? 2 : 1);
    }

    public void displayUpgrades(Consumer<Component> output) {
        for(Upgrade upgrade : TraitRegistry.upgrades()) {
            int points = points(upgrade);
            if(points == 0 || upgrade == Upgrade.CREATIVE) continue;
            if(upgrade.recipe().requireFull()) {
                int level = upgrade.level(points);
                int next = upgrade.fullPoints(level + 1);
                output.accept(Component.translatable("tooltip.masterforge.modifier_progress",
                    upgrade.guideTrait().coloredName(), level, points, next));
            } else if(upgrade == Upgrade.REINFORCED && strength(upgrade) == 5) {
                output.accept(Component.translatable("modifier.masterforge.unbreakable"));
            } else {
                var name = upgrade.guideTrait().coloredName();
                int level = upgrade.level(points);
                int start = upgrade.fullPoints(level - 1);
                int cost = upgrade.fullPoints(level) - start;
                output.accept(cost == 1 && upgrade.levels() == 1 ? name
                    : cost == 1 ? Component.translatable("tooltip.masterforge.modifier_level", name, level)
                    : Component.translatable("tooltip.masterforge.modifier_progress", name, level, points - start, cost));
            }
        }
    }
}