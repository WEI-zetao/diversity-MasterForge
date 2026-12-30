package community.masterforge.tool;

import community.masterforge.registry.ModDataComponents;
import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import java.util.List;
import java.util.stream.Stream;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.tags.TagKey;
import net.minecraft.core.registries.Registries;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.ItemInstance;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.enchantment.EnchantmentHelper;
import net.minecraft.world.item.enchantment.Enchantments;
import net.minecraft.world.entity.player.Player;
import net.neoforged.neoforge.event.level.BlockDropsEvent;

public record PackTrait(Identifier id, List<Identifier> parts, int level) {

    public PackTrait {
        level = TraitLevels.limit(id.getPath(), level);
    }

    static Identifier part(String path) { return Identifier.fromNamespaceAndPath("masterforge", path); }

    // Old component snapshots used unqualified role names.
    private static final Codec<Identifier> PART = Codec.STRING.comapFlatMap(
        value -> Identifier.read(value.contains(":") ? value : "masterforge:" + value), Identifier::toString);
    private static final Identifier ALL = part("all"), BINDING = part("binding"), EXTRA = part("extra");

    static final Codec<Identifier> TRAIT_ID = Identifier.CODEC.validate(id -> TraitRegistry.contains(id)
        ? com.mojang.serialization.DataResult.success(id)
        : com.mojang.serialization.DataResult.error(() -> "Unknown trait " + id));

    public static final Codec<PackTrait> CODEC = RecordCodecBuilder.create(fields -> fields.group(
        TRAIT_ID.fieldOf("id").forGetter(PackTrait::id),
        PART.listOf(1, 64).fieldOf("parts").forGetter(PackTrait::parts),
        Codec.intRange(0, 100).optionalFieldOf("level", 1).forGetter(PackTrait::level)
    ).apply(fields, PackTrait::new));

    static Identifier slot(int index) {
        return switch (index) {
            case 0 -> part("handle");
            case 1 -> part("head");
            case 2 -> part("binding");
            case 3 -> part("fourth");
            default -> throw new IllegalArgumentException("Invalid tool slot " + index);
        };
    }

    boolean applies(Identifier role) { return parts.contains(ALL) || parts.contains(role); }

    public net.minecraft.network.chat.MutableComponent tooltip() { return guideTrait().tooltip(); }

    GuideTrait guideTrait() { return TraitRegistry.definition(id.getPath()).guideTrait(level); }

    static GuideTrait guideTrait(Identifier id, int level) {
        String key = id.toLanguageKey("trait");
        var name = Component.translatable(key + ".name");
        return new GuideTrait(GuideTrait.leveledName(name, level),
            Component.translatable(key + ".description", level, VeinMining.LIMIT), GuideTrait.defaultColor(key));
    }

    private static final Identifier CAPACITOR = Identifier.parse("masterforge:energy_capacity");

    private static final Identifier PRIMARY = part("primary"), NON_HEAD = part("non_head");

    private boolean matches(Identifier slot, ToolPartItem.Kind kind, boolean primary) {
        return kind == ToolPartItem.Kind.ARMOR_PLATING && parts.contains(part("armor_plate"))
            || kind == ToolPartItem.Kind.ARMOR_TRIM && parts.contains(part("armor_lining"))
            || applies(slot) || parts.contains(kind.identifier()) || parts.contains(primary ? PRIMARY : NON_HEAD)
            || slot.equals(BINDING) && kind != ToolPartItem.Kind.BOWSTRING
                && kind != ToolPartItem.Kind.ARMOR_PLATING && parts.contains(EXTRA);
    }

    static Stream<PackTrait> on(Material material, Identifier slot, ToolPartItem.Kind kind, boolean primary) {
        return resolvePart(material, trait -> trait.matches(slot, kind, primary));
    }

    // Match in JSON order. A later rule can lower or suppress an earlier level on this part alone.
    private static Stream<PackTrait> resolvePart(Material material, java.util.function.Predicate<PackTrait> matches) {
        var resolved = new java.util.LinkedHashMap<Identifier, PackTrait>();
        material.packTraits().filter(matches).forEachOrdered(t -> resolved.put(t.id, t));
        return resolved.values().stream().filter(t -> t.level > 0);
    }

    public static boolean has(Material material, ToolType type, int index, String id) {
        var part = type.definition().parts().get(index);
        return on(material, slot(index), part.item(), part.primary()).anyMatch(t -> t.id.getPath().equals(id));
    }

