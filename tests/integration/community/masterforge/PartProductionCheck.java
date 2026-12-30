package community.masterforge;

import static community.masterforge.tool.ModifierValues.modifierPoints;

import community.masterforge.registry.ModFluids.Metal;
import community.masterforge.parts.PartProduction;
import community.masterforge.parts.PartStorageEntity;
import community.masterforge.parts.PartTableMenu;
import community.masterforge.registry.ModBlocks;
import community.masterforge.registry.ModDataComponents;
import community.masterforge.registry.ModEntities;
import community.masterforge.registry.ModFluids;
import community.masterforge.registry.ModItems;
import community.masterforge.registry.ModMobEffects;
import community.masterforge.registry.ModParts;
import community.masterforge.tool.Material;
import community.masterforge.tool.ModularArmor;
import community.masterforge.tool.ToolDefinition;
import community.masterforge.tool.ModularTool;
import community.masterforge.tool.RepairRecipe;
import community.masterforge.tool.ToolComposition;
import community.masterforge.tool.ToolModifiers;
import community.masterforge.tool.ToolPartItem.Kind;
import community.masterforge.tool.ToolStacks;
import community.masterforge.tool.ToolType;
import community.masterforge.tool.TraitLevels;
import community.masterforge.tool.TraitRegistry;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.ContainerInput;
import net.minecraft.world.inventory.ContainerLevelAccess;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.crafting.CraftingInput;
import net.minecraft.world.item.enchantment.Enchantments;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.common.util.FakePlayerFactory;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

@EventBusSubscriber(modid = MasterForge.MOD_ID)
public final class PartProductionCheck {
    @SubscribeEvent
    public static void onServerTick(ServerTickEvent.Post event) {
        if(net.neoforged.neoforge.server.loading.ServerModLoader.isGameTestServer()) return;
        ServerLevel level = event.getServer().overworld();
        if(event.getServer().getTickCount() == 1) {
            for(int x = -1; x <= 1; x++) for(int z = -1; z <= 1; z++) level.setChunkForced(x, z, true);
        }
        if(event.getServer().getTickCount() != 60) return;
        if(Boolean.getBoolean("masterforge.beta.check")) {
            community.masterforge.station.CraftingStationCheck.run(level);
            community.masterforge.smeltery.PublicBetaCheck.run(level);
            event.getServer().halt(false);
            return;
        }
        run(level);
        if(!community.masterforge.smeltery.FoundrySoakCheck.enabled()) event.getServer().halt(false);
    }

    private static CraftingInput armorInput(int slot) {
        return CraftingInput.of(3, 1, List.of(ModParts.part(Material.IRON, ModularArmor.CORES.get(slot)),
            ModParts.part(Material.IRON, Kind.ARMOR_PLATING), ModParts.part(Material.WOOD, Kind.ARMOR_TRIM)));
    }

    private static void checkToolDefinitionsAndArmor(ServerLevel level) {
        var items = net.minecraft.core.registries.BuiltInRegistries.ITEM;
        for (String obsolete : List.of("iron_armor_core", "armor_core_pattern", "armor_core_cast", "armor_core_clay_cast")) {
            check(!items.containsKey(Identifier.parse("masterforge:" + obsolete)), "unexpected core alias " + obsolete);
        }
        check(items.getValue(Identifier.parse("masterforge:armor_plate_cast")) == ModParts.cast(Kind.ARMOR_PLATING).getItem()
            && items.getValue(Identifier.parse("masterforge:armor_lining_pattern")) == ModParts.pattern(Kind.ARMOR_TRIM).getItem(),
            "old armor IDs not remapped");
        var registry = level.registryAccess().lookupOrThrow(ToolDefinition.KEY);
        for (var type : ToolType.values()) {
            check(type.definition() == registry.getValue(Identifier.parse("masterforge:" + type.id)), "registry " + type);
        }
        check(ToolType.FRY_PAN.attackSpeed() == 1.41F && ToolType.FRY_PAN.definition().modifierSlots().upgrades() == 4,
            "tool datapack override ignored");
        var cleaver = ToolStacks.createTool(ToolType.CLEAVER.composition(Material.IRON, Material.WOOD, Material.WOOD), ToolType.CLEAVER);
        check(TraitLevels.of(cleaver).rank("beheading") == 2 && ToolModifiers.of(cleaver).used() == 0,
            "cleaver lost its intrinsic trait");
        var kinds = List.of(Kind.HELMET_CORE, Kind.CHESTPLATE_CORE, Kind.LEGGINGS_CORE, Kind.BOOTS_CORE,
            Kind.ARMOR_PLATING, Kind.ARMOR_TRIM);
        int[] costs = {4, 6, 5, 4, 3, 1};
        for (int i = 0; i < kinds.size(); i++) {
            var kind = kinds.get(i);
            check(PartProduction.cut(kind, new ItemStack(Items.OAK_PLANKS, costs[i])).consumed() == costs[i]
                && Metal.IRON.partVolume(kind) == costs[i] * ModFluids.INGOT, "armor part cost " + kind);
        }
        int[] durability = {155, 230, 500, 185}; // Leggings fixture doubles plating, adds 5 and doubles the total.
        var leggings = ModularArmor.assembleAtStation(armorInput(2), 2);
        var def = ModularArmor.item(2).definition();
        check(def == registry.getValue(Identifier.parse("masterforge:forged_leggings"))
            && def.modifierSlots().upgrades() == 4 && def.requiresForge() && def.parts().getFirst().x() == 32
            && community.masterforge.power.PowerCell.capacitorCapacity(leggings) == 10000,
            "armor datapack override ignored");
        leggings.setDamageValue(10);
        check(!ModularArmor.repair(CraftingInput.of(2, 1, List.of(leggings, new ItemStack(Items.OAK_PLANKS)))).isEmpty()
            && ModularArmor.repair(CraftingInput.of(2, 1, List.of(leggings, new ItemStack(Items.IRON_INGOT)))).isEmpty(),
            "armor repair did not use configured trim");
        for (int i = 0; i < 4; i++) {
            var input = armorInput(i);
            var result = ModularArmor.assembleAtStation(input, i);
            check(result.getItem() instanceof ModularArmor armor && armor.coreKind() == kinds.get(i)
                && result.getMaxDamage() == durability[i] && ModularArmor.assemble(input).is(result.getItem()),
                "wrong mixed armor " + i);
            check(ModularArmor.assembleAtStation(input, (i + 1) % 4).isEmpty(), "wrong core accepted");
            check(ModularArmor.assemble(CraftingInput.of(4, 1, List.of(result, armorInput((i + 1) % 4).getItem(0),
                input.getItem(1), input.getItem(2)))).isEmpty(), "reforge changed slot");
        }
        var mixed = ModularArmor.assemble(CraftingInput.of(3, 1, List.of(
            ModParts.part(Material.PIGIRON, Kind.ARMOR_TRIM), ModParts.part(Material.MANYULLYN, Kind.ARMOR_PLATING),
            ModParts.part(Material.IRON, Kind.CHESTPLATE_CORE))));
        var attributes = mixed.get(DataComponents.ATTRIBUTE_MODIFIERS).modifiers();
        check(attributes.stream().anyMatch(e -> e.attribute().equals(Attributes.ARMOR) && e.modifier().amount() == 5)
            && attributes.stream().anyMatch(e -> e.attribute().equals(Attributes.ARMOR_TOUGHNESS) && e.modifier().amount() == 1.5)
            && attributes.stream().anyMatch(e -> e.attribute().equals(Attributes.KNOCKBACK_RESISTANCE)
                && Math.abs(e.modifier().amount() - 0.1) < 0.0001), "mixed armor lost part attributes");
        for (var invalid : List.of(Kind.HEAD, Kind.ARMOR_PLATING, Kind.ARMOR_TRIM)) {
            check(ModularArmor.assembleAtStation(CraftingInput.of(3, 1, List.of(ModParts.part(Material.IRON, invalid),
                armorInput(0).getItem(1), armorInput(0).getItem(2))), 0).isEmpty(), "invalid armor part " + invalid);
        }
        System.out.println("TOOL_DEFINITION_ARMOR_CHECK_PASSED");
    }

