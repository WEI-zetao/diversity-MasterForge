package community.masterforge.client.render;

import com.mojang.blaze3d.vertex.PoseStack;
import community.masterforge.smeltery.SmelteryEntity;
import community.masterforge.smeltery.SearedTankEntity;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.client.renderer.blockentity.state.BlockEntityRenderState;
import net.minecraft.client.renderer.feature.ModelFeatureRenderer.CrumblingOverlay;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.core.BlockPos;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

final class SmelteryRenderer implements BlockEntityRenderer<SmelteryEntity, SmelteryRenderer.State> {
    static final class State extends BlockEntityRenderState {
        BlockPos center;
        BlockPos tank;
        int capacity;
        int height, width, depth;
        int fuel;
        boolean hasTankLava;
        java.util.List<net.neoforged.neoforge.fluids.FluidStack> fluids = java.util.List.of();
    }

    private final BlockEntityRendererProvider.Context context;

    SmelteryRenderer(BlockEntityRendererProvider.Context context) { this.context = context; }

    @Override public State createRenderState() { return new State(); }

    @Override public void extractRenderState(SmelteryEntity furnace, State state, float tick, Vec3 camera, CrumblingOverlay overlay) {
        BlockEntityRenderer.super.extractRenderState(furnace, state, tick, camera, overlay);
        state.center = furnace.center();
        state.tank = furnace.tank();
        state.height = furnace.height();
        state.width = furnace.width();
        state.depth = furnace.depth();
        state.capacity = furnace.capacityMb();
        state.fuel = furnace.legacyLava();
        state.hasTankLava = state.tank != null && furnace.getLevel() != null
            && furnace.getLevel().getBlockEntity(state.tank) instanceof SearedTankEntity tank
            && tank.amount() > 0;
        state.fluids = state.center == null ? java.util.List.of() : furnace.visibleFluids();
    }

    @Override public AABB getRenderBoundingBox(SmelteryEntity furnace) {
        return new AABB(furnace.getBlockPos()).inflate(9, 256, 9).expandTowards(0, 8, 0);
    }

    @Override public void submit(State state, PoseStack pose, SubmitNodeCollector nodes, CameraRenderState camera) {
        if(state.center == null) return;
        int total = state.fluids.stream().mapToInt(net.neoforged.neoforge.fluids.FluidStack::getAmount).sum();
        int scale = Math.max(state.capacity, total);
        var origin = state.center.subtract(state.blockPos);
        float floor = origin.getY() + .02F;
        float bottom = floor;
        int accumulated = 0;
        for(var stack : state.fluids) {
            accumulated += stack.getAmount();
            float top = floor + (state.height - .04F) * accumulated / scale;
            MoltenGeometry.tankLayer(pose, nodes, MoltenGeometry.appearance(context.sprites(), stack),
                origin.getX(), origin.getZ(), state.width, state.depth, bottom, top);
            bottom = top;
        }
        if(state.tank != null && state.fuel > 0 && !state.hasTankLava) {
            pose.pushPose();
            pose.translate(state.tank.getX() - state.blockPos.getX(), state.tank.getY() - state.blockPos.getY(), state.tank.getZ() - state.blockPos.getZ());
            MoltenGeometry.tankLava(pose, nodes, context.sprites(), state.fuel / 1000F);
            pose.popPose();
        }
    }
}
