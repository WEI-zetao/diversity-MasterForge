package community.masterforge.tool;

import community.masterforge.registry.ModDataComponents;
import community.masterforge.registry.ModEntities;
import community.masterforge.registry.ModItems;
import community.masterforge.registry.ModMobEffects;
import community.masterforge.MasterForge;
import java.util.ArrayList;
import java.util.EnumSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.function.Consumer;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.ComponentUtils;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageTypes;
import net.minecraft.world.damagesource.DamageType;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.EquipmentSlotGroup;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.neoforged.neoforge.event.ItemAttributeModifierEvent;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.event.level.BlockDropsEvent;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;
import net.neoforged.neoforge.event.entity.living.LivingExperienceDropEvent;
import net.neoforged.neoforge.event.entity.living.LivingDamageEvent;

@EventBusSubscriber(modid = MasterForge.MOD_ID)
public final class MaterialTraits {
    private static final ResourceKey<DamageType> CACTUS_THORNS =
        ResourceKey.create(Registries.DAMAGE_TYPE, Identifier.fromNamespaceAndPath(MasterForge.MOD_ID, "cactus_thorns"));

    private MaterialTraits() {}

    @SubscribeEvent
    public static void attributeBonuses(ItemAttributeModifierEvent event) {
        var stack = event.getItemStack();
        var parts = stack.get(ModDataComponents.COMPOSITION.get());
        if (parts == null || stack.getOrDefault(ModDataComponents.BROKEN.get(), false)) return;
        EquipmentSlotGroup slot;
        if (stack.getItem() instanceof ModularArmor armor) slot = EquipmentSlotGroup.bySlot(armor.armorSlot());
        else if (stack.getItem() instanceof ModularTool) slot = EquipmentSlotGroup.MAINHAND;
        else return;
        var traits = TraitLevels.forParts(stack, parts);
        int lightweight = traits.rank("lightweight");
        // All slots add fractions of the same base attack speed.
        if (lightweight > 0) event.addModifier(Attributes.ATTACK_SPEED,
            new AttributeModifier(Identifier.fromNamespaceAndPath(MasterForge.MOD_ID, "lightweight_" + slot.getSerializedName()),
                .1D * lightweight, AttributeModifier.Operation.ADD_MULTIPLIED_BASE), slot);
        if (stack.getItem() instanceof ModularArmor && traits.rank("fractured") > 0)
            event.addModifier(Attributes.ATTACK_DAMAGE,
                new AttributeModifier(Identifier.fromNamespaceAndPath(MasterForge.MOD_ID, "fractured_" + slot.getSerializedName()),
                    1.5D * traits.rank("fractured"), AttributeModifier.Operation.ADD_VALUE), slot);
    }

    static int lightweight(ItemStack stack, ToolComposition parts, LivingEntity owner) {
        return equipped(stack, owner).rank("lightweight");
    }

    static void ecological(ItemStack stack, ToolComposition parts, ServerLevel level, net.minecraft.world.entity.Entity owner) {
        if (!stack.isDamaged() || stack.getOrDefault(ModDataComponents.BROKEN.get(), false)
                || !(owner instanceof LivingEntity living) || living.getUseItem() == stack) return;
        int rank = TraitLevels.of(stack).rank("ecological");
        if (rank > 0 && level.getRandom().nextInt(800) == 0)
            stack.setDamageValue(Math.max(0, stack.getDamageValue() - rank));
    }

    static int adjustWear(ItemStack stack, ToolComposition parts, int amount) {
        var traits = TraitLevels.forParts(stack, parts);
        var random = java.util.concurrent.ThreadLocalRandom.current();
        if (stack.isDamaged() && traits.rank("dense") > 0) {
            float wear = .75F * stack.getDamageValue() / stack.getMaxDamage();
            if (random.nextDouble() < 1 - Math.pow(1 - wear * wear * wear, traits.rank("dense")))
                amount -= Math.max(1, amount / 2);
        }
        int durable = traits.rank("duritae");
        if (durable > 0 && random.nextDouble() < 1 - Math.pow(.88, durable)) return 0;
        for (int i = traits.rank("duritos"); i > 0 && amount > 0; i--) {
            float roll = random.nextFloat();
            if (roll < .1F) amount = (int)Math.min(Integer.MAX_VALUE, (long)amount * 2);
            else if (roll < .5F) return 0;
        }
        return amount;
    }

