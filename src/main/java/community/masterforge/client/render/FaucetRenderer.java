package community.masterforge.client.render;

import com.mojang.blaze3d.vertex.PoseStack;
import community.masterforge.smeltery.CastingEntity;
import community.masterforge.smeltery.FaucetEntity;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.client.renderer.blockentity.state.BlockEntityRenderState;
import net.minecraft.client.renderer.feature.ModelFeatureRenderer.CrumblingOverlay;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.core.Direction;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

final class FaucetRenderer implements BlockEntityRenderer<FaucetEntity, FaucetRenderer.State> {
    private final BlockEntityRendererProvider.Context context;

    FaucetRenderer(BlockEntityRendererProvider.Context context) { this.context = context; }

    static final class State extends BlockEntityRenderState {
        Direction facing;
        float bottom;
        MoltenGeometry.Appearance liquid;
    }

    @Override public State createRenderState() { return new State(); }

    @Override public AABB getRenderBoundingBox(FaucetEntity faucet) {
        return new AABB(faucet.getBlockPos()).expandTowards(0, -1, 0);
    }

    @Override public void extractRenderState(FaucetEntity faucet, State state, float tick, Vec3 camera, CrumblingOverlay overlay) {
        BlockEntityRenderer.super.extractRenderState(faucet, state, tick, camera, overlay);
        state.facing = faucet.getBlockState().getValue(BlockStateProperties.HORIZONTAL_FACING);
        var fluid = faucet.visibleFluid();
        state.liquid = fluid.isEmpty() ? null : MoltenGeometry.appearance(context.sprites(), fluid);
        state.bottom = .20F;
        if(faucet.getLevel() != null && faucet.getLevel().getBlockEntity(faucet.getBlockPos().below()) instanceof CastingEntity casting) {
            state.bottom = casting.liquidSurface(tick);
        }
    }

    @Override public void submit(State state, PoseStack pose, SubmitNodeCollector nodes, CameraRenderState camera) {
        if(state.liquid == null) return;
        float x = .5F - MoltenGeometry.SPOUT_OFFSET * state.facing.getStepX();
        float z = .5F - MoltenGeometry.SPOUT_OFFSET * state.facing.getStepZ();
        pose.pushPose();
        pose.translate(0, -1, 0);
        MoltenGeometry.trough(pose, nodes, state.liquid, state.facing, x, z);
        MoltenGeometry.stream(pose, nodes, state.liquid, x, z, state.bottom, MoltenGeometry.STREAM_TOP);
        pose.popPose();
    }
}
