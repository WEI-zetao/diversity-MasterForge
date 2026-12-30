package community.masterforge.tool;

import community.masterforge.registry.ModDataComponents;
import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.common.util.FakePlayer;

public record AlienGrowth(int durabilityPool, int speedPool, int durability, int speed, int attack) {
    private static final int POINTS = 800;
    private static final int TICK_INTERVAL = 72;
    private static final Codec<Integer> STAT = Codec.intRange(0, POINTS);
    public static final Codec<AlienGrowth> CODEC = RecordCodecBuilder.<AlienGrowth>create(fields -> fields.group(
        STAT.fieldOf("durability_pool").forGetter(AlienGrowth::durabilityPool),
        STAT.fieldOf("speed_pool").forGetter(AlienGrowth::speedPool),
        STAT.fieldOf("durability").forGetter(AlienGrowth::durability),
        STAT.fieldOf("speed").forGetter(AlienGrowth::speed),
        STAT.fieldOf("attack").forGetter(AlienGrowth::attack)
    ).apply(fields, AlienGrowth::new)).validate(growth -> growth.durability <= growth.durabilityPool
        && growth.speed <= growth.speedPool && growth.attack <= growth.attackPool()
        ? com.mojang.serialization.DataResult.success(growth)
        : com.mojang.serialization.DataResult.error(() -> "Alien growth exceeds its assigned pool"));

    private int attackPool() { return POINTS - durabilityPool - speedPool; }

    static void tick(ItemStack tool, ToolComposition composition, Entity holder) {
        if(TraitLevels.forParts(tool, composition).rank("alien") == 0 || !(holder instanceof LivingEntity living)
            || holder instanceof FakePlayer || holder.tickCount % TICK_INTERVAL != 0 || living.getUseItem() == tool) return;
        AlienGrowth old = tool.get(ModDataComponents.ALIEN_GROWTH.get());
        if(old == null) {
            int durability = 0;
            int speed = 0;
            for(int i = 0; i < POINTS; i++) {
                int roll = living.getRandom().nextInt(3);
                if(roll == 0) durability++;
                if(roll == 1) speed++;
            }
            old = new AlienGrowth(durability, speed, 0, 0, 0);
        }
        int interval = holder.tickCount / TICK_INTERVAL;
        AlienGrowth next;
        if(interval % 3 == 0) {
            next = new AlienGrowth(old.durabilityPool, old.speedPool, old.durability, old.speed, Math.min(old.attack + 1, old.attackPool()));
        } else if(interval % 2 == 0) {
            next = new AlienGrowth(old.durabilityPool, old.speedPool, old.durability, Math.min(old.speed + 1, old.speedPool), old.attack);
        } else {
            next = new AlienGrowth(old.durabilityPool, old.speedPool, Math.min(old.durability + 1, old.durabilityPool), old.speed, old.attack);
        }
        if(!next.equals(tool.get(ModDataComponents.ALIEN_GROWTH.get()))) {
            tool.set(ModDataComponents.ALIEN_GROWTH.get(), next);
            ToolStacks.applyComposition(tool, composition);
        }
    }

    private static AlienGrowth active(ItemStack stack, ToolComposition composition) {
        return TraitLevels.forParts(stack, composition).rank("alien") > 0 ? stack.get(ModDataComponents.ALIEN_GROWTH.get()) : null;
    }

    public static int durability(ItemStack stack, ToolComposition composition) {
        AlienGrowth growth = active(stack, composition);
        return growth == null ? 0 : growth.durability;
    }

    public static float speed(ItemStack stack, ToolComposition composition) {
        AlienGrowth growth = active(stack, composition);
        return growth == null ? 0F : growth.speed * .007F;
    }

    public static float attack(ItemStack stack, ToolComposition composition) {
        AlienGrowth growth = active(stack, composition);
        return growth == null ? 0F : growth.attack * .005F;
    }
}