    static TraitLevels equipped(ItemStack tool, LivingEntity owner) {
        var result = new TraitLevels();
        if (tool != null) result.merge(TraitLevels.of(tool));
        if (owner != null) for (var slot : ModularArmor.SLOTS) {
            var stack = owner.getItemBySlot(slot);
            if (stack.getItem() instanceof ModularArmor && !stack.getOrDefault(ModDataComponents.BROKEN.get(), false)
                    && stack.has(ModDataComponents.COMPOSITION.get())) result.merge(TraitLevels.of(stack));
        }
        return result;
    }

    public static int repair(ItemStack stack, ToolComposition composition, int amount) {
        return amount + amount * 5 * TraitLevels.forParts(stack, composition).rank("cheap") / 100;
    }

    public static float baseAttack(ItemStack stack, ToolComposition composition, ToolType type) {
        float fractured = TraitLevels.forParts(stack, composition).rank("fractured") * 1.5F;
        return (type.attack(composition) + type.attackBonus() + fractured) * type.damageMultiplier();
    }

    private static final java.util.List<java.util.function.Function<Material, java.util.List<Component>>> GUIDE_TRAITS =
        new java.util.ArrayList<>();

    public static void registerGuideTraits(java.util.function.Function<Material, java.util.List<Component>> provider) {
        GUIDE_TRAITS.add(provider);
    }

    public static void addGuideTraits(Material material, Consumer<Component> output) {
        guideTraits(material).forEach(trait -> output.accept(trait.tooltip()));
    }

    public static java.util.List<GuideTrait> guideTraits(Material material) {
        var result = new java.util.ArrayList<GuideTrait>();
        guideTraitsByPart(material).stream().flatMap(row -> row.traits().stream()).distinct().forEach(result::add);
        return result;
    }

    public enum PartRole {
        HEAD, HANDLE, OTHER, BOW_LIMB, BOWSTRING, BOW_GRIP, HELMET_CORE, CHESTPLATE_CORE, LEGGINGS_CORE, BOOTS_CORE, ARMOR_PLATING, ARMOR_TRIM, ARROW_SHAFT, FLETCHING;

        public Component label() {
            if(this != HEAD && this != HANDLE && this != OTHER)
                return Component.translatable("part.masterforge." + name().toLowerCase(java.util.Locale.ROOT));
            return Component.translatable("book.masterforge.material_catalog.role." + name().toLowerCase(java.util.Locale.ROOT));
        }

        public boolean supports(Material material) {
            for (var type : ToolType.values()) {
                for (var kind : type.parts())
                    if (of(type, kind) == this && kind.supports(material)) return true;
            }
            for (var kind : ToolPartItem.Kind.values())
                if (kind.isArmor() && kind.name().equals(name()) && kind.supports(material)) return true;
            return false;
        }

        private static PartRole of(ToolType type, ToolPartItem.Kind part) {
            if (part == ToolPartItem.Kind.BOW_LIMB || part == ToolPartItem.Kind.BOW_GRIP
                    || part == ToolPartItem.Kind.BOWSTRING || part == ToolPartItem.Kind.ARROW_SHAFT
                    || part == ToolPartItem.Kind.FLETCHING) return valueOf(part.name());
            if (type.isHeadPart(part)) return HEAD;
            return switch (part) {
                case HANDLE, TOUGH_HANDLE -> HANDLE;
                default -> OTHER;
            };
        }
    }

    public record PartTraits(PartRole role, boolean supported, List<GuideTrait> traits) {}

