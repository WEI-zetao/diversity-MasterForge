package community.masterforge.client.render;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import community.masterforge.MasterForge;
import community.masterforge.registry.ModFluids;
import community.masterforge.registry.ModFluids.Metal;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.client.resources.model.sprite.SpriteGetter;
import net.minecraft.client.resources.model.sprite.SpriteId;
import net.minecraft.resources.Identifier;

public final class MoltenGeometry {
    private static final int FULL_BRIGHT = 0xF000F0;
    private static final float STREAM_RADIUS = .074F;
    static final float STREAM_TOP = 1.413F;
    static final float SPOUT_OFFSET = 2F / 16F - STREAM_RADIUS;
    static final Identifier ITEM_ATLAS = Identifier.withDefaultNamespace("textures/atlas/items.png");
    private static final Identifier BLOCK_ATLAS = Identifier.withDefaultNamespace("textures/atlas/blocks.png");

    static final SpriteId STILL = sprite("molten_metal");
    static final SpriteId SLIME = sprite("slime_liquid");
    private static final SpriteId FLOW = sprite("molten_metal_flow");
    private static final SpriteId SLIME_FLOW = sprite("slime_liquid_flow");
    private static final SpriteId BLOOD = new SpriteId(BLOCK_ATLAS, Identifier.parse("diversitycore:block/fluid/thin_fluid_still"));
    private static final SpriteId BLOOD_FLOW = new SpriteId(BLOCK_ATLAS, Identifier.parse("diversitycore:block/fluid/thin_fluid_flow"));
    public static final SpriteId LAVA = new SpriteId(BLOCK_ATLAS,
        Identifier.withDefaultNamespace("block/lava_still"));

    private static final SpriteId WATER = new SpriteId(BLOCK_ATLAS,
        Identifier.withDefaultNamespace("block/water_still"));
    private static final SpriteId WATER_FLOW = new SpriteId(BLOCK_ATLAS,
        Identifier.withDefaultNamespace("block/water_flow"));
    private static final SpriteId LAVA_FLOW = new SpriteId(BLOCK_ATLAS,
        Identifier.withDefaultNamespace("block/lava_flow"));

    private MoltenGeometry() {}

    public static int tint(Metal metal) {
        return MoltenSprites.still(metal) == null ? metal.color : 0xFFFFFFFF;
    }

    public static SpriteId still(Metal material) {
        return switch(material) {
            case WATER -> WATER;
            case LAVA -> LAVA;
            case BLOOD -> BLOOD;
            case BLUE_SLIME, PURPLE_SLIME -> SLIME;
            case MILK -> STILL;
            default -> MoltenSprites.still(material);
        };
    }

    static SpriteId flowing(Metal material) {
        return switch(material) {
            case WATER -> WATER_FLOW;
            case LAVA -> LAVA_FLOW;
            case BLOOD -> BLOOD_FLOW;
            case BLUE_SLIME, PURPLE_SLIME -> SLIME_FLOW;
            case MILK -> FLOW;
            default -> MoltenSprites.flow(material);
        };
    }

    record Appearance(net.minecraft.client.renderer.texture.TextureAtlasSprite still,
            net.minecraft.client.renderer.texture.TextureAtlasSprite flowing, int color, boolean translucent) {}

    static Appearance appearance(SpriteGetter sprites, net.neoforged.neoforge.fluids.FluidStack stack) {
        var fluid = stack.getFluid();
        var metal = ModFluids.metal(fluid);
        if(metal != null && metal != Metal.WATER && metal != Metal.LAVA && metal != Metal.MILK) return new Appearance(sprites.get(still(metal)), sprites.get(flowing(metal)), tint(metal), false);
        var model = net.minecraft.client.Minecraft.getInstance().getModelManager().getFluidStateModelSet().get(fluid.defaultFluidState());
        int tint = model.fluidTintSource() == null ? 0xFFFFFFFF : model.fluidTintSource().colorAsStack(stack);
        return new Appearance(model.stillMaterial().sprite(), model.flowingMaterial().sprite(), tint,
            model.layer() == net.minecraft.client.renderer.chunk.ChunkSectionLayer.TRANSLUCENT);
    }

    static SpriteId sprite(String name) {
        return new SpriteId(BLOCK_ATLAS, Identifier.fromNamespaceAndPath(MasterForge.MOD_ID, "block/" + name));
    }

