package community.masterforge.client.render;

import com.mojang.blaze3d.vertex.PoseStack;
import community.masterforge.smeltery.SearedTankEntity;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.client.renderer.blockentity.state.BlockEntityRenderState;
import net.minecraft.client.renderer.feature.ModelFeatureRenderer.CrumblingOverlay;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.world.phys.Vec3;

final class SearedTankRenderer implements BlockEntityRenderer<SearedTankEntity, SearedTankRenderer.State> {
    static final class State extends BlockEntityRenderState {
        float fill;
        MoltenGeometry.Appearance fuel;
    }

    private final BlockEntityRendererProvider.Context context;

    SearedTankRenderer(BlockEntityRendererProvider.Context context) { this.context = context; }

    @Override public State createRenderState() { return new State(); }

    @Override public void extractRenderState(SearedTankEntity tank, State state, float tick, Vec3 camera, CrumblingOverlay overlay) {
        BlockEntityRenderer.super.extractRenderState(tank, state, tick, camera, overlay);
        var fuel = tank.storedFuel();
        state.fill = (float) fuel.getAmount() / SearedTankEntity.CAPACITY;
        state.fuel = fuel.isEmpty() ? null : MoltenGeometry.appearance(context.sprites(), fuel);
    }

    @Override public void submit(State state, PoseStack pose, SubmitNodeCollector nodes, CameraRenderState camera) {
        if (state.fuel != null) MoltenGeometry.tankFuel(pose, nodes, state.fuel, state.fill);
    }
}
