package community.masterforge.world;

import community.masterforge.registry.ModBlocks;
import community.masterforge.registry.ModEntities;
import community.masterforge.MasterForge;
import net.minecraft.core.BlockPos;
import net.minecraft.util.RandomSource;
import net.minecraft.util.random.Weighted;
import net.minecraft.util.valueproviders.UniformInt;
import net.minecraft.world.Difficulty;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.entity.monster.cubemob.Slime;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.ServerLevelAccessor;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.core.registries.Registries;
import net.minecraft.world.level.biome.MobSpawnSettings;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.level.LevelEvent;

@EventBusSubscriber(modid = MasterForge.MOD_ID)
public final class SlimeIslandSpawns {
    private SlimeIslandSpawns() {}

    @SubscribeEvent
    public static void chooseIslandSlime(LevelEvent.PotentialSpawns event) {
        if(event.getMobCategory() != MobCategory.MONSTER) return;
        var ground = event.getLevel().getBlockState(event.getPos().below());
        if (ground.is(ModBlocks.SLIMY_SOIL.get()) || ground.is(ModBlocks.ENDER_SLIMY_MUD.get())) {
            if (event.getLevel() instanceof ServerLevelAccessor level && level.getLevel().dimension() == Level.END) {
                add(event, ModEntities.ENDER_SLIME.get(), 10, 2, 4);
            } else {
                add(event, ModEntities.BLUE_SLIME.get(), 100, 2, 4);
            }
        } else if(ground.is(ModBlocks.MAGMA_SLIMY_SOIL.get())) {
            add(event, EntityTypes.MAGMA_CUBE, 150, 4, 6);
        }
    }

    private static void add(LevelEvent.PotentialSpawns event, EntityType<?> type, int weight, int min, int max) {
        if(event.getSpawnerDataList().stream().anyMatch(entry -> entry.value().type() == type)) return;
        event.addSpawnerData(new Weighted<>(new MobSpawnSettings.SpawnerData(type, UniformInt.of(min, max)), weight));
    }

    public static boolean canSpawn(EntityType<Slime> type, ServerLevelAccessor level, EntitySpawnReason reason,
                                   BlockPos pos, RandomSource random) {
        if (level.getDifficulty() == Difficulty.PEACEFUL) return false;
        if (EntitySpawnReason.isSpawner(reason)) return true;
        BlockPos below = pos.below();
        var ground = level.getBlockState(below);
        if (type == ModEntities.TERRACUBE.get()) {
            var world = level.getLevel();
            return world.dimension() == Level.OVERWORLD && level.getFluidState(pos).isEmpty()
                && ground.isValidSpawn(level, below, type)
                && world.structureManager().getStructureAt(pos,
                    world.registryAccess().lookupOrThrow(Registries.STRUCTURE).getOrThrow(ClayIslandStructure.KEY).value()).isValid()
                && Monster.isDarkEnoughToSpawn(level, pos, random);
        }
        boolean end = level.getLevel().dimension() == Level.END;
        if (type == ModEntities.ENDER_SLIME.get()) {
            return end && (ground.is(ModBlocks.SLIMY_SOIL.get())
                || ground.is(ModBlocks.ENDER_SLIMY_MUD.get())
                || ground.is(ModBlocks.CONGEALED_PURPLE_SLIME_BLOCK.get()));
        }
        return !end && (ground.is(ModBlocks.SLIMY_SOIL.get())
                || ground.is(ModBlocks.ENDER_SLIMY_MUD.get())
                || ground.is(ModBlocks.CONGEALED_BLUE_SLIME_BLOCK.get())
            || Slime.checkSlimeSpawnRules(type, level, reason, pos, random));
    }
}