    public static List<PartTraits> guideTraitsByPart(Material material) {
        var shared = new ArrayList<GuideTrait>();
        addProvidedGuideTraits(material, shared);
        var rows = new ArrayList<PartTraits>();
        for (var role : PartRole.values()) {
            var supported = EnumSet.noneOf(ToolPartItem.Kind.class);
            var traits = new LinkedHashMap<GuideTrait, EnumSet<ToolPartItem.Kind>>();
            for (var type : ToolType.values()) {
                for (var part : type.parts()) {
                    if (PartRole.of(type, part) != role || !part.supports(material)) continue;
                    supported.add(part);
                    addPartGuideTraits(material, type, part,
                        trait -> traits.computeIfAbsent(trait, ignored -> EnumSet.noneOf(ToolPartItem.Kind.class)).add(part));
                }
            }
            for (var part : ToolPartItem.Kind.values()) {
                if (!part.isArmor() || !part.name().equals(role.name()) || !part.supports(material)) continue;
                supported.add(part);
                addArmorTraits(material, part, t -> traits.computeIfAbsent(t,
                    ignored -> EnumSet.noneOf(ToolPartItem.Kind.class)).add(part));
            }
            var entries = new ArrayList<GuideTrait>();
            traits.forEach((trait, parts) -> {
                if (parts.equals(supported)) {
                    entries.add(trait);
                } else {
                    var partNames = ComponentUtils.formatList(parts,
                        part -> Component.translatable("part.masterforge." + part.id()));
                    var description = trait.description().copy().append("\n")
                        .append(Component.translatable("book.masterforge.material_catalog.applies_to", partNames));
                    entries.add(new GuideTrait(trait.name(), description, trait.color()));
                }
            });
            if (!supported.isEmpty()) entries.addAll(shared);
            rows.add(new PartTraits(role, !supported.isEmpty(), List.copyOf(entries)));
        }
        return rows;
    }

    private static void addArmorTraits(Material material, ToolPartItem.Kind part, Consumer<GuideTrait> output) {
        var role = PackTrait.slot(ArmorDefinition.materialSlot(part));
        for (int i = 0; i < ModularArmor.CORES.size(); i++) {
            if (part.isCore() && ModularArmor.CORES.get(i) != part) continue;
            var def = ModularArmor.item(i).definition().part(part);
            PackTrait.on(material, role, part, def.primary()).map(PackTrait::guideTrait).forEach(output);
        }
    }

    static void addPartNames(Material material, ToolPartItem.Kind part, Consumer<Component> output) {
        // A part can occur in several tools, or twice in the same tool.
        var names = new java.util.LinkedHashSet<Component>();
        for (var type : ToolType.values()) {
            if (type.accepts(part)) addPartGuideTraits(material, type, part, trait -> names.add(trait.coloredName()));
        }
        if (part.isArmor()) addArmorTraits(material, part, trait -> names.add(trait.coloredName()));
        names.forEach(output);
    }

    private static void addPartGuideTraits(Material material, ToolType type, ToolPartItem.Kind part, Consumer<GuideTrait> output) {
        for (int index = 0; index < type.parts().size(); index++) {
            if (type.parts().get(index) == part) {
                var slot = PackTrait.slot(index);
                PackTrait.on(material, slot, part, type.definition().parts().get(index).primary()).map(PackTrait::guideTrait).forEach(output);
            }
        }
    }

    private static void addProvidedGuideTraits(Material material, List<GuideTrait> output) {
        // Older providers supply a single preformatted line.
        GUIDE_TRAITS.forEach(provider -> provider.apply(material).forEach(line -> {
            var parts = line.getString().split("[:：]| · ", 2);
            String name = parts[0].strip();
            var description = parts.length > 1 ? Component.literal(parts[1].strip()) : Component.empty();
            output.add(new GuideTrait(Component.literal(name), description, GuideTrait.defaultColor(name)));
        }));
    }

    public static void addTooltips(ItemStack stack, ToolComposition composition, Consumer<Component> output) {
        var embossment = stack.get(ModDataComponents.EMBOSSMENT.get());
        if(embossment != null) output.accept(Component.translatable("tooltip.masterforge.embossment",
            embossment.material().coloredName()));
        TraitLevels.of(stack).displayMaterials(output);
    }

    private static ToolComposition meleeComposition(DamageSource source) {
        if(!source.isDirect() || (!source.is(DamageTypes.PLAYER_ATTACK) && !source.is(DamageTypes.MOB_ATTACK))) return null;
        ItemStack weapon = source.getWeaponItem();
        if(weapon == null || !(weapon.getItem() instanceof ModularTool)
            || weapon.getOrDefault(ModDataComponents.BROKEN.get(), false)) return null;
        return weapon.get(ModDataComponents.COMPOSITION.get());
    }

