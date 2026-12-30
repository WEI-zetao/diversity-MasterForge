package community.masterforge.smeltery;

import community.masterforge.registry.ModFluids.Metal;
import com.mojang.datafixers.util.Either;
import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import community.masterforge.MasterForge;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.WeakHashMap;
import net.minecraft.core.Holder;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.tags.TagKey;
import net.minecraft.world.level.material.Fluid;
import java.io.IOException;
import net.neoforged.neoforge.registries.NewDatapackRegistryEvent;

public record MeltingPoint(Either<TagKey<Fluid>, Fluid> fluid, int temperature) {
    public static final ResourceKey<Registry<MeltingPoint>> KEY = ResourceKey.createRegistryKey(
        Identifier.fromNamespaceAndPath(MasterForge.MOD_ID, "melting_point"));
    private static final Codec<MeltingPoint> CODEC = RecordCodecBuilder.create(fields -> fields.group(
        Codec.mapEither(Codec.either(TagKey.hashedCodec(Registries.FLUID), BuiltInRegistries.FLUID.byNameCodec())
                .fieldOf("fluid"), TagKey.codec(Registries.FLUID).fieldOf("tag"))
            .<Either<TagKey<Fluid>, Fluid>>xmap(value -> value.map(f -> f, Either::left), f -> Either.left(f)).forGetter(MeltingPoint::fluid),
        Codec.intRange(1, 10000).fieldOf("temperature").forGetter(MeltingPoint::temperature)
    ).apply(fields, MeltingPoint::new));

    public static void register(NewDatapackRegistryEvent event) {
        event.worldRegistry(KEY, CODEC, CODEC);
    }

    // A specific fluid overrides a broad tag. Registry IDs break ties identically on both sides.
    private static final Comparator<Holder.Reference<MeltingPoint>> ORDER = Comparator
        .comparing((Holder.Reference<MeltingPoint> entry) -> entry.value().fluid.left().isPresent())
        .thenComparing(entry -> entry.key().identifier().toString());

    // Keep only ordered definitions, so tag membership is still evaluated after a tag reload.
    private static final Map<HolderLookup.RegistryLookup<MeltingPoint>, List<MeltingPoint>> DEFINITIONS =
        java.util.Collections.synchronizedMap(new WeakHashMap<>());

    @SuppressWarnings("deprecation")
    public static int resolve(HolderLookup.Provider registries, Fluid candidate) {
        if(registries == null) return candidate.getFluidType().getTemperature();
        var definitions = DEFINITIONS.computeIfAbsent(registries.lookupOrThrow(KEY),
            lookup -> lookup.listElements().sorted(ORDER).map(Holder::value).toList());
        for(var point : definitions) {
            if(point.fluid.map(tag -> candidate.builtInRegistryHolder().is(tag), f -> f == candidate)) return point.temperature;
        }
        return candidate.getFluidType().getTemperature();
    }

    // Fluid types are registered before any world datapack registries exist.
    public static int bundledTemperature(Metal metal) {
        String path = "/data/masterforge/masterforge/melting_point/" + metal.id() + ".json";
        try(var stream = MeltingPoint.class.getResourceAsStream(path)) {
            if(stream == null) throw new IllegalStateException("Missing " + path);
            try(var reader = new java.io.InputStreamReader(stream, java.nio.charset.StandardCharsets.UTF_8)) {
                return com.google.gson.JsonParser.parseReader(reader).getAsJsonObject().get("temperature").getAsInt();
            }
        } catch(IOException e) {
            throw new java.io.UncheckedIOException(path, e);
        }
    }
}
