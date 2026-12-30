package community.masterforge.tool;

import community.masterforge.MasterForge;
import community.masterforge.tool.ToolModifiers.Upgrade;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.resources.Identifier;

/** Material JSON, station recipes, JEI and the handbook share the same trait IDs. */
public final class TraitRegistry {
    public sealed interface Definition permits Behavior, Native, Upgrade {
        GuideTrait guideTrait(int level);
    }

    private record Native(String id) implements Definition {
        @Override public GuideTrait guideTrait(int level) {
            return GuideTrait.builtin(id, level * 5).withLevel(level);
        }
    }

    record Behavior(Identifier id, String trigger, String condition, String effect) implements Definition {
        @Override public GuideTrait guideTrait(int level) { return PackTrait.guideTrait(id, level); }
    }

    private static final Map<String, Definition> TRAITS = new LinkedHashMap<>();
    private static final List<Upgrade> UPGRADES;

    static {
        for (String id : List.of(
                "alien", "aquadynamic", "aridiculous", "autosmelt", "baconlicious", "blue_slimey",
                "breakable", "cheap", "cheapskate", "coldblooded", "crude", "crumbling",
                "dense", "duritae", "duritos", "ecological", "enderference", "endspeed",
                "established", "flammable", "fractured", "freezing", "hellish", "hovering",
                "insatiable", "jagged", "lightweight", "magnetic", "momentum", "overslime",
                "prickly", "serrated", "slimey", "spiky", "splintering", "splitting",
                "squeaky", "stonebound", "superheat", "tasty", "unnatural", "writable")) {
            register(id, new Native(id));
        }
        register("xp_mend", "passive", "always", "xp_mend");
        register("collect", "mine", "always", "collect");
        register("speedup", "speed", "always", "speedup");
        register("vein", "mine", "always", "vein");
        register("guard_projectile", "guard", "#minecraft:is_projectile", "guard");
        register("heal", "kill", "always", "heal");
        register("repair", "mine", "always", "repair");
        register("guard_always", "guard", "always", "guard");
        register("shockwave", "hit", "always", "shockwave");
        register("siphon", "hit", "always", "siphon");
        register("guard_magic", "guard", "magic", "guard");
        register("launch", "hit", "always", "launch");
        register("guard_fall", "guard", "#minecraft:is_fall", "guard");
        register("guard_explosion", "guard", "#minecraft:is_explosion", "guard");
        register("guard_melee", "guard", "melee", "guard");
        register("xp", "mine", "always", "xp");
        register("guard_fire", "guard", "#minecraft:is_fire", "guard");
        register("energy_capacity", "passive", "always", "energy_capacity");
        for (var upgrade : Upgrade.values()) {
            register(upgrade.id, upgrade);
        }
        UPGRADES = TRAITS.values().stream().filter(Upgrade.class::isInstance).map(Upgrade.class::cast).toList();
    }

    private TraitRegistry() {}

    private static void register(String id, String trigger, String condition, String effect) {
        register(id, new Behavior(Identifier.fromNamespaceAndPath(MasterForge.MOD_ID, id), trigger, condition, effect));
    }

    private static void register(String id, Definition definition) {
        if (TRAITS.putIfAbsent(id, definition) != null) throw new IllegalArgumentException("Duplicate trait " + id);
    }

    public static List<Upgrade> upgrades() { return UPGRADES; }

    static boolean contains(Identifier id) {
        return id.getNamespace().equals(MasterForge.MOD_ID) && TRAITS.containsKey(id.getPath());
    }

    static Definition definition(String path) { return TRAITS.get(path); }

    static Upgrade upgrade(Identifier id) { return contains(id) ? upgrade(id.getPath()) : null; }

    static Upgrade upgrade(String path) {
        return definition(path) instanceof Upgrade upgrade ? upgrade : null;
    }
}
