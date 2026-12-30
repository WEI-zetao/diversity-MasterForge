package community.masterforge.tool;

import community.masterforge.power.PowerCell;
import community.masterforge.registry.ModDataComponents;
import community.masterforge.registry.ModItems;
import community.masterforge.registry.ModParts;
import community.masterforge.MasterForge;
import community.masterforge.tool.ToolPartItem.Kind;
import java.util.List;
import java.util.function.Consumer;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.EquipmentSlotGroup;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.ItemAttributeModifiers;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.item.crafting.CraftingInput;
import net.minecraft.world.item.equipment.ArmorMaterials;
import net.minecraft.world.item.equipment.ArmorType;
import net.minecraft.world.item.equipment.EquipmentAsset;
import net.minecraft.world.item.equipment.EquipmentAssets;
import net.minecraft.world.item.equipment.Equippable;

public final class ModularArmor extends ModularEquipment {
    static final EquipmentSlot[] SLOTS = {EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET};
    private static final ResourceKey<EquipmentAsset> FORGED_ASSET = ResourceKey.create(EquipmentAssets.ROOT_ID,
        Identifier.fromNamespaceAndPath(MasterForge.MOD_ID, "forged_armor"));
    private final ArmorType type;
    private final EquipmentDefinition.Reference<ArmorDefinition> definition;

    public EquipmentSlot armorSlot() { return type.getSlot(); }

    public ModularArmor(Properties properties, ArmorType type) {
        super(properties.humanoidArmor(ArmorMaterials.LEATHER, type).enchantable(15)
            .component(DataComponents.EQUIPPABLE, Equippable.builder(type.getSlot())
                .setEquipSound(ArmorMaterials.IRON.equipSound()).setAsset(FORGED_ASSET).build()));
        this.type = type;
        definition = new EquipmentDefinition.Reference<>("forged_" + type.getName(), ArmorDefinition.class, ArmorDefinition.CODEC);
    }

    public static final List<Kind> CORES = List.of(
        Kind.HELMET_CORE, Kind.CHESTPLATE_CORE, Kind.LEGGINGS_CORE, Kind.BOOTS_CORE);

    public static ModularArmor item(int index) {
        return switch (index) {
            case 0 -> ModItems.FORGED_HELMET.get();
            case 1 -> ModItems.FORGED_CHESTPLATE.get();
            case 2 -> ModItems.FORGED_LEGGINGS.get();
            case 3 -> ModItems.FORGED_BOOTS.get();
            default -> throw new IllegalArgumentException("Unknown armor slot " + index);
        };
    }

    @Override public ArmorDefinition definition() {
        var value = definition.get();
        if (value.core() != coreKind())
            throw new IllegalStateException("Expected " + coreKind() + " in forged_" + type.getName());
        return value;
    }

    public static List<Kind> parts(int index) {
        return item(index).definition().parts().stream().map(ToolDefinition.Part::item).toList();
    }

    /** One craftable stack per core material for the creative tab and recipe browsers. */
    public static ItemStack example(int index, Material core, List<Material> available) {
        if (!CORES.get(index).supports(core)) return ItemStack.EMPTY;
        var inputs = parts(index).stream().map(kind -> {
            var material = kind.supports(core) ? core : available.stream().filter(kind::supports).findFirst().orElse(null);
            return material == null ? ItemStack.EMPTY : ModParts.part(material, kind);
        }).toList();
        return assembleAtStation(CraftingInput.of(3, 1, inputs), index);
    }

    public Kind coreKind() { return CORES.get(armorIndex()); }

    public static ItemStack assembleAtStation(CraftingInput input, int index) {
        if (index < 0 || index >= CORES.size() || input.ingredientCount() != 3) return ItemStack.EMPTY;
        return assemble(input, CORES.get(index));
    }

    public static ItemStack assemble(CraftingInput input) {
        return assemble(input, null);
    }