    static void run(ServerLevel level) {
        Player player = FakePlayerFactory.getMinecraft(level);
        checkToolDefinitionsAndArmor(level);
        checkMaterialBalance(level, player);
        BlockPos builderPos = new BlockPos(0, 100, 0);
        BlockPos chestPos = builderPos.east();
        level.setBlockAndUpdate(builderPos, ModBlocks.PART_BUILDER.get().defaultBlockState());
        level.setBlockAndUpdate(chestPos, ModBlocks.PATTERN_CHEST.get().defaultBlockState());
        player.setPos(0.5, 100, 0.5);

        ItemStack[] materials = {
            new ItemStack(Items.OAK_PLANKS, 2), new ItemStack(Items.COBBLESTONE, 2),
            new ItemStack(Items.FLINT, 2), new ItemStack(Items.BONE, 2),
            new ItemStack(Items.CACTUS, 2), new ItemStack(Items.PAPER, 8), new ItemStack(Items.SPONGE, 2),
            new ItemStack(Items.END_STONE), ModItems.GREEN_SLIME_CRYSTAL.get().getDefaultInstance(),
            ModItems.BLUE_SLIME_CRYSTAL.get().getDefaultInstance(), ModItems.MAGMA_SLIME_CRYSTAL.get().getDefaultInstance()
        };
        Material[] ids = {Material.WOOD, Material.STONE, Material.FLINT, Material.BONE, Material.CACTUS, Material.PAPER, Material.SPONGE, Material.ENDSTONE, Material.SLIME, Material.BLUESLIME, Material.MAGMASLIME};
        for(int i = 0; i < materials.length; i++) {
            for(Kind kind : Kind.values()) {
                if(!kind.supports(ids[i])) continue;
                PartProduction.Cut cut = PartProduction.cut(kind, materials[i].copyWithCount(64));
                check(cut != null && ItemStack.isSameItemSameComponents(cut.part(), ModParts.part(ids[i], kind)), "wrong part output");
                check(PartProduction.cut(kind, materials[i].copyWithCount(cut.consumed() - 1)) == null,
                    "accepted less than part cost");
            }
        }
        check(PartProduction.cut(Kind.HEAD, new ItemStack(Items.IRON_INGOT, 2)) == null, "builder accepted iron");
        var recipeManager = level.getServer().getRecipeManager();
        for(String name : List.of("green_slimy_mud", "blue_slimy_mud", "magma_slimy_mud", "expander_width", "expander_height")) {
            check(recipeManager.byKey(ResourceKey.create(Registries.RECIPE, Identifier.fromNamespaceAndPath(MasterForge.MOD_ID, name)))
                .isPresent(), "missing material recipe " + name);
        }
        checkMaterialUpgrades(level, (net.minecraft.server.level.ServerPlayer)player);
        checkEmbossment(level, player);
        checkSlimeIsland(level, player);
        community.masterforge.gadget.GadgetCheck.run(level, player);
        community.masterforge.gadget.RackCheck.run(level);
        community.masterforge.gadget.TransportCheck.run(level);
        community.masterforge.gadget.FancyFrameCheck.run(level, player);
        community.masterforge.smeltery.SpaghettiCheck.run(level, player);
        community.masterforge.gadget.SlimeChannelCheck.run(level);
        community.masterforge.smeltery.MetalFormCheck.run(level);
        player.setPos(0.5, 100, 0.5);
        for(String name : List.of("blank_pattern", "stencil_table", "part_builder", "pattern_chest", "part_chest", "smeltery_controller", "casting_table")) {
            var key = ResourceKey.create(Registries.RECIPE, Identifier.fromNamespaceAndPath(MasterForge.MOD_ID, name));
            check(recipeManager.byKey(key).isPresent(), "missing registered recipe: " + name);
        }
        check(recipeManager.byKey(ResourceKey.create(Registries.RECIPE,
            Identifier.fromNamespaceAndPath(MasterForge.MOD_ID, "wood_head"))).isEmpty(), "legacy recipe bypassed builder");
        ItemStack damagedPaper = ToolStacks.createTool(new ToolComposition(Material.PAPER, Material.WOOD, Material.PAPER), ToolType.PICKAXE);
        damagedPaper.setDamageValue(8);
        ItemStack repaired = new RepairRecipe().assemble(CraftingInput.of(2, 1, List.of(damagedPaper, new ItemStack(Items.PAPER, 64))));
        check(repaired.getDamageValue() == 7, "single repair slot overcounted paper");
        check(!PartStorageEntity.accepts(true, ModParts.part(Material.BONE, Kind.HEAD)), "pattern chest accepted part");
        check(!PartStorageEntity.accepts(false, ModParts.pattern(Kind.HEAD)), "part chest accepted pattern");

        ItemStack damagedIron = ToolStacks.createTool(new ToolComposition(Material.IRON, Material.IRON, Material.IRON), ToolType.PICKAXE);
        damagedIron.setDamageValue(150);
        var ironKit = ModParts.part(Material.IRON, Kind.REPAIR_KIT);
        var wrongKit = ModParts.part(Material.CACTUS, Kind.REPAIR_KIT);
        check(new RepairRecipe().assemble(CraftingInput.of(2, 1, List.of(damagedIron, wrongKit))).isEmpty(),
            "wrong kit material was accepted");
        check(new RepairRecipe().assemble(CraftingInput.of(2, 1, List.of(damagedIron, ironKit))).getDamageValue() == 0,
            "matching kit did not repair");
        check(damagedIron.getDamageValue() == 150 && ironKit.getCount() == 1, "repair preview mutated its inputs");
        damagedIron.set(ModDataComponents.BROKEN.get(), true);
        ItemStack restoredTool = new RepairRecipe().assemble(CraftingInput.of(2, 1, List.of(damagedIron, ironKit)));
        check(!restoredTool.getOrDefault(ModDataComponents.BROKEN.get(), false), "matching kit did not restore broken tool");

        check(ToolStacks.createTool(new ToolComposition(Material.STONE, Material.STONE, Material.STONE), ToolType.PICKAXE)
            .getMaxDamage() == 465, "stone head durability penalty missing");
        ToolComposition oldStoneParts = new ToolComposition(Material.STONE, Material.STONE, Material.STONE);
        ItemStack legacyStone = ToolStacks.createTool(oldStoneParts, ToolType.PICKAXE);
        legacyStone.remove(ModDataComponents.MATERIAL_STATS_VERSION.get());
        legacyStone.set(DataComponents.MAX_DAMAGE, 80);
        legacyStone.set(DataComponents.CUSTOM_NAME, net.minecraft.network.chat.Component.literal("Old stone pick"));
        legacyStone.setDamageValue(40);
        ((ModularTool) legacyStone.getItem()).inventoryTick(legacyStone, level, player, EquipmentSlot.MAINHAND);
        check(legacyStone.getMaxDamage() == 465 && legacyStone.getDamageValue() == 233
            && !legacyStone.getOrDefault(ModDataComponents.BROKEN.get(), false)
            && legacyStone.getCustomName().getString().equals("Old stone pick"), "legacy stone tool migration lost data");
        ItemStack fractured = ToolStacks.createTool(new ToolComposition(Material.IRON, Material.BONE, Material.BONE), ToolType.PICKAXE);
        double extraAttack = fractured.get(DataComponents.ATTRIBUTE_MODIFIERS).compute(Attributes.ATTACK_DAMAGE, 0, EquipmentSlot.MAINHAND);
        check(extraAttack == Material.IRON.attack() + 3.0, "two bone parts should add 3 damage");
        ItemStack flint = ToolStacks.createTool(new ToolComposition(Material.FLINT, Material.FLINT, Material.FLINT), ToolType.SWORD);
        player.setItemSlot(EquipmentSlot.MAINHAND, flint);
        var naked = EntityTypes.PIG.create(level, EntitySpawnReason.COMMAND);
        var armored = EntityTypes.PIG.create(level, EntitySpawnReason.COMMAND);
        armored.getAttribute(Attributes.ARMOR).setBaseValue(10);
        float before = naked.getHealth();
        naked.hurtServer(level, level.damageSources().playerAttack(player), 4F);
        check(Math.abs(before - naked.getHealth() - 4.8F) < .01F, "flint head bonus missing on actual unarmored damage");
        var armoredControl = EntityTypes.PIG.create(level, EntitySpawnReason.COMMAND);
        armoredControl.getAttribute(Attributes.ARMOR).setBaseValue(10);
        armored.hurtServer(level, level.damageSources().playerAttack(player), 4F);
        player.setItemSlot(EquipmentSlot.MAINHAND, ItemStack.EMPTY);
        armoredControl.hurtServer(level, level.damageSources().playerAttack(player), 4F);
        check(armored.getArmorValue() > 0 && Math.abs(armored.getHealth() - armoredControl.getHealth()) < .01F,
            "flint bonus bypassed armor condition");
        player.setItemSlot(EquipmentSlot.MAINHAND, ItemStack.EMPTY);

        ItemStack bone = ToolStacks.createTool(new ToolComposition(Material.BONE, Material.WOOD, Material.FLINT), ToolType.SWORD);
        player.setItemSlot(EquipmentSlot.MAINHAND, bone);
        var splinterTarget = EntityTypes.PIG.create(level, EntitySpawnReason.COMMAND);
        splinterTarget.hurtServer(level, level.damageSources().playerAttack(player), 2F);
        check(splinterTarget.getEffect(ModMobEffects.SPLINTERED).getAmplifier() == 0, "first bone hit did not apply splinters");
        splinterTarget.damageCooldownTime = 0;
        float health = splinterTarget.getHealth();
        splinterTarget.hurtServer(level, level.damageSources().playerAttack(player), 2F);
        check(Math.abs(health - splinterTarget.getHealth() - 2.4F) < .01F, "repeat bone hit did not gain splinter damage");
        check(splinterTarget.getEffect(ModMobEffects.SPLINTERED).getAmplifier() == 1, "second bone hit did not stack");
        player.setItemSlot(EquipmentSlot.MAINHAND, ItemStack.EMPTY);

        ItemStack magnet = ToolStacks.createTool(new ToolComposition(Material.IRON, Material.WOOD, Material.WOOD), ToolType.PICKAXE);
        player.setItemSlot(EquipmentSlot.MAINHAND, magnet);
        var magnetTarget = EntityTypes.PIG.create(level, EntitySpawnReason.COMMAND);
        magnetTarget.hurtServer(level, level.damageSources().playerAttack(player), 2F);
        var magnetic = player.getEffect(ModMobEffects.MAGNETIC);
        check(magnetic != null && magnetic.getAmplifier() == 1, "iron head did not grant magnetism");
        ItemEntity drop = new ItemEntity(level, player.getX() + 1.5, player.getY(), player.getZ(), new ItemStack(Items.STICK));
        drop.setDeltaMovement(Vec3.ZERO);
        check(level.addFreshEntity(drop), "magnetic drop fixture could not spawn");
        ModMobEffects.MAGNETIC.value().applyEffectTick(level, player, 1);
        check(drop.getDeltaMovement().x < -0.06, "magnetism did not accelerate drop toward the player");
        drop.discard();

        ToolComposition spongeParts = new ToolComposition(Material.IRON, Material.WOOD, Material.SPONGE);
        ItemStack sponge = ToolStacks.createTool(spongeParts, ToolType.PICKAXE);
        ModularTool spongeTool = (ModularTool) sponge.getItem();
        spongeTool.inventoryTick(sponge, level, player, EquipmentSlot.MAINHAND);
        var silk = level.registryAccess().lookupOrThrow(Registries.ENCHANTMENT).getOrThrow(Enchantments.SILK_TOUCH);
        check(sponge.getEnchantments().getLevel(silk) == 1, "sponge did not grant silk touch");
        var stoneDrops = Block.getDrops(Blocks.STONE.defaultBlockState(), level, builderPos, null, player, sponge);
        check(stoneDrops.stream().anyMatch(stack -> stack.is(Items.STONE)), "sponge tool did not collect intact stone");
        player.setItemSlot(EquipmentSlot.MAINHAND, sponge);
        var unharmed = EntityTypes.PIG.create(level, EntitySpawnReason.COMMAND);
        float fullHealth = unharmed.getHealth();
        unharmed.hurtServer(level, level.damageSources().playerAttack(player), 2F);
        check(unharmed.getHealth() == fullHealth, "sponge tool damaged its target");
        var noSponge = new ToolComposition(Material.IRON, Material.WOOD, Material.WOOD);
        ToolStacks.applyComposition(sponge, noSponge);
        spongeTool.inventoryTick(sponge, level, player, EquipmentSlot.MAINHAND);
        check(sponge.getEnchantments().getLevel(silk) == 0, "sponge-granted enchantment outlived the sponge part");
        ItemStack enchanted = ToolStacks.createTool(spongeParts, ToolType.PICKAXE);
        enchanted.enchant(silk, 1);
        spongeTool.inventoryTick(enchanted, level, player, EquipmentSlot.MAINHAND);
        ToolStacks.applyComposition(enchanted, noSponge);
        spongeTool.inventoryTick(enchanted, level, player, EquipmentSlot.MAINHAND);
        check(enchanted.getEnchantments().getLevel(silk) == 1, "player's existing enchantment was discarded");
        player.setItemSlot(EquipmentSlot.MAINHAND, ItemStack.EMPTY);

        ItemStack cactus = ToolStacks.createTool(new ToolComposition(Material.CACTUS, Material.CACTUS, Material.WOOD), ToolType.SWORD);
        player.setItemSlot(EquipmentSlot.MAINHAND, cactus);
        var attacker = EntityTypes.PIG.create(level, EntitySpawnReason.COMMAND);
        attacker.getAttribute(Attributes.ARMOR).setBaseValue(20);
        float attackerHealth = attacker.getHealth();
        ((net.minecraft.server.level.ServerPlayer) player).connection.markClientLoaded();
        player.setPermanentlyInvulnerable(false);
        player.getAbilities().invulnerable = false;
        check(player.hurtServer(level, level.damageSources().mobAttack(attacker), 2F), "defender did not accept attack");
        player.setPermanentlyInvulnerable(true);
        // Only the cactus handle supplies retaliation. The blade supplies the head trait.
        float retaliation = (1F + Material.CACTUS.attack() + ToolType.SWORD.attackBonus()) * .5F;
        check(Math.abs(attackerHealth - attacker.getHealth() - retaliation) < .001F, "cactus retaliation did not bypass armor");
        player.setItemSlot(EquipmentSlot.MAINHAND, ItemStack.EMPTY);

        PartTableMenu stencil = new PartTableMenu(1, player.getInventory(), ContainerLevelAccess.NULL, true);
        stencil.getSlot(0).set(new ItemStack(ModItems.BLANK_PATTERN.get(), 2));
        check(!stencil.clickMenuButton(player, -1) && !stencil.clickMenuButton(player, Kind.values().length), "accepted invalid button");
        check(stencil.clickMenuButton(player, Kind.AXE_HEAD.ordinal()), "valid stencil rejected");
        stencil.clicked(1, 0, ContainerInput.PICKUP, player);
        check(ItemStack.isSameItemSameComponents(stencil.getCarried(), ModParts.pattern(Kind.AXE_HEAD)), "stencil pickup failed");
        check(stencil.getSlot(0).getItem().getCount() == 1, "blank pattern consumption wrong");
        stencil.setCarried(ItemStack.EMPTY);
        stencil.getSlot(0).set(ModParts.pattern(Kind.AXE_HEAD));
        check(stencil.getSlot(0).mayPlace(ModParts.pattern(Kind.AXE_HEAD))
            && stencil.clickMenuButton(player, Kind.SHARD.ordinal()), "reusable stencil could not be reshaped");
        stencil.clicked(1, 0, ContainerInput.PICKUP, player);
        check(stencil.getCarried().is(ModParts.pattern(Kind.SHARD).getItem()) && stencil.getSlot(0).getItem().isEmpty(),
            "reshaping did not consume exactly one pattern");
        var halfStone = PartProduction.cut(Kind.SHARD, Items.COBBLESTONE.getDefaultInstance());
        check(halfStone != null && halfStone.consumed() == 1
            && ItemStack.isSameItemSameComponents(halfStone.part(), halfStone.offcutStack())
            && PartProduction.stock(halfStone.part()).units() == PartProduction.UNITS_PER_SHARD,
            "one cobblestone must yield two half-unit stone shards");
        check(PartProduction.cut(Kind.BINDING, halfStone.part().copyWithCount(2)).consumed() == 2,
            "two stone shards did not provide one full material");

        var access = ContainerLevelAccess.create(level, builderPos);
        PartTableMenu builder = new PartTableMenu(2, player.getInventory(), access, false);
        builder.getSlot(0).set(ModParts.pattern(Kind.HEAD));
        builder.getSlot(1).set(new ItemStack(Items.COBBLESTONE, 5));
        builder.clicked(2, 0, ContainerInput.PICKUP, player);
        check(ItemStack.isSameItemSameComponents(builder.getCarried(), ModParts.part(Material.STONE, Kind.HEAD)), "builder pickup failed");
        check(builder.getSlot(0).hasItem() && builder.getSlot(1).getItem().getCount() == 3, "builder consumed wrong input");
        check(!builder.quickMoveStack(player, 2).isEmpty() && builder.getSlot(1).getItem().getCount() == 1,
            "shift-click did not consume exactly one recipe");
        check(!builder.getSlot(2).hasItem() && builder.quickMoveStack(player, 2).isEmpty(), "craft below cost");

        var chest = (PartStorageEntity) level.getBlockEntity(chestPos);
        chest.setItem(4, ModParts.pattern(Kind.HANDLE));
        var restored = (PartStorageEntity) BlockEntity.loadStatic(chestPos, chest.getBlockState(),
            chest.saveWithFullMetadata(level.registryAccess()), level.registryAccess());
        check(restored != null && ItemStack.isSameItemSameComponents(restored.getItem(4), chest.getItem(4)),
            "pattern not retained in block entity save");
        builder.getSlot(0).set(ItemStack.EMPTY);
        builder.getSlot(1).set(new ItemStack(Items.BONE, 2));
        check(builder.clickMenuButton(player, Kind.HANDLE.ordinal()), "stored pattern not recognized");
        check(builder.getSlot(2).hasItem(), "stored pattern did not produce output");
        check(!builder.quickMoveStack(player, 2).isEmpty() && chest.getItem(4).getCount() == 1
            && builder.getSlot(1).getItem().getCount() == 1, "borrowed pattern was consumed or material cost wrong");

        var chestDrops = Block.getDrops(chest.getBlockState(), level, chestPos, chest, player,
            Items.IRON_AXE.getDefaultInstance());
        check(chestDrops.size() == 1 && chestDrops.getFirst().getMaxStackSize() == 1,
            "a packed chest must drop exactly one unstackable item");
        var movedChest = new PartStorageEntity(chestPos.above(), chest.getBlockState());
        movedChest.applyComponentsFromItemStack(chestDrops.getFirst());
        check(ItemStack.isSameItemSameComponents(movedChest.getItem(4), chest.getItem(4)),
            "replacing a packed chest did not restore the original item and slot");
        var nearbyDrops = new net.minecraft.world.phys.AABB(chestPos).inflate(1);
        int countBeforeRemoving = level.getEntitiesOfClass(ItemEntity.class, nearbyDrops).size();
        level.setBlockAndUpdate(chestPos, Blocks.AIR.defaultBlockState());
        check(level.getEntitiesOfClass(ItemEntity.class, nearbyDrops).size() == countBeforeRemoving,
            "chest dropped a second copy of its stored pattern");
        level.setBlockAndUpdate(chestPos, chest.getBlockState());
        chest = (PartStorageEntity) level.getBlockEntity(chestPos);
        chest.applyComponentsFromItemStack(chestDrops.getFirst());

        builder.getSlot(0).set(ModParts.pattern(Kind.HEAD));
        builder.getSlot(1).set(new ItemStack(Items.PAPER, 9));
        check(!builder.quickMoveStack(player, 2).isEmpty() && builder.getSlot(1).getItem().getCount() == 1,
            "paper recipe did not consume eight sheets");
        builder.getSlot(0).set(ItemStack.EMPTY);
        builder.getSlot(1).set(new ItemStack(Items.BONE, 1));
        check(builder.getSlot(2).hasItem(), "stored pattern did not resume after direct pattern removed");
        var otherBuilder = new PartTableMenu(3, player.getInventory(), access, false);
        otherBuilder.getSlot(1).set(new ItemStack(Items.BONE, 1));
        check(otherBuilder.clickMenuButton(player, Kind.HANDLE.ordinal()) && otherBuilder.getSlot(2).hasItem(),
            "second menu cannot use stored pattern");
        chest.setItem(4, ItemStack.EMPTY);
        check(!otherBuilder.getSlot(2).mayPickup(player), "second menu accepted stale output");
        check(!builder.getSlot(2).mayPickup(player) && builder.quickMoveStack(player, 2).isEmpty(), "stale output could be taken");
        builder.broadcastChanges();
        check(!builder.getSlot(2).hasItem(), "stale output not cleared");

        builder.getSlot(0).set(ModParts.pattern(Kind.HANDLE));
        builder.getSlot(1).set(new ItemStack(Items.OAK_LOG));
        check(!builder.quickMoveStack(player, 2).isEmpty() && builder.getSlot(1).getItem().isEmpty(), "log did not consume one item");
        int offcuts = player.getInventory().getNonEquipmentItems().stream()
            .filter(stack -> stack.is(ModItems.WOOD_SHARD.get())).mapToInt(ItemStack::getCount).sum();
        check(offcuts == 6, "one log should return six half-unit offcuts after cutting a handle");
        var recycled = PartProduction.cut(Kind.HEAD, new ItemStack(ModItems.WOOD_SHARD.get(), 4));
        check(recycled != null && recycled.consumed() == 4 && recycled.offcuts() == 0, "offcut conversion is incorrect");
        check(PartProduction.cut(Kind.BINDING, new ItemStack(Items.STICK, 2)).consumed() == 2, "stick cost incorrect");

        for(int slot = 0; slot < player.getInventory().getContainerSize(); slot++) {
            player.getInventory().setItem(slot, new ItemStack(Items.DIRT, 64));
        }
        builder.getSlot(0).set(ModParts.pattern(Kind.HANDLE));
        builder.getSlot(1).set(new ItemStack(Items.BONE));
        check(builder.getSlot(2).hasItem(), "fixture lacks output");
        check(builder.quickMoveStack(player, 2).isEmpty() && builder.getSlot(1).getItem().getCount() == 1,
            "full inventory consumed material");
        level.setBlock(builderPos, Blocks.AIR.defaultBlockState(), Block.UPDATE_ALL);
        check(!builder.stillValid(player), "removed table left menu valid");
        var direct = new PartTableMenu(4, player.getInventory(), ContainerLevelAccess.NULL, false);
        direct.getSlot(0).set(new ItemStack(ModItems.BLANK_PATTERN.get(), 2));
        direct.getSlot(1).set(new ItemStack(Items.COBBLESTONE, 2));
        check(direct.clickMenuButton(player, Kind.BINDING.ordinal()), "blank template cannot select binding");
        direct.clicked(2, 0, ContainerInput.PICKUP, player);
        check(direct.getCarried().is(ModParts.part(Material.STONE, Kind.BINDING).getItem())
            && direct.getSlot(0).getItem().getCount() == 1 && direct.getSlot(1).getItem().getCount() == 1,
            "direct builder material and template costs");
        var station = new community.masterforge.station.ToolStationMenu(6, player.getInventory());
        station.getSlot(0).set(ModParts.part(Material.WOOD, Kind.HEAD));
        station.getSlot(1).set(ModParts.part(Material.WOOD, Kind.HANDLE));
        station.getSlot(2).set(ModParts.part(Material.WOOD, Kind.BINDING));
        check(station.clickMenuButton(player, ToolType.AXE.ordinal() + 1) && !station.getSlot(station.inputCount()).hasItem(), "axe mode accepted pickaxe parts");
        check(station.clickMenuButton(player, ToolType.PICKAXE.ordinal() + 1) && station.getSlot(station.inputCount()).getItem().is(ModItems.PICKAXE.get()),
            "pickaxe mode did not produce the selected tool");
        station.setToolName("Test pickaxe");
        check(station.getSlot(station.inputCount()).getItem().getHoverName().getString().equals("Test pickaxe"), "station name not reflected");
        check(station.getSlot(0).x == 15 && station.getSlot(1).y == 22, "source slot coordinates not applied");
        level.setBlockAndUpdate(builderPos, ModBlocks.PART_BUILDER.get().defaultBlockState());
        level.setBlockAndUpdate(builderPos.west(), ModBlocks.TOOL_STATION.get().defaultBlockState());
        var tabs = community.masterforge.station.StationTabs.mask(access);
        check((tabs & 14) == 14, "adjacent builder, tool station and template chest were not linked");
        checkForge(level, (net.minecraft.server.level.ServerPlayer) player);
        community.masterforge.station.CraftingStationCheck.run(level);
        community.masterforge.tool.RangedCheck.run(level, (net.minecraft.server.level.ServerPlayer) player);
        checkModifiers(level, player);
        var damagedWood = ToolStacks.createTool(ToolType.PICKAXE.composition(Material.WOOD, Material.WOOD, Material.WOOD), ToolType.PICKAXE);
        damagedWood.setDamageValue(30);
        var offcut = ModItems.WOOD_SHARD.get().getDefaultInstance();
        var repairShards = new community.masterforge.tool.RepairRecipe().assemble(
            net.minecraft.world.item.crafting.CraftingInput.of(3, 1, java.util.List.of(damagedWood, offcut, offcut)));
        var repairPlank = new community.masterforge.tool.RepairRecipe().assemble(
            net.minecraft.world.item.crafting.CraftingInput.of(2, 1, java.util.List.of(damagedWood, Items.OAK_PLANKS.getDefaultInstance())));
        check(!repairShards.isEmpty() && repairShards.getDamageValue() == repairPlank.getDamageValue(),
            "wooden offcut repair did not preserve the shared part stock units");

        var unmodified = ToolStacks.createTool(ToolType.PICKAXE.composition(Material.IRON, Material.WOOD, Material.WOOD), ToolType.PICKAXE);
        var rawGlow = net.minecraft.world.item.crafting.CraftingInput.of(4, 1, java.util.List.of(unmodified,
            Items.GLOWSTONE_DUST.getDefaultInstance(), Items.ENDER_EYE.getDefaultInstance(), Items.GLOWSTONE_DUST.getDefaultInstance()));
        var rawBlast = net.minecraft.world.item.crafting.CraftingInput.of(4, 1, java.util.List.of(unmodified,
            Items.TNT.getDefaultInstance(), Items.TNT.getDefaultInstance(), Items.TNT.getDefaultInstance()));
        check(ToolModifiers.of(ToolModifiers.assemble(rawGlow)).points(ToolModifiers.Upgrade.GLOWING)
                == modifierPoints(ToolModifiers.Upgrade.GLOWING, Items.GLOWSTONE_DUST, Items.ENDER_EYE, Items.GLOWSTONE_DUST)
            && ToolModifiers.of(ToolModifiers.assemble(rawBlast)).points(ToolModifiers.Upgrade.BLASTING)
                == modifierPoints(ToolModifiers.Upgrade.BLASTING, Items.TNT, Items.TNT, Items.TNT),
            "original raw ingredients did not apply Glowing or Blasting");
        community.masterforge.smeltery.CastingCheck.run(level);
        community.masterforge.smeltery.NonmetalCastingCheck.run(level);
        community.masterforge.smeltery.SearedFurnaceCheck.run(level);
        community.masterforge.smeltery.TinkerTankCheck.run(level);
        community.masterforge.smeltery.MaximumSmelteryCheck.run(level, player);
        System.out.println("PART_PRODUCTION_CHECK_PASSED: part outputs, costs, crafting clicks, save/load, invalidation");
    }

