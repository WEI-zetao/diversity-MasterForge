package community.masterforge.smeltery;

import community.masterforge.tool.Material;
import community.masterforge.tool.ToolPartItem.Kind;
import community.masterforge.tool.ToolType;
import community.masterforge.tool.ToolComposition;
import community.masterforge.tool.ToolModifiers;
import community.masterforge.tool.ToolModifiers.Upgrade;
import com.google.gson.JsonParser;
import com.mojang.serialization.JsonOps;

public class MaterialCheck {
    static void run() {
        if(ToolType.SWORD.accepts(Kind.BINDING) || ToolType.AXE.accepts(Kind.HEAD)
            || ToolType.SHOVEL.accepts(Kind.AXE_HEAD) || !ToolType.SWORD.parts().equals(java.util.List.of(Kind.HANDLE, Kind.SMALL_BLADE, Kind.HANDLE))) {
            throw new AssertionError("wrong tool part compatibility");
        }
        int combinations = 0;
        for(Material head : Material.values()) {
            for(Material handle : Material.values()) {
                for(Material binding : Material.values()) {
                    ToolComposition original = new ToolComposition(head, handle, binding);
                    var encoded = ToolComposition.CODEC.encodeStart(JsonOps.INSTANCE, original).getOrThrow();
                    var decoded = ToolComposition.CODEC.parse(JsonOps.INSTANCE, encoded).getOrThrow();
                    if(!original.equals(decoded) || decoded.durability() < 1) throw new AssertionError("composition round trip");
                    for(int slot = 0; slot < 3; slot++) {
                        for(Material replacement : Material.values()) {
                            var changed = original.replace(slot, replacement);
                            if(changed.head() != (slot == 1 ? replacement : head)
                                || changed.handle() != (slot == 0 ? replacement : handle)
                                || changed.binding() != (slot == 2 ? replacement : binding))
                                throw new AssertionError("replacement changed unrelated parts");
                        }
                    }
                    combinations++;
                }
            }
        }
        if(new ToolComposition(Material.WOOD, Material.WOOD, Material.WOOD).durability() != 60) throw new AssertionError("wood durability");
        if(new ToolComposition(Material.STONE, Material.STONE, Material.STONE).durability() != 117) throw new AssertionError("stone durability");
        if(new ToolComposition(Material.IRON, Material.IRON, Material.IRON).durability() != 275) throw new AssertionError("iron durability");
        if(new ToolComposition(Material.WOOD, Material.STONE, Material.WOOD).durability() != 54) throw new AssertionError("stone handle");
        if(new ToolComposition(Material.FLINT, Material.FLINT, Material.FLINT).durability() != 72) throw new AssertionError("flint durability");
        if(new ToolComposition(Material.BONE, Material.BONE, Material.BONE).durability() != 75) throw new AssertionError("bone durability");
        var cobalt = new ToolComposition(Material.COBALT, Material.COBALT, Material.COBALT);
        var manyullyn = new ToolComposition(Material.MANYULLYN, Material.MANYULLYN, Material.MANYULLYN);
        if(cobalt.durability() != 840 || manyullyn.durability() != 1375
            || ToolType.PICKAXE.miningSpeed(cobalt) <= ToolType.PICKAXE.miningSpeed(manyullyn)
            || ToolType.SWORD.attack(cobalt) >= ToolType.SWORD.attack(manyullyn))
            throw new AssertionError("cobalt speed and manyullyn strength");
        for (var rigid : java.util.List.of(Material.STONE, Material.FLINT, Material.OBSIDIAN, Material.PRISMARINE,
                Material.ENDSTONE, Material.NETHERRACK, Material.PIGIRON, Material.PAPER, Material.SPONGE)) {
            if (Kind.BOW_LIMB.supports(rigid) || !Kind.BOW_GRIP.supports(rigid))
                throw new AssertionError("incorrect limb restriction for " + rigid.id);
        }
        if (!Kind.BOW_LIMB.supports(Material.BONE) || !Kind.BOW_LIMB.supports(Material.IRON)
                || Kind.BOW_LIMB.defaultMaterial(Material.STONE) != Material.WOOD)
            throw new AssertionError("missing valid bow limb");
        var bow = ToolType.SHORTBOW.composition(Material.IRON, Material.IRON, Material.STRING);
        if (ToolType.SHORTBOW.durability(bow) != 275 || ToolType.SHORTBOW.attack(bow) != 2F
                || bow.fourth().orElseThrow() != Material.IRON || bow.binding() != Material.STRING)
            throw new AssertionError("iron bow stats");
        var savedBow = ToolComposition.CODEC.encodeStart(JsonOps.INSTANCE, bow).getOrThrow();
        if (!bow.equals(ToolComposition.CODEC.parse(JsonOps.INSTANCE, savedBow).getOrThrow()))
            throw new AssertionError("bow grip persistence");
        var oldBow = new ToolComposition(Material.IRON, Material.IRON, Material.STRING);
        if (ToolType.SHORTBOW.durability(oldBow) != 250) throw new AssertionError("legacy bow");
        var invalid = JsonParser.parseString("{\"head\":\"unknown\",\"handle\":\"wood\",\"binding\":\"wood\"}");
        if(ToolComposition.CODEC.parse(JsonOps.INSTANCE, invalid).error().isEmpty()) throw new AssertionError("unknown material accepted");
        var oldModifiers = JsonParser.parseString("{\"diamond\":1,\"haste\":49,\"emerald\":0}");
        var upgrades = ToolModifiers.CODEC.parse(JsonOps.INSTANCE, oldModifiers).getOrThrow();
        if(upgrades.points(Upgrade.DIAMOND) != 1 || upgrades.points(Upgrade.HASTE) != 49 || upgrades.progress().containsKey(Upgrade.EMERALD))
            throw new AssertionError("legacy modifier data changed");
        var invalidModifiers = JsonParser.parseString("{\"haste\":-1}");
        if(ToolModifiers.CODEC.parse(JsonOps.INSTANCE, invalidModifiers).error().isEmpty())
            throw new AssertionError("out-of-range modifier progress accepted");
        System.out.println(combinations + " material combinations and codec checks passed");
    }
}