    @SubscribeEvent
    public static void onMeleeDamage(LivingIncomingDamageEvent event) {
        PackTrait.guard(event);
        ToolComposition composition = meleeComposition(event.getSource());
        if(composition == null || event.getAmount() <= 0F) return;
        var traits = TraitLevels.of(event.getSource().getWeaponItem());
        if(traits.rank("squeaky") > 0) {
            var attacker = event.getSource().getEntity();
            if(attacker != null) attacker.playSound(SoundEvents.SLIME_SQUISH_SMALL, 1F, 1.3F);
            event.setCanceled(true);
            return;
        }
        var weapon = event.getSource().getWeaponItem();
        var target = event.getEntity();
        if(weapon.is(ModItems.RAPIER.get())) event.addReductionModifier(
            net.neoforged.neoforge.common.damagesource.DamageContainer.Reduction.ARMOR, (damage, reduction) -> reduction * .5F);
        var attacker = event.getSource().getEntity() instanceof LivingEntity owner ? owner : null;
        float extra = ModifierCombat.damageBonus(weapon, target)
            + damageBonus(weapon, equipped(weapon, attacker), attacker, target, event.getAmount());
        if(extra != 0F) event.setAmount(Math.max(0, event.getAmount() + extra));
    }

    @SubscribeEvent
    public static void protectWithArmor(LivingDamageEvent.Pre event) {
        float damage = event.getNewDamage();
        if (damage <= 0F) return;
        float protection = ModularArmor.damageProtection(event.getEntity(), event.getSource());
        if (protection > 0F) event.setNewDamage(damage * (1F - protection));
    }

    private static TraitLevels projectileLevels(List<ItemStack> attacks, LivingEntity owner) {
        var levels = equipped(null, owner);
        for (var stack : attacks) {
            var parts = stack.get(ModDataComponents.COMPOSITION.get());
            if (parts != null) levels.merge(TraitLevels.of(stack));
        }
        return levels;
    }

    static float projectileBonus(List<ItemStack> attacks, LivingEntity owner, LivingEntity target, float damage) {
        return damageBonus(attacks.getFirst(), projectileLevels(attacks, owner), owner, target, damage);
    }

    private static float damageBonus(ItemStack weapon, TraitLevels levels, LivingEntity attacker, LivingEntity target, float damage) {
        float extra = target.isOnFire() ? damage * .35F * levels.rank("superheat") : 0F;
        int wear = weapon.getOrDefault(ModDataComponents.SHOT_WEAR.get(), weapon.getDamageValue());
        extra += levels.rank("serrated") * (float)(Math.log1p(wear / 72D) * 2);
        extra += levels.rank("jagged") * Math.clamp((float) wear / Math.max(1, weapon.getMaxDamage()), 0F, 1F);
        if (!target.fireImmune()) extra += 4F * levels.rank("hellish");
        if (attacker != null && levels.rank("aridiculous") > 0)
            extra += 2F * aridBonus(attacker, attacker.blockPosition()) * levels.rank("aridiculous");
        if (target.getArmorValue() == 0) extra += damage * .05F * levels.rank("crude");
        if (levels.rank("splintering") > 0) {
            MobEffectInstance splinters = target.getEffect(ModMobEffects.SPLINTERED);
            if (splinters != null) extra += .3F * (splinters.getAmplifier() + 1);
        }
        if (target.getHealth() == target.getMaxHealth()) extra += damage * .5F * levels.rank("coldblooded");
        if (attacker != null) extra += levels.rank("insatiable") * effectLevel(attacker, ModMobEffects.INSATIABLE) / 3F;
        return extra;
    }

    @SubscribeEvent
    public static void onMeleeHit(LivingDamageEvent.Post event) {
        if(event.getHealthDamage() <= 0F) return;
        retaliate(event);
        igniteAttacker(event);
        ToolComposition composition = meleeComposition(event.getSource());
        var source = event.getSource().getEntity() instanceof LivingEntity owner ? owner : null;
        TraitLevels levels;
        if (event.getSource().getDirectEntity() instanceof net.minecraft.world.entity.projectile.arrow.AbstractArrow arrow) {
            var attacks = RangedCombat.parts(arrow);
            if (attacks.isEmpty()) return;
            levels = projectileLevels(attacks, source);
        } else {
            if (composition == null) return;
            levels = equipped(event.getSource().getWeaponItem(), source);
        }
        if(levels.rank("enderference") > 0
            && event.getEntity() instanceof net.minecraft.world.entity.monster.Enderman) {
            event.getEntity().addEffect(new MobEffectInstance(ModMobEffects.ENDERFERENCE, 100 * levels.rank("enderference"), 0), event.getSource().getEntity());
        }
        if(event.getSource().getEntity() instanceof LivingEntity attacker) {
            PackTrait.hit(levels, attacker, event.getEntity());
            if(composition != null) {
                ModifierCombat.onHit(event.getSource().getWeaponItem(), attacker, event.getEntity(), event.getHealthDamage());
            }
            if(levels.rank("insatiable") > 0) boost(attacker, ModMobEffects.INSATIABLE, 100, 10);
            if(!event.getEntity().isAlive()) {
                if(attacker.level() instanceof ServerLevel level) {
                    var position = event.getEntity().position();
                    spawnSlime(attacker, levels, level, position);
                    dropBacon(attacker, levels, level, position, .05F);
                }
                return;
            }
            applyMagnetism(attacker, levels);
            if(levels.rank("prickly") > 0) {
                float extra = Math.max(0F, 0.5F + (float) attacker.getRandom().nextGaussian() * 0.75F);
                traitDamage(attacker, event.getEntity(), extra * levels.rank("prickly"));
            }
        }
        if(levels.rank("splintering") == 0) return;
        var target = event.getEntity();
        var previous = target.getEffect(ModMobEffects.SPLINTERED);
        int amplifier = Math.min(5, (previous == null ? -1 : previous.getAmplifier()) + levels.rank("splintering"));
        target.addEffect(new MobEffectInstance(ModMobEffects.SPLINTERED, 40, amplifier, false, true, false),
            event.getSource().getEntity());
    }

