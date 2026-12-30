package community.masterforge.client.render;

import com.mojang.blaze3d.platform.NativeImage;
import com.mojang.serialization.MapCodec;
import community.masterforge.MasterForge;
import community.masterforge.registry.ModFluids;
import community.masterforge.registry.ModFluids.Metal;
import java.util.EnumMap;
import net.aquiferic.diversitycore.util.Chroma;
import net.minecraft.client.renderer.texture.SpriteContents;
import net.minecraft.client.renderer.texture.atlas.SpriteSource;
import net.minecraft.client.resources.model.sprite.SpriteId;
import net.minecraft.resources.Identifier;
import net.minecraft.server.packs.resources.ResourceManager;
import net.neoforged.neoforge.client.event.RegisterSpriteSourcesEvent;

/** Color the two animated grayscale sheets once at atlas load, before mipmaps are built. */
final class MoltenSprites implements SpriteSource {
    private static final MapCodec<MoltenSprites> CODEC = MapCodec.unit(new MoltenSprites());
    private static final EnumMap<Metal, SpriteId> STILL = sprites("still");
    private static final EnumMap<Metal, SpriteId> FLOW = sprites("flow");

    static void register(RegisterSpriteSourcesEvent event) {
        event.register(Identifier.fromNamespaceAndPath(MasterForge.MOD_ID, "molten"), CODEC);
    }

    private static EnumMap<Metal, SpriteId> sprites(String variant) {
        var result = new EnumMap<Metal, SpriteId>(Metal.class);
        for(var metal : Metal.values()) {
            if(metal == Metal.WATER || metal == Metal.LAVA || metal == Metal.MILK
                || metal == Metal.BLOOD || ModFluids.isIslandSlime(metal)) continue;
            result.put(metal, MoltenGeometry.sprite("molten/" + metal.id() + "_" + variant));
        }
        return result;
    }

    static SpriteId still(Metal metal) { return STILL.get(metal); }
    static SpriteId flow(Metal metal) { return FLOW.get(metal); }

    @Override public MapCodec<MoltenSprites> codec() { return CODEC; }

    @Override public void run(ResourceManager resources, Output output) {
        add(resources, output, "molten_metal", STILL);
        add(resources, output, "molten_metal_flow", FLOW);
    }

    private static void add(ResourceManager resources, Output output, String sheet, EnumMap<Metal, SpriteId> sprites) {
        var path = TEXTURE_ID_CONVERTER.idToFile(MoltenGeometry.sprite(sheet).texture());
        var resource = resources.getResource(path).orElse(null);
        if(resource == null) return;
        sprites.forEach((metal, sprite) -> output.add(sprite.texture(), loader ->
            loader.loadSprite(sprite.texture(), resource, (id, size, image, animation, metadata, texture) -> {
                colorize(image, metal.color);
                return new SpriteContents(id, size, image, animation, metadata, texture);
            })));
    }

    private static void colorize(NativeImage image, int base) {
        int[] palette = new int[256];
        // Both sheets have midtones near 156. Keep those close to the material color.
        for(int i = 0; i < palette.length; i++) {
            if(i < 156) {
                double shade = (156 - i) / 156.0;
                palette[i] = Chroma.blend(base, 0xFF362439, Chroma.BlendMode.MULTIPLY, shade);
            } else {
                double light = (i - 156) / 99.0;
                int soft = Chroma.blend(base, 0xFFFFEBC8, Chroma.BlendMode.SOFT_LIGHT, light);
                palette[i] = Chroma.blend(soft, 0xFFFFF1D8, Chroma.BlendMode.SCREEN, 0.54 * light * light);
            }
        }
        for(int y = 0; y < image.getHeight(); y++) {
            for(int x = 0; x < image.getWidth(); x++) {
                int pixel = image.getPixel(x, y);
                int value = (54 * (pixel >> 16 & 255) + 183 * (pixel >> 8 & 255) + 19 * (pixel & 255)) >> 8;
                image.setPixel(x, y, (pixel & 0xFF000000) | (palette[value] & 0xFFFFFF));
            }
        }
    }
}