    static Stream<PackTrait> of(ToolComposition parts, ToolPartItem.Kind core) {
        return combined(Stream.of(on(parts.head(), part("head"), core, true),
            on(parts.handle(), part("handle"), ToolPartItem.Kind.ARMOR_TRIM, false),
            on(parts.binding(), part("binding"), ToolPartItem.Kind.ARMOR_PLATING, false)).flatMap(stream -> stream));
    }

    static Stream<PackTrait> forArmor(ToolComposition parts, ArmorDefinition definition) {
        var inherent = definition.traits().entrySet().stream().map(e -> new PackTrait(e.getKey(), List.of(ALL), e.getValue()));
        var materials = definition.parts().stream().flatMap(part -> on(ArmorDefinition.material(parts, part.item()),
            slot(ArmorDefinition.materialSlot(part.item())), part.item(), part.primary()));
        return combined(Stream.concat(inherent, materials));
    }

    private static Stream<PackTrait> at(ToolComposition parts, ToolType type, int index) {
        Material material = switch(index) {
            case 0 -> parts.handle();
            case 1 -> parts.head();
            case 2 -> parts.binding();
            default -> parts.fourth().orElse(null);
        };
        var part = type.definition().parts().get(index);
        return material == null ? Stream.empty() : on(material, slot(index), part.item(), part.primary());
    }

    public static int energyLevel(ToolComposition parts, ToolType type) {
        return energyLevel(ItemStack.EMPTY, parts, type);
    }

    public static int energyLevel(ItemStack stack, ToolComposition parts, ToolType type) {
        if (parts == null) return 0;
        return contributions(stack, parts, type).filter(t -> t.id.equals(CAPACITOR)).mapToInt(PackTrait::level).sum();
    }

    private static Stream<PackTrait> contributions(ItemInstance stack, ToolComposition parts, ToolType type) {
        var definition = type.definition();
        var inherent = definition.traits().entrySet().stream().map(e -> new PackTrait(e.getKey(), List.of(ALL), e.getValue()));
        var installed = Stream.concat(inherent, java.util.stream.IntStream.range(0, definition.parts().size())
            .boxed().flatMap(i -> at(parts, type, i)));
        if (stack == ItemStack.EMPTY) return installed;
        var donor = stack.get(ModDataComponents.EMBOSSMENT.get());
        if (donor == null) return installed;
        // Repeated kinds (handles, limbs) still contribute just one embossed part.
        var extra = resolvePart(donor.material(), trait -> {
            for (int i = 0; i < definition.parts().size(); i++) {
                var part = definition.parts().get(i);
                if (part.item() == donor.part() && trait.matches(slot(i), donor.part(), part.primary()))
                    return true;
            }
            return false;
        });
        return Stream.concat(installed, extra);
    }

    static Stream<PackTrait> forTool(ItemInstance stack, ToolComposition parts, ToolType type) {
        return combined(contributions(stack, parts, type));
    }

    private static Stream<PackTrait> combined(Stream<PackTrait> traits) {
        return traits.collect(java.util.stream.Collectors.toMap(PackTrait::id, t -> t,
            (a, b) -> new PackTrait(a.id, a.parts, a.level + b.level), java.util.LinkedHashMap::new)).values().stream();
    }

    static void guard(net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent event) {
        if (event.getAmount() <= 0 || event.getSource().is(net.minecraft.tags.DamageTypeTags.BYPASSES_INVULNERABILITY)) return;
        var wearer = event.getEntity();
        var held = wearer.getMainHandItem();
        var parts = held.get(ModDataComponents.COMPOSITION.get());
        var active = parts != null && held.getItem() instanceof ModularTool && !held.getOrDefault(ModDataComponents.BROKEN.get(), false);
        int protection = MaterialTraits.equipped(active ? held : null, wearer).triggered("guard")
            .filter(trait -> matchesDamage(trait.behavior().condition(), event))
            .mapToInt(TraitLevels.Active::level).sum();
        int boundedProtection = Math.clamp(protection, 0, 80);
        if (boundedProtection > 0) event.setAmount(event.getAmount() * (1F - boundedProtection / 100F));
    }

