package community.masterforge.client.armory;

import community.masterforge.registry.ModDataComponents;
import community.masterforge.tool.ModularTool;
import community.masterforge.tool.TraitLevels;
import community.masterforge.tool.ToolModifiers;
import community.masterforge.tool.ToolType;
import net.minecraft.client.Minecraft;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.phys.Vec3;

/** Local, tick-bound effects. No packets or world/entity scans. */
final class ArmoryParticles {
    private static int lastDamage;
    private static int lastSlot = -1;
    private static int lastItem;
    private static boolean wasBroken;

    static void tick(Minecraft game) {
        var player = game.player;
        var level = game.level;
        if(player == null || level == null || game.isPaused() || game.gui.screen() != null) {
            lastSlot = -1;
            return;
        }
        var stack = player.getMainHandItem();
        var composition = stack.get(ModDataComponents.COMPOSITION.get());
        if(!(stack.getItem() instanceof ModularTool tool) || composition == null) {
            lastSlot = -1;
            return;
        }
        var material = ArmoryVisuals.finish(composition.head());
        int slot = player.getInventory().getSelectedSlot();
        boolean broken = stack.getOrDefault(ModDataComponents.BROKEN.get(), false);
        boolean same = slot == lastSlot && lastItem == tool.type.ordinal();
        boolean repaired = same && stack.getDamageValue() < lastDamage;
        boolean snapped = same && broken && !wasBroken;
        lastSlot = slot;
        lastItem = tool.type.ordinal();
        wasBroken = broken;
        lastDamage = stack.getDamageValue();
        boolean trail = !broken && ArmoryVisuals.TRAILS.get() && player.isSwinging()
            && player.getCurrentSwing()!=null && player.getCurrentSwing().hand() == InteractionHand.MAIN_HAND
            && (tool.type == ToolType.CLEAVER || tool.type == ToolType.HAMMER || tool.type == ToolType.SCYTHE
                || tool.type == ToolType.LUMBERAXE);
        boolean charging = tool.type.isBow() && player.getUseItem()==stack && player.tickCount % 5 == 0;
        boolean enchanted = material.glow()!=0 || TraitLevels.of(stack).points(ToolModifiers.Upgrade.FIERY)>0;
        if(!trail && !(ArmoryVisuals.PARTICLES.get() && (repaired || snapped || charging ||
                !broken && enchanted && player.isSwinging() && player.tickCount % 4 == 0))) return;
        Vec3 forward = player.getLookAngle();
        Vec3 right = forward.cross(new Vec3(0,1,0)).normalize().scale(player.getMainArm()==HumanoidArm.RIGHT ? 1 : -1);
        int color = repaired ? 0x9bff89 : material.glow()!=0 ? material.glow() : material.highlight();
        var dust = new DustParticleOptions(color, snapped ? .62F : .38F);
        int count = snapped || repaired ? 5 : trail ? 3 : 1;
        for(int i=0;i<count;i++) {
            double phase = trail ? Math.PI * (player.getSwingAnimation(0) + i*.04) : 0;
            Vec3 pos = player.getEyePosition().add(forward.scale(.8 + .38*Math.sin(phase)))
                .add(right.scale(.45*Math.cos(phase))).add(0, -.25+.22*Math.sin(phase)+i*.025,0);
            level.addParticle(dust,pos.x,pos.y,pos.z,0,.025,0);
        }
    }
}