    private static void checkMaterialBalance(ServerLevel level, Player player) {
        for(var metal : List.of(Material.COBALT, Material.MANYULLYN)) {
            boolean cobalt = metal == Material.COBALT;
            var parts = new ToolComposition(metal, metal, metal);
            var pick = ToolStacks.createTool(parts, ToolType.PICKAXE);
            check(pick.getMaxDamage() == (cobalt ? 4200 : 6875), "unexpected pick durability " + metal.id);
            check(Math.abs(pick.getDestroySpeed(Blocks.STONE.defaultBlockState()) - (cobalt ? 6.825F : 5.85F)) < .001F,
                "unexpected pick speed " + metal.id);
            var armorParts = List.of(ModParts.part(metal, Kind.CHESTPLATE_CORE), ModParts.part(metal, Kind.ARMOR_PLATING),
                ModParts.part(metal, Kind.ARMOR_TRIM));
            var chest = community.masterforge.tool.ModularArmor.assembleAtStation(CraftingInput.of(3, 1, armorParts), 1);
            int expected = cobalt ? 480 : 560;
            check(chest.getMaxDamage() == expected, "unexpected chestplate durability " + metal.id);
            chest.remove(ModDataComponents.MATERIAL_STATS_VERSION.get());
            chest.set(DataComponents.MAX_DAMAGE, 4000);
            chest.setDamageValue(2000);
            chest.getItem().inventoryTick(chest, level, player, EquipmentSlot.CHEST);
            check(chest.getMaxDamage() == expected && chest.getDamageValue() == expected / 2, "armor wear migration");
        }
        System.out.println("MATERIAL_BALANCE_CHECK_PASSED");
    }

