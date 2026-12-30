package community.masterforge.tool;

import community.masterforge.registry.ModDataComponents;
import java.util.List;
import java.util.Locale;
import java.util.function.Consumer;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.stats.Stats;
import net.minecraft.tags.ItemTags;
import net.minecraft.util.Unit;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.item.ArrowItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.ItemUseAnimation;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.component.ChargedProjectiles;
import net.minecraft.world.item.component.TooltipDisplay;
import net.minecraft.world.item.enchantment.EnchantmentHelper;
import net.minecraft.world.level.Level;
import net.neoforged.neoforge.event.EventHooks;

public final class ModularBow extends ModularTool {
    public ModularBow(Properties properties, ToolType type) {
        super(properties, type);
    }

    private ProjectileMaterials.Limb limbs(ItemStack weapon) {
        var parts = weapon.getOrDefault(ModDataComponents.COMPOSITION.get(), type.composition(Material.WOOD, Material.WOOD, Material.WOOD));
        var head = ProjectileMaterials.limb(parts.head());
        if(type == ToolType.CROSSBOW) return new ProjectileMaterials.Limb(head.drawSpeed(), head.range(), head.damage() * 1.5F);
        var other = ProjectileMaterials.limb(parts.handle());
        return new ProjectileMaterials.Limb((head.drawSpeed() + other.drawSpeed()) / 2, (head.range() + other.range()) / 2,
            (head.damage() + other.damage()) / 2);
    }

    public int drawTime(ItemStack weapon) { return drawTime(weapon, null); }

    public int drawTime(ItemStack weapon, @org.jspecify.annotations.Nullable LivingEntity owner) {
        int base = switch(type) {
            case SHORTBOW -> 12;
            default -> 45;
        };
        float boost = 1F + .004F * TraitLevels.of(weapon).strength(ToolModifiers.Upgrade.HASTE);
        ToolComposition parts = weapon.get(ModDataComponents.COMPOSITION.get());
        if(parts != null) boost *= 1F + .1F * MaterialTraits.lightweight(weapon, parts, owner);
        return Math.max(4, Math.round(base / (limbs(weapon).drawSpeed() * boost)));
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, TooltipDisplay display,
                                Consumer<Component> output, TooltipFlag flag) {
        super.appendHoverText(stack, context, display, output, flag);
        var chargeTime = String.format(Locale.ROOT, "%.2f", drawTime(stack) / 20F);
        String action = type == ToolType.CROSSBOW ? "reload_time" : "draw_time";
        output.accept(Component.translatable("tooltip.masterforge." + action, chargeTime));
    }

    @Override public int getUseDuration(ItemStack stack, LivingEntity user) { return 72000; }
    @Override public ItemUseAnimation getUseAnimation(ItemStack stack) {
        return type == ToolType.CROSSBOW ? ItemUseAnimation.CROSSBOW : ItemUseAnimation.BOW;
    }

    private boolean acceptsAmmo(ItemStack stack) {
        return stack.is(ItemTags.ARROWS) && stack.getItem() instanceof ArrowItem
            || stack.getItem() instanceof ModularAmmo ammo && ammo.type == ToolType.ARROW
                && ModularAmmo.remaining(stack) > 0;
    }

    private ItemStack ammunition(Player player) {
        var offhand = player.getOffhandItem();
        if(acceptsAmmo(offhand)) return offhand;
        return player.getInventory().getNonEquipmentItems().stream().filter(this::acceptsAmmo).findFirst()
            .orElseGet(() -> player.hasInfiniteMaterials() ? new ItemStack(Items.ARROW) : ItemStack.EMPTY);
    }

    @Override
    public InteractionResult use(Level level, Player player, InteractionHand hand) {
        var weapon = player.getItemInHand(hand);
        if(weapon.getOrDefault(ModDataComponents.BROKEN.get(), false)) return InteractionResult.PASS;
        var loaded = weapon.getOrDefault(DataComponents.CHARGED_PROJECTILES, ChargedProjectiles.EMPTY);
        if(type == ToolType.CROSSBOW && !loaded.isEmpty()) {
            if(level instanceof ServerLevel server) {
                weapon.remove(DataComponents.CHARGED_PROJECTILES);
                fire(server, player, hand, weapon, loaded.items().getFirst().create(), 1F);
            }
            return InteractionResult.SUCCESS;
        }
        boolean hasAmmo = !ammunition(player).isEmpty();
        var result = EventHooks.onArrowNock(weapon, level, player, hand, hasAmmo);
        if(result != null) return result;
        return hasAmmo ? WeaponActions.startCharge(player, hand) : InteractionResult.FAIL;
    }