    static void surface(PoseStack pose, SubmitNodeCollector nodes, SpriteGetter sprites, Metal metal,
            float x, float y, float z, float size) {
        surface(pose, nodes, sprites, still(metal), tint(metal), x, y, z, size);
    }

    static void lava(PoseStack pose, SubmitNodeCollector nodes, SpriteGetter sprites, float y) {
        surface(pose, nodes, sprites, LAVA, 0xFFFFFFFF, 0.13F, y, 0.13F, 0.74F);
    }

    static void tankLava(PoseStack pose, SubmitNodeCollector nodes, SpriteGetter sprites, float fill) {
        var texture = sprites.get(LAVA);
        tankFuel(pose, nodes, new Appearance(texture, texture, 0xFFFFFFFF, false), fill);
    }

    static void tankFuel(PoseStack pose, SubmitNodeCollector nodes, Appearance fuel, float fill) {
        float min = .08F / 16F, max = 1F - min, bottom = min;
        float top = bottom + (max - bottom) * Math.clamp(fill, 0F, 1F);
        rectangularSurface(pose, nodes, fuel, min, top, min, max - min, max - min);
        nodes.submitCustomGeometry(pose, materialType(fuel.translucent()), (part, vertices) -> {
            var out = fuel.still().wrap(vertices);
            int color = fuel.color();
            side(part, out, min, min, max, min, bottom, top, color, 0, -1);
            side(part, out, max, min, max, max, bottom, top, color, 1, 0);
            side(part, out, max, max, min, max, bottom, top, color, 0, 1);
            side(part, out, min, max, min, min, bottom, top, color, -1, 0);
        });
    }

    static void surface(PoseStack pose, SubmitNodeCollector nodes, SpriteGetter sprites, SpriteId sprite,
            int color, float x, float y, float z, float size) {
        rectangularSurface(pose, nodes, sprites, sprite, color, x, y, z, size, size);
    }

    static void rectangularSurface(PoseStack pose, SubmitNodeCollector nodes, SpriteGetter sprites, SpriteId sprite,
            int color, float x, float y, float z, float width, float depth) {
        rectangularSurface(pose, nodes, sprites.get(sprite), color, false, x, y, z, width, depth);
    }

    static void rectangularSurface(PoseStack pose, SubmitNodeCollector nodes, Appearance appearance,
            float x, float y, float z, float width, float depth) {
        rectangularSurface(pose, nodes, appearance.still(), appearance.color(), appearance.translucent(), x, y, z, width, depth);
    }

    private static void rectangularSurface(PoseStack pose, SubmitNodeCollector nodes,
            net.minecraft.client.renderer.texture.TextureAtlasSprite texture, int color,
            boolean translucent, float x, float y, float z, float width, float depth) {
        nodes.submitCustomGeometry(pose, materialType(translucent), (part, vertices) -> {
            var buffer = texture.wrap(vertices);
            top(part, buffer, x, y, z, width, depth, color, FULL_BRIGHT);
        });
    }

    static final float CAST_INSET = 1F / 16F;
    static final float CAST_SIZE = 1F - 2F * CAST_INSET;

    private record Strip(float u, float v, float endU, float endV) {}
    private record Wall(float u, float v, float endU, float endV, float sampleU, float sampleV, int nx, int nz) {}
    private record Cavity(java.util.List<Strip> strips, java.util.List<Wall> walls) {}

    // Atlas reload replaces the sprite contents. Cached meshes never retain the key.
    private static final java.util.Map<net.minecraft.client.renderer.texture.SpriteContents, Cavity> CAVITIES =
        new java.util.WeakHashMap<>();

    private static Cavity cavity(net.minecraft.client.renderer.texture.SpriteContents mask) {
        int w = mask.width(), h = mask.height();
        var strips = new java.util.ArrayList<Strip>();
        var walls = new java.util.ArrayList<Wall>();
        for(int z = 0; z < h; z++) {
            for(int x = 0; x < w;) {
                if(!mask.isTransparent(0, x, z)) { x++; continue; }
                int start = x;
                float v = (float)z/h, b = (z+1F)/h;
                while(x < w && mask.isTransparent(0, x, z)) {
                    float u = (float)x/w, r = (x+1F)/w;
                    if(z > 0 && !mask.isTransparent(0,x,z-1))
                        walls.add(new Wall(r,v,u,v,(x+.5F)/w,(z-.5F)/h,0,1));
                    if(z+1 < h && !mask.isTransparent(0,x,z+1))
                        walls.add(new Wall(u,b,r,b,(x+.5F)/w,(z+1.5F)/h,0,-1));
                    x++;
                }
                float u = (float)start/w, r = (float)x/w;
                if(start > 0) walls.add(new Wall(u,v,u,b,(start-.5F)/w,(z+.5F)/h,1,0));
                if(x < w) walls.add(new Wall(r,b,r,v,(x+.5F)/w,(z+.5F)/h,-1,0));
                strips.add(new Strip(u,v,r,b));
            }
        }
        return new Cavity(strips, walls);
    }