    private static ItemStack assemble(CraftingInput input, Kind requiredCore) {
        ItemStack shell = ItemStack.EMPTY;
        var materials = new java.util.EnumMap<Kind, Material>(Kind.class);
        for (var stack : input.items()) {
            if (stack.isEmpty()) continue;
            if (stack.getItem() instanceof ToolPartItem part) {
                var material = ToolPartItem.materialOf(stack, part.material);
                if (!part.kind.isArmor() || !part.kind.supports(material) || materials.put(part.kind, material) != null)
                    return ItemStack.EMPTY;
            } else if (shell.isEmpty() && stack.getItem() instanceof ModularArmor) {
                shell = stack;
            } else return ItemStack.EMPTY;
        }
        if (materials.size() != 3) return ItemStack.EMPTY;
        var coreKind = requiredCore != null ? requiredCore : CORES.stream().filter(materials::containsKey).findFirst().orElse(null);
        if (coreKind == null) return ItemStack.EMPTY;
        var armor = item(CORES.indexOf(coreKind));
        if (armor.definition().parts().stream().anyMatch(p -> !materials.containsKey(p.item()))) return ItemStack.EMPTY;
        var core = materials.get(coreKind);
        var plating = materials.get(Kind.ARMOR_PLATING);
        var trim = materials.get(Kind.ARMOR_TRIM);
        boolean reforge = !shell.isEmpty();
        if (reforge && !shell.is(armor)) return ItemStack.EMPTY;
        var result = reforge ? shell.copyWithCount(1) : armor.getDefaultInstance();
        var composition = new ToolComposition(core, trim, plating);
        result.set(ModDataComponents.COMPOSITION.get(), composition);
        result.remove(DataComponents.DYED_COLOR);
        var modifiers = ToolModifiers.of(shell);
        if (!modifiers.fits(result, composition)) return ItemStack.EMPTY;
        result.set(ModDataComponents.MODIFIERS.get(), modifiers);
        PowerCell.syncCapacity(result);
        var traits = TraitLevels.of(result);
        result.set(DataComponents.MAX_DAMAGE, armor.durability(composition, traits));
        result.set(ModDataComponents.MATERIAL_STATS_VERSION.get(), ModifierRecipe.statsVersion());
        result.set(ModDataComponents.ARMOR_DURABILITY_UPGRADED.get(), true);
        traits.applyNetheriteItemResistance(result);
        int shield = reforge ? Math.min(shell.getOrDefault(ModDataComponents.OVERSLIME.get(), 0), traits.overslimeCapacity())
            : traits.startingOverslime();
        if (shield > 0) result.set(ModDataComponents.OVERSLIME.get(), shield);
        else result.remove(ModDataComponents.OVERSLIME.get());
        armor.updateArmorAttributes(result, plating, trim);
        if (reforge) {
            long oldMax = (long) shell.getMaxDamage()
                * (shell.has(ModDataComponents.ARMOR_DURABILITY_UPGRADED.get()) ? 1 : 5);
            double wear = (double) shell.getDamageValue() / Math.max(1L, oldMax);
            result.setDamageValue((int) Math.clamp(Math.round(wear * result.getMaxDamage()),
                0L, result.getMaxDamage() - 1L));
        }
        return result;
    }

    private int armorIndex() {
        return switch(type) {
            case HELMET -> 0;
            case CHESTPLATE -> 1;
            case LEGGINGS -> 2;
            case BOOTS -> 3;
            default -> throw new IllegalStateException(type.toString());
        };
    }

