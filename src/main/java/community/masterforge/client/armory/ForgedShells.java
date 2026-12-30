package community.masterforge.client.armory;

import community.masterforge.tool.TraitLevels;
import java.util.HashMap;
import java.util.Map;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.model.geom.builders.CubeDeformation;
import net.minecraft.client.model.geom.builders.CubeListBuilder;
import net.minecraft.client.model.geom.builders.LayerDefinition;
import net.minecraft.client.model.geom.builders.PartDefinition;
import net.minecraft.client.renderer.entity.state.HumanoidRenderState;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.ItemStack;

import static community.masterforge.tool.ToolModifiers.Upgrade.*;

/** Vanilla pose hierarchy and slot masks, with a dedicated UV island for raised plates. */
final class ForgedShells {
    private record Key(EquipmentSlot slot, String style, int upgrades) {}
    private static final Map<Key, HumanoidModel<HumanoidRenderState>> MODELS = new HashMap<>();

    static void clear() { MODELS.clear(); }

    static HumanoidModel<HumanoidRenderState> model(ItemStack stack, EquipmentSlot slot) {
        var mods = TraitLevels.of(stack);
        int flags = !ArmoryVisuals.ARMOR.get() ? 0 : switch(slot) {
            case HEAD -> (mods.points(NIGHT_VISION) > 0 ? 1 : 0) | (mods.points(RESPIRATION) > 0 ? 2 : 0)
                | (mods.points(AQUA_AFFINITY) > 0 ? 4 : 0);
            case CHEST -> (mods.points(PROTECTION) > 0 ? 1 : 0) | (mods.points(FIRE_PROTECTION) > 0 ? 2 : 0)
                | (mods.points(BLAST_PROTECTION) > 0 ? 4 : 0) | (mods.points(PROJECTILE_PROTECTION) > 0 ? 8 : 0);
            case LEGS -> mods.points(SWIFTNESS) > 0 ? 1 : 0;
            case FEET -> (mods.points(HIGH_STEP) > 0 ? 1 : 0) | (mods.points(FALL_CUSHION) > 0 ? 2 : 0)
                | (mods.points(DEPTH_STRIDER) > 0 ? 4 : 0) | (mods.points(FROST_WALKER) > 0 ? 8 : 0);
            default -> 0;
        };
        return MODELS.computeIfAbsent(new Key(slot, ArmoryVisuals.STYLE.get(), flags), ForgedShells::bake);
    }

    private static void plate(PartDefinition parent, String name, float x, float y, float z, int w, int h, int d) {
        parent.addOrReplaceChild(name, CubeListBuilder.create().texOffs(32, 0).addBox(x,y,z,w,h,d), PartPose.ZERO);
    }

    private static HumanoidModel<HumanoidRenderState> bake(Key key) {
        var mesh = HumanoidModel.createArmorMeshSet(new CubeDeformation(.5F), new CubeDeformation(1F)).get(key.slot);
        var root = mesh.getRoot();
        boolean heavy = key.style.equals("heavy"), light = key.style.equals("light");
        boolean first = (key.upgrades & 1) != 0, second = (key.upgrades & 2) != 0;
        boolean third = (key.upgrades & 4) != 0, fourth = (key.upgrades & 8) != 0;
        switch(key.slot) {
            case HEAD -> {
                var head = root.getChild("head");
                head.clearChild("hat");
                plate(head, "brow", -5, -7.7F, -5.5F, 10, 1, 1);
                if(!light) plate(head, "ridge", -.5F, -9.1F, -4, 1, 1, 8);
                if(heavy) plate(head, "neck_guard", -5, -3, 4.6F, 10, 4, 1);
                if(first) for(int x : new int[]{-4, 1}) plate(head, "lens"+x, x,-5.4F,-5.6F,3,1,1);
                if(third) for(int x : new int[]{-5, 4}) plate(head,"gill"+x,x,-4,-5.7F,1,3,2);
                if(second) plate(head, "filter",-1.5F,-2.5F,-5.6F,3,2,1);
            }
            case CHEST -> {
                var body = root.getChild("body");
                if(!light || first) {
                    // Front face starts at (20,22), continuing the body panel beneath the raised shell.
                    var uv = ArmoryVisuals.classic() ? CubeListBuilder.create().texOffs(32, 0)
                        : CubeListBuilder.create().texOffs(19, 21);
                    body.addOrReplaceChild("cuirass", uv.addBox(-4, 2,-3.55F,8,4,1), PartPose.ZERO);
                }
                plate(body, "clasp", -1,3,-3.9F,2,2,1);
                if(third) for(int y : new int[]{6,8,10}) plate(body,"rib"+y,-4,y,-3.45F,8,1,1);
                if(second) plate(body, "heat_shield", -3,2,2.6F,6,6,1);
                for(boolean left : new boolean[]{true,false}) {
                    var arm = root.getChild(left ? "left_arm" : "right_arm");
                    if(!light) plate(arm,"pauldron",left ? -2 : -5,heavy ? -4 : -3.5F,-3.5F,7,heavy ? 4 : 3,7);
                    if(fourth) plate(arm,"deflector",left ? 4 : -5,0,-2.5F,1,5,5);
                    if(heavy || first) plate(arm,"vambrace",left ? -1.5F : -4.5F,5,-3.4F,6,3,1);
                }
            }
            case LEGS, FEET -> {
                for(String side : new String[]{"left_leg","right_leg"}) {
                    var leg = root.getChild(side);
                    boolean left=side.equals("left_leg");
                    if(key.slot == EquipmentSlot.LEGS) {
                        if(first) for(int y : new int[]{2,4}) plate(leg,"wing"+y,left?2.3F:-3.3F,y,0,1,1,4);
                        if(!light) plate(leg, "knee", -2,5,-3,4,3,1);
                        if(heavy) plate(leg, "tasset", -2,1,-2.9F,4,3,1);
                    } else {
                        plate(leg, "toe", -2.5F,10,-3.65F,5,2,1);
                        if(first || heavy) plate(leg,"heel",-2.5F,10,2.45F,5,3,1);
                        if(second) plate(leg,"cushion",-2.5F,12.25F,-3,5,1,6);
                        if(third) plate(leg,"fin",left?2.65F:-3.65F,9,-1,1,2,6);
                        if(fourth) for(int x : new int[]{-2,1}) plate(leg,"cleat"+x,x,12.5F,-3.5F,1,1,7);
                    }
                }
            }
            default -> throw new IllegalArgumentException(key.slot.toString());
        }
        return new HumanoidModel<>(LayerDefinition.create(mesh,64,32).bakeRoot());
    }
}