    private static void checkForge(ServerLevel level, net.minecraft.server.level.ServerPlayer player) {
        var forge = new community.masterforge.station.ToolStationMenu(20, player.getInventory(), ContainerLevelAccess.NULL, true);
        var station = new community.masterforge.station.ToolStationMenu(21, player.getInventory());
        int leggingsMode = community.masterforge.station.ToolStationMenu.FIRST_ARMOR_MODE + 2;
        check(!station.clickMenuButton(player, leggingsMode) && forge.clickMenuButton(player, leggingsMode)
                && forge.getSlot(0).x == 32 && forge.visibleInputCount() == 3,
            "armor definition did not control station access and layout");
        int hammerMode = ToolType.HAMMER.ordinal() + 1;
        check(!station.clickMenuButton(player, hammerMode), "ordinary station allowed hammer mode");
        check(forge.clickMenuButton(player, hammerMode) && forge.visibleInputCount() == 4, "forge did not expose four slots");
        forge.getSlot(0).set(ModParts.part(Material.WOOD, Kind.TOUGH_HANDLE).copyWithCount(2));
        forge.getSlot(1).set(ModParts.part(Material.IRON, Kind.HAMMER_HEAD));
        forge.getSlot(2).set(ModParts.part(Material.COPPER, Kind.LARGE_PLATE));
        check(!forge.getSlot(forge.inputCount()).hasItem(), "hammer crafted with three parts");
        forge.getSlot(3).set(ModParts.part(Material.STONE, Kind.LARGE_PLATE));
        forge.setToolName("Forge fixture");
        check(forge.clickMenuButton(player, ToolType.PICKAXE.ordinal() + 1) && !forge.getSlot(3).isActive(), "fourth slot did not hide");
        forge.clicked(3, 0, ContainerInput.PICKUP, player);
        check(forge.getCarried().isEmpty(), "hidden slot accepted direct click");
        check(forge.clickMenuButton(player, hammerMode), "could not return to hammer");
        check(forge.quickMoveStack(player, forge.inputCount()).isEmpty() && forge.getSlot(1).hasItem() && forge.getSlot(3).hasItem(),
            "failed shift-click with a full inventory consumed forge parts");
        forge.clicked(forge.inputCount(), 0, ContainerInput.PICKUP, player);
        ItemStack hammer = forge.getCarried();
        check(hammer.is(ModItems.HAMMER.get()) && hammer.getHoverName().getString().equals("Forge fixture"), "forge result incorrect");
        check(forge.getSlot(0).getItem().getCount() == 1 && !forge.getSlot(1).hasItem()
            && !forge.getSlot(2).hasItem() && !forge.getSlot(3).hasItem(), "forge did not spend one of each part");
        var composition = hammer.get(ModDataComponents.COMPOSITION.get());
        check(composition.fourth().orElseThrow() == Material.STONE && composition.binding() == Material.COPPER,
            "the two plates were not distinct");
        var ops = level.registryAccess().createSerializationContext(com.mojang.serialization.JsonOps.INSTANCE);
        var saved = ItemStack.CODEC.encodeStart(ops, hammer).getOrThrow();
        check(ItemStack.CODEC.parse(ops, saved).getOrThrow().get(ModDataComponents.COMPOSITION.get()).equals(composition),
            "second plate did not survive save/load");
        hammer.setDamageValue(100);
        var repair = new RepairRecipe().assemble(CraftingInput.of(2, 1, List.of(hammer, new ItemStack(Items.COBBLESTONE))));
        check(!repair.isEmpty() && repair.getDamageValue() < 100, "secondary plate material did not repair hammer");
        var changed = community.masterforge.tool.PartReplacement.assemble(CraftingInput.of(4, 1,
            List.of(hammer, ItemStack.EMPTY, ItemStack.EMPTY, ModParts.part(Material.COPPER, Kind.LARGE_PLATE))));
        check(!changed.isEmpty() && changed.get(ModDataComponents.COMPOSITION.get()).fourth().orElseThrow() == Material.COPPER
            && changed.get(ModDataComponents.COMPOSITION.get()).binding() == Material.COPPER, "second plate replacement incorrect");

        // Use a non-random plate for the exact wear assertion.
        ToolStacks.applyComposition(hammer, composition.replace(2, Material.STONE));
        player.setItemSlot(EquipmentSlot.MAINHAND, hammer);
        BlockPos target = new BlockPos(0, 102, 2);
        player.setPos(.5, 100, .5);
        for(int x = -1; x <= 1; x++) for(int y = -1; y <= 1; y++) {
            level.setBlockAndUpdate(target.offset(x, y, 0), Blocks.STONE.defaultBlockState());
        }
        BlockPos hard = target.offset(1, 1, 0);
        level.setBlockAndUpdate(hard, Blocks.OBSIDIAN.defaultBlockState());
        var action = net.neoforged.neoforge.event.entity.player.PlayerInteractEvent.LeftClickBlock.Action.START;
        net.neoforged.neoforge.common.NeoForge.EVENT_BUS.post(new net.neoforged.neoforge.event.entity.player.PlayerInteractEvent.LeftClickBlock(
            player, target, net.minecraft.core.Direction.NORTH, action));
        check(player.gameMode.destroyBlock(target), "could not harvest hammer fixture");
        for(int x = -1; x <= 1; x++) for(int y = -1; y <= 1; y++) {
            BlockPos checkPos = target.offset(x, y, 0);
            if(!checkPos.equals(hard)) check(level.isEmptyBlock(checkPos), "hammer skipped " + checkPos);
        }
        check(level.getBlockState(hard).is(Blocks.OBSIDIAN), "hammer broke unharvestable obsidian");
        check(hammer.getDamageValue() == 108, "hammer durability should account for eight blocks");
        checkForgeBases(level, player);
        checkForgeTools(level, player);
        checkMeleeTools(level, player);
        player.setItemSlot(EquipmentSlot.MAINHAND, ItemStack.EMPTY);
        System.out.println("FORGE_CHECK_PASSED: gated assembly, consumption, saved plates, repair, replacement and 3-by-3 mining");
    }

    private static void checkEmbossment(ServerLevel level, Player player) {
        var parts = new ToolComposition(Material.IRON, Material.WOOD, Material.WOOD);
        var tool = ToolStacks.createTool(parts, ToolType.SWORD);
        tool.setDamageValue(10);
        var menu = new community.masterforge.station.ToolStationMenu(32, player.getInventory());
        menu.getSlot(0).set(tool);
        menu.getSlot(1).set(ModParts.part(Material.BONE, Kind.SMALL_BLADE));
        var reagents = community.masterforge.tool.Embossment.ingredients();
        for(int i = 0; i < reagents.size() - 1; i++) menu.getSlot(i + 2).set(new ItemStack(reagents.get(i), 2));
        check(!menu.getSlot(menu.inputCount()).hasItem(), "embossment accepted missing gold block");
        menu.getSlot(5).set(new ItemStack(reagents.getLast(), 2));
        var preview = menu.getSlot(menu.inputCount()).getItem();
        check(preview.has(ModDataComponents.EMBOSSMENT.get()) && !tool.has(ModDataComponents.EMBOSSMENT.get()), "embossment preview mutated source");
        check(parts.equals(preview.get(ModDataComponents.COMPOSITION.get())) && preview.getDamageValue() == 10
            && preview.getMaxDamage() == tool.getMaxDamage(), "embossment changed base parts, durability or wear");
        menu.clicked(menu.inputCount(), 0, ContainerInput.PICKUP, player);
        var result = menu.getCarried();
        check(result.has(ModDataComponents.EMBOSSMENT.get()) && menu.getSlot(0).getItem().isEmpty() && menu.getSlot(1).getItem().isEmpty(),
            "taking embossment did not consume tool and donor");
        for(int i = 2; i < 6; i++) check(menu.getSlot(i).getItem().getCount() == 1, "embossment spent wrong reagent count");
        menu.setCarried(ItemStack.EMPTY);
        menu.getSlot(0).set(result);
        menu.getSlot(1).set(ModParts.part(Material.CACTUS, Kind.SMALL_BLADE));
        check(!menu.getSlot(menu.inputCount()).hasItem(), "tool accepted a second embossment");

        var changed = community.masterforge.tool.PartReplacement.assemble(CraftingInput.of(2, 1,
            List.of(result, ModParts.part(Material.COPPER, Kind.SMALL_BLADE))));
        var ops = level.registryAccess().createSerializationContext(net.minecraft.nbt.NbtOps.INSTANCE);
        var saved = ItemStack.CODEC.encodeStart(ops, changed).getOrThrow();
        var restored = ItemStack.CODEC.parse(ops, saved).getOrThrow();
        check(restored.get(ModDataComponents.EMBOSSMENT.get()).material() == Material.BONE
            && restored.get(ModDataComponents.COMPOSITION.get()).head() == Material.COPPER, "swap or save erased embossment");
        player.setItemSlot(EquipmentSlot.MAINHAND, restored);
        var target = EntityTypes.PIG.create(level, EntitySpawnReason.COMMAND);
        check(target.hurtServer(level, level.damageSources().playerAttack(player), 2F)
            && target.hasEffect(ModMobEffects.SPLINTERED), "embossed head trait did not trigger in combat");
        target.discard();
        System.out.println("EMBOSSMENT_CHECK_PASSED: six-slot recipe, tool stats, one-time limit, wear, replacement, save and combat");
    }