    @Override
    public boolean releaseUsing(ItemStack weapon, Level level, LivingEntity user, int remaining) {
        if(!(user instanceof Player player) || weapon.getOrDefault(ModDataComponents.BROKEN.get(), false)) return false;
        if(type == ToolType.CROSSBOW && weapon.has(DataComponents.CHARGED_PROJECTILES)) return false;
        var source = ammunition(player);
        if(source.isEmpty()) return false;
        int held = EventHooks.onArrowLoose(weapon, level, player, getUseDuration(weapon, user) - remaining);
        if(held < 0) return false;
        float draw = Math.min(1F, held / (float)drawTime(weapon, player));
        boolean crossbow = type == ToolType.CROSSBOW;
        if(draw < (crossbow ? 1F : .2F)) return false;
        if(!(level instanceof ServerLevel server)) return true;
        var ammo = consume(server, player, source, weapon);
        if(ammo.isEmpty()) return false;
        if(crossbow) {
            weapon.set(DataComponents.CHARGED_PROJECTILES, ChargedProjectiles.ofNonEmpty(List.of(ammo)));
            server.playSound(null, player.blockPosition(), SoundEvents.CROSSBOW_LOADING_END.value(),
                SoundSource.PLAYERS, 1F, 1F);
        } else {
            fire(server, player, player.getUsedItemHand(), weapon, ammo, draw);
        }
        return true;
    }

    private static ItemStack consume(ServerLevel level, Player player, ItemStack source, ItemStack weapon) {
        if(source.getItem() instanceof ModularAmmo) return ModularAmmo.takeShot(source, player,
            source == player.getOffhandItem() ? InteractionHand.OFF_HAND : InteractionHand.MAIN_HAND);
        var arrow = (ArrowItem)source.getItem();
        int cost = player.hasInfiniteMaterials() || arrow.isInfinite(source, weapon, player) ? 0
            : EnchantmentHelper.processAmmoUse(level, weapon, source, 1);
        if(cost > source.getCount()) return ItemStack.EMPTY;
        var ammo = source.copyWithCount(1);
        if(cost == 0) ammo.set(DataComponents.INTANGIBLE_PROJECTILE, Unit.INSTANCE);
        else source.shrink(cost);
        return ammo;
    }

    private void fire(ServerLevel level, Player player, InteractionHand hand, ItemStack weapon, ItemStack ammo, float draw) {
        var limb = limbs(weapon);
        float speed = switch(type) {
            case SHORTBOW -> 1.5F;
            default -> 7F;
        };
        float bonus = switch(type) {
            case SHORTBOW -> 0F;
            default -> 3F;
        };
        var parts = ammo.get(ModDataComponents.COMPOSITION.get());
        float velocity = speed * limb.range() * (draw * draw * (draw + 2F) / 3F);
        float uncertainty = switch(type) {
            case SHORTBOW -> 1F;
            default -> 0F;
        };
        var bowParts = weapon.get(ModDataComponents.COMPOSITION.get());
        if(bowParts != null) {
            float accuracy = bowParts.head().stats().limbAccuracy();
            if(type == ToolType.SHORTBOW) accuracy = (accuracy + bowParts.handle().stats().limbAccuracy()) / 2
                + bowParts.fourth().map(m -> m.stats().gripAccuracy()).orElse(0F);
            uncertainty = Math.max(0, uncertainty - accuracy);
        }
        boolean split = TraitLevels.of(ammo).rank("splitting") > 0 && player.getRandom().nextBoolean();
        double baseDamage = 0D;
        if(parts != null) {
            uncertainty += (1F - ProjectileMaterials.fletching(parts.binding()).accuracy()) * velocity;
            if(TraitLevels.of(ammo).rank("endspeed") > 0) uncertainty *= 2F / 3F;
            if(TraitLevels.of(ammo).rank("hovering") > 0) velocity *= .5F;
            float launchDamageMultiplier = switch(type) {
                case SHORTBOW -> .8F;
                default -> 1.3F;
            };
            float power = draw * draw;
            float shotDamage = TraitLevels.of(ammo).attack(parts.head().attack() + 2F);
            float damage = (shotDamage + bonus * power + limb.damage()) * launchDamageMultiplier * power;
            baseDamage = Math.max(.1F, damage / Math.max(.1F, velocity));
        }
        float launchVelocity = velocity;
        float launchUncertainty = uncertainty + (split ? 3F : 0F);
        for(int shot = 0; shot < (split ? 2 : 1); shot++) {
            var projectileStack = shot == 0 ? ammo : ammo.copy();
            if(shot > 0) projectileStack.set(DataComponents.INTANGIBLE_PROJECTILE, Unit.INSTANCE);
            var arrow = ammo.getItem() instanceof ArrowItem arrowItem ? arrowItem.createArrow(level, projectileStack, player, weapon)
                : new ModularProjectile(level, player, projectileStack, weapon);
            if(parts != null) arrow.setBaseDamage(baseDamage);
            arrow.setCritArrow(draw >= 1F);
            Projectile.spawnProjectile(arrow, level, projectileStack, entity ->
                entity.shootFromRotation(player, player.getXRot(), player.getYRot(), 0, launchVelocity, launchUncertainty));
        }
        weapon.hurtAndBreak(1, player, hand.asEquipmentSlot());
        level.playSound(null, player.blockPosition(), SoundEvents.ARROW_SHOOT, SoundSource.PLAYERS, 1F, 1F);
        player.awardStat(Stats.ITEM_USED.get(this));
    }
}