    private int durability(ToolComposition parts, TraitLevels modifiers) {
        var core = parts.head();
        var plating = parts.binding();
        var trim = parts.handle();
        var def = definition();
        float coreScale = def.part(coreKind()).scale();
        float plateScale = def.part(Kind.ARMOR_PLATING).scale();
        float trimScale = def.part(Kind.ARMOR_TRIM).scale();
        double raw;
        boolean legacy = core.stats().coreDurability().isEmpty();
        if (legacy) {
            // Compatibility with material packs predating per-slot durability.
            float grade = (core.armorStats().coreDurability().orElse(core.headDurability() * .048F) * coreScale
                + plating.armorStats().platingDurability().orElse(plating.extraDurability() * .09F) * plateScale
                + trim.armorStats().trimDurability().orElse(trim.handleDurability() * .12F) * trimScale)
                * core.armorStats().coreMultiplier() * trim.stats().trimDurability().map(v -> 1 + v).orElse(trim.handleMultiplier());
            raw = Math.max(8L, Math.round(grade)) * type.getDurability(1);
        } else {
            raw = (core.stats().coreDurability().get(armorIndex()) * coreScale
                + plating.armorStats().platingDurability().orElse(0F) * plateScale
                + trim.armorStats().trimDurability().orElse(0F) * trimScale)
                * core.armorStats().coreMultiplier() * (1 + trim.stats().trimDurability().orElse(0F));
        }
        long base = Math.clamp(Math.round((raw + def.baseStats().durability()) * def.multipliers().durability()), 1L, Integer.MAX_VALUE);
        for (int i = modifiers.rank("cheapskate"); i > 0 && base > 1; i--) base = Math.max(1L, base * 80 / 100);
        long upgraded = base + 250L * modifiers.strength(ToolModifiers.Upgrade.DIAMOND)
            + (base / 2) * modifiers.strength(ToolModifiers.Upgrade.EMERALD)
            + (base / 5) * modifiers.strength(ToolModifiers.Upgrade.NETHERITE);
        return (int) Math.min(Integer.MAX_VALUE, legacy ? 5L * upgraded : upgraded);
    }

    private void updateArmorAttributes(ItemStack stack, Material plating, Material trim) {
        if (stack.getOrDefault(ModDataComponents.BROKEN.get(), false)) {
            stack.set(DataComponents.ATTRIBUTE_MODIFIERS, ItemAttributeModifiers.builder().build());
            return;
        }
        var modifiers = TraitLevels.of(stack);
        var core = stack.get(ModDataComponents.COMPOSITION.get()).head().stats();
        int defense = switch (type) {
            case HELMET, BOOTS -> 1 + plating.headDurability() / 375;
            case CHESTPLATE -> 3 + plating.headDurability() / 260;
            case LEGGINGS -> 2 + plating.headDurability() / 300;
            default -> throw new IllegalStateException("Unsupported armor slot");
        };
        var slot = EquipmentSlotGroup.bySlot(type.getSlot());
        var id = Identifier.fromNamespaceAndPath(MasterForge.MOD_ID, "forged_" + type.getName());
        var def = definition();
        var base = def.baseStats();
        var mult = def.multipliers();
        float coreScale = def.part(coreKind()).scale();
        float plateScale = def.part(Kind.ARMOR_PLATING).scale();
        float trimScale = def.part(Kind.ARMOR_TRIM).scale();
        float protection = (base.armor() + (core.coreArmor().isEmpty() ? 0 : core.coreArmor().get(armorIndex()) * coreScale)
            + plating.armorStats().platingArmor().orElse(core.coreArmor().isEmpty() ? (float) defense : 0F) * plateScale)
            * mult.armor() + modifiers.strength(ToolModifiers.Upgrade.DIAMOND);
        var attributes = ItemAttributeModifiers.builder().add(Attributes.ARMOR,
            new AttributeModifier(id, protection, AttributeModifier.Operation.ADD_VALUE), slot);
        float toughness = (base.toughness() + core.coreToughness() * coreScale
            + plating.armorStats().platingToughness().orElse(core.coreArmor().isEmpty() ? plating.headDurability() / 400F : 0F) * plateScale
            + trim.armorStats().trimToughness().orElse(core.coreArmor().isEmpty() ? trim.extraDurability() / 140F : 0F) * trimScale)
            * mult.toughness() + modifiers.strength(ToolModifiers.Upgrade.EMERALD) + modifiers.strength(ToolModifiers.Upgrade.NETHERITE);
        float knockback = (base.knockbackResistance() + core.coreResistance() * coreScale
            + trim.armorStats().trimKnockbackResistance() * trimScale) * mult.knockbackResistance()
            + .05F * modifiers.strength(ToolModifiers.Upgrade.NETHERITE);
        if (knockback > 0F) {
            attributes.add(Attributes.KNOCKBACK_RESISTANCE,
                new AttributeModifier(id, knockback, AttributeModifier.Operation.ADD_VALUE), slot);
        }
        attributes.add(Attributes.ARMOR_TOUGHNESS,
            new AttributeModifier(id, toughness, AttributeModifier.Operation.ADD_VALUE), slot);
        if (modifiers.strength(ToolModifiers.Upgrade.HIGH_STEP) > 0) {
            attributes.add(Attributes.STEP_HEIGHT,
                new AttributeModifier(id, 0.5, AttributeModifier.Operation.ADD_VALUE), slot);
        }
        int cushion = modifiers.strength(ToolModifiers.Upgrade.FALL_CUSHION);
        if (cushion > 0) {
            attributes.add(Attributes.SAFE_FALL_DISTANCE,
                new AttributeModifier(id, cushion, AttributeModifier.Operation.ADD_VALUE), slot);
        }
        int respiration = modifiers.strength(ToolModifiers.Upgrade.RESPIRATION);
        if (respiration > 0) attributes.add(Attributes.OXYGEN_BONUS,
            new AttributeModifier(id, respiration, AttributeModifier.Operation.ADD_VALUE), slot);
        if (modifiers.strength(ToolModifiers.Upgrade.AQUA_AFFINITY) > 0) attributes.add(Attributes.SUBMERGED_MINING_SPEED,
            new AttributeModifier(id, 0.8, AttributeModifier.Operation.ADD_VALUE), slot);
        int depth = modifiers.strength(ToolModifiers.Upgrade.DEPTH_STRIDER);
        if (depth > 0) attributes.add(Attributes.WATER_MOVEMENT_EFFICIENCY,
            new AttributeModifier(id, depth / 3.0, AttributeModifier.Operation.ADD_VALUE), slot);
        int swiftness = modifiers.strength(ToolModifiers.Upgrade.SWIFTNESS);
        if (swiftness > 0) attributes.add(Attributes.MOVEMENT_SPEED,
            new AttributeModifier(id, swiftness * 0.03, AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL), slot);
        stack.set(DataComponents.ATTRIBUTE_MODIFIERS, attributes.build());
    }