    private static void checkSlimeIsland(ServerLevel level, Player player) {
        var lookup = level.registryAccess().lookupOrThrow(Registries.FEATURE);
        var key = ResourceKey.create(Registries.FEATURE, Identifier.fromNamespaceAndPath(MasterForge.MOD_ID, "slime_island"));
        var island = lookup.getOrThrow(key).value();
        var origin = new BlockPos(0, 178, 224);
        var generator = level.getChunkSource().getGenerator();
        check(island.place(level, generator, net.minecraft.util.RandomSource.create(47), origin), "slime island did not generate in open air");
        check(level.getBlockState(origin.offset(8, 0, 8)).is(ModBlocks.SLIMY_SOIL.get()), "slime island surface missing");
        check(level.getBlockState(origin.offset(8, -1, 8)).getBlock() instanceof net.minecraft.world.level.block.SlimeBlock,
            "colored gel layer missing");
        check(level.getBlockState(origin.offset(6, 5, 8)).is(ModBlocks.PURPLE_SLIME_FOLIAGE.get()), "purple canopy missing");
        check(!island.place(level, generator, net.minecraft.util.RandomSource.create(47), origin), "island replaced existing blocks");
        var islandPlant = BlockPos.betweenClosedStream(origin.offset(2, 1, 2), origin.offset(14, 1, 14))
            .filter(pos -> level.getBlockState(pos).getBlock() instanceof community.masterforge.world.SlimyPlantBlock)
            .findFirst().orElseThrow(() -> new AssertionError("slime island has no tall plants"));
        var plant = level.getBlockState(islandPlant);
        check(plant.canSurvive(level, islandPlant) && !plant.canSurvive(level, origin.above(12)),
            "slime plant accepted ordinary soil");
        check(Block.getDrops(plant, level, islandPlant, null, player, ItemStack.EMPTY).isEmpty()
            && Block.getDrops(plant, level, islandPlant, null, player, new ItemStack(Items.SHEARS)).getFirst().is(plant.getBlock().asItem()),
            "slime plant should be harvested with shears");
        var pool = origin.offset(8, 0, 7);
        var fluid = level.getFluidState(pool);
        var material = ModFluids.metal(fluid.getType());
        check(fluid.isSource() && ModFluids.isIslandSlime(material), "island did not contain a genuine slime fluid source");
        var liquid = (net.minecraft.world.level.block.LiquidBlock)level.getBlockState(pool).getBlock();
        var bucket = liquid.pickupBlock(player, level, pool, level.getBlockState(pool));
        check(bucket.getItem() instanceof net.minecraft.world.item.BucketItem && level.getFluidState(pool).isEmpty(),
            "could not pick up the slime source");
        check(((net.minecraft.world.item.BucketItem)bucket.getItem()).emptyContents(player, level, pool, null, bucket)
            && level.getFluidState(pool).getType() == fluid.getType(), "bucket did not restore the exact slime source");
        var magmaKey = ResourceKey.create(Registries.FEATURE,
            Identifier.fromNamespaceAndPath(MasterForge.MOD_ID, "magma_slime_island"));
        var magma = lookup.getOrThrow(magmaKey).value();
        var magmaOrigin = origin.offset(40, 0, 0);
        check(magma.place(level, generator, net.minecraft.util.RandomSource.create(19), magmaOrigin)
            && level.getFluidState(magmaOrigin.offset(8, 0, 7)).is(net.minecraft.world.level.material.Fluids.LAVA),
            "magma island failed to generate a contained lava pool");
        var spawn = new net.neoforged.neoforge.event.level.LevelEvent.PotentialSpawns(level,
            net.minecraft.world.entity.MobCategory.MONSTER, origin.offset(8, 1, 8), net.minecraft.util.random.WeightedList.of());
        net.neoforged.neoforge.common.NeoForge.EVENT_BUS.post(spawn);
        check(spawn.getSpawnerDataList().stream().anyMatch(entry -> entry.value().type() == ModEntities.BLUE_SLIME.get()),
            "generated slimy soil did not add blue slime to the island spawn table");
        checkSlimeTree(level, origin.offset(4, 0, 29), ModBlocks.BLUE_SLIME_SAPLING.get(),
            ModBlocks.SLIMY_DIRT.get(), ModBlocks.CONGEALED_BLUE_SLIME_BLOCK.get(), ModBlocks.BLUE_SLIME_FOLIAGE.get());
        checkSlimeTree(level, origin.offset(10, 0, 29), ModBlocks.PURPLE_SLIME_SAPLING.get(),
            ModBlocks.SLIMY_SOIL.get(), ModBlocks.CONGEALED_PURPLE_SLIME_BLOCK.get(), ModBlocks.PURPLE_SLIME_FOLIAGE.get());
        checkSlimeTree(level, origin.offset(16, 0, 29), ModBlocks.MAGMA_SLIME_SAPLING.get(),
            ModBlocks.MAGMA_SLIMY_DIRT.get(), ModBlocks.CONGEALED_MAGMA_SLIME_BLOCK.get(), ModBlocks.ORANGE_SLIME_FOLIAGE.get());
        var nursery = new BlockPos(-5, 184, 6);
        var soil = ModBlocks.SLIMY_SOIL.get();
        level.setBlockAndUpdate(nursery, soil.defaultBlockState());
        var random = net.minecraft.util.RandomSource.create(53);
        soil.performBonemeal(level, random, nursery, soil.defaultBlockState(),
            net.minecraft.world.level.block.BonemealSource.INTERACTION);
        check(level.getBlockState(nursery.above()).getBlock() instanceof community.masterforge.world.SlimyPlantBlock,
            "bone meal did not regrow a slimy plant");
        var anchor = nursery.above(10);
        level.setBlockAndUpdate(anchor, ModBlocks.BLUE_SLIME_FOLIAGE.get().defaultBlockState()
            .setValue(net.minecraft.world.level.block.LeavesBlock.PERSISTENT, true));
        var tip = anchor.below();
        var vine = ModBlocks.BLUE_SLIME_VINE.get().defaultBlockState()
            .setValue(net.minecraft.world.level.block.VineBlock.UP, true);
        level.setBlockAndUpdate(tip, vine);
        for(int segment = 0; segment < 4; segment++) {
            var end = tip.below(segment);
            for(int attempt = 0; attempt < 40; attempt++) level.getBlockState(end).randomTick(level, end, random);
        }
        check(level.getBlockState(tip.below(3)).is(vine.getBlock()) && level.getBlockState(tip.below(4)).isAir(),
            "hanging slime vine did not grow downward to its length limit");
        level.setBlockAndUpdate(anchor, Blocks.AIR.defaultBlockState());
        check(level.getBlockState(tip).isAir(), "hanging slime vine remained after its support was removed");
        var blue = ModItems.BLUE_SLIME_VINE_ITEM.get().getDefaultInstance();
        var purple = ModItems.PURPLE_SLIME_FOLIAGE_ITEM.get().getDefaultInstance();
        check(PartProduction.cut(Kind.BOWSTRING, blue).part().is(ModParts.part(Material.SLIMEVINE_BLUE, Kind.BOWSTRING).getItem()),
            "slime vine did not produce a bowstring");
        check(PartProduction.cut(Kind.FLETCHING, purple.copyWithCount(4)).part().is(ModParts.part(Material.SLIMELEAF_PURPLE, Kind.FLETCHING).getItem()),
            "slime foliage did not produce fletching");
        var slime = ModEntities.BLUE_SLIME.get().create(level, EntitySpawnReason.COMMAND);
        slime.setSize(2, true);
        check(slime.getMaxHealth() == 4F, "blue slime attribute registration failed");
        System.out.println("SLIME_ISLAND_CHECK_PASSED: both island variants, bucketable pooled fluids, spawn entries and all three renewable trees");
    }

    private static void checkSlimeTree(ServerLevel world, BlockPos position,
            community.masterforge.world.SlimeSaplingBlock sapling, Block soil, Block trunk, Block foliage) {
        var random = net.minecraft.util.RandomSource.create(position.asLong());
        var initial = sapling.defaultBlockState();
        check(!initial.canSurvive(world, position), "slime sapling survived without slime soil");
        world.setBlockAndUpdate(position.below(), soil.defaultBlockState());
        world.setBlockAndUpdate(position, initial);
        check(initial.canSurvive(world, position), "slime sapling rejected the correct soil");
        sapling.advanceTree(world, position, initial, random);
        var ready = world.getBlockState(position);
        check(ready.getValue(net.minecraft.world.level.block.SaplingBlock.STAGE) == 1, "sapling did not advance");
        world.setBlockAndUpdate(position.above(), Blocks.OBSIDIAN.defaultBlockState());
        sapling.advanceTree(world, position, ready, random);
        check(world.getBlockState(position).equals(ready) && world.getBlockState(position.above()).is(Blocks.OBSIDIAN),
            "obstructed slime tree destroyed blocks or its sapling");
        world.setBlockAndUpdate(position.above(), Blocks.AIR.defaultBlockState());
        sapling.advanceTree(world, position, ready, random);
        check(world.getBlockState(position).is(trunk) && world.getBlockState(position.above(4)).is(foliage)
            && world.getBlockState(position.above(4)).getValue(net.minecraft.world.level.block.LeavesBlock.DISTANCE) < 7,
            "grown slime tree lacks the expected canopy or trunk");
        var leaf = world.getBlockState(position.above(4));
        var clipped = Block.getDrops(leaf, world, position.above(4), null, null, new ItemStack(Items.SHEARS));
        check(clipped.stream().anyMatch(stack -> stack.is(foliage.asItem())), "shears did not harvest slime foliage");
    }

    private static void checkMaterialUpgrades(ServerLevel level, net.minecraft.server.level.ServerPlayer player) {
        var endstone = ToolStacks.createTool(new ToolComposition(Material.ENDSTONE, Material.WOOD, Material.WOOD), ToolType.SWORD);
        player.setItemSlot(EquipmentSlot.MAINHAND, endstone);
        var enderman = EntityTypes.ENDERMAN.create(level, EntitySpawnReason.COMMAND);
        check(enderman != null, "missing enderman fixture");
        enderman.setPos(player.getX(), player.getY(), player.getZ() + 1);
        check(enderman.hurtServer(level, level.damageSources().playerAttack(player), 2F), "endstone hit missed");
        check(enderman.hasEffect(ModMobEffects.ENDERFERENCE), "enderman did not receive teleport suppression");
        var teleport = new net.neoforged.neoforge.event.entity.EntityTeleportEvent.EnderEntity(enderman, 0, 100, 0);
        net.neoforged.neoforge.common.NeoForge.EVENT_BUS.post(teleport);
        check(teleport.isCanceled(), "affected enderman could teleport");
        enderman.discard();

        var ammo = ToolStacks.createTool(ToolType.ARROW.composition(Material.IRON, Material.WOOD, Material.FEATHER), ToolType.ARROW);
        var fins = new ItemStack(Items.COD);
        check(ToolModifiers.assemble(CraftingInput.of(2, 1, List.of(ammo, fins))).isEmpty(), "fins accepted one fish");
        check(ToolModifiers.assemble(CraftingInput.of(3, 1, List.of(endstone, fins, new ItemStack(Items.SALMON)))).isEmpty(),
            "fins accepted a melee weapon");
        var finned = ToolModifiers.assemble(CraftingInput.of(3, 1, List.of(ammo, fins, new ItemStack(Items.SALMON))));
        check(!finned.isEmpty() && ToolModifiers.of(finned).points(ToolModifiers.Upgrade.FINS)
            == modifierPoints(ToolModifiers.Upgrade.FINS, Items.COD, Items.SALMON), "fins rejected two fish");

        var creative = ModItems.CREATIVE_MODIFIER.get().getDefaultInstance();
        var slotted = ToolModifiers.assemble(CraftingInput.of(2, 1, List.of(endstone, creative)));
        check(!slotted.isEmpty() && ToolModifiers.of(slotted).used() == 0
            && ToolModifiers.of(slotted).points(ToolModifiers.Upgrade.CREATIVE)
                == modifierPoints(ToolModifiers.Upgrade.CREATIVE, ModItems.CREATIVE_MODIFIER.get()), "creative slot consumed capacity");
        var width = ModItems.EXPANDER_WIDTH.get().getDefaultInstance();
        var pick = ToolStacks.createTool(new ToolComposition(Material.IRON, Material.WOOD, Material.WOOD), ToolType.PICKAXE);
        var expanded = ToolModifiers.assemble(CraftingInput.of(2, 1, List.of(pick, width)));
        check(!expanded.isEmpty() && ToolModifiers.of(expanded).used() == 0, "width expander consumed a slot");
        check(ToolModifiers.assemble(CraftingInput.of(2, 1, List.of(expanded, width))).isEmpty(), "second width expander was allowed");
        check(ToolModifiers.assemble(CraftingInput.of(2, 1, List.of(endstone, width))).isEmpty(), "width expander accepted a sword");

        player.setItemSlot(EquipmentSlot.MAINHAND, expanded);
        var origin = new BlockPos(0, 102, 2);
        for(int x = -1; x <= 1; x++) level.setBlockAndUpdate(origin.offset(x, 0, 0), Blocks.STONE.defaultBlockState());
        var action = net.neoforged.neoforge.event.entity.player.PlayerInteractEvent.LeftClickBlock.Action.START;
        net.neoforged.neoforge.common.NeoForge.EVENT_BUS.post(new net.neoforged.neoforge.event.entity.player.PlayerInteractEvent.LeftClickBlock(
            player, origin, net.minecraft.core.Direction.NORTH, action));
        check(player.gameMode.destroyBlock(origin), "could not harvest expanded pickaxe fixture");
        check(level.isEmptyBlock(origin.west()) ^ level.isEmptyBlock(origin.east()), "width expander must add exactly one adjacent block");
        check(expanded.getDamageValue() == 2, "width expander ignored durability");
        System.out.println("MATERIAL_UPGRADES_CHECK_PASSED: enderman suppression, fins, creative slot and live expansion");
    }