    @SubscribeEvent
    public static void onEnderTeleport(net.neoforged.neoforge.event.entity.EntityTeleportEvent.EnderEntity event) {
        if(event.getEntityLiving().hasEffect(ModMobEffects.ENDERFERENCE)) event.setCanceled(true);
    }

    private static void dropBacon(LivingEntity owner, TraitLevels levels, ServerLevel level,
                                  net.minecraft.world.phys.Vec3 position, float chance) {
        if(levels.rank("baconlicious") == 0 || owner.getRandom().nextFloat() >= chance * levels.rank("baconlicious")
            || !level.getGameRules().get(net.minecraft.world.level.gamerules.GameRules.MOB_DROPS)) return;
        var bacon = new net.minecraft.world.entity.item.ItemEntity(level, position.x, position.y, position.z,
            ModItems.BACON.get().getDefaultInstance());
        bacon.setDefaultPickUpDelay();
        level.addFreshEntity(bacon);
    }

    static void eatHeldTool(ItemStack tool, Player player, ServerLevel level) {
        var hand = net.minecraft.world.entity.EquipmentSlot.MAINHAND;
        var food = player.getFoodData();
        if(!food.needsFood() || player.hasInfiniteMaterials() || player.getMainHandItem() != tool
            || tool.getMaxDamage() - tool.getDamageValue() < 5) return;
        float chance = player.getHealth() < player.getMaxHealth() ? .03F : .01F;
        if(food.getFoodLevel() <= 10) chance += (10 - food.getFoodLevel()) * .0025F - food.getSaturationLevel() * .005F;
        if(player.getRandom().nextFloat() >= chance * TraitLevels.of(tool).rank("tasty")) return;
        food.eat(1, 0F);
        tool.hurtAndBreak(5, player, hand);
        level.playSound(null, player.blockPosition(), SoundEvents.GENERIC_EAT.value(), net.minecraft.sounds.SoundSource.PLAYERS, .8F, 1F);
    }

    private static void igniteAttacker(LivingDamageEvent.Post event) {
        if(!(event.getEntity() instanceof Player defender)
            || !(event.getSource().getEntity() instanceof LivingEntity attacker) || attacker == defender) return;
        var held = defender.getMainHandItem();
        var parts = held.get(ModDataComponents.COMPOSITION.get());
        var active = parts != null && held.getItem() instanceof ModularTool && !held.getOrDefault(ModDataComponents.BROKEN.get(), false)
            ? held : null;
        int rank = equipped(active, defender).rank("flammable");
        if (rank > 0) attacker.igniteForSeconds(3 * rank);
    }

    private static void spawnSlime(LivingEntity owner, TraitLevels levels, ServerLevel level,
                                   net.minecraft.world.phys.Vec3 position) {
        for (int i = 0; i < levels.rank("slimey"); i++) {
            spawnSmallSlime(owner, level, position, net.minecraft.world.entity.EntityTypes.SLIME);
        }
        for (int i = 0; i < levels.rank("blue_slimey"); i++) {
            spawnSmallSlime(owner, level, position, ModEntities.BLUE_SLIME.get());
        }
    }

