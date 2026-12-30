package community.masterforge.client.render;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.QuadInstance;
import com.mojang.math.Axis;
import java.util.Map;
import java.util.WeakHashMap;
import net.minecraft.client.renderer.texture.SpriteContents;
import net.minecraft.util.RandomSource;
import net.minecraft.client.renderer.SubmitNodeStorage;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.resources.model.geometry.ItemQuads;
import community.masterforge.registry.ModBlocks;
import community.masterforge.registry.ModFluids;
import community.masterforge.smeltery.CastingEntity;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.client.renderer.blockentity.state.BlockEntityRenderState;
import net.minecraft.client.renderer.feature.ModelFeatureRenderer.CrumblingOverlay;
import net.minecraft.client.renderer.item.ItemStackRenderState;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.client.resources.model.sprite.SpriteId;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.fluids.FluidStack;

final class CastingRenderer implements BlockEntityRenderer<CastingEntity, CastingRenderer.State> {
    static final class State extends BlockEntityRenderState {
        final ItemStackRenderState item = new ItemStackRenderState();
        final ItemStackRenderState product = new ItemStackRenderState();
        float opacity;
        Placement placement = Placement.DEFAULT;
        boolean basin;
        Direction facing;
        boolean basinBlock;
        float surface;
        TextureAtlasSprite cast;
        boolean formingCast;
        MoltenGeometry.Appearance liquid;
        Direction faucet;
    }

    // Coordinates are normalized to the full sprite, including transparent margins.
    private record Bounds(float centerX, float centerY, float width, float height) {
        static Bounds measure(SpriteContents sprite, boolean hole) {
            int w = sprite.width(), h = sprite.height();
            int left = w, top = h, right = 0, bottom = 0;
            for(int y = 0; y < h; y++) {
                for(int x = 0; x < w; x++) {
                    if(sprite.isTransparent(0, x, y) != hole) continue;
                    left = Math.min(left, x);
                    top = Math.min(top, y);
                    right = Math.max(right, x + 1);
                    bottom = Math.max(bottom, y + 1);
                }
            }
            if(right <= left || bottom <= top) return new Bounds(.5F, .5F, 1F, 1F);
            return new Bounds((left + right) / (2F * w), (top + bottom) / (2F * h),
                (right - left) / (float) w, (bottom - top) / (float) h);
        }
    }

    private record Placement(float x, float z, float width, float depth) {
        static final Placement DEFAULT = new Placement(.5F, .5F, MoltenGeometry.CAST_SIZE, MoltenGeometry.CAST_SIZE);

        static Placement fit(Bounds hole, Bounds item) {
            float size = MoltenGeometry.CAST_SIZE;
            float width = size * hole.width / item.width;
            float depth = size * hole.height / item.height;
            return new Placement(.5F + (hole.centerX - .5F) * size - (item.centerX - .5F) * width,
                .5F + (hole.centerY - .5F) * size - (item.centerY - .5F) * depth, width, depth);
        }
    }

    private final Map<SpriteContents, Bounds> openings = new WeakHashMap<>();
    private final Map<SpriteContents, Bounds> silhouettes = new WeakHashMap<>();
    private final RandomSource random = RandomSource.create(0);
    private final BlockEntityRendererProvider.Context context;

    CastingRenderer(BlockEntityRendererProvider.Context context) { this.context = context; }

    @Override public State createRenderState() { return new State(); }

    @Override public void extractRenderState(CastingEntity table, State state, float tick, Vec3 camera, CrumblingOverlay overlay) {
        BlockEntityRenderer.super.extractRenderState(table, state, tick, camera, overlay);
        state.surface = table.liquidSurface(tick);
        state.basin = table.isBasin();
        state.facing = table.getBlockState().getValue(BlockStateProperties.HORIZONTAL_FACING);
        var cast = table.visibleCast();
        state.cast = null;
        state.formingCast = table.formingCast();
        if(!cast.isEmpty()) {
            var id = BuiltInRegistries.ITEM.getKey(cast.getItem());
            state.cast = context.sprites().get(new SpriteId(MoltenGeometry.ITEM_ATLAS,
                Identifier.fromNamespaceAndPath(id.getNamespace(), "item/workshop_molds/" + id.getPath())));
        }
        var fluid = table.visibleRecipeFluid();
        if(fluid.isEmpty() && table.liquid() != null) {
            fluid = new FluidStack(ModFluids.source(table.liquid()), table.visibleCastingAmount());
        }
        state.liquid = fluid.isEmpty() ? null : MoltenGeometry.appearance(context.sprites(), fluid);
        state.faucet = null;
        if(table.streaming() && table.getLevel() != null) {
            var above = table.getLevel().getBlockState(table.getBlockPos().above());
            if(above.is(ModBlocks.FAUCET.get())) state.faucet = above.getValue(BlockStateProperties.HORIZONTAL_FACING);
        }
        var product = table.castingResult();
        state.basinBlock = state.basin && product.getItem() instanceof net.minecraft.world.item.BlockItem;
        state.opacity = table.coolingProgress(tick);
        context.itemModelResolver().updateForTopItem(state.product, product,
            state.basin && !state.basinBlock ? ItemDisplayContext.FIXED : ItemDisplayContext.NONE,
            table.getLevel(), null, (int) table.getBlockPos().asLong());
        state.placement = Placement.DEFAULT;
        if(state.cast != null && !product.isEmpty()) {
            random.setSeed(0);
            var material = state.product.pickParticleMaterial(random);
            if(material != null) {
                state.placement = Placement.fit(
                    openings.computeIfAbsent(state.cast.contents(), sprite -> Bounds.measure(sprite, true)),
                    silhouettes.computeIfAbsent(material.sprite().contents(), sprite -> Bounds.measure(sprite, false)));
            }
        }
        var displayed = state.cast == null && (product.isEmpty() || state.formingCast) ? table.displayedItem() : ItemStack.EMPTY;
        context.itemModelResolver().updateForTopItem(state.item, displayed,
            state.basin ? ItemDisplayContext.FIXED : ItemDisplayContext.NONE,
            table.getLevel(), null, (int) table.getBlockPos().asLong());
    }