    private static void checkForgeBases(ServerLevel level, net.minecraft.server.level.ServerPlayer player) {
        var manager = level.getServer().getRecipeManager();
        var baseProperty = community.masterforge.station.ToolStationForgeBlock.BASE;
        for(var metal : community.masterforge.registry.ModFluids.Metal.values()) {
            if(!metal.canForge()) continue;
            String path = metal == community.masterforge.registry.ModFluids.Metal.IRON ? "tool_forge" : "tool_forge_" + metal.id();
            var key = ResourceKey.create(Registries.RECIPE, Identifier.fromNamespaceAndPath(MasterForge.MOD_ID, path));
            var recipe = (net.minecraft.world.item.crafting.CraftingRecipe) manager.byKey(key).orElseThrow().value();
            var brick = ModItems.SEARED_BRICKS_ITEM.get().getDefaultInstance();
            var base = metal.block().getDefaultInstance();
            var station = ModItems.TOOL_STATION_ITEM.get().getDefaultInstance();
            var input = CraftingInput.of(3, 3, List.of(brick, brick, brick, base, station, base, base, ItemStack.EMPTY, base));
            var forged = recipe.assemble(input);
            check(recipe.matches(input, level) && forged.is(ModItems.TOOL_FORGE_ITEM.get())
                && forged.get(DataComponents.BLOCK_STATE).get(baseProperty) == metal, "wrong forge recipe base: " + metal);
            BlockPos pos = new BlockPos(7, 125, 4);
            player.setPos(7.5, 125, 2.5);
            level.setBlockAndUpdate(pos, Blocks.AIR.defaultBlockState());
            var hit = new net.minecraft.world.phys.BlockHitResult(Vec3.atCenterOf(pos), net.minecraft.core.Direction.UP, pos, false);
            player.setItemSlot(EquipmentSlot.MAINHAND, forged);
            var placed = forged.useOn(new net.minecraft.world.item.context.UseOnContext(player, net.minecraft.world.InteractionHand.MAIN_HAND, hit));
            var state = level.getBlockState(pos);
            check(placed.consumesAction() && state.is(ModBlocks.TOOL_FORGE.get()) && state.getValue(baseProperty) == metal,
                "forge block lost its crafted base: " + metal);
            var drops = Block.getDrops(state, level, pos, null, player, new ItemStack(Items.IRON_PICKAXE));
            check(drops.size() == 1 && drops.getFirst().get(DataComponents.BLOCK_STATE).get(baseProperty) == metal,
                "forge drop lost its base: " + metal);
        }
        System.out.println("FORGE_BASES_CHECK_PASSED: all metals crafted, placed and looted with their base intact");
    }

    private static void checkForgeTools(ServerLevel level, net.minecraft.server.level.ServerPlayer player) {
        for(ToolType type : List.of(ToolType.EXCAVATOR, ToolType.LUMBERAXE, ToolType.CLEAVER, ToolType.SCYTHE)) {
            var materials = List.of(Material.WOOD, Material.IRON, Material.STONE, Material.COPPER);
            var inputs = new java.util.ArrayList<ItemStack>();
            for(int i = 0; i < type.parts().size(); i++) inputs.add(ModParts.part(materials.get(i), type.parts().get(i)));
            var stack = community.masterforge.tool.AssemblyRecipe.assembleAtStation(CraftingInput.of(4, 1, inputs), type);
            check(stack.is(ToolStacks.toolItem(type)), "forge layout failed for " + type.id);
            check(stack.get(ModDataComponents.COMPOSITION.get()).fourth().orElseThrow() == Material.COPPER,
                "fourth part was not set for " + type.id);
        }

        var excavator = ToolStacks.createTool(ToolType.EXCAVATOR.composition(Material.IRON, Material.WOOD, Material.STONE), ToolType.EXCAVATOR);
        player.setItemSlot(EquipmentSlot.MAINHAND, excavator);
        BlockPos target = new BlockPos(3, 100, 4);
        player.setPos(3.5, 101, 4.5);
        for(int x = -1; x <= 1; x++) for(int z = -1; z <= 1; z++) {
            level.setBlockAndUpdate(target.offset(x, 0, z), Blocks.DIRT.defaultBlockState());
        }
        level.setBlockAndUpdate(target.east(), Blocks.STONE.defaultBlockState());
        aimAndBreak(player, target, net.minecraft.core.Direction.UP);
        check(level.isEmptyBlock(target.north().west()) && level.getBlockState(target.east()).is(Blocks.STONE),
            "excavator did not respect shovel mining and hit plane");
        check(excavator.getDamageValue() == 8, "excavator did not spend wear per block");
        level.setBlockAndUpdate(target, Blocks.DIRT.defaultBlockState());
        level.setBlockAndUpdate(target.west(), Blocks.DIRT.defaultBlockState());
        player.setShiftKeyDown(true);
        aimAndBreak(player, target, net.minecraft.core.Direction.UP);
        player.setShiftKeyDown(false);
        check(level.getBlockState(target.west()).is(Blocks.DIRT), "sneaking did not make a single break");

        var axe = ToolStacks.createTool(ToolType.LUMBERAXE.composition(Material.IRON, Material.WOOD, Material.STONE), ToolType.LUMBERAXE);
        player.setItemSlot(EquipmentSlot.MAINHAND, axe);
        target = new BlockPos(3, 101, 7);
        player.setPos(3.5, 101, 5.5);
        for(int i = 0; i < 5; i++) level.setBlockAndUpdate(target.above(i), Blocks.OAK_LOG.defaultBlockState());
        for(int x = -1; x <= 1; x++) for(int z = -1; z <= 1; z++) {
            if(x != 0 || z != 0) level.setBlockAndUpdate(target.above(4).offset(x, 0, z), Blocks.OAK_LEAVES.defaultBlockState());
        }
        aimAndBreak(player, target, net.minecraft.core.Direction.NORTH);
        for(int i = 0; i < 6; i++) net.neoforged.neoforge.common.NeoForge.EVENT_BUS.post(
            new net.neoforged.neoforge.event.tick.PlayerTickEvent.Post(player));
        check(level.isEmptyBlock(target.above(4)) && axe.getDamageValue() == 5,
            "lumber axe failed to remove the canopy-connected log stack");
        var scythe = ToolStacks.createTool(ToolType.SCYTHE.composition(Material.IRON, Material.WOOD, Material.STONE), ToolType.SCYTHE);
        player.setItemSlot(EquipmentSlot.MAINHAND, scythe);
        target = new BlockPos(5, 131, 5);
        player.setPos(5.5, 131, 3.5);
        level.setBlockAndUpdate(target.above(), Blocks.GLOWSTONE.defaultBlockState());
        var wheat = (net.minecraft.world.level.block.CropBlock) Blocks.CARROTS;
        for(int x = -1; x <= 1; x++) {
            level.setBlockAndUpdate(target.offset(x, -1, 0), Blocks.FARMLAND.defaultBlockState());
            level.setBlockAndUpdate(target.offset(x, 0, 0), wheat.getStateForAge(x == 1 ? 0 : wheat.getMaxAge()));
        }
        var hit = new net.minecraft.world.phys.BlockHitResult(Vec3.atCenterOf(target), net.minecraft.core.Direction.UP, target, false);
        var harvest = scythe.useOn(new net.minecraft.world.item.context.UseOnContext(player, net.minecraft.world.InteractionHand.MAIN_HAND, hit));
        check(harvest.consumesAction() && wheat.getAge(level.getBlockState(target)) == 0
            && wheat.getAge(level.getBlockState(target.west())) == 0 && scythe.getDamageValue() == 2,
            "scythe did not reap and replant only ripe crops");
        System.out.println("ADVANCED_TOOL_CHECK_PASSED: excavator tags and sneaking, lumber axe tree job, cleaver assembly, and scythe reap/replant");
    }

    private static void checkMeleeTools(ServerLevel level, net.minecraft.server.level.ServerPlayer player) {
        for(ToolType type : List.of(ToolType.MATTOCK, ToolType.SWORD, ToolType.RAPIER, ToolType.BATTLE_SIGN, ToolType.FRY_PAN)) {
            var inputs = new java.util.ArrayList<ItemStack>();
            for(var part : type.parts()) inputs.add(ModParts.part(Material.IRON, part));
            var input = CraftingInput.of(inputs.size(), 1, inputs);
            var result = new community.masterforge.tool.AssemblyRecipe().assemble(input);
            check(result.is(ToolStacks.toolItem(type)), "workstation pattern failed for " + type.id);
        }
        var mattock = ToolStacks.createTool(ToolType.MATTOCK.composition(Material.IRON, Material.WOOD, Material.WOOD), ToolType.MATTOCK);
        check(mattock.isCorrectToolForDrops(Blocks.OAK_LOG.defaultBlockState())
            && mattock.isCorrectToolForDrops(Blocks.DIRT.defaultBlockState())
            && !mattock.isCorrectToolForDrops(Blocks.STONE.defaultBlockState()), "mattock harvest tags");
        var soil = new BlockPos(6, 102, 2);
        level.setBlockAndUpdate(soil, Blocks.DIRT.defaultBlockState());
        player.setPos(6.5, 102, .5);
        player.setItemSlot(EquipmentSlot.MAINHAND, mattock);
        var hit = new net.minecraft.world.phys.BlockHitResult(Vec3.atCenterOf(soil), net.minecraft.core.Direction.UP, soil, false);
        mattock.useOn(new net.minecraft.world.item.context.UseOnContext(player, net.minecraft.world.InteractionHand.MAIN_HAND, hit));
        check(level.getBlockState(soil).is(Blocks.FARMLAND) && mattock.getDamageValue() == 1,
            "mattock did not till and take wear");

        player.setXRot(0);
        player.setYRot(0);
        player.setDeltaMovement(Vec3.ZERO);
        var rapier = ToolStacks.createTool(ToolType.RAPIER.composition(Material.IRON, Material.WOOD, Material.WOOD), ToolType.RAPIER);
        player.setItemSlot(EquipmentSlot.MAINHAND, rapier);
        player.setOnGround(true);
        player.setDeltaMovement(Vec3.ZERO);
        check(rapier.getItem().use(level, player, net.minecraft.world.InteractionHand.MAIN_HAND).consumesAction()
            && player.getDeltaMovement().z < -.45, "rapier did not dodge backward");
        var unarmored = EntityTypes.ZOMBIE.create(level, EntitySpawnReason.COMMAND);
        var armored = EntityTypes.ZOMBIE.create(level, EntitySpawnReason.COMMAND);
        check(unarmored != null && armored != null, "zombie fixture could not spawn");
        armored.getAttribute(Attributes.ARMOR).setBaseValue(20);
        unarmored.getAttribute(Attributes.ARMOR).setBaseValue(20);
        armored.hurtServer(level, level.damageSources().playerAttack(player), 10);
        player.setItemSlot(EquipmentSlot.MAINHAND, ToolStacks.createTool(ToolType.SWORD.composition(Material.IRON, Material.WOOD, Material.WOOD), ToolType.SWORD));
        unarmored.hurtServer(level, level.damageSources().playerAttack(player), 10);
        check(armored.getHealth() < unarmored.getHealth(), "rapier armor bypass was not applied");

        var sign = ToolStacks.createTool(ToolType.BATTLE_SIGN.composition(Material.IRON, Material.WOOD, Material.WOOD), ToolType.BATTLE_SIGN);
        player.setItemSlot(EquipmentSlot.MAINHAND, sign);
        check(sign.getItem().use(level, player, net.minecraft.world.InteractionHand.MAIN_HAND).consumesAction()
            && player.isUsingItem() && sign.has(DataComponents.BLOCKS_ATTACKS), "battle sign did not initiate blocking");
        player.stopUsingItem();
        var pan = ToolStacks.createTool(ToolType.FRY_PAN.composition(Material.IRON, Material.WOOD, Material.WOOD), ToolType.FRY_PAN);
        player.setItemSlot(EquipmentSlot.MAINHAND, pan);
        player.setPos(8.5, 105, 4.5);
        armored.setPos(8.5, 105, 6.5);
        armored.damageCooldownTime = 0;
        level.addFreshEntity(armored);
        check(pan.getItem().releaseUsing(pan, level, player, 70) && armored.getDeltaMovement().z > 2,
            "charged pan did not knock back its target");
        armored.discard();
        System.out.println("MELEE_TOOLS_CHECK_PASSED: station recipes, mattock tilling, dodge, armor bypass, sign block and pan knockback");
    }

