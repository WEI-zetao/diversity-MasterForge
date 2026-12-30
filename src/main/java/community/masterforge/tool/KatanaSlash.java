package community.masterforge.tool;

import community.masterforge.registry.ModDataComponents;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

final class KatanaSlash {
    static boolean release(ItemStack blade, Level level, LivingEntity user, int ticks) {
        if (!(user instanceof Player player) || ticks < 1) return false;
        if (!(level instanceof ServerLevel server)) return true;
        var parts = blade.get(ModDataComponents.COMPOSITION.get());
        if (parts == null) return false;
        int seconds = ticks / 20;
        int cost = 2 + seconds;
        if (blade.getOrDefault(ModDataComponents.BROKEN.get(), false)) return false;

        float damage = (float) (1 + TraitLevels.of(blade).attack(
            MaterialTraits.baseAttack(blade, parts, ToolType.KATANA)) + AlienGrowth.attack(blade, parts));
        var eye = player.getEyePosition();
        var forward = player.getLookAngle();
        var end = server.clip(new ClipContext(eye, eye.add(forward.scale(8 + Math.min(16, seconds * 2))),
            ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, player)).getLocation();
        var side = forward.cross(new Vec3(0, 1, 0)).normalize();
        double radius = 1.0 + Math.min(2, seconds * .3);
        double length = eye.distanceTo(end);
        var sweep = new AABB(eye, end).inflate(radius);
        for (var target : server.getEntitiesOfClass(LivingEntity.class, sweep,
            entity -> entity != player && !player.isAlliedTo(entity))) {
            var center = target.getBoundingBox().getCenter();
            var offset = center.subtract(eye);
            double distance = offset.dot(forward);
            if (distance <= 0 || distance > length || offset.subtract(forward.scale(distance)).length() > radius) continue;
            var obstruction = server.clip(new ClipContext(eye, center, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, player));
            if (obstruction.getLocation().distanceToSqr(eye) + .01 < center.distanceToSqr(eye)) continue;
            var type = server.registryAccess().lookupOrThrow(net.minecraft.core.registries.Registries.DAMAGE_TYPE)
                .getOrThrow(net.minecraft.world.damagesource.DamageTypes.PLAYER_ATTACK);
            target.hurtServer(server, new net.minecraft.world.damagesource.DamageSource(type, null, player), damage);
        }
        for (int i = 1; i <= 12; i++) {
            double f = i / 12D;
            var position = eye.lerp(end, f).add(side.scale(Math.sin(f * Math.PI) * radius));
            server.sendParticles(ParticleTypes.SWEEP_ATTACK, position.x, position.y, position.z, 1, 0, 0, 0, 0);
        }
        blade.hurtAndBreak(cost, player, player.getUsedItemHand());
        player.getCooldowns().addCooldown(blade, 8);
        return true;
    }
}