    private static void spawnSmallSlime(LivingEntity owner, ServerLevel level, net.minecraft.world.phys.Vec3 position,
            net.minecraft.world.entity.EntityType<net.minecraft.world.entity.monster.cubemob.Slime> type) {
        if(owner.getRandom().nextFloat() >= .0033F) return;
        var slime = type.create(level, net.minecraft.world.entity.EntitySpawnReason.TRIGGERED);
        if(slime == null) return;
        slime.setSize(1, true);
        slime.setPos(position);
        level.addFreshEntity(slime);
    }

    @SubscribeEvent
    public static void magmaSlimeDrop(net.neoforged.neoforge.event.entity.living.LivingDropsEvent event) {
        if(!(event.getEntity() instanceof net.minecraft.world.entity.monster.cubemob.MagmaCube magma)
            || magma.getSize() != 1 || !event.isRecentlyHit() || !magma.getRandom().nextBoolean()
            || !(magma.level() instanceof ServerLevel level)
            || !level.getGameRules().get(net.minecraft.world.level.gamerules.GameRules.MOB_DROPS)) return;
        event.getDrops().add(new net.minecraft.world.entity.item.ItemEntity(level, magma.getX(), magma.getY(), magma.getZ(),
            new ItemStack(ModItems.MAGMA_SLIMEBALL.get())));
    }

    @SubscribeEvent
    public static void suppressFireDamage(net.neoforged.neoforge.event.entity.living.LivingShieldBlockEvent event) {
        if(!event.getBlocked() || !(event.getEntity() instanceof Player player)) return;
        var tool = player.getItemBlockingWith();
        var parts = tool == null ? null : tool.get(ModDataComponents.COMPOSITION.get());
        if(parts == null || TraitLevels.of(tool).rank("flammable") == 0 || tool.getOrDefault(ModDataComponents.BROKEN.get(), false)) return;
        if(event.getDamageSource().getEntity() instanceof LivingEntity attacker && attacker != player) attacker.igniteForSeconds(3 * equipped(tool, player).rank("flammable"));
        if(event.getDamageSource().is(net.minecraft.tags.DamageTypeTags.IS_FIRE)) {
            event.setBlockedDamage(event.getOriginalBlockedDamage());
        }
    }

    private static void retaliate(LivingDamageEvent.Post event) {
        if(event.getSource().is(CACTUS_THORNS) || event.getSource().is(DamageTypes.THORNS)
            || !(event.getEntity() instanceof Player defender)
            || !(event.getSource().getEntity() instanceof LivingEntity attacker) || attacker == defender) return;
        if (event.getInflictedDamage() <= 0F) return;
        ItemStack guard = defender.getMainHandItem();
        float damage = 0F;
        var composition = guard.get(ModDataComponents.COMPOSITION.get());
        if (guard.getItem() instanceof ModularTool tool && !guard.getOrDefault(ModDataComponents.BROKEN.get(), false)
                && composition != null && TraitLevels.of(guard).rank("spiky") > 0) {
            damage = (1F + baseAttack(guard, composition, tool.type)) * 0.5F * TraitLevels.of(guard).rank("spiky");
        }
        for (var slot : ModularArmor.SLOTS) {
            var stack = defender.getItemBySlot(slot);
            var parts = stack.get(ModDataComponents.COMPOSITION.get());
            if (stack.getItem() instanceof ModularArmor && parts != null
                    && !stack.getOrDefault(ModDataComponents.BROKEN.get(), false)
                    && TraitLevels.of(stack).rank("spiky") > 0) {
                damage += 0.5F * TraitLevels.forParts(stack, parts).rank("spiky");
            }
        }
        traitDamage(defender, attacker, damage);
    }

    static void traitDamage(LivingEntity owner, LivingEntity target, float amount) {
        if(amount <= 0F || !target.isAlive() || !(target.level() instanceof ServerLevel level)) return;
        var type = level.registryAccess().lookupOrThrow(Registries.DAMAGE_TYPE).getOrThrow(CACTUS_THORNS);
        int cooldown = target.damageCooldownTime;
        target.hurtServer(level, new DamageSource(type, owner), amount);
        target.damageCooldownTime = cooldown;
    }

