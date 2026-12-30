package community.masterforge.tool;

import community.masterforge.registry.ModDataComponents;
import community.masterforge.registry.ModItems;
import community.masterforge.MasterForge;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.damagesource.DamageType;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.enchantment.Enchantments;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.living.LivingDropsEvent;
import static community.masterforge.tool.ToolModifiers.Upgrade.*;

@EventBusSubscriber(modid = MasterForge.MOD_ID)
final class ModifierCombat {
    private static final ResourceKey<DamageType> FIERY_DAMAGE =
        ResourceKey.create(Registries.DAMAGE_TYPE, Identifier.fromNamespaceAndPath(MasterForge.MOD_ID, "fiery"));

    private ModifierCombat() {}

    static float damageBonus(ItemStack weapon, LivingEntity target) {
        var modifiers = TraitLevels.of(weapon);
        float extra = 0F;
        if(target.typeHolder().is(net.minecraft.tags.EntityTypeTags.SENSITIVE_TO_BANE_OF_ARTHROPODS)) {
            extra += modifiers.strength(BANE) * (7F / 24);
        }
        if(target.typeHolder().is(net.minecraft.tags.EntityTypeTags.SENSITIVE_TO_SMITE)) {
            extra += modifiers.strength(SMITE) * (7F / 24);
            if(weapon.getItem() instanceof ModularTool tool && tool.type == ToolType.HAMMER) {
                extra += 3 + target.getRandom().nextInt(4);
            }
        }
        return extra;
    }

    static void onHit(ItemStack weapon, LivingEntity attacker, LivingEntity target, float damage) {
        ToolModifiers.rewardLuck(weapon, attacker.getRandom(), (int)(damage / 2F));
        applyHitEffects(TraitLevels.of(weapon), attacker, target, damage);
    }

    static void applyHitEffects(TraitLevels modifiers, LivingEntity attacker, LivingEntity target, float damage) {
        int necrotic = modifiers.strength(NECROTIC);
        if(necrotic > 0) attacker.heal(damage * necrotic * 0.10F);
        if(!target.isAlive() || !(target.level() instanceof ServerLevel level)) return;

        int webbed = modifiers.strength(WEBBED);
        if(webbed > 0) target.addEffect(new MobEffectInstance(MobEffects.SLOWNESS, webbed * 20, 1), attacker);
        int shulking = modifiers.strength(SHULKING);
        if(shulking > 0) target.addEffect(new MobEffectInstance(MobEffects.LEVITATION, shulking / 2 + 10, 0), attacker);
        int fiery = modifiers.strength(FIERY);
        if(fiery > 0) {
            target.igniteForSeconds(1 + fiery / 8);
            int cooldown = target.damageCooldownTime;
            target.hurtServer(level, level.damageSources().source(FIERY_DAMAGE, attacker), fiery / 15F);
            target.damageCooldownTime = cooldown;
        }
    }

    private static ItemStack beheadedItem(LivingEntity target, net.minecraft.world.damagesource.DamageSource source) {
        var weapon = source.getWeaponItem();
        if(weapon == null || !(weapon.getItem() instanceof ModularTool)
            || weapon.getOrDefault(ModDataComponents.BROKEN.get(), false)) return ItemStack.EMPTY;
        int chance = TraitLevels.of(weapon).strength(BEHEADING);
        if(chance <= 0 || target.getRandom().nextInt(10) >= chance) return ItemStack.EMPTY;
        var type = target.getType();
        var head = type == EntityTypes.SKELETON ? net.minecraft.world.item.Items.SKELETON_SKULL
            : type == EntityTypes.WITHER_SKELETON ? net.minecraft.world.item.Items.WITHER_SKELETON_SKULL
            : type == EntityTypes.ZOMBIE ? net.minecraft.world.item.Items.ZOMBIE_HEAD
            : type == EntityTypes.BLAZE ? ModItems.BLAZE_HEAD.get()
            : type == EntityTypes.CREEPER ? net.minecraft.world.item.Items.CREEPER_HEAD
            : target instanceof net.minecraft.server.level.ServerPlayer ? net.minecraft.world.item.Items.PLAYER_HEAD : null;
        if(head == null) return ItemStack.EMPTY;
        var stack = new ItemStack(head);
        if(target instanceof net.minecraft.server.level.ServerPlayer player) {
            stack.set(net.minecraft.core.component.DataComponents.PROFILE,
                net.minecraft.world.item.component.ResolvableProfile.createResolved(player.getGameProfile()));
        }
        return stack;
    }

    @SubscribeEvent public static void beheadingDrop(LivingDropsEvent event) {
        var target = event.getEntity();
        if(target instanceof net.minecraft.server.level.ServerPlayer player
            && player.level().getGameRules().get(net.minecraft.world.level.gamerules.GameRules.KEEP_INVENTORY)) return;
        var head = beheadedItem(target, event.getSource());
        if(head.isEmpty() || (!(target instanceof net.minecraft.server.level.ServerPlayer)
            && event.getDrops().stream().anyMatch(drop -> drop.getItem().is(head.getItem())))) return;
        var drop = new ItemEntity(target.level(), target.getX(), target.getY(), target.getZ(), head);
        drop.setDefaultPickUpDelay();
        event.getDrops().add(drop);
    }

    @SubscribeEvent(priority = net.neoforged.bus.api.EventPriority.LOWEST)
    public static void beheadKeepInventory(net.neoforged.neoforge.event.entity.living.LivingDeathEvent event) {
        if(!(event.getEntity() instanceof net.minecraft.server.level.ServerPlayer player)
            || !player.level().getGameRules().get(net.minecraft.world.level.gamerules.GameRules.KEEP_INVENTORY)) return;
        var head = beheadedItem(player, event.getSource());
        if(!head.isEmpty()) player.drop(head, true, net.minecraft.util.Prediction.SERVER_ONLY);
    }

    @SubscribeEvent public static void necroticBoneDrop(LivingDropsEvent event) {
        var entity = event.getEntity();
        if(entity.getType() != EntityTypes.WITHER_SKELETON || !event.isRecentlyHit()
            || !(entity.level() instanceof ServerLevel level)
            || !level.getGameRules().get(net.minecraft.world.level.gamerules.GameRules.MOB_DROPS)) return;
        var sourceWeapon = event.getSource().getWeaponItem();
        var looting = level.registryAccess().lookupOrThrow(Registries.ENCHANTMENT).getOrThrow(Enchantments.LOOTING);
        int levelOfLooting = sourceWeapon == null ? 0 : sourceWeapon.getEnchantmentLevel(looting);
        if(entity.getRandom().nextFloat() < 0.07F + 0.05F * levelOfLooting) {
            event.getDrops().add(new ItemEntity(level, entity.getX(), entity.getY(), entity.getZ(),
                new ItemStack(ModItems.NECROTIC_BONE.get())));
        }
    }
}