    @Override public AABB getRenderBoundingBox(CastingEntity table) {
        return new AABB(table.getBlockPos()).expandTowards(0, 1, 0);
    }

    @Override public void submit(State state, PoseStack pose, SubmitNodeCollector nodes, CameraRenderState camera) {
        // South is the native orientation of the mold and item textures.
        pose.pushPose();
        if(!state.basin && state.facing != Direction.SOUTH) {
            pose.translate(.5F, 0F, .5F);
            pose.rotateDegrees(Axis.YP, -state.facing.toYRot());
            pose.translate(-.5F, 0F, -.5F);
        }
        if(state.cast != null) {
            MoltenGeometry.castSurface(pose, nodes, state.cast, state.liquid, state.surface, state.lightCoords);
        } else if(state.liquid != null) {
            float inset = state.basin ? .125F : .10F;
            float width = 1F - 2F * inset;
            MoltenGeometry.rectangularSurface(pose, nodes, state.liquid, inset, state.surface, inset, width, width);
        }
        if(!state.item.isEmpty()) {
            pose.pushPose();
            pose.translate(0.5F, state.basin ? 0.5F : state.formingCast ? state.surface + .012F : 0.96F, 0.5F);
            if(!state.basin) pose.rotateDegrees(Axis.XP, -90F);
            float scale = state.basin ? .68F : MoltenGeometry.CAST_SIZE;
            pose.scale(scale, scale, scale);
            state.item.submit(pose, nodes, state.lightCoords, OverlayTexture.NO_OVERLAY, 0);
            pose.popPose();
        }
        if(!state.product.isEmpty() && state.opacity > 0F) {
            pose.pushPose();
            if(state.basin) {
                pose.translate(.5F, state.basinBlock ? .56F : .5F, .5F);
                float scale = state.basinBlock ? .75F : .68F;
                // Keep the fading faces clear of the basin walls without lowering the top into the liquid.
                float width = state.basinBlock && state.opacity < 1F ? .74F : scale;
                pose.scale(width, scale, width);
            } else {
                var placement = state.placement;
                pose.translate(placement.x, state.cast == null ? .96F : 1.002F, placement.z);
                pose.rotateDegrees(Axis.XP, -90F);
                pose.scale(placement.width, placement.depth, MoltenGeometry.CAST_SIZE);
            }
            var collector = state.opacity >= 1F ? nodes : new FadingItemCollector(nodes, state.opacity);
            state.product.submit(pose, collector, state.lightCoords, OverlayTexture.NO_OVERLAY, 0);
            pose.popPose();
        }
        pose.popPose();

        if(state.liquid != null && state.faucet != null) {
            float x = .5F - MoltenGeometry.SPOUT_OFFSET * state.faucet.getStepX();
            float z = .5F - MoltenGeometry.SPOUT_OFFSET * state.faucet.getStepZ();
            MoltenGeometry.trough(pose, nodes, state.liquid, state.faucet, x, z);
            MoltenGeometry.stream(pose, nodes, state.liquid, x, z, state.surface, MoltenGeometry.STREAM_TOP);
        }
    }

    // Ordinary item layers ignore alpha on untinted faces. Keep the resolved transforms
    // and draw their quads through a translucent material during cooling.
    private static final class FadingItemCollector extends SubmitNodeStorage {
        private final SubmitNodeCollector target;
        private final float opacity;

        FadingItemCollector(SubmitNodeCollector target, float opacity) {
            this.target = target;
            this.opacity = opacity;
        }

        @Override public void submitItem(PoseStack pose, ItemDisplayContext display, int light, int overlay,
                                         int outline, int[] tints, ItemQuads quads, ItemStackRenderState.FoilType foil) {
            if(quads.isEmpty()) return;
            var atlas = quads.all().getFirst().materialInfo().sprite().atlasLocation();
            float alpha = opacity;
            target.submitCustomGeometry(pose, RenderTypes.entityTranslucent(atlas), (part, vertices) -> {
                var instance = new QuadInstance();
                instance.setLightCoords(light);
                instance.setOverlayCoords(overlay);
                for(var quad : quads.all()) {
                    int index = quad.materialInfo().tintIndex();
                    int tint = index >= 0 && index < tints.length ? tints[index] : -1;
                    instance.setColor((tint & 0xFFFFFF) | (Math.round((tint >>> 24) * alpha) << 24));
                    vertices.putBakedQuad(part, quad, instance);
                }
            });
        }
    }
}