    static void castSurface(PoseStack pose, SubmitNodeCollector nodes,
            net.minecraft.client.renderer.texture.TextureAtlasSprite cast, Appearance fluid, float liquidY, int light) {
        float inset = CAST_INSET;
        float size = CAST_SIZE;
        var mesh = CAVITIES.computeIfAbsent(cast.contents(), MoltenGeometry::cavity);
        nodes.submitCustomGeometry(pose, RenderTypes.entityCutout(MoltenGeometry.ITEM_ATLAS), (part, vertices) -> {
            var out = cast.wrap(vertices);
            top(part, out, inset, .997F, inset, size, size, 0xFFFFFFFF, light);
            for(var w : mesh.walls) {
                float x = inset + w.u*size, z = inset + w.v*size;
                float x2 = inset + w.endU*size, z2 = inset + w.endV*size;
                vertex(part,out,x,.997F,z,w.sampleU,w.sampleV,-1,w.nx,0,w.nz,light);
                vertex(part,out,x2,.997F,z2,w.sampleU,w.sampleV,-1,w.nx,0,w.nz,light);
                vertex(part,out,x2,.938F,z2,w.sampleU,w.sampleV,-1,w.nx,0,w.nz,light);
                vertex(part,out,x,.938F,z,w.sampleU,w.sampleV,-1,w.nx,0,w.nz,light);
            }
        });
        if(fluid == null) return;
        nodes.submitCustomGeometry(pose, materialType(fluid.translucent()), (part, vertices) -> {
            var out = fluid.still().wrap(vertices);
            for(var strip : mesh.strips) {
                float u0 = strip.u, u1 = strip.endU, v0 = strip.v, v1 = strip.endV;
                float x0 = inset + u0*size, x1 = inset + u1*size;
                float z0 = inset + v0*size, z1 = inset + v1*size;
                vertex(part, out, x0, liquidY, z0, u0, v0, fluid.color(), 0, 1, 0);
                vertex(part, out, x0, liquidY, z1, u0, v1, fluid.color(), 0, 1, 0);
                vertex(part, out, x1, liquidY, z1, u1, v1, fluid.color(), 0, 1, 0);
                vertex(part, out, x1, liquidY, z0, u1, v0, fluid.color(), 0, 1, 0);
            }
        });
    }

    private static net.minecraft.client.renderer.rendertype.RenderType materialType(boolean translucent) {
        return translucent ? RenderTypes.entityTranslucent(BLOCK_ATLAS) : RenderTypes.entityCutout(BLOCK_ATLAS);
    }

    static void trough(PoseStack pose, SubmitNodeCollector nodes, SpriteGetter sprites, Metal metal,
            net.minecraft.core.Direction facing, float x, float z) {
        trough(pose, nodes, new Appearance(sprites.get(still(metal)), sprites.get(flowing(metal)), tint(metal), false), facing, x, z);
    }

    static void trough(PoseStack pose, SubmitNodeCollector nodes, Appearance appearance,
            net.minecraft.core.Direction facing, float x, float z) {
        var texture = appearance.flowing();
        float dx = facing.getStepX(), dz = facing.getStepZ();
        float backX = 0.5F - dx * 0.499F, backZ = 0.5F - dz * 0.499F;
        int color = appearance.color();
        nodes.submitCustomGeometry(pose, materialType(appearance.translucent()), (part, vertices) -> {
            var out = texture.wrap(vertices);
            float w = STREAM_RADIUS, y = STREAM_TOP;
            vertex(part, out, backX + dz*w, y, backZ - dx*w, 0, 0, color, 0, 1, 0);
            vertex(part, out, x + dz*w, y, z - dx*w, 0, 1, color, 0, 1, 0);
            vertex(part, out, x - dz*w, y, z + dx*w, 1, 1, color, 0, 1, 0);
            vertex(part, out, backX - dz*w, y, backZ + dx*w, 1, 0, color, 0, 1, 0);
        });
    }