    private static void aimAndBreak(net.minecraft.server.level.ServerPlayer player, BlockPos target,
                                   net.minecraft.core.Direction face) {
        var action = net.neoforged.neoforge.event.entity.player.PlayerInteractEvent.LeftClickBlock.Action.START;
        net.neoforged.neoforge.common.NeoForge.EVENT_BUS.post(new net.neoforged.neoforge.event.entity.player.PlayerInteractEvent.LeftClickBlock(
            player, target, face, action));
        check(player.gameMode.destroyBlock(target), "could not break fixture at " + target);
    }

    private static void checkUpgradeTraits(ServerLevel level) {
        var luck = ToolModifiers.Upgrade.LUCK;
        var soulbound = ToolModifiers.Upgrade.SOULBOUND;
        check(new ToolModifiers(java.util.Map.of(luck, luck.maximum(), soulbound, soulbound.maximum())).used()
            == luck.slots(luck.maximum()) + soulbound.slots(soulbound.maximum()),
            "slot-free and single-slot upgrades charged incorrectly");
        var ops = level.registryAccess().createSerializationContext(com.mojang.serialization.JsonOps.INSTANCE);
        var arrow = ToolStacks.createTool(ToolType.ARROW.composition(Material.IRON, Material.BLAZE, Material.FEATHER), ToolType.ARROW);
        check(Material.BLAZE.color() == 123456 && TraitLevels.of(arrow).rank("xp_mend") == 1
            && TraitLevels.of(arrow).rank("collect") == 0 && TraitLevels.of(arrow).rank("magnetic") == 3, "Registry override or namespaced shaft trait did not apply");
        check(Material.available(level.registryAccess()).stream().filter(m -> m == Material.BLAZE).count() == 1,
            "Duplicate or missing built-in material");
        var legacy = community.masterforge.tool.PackTrait.CODEC.parse(ops,
            com.google.gson.JsonParser.parseString("{\"id\":\"masterforge:xp_mend\",\"parts\":[\"head\"]}")).getOrThrow();
        check(legacy.parts().equals(List.of(Identifier.parse("masterforge:head"))), "Legacy role lost its namespace");
        var cord = PartProduction.cut(level.registryAccess(), Kind.BOWSTRING, new ItemStack(Items.BLAZE_ROD, 4));
        check(cord != null && cord.part().get(ModDataComponents.PACK_PART_MATERIAL.get()) == Material.BLAZE
            && ModParts.part(Material.BLAZE, Kind.HEAD).isEmpty(), "Extra built-in part or whitelist failed");
        var custom = Material.fromPack(Identifier.parse("masterforge_test:limited"),
            community.masterforge.tool.PackMaterial.CODEC.parse(ops, com.google.gson.JsonParser.parseString("""
                {"ingredient":"minecraft:clay_ball","color":123,"head_durability":50,"attack":1,"speed":2,
                 "parts":["masterforge:axe_head","masterforge:armor_plating"]}
                """)).getOrThrow());
        check(!ModParts.part(custom, Kind.AXE_HEAD).isEmpty() && Kind.ARMOR_PLATING.supports(custom)
            && !Kind.CHESTPLATE_CORE.supports(custom) && !Kind.HEAD.supports(custom) && !Kind.SHARD.supports(custom),
            "Standalone material did not honor exact part IDs");
        System.out.println("MATERIAL_PARTS_CHECK_PASSED");
        var rule = ToolModifiers.Upgrade.SHULKING;
        var pickaxe = ToolStacks.createTool(ToolType.PICKAXE.composition(Material.IRON, Material.WOOD, Material.WOOD), ToolType.PICKAXE);
        var sword = ToolStacks.createTool(ToolType.SWORD.composition(Material.IRON, Material.WOOD, Material.WOOD), ToolType.SWORD);
        java.util.function.Function<ItemStack, ItemStack> apply = gear -> ToolModifiers.assemble(CraftingInput.of(3, 1,
            List.of(gear, new ItemStack(Items.OAK_PLANKS), new ItemStack(Items.BIRCH_PLANKS))));
        var first = apply.apply(pickaxe);
        var second = apply.apply(first);
        check(!first.isEmpty() && ToolModifiers.of(first).points(rule) == 4 && rule.abilitySlots(4) == 1
            && rule.abilitySlots(8) == 1 && ToolModifiers.of(second).used() == 0 && TraitLevels.of(second).rank(rule.id) == 2
            && apply.apply(second).isEmpty() && apply.apply(sword).isEmpty()
            && ToolModifiers.assemble(CraftingInput.of(2, 1, List.of(pickaxe, new ItemStack(Items.POPPED_CHORUS_FRUIT)))).isEmpty(),
            "Datapack modifier override did not control matching, progression, cap and cost");
        System.out.println("MODIFIER_PACK_CHECK_PASSED");
        for (var upgrade : TraitRegistry.upgrades()) {
            var json = com.google.gson.JsonParser.parseString("""
                {"id":"masterforge:%s","parts":["all"],"level":100}
                """.formatted(upgrade.id));
            var trait = community.masterforge.tool.PackTrait.CODEC.parse(ops, json).getOrThrow();
            check(trait.level() == 100 && !upgrade.recipe().variants().isEmpty()
                && upgrade.recipe().fullPoints(trait.level()) == upgrade.maximum(), "Incorrect trait cap " + upgrade.id);
        }
        var json = com.google.gson.JsonParser.parseString("""
            {"ingredient":"minecraft:iron_ingot","base":"iron","color":12345,
             "head_durability":250,"speed":6,"attack":2,"traits":[
                {"id":"masterforge:haste","parts":["head"]},
                {"id":"masterforge:haste","parts":["masterforge:head"],"level":2},
                {"id":"masterforge:diamond","parts":["head"]},
                {"id":"masterforge:night_vision","parts":["helmet_core"]}]}
            """);
        var material = Material.fromPack(Identifier.parse("masterforge_test:upgrade_traits"),
            community.masterforge.tool.PackMaterial.CODEC.parse(ops, json).getOrThrow());
        var base = new ToolComposition(material, Material.WOOD, Material.WOOD);
        var pick = ToolStacks.createTool(base, ToolType.PICKAXE);
        var traits = TraitLevels.of(pick);
        int nativePoints = ToolModifiers.Upgrade.HASTE.recipe().fullPoints(2);
        int blockPoints = modifierPoints(ToolModifiers.Upgrade.HASTE, Items.REDSTONE_BLOCK);
        check(traits.rank("haste") == 2 && traits.points(ToolModifiers.Upgrade.HASTE) == nativePoints
            && traits.rank("night_vision") == 0 && ToolModifiers.of(pick).used() == 0, "inherent trait sources");
        check(modify(pick, new ItemStack(Items.DIAMOND)).isEmpty(), "duplicate inherent diamond");
        var upgraded = modify(pick, new ItemStack(Items.REDSTONE_BLOCK));
        check(TraitLevels.of(upgraded).points(ToolModifiers.Upgrade.HASTE) == nativePoints + blockPoints
            && ToolModifiers.of(upgraded).points(ToolModifiers.Upgrade.HASTE) == blockPoints
            && ToolModifiers.of(upgraded).used() == ToolModifiers.Upgrade.HASTE.slots(blockPoints), "inherent and installed traits did not combine");
        var stone = net.minecraft.world.level.block.Blocks.STONE.defaultBlockState();
        check(upgraded.getDestroySpeed(stone) > pick.getDestroySpeed(stone), "merged haste did not affect mining");
        ToolStacks.applyComposition(upgraded, new ToolComposition(Material.IRON, Material.WOOD, Material.WOOD));
        check(TraitLevels.of(upgraded).points(ToolModifiers.Upgrade.HASTE) == blockPoints
            && TraitLevels.of(upgraded).rank("diamond") == 0, "removed part retained its traits");
        var helmet = ModItems.FORGED_HELMET.get().getDefaultInstance();
        helmet.set(ModDataComponents.COMPOSITION.get(), base);
        check(TraitLevels.of(helmet).rank("night_vision") == 1 && TraitLevels.of(helmet).rank("haste") == 0,
            "armor trait applicability");
        System.out.println("UPGRADE_TRAITS_CHECK_PASSED");
    }

