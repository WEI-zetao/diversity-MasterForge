package community.masterforge.tool;


public final class ProjectileMaterials {
    public record Shaft(float multiplier, int bonusRounds) {}
    public record Limb(float drawSpeed, float range, float damage) {}
    public record Fletching(float accuracy, float multiplier) {}

    private ProjectileMaterials() {}

    public static Limb limb(Material material) {
        var stats = material.stats();
        var base = material.fromPack() ? material.base().stats() : stats;
        return new Limb(1 + stats.drawSpeed().orElse(base.drawSpeed().orElse(0F)),
            1 + stats.velocity().orElse(base.velocity().orElse(0F)),
            stats.limbDamage().orElse(base.limbDamage().orElse(0F)));
    }

    public static Shaft shaft(Material material) {
        var stats = material.projectile();
        return new Shaft(stats.shaftMultiplier(), stats.bonusRounds());
    }

    public static Fletching fletching(Material material) {
        var stats = material.projectile();
        return new Fletching(stats.accuracy(), stats.fletchingMultiplier());
    }

    public static net.minecraft.network.chat.Component stats(ToolPartItem.Kind part, Material material) {
        return switch(part) {
            case BOW_GRIP -> net.minecraft.network.chat.Component.translatable("tooltip.masterforge.grip_stats",
                percent(material.stats().gripDurability()), material.stats().gripAccuracy(),
                material.stats().gripDamage().orElse(material.attack()));
            case BOW_LIMB -> {
                var stats = limb(material);
                yield net.minecraft.network.chat.Component.translatable("tooltip.masterforge.limb_stats",
                    material.limbDurability(), percent(stats.drawSpeed()), percent(stats.range()), material.stats().limbAccuracy(), String.format(java.util.Locale.ROOT, "%+.1f", stats.damage()));
            }
            case ARROW_SHAFT -> {
                var stats = shaft(material);
                yield net.minecraft.network.chat.Component.translatable("tooltip.masterforge.shaft_stats",
                    percent(stats.multiplier()), stats.bonusRounds());
            }
            case FLETCHING -> {
                var stats = fletching(material);
                yield net.minecraft.network.chat.Component.translatable("tooltip.masterforge.fletching_stats",
                    percent(stats.accuracy()), percent(stats.multiplier()));
            }
            case BOWSTRING -> net.minecraft.network.chat.Component.translatable("tooltip.masterforge.bowstring_stats", "100%");
            default -> net.minecraft.network.chat.Component.empty();
        };
    }

    private static String percent(float multiplier) {
        return Math.round(multiplier * 100) + "%";
    }

    static int durability(ToolComposition composition) {
        var shaft = shaft(composition.handle());
        int head = Math.round(composition.head().headDurability() * fletching(composition.binding()).multiplier());
        return Math.round(head * shaft.multiplier()) + shaft.bonusRounds() * ModularAmmo.WEAR_PER_SHOT;
    }
}