    static void stream(PoseStack pose, SubmitNodeCollector nodes, SpriteGetter sprites, Metal metal,
            float x, float z, float bottom, float top) {
        stream(pose, nodes, new Appearance(sprites.get(still(metal)), sprites.get(flowing(metal)), tint(metal), false), x, z, bottom, top);
    }

    static void stream(PoseStack pose, SubmitNodeCollector nodes, Appearance appearance, float x, float z, float bottom, float top) {
        var texture = appearance.flowing();
        nodes.submitCustomGeometry(pose, materialType(appearance.translucent()), (part, vertices) -> {
            var buffer = texture.wrap(vertices);
            float r = STREAM_RADIUS;
            int color = appearance.color();
            side(part, buffer, x-r, z-r, x+r, z-r, bottom, top, color, 0, -1);
            side(part, buffer, x+r, z-r, x+r, z+r, bottom, top, color, 1, 0);
            side(part, buffer, x+r, z+r, x-r, z+r, bottom, top, color, 0, 1);
            side(part, buffer, x-r, z+r, x-r, z-r, bottom, top, color, -1, 0);
        });
    }

    static void tankLayer(PoseStack pose, SubmitNodeCollector nodes, Appearance appearance,
            float x, float z, int width, int depth, float bottom, float height) {
        var texture = appearance.still();
        int color = appearance.color();
        // A single submission per liquid layer keeps large tanks from flooding the render queue.
        nodes.submitCustomGeometry(pose, materialType(appearance.translucent()), (part, vertices) -> {
            var out = texture.wrap(vertices);
            for(int dx = 0; dx < width; dx++) {
                for(int dz = 0; dz < depth; dz++) top(part, out, x + dx, height, z + dz, 1, 1, color, FULL_BRIGHT);
            }
            for(float low = bottom; low < height; low += 1) {
                float high = Math.min(low + 1, height);
                for(int dx = 0; dx < width; dx++) {
                    side(part, out, x + dx, z + .001F, x + dx + 1, z + .001F, low, high, color, 0, -1);
                    side(part, out, x + dx + 1, z + depth - .001F, x + dx, z + depth - .001F, low, high, color, 0, 1);
                }
                for(int dz = 0; dz < depth; dz++) {
                    side(part, out, x + .001F, z + dz + 1, x + .001F, z + dz, low, high, color, -1, 0);
                    side(part, out, x + width - .001F, z + dz, x + width - .001F, z + dz + 1, low, high, color, 1, 0);
                }
            }
        });
    }

    private static void top(PoseStack.Pose part, VertexConsumer out, float x, float y, float z,
                            float width, float depth, int color, int light) {
        vertex(part, out, x, y, z, 0, 0, color, 0, 1, 0, light);
        vertex(part, out, x, y, z + depth, 0, 1, color, 0, 1, 0, light);
        vertex(part, out, x + width, y, z + depth, 1, 1, color, 0, 1, 0, light);
        vertex(part, out, x + width, y, z, 1, 0, color, 0, 1, 0, light);
    }

    private static void side(PoseStack.Pose pose, VertexConsumer out, float x1, float z1, float x2, float z2,
            float bottom, float top, int color, float nx, float nz) {
        vertex(pose, out, x1, top, z1, 0, 0, color, nx, 0, nz);
        vertex(pose, out, x2, top, z2, 1, 0, color, nx, 0, nz);
        vertex(pose, out, x2, bottom, z2, 1, 1, color, nx, 0, nz);
        vertex(pose, out, x1, bottom, z1, 0, 1, color, nx, 0, nz);
    }

    private static void vertex(PoseStack.Pose pose, VertexConsumer out, float x, float y, float z,
            float u, float v, int color, float nx, float ny, float nz) {
        vertex(pose, out, x, y, z, u, v, color, nx, ny, nz, FULL_BRIGHT);
    }

    private static void vertex(PoseStack.Pose pose, VertexConsumer out, float x, float y, float z,
            float u, float v, int color, float nx, float ny, float nz, int light) {
        out.addVertex(pose, x, y, z);
        out.setColor(color);
        out.setUv(u, v);
        out.setOverlay(OverlayTexture.NO_OVERLAY);
        out.setLight(light);
        out.setNormal(pose, nx, ny, nz);
    }
}