    private static void checkModifiers(ServerLevel level, Player player) {
        checkUpgradeTraits(level);
        var base = new ToolComposition(Material.IRON, Material.WOOD, Material.WOOD);
        var plain = ToolStacks.createTool(base, ToolType.PICKAXE);
        var dropped = new ItemEntity(level, player.getX(), player.getY(), player.getZ(), plain.copy());
        check(dropped.fireImmune() && !dropped.hurtServer(level, level.damageSources().cactus(), 10F),
            "ordinary damage destroyed a dropped modular tool");
        dropped.makeFakeItem();
        dropped.tick();
        check(dropped.isAlive(), "a dropped modular tool expired");
        dropped.discard();
        int baseDurability = plain.getMaxDamage();
        float baseSpeed = plain.getDestroySpeed(net.minecraft.world.level.block.Blocks.STONE.defaultBlockState());
        plain.setDamageValue(23);
        var station = new community.masterforge.station.ToolStationMenu(12, player.getInventory());
        station.getSlot(0).set(plain);
        station.getSlot(1).set(new ItemStack(Items.DIAMOND, 3));
        var preview = station.getSlot(station.inputCount()).getItem();
        check(preview.getMaxDamage() == plain.getMaxDamage() + 2500 && preview.getDamageValue() == 23,
            "diamond preview durability");
        check(!plain.has(ModDataComponents.MODIFIERS.get()), "preview mutated original tool");
        station.clicked(station.inputCount(), 0, ContainerInput.PICKUP, player);
        var upgraded = station.getCarried();
        check(upgraded.getOrDefault(ModDataComponents.MODIFIERS.get(), ToolModifiers.EMPTY).points(ToolModifiers.Upgrade.DIAMOND) == modifierPoints(ToolModifiers.Upgrade.DIAMOND, Items.DIAMOND)
            && station.getSlot(0).getItem().isEmpty() && station.getSlot(1).getItem().getCount() == 2, "wrong station deduction");
        check(modify(upgraded, new ItemStack(Items.DIAMOND)).isEmpty(), "duplicate diamond accepted");
        check(upgraded.isCorrectToolForDrops(net.minecraft.world.level.block.Blocks.OBSIDIAN.defaultBlockState()),
            "diamond did not promote iron mining level");
        var emerald = modify(upgraded, new ItemStack(Items.EMERALD));
        check(emerald.getMaxDamage() == baseDurability + 2500 + (baseDurability / 5 / 2) * 5, "emerald bonus included diamond");
        var haste = modify(emerald, new ItemStack(Items.REDSTONE_BLOCK, 64));
        var hasteRule = ToolModifiers.Upgrade.HASTE;
        int blockPoints = modifierPoints(hasteRule, Items.REDSTONE_BLOCK);
        int dustPoints = modifierPoints(hasteRule, Items.REDSTONE);
        int limit = hasteRule.perLevel();
        check(ToolModifiers.of(haste).points(hasteRule) == blockPoints
            && ToolModifiers.of(haste).used() == ToolModifiers.of(emerald).used() + hasteRule.slots(blockPoints),
            "redstone block or slots");
        int progress = blockPoints;
        while(progress <= limit - dustPoints) {
            haste = modify(haste, new ItemStack(Items.REDSTONE));
            progress += dustPoints;
        }
        check(ToolModifiers.of(haste).points(hasteRule) == progress && modify(haste, new ItemStack(Items.REDSTONE)).isEmpty(),
            "failed haste slot boundary");
        check(modify(haste, new ItemStack(Items.QUARTZ)).isEmpty(), "allowed a fourth modifier");
        check(haste.getDestroySpeed(net.minecraft.world.level.block.Blocks.STONE.defaultBlockState())
            > baseSpeed, "haste had no mining effect");

        var reinforced = ToolStacks.createTool(new ToolComposition(Material.PAPER, Material.WOOD, Material.WOOD), ToolType.PICKAXE);
        var reinforcement = ToolModifiers.Upgrade.REINFORCED;
        int stepPoints = modifierPoints(reinforcement, ModItems.REINFORCEMENT.get());
        int applications = reinforcement.maximum() / stepPoints;
        for(int n = 0; n < applications; n++) reinforced = modify(reinforced, new ItemStack(ModItems.REINFORCEMENT.get()));
        check(ToolModifiers.of(reinforced).points(ToolModifiers.Upgrade.REINFORCED) == applications * stepPoints, "paper head did not grant two slots");
        check(community.masterforge.tool.PartReplacement.assemble(CraftingInput.of(2, 1,
            List.of(reinforced, ModParts.part(Material.IRON, Kind.HEAD)))).isEmpty(), "replacement invalidated modifier slots");
        var extremeDefinition = community.masterforge.tool.PackMaterial.resolve(level.registryAccess(),
            Identifier.parse("masterforge_test:extreme_armor"));
        var extremeMaterial = Material.fromPack(Identifier.parse("masterforge_test:extreme_armor"), extremeDefinition.value());
        var extremeComposition = new ToolComposition(extremeMaterial, extremeMaterial, extremeMaterial)
            .withFourth(extremeMaterial);
        var extremeTool = ToolStacks.createTool(extremeComposition, ToolType.LUMBERAXE);
        var upgradedExtremeTool = ToolModifiers.assemble(CraftingInput.of(2, 1,
            List.of(extremeTool, Items.EMERALD.getDefaultInstance())));
        int extremeBase = ToolType.LUMBERAXE.durability(extremeComposition);
        int expectedExtreme = (int) Math.min(Integer.MAX_VALUE, 5L * (extremeBase + extremeBase / 2L));
        check(upgradedExtremeTool.getMaxDamage() == expectedExtreme,
            "high-durability data pack tool did not bound durability after upgrade");
        var extremeParts = List.of(ModParts.part(extremeMaterial, Kind.CHESTPLATE_CORE),
            ModParts.part(extremeMaterial, Kind.ARMOR_PLATING), ModParts.part(extremeMaterial, Kind.ARMOR_TRIM));
        var extremeArmor = community.masterforge.tool.ModularArmor.assembleAtStation(CraftingInput.of(3, 1, extremeParts), 1);
        check(extremeArmor.getMaxDamage() == Integer.MAX_VALUE, "valid datapack armor durability overflowed");
        extremeArmor.setDamageValue(Integer.MAX_VALUE / 2);
        extremeArmor.set(DataComponents.REPAIR_COST, 7);
        extremeArmor.set(DataComponents.CUSTOM_NAME, net.minecraft.network.chat.Component.literal("Reforge"));
        var reforged = community.masterforge.tool.ModularArmor.assemble(CraftingInput.of(4, 1,
            List.of(extremeArmor, extremeParts.get(0), extremeParts.get(1), extremeParts.get(2))));
        check(reforged.getMaxDamage() == Integer.MAX_VALUE && reforged.getDamageValue() == extremeArmor.getDamageValue(),
            "high-durability armor reforge lost wear");
        check(reforged.getOrDefault(DataComponents.REPAIR_COST, 0) == 7
            && reforged.getHoverName().getString().equals("Reforge"), "Reforging dropped non-material components");
        var helmet = ModularArmor.assembleAtStation(armorInput(0), 0);
        var armorStation = new community.masterforge.station.ToolStationMenu(13, player.getInventory());
        armorStation.getSlot(0).set(helmet.copy());
        armorStation.getSlot(1).set(Items.SLIME_BALL.getDefaultInstance());
        armorStation.clicked(armorStation.inputCount(), 0, ContainerInput.PICKUP, player);
        var shieldedArmor = armorStation.getCarried();
        check(shieldedArmor.getOrDefault(ModDataComponents.OVERSLIME.get(), 0) == 10
            && armorStation.getSlot(1).getItem().isEmpty(), "armor overslime charging failed");
        shieldedArmor.hurtAndBreak(12, level, (net.minecraft.world.entity.LivingEntity) null, unused -> {});
        check(shieldedArmor.getDamageValue() == 2 && !shieldedArmor.has(ModDataComponents.OVERSLIME.get()),
            "armor overslime did not absorb wear before durability");

        var vision = community.masterforge.tool.ModularArmor.applyArmorUpgrade(CraftingInput.of(2, 1,
            List.of(helmet, Items.GOLDEN_CARROT.getDefaultInstance())));
        check(ToolModifiers.of(vision).points(ToolModifiers.Upgrade.NIGHT_VISION)
            == modifierPoints(ToolModifiers.Upgrade.NIGHT_VISION, Items.GOLDEN_CARROT)
            && ToolModifiers.of(vision).used() == 0, "night vision did not use a separate ability slot");
        var boots = ModularArmor.assembleAtStation(armorInput(3), 3);
        var highStep = community.masterforge.tool.ModularArmor.applyArmorUpgrade(CraftingInput.of(2, 1,
            List.of(boots, Items.RABBIT_FOOT.getDefaultInstance())));
        var cushioned = community.masterforge.tool.ModularArmor.applyArmorUpgrade(CraftingInput.of(2, 1,
            List.of(highStep, Items.FEATHER.getDefaultInstance())));
        var bootAttributes = cushioned.get(DataComponents.ATTRIBUTE_MODIFIERS);
        check(bootAttributes.compute(Attributes.STEP_HEIGHT, 0, EquipmentSlot.FEET) == 0.5
            && bootAttributes.compute(Attributes.SAFE_FALL_DISTANCE, 0, EquipmentSlot.FEET) == 1,
            "equipped boot modifiers did not retain both budgets and attributes");
        var frost = community.masterforge.tool.ModularArmor.applyArmorUpgrade(CraftingInput.of(2, 1,
            List.of(cushioned, Items.PACKED_ICE.getDefaultInstance())));
        var enchants = level.registryAccess().lookupOrThrow(Registries.ENCHANTMENT);
        var frostWalker = enchants.getOrThrow(net.minecraft.world.item.enchantment.Enchantments.FROST_WALKER);
        check(frost.getAllEnchantments(enchants).getLevel(frostWalker) == 1, "frost walker did not participate in vanilla enchantment hooks");
        frost.set(ModDataComponents.BROKEN.get(), true);
        check(frost.getAllEnchantments(enchants).getLevel(frostWalker) == 0, "broken boots kept frost walker");

        var netherite = community.masterforge.tool.ModularArmor.applyArmorUpgrade(CraftingInput.of(3, 1,
            List.of(helmet, Items.NETHERITE_UPGRADE_SMITHING_TEMPLATE.getDefaultInstance(), Items.NETHERITE_INGOT.getDefaultInstance())));
        check(ToolModifiers.of(netherite).points(ToolModifiers.Upgrade.NETHERITE)
            == modifierPoints(ToolModifiers.Upgrade.NETHERITE, Items.NETHERITE_UPGRADE_SMITHING_TEMPLATE, Items.NETHERITE_INGOT)
            && netherite.getMaxDamage() > helmet.getMaxDamage(), "netherite recipe did not improve armor durability");

        var chestplate = ModularArmor.assembleAtStation(armorInput(1), 1);
        var fireproof = community.masterforge.tool.ModularArmor.applyArmorUpgrade(CraftingInput.of(2, 1,
            List.of(chestplate, Items.BLAZE_POWDER.getDefaultInstance())));
        var wearer = EntityTypes.ZOMBIE.create(level, EntitySpawnReason.COMMAND);
        wearer.setItemSlot(EquipmentSlot.CHEST, fireproof);
        var fireDamage = new net.neoforged.neoforge.event.entity.living.LivingDamageEvent.Pre(wearer,
            new net.neoforged.neoforge.common.damagesource.DamageContainer(level.damageSources().onFire(), 10));
        community.masterforge.tool.MaterialTraits.protectWithArmor(fireDamage);
        check(Math.abs(fireDamage.getNewDamage() - 9.2F) < 0.001F, "fire protection did not match incoming damage");
        var genericDamage = new net.neoforged.neoforge.event.entity.living.LivingDamageEvent.Pre(wearer,
            new net.neoforged.neoforge.common.damagesource.DamageContainer(level.damageSources().generic(), 10));
        community.masterforge.tool.MaterialTraits.protectWithArmor(genericDamage);
        check(genericDamage.getNewDamage() == 10, "fire protection reduced unrelated damage");

        var orb = new net.minecraft.world.entity.ExperienceOrb(level, player.getX() + 1.4, player.getY(), player.getZ(), 1);
        orb.setDeltaMovement(net.minecraft.world.phys.Vec3.ZERO);
        level.addFreshEntity(orb);
        new community.masterforge.tool.MagneticEffect().applyEffectTick(level, player, 0);
        check(orb.getDeltaMovement().x < 0, "magnetic effect did not attract an experience orb");
        orb.discard();

        var hammer = ToolStacks.createTool(new ToolComposition(Material.IRON, Material.WOOD, Material.PAPER)
            .withFourth(Material.PAPER), ToolType.HAMMER);
        for(int n = 0; n < applications; n++) hammer = modify(hammer, new ItemStack(ModItems.REINFORCEMENT.get()));
        check(!hammer.isEmpty() && ToolModifiers.of(hammer).used() == reinforcement.slots(applications * stepPoints)
            && modify(hammer, new ItemStack(Items.DIAMOND)).isEmpty(), "two paper heads must share Writable II");
        var sword = ToolStacks.createTool(base, ToolType.SWORD);
        var sharp = modify(sword, new ItemStack(Items.QUARTZ_BLOCK));
        check(ToolModifiers.of(sharp).points(ToolModifiers.Upgrade.SHARPNESS) == modifierPoints(ToolModifiers.Upgrade.SHARPNESS, Items.QUARTZ_BLOCK) && TraitLevels.of(sharp).attack(5F) > 5F, "quartz upgrade");
        var restored = ItemStack.CODEC.parse(level.registryAccess().createSerializationContext(com.mojang.serialization.JsonOps.INSTANCE),
            ItemStack.CODEC.encodeStart(level.registryAccess().createSerializationContext(com.mojang.serialization.JsonOps.INSTANCE),
                reinforced).getOrThrow()).getOrThrow();
        check(ToolModifiers.of(restored).equals(ToolModifiers.of(reinforced)), "modifier save/load");
        int damage = reinforced.getDamageValue();
        reinforced.hurtAndBreak(10, level, player, unused -> {});
        check(reinforced.getDamageValue() == damage && !reinforced.getOrDefault(ModDataComponents.BROKEN.get(), false),
            "unbreakable tool took damage");
        System.out.println("MODIFIER_CHECK_PASSED: station, slot levels, upgraded stats, persistence and unbreakable");
    }

    private static ItemStack modify(ItemStack tool, ItemStack ingredient) {
        return ToolModifiers.assemble(CraftingInput.of(2, 1, List.of(tool, ingredient)));
    }

    private static void check(boolean condition, String message) {
        if(!condition) throw new AssertionError(message);
    }
}