    private static boolean matchesDamage(String condition, net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent event) {
        var damage = event.getSource();
        if (condition.startsWith("#")) {
            return damage.is(TagKey.create(Registries.DAMAGE_TYPE, Identifier.parse(condition.substring(1))));
        }
        if (condition.equals("melee")) {
            return damage.isDirect() && damage.getEntity() instanceof LivingEntity;
        }
        if (condition.equals("magic")) {
            return damage.is(net.minecraft.world.damagesource.DamageTypes.MAGIC)
                || damage.is(net.minecraft.world.damagesource.DamageTypes.INDIRECT_MAGIC);
        }
        return condition.equals("always");
    }

    static float efficiencyBonus(TraitLevels levels) {
        int rank = levels.rank("speedup");
        return rank == 0 ? 0 : .8F * (rank * rank + 1);
    }

    static boolean repairsWithXp(ItemStack stack) {
        if (!stack.isDamaged() || stack.getOrDefault(ModDataComponents.BROKEN.get(), false)) return false;
        var parts = stack.get(ModDataComponents.COMPOSITION.get());
        if (parts == null) return false;
        return TraitLevels.of(stack).rank("xp_mend") > 0;
    }

    // Only pre-migration items with our marker received a free enchantment.
    static void removeLegacyMending(ItemStack stack, ServerLevel level) {
        var marker = ModDataComponents.TRAIT_MENDING.get();
        if (!stack.getOrDefault(marker, false)) return;
        stack.remove(marker);
        var mending = level.registryAccess().lookupOrThrow(Registries.ENCHANTMENT).getOrThrow(Enchantments.MENDING);
        if (stack.getTagEnchantments().getLevel(mending) == 1)
            EnchantmentHelper.updateEnchantments(stack, enchants -> enchants.removeIf(mending::equals));
    }

    static void mined(TraitLevels levels, ToolComposition parts, LivingEntity owner, BlockDropsEvent event) {
        if (event.getState().requiresCorrectToolForDrops() && !event.getTool().isCorrectToolForDrops(event.getState())) return;
        var applicable = levels.triggered("mine").toList();
        applicable.forEach(trait -> {
            switch (trait.behavior().effect()) {
                case "vein" -> { }
                case "collect" -> {
                    if (owner instanceof Player player) {
                        for (var drop : event.getDrops()) player.getInventory().add(drop.getItem());
                        event.getDrops().removeIf(drop -> drop.getItem().isEmpty());
                    }
                }
                case "repair" -> {
                    var held = owner.getMainHandItem();
                    if (held.is(event.getTool().getItem()) && parts.equals(held.get(ModDataComponents.COMPOSITION.get()))
                        && !held.getOrDefault(ModDataComponents.BROKEN.get(), false)
                        && owner.getRandom().nextInt(5) == 0) {
                        held.setDamageValue(Math.max(0, held.getDamageValue() - trait.level()));
                    }
                }
                case "xp" -> {
                    if (event.getDroppedExperience() > 0 && owner.getRandom().nextInt(4) == 0)
                        event.setDroppedExperience(event.getDroppedExperience() + trait.level());
                }
            }
        });
        if (applicable.stream().anyMatch(trait -> trait.behavior().effect().equals("vein"))) VeinMining.start(owner, event);
    }

    static void hit(TraitLevels levels, LivingEntity attacker, LivingEntity target) {
        levels.triggered(target.isAlive() ? "hit" : "kill")
            .forEach(trait -> apply(trait.behavior().effect(), trait.level(), attacker, target));
    }

    private static void apply(String effect, int rank, LivingEntity owner, LivingEntity target) {
        if (target.isAlive() && effect.equals("launch")) {
            target.knockback(rank / 10D, owner.getX() - target.getX(), owner.getZ() - target.getZ(),
                owner.damageSources().mobAttack(owner), 0F);
        }
        if (target.isAlive() && effect.equals("siphon") && owner.getHealth() < owner.getMaxHealth()) {
            owner.heal(rank / 2F);
        }
        if (effect.equals("shockwave") && target.level() instanceof net.minecraft.server.level.ServerLevel level) {
            var center = net.minecraft.world.phys.Vec3.atCenterOf(target.blockPosition());
            level.sendParticles(ParticleTypes.ELECTRIC_SPARK, center.x, center.y, center.z, 30, .8, .45, .8, .1);
            level.getEntitiesOfClass(LivingEntity.class, target.getBoundingBox().inflate(3),
                other -> other != owner && other != target && other.isAlive()
                    && other instanceof net.minecraft.world.entity.monster.Enemy && !owner.isAlliedTo(other))
                .forEach(other -> MaterialTraits.traitDamage(owner, other, rank));
        }
        if (effect.equals("heal")) owner.heal(rank);
    }
}
