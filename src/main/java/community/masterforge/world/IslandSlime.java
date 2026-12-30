package community.masterforge.world;

import community.masterforge.registry.ModEntities;
import community.masterforge.registry.ModItems;
import community.masterforge.registry.ModParts;
import community.masterforge.tool.Material;
import community.masterforge.tool.ModularArmor;
import community.masterforge.tool.ToolPartItem.Kind;
import net.minecraft.world.item.crafting.CraftingInput;
import java.util.List;
import net.minecraft.core.particles.ItemParticleOption;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.Mth;
import net.minecraft.world.DifficultyInstance;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.MoverType;
import net.minecraft.world.entity.SpawnGroupData;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.monster.cubemob.AbstractCubeMob;
import net.minecraft.world.entity.monster.cubemob.Slime;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.ServerLevelAccessor;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.minecraft.world.phys.Vec3;

// Adapted from SlimeKnights' ArmoredSlimeEntity, SkySlimeEntity, EnderSlimeEntity
// and TerracubeEntity (MIT, see META-INF/LICENSE-TinkersConstruct.txt).
public final class IslandSlime extends Slime {
    private static final EntityDataAccessor<Boolean> METAL =
        SynchedEntityData.defineId(IslandSlime.class, EntityDataSerializers.BOOLEAN);
    private double rebound;

    public IslandSlime(EntityType<? extends Slime> type, Level level) {
        super(type, level);
    }

    private boolean sky() {
        return getType() == ModEntities.BLUE_SLIME.get();
    }

    private boolean clay() {
        return getType() == ModEntities.TERRACUBE.get();
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        super.defineSynchedData(builder);
        builder.define(METAL, false);
    }

    public boolean isMetal() {
        return entityData.get(METAL);
    }

    private void setMetal(boolean value) {
        entityData.set(METAL, value && !clay());
        getAttribute(Attributes.ARMOR).setBaseValue(isMetal() ? getSize() : 0);
    }

    @Override
    public void setSize(int size, boolean heal) {
        super.setSize(size, heal);
        setMetal(isMetal());
    }

    @Override
    protected void addAdditionalSaveData(ValueOutput output) {
        super.addAdditionalSaveData(output);
        output.putBoolean("metal", isMetal());
    }

    @Override
    protected void readAdditionalSaveData(ValueInput input) {
        super.readAdditionalSaveData(input);
        setMetal(input.getBooleanOr("metal", false));
    }

    @Override
    public SpawnGroupData finalizeSpawn(ServerLevelAccessor level, DifficultyInstance difficulty,
            EntitySpawnReason reason, SpawnGroupData group) {
        var data = super.finalizeSpawn(level, difficulty, reason, group);
        setMetal(!clay() && random.nextFloat() < 0.15F);
        float factor = difficulty.getSpecialMultiplier();
        setCanPickUpLoot(random.nextFloat() < 0.55F * factor);
        if (random.nextFloat() < 0.15F * factor) {
            var helmet = spawnHelmet();
            if (!helmet.isEmpty()) {
                setItemSlot(EquipmentSlot.HEAD, helmet);
                enchantSpawnedArmor(level, random, EquipmentSlot.HEAD, difficulty);
            }
        }
        return data;
    }

    ItemStack spawnHelmet() {
        if (!clay()) {
            // Use MasterForge's station parts in place of the TConstruct armor definitions.
            var plate = sky() ? Material.IRON : Material.KNIGHTSLIME;
            var core = isMetal() ? plate : Material.COPPER;
            var trim = random.nextBoolean() ? Material.WOOD : Material.SLIME;
            return ModularArmor.assembleAtStation(CraftingInput.of(3, 1, List.of(
                ModParts.part(core, Kind.HELMET_CORE), ModParts.part(plate, Kind.ARMOR_PLATING),
                ModParts.part(trim, Kind.ARMOR_TRIM))), 0);
        }
        int quality = random.nextInt(3);
        for (int i = 0; i < 3; i++) {
            if (random.nextFloat() < 0.25F) quality++;
        }
        var helmet = quality == 5 ? Items.TURTLE_HELMET : getEquipmentForSlot(EquipmentSlot.HEAD, quality);
        return helmet == null ? ItemStack.EMPTY : helmet.getDefaultInstance();
    }