    @Override public InteractionResult useOn(UseOnContext context) {
        var result = tryCharge(context);
        return result == InteractionResult.PASS ? super.useOn(context) : result;
    }

    @Override
    public <T extends net.minecraft.world.entity.LivingEntity> int damageItem(
            ItemStack stack, int amount, @org.jspecify.annotations.Nullable T entity, Consumer<ItemStack> onBroken) {
        if (stack.getOrDefault(ModDataComponents.BROKEN.get(), false)) return 0;
        if (entity != null && entity.hasInfiniteMaterials()) return 0;
        var parts = stack.get(ModDataComponents.COMPOSITION.get());
        amount = PowerCell.remainingWear(stack, amount);
        if (parts != null && amount > 0) amount = absorbOverslime(stack, MaterialTraits.adjustWear(stack, parts, amount));
        int remaining = stack.getMaxDamage() - stack.getDamageValue();
        if (parts == null || amount <= 0 || amount < remaining) return amount;
        stack.set(ModDataComponents.BROKEN.get(), true);
        updateArmorAttributes(stack, parts.binding(), parts.handle());
        return Math.max(0, remaining - 1);
    }

    public static ItemStack applyArmorUpgrade(CraftingInput input) {
        return applyArmorUpgrade(input,ignored -> {});
    }

