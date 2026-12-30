package community.masterforge.registry;

import community.masterforge.MasterForge;
import community.masterforge.gadget.FancyFrame;
import community.masterforge.gadget.Glowball;
import community.masterforge.gadget.PiggybackCarrier;
import community.masterforge.tool.ModularProjectile;
import community.masterforge.world.SlimeIslandSpawns;
import community.masterforge.world.IslandSlime;
import java.util.function.Supplier;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.entity.SpawnPlacementTypes;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.entity.monster.cubemob.Slime;
import net.minecraft.world.level.levelgen.Heightmap;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.event.entity.EntityAttributeCreationEvent;
import net.neoforged.neoforge.event.entity.RegisterSpawnPlacementsEvent;
import net.neoforged.neoforge.registries.DeferredRegister;

public final class ModEntities {
    private ModEntities() {}

    static final DeferredRegister<EntityType<?>> ENTITIES =
        DeferredRegister.create(Registries.ENTITY_TYPE, MasterForge.MOD_ID);
    public static final Supplier<EntityType<PiggybackCarrier>> PIGGYBACK_CARRIER =
        ENTITIES.register("piggyback_carrier", id -> EntityType.Builder
            .<PiggybackCarrier>of(PiggybackCarrier::new, MobCategory.MISC).sized(.05F, .05F)
            .noSummon().clientTrackingRange(10).updateInterval(1)
            .build(ResourceKey.create(Registries.ENTITY_TYPE, id)));
    public static final Supplier<EntityType<FancyFrame>> FANCY_FRAME_ENTITY =
        ENTITIES.register("fancy_frame", id -> EntityType.Builder
            .<FancyFrame>of(FancyFrame::new, MobCategory.MISC).sized(.5F, .5F)
            .clientTrackingRange(10).updateInterval(Integer.MAX_VALUE)
            .build(ResourceKey.create(Registries.ENTITY_TYPE, id)));
    public static final Supplier<EntityType<Glowball>> GLOWBALL_PROJECTILE =
        ENTITIES.register("glowball", id -> EntityType.Builder
            .<Glowball>of(Glowball::new, MobCategory.MISC).sized(.25F, .25F)
            .clientTrackingRange(4).updateInterval(10).build(ResourceKey.create(Registries.ENTITY_TYPE, id)));
    // Retain the original registry key so existing sky slimes still load.
    public static final Supplier<EntityType<Slime>> BLUE_SLIME = slime("blue_slime");
    public static final Supplier<EntityType<Slime>> ENDER_SLIME = slime("ender_slime");
    public static final Supplier<EntityType<Slime>> TERRACUBE = slime("terracube");

    private static Supplier<EntityType<Slime>> slime(String name) {
        return ENTITIES.register(name, id -> EntityType.Builder
            .<Slime>of(IslandSlime::new, MobCategory.MONSTER)
            .sized(.52F, .52F).eyeHeight(.325F).spawnDimensionsScale(4F).clientTrackingRange(10).notInPeaceful()
            .build(ResourceKey.create(Registries.ENTITY_TYPE, id)));
    }

    public static final Supplier<EntityType<ModularProjectile>> MODULAR_PROJECTILE =
        ENTITIES.register("modular_projectile", id -> EntityType.Builder
            .<ModularProjectile>of(ModularProjectile::new, MobCategory.MISC)
            .sized(.5F, .5F).clientTrackingRange(8).updateInterval(10)
            .build(ResourceKey.create(Registries.ENTITY_TYPE, id)));

    static void registerAttributesAndSpawns(IEventBus bus) {
        bus.addListener((RegisterSpawnPlacementsEvent event) -> {
            for (var type : java.util.List.of(BLUE_SLIME, ENDER_SLIME, TERRACUBE)) {
                event.register(type.get(), SpawnPlacementTypes.ON_GROUND,
                    Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, SlimeIslandSpawns::canSpawn,
                    RegisterSpawnPlacementsEvent.Operation.REPLACE);
            }
        });
        bus.addListener((EntityAttributeCreationEvent event) -> {
            for (var type : java.util.List.of(BLUE_SLIME, ENDER_SLIME, TERRACUBE)) {
                event.put(type.get(), Monster.createMonsterAttributes().build());
            }
        });
    }
}