    @Override
    public boolean canHoldItem(ItemStack stack) {
        return getEquipmentSlotForItem(stack) == EquipmentSlot.HEAD;
    }

    @Override
    protected void setUpSplitCube(AbstractCubeMob child, int size, float x, float z) {
        super.setUpSplitCube(child, size, x, z);
        if (child instanceof IslandSlime slime) {
            slime.setMetal(isMetal());
            if (getDropChances().byEquipment(EquipmentSlot.HEAD) < 1 && random.nextFloat() < 0.25F) {
                slime.setItemSlot(EquipmentSlot.HEAD, getItemBySlot(EquipmentSlot.HEAD).copy());
            }
        }
    }

    @Override
    public boolean checkSpawnObstruction(net.minecraft.world.level.LevelReader level) {
        if (clay() && level.getFluidState(blockPosition()).is(net.minecraft.tags.FluidTags.WATER)) return level.isUnobstructed(this);
        return super.checkSpawnObstruction(level);
    }

    @Override
    protected ParticleOptions getParticleType() {
        var item = clay() ? Items.CLAY_BALL : sky() ? ModItems.BLUE_SLIMEBALL.get() : ModItems.PURPLE_SLIMEBALL.get();
        return new ItemParticleOption(ParticleTypes.ITEM, item);
    }

    @Override
    protected float getJumpPower() {
        if (sky()) return Mth.sqrt(getSize()) * getBlockJumpFactor() / 2;
        return clay() ? 0.5F * getBlockJumpFactor() : super.getJumpPower();
    }

    @Override
    protected float getAttackDamage() {
        return super.getAttackDamage() + (clay() ? 2 : 0);
    }

    @Override
    public boolean causeFallDamage(double distance, float multiplier, DamageSource source) {
        if (clay()) return false;
        if (!sky()) return super.causeFallDamage(distance, multiplier, source);
        if (isSuppressingBounce()) return super.causeFallDamage(distance, multiplier * 0.2F, source);
        if (distance > 2 && getDeltaMovement().y < 0) {
            rebound = -getDeltaMovement().y * 0.9;
            resetFallDistance();
            playSound(SoundEvents.SLIME_JUMP);
        }
        return false;
    }

    @Override
    public void move(MoverType type, Vec3 movement) {
        super.move(type, movement);
        // Block landing code resets vertical velocity during super.move.
        if (rebound > 0) {
            Vec3 velocity = getDeltaMovement();
            setDeltaMovement(velocity.x / 0.95, rebound, velocity.z / 0.95);
            rebound = 0;
            setOnGround(false);
            needsSync = true;
        }
    }

    @Override
    protected void actuallyHurt(ServerLevel level, DamageSource source, float amount) {
        float before = getHealth();
        super.actuallyHurt(level, source, amount);
        if (getType() == ModEntities.ENDER_SLIME.get() && isAlive() && getHealth() < before) teleportNearby(this);
    }

    @Override
    protected void dealDamage(LivingEntity target) {
        float before = target.getHealth() + target.getAbsorptionAmount();
        super.dealDamage(target);
        if (getType() == ModEntities.ENDER_SLIME.get() && target.isAlive()
                && target.getHealth() + target.getAbsorptionAmount() < before) teleportNearby(target);
    }

    private void teleportNearby(LivingEntity target) {
        if (!(level() instanceof ServerLevel level) || target.isPassenger()) return;
        for (int i = 0; i < 16; i++) {
            double x = target.getX() + random.nextDouble() * 16 - 8;
            double z = target.getZ() + random.nextDouble() * 16 - 8;
            double y = Mth.clamp(target.getY() + random.nextInt(16) - 8, level.getMinY(), level.getMaxY());
            if (level.getWorldBorder().isWithinBounds(net.minecraft.core.BlockPos.containing(x, y, z))
                    && target.randomTeleport(x, y, z, true, state -> false)) {
                target.resetFallDistance();
                target.playSound(SoundEvents.CHORUS_FRUIT_TELEPORT);
                return;
            }
        }
    }
}