    public static ItemStack applyArmorUpgrade(CraftingInput input, java.util.function.Consumer<Component> warning) {
        var items = input.items().stream().filter(stack -> !stack.isEmpty()).toList();
        if (items.size() < 2 || items.size() > 6) return ItemStack.EMPTY;
        var stack = items.stream().filter(item -> item.getItem() instanceof ModularArmor).findFirst().orElse(ItemStack.EMPTY);
        if (!(stack.getItem() instanceof ModularArmor armor)
                || stack.getOrDefault(ModDataComponents.BROKEN.get(), false)) return ItemStack.EMPTY;
        var parts = stack.get(ModDataComponents.COMPOSITION.get());
        if (parts == null) return ItemStack.EMPTY;
        var ingredients = items.stream().filter(item -> item != stack).toList();
        var added = ModifierRecipe.match(ingredients, candidate -> candidate.supports(stack));
        if (added.size() != 1 || stack.getCount() != 1) return ItemStack.EMPTY;
        var upgrade = added.keySet().iterator().next();
        int points = added.get(upgrade);
        var modifiers = ToolModifiers.of(stack);
        int innate = TraitLevels.resolve(stack, parts, ToolModifiers.EMPTY).rank(upgrade.id);
        if (modifiers.points(upgrade) > upgrade.fullPoints(upgrade.levels() - innate) - points) return ItemStack.EMPTY;
        var updated = modifiers.with(upgrade, modifiers.points(upgrade) + points);
        var result = stack.copyWithCount(1);
        updated.checkRoom(stack,parts,warning);
        if (!updated.fits(stack, parts)) return ItemStack.EMPTY;
        result.set(ModDataComponents.MODIFIERS.get(), updated);
        var traits = TraitLevels.of(result);
        if (upgrade == ToolModifiers.Upgrade.NETHERITE || upgrade == ToolModifiers.Upgrade.DIAMOND
                || upgrade == ToolModifiers.Upgrade.EMERALD) {
            int max = armor.durability(parts, traits);
            result.set(DataComponents.MAX_DAMAGE, max);
            result.set(ModDataComponents.ARMOR_DURABILITY_UPGRADED.get(), true);
            if (upgrade == ToolModifiers.Upgrade.EMERALD) {
                result.setDamageValue(Math.max(0, stack.getDamageValue() - max / 2));
            }
        }
        traits.applyNetheriteItemResistance(result);
        armor.updateArmorAttributes(result, parts.binding(), parts.handle());
        return result;
    }

    static float damageProtection(net.minecraft.world.entity.LivingEntity wearer,
                                  net.minecraft.world.damagesource.DamageSource source) {
        var stack = wearer.getItemBySlot(EquipmentSlot.CHEST);
        if (!stack.is(ModItems.FORGED_CHESTPLATE.get()) || stack.getOrDefault(ModDataComponents.BROKEN.get(), false)
                || source.is(net.minecraft.tags.DamageTypeTags.BYPASSES_INVULNERABILITY)
                || source.is(net.minecraft.tags.DamageTypeTags.BYPASSES_ENCHANTMENTS)) return 0F;
        var modifiers = TraitLevels.of(stack);
        int general = modifiers.strength(ToolModifiers.Upgrade.PROTECTION);
        int specialized = 0;
        if (source.is(net.minecraft.tags.DamageTypeTags.IS_FIRE)) {
            specialized = Math.max(specialized, modifiers.strength(ToolModifiers.Upgrade.FIRE_PROTECTION));
        }
        if (source.is(net.minecraft.tags.DamageTypeTags.IS_EXPLOSION)) {
            specialized = Math.max(specialized, modifiers.strength(ToolModifiers.Upgrade.BLAST_PROTECTION));
        }
        if (source.is(net.minecraft.tags.DamageTypeTags.IS_PROJECTILE)) {
            specialized = Math.max(specialized, modifiers.strength(ToolModifiers.Upgrade.PROJECTILE_PROTECTION));
        }
        return Math.clamp(general * 0.04F + specialized * 0.08F, 0F, 0.24F);
    }

