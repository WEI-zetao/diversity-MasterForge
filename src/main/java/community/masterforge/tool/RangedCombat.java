package community.masterforge.tool;

import community.masterforge.registry.ModDataComponents;
import community.masterforge.MasterForge;
import java.util.List;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.projectile.arrow.AbstractArrow;
import net.minecraft.world.item.ItemStack;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.living.LivingDamageEvent;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;

@EventBusSubscriber(modid = MasterForge.MOD_ID)
final class RangedCombat {
    private RangedCombat() {}

    static List<ItemStack> parts(AbstractArrow arrow) {
        var launcher = arrow.getWeaponItem();
        var ammo = arrow.getPickupItemStackOrigin();
        if(launcher != null && launcher.getItem() instanceof ModularBow) {
            return ammo.getItem() instanceof ModularAmmo ? List.of(ammo, launcher) : List.of(launcher);
        }
        return ammo.getItem() instanceof ModularAmmo ? List.of(ammo) : List.of();
    }

    @SubscribeEvent
    public static void incoming(LivingIncomingDamageEvent event) {
        if(!(event.getSource().getDirectEntity() instanceof AbstractArrow arrow)) return;
        float initial = event.getAmount();
        float bonus = 0F;
        var attacks = parts(arrow);
        if (attacks.isEmpty()) return;
        for(var tool : attacks) {
            var composition = tool.get(ModDataComponents.COMPOSITION.get());
            if(composition != null && TraitLevels.forParts(tool, composition).rank("squeaky") > 0) {
                event.setCanceled(true);
                return;
            }
            bonus += ModifierCombat.damageBonus(tool, event.getEntity());
        }
        var owner = event.getSource().getEntity() instanceof LivingEntity shooter ? shooter : null;
        bonus += MaterialTraits.projectileBonus(attacks, owner, event.getEntity(), initial);
        if(bonus != 0F) event.setAmount(Math.max(0, initial + bonus));
    }

    @SubscribeEvent
    public static void hit(LivingDamageEvent.Post event) {
        if(event.getHealthDamage() <= 0 || !(event.getSource().getDirectEntity() instanceof AbstractArrow arrow)
            || !(event.getSource().getEntity() instanceof LivingEntity owner)) return;
        var target = event.getEntity();
        var attacks = parts(arrow);
        if (attacks.isEmpty()) return;
        for(var tool : attacks) {
            ModifierCombat.applyHitEffects(TraitLevels.of(tool), owner, target, event.getHealthDamage());
        }
        if(!target.isAlive()) return;
        var ammo = arrow.getPickupItemStackOrigin();
        if(ammo.getItem() instanceof ModularAmmo tool && tool.type != ToolType.SHURIKEN
            && TraitLevels.of(ammo).rank("freezing") > 0) {
            var old = target.getEffect(MobEffects.SLOWNESS);
            target.addEffect(new MobEffectInstance(MobEffects.SLOWNESS, 30, old == null ? 0 : Math.min(4, old.getAmplifier() + 1)), owner);
        }
    }
}
