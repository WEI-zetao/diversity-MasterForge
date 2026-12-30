package community.masterforge.client.armory;

import community.masterforge.registry.ModDataComponents;
import community.masterforge.tool.TraitLevels;
import community.masterforge.tool.ToolModifiers;
import net.aquiferic.diversitycore.util.Chroma;
import net.minecraft.world.item.ItemStack;
import static community.masterforge.tool.ToolModifiers.Upgrade.*;

/** Each zone reserves independent pixels for different upgrades. First matching inlay wins. */
final class ArmoryInlays {
    private record Detail(ToolModifiers.Upgrade upgrade, int bits, int color, int shadow) {
        Detail(ToolModifiers.Upgrade upgrade, int bits, int color) {
            this(upgrade, bits, color, ArmoryVisuals.Finish.shiftedShadow(Chroma.parse(color), Chroma.darken(color, 0.33)));
        }
    }

    private static final Detail[][] ZONES = {
        {},
        { new Detail(MENDING_MOSS, 2, 0x81d75a), new Detail(SILKTOUCH, 1, 0xffdc78),
          new Detail(NECROTIC, 4, 0xd8c6ac), new Detail(SOULBOUND, 8, 0xb896ff),
          new Detail(WEBBED, 3, 0xe6e5ec), new Detail(SWIFTNESS, 4, 0x78dcef),
          new Detail(FALL_CUSHION, 8, 0xdbfafc), new Detail(HIGH_STEP, 1, 0xb6bdca) },
        { new Detail(FIERY, 1, 0xff7315), new Detail(SHARPNESS, 8, 0xfffbea),
          new Detail(BEHEADING, 4, 0x599f90), new Detail(BANE, 2, 0xb1484b),
          new Detail(SMITE, 2, 0xf5ea91), new Detail(FROST_WALKER, 1, 0x8cdfff),
          new Detail(FIRE_PROTECTION, 4, 0xef591e), new Detail(FINS, 8, 0x46cabc) },
        { new Detail(DIAMOND, 8, 0x48f5e7), new Detail(EMERALD, 4, 0x3bef78),
          new Detail(LUCK, 1, 0x4278ff), new Detail(NETHERITE, 2, 0x826579),
          new Detail(SHULKING, 1, 0xde9add), new Detail(NIGHT_VISION, 8, 0x9cff68),
          new Detail(RESPIRATION, 2, 0x73deff), new Detail(AQUA_AFFINITY, 4, 0x36ade2),
          new Detail(DEPTH_STRIDER, 1, 0x49b4c1) },
        { new Detail(HASTE, 1, 0xff3830), new Detail(REINFORCED, 4, 0x673c9b),
          new Detail(KNOCKBACK, 2, 0x8ad6ff), new Detail(BLASTING, 8, 0xfb8a31),
          new Detail(HARVEST_WIDTH, 1, 0xb383ff), new Detail(HARVEST_HEIGHT, 4, 0x63cfff),
          new Detail(PROTECTION, 8, 0xe5f0fa), new Detail(BLAST_PROTECTION, 4, 0x856c9a),
          new Detail(PROJECTILE_PROTECTION, 2, 0xd2b580), new Detail(CREATIVE, 3, 0xe9aeff) }
    };

    // The small sprites have at most three usable bands per material. Reserve the
    // middle band for the first upgrade and the other bands for additional ones.
    static int indexed(ItemStack stack, int zone, int tone, int base, long tick) {
        int module = stack.getOrDefault(ModDataComponents.AE_UPGRADE.get(), 0);
        if(zone == 3 && tone == 3 && module > 0) return module == 1 ? 0x76ebff : 0xc172ff;
        var mods = TraitLevels.of(stack);
        int index = zone == 2 || tone == 2 ? 0 : tone == 1 ? 1 : 2;
        for(var detail : ZONES[zone]) {
            int points = mods.points(detail.upgrade);
            if(points == 0 || index-- > 0) continue;
            int strength = 128 + 96 * Math.min(points, detail.upgrade.maximum()) / detail.upgrade.maximum();
            if(ArmoryVisuals.ANIMATION.get() && (detail.upgrade == FIERY || detail.upgrade == HASTE))
                strength += (int)(22 * Math.sin(tick * .19));
            int dye = tone == 1 ? detail.shadow : detail.color;
            return Chroma.mix(base, dye, strength / 256.0);
        }
        return base;
    }

    static int apply(ItemStack stack, int zone, int mask, int base, long tick) {
        if(zone == 0) return base;
        if(zone == 3 && (mask & 2) != 0) {
            int module = stack.getOrDefault(ModDataComponents.AE_UPGRADE.get(), 0);
            if(module > 0) return module == 1 ? 0x76ebff : 0xc172ff;
        }
        var mods = TraitLevels.of(stack);
        for(var detail : ZONES[zone]) {
            // Noisy surfaces get small inlays. Plain areas take a wider band at high levels.
            if(mask!=0 && (mask & detail.bits) != detail.bits) continue;
            int points = mods.points(detail.upgrade);
            if(points == 0) continue;
            int maximum = detail.upgrade.maximum();
            if(mask==0 && points < maximum) continue;
            int strength = Math.min(245, 145 + 100 * Math.min(points, maximum) / maximum);
            if(ArmoryVisuals.ANIMATION.get() && (detail.upgrade == FIERY || detail.upgrade == HASTE))
                strength += (int)(22 * Math.sin(tick * .19 + mask));
            return Chroma.mix(base, detail.color, strength / 256.0);
        }
        return base;
    }
}