    static void toggleNightVision(net.minecraft.server.level.ServerPlayer player) {
        var helmet = player.getItemBySlot(EquipmentSlot.HEAD);
        if (player.isSpectator() || !hasNightVision(helmet)) return;
        boolean enabled = !helmet.getOrDefault(ModDataComponents.ARMOR_VISION.get(), false);
        helmet.set(ModDataComponents.ARMOR_VISION.get(), enabled);
        player.sendOverlayMessage(Component.translatable(enabled
            ? "message.masterforge.vision_enabled" : "message.masterforge.vision_disabled"));
    }

    private static boolean hasNightVision(ItemStack helmet) {
        return helmet.is(ModItems.FORGED_HELMET.get()) && !helmet.getOrDefault(ModDataComponents.BROKEN.get(), false)
            && TraitLevels.of(helmet).strength(ToolModifiers.Upgrade.NIGHT_VISION) > 0;
    }

    public static ItemStack repair(CraftingInput input) {
        var items = input.items().stream().filter(stack -> !stack.isEmpty()).toList();
        if (items.size() != 2) return ItemStack.EMPTY;
        var armor = items.getFirst().getItem() instanceof ModularArmor ? items.getFirst() : items.getLast();
        var material = armor == items.getFirst() ? items.getLast() : items.getFirst();
        if (!(armor.getItem() instanceof ModularArmor item)
                || !armor.isDamaged() && !armor.getOrDefault(ModDataComponents.BROKEN.get(), false)) return ItemStack.EMPTY;
        var parts = armor.get(ModDataComponents.COMPOSITION.get());
        if (parts == null || item.definition().parts().stream().noneMatch(part ->
                part.repair() && ArmorDefinition.material(parts, part.item()).acceptsRepairMaterial(material)))
            return ItemStack.EMPTY;
        var repaired = armor.copyWithCount(1);
        repaired.setDamageValue(Math.max(0, armor.getDamageValue() - MaterialTraits.repair(armor, parts, Math.max(1, armor.getMaxDamage() / 4))));
        repaired.remove(ModDataComponents.BROKEN.get());
        item.updateArmorAttributes(repaired, parts.binding(), parts.handle());
        return repaired;
    }

    @Override
    public void inventoryTick(ItemStack stack, net.minecraft.server.level.ServerLevel level,
                              net.minecraft.world.entity.Entity owner, EquipmentSlot slot) {
        PackTrait.removeLegacyMending(stack, level);
        var composition = stack.get(ModDataComponents.COMPOSITION.get());
        if (composition != null) MaterialTraits.ecological(stack, composition, level, owner);
        if (slot == EquipmentSlot.HEAD && owner instanceof net.minecraft.server.level.ServerPlayer player
                && !player.isSpectator() && player.tickCount % 20 == 0
                && hasNightVision(stack) && stack.getOrDefault(ModDataComponents.ARMOR_VISION.get(), false)) {
            player.addEffect(new net.minecraft.world.effect.MobEffectInstance(
                net.minecraft.world.effect.MobEffects.NIGHT_VISION, 240, 0, true, false, false));
        }
        if(composition != null && ToolStacks.needsStatUpdate(stack)) {
            stack.remove(DataComponents.DYED_COLOR);
            PowerCell.syncCapacity(stack);
            int damage = stack.getDamageValue(), previousMax = stack.getMaxDamage();
            stack.set(DataComponents.MAX_DAMAGE, durability(composition, TraitLevels.of(stack)));
            TraitLevels.of(stack).applyNetheriteItemResistance(stack);
            ToolStacks.restoreWear(stack, damage, previousMax);
            updateArmorAttributes(stack, composition.binding(), composition.handle());
            stack.set(ModDataComponents.ARMOR_DURABILITY_UPGRADED.get(), true);
            stack.set(ModDataComponents.MATERIAL_STATS_VERSION.get(), ModifierRecipe.statsVersion());
        }
    }

    @Override
    public Component getName(ItemStack stack) {
        var parts = stack.get(ModDataComponents.COMPOSITION.get());
        return parts == null ? super.getName(stack)
            : Component.translatable("item.masterforge.material_equipment", parts.head().displayName(), super.getName(stack));
    }
}
