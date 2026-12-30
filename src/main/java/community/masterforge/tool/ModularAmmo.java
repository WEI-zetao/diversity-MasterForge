package community.masterforge.tool;

import community.masterforge.registry.ModDataComponents;
import java.util.Objects;
import java.util.function.Consumer;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Unit;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.component.TooltipDisplay;
import net.minecraft.world.level.Level;

public final class ModularAmmo extends ModularTool {
    static final int WEAR_PER_SHOT = 10;

    public ModularAmmo(Properties properties, ToolType type) { super(properties, type); }

    public static int remaining(ItemStack stack) {
        if(stack.getOrDefault(ModDataComponents.BROKEN.get(), false)) return 0;
        return (stack.getMaxDamage() - stack.getDamageValue() + WEAR_PER_SHOT - 1) / WEAR_PER_SHOT;
    }

    static ItemStack takeShot(ItemStack stack, Player player, InteractionHand hand) {
        int before = remaining(stack);
        if(before == 0) return ItemStack.EMPTY;
        var projectile = stack.copy();
        int damage = stack.getDamageValue();
        if(!player.hasInfiniteMaterials()) stack.hurtAndBreak(WEAR_PER_SHOT, player, hand.asEquipmentSlot());
        int updated = stack.getOrDefault(ModDataComponents.BROKEN.get(), false) ? stack.getMaxDamage() : stack.getDamageValue();
        int recovery = Math.clamp(updated - damage, 0, WEAR_PER_SHOT);
        projectile.remove(ModDataComponents.BROKEN.get());
        projectile.set(ModDataComponents.SHOT_WEAR.get(), damage);
        projectile.setDamageValue(Math.max(0, projectile.getMaxDamage() - Math.max(1, recovery)));
        if(remaining(stack) == before) projectile.set(DataComponents.INTANGIBLE_PROJECTILE, Unit.INSTANCE);
        return projectile;
    }

    static boolean recover(ItemStack projectile, ItemStack stack) {
        if(!(stack.getItem() instanceof ModularAmmo ammo) || !stack.is(projectile.getItem()) || !stack.isDamaged()
            || !Objects.equals(projectile.get(ModDataComponents.COMPOSITION.get()), stack.get(ModDataComponents.COMPOSITION.get()))
            || !Objects.equals(projectile.get(ModDataComponents.EMBOSSMENT.get()), stack.get(ModDataComponents.EMBOSSMENT.get()))
            || !Objects.equals(projectile.get(ModDataComponents.MODIFIERS.get()), stack.get(ModDataComponents.MODIFIERS.get()))
            || !Objects.equals(projectile.get(DataComponents.CUSTOM_NAME), stack.get(DataComponents.CUSTOM_NAME))
            || !projectile.getTagEnchantments().equals(stack.getTagEnchantments())) return false;
        int damage = stack.getOrDefault(ModDataComponents.BROKEN.get(), false) ? stack.getMaxDamage() : stack.getDamageValue();
        int refill = Math.min(WEAR_PER_SHOT, projectile.getMaxDamage() - projectile.getDamageValue());
        if(refill <= 0) return false;
        stack.setDamageValue(Math.max(0, damage - refill));
        stack.remove(ModDataComponents.BROKEN.get());
        var composition = stack.get(ModDataComponents.COMPOSITION.get());
        if(composition != null) ammo.updateAttack(stack, composition, false);
        return true;
    }

    @Override
    public InteractionResult use(Level level, Player player, InteractionHand hand) {
        if(type != ToolType.SHURIKEN) return InteractionResult.PASS;
        var stack = player.getItemInHand(hand);
        if(remaining(stack) == 0) return InteractionResult.FAIL;
        if(level instanceof ServerLevel server) {
            var shot = takeShot(stack, player, hand);
            if(shot.isEmpty()) return InteractionResult.FAIL;
            var projectile = new ModularProjectile(server, player, shot, shot);
            var parts = shot.getOrDefault(ModDataComponents.COMPOSITION.get(), type.composition(Material.WOOD, Material.WOOD, Material.WOOD));
            projectile.setBaseDamage(Math.max(.2F, TraitLevels.of(shot).attack(type.attack(parts) + 1F) * .7F / 2.1F));
            Projectile.spawnProjectile(projectile, server, shot, entity ->
                entity.shootFromRotation(player, player.getXRot(), player.getYRot(), 0, 2.1F, 0F));
            player.getCooldowns().addCooldown(stack, 4);
            server.playSound(null, player.blockPosition(), SoundEvents.ARROW_SHOOT, SoundSource.PLAYERS, .7F, 1.4F);
        }
        return InteractionResult.SUCCESS;
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, TooltipDisplay display, Consumer<Component> output,
                                TooltipFlag flag) {
        super.appendHoverText(stack, context, display, output, flag);
        output.accept(Component.translatable("tooltip.masterforge.ammo", remaining(stack),
            (stack.getMaxDamage() + WEAR_PER_SHOT - 1) / WEAR_PER_SHOT));
    }
}