    @SubscribeEvent public static void miningSpeed(net.neoforged.neoforge.event.entity.player.PlayerEvent.BreakSpeed event) {
        Player player = event.getEntity();
        var tool = player.getMainHandItem();
        if(!(tool.getItem() instanceof ModularTool) || tool.getOrDefault(ModDataComponents.BROKEN.get(), false)) return;
        var composition = tool.get(ModDataComponents.COMPOSITION.get());
        if(composition == null) return;
        var levels = equipped(tool, player);
        float bonus = 0;
        if(levels.rank("aquadynamic") > 0) {
            bonus += 1F + (player.isInWater() ? 5.5F : 0F);
            if(player.level().isRaining()) bonus += rainfall(player) / 1.6F;
            bonus *= levels.rank("aquadynamic");
        }
        if(levels.rank("aridiculous") > 0) bonus += levels.rank("aridiculous") * aridBonus(player, event.getPosition().orElse(player.blockPosition())) / 10F;
        if(levels.rank("momentum") > 0) bonus += levels.rank("momentum") * effectLevel(player, ModMobEffects.MOMENTUM) / 80F;
        float speed = event.getNewSpeed();
        float base = tool.getDestroySpeed(event.getState());
        if (base > 1F) {
            // BreakSpeed already includes haste, fatigue and environmental multipliers.
            float efficient = base + (float) player.getAttributeValue(net.minecraft.world.entity.ai.attributes.Attributes.MINING_EFFICIENCY);
            speed += event.getOriginalSpeed() / efficient * PackTrait.efficiencyBonus(levels);
        }
        speed += event.getOriginalSpeed() * bonus;
        speed *= 1F + .1F * levels.rank("lightweight");
        var state = event.getState();
        if(levels.rank("crumbling") > 0 && !state.requiresCorrectToolForDrops()) {
            speed *= ((ModularTool)tool.getItem()).type.miningSpeed(composition) * .5F * levels.rank("crumbling");
        }
        if(levels.rank("unnatural") > 0 && tool.isCorrectToolForDrops(state)) {
            int required = state.is(net.minecraft.tags.BlockTags.INCORRECT_FOR_DIAMOND_TOOL) ? 4
                : state.is(net.minecraft.tags.BlockTags.INCORRECT_FOR_IRON_TOOL) ? 3
                : state.is(net.minecraft.tags.BlockTags.INCORRECT_FOR_STONE_TOOL) ? 2
                : state.is(net.minecraft.tags.BlockTags.INCORRECT_FOR_WOODEN_TOOL) ? 1 : 0;
            speed += levels.rank("unnatural") * Math.max(0, ToolModifiers.harvestRank(ToolModifiers.harvestLevel(tool, composition)) - required);
        }
        if (levels.rank("stonebound") > 0 && tool.isCorrectToolForDrops(state)) {
            float wear = (float) tool.getDamageValue() / Math.max(1, tool.getMaxDamage());
            speed *= 1F + 0.25F * levels.rank("stonebound") * Math.clamp(wear, 0F, 1F);
        }
        event.setNewSpeed(Math.max(0F, speed));
    }

    private static float rainfall(LivingEntity holder) {
        var biome = holder.level().getBiome(holder.blockPosition()).value();
        return biome.getModifiedClimateSettings().downfall();
    }

    private static float aridBonus(LivingEntity holder, net.minecraft.core.BlockPos pos) {
        var biome = holder.level().getBiome(pos).value();
        float rain = biome.getModifiedClimateSettings().downfall();
        float wet = holder.level().isRaining() ? rain / 2F : 0;
        return (float)(Math.pow(1.25, 3D * (.5F + biome.getBaseTemperature() - rain)) - 1.25D) - wet;
    }

