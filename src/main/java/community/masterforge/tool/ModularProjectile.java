package community.masterforge.tool;

import community.masterforge.registry.ModDataComponents;
import community.masterforge.registry.ModEntities;
import community.masterforge.registry.ModItems;
import community.masterforge.MasterForge;
import net.minecraft.world.entity.EntityType;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.arrow.AbstractArrow;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;

public final class ModularProjectile extends AbstractArrow {
    private static final EntityDataAccessor<Byte> FLIGHT =
        SynchedEntityData.defineId(ModularProjectile.class, EntityDataSerializers.BYTE);
    private static final EntityDataAccessor<Boolean> FINS =
        SynchedEntityData.defineId(ModularProjectile.class, EntityDataSerializers.BOOLEAN);
    private static final EntityDataAccessor<ItemStack> THROWN_ITEM =
        SynchedEntityData.defineId(ModularProjectile.class, EntityDataSerializers.ITEM_STACK);
    private double baseDamageForEnderference = 2D;

    public ModularProjectile(EntityType<? extends ModularProjectile> type, Level level) { super(type, level); }

    public ModularProjectile(Level level, LivingEntity shooter, ItemStack ammunition, ItemStack weapon) {
        super(ModEntities.MODULAR_PROJECTILE.get(), shooter, level, ammunition, weapon);
        updateAppearanceAndFlight();
    }

    @Override protected void defineSynchedData(SynchedEntityData.Builder data) {
        super.defineSynchedData(data);
        data.define(THROWN_ITEM, ItemStack.EMPTY);
        data.define(FLIGHT, (byte)0);
        data.define(FINS, false);
    }

    @Override protected void readAdditionalSaveData(ValueInput input) {
        super.readAdditionalSaveData(input);
        baseDamageForEnderference = input.getDoubleOr("damage", 2D);
        updateAppearanceAndFlight();
    }

    private void updateAppearanceAndFlight() {
        ItemStack ammo = getPickupItemStackOrigin();
        entityData.set(FINS, TraitLevels.of(ammo).strength(ToolModifiers.Upgrade.FINS) > 0);
        entityData.set(THROWN_ITEM, ammo.is(ModItems.SHURIKEN.get()) ? ammo.copy() : ItemStack.EMPTY);
        var material = ammo.get(ModDataComponents.COMPOSITION.get());
        byte flight = 0;
        if(material != null && !ammo.is(ModItems.SHURIKEN.get())) {
            if(TraitLevels.of(ammo).rank("hovering") > 0) flight = 1;
            else if(TraitLevels.of(ammo).rank("endspeed") > 0) flight = 2;
        }
        entityData.set(FLIGHT, flight);
    }

    @Override protected float getWaterInertia() {
        return entityData.get(FINS) ? .992F : super.getWaterInertia();
    }

    @Override protected double getDefaultGravity() {
        if(!thrownItem().isEmpty()) return (tickCount / 10) * .04;
        return switch(entityData.get(FLIGHT)) {
            case 1 -> super.getDefaultGravity() * .05;
            case 2 -> super.getDefaultGravity() / 250;
            default -> super.getDefaultGravity();
        };
    }

    @Override public void setBaseDamage(double damage) {
        super.setBaseDamage(damage);
        baseDamageForEnderference = damage;
    }

    @Override protected void onHitEntity(net.minecraft.world.phys.EntityHitResult hit) {
        if(!(hit.getEntity() instanceof net.minecraft.world.entity.monster.Enderman enderman)
            || !(level() instanceof net.minecraft.server.level.ServerLevel server)
            || ammoComposition() == null || TraitLevels.of(ammoStack()).rank("enderference") == 0) {
            super.onHitEntity(hit);
            return;
        }
        var key = net.minecraft.resources.ResourceKey.create(net.minecraft.core.registries.Registries.DAMAGE_TYPE,
            net.minecraft.resources.Identifier.fromNamespaceAndPath(MasterForge.MOD_ID, "enderference_projectile"));
        var damageType = server.registryAccess().lookupOrThrow(net.minecraft.core.registries.Registries.DAMAGE_TYPE).getOrThrow(key);
        var source = new net.minecraft.world.damagesource.DamageSource(damageType, this, getOwner());
        float damage = (float)baseDamageForEnderference;
        if(getWeaponItem() != null) damage = net.minecraft.world.item.enchantment.EnchantmentHelper.modifyDamage(server,
            getWeaponItem(), enderman, source, damage);
        int impact = net.minecraft.util.Mth.ceil(Math.min(1000000D, getDeltaMovement().length() * Math.max(0F, damage)));
        if(isCritArrow()) impact += getRandom().nextInt(impact / 2 + 2);
        if(enderman.hurtServer(server, source, impact)) {
            doKnockback(enderman, source);
            if(getWeaponItem() != null) net.minecraft.world.item.enchantment.EnchantmentHelper.doPostAttackEffectsWithItemSource(server,
                enderman, source, getWeaponItem());
            discard();
        } else {
            super.onHitEntity(hit);
        }
    }

    @Override protected void onHitBlock(net.minecraft.world.phys.BlockHitResult hit) {
        if(!level().isClientSide() && TraitLevels.of(ammoStack()).rank("breakable") > 0
            && getRandom().nextBoolean()) {
            discard();
            return;
        }
        super.onHitBlock(hit);
    }

    ItemStack ammoStack() { return getPickupItemStackOrigin(); }

    ToolComposition ammoComposition() { return getPickupItemStackOrigin().get(ModDataComponents.COMPOSITION.get()); }

    public ItemStack thrownItem() { return entityData.get(THROWN_ITEM); }

    @Override protected ItemStack getPickupItem() {
        ItemStack item = super.getPickupItem();
        item.remove(ModDataComponents.SHOT_WEAR.get());
        return item;
    }

    @Override protected ItemStack getDefaultPickupItem() { return new ItemStack(Items.ARROW); }

    @Override
    protected boolean tryPickup(Player player) {
        if(pickup != Pickup.ALLOWED) return super.tryPickup(player);
        var shot = getPickupItem();
        if(ModularAmmo.recover(shot, player.getOffhandItem())) return true;
        for(var stack : player.getInventory().getNonEquipmentItems()) {
            if(ModularAmmo.recover(shot, stack)) return true;
        }
        return super.tryPickup(player);
    }
}
