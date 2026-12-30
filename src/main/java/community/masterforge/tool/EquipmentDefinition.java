package community.masterforge.tool;

import com.google.gson.JsonParser;
import com.mojang.serialization.Codec;
import com.mojang.serialization.JsonOps;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Map;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;

/** Common station and modifier settings in the synchronized tool_definition registry. */
public sealed interface EquipmentDefinition permits ToolDefinition, ArmorDefinition {
    List<ToolDefinition.Part> parts();
    boolean requiresForge();
    ToolDefinition.Slots modifierSlots();
    Map<Identifier, Integer> traits();

    // Only the built-in fallback is cached. A world registry always takes precedence.
    final class Reference<T extends EquipmentDefinition> {
        private final ResourceKey<EquipmentDefinition> key;
        private final Class<T> type;
        private final Codec<T> codec;
        private volatile T fallback;

        Reference(String id, Class<T> type, Codec<T> codec) {
            this.key = ResourceKey.create(ToolDefinition.KEY, Identifier.fromNamespaceAndPath("masterforge", id));
            this.type = type;
            this.codec = codec;
        }

        T get() {
            var access = Material.registries();
            var registry = access == null ? null : access.lookup(ToolDefinition.KEY).orElse(null);
            if (registry != null) {
                var value = registry.getOrThrow(key).value();
                if (!type.isInstance(value)) throw new IllegalStateException("Expected " + type.getSimpleName() + " for " + key.identifier());
                return type.cast(value);
            }
            if (fallback == null) fallback = bundled();
            return fallback;
        }

        private T bundled() {
            String path = "/data/masterforge/masterforge/tool_definition/" + key.identifier().getPath() + ".json";
            try (var input = EquipmentDefinition.class.getResourceAsStream(path)) {
                if (input == null) throw new IllegalStateException("Missing " + path);
                var json = JsonParser.parseReader(new InputStreamReader(input, StandardCharsets.UTF_8));
                return codec.parse(JsonOps.INSTANCE, json).getOrThrow();
            } catch (IOException e) {
                throw new UncheckedIOException(e);
            }
        }
    }
}