    @SubscribeEvent
    public static void onBlockDrops(BlockDropsEvent event) {
        if(!(event.getBreaker() instanceof LivingEntity owner) || !(event.getTool().getItem() instanceof ModularTool)
            || event.getTool().getOrDefault(ModDataComponents.BROKEN.get(), false)) return;
        var composition = event.getTool().get(ModDataComponents.COMPOSITION.get());
        if(composition == null) return;
        var levels = equipped(event.getTool(), owner);
        applyMagnetism(owner, levels);
        if(levels.rank("momentum") > 0) {
            float speed = event.getTool().getDestroySpeed(event.getState());
            boost(owner, ModMobEffects.MOMENTUM, Math.max(1, (int)(300F / Math.max(.1F, speed))), 32);
        }
        if(event.getTool().isCorrectToolForDrops(event.getState())) {
            spawnSlime(owner, levels, event.getLevel(), net.minecraft.world.phys.Vec3.atBottomCenterOf(event.getPos()));
        }
        if(event.getLevel().getGameRules().get(net.minecraft.world.level.gamerules.GameRules.BLOCK_DROPS)) {
            dropBacon(owner, levels, event.getLevel(), net.minecraft.world.phys.Vec3.atCenterOf(event.getPos()), .005F);
        }
        ToolModifiers.rewardLuck(event.getTool(), owner.getRandom(), 1);
        if(levels.rank("autosmelt") > 0 && !ToolModifiers.hasSilkTouch(event.getTool())
            && event.getTool().isCorrectToolForDrops(event.getState())) smeltDrops(event);
        if(owner instanceof Player && levels.rank("established") > 0) {
            int xp = event.getDroppedExperience();
            if(owner.getRandom().nextFloat() < (xp == 0 ? 0.03F : 0.33F)) event.setDroppedExperience(xp + levels.rank("established"));
        }
        PackTrait.mined(levels, composition, owner, event);
    }

    private static void smeltDrops(BlockDropsEvent event) {
        var level = event.getLevel();
        int xp = 0;
        var additionalDrops = new java.util.ArrayList<net.minecraft.world.entity.item.ItemEntity>();
        for(var drop : event.getDrops()) {
            var input = new net.minecraft.world.item.crafting.SingleRecipeInput(drop.getItem().copyWithCount(1));
            var recipe = level.recipeAccess().getRecipeFor(net.minecraft.world.item.crafting.RecipeType.SMELTING, input, level);
            if(recipe.isEmpty()) continue;
            var smelted = recipe.get().value().assemble(input);
            if(smelted.isEmpty()) continue;
            int inputCount = drop.getItem().getCount();
            // Fortune has already determined the number of items in this drop.
            long remaining = (long) smelted.getCount() * inputCount;
            int stackLimit = smelted.getMaxStackSize();
            int firstCount = (int) Math.min(stackLimit, remaining);
            drop.setItem(smelted.copyWithCount(firstCount));
            remaining -= firstCount;
            while (remaining > 0) {
                int count = (int) Math.min(stackLimit, remaining);
                var extra = new net.minecraft.world.entity.item.ItemEntity(level, drop.getX(), drop.getY(), drop.getZ(),
                    smelted.copyWithCount(count));
                extra.setDeltaMovement(drop.getDeltaMovement());
                additionalDrops.add(extra);
                remaining -= count;
            }
            float experience = recipe.get().value().experience() * inputCount;
            xp += (int)experience;
            if(level.getRandom().nextFloat() < experience % 1) xp++;
        }
        event.getDrops().addAll(additionalDrops);
        event.setDroppedExperience(event.getDroppedExperience() + xp);
    }

    @SubscribeEvent
    public static void onMobExperience(LivingExperienceDropEvent event) {
        Player player = event.getAttackingPlayer();
        if(player == null) return;
        ItemStack held = player.getMainHandItem();
        if(!(held.getItem() instanceof ModularTool) || held.getOrDefault(ModDataComponents.BROKEN.get(), false)) return;
        var composition = held.get(ModDataComponents.COMPOSITION.get());
        if(composition == null) return;
        int rank = equipped(held, player).rank("established");
        if (rank == 0) return;
        int xp = event.getDroppedExperience();
        float roll = player.getRandom().nextFloat();
        event.setDroppedExperience(xp == 0 ? (roll < 0.03F ? rank : 0) : rank + Math.round(xp + (xp + roll) * 0.25F * rank));
    }

    static int effectLevel(LivingEntity entity, net.minecraft.core.Holder<net.minecraft.world.effect.MobEffect> effect) {
        var active = entity.getEffect(effect);
        return active == null ? 0 : active.getAmplifier() + 1;
    }

    private static void boost(LivingEntity entity, net.minecraft.core.Holder<net.minecraft.world.effect.MobEffect> effect,
                              int duration, int maximum) {
        int amplifier = Math.min(maximum - 1, effectLevel(entity, effect));
        entity.addEffect(new MobEffectInstance(effect, duration, amplifier, false, false, false));
    }

    private static void applyMagnetism(LivingEntity owner, TraitLevels levels) {
        int level = levels.rank("magnetic");
        if (level > 0) {
            owner.addEffect(new MobEffectInstance(ModMobEffects.MAGNETIC, 30, level - 1, false, false, false));
        }
    }
}
