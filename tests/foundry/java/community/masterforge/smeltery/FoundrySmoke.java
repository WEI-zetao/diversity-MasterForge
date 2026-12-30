package community.masterforge.smeltery;

import community.masterforge.registry.ModFluids.Metal;
import com.mojang.serialization.MapCodec;
import community.masterforge.registry.ModBlocks;
import community.masterforge.registry.ModDataComponents;
import community.masterforge.registry.ModFluids;
import net.minecraft.world.level.material.Fluids;
import community.masterforge.registry.ModItems;
import community.masterforge.registry.ModParts;
import community.masterforge.tool.Material;
import community.masterforge.tool.ModularBow;
import community.masterforge.tool.ToolModifiers.Upgrade;
import community.masterforge.tool.ToolModifiers;
import community.masterforge.tool.ToolStacks;
import community.masterforge.tool.ToolType;
import community.masterforge.tool.AssemblyRecipe;
import community.masterforge.tool.ToolPartItem.Kind;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.*;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.arrow.AbstractArrow;
import net.minecraft.world.inventory.ContainerLevelAccess;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.crafting.CraftingInput;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.RegisterGameTestsEvent;
import net.neoforged.neoforge.transfer.ResourceHandler;
import net.neoforged.neoforge.transfer.fluid.FluidResource;
import net.neoforged.neoforge.transfer.transaction.Transaction;

@EventBusSubscriber(modid = "masterforge")
public final class FoundrySmoke {
    private static final net.neoforged.neoforge.transfer.fluid.FluidStacksResourceHandler PORTABLE =
        new net.neoforged.neoforge.transfer.fluid.FluidStacksResourceHandler(1, 8000);

    @SubscribeEvent
    public static void registerContainer(net.neoforged.neoforge.capabilities.RegisterCapabilitiesEvent event) {
        event.registerItem(net.neoforged.neoforge.capabilities.Capabilities.Fluid.ITEM, (stack, access) -> PORTABLE, Items.PAPER);
    }

    @SubscribeEvent
    public static void register(RegisterGameTestsEvent event) {
        if(!net.neoforged.neoforge.server.loading.ServerModLoader.isGameTestServer()) return;
        var env = event.registerEnvironment(id("foundry_smoke"));
        event.registerTest(id("foundry_smoke"), new GameTestInstance(new TestData<>(env, id("foundry_smoke"), 120, 0, true)) {
            @Override public void run(GameTestHelper helper) { test(helper); }
            @Override public MapCodec<? extends GameTestInstance> codec() { return FunctionGameTestInstance.CODEC; }
            @Override protected net.minecraft.network.chat.MutableComponent typeDescription() {
                return Component.literal("Foundry integration");
            }
        });
    }

    private static Identifier id(String path) {
        return Identifier.fromNamespaceAndPath("masterforge", path);
    }

    private static void plant(GameTestHelper helper, BlockPos controller, BlockPos tank, BlockPos drain) {
        var bricks = ModBlocks.SEARED_BRICKS.get().defaultBlockState();
        var level = helper.getLevel();
        for (int x = 1; x <= 8; x++) {
            for (int z = 1; z <= 8; z++) {
                level.setBlock(helper.absolutePos(new BlockPos(x, 1, z)), bricks, 2);
                if (x == 1 || x == 8 || z == 1 || z == 8)
                    level.setBlock(helper.absolutePos(new BlockPos(x, 2, z)), bricks, 2);
            }
        }
        level.setBlock(controller, ModBlocks.SMELTERY_CONTROLLER.get().defaultBlockState()
            .setValue(BlockStateProperties.HORIZONTAL_FACING, Direction.NORTH), 2);
        level.setBlock(tank, ModBlocks.SEARED_TANK.get().defaultBlockState(), 2);
        level.setBlock(drain, ModBlocks.SMELTERY_DRAIN.get().defaultBlockState(), 2);
    }

    private static void insert(GameTestHelper helper, ResourceHandler<FluidResource> handler, Metal fluid, int amount) {
        try (var tx = Transaction.openRoot()) {
            helper.assertValueEqual(handler.insert(fluid.ordinal() < handler.size() ? fluid.ordinal() : 0,
                ModFluids.resource(fluid), amount, tx), amount, "Fluid insertion");
            tx.commit();
        }
    }

    private static void verifyRanged(GameTestHelper helper) {
        var level=helper.getLevel();
        var player=helper.makeMockServerPlayer(GameType.SURVIVAL);
        player.setPos(net.minecraft.world.phys.Vec3.atCenterOf(helper.absolutePos(new BlockPos(2,2,2))));
        for (boolean vanilla : new boolean[]{false, true}) for (var type : new ToolType[]{ToolType.SHORTBOW, ToolType.CROSSBOW}) {
            boolean crossbow=type==ToolType.CROSSBOW;
            var weapon=ToolStacks.createTool(type.composition(Material.IRON,Material.WOOD,Material.STRING),type);
            var ammoType=ToolType.ARROW;
            var ammo = vanilla ? new ItemStack(net.minecraft.world.item.Items.ARROW, 3) : ToolStacks.createTool(ammoType.composition(Material.IRON,Material.WOOD,Material.FEATHER),ammoType);
            player.setItemInHand(InteractionHand.MAIN_HAND,weapon);
            player.setItemInHand(InteractionHand.OFF_HAND,ammo);
            var bow=(ModularBow)weapon.getItem();
            int duration=bow.getUseDuration(weapon,player);
            helper.assertTrue(!bow.releaseUsing(weapon,level,player,duration),"Zero draw");
            bow.use(level,player,InteractionHand.MAIN_HAND);
            helper.assertTrue(bow.releaseUsing(weapon,level,player,duration-bow.drawTime(weapon)),type+" release");
            player.stopUsingItem();
            if(crossbow) {
                var charge=net.minecraft.core.component.DataComponents.CHARGED_PROJECTILES;
                helper.assertTrue(weapon.has(charge),"Crossbow loaded");
                bow.use(level,player,InteractionHand.MAIN_HAND);
                helper.assertTrue(!weapon.has(charge),"Crossbow discharged");
            }
            if (vanilla) helper.assertValueEqual(ammo.getCount(), 2, type + " should consume exactly one arrow");
            var shots=level.getEntitiesOfClass(AbstractArrow.class,player.getBoundingBox().inflate(4),s->s.getOwner()==player);
            helper.assertValueEqual(shots.size(),1,type+" projectile count");
            helper.assertTrue(shots.getFirst().getDeltaMovement().length()>.1,type+" launch speed");
            shots.getFirst().discard();
        }
        System.out.println("ARMORY RANGED PASSED");
    }

    private static void verifySword(GameTestHelper helper) {
        var handle = ModParts.part(Material.WOOD, Kind.HANDLE);
        var blade = ModParts.part(Material.IRON, Kind.SMALL_BLADE);
        var second = ModParts.part(Material.BONE, Kind.HANDLE);
        var sword = CraftingInput.of(3, 1, java.util.List.of(handle, blade, second));
        var rapier = CraftingInput.of(3, 1, java.util.List.of(handle, blade, ModParts.part(Material.BONE, Kind.CROSS_GUARD)));
        var recipe = new AssemblyRecipe();
        helper.assertTrue(recipe.assemble(sword).is(ModItems.SWORD.get()), "Two handles produce a sword");
        helper.assertTrue(recipe.assemble(rapier).is(ModItems.RAPIER.get()), "Cross guard produces a rapier");
        helper.assertTrue(AssemblyRecipe.assembleAtStation(rapier, ToolType.SWORD).isEmpty(), "No cross guard on swords");
        var parts = AssemblyRecipe.assembleAtStation(sword, ToolType.SWORD).get(ModDataComponents.COMPOSITION.get());
        helper.assertTrue(parts != null && parts.handle() == Material.WOOD && parts.binding() == Material.BONE
                && parts.head() == Material.IRON, "Sword preserves both handle materials");
        helper.assertTrue(ToolType.KATANA.parts().contains(Kind.CROSS_GUARD), "Katana keeps its cross guard");
    }

    private static void verifyMetalForms(GameTestHelper helper, SmelteryEntity furnace) {
        var level = helper.getLevel();
        var items = net.minecraft.core.registries.BuiltInRegistries.ITEM;
        for (String path : java.util.List.of("iron_plate", "iron_gear", "gold_plate", "gold_gear",
                "copper_plate", "copper_gear", "dried_brick", "molten_mud_bucket")) {
            helper.assertTrue(!items.containsKey(Identifier.parse("masterforge:" + path)), "Removed item " + path);
        }
        for (String name : java.util.List.of("molten_mud", "flowing_molten_mud")) {
            var id = Identifier.parse("masterforge:" + name);
            helper.assertTrue(!net.minecraft.core.registries.BuiltInRegistries.FLUID.containsKey(id), "Removed fluid " + name);
        }
        var ingot = ModItems.COBALT_INGOT.get().getDefaultInstance();
        var input = new net.minecraft.world.item.crafting.SingleRecipeInput(ingot);
        var plate = level.recipeAccess().getRecipeFor(net.minecraft.world.item.crafting.RecipeType.STONECUTTING, input, level)
            .orElseThrow().value().assemble(input);
        var empty = ItemStack.EMPTY;
        var grid = CraftingInput.of(3, 3, java.util.List.of(empty, ingot, empty, ingot, empty, ingot, empty, ingot, empty));
        var gear = level.recipeAccess().getRecipeFor(net.minecraft.world.item.crafting.RecipeType.CRAFTING, grid, level)
            .orElseThrow().value().assemble(grid);
        helper.assertTrue(plate.is(items.getValue(Identifier.parse("masterforge:cobalt_plate")))
            && gear.is(items.getValue(Identifier.parse("masterforge:cobalt_gear"))), "Missing cobalt cast templates");
        helper.assertTrue(!furnace.canMelt(new ItemStack(Items.DIRT)), "Dirt should not melt into mud");
    }

    private static void verifyCobaltReload(GameTestHelper helper) {
        var server = helper.getLevel().getServer();
        var repository = server.getPackRepository();
        var original = java.util.List.copyOf(repository.getSelectedIds());
        verifyCobaltSmelting(helper, false);
        var shard = new net.minecraft.world.item.crafting.SingleRecipeInput(ModItems.STEEL_SHARD.get().getDefaultInstance());
        var blasting = net.minecraft.world.item.crafting.RecipeType.BLASTING;
        var level = helper.getLevel();
        boolean hadNuggets = level.recipeAccess().getRecipeFor(blasting, shard, level).isPresent();
        try {
            var dir = java.nio.file.Files.createTempDirectory(java.nio.file.Files.createDirectories(
                server.getWorldPath(net.minecraft.world.level.storage.LevelResource.DATAPACK_DIR)), "cobalt-test-");
            var metadata = java.nio.file.Files.writeString(dir.resolve("pack.mcmeta"), """
                {"pack":{"description":"Cobalt override","min_format":[97,1],"max_format":[121,0]}}
                """);
            var folder = java.nio.file.Files.createDirectories(dir.resolve("data/masterforge/recipe/smelting"));
            var file = java.nio.file.Files.writeString(folder.resolve("cobalt_ingot_from_raw.json"), """
                {"type":"minecraft:smelting","ingredient":"#c:raw_materials/cobalt",
                 "result":{"id":"minecraft:gold_ingot"},"experience":0.2,"cookingtime":200}
                """);
            var nuggetFolder = java.nio.file.Files.createDirectories(dir.resolve("data/c/tags/item/nuggets"));
            var nuggetTag = java.nio.file.Files.writeString(nuggetFolder.resolve("steel.json"), """
                {"replace":true,"values":["minecraft:prismarine_crystals"]}
                """);
            repository.reload();
            var packs = new java.util.ArrayList<>(original);
            packs.add("file/" + dir.getFileName());
            try {
                server.reloadResources(packs).join();
                verifyCobaltSmelting(helper, true);
                var nugget = level.recipeAccess().getRecipeFor(blasting, shard, level).orElseThrow().value().assemble(shard);
                helper.assertTrue(nugget.is(Items.PRISMARINE_CRYSTALS) && nugget.getCount() == 1,
                    "Blasting did not resolve the reloaded steel nugget tag");
            } finally {
                server.reloadResources(original).join();
                java.nio.file.Files.delete(nuggetTag);
                for (var path = nuggetFolder; path.startsWith(dir.resolve("data/c")); path = path.getParent())
                    java.nio.file.Files.delete(path);
                java.nio.file.Files.delete(file);
                java.nio.file.Files.delete(metadata);
                for (var path = folder; path.startsWith(dir); path = path.getParent())
                    java.nio.file.Files.delete(path);
                repository.reload();
            }
            verifyCobaltSmelting(helper, false);
            helper.assertTrue(level.recipeAccess().getRecipeFor(blasting, shard, level).isPresent() == hadNuggets,
                "Steel shard blasting did not return to its original availability");
        } catch (java.io.IOException e) {
            throw new java.io.UncheckedIOException(e);
        }
    }

    private static void verifyCobaltSmelting(GameTestHelper helper, boolean override) {
        var level = helper.getLevel();
        var pos = helper.absolutePos(new BlockPos(1, 2, 1));
        for (boolean raw : new boolean[]{true, false}) {
            var input = raw ? ModItems.RAW_COBALT.get().getDefaultInstance() : ModItems.COBALT_ORE_ITEM.get().getDefaultInstance();
            var recipe = level.recipeAccess().getRecipeFor(net.minecraft.world.item.crafting.RecipeType.SMELTING,
                new net.minecraft.world.item.crafting.SingleRecipeInput(input), level).orElseThrow();
            var expected = id("smelting/cobalt_ingot_from_" + (raw ? "raw" : "ore"));
            helper.assertValueEqual(recipe.id().identifier(), expected, "Cobalt smelting ID");
            int cookingTime = recipe.value().cookingTime();
            int outputCount = recipe.value().assemble(new net.minecraft.world.item.crafting.SingleRecipeInput(input)).getCount();
            level.setBlockAndUpdate(pos, net.minecraft.world.level.block.Blocks.FURNACE.defaultBlockState());
            var furnace = (net.minecraft.world.level.block.entity.AbstractFurnaceBlockEntity) level.getBlockEntity(pos);
            furnace.setItem(0, input);
            furnace.setItem(1, Items.COAL.getDefaultInstance());
            for (int i = 0; i < cookingTime; i++)
                net.minecraft.world.level.block.entity.AbstractFurnaceBlockEntity.serverTick(level, pos, level.getBlockState(pos), furnace);
            var output = raw && override ? Items.GOLD_INGOT : ModItems.COBALT_INGOT.get();
            helper.assertTrue(furnace.getItem(0).isEmpty() && furnace.getItem(2).is(output)
                && furnace.getItem(2).getCount() == outputCount, "Furnace failed for " + expected);
            furnace.clearContent();
            level.removeBlock(pos, false);
            System.out.println("COBALT SMELTING PASSED " + expected + " -> " + output);
        }
    }

    private static void verifyWorkshop(GameTestHelper helper) {
        var player=helper.makeMockServerPlayer(GameType.SURVIVAL);
        var registry=helper.getLevel().registryAccess();
        var level=helper.getLevel();
        var grid=CraftingInput.of(2,1,java.util.List.of(new ItemStack(Items.BOOK),new ItemStack(ModItems.GROUT.get())));
        var book=level.recipeAccess().getRecipeFor(net.minecraft.world.item.crafting.RecipeType.CRAFTING,grid,level)
            .orElseThrow().value().assemble(grid);
        helper.assertTrue(book.is(ModItems.WORKSHOP_GUIDE.get()), "Recipe must produce masterforge:workshop_guide");
        helper.assertTrue(ItemStack.isSameItemSameComponents(book,
            net.aquiferic.diversitycore.api.datapack.DatapackCatalog.createBookStack(ModItems.WORKSHOP_BOOK)),
            "Core must resolve the dedicated workshop guide");
        helper.assertTrue(ItemStack.isSameItemSameComponents(book,ModItems.workshopGuide()),"Crafted and issued guides differ");
        helper.assertTrue(net.aquiferic.diversitycore.api.datapack.DatapackCatalog.bookId(book)
            .filter(ModItems.WORKSHOP_BOOK::equals).isPresent(),"Expected native guidebook");
        var definition = net.aquiferic.diversitycore.api.datapack.DatapackCatalog
            .book(level.getServer(), ModItems.WORKSHOP_BOOK).orElseThrow();
        helper.assertValueEqual(definition.icon(), ModItems.WORKSHOP_GUIDE.getId(), "Workshop icon");
        helper.assertTrue(definition.accent() == 0x896315 && definition.theme().headingColor().orElseThrow() == 0x735011,
            "Workshop guide must load its dark gold stylesheet");
        var previews = definition.chapters().stream().flatMap(chapter -> chapter.entries().stream())
                .flatMap(entry -> entry.pages().stream()).flatMap(page -> page.elements().stream())
                .flatMap(element -> element.structure().stream()).toList();
        helper.assertValueEqual(previews.size(), 3, "Workshop structure previews");
        helper.assertValueEqual(previews.stream().filter(p -> p.width() == 5 && p.depth() == 5 && p.height() == 2).count(),
                1L, "Open smeltery preview");
        helper.assertValueEqual(previews.stream().filter(p -> p.width() == 3 && p.depth() == 3 && p.height() == 3).count(),
                2L, "Closed furnace and tank previews");
        System.out.println("WORKSHOP GUIDE PASSED");
        var granite=community.masterforge.tool.PackMaterial.find(registry,new ItemStack(Items.GRANITE)).orElseThrow();
        var blackstone=community.masterforge.tool.PackMaterial.find(registry,new ItemStack(Items.BLACKSTONE)).orElseThrow();
        helper.assertTrue(granite.key().equals(blackstone.key()) && granite.value().allTraits().count()==2,"Scrap stone grouping");
        helper.assertTrue(community.masterforge.tool.PackMaterial.find(registry,new ItemStack(Items.HEART_OF_THE_SEA)).isEmpty(),"Heart must be upgrade only");
        var pos=new BlockPos(1,1,1);
        helper.setBlock(pos,ModBlocks.STENCIL_TABLE.get());
        var access=net.minecraft.world.inventory.ContainerLevelAccess.create(helper.getLevel(),helper.absolutePos(pos));
        var menu=new community.masterforge.parts.PartTableMenu(1,player.getInventory(),access,true);
        menu.getSlot(0).set(new ItemStack(ModItems.BLANK_PATTERN.get(),28));
        menu.removed(player);
        var again=new community.masterforge.parts.PartTableMenu(2,player.getInventory(),access,true);
        helper.assertTrue(again.getSlot(0).getItem().getCount()==28,"Stencil storage on reopen");
        again.getSlot(0).set(ItemStack.EMPTY);
        again.removed(player);
        helper.setBlock(pos,net.minecraft.world.level.block.Blocks.AIR);
        var tool=ToolStacks.createTool(ToolType.PICKAXE.composition(Material.IRON,Material.WOOD,Material.IRON),ToolType.PICKAXE);
        int slots = ToolModifiers.capacity(tool.get(ModDataComponents.COMPOSITION.get()));
        int beheading = Upgrade.BEHEADING.recipe().fullPoints(slots);
        tool.set(ModDataComponents.MODIFIERS.get(), new ToolModifiers(java.util.Map.of(
            Upgrade.BEHEADING, beheading, Upgrade.SILKTOUCH, Upgrade.SILKTOUCH.maximum())));
        java.util.function.BiFunction<ItemStack,net.minecraft.world.item.Item,CraftingInput> input =
            (item,mat)->CraftingInput.of(2,1,java.util.List.of(item,new ItemStack(mat)));
        var errors=new java.util.ArrayList<net.minecraft.network.chat.Component>();
        helper.assertTrue(ToolModifiers.assemble(input.apply(tool,Items.DIAMOND),errors::add).isEmpty() && errors.size()==1,"Missing upgrade warning");
        helper.assertTrue(ToolModifiers.assemble(input.apply(tool,Items.HEART_OF_THE_SEA),errors::add).isEmpty() && errors.size()==2,"Missing ability warning");
        for(var item : java.util.List.of(Items.ECHO_SHARD,Items.DIAMOND,Items.DRAGON_BREATH,Items.HEART_OF_THE_SEA)) {
            tool=ToolModifiers.assemble(input.apply(tool,item));
            helper.assertTrue(!tool.isEmpty(),"Cannot upgrade with "+item);
        }
        helper.assertTrue(ToolModifiers.of(tool).points(Upgrade.OCEAN) == community.masterforge.tool.ModifierValues.modifierPoints(Upgrade.OCEAN, Items.HEART_OF_THE_SEA),"Ocean ability");
    }

    private static void verifyProtection(GameTestHelper helper) {
        var level = helper.getLevel();
        var player = helper.makeMockServerPlayer(GameType.SURVIVAL);
        var ops = level.registryAccess().createSerializationContext(com.mojang.serialization.JsonOps.INSTANCE);
        var json = com.google.gson.JsonParser.parseString("""
            {"ingredient":"minecraft:iron_ingot","base":"iron","color":0,"head_durability":100,"speed":4,"attack":2,
             "traits":[{"id":"masterforge:guard_always","parts":["all"],"level":10},
                       {"id":"masterforge:guard_always","parts":["head"],"level":5},
                       {"id":"masterforge:guard_melee","parts":["all"],"level":15}]}
            """);
        var material = Material.fromPack(net.minecraft.resources.Identifier.parse("masterforge:guard_test"),
            community.masterforge.tool.PackMaterial.CODEC.parse(ops, json).getOrThrow());
        var parts = new community.masterforge.tool.ToolComposition(material, material, material);
        var pick = ToolStacks.createTool(parts, ToolType.PICKAXE);
        player.setItemInHand(InteractionHand.MAIN_HAND, pick);
        var helmet = new ItemStack(ModItems.FORGED_HELMET.get());
        helmet.set(ModDataComponents.COMPOSITION.get(), parts);
        for (int i = 0; i < 2; i++) {
            var source = level.damageSources().playerAttack(player);
            var event = new net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent(player,
                new net.neoforged.neoforge.common.damagesource.DamageContainer(source, 100F));
            community.masterforge.tool.MaterialTraits.onMeleeDamage(event);
            // The head overrides guard_always: 5 + 10 + 10, plus 3 * 15 melee protection.
            helper.assertTrue(Math.abs(event.getAmount() - (i == 0 ? 30F : 20F)) < .001F,
                "Combined protection or 80% cap failed: " + event.getAmount());
            player.setItemSlot(net.minecraft.world.entity.EquipmentSlot.HEAD, helmet);
        }
    }

    private static void verifyRoseGold(GameTestHelper helper) {
        var level = helper.getLevel();
        var player = helper.makeMockServerPlayer(GameType.SURVIVAL);
        var mend = new community.masterforge.tool.PackTrait(net.minecraft.resources.Identifier.parse("masterforge:xp_mend"),
            java.util.List.of(net.minecraft.resources.Identifier.parse("masterforge:all")), 5);
        helper.assertTrue(mend.level() == 1, "Mending must cap at level one");
        var rose = Metal.ROSE_GOLD.toolMaterial(level.registryAccess());
        var pick = ToolStacks.createTool(ToolType.PICKAXE.composition(rose, rose, rose), ToolType.PICKAXE);
        player.setItemInHand(InteractionHand.MAIN_HAND, pick);
        player.setOnGround(true);
        var stone = net.minecraft.world.level.block.Blocks.STONE.defaultBlockState();
        float bonus = player.getDestroySpeed(stone) - pick.getDestroySpeed(stone);
        helper.assertTrue(Math.abs(bonus - 8F) < .001F, "Rose gold Efficiency III bonus was " + bonus);
        var ingredients = new java.util.ArrayList<ItemStack>();
        ingredients.add(pick);
        ingredients.add(ModParts.part(rose, Kind.HANDLE));
        community.masterforge.tool.Embossment.ingredients().forEach(i -> ingredients.add(new ItemStack(i)));
        var embossed = community.masterforge.tool.Embossment.assemble(CraftingInput.of(6, 1, ingredients));
        helper.assertTrue(!embossed.isEmpty(), "Rose gold embossment failed");
        player.setItemInHand(InteractionHand.MAIN_HAND, embossed);
        float embossedBonus = player.getDestroySpeed(stone) - embossed.getDestroySpeed(stone);
        helper.assertTrue(Math.abs(embossedBonus - 13.6F) < .001F, "Expected embossed Efficiency IV, got " + embossedBonus);
        player.setItemInHand(InteractionHand.MAIN_HAND, pick);
        var head = net.minecraft.world.entity.EquipmentSlot.HEAD;
        var helmet = new ItemStack(ModItems.FORGED_HELMET.get());
        helmet.set(ModDataComponents.COMPOSITION.get(), new community.masterforge.tool.ToolComposition(rose, rose, Material.IRON));
        player.setItemSlot(head, helmet);
        float wornBonus = player.getDestroySpeed(stone) - pick.getDestroySpeed(stone);
        helper.assertTrue(Math.abs(wornBonus - 20.8F) < .001F, "Expected combined Efficiency V, got " + wornBonus);
        helmet.set(ModDataComponents.BROKEN.get(), true);
        helper.assertTrue(Math.abs(player.getDestroySpeed(stone) - pick.getDestroySpeed(stone) - 8F) < .001F,
            "Broken armor must not grant levels");
        var cobaltPick = ToolStacks.createTool(ToolType.PICKAXE.composition(Material.IRON, Material.COBALT, Material.COBALT), ToolType.PICKAXE);
        player.setItemInHand(InteractionHand.MAIN_HAND, cobaltPick);
        helmet.remove(ModDataComponents.BROKEN.get());
        helmet.set(ModDataComponents.COMPOSITION.get(), new community.masterforge.tool.ToolComposition(Material.IRON, Material.COBALT, Material.IRON));
        helper.assertTrue(Math.abs(player.getDestroySpeed(stone) / cobaltPick.getDestroySpeed(stone) - 1.3F) < .001F,
            "Lightweight must add two pick parts and one armor part");
        double speedBonus = java.util.stream.Stream.of(cobaltPick, helmet)
            .flatMap(stack -> stack.getAttributeModifiers().modifiers().stream())
            .filter(entry -> entry.attribute().equals(net.minecraft.world.entity.ai.attributes.Attributes.ATTACK_SPEED)
                && entry.modifier().operation() == net.minecraft.world.entity.ai.attributes.AttributeModifier.Operation.ADD_MULTIPLIED_BASE)
            .mapToDouble(entry -> entry.modifier().amount()).sum();
        helper.assertTrue(Math.abs(speedBonus - .3) < .001, "Lightweight attack speed " + speedBonus);
        var bowStack = ToolStacks.createTool(ToolType.SHORTBOW.composition(Material.IRON, Material.WOOD, Material.STRING), ToolType.SHORTBOW);
        var bow = (ModularBow)bowStack.getItem();
        helper.assertTrue(bow.drawTime(bowStack, player) < bow.drawTime(bowStack), "Armor should shorten draw time");
        player.setItemSlot(head, ItemStack.EMPTY);
        player.setItemInHand(InteractionHand.MAIN_HAND, pick);
        var slot = net.minecraft.world.entity.EquipmentSlot.MAINHAND;
        var item = ToolStacks.toolItem(ToolType.PICKAXE);
        item.inventoryTick(pick, level, player, slot);
        helper.assertTrue(pick.getTagEnchantments().isEmpty() && !pick.has(ModDataComponents.TRAIT_MENDING.get()),
            "Material trait must not grant enchantments");
        var mending = level.registryAccess().lookupOrThrow(net.minecraft.core.registries.Registries.ENCHANTMENT)
            .getOrThrow(net.minecraft.world.item.enchantment.Enchantments.MENDING);
        pick.enchant(mending, 1);
        pick.set(ModDataComponents.TRAIT_MENDING.get(), true);
        item.inventoryTick(pick, level, player, slot);
        helper.assertTrue(pick.getTagEnchantments().isEmpty() && !pick.has(ModDataComponents.TRAIT_MENDING.get()),
            "Legacy trait enchantment was not removed");
        pick.setDamageValue(10);
        player.takeXpDelay = 0;
        new net.minecraft.world.entity.ExperienceOrb(level, 0, 0, 0, 3).playerTouch(player);
        helper.assertTrue(pick.getDamageValue() == 4, "Three XP should repair six durability");
        int before = player.totalExperience;
        player.takeXpDelay = 0;
        var orb = new net.minecraft.world.entity.ExperienceOrb(level, 0, 0, 0, 3);
        orb.playerTouch(player);
        helper.assertTrue(pick.getDamageValue() == 0 && player.totalExperience == before + 1 && orb.getValue() == 3,
            "Incorrect repair remainder or mutated orb value");
        ToolStacks.applyComposition(pick, ToolType.PICKAXE.composition(Material.IRON, Material.WOOD, Material.IRON));
        item.inventoryTick(pick, level, player, slot);
        pick.setDamageValue(6);
        player.takeXpDelay = 0;
        new net.minecraft.world.entity.ExperienceOrb(level, 0, 0, 0, 2).playerTouch(player);
        helper.assertTrue(pick.getDamageValue() == 6, "Trait mending survived part replacement");
        pick.enchant(mending, 1);
        item.inventoryTick(pick, level, player, slot);
        helper.assertTrue(pick.getTagEnchantments().getLevel(mending) == 1, "Removed player-applied Mending");
    }

    private static void verifyMelting(GameTestHelper helper, Metal output, net.minecraft.world.item.Item... items) {
        for(var item : items) {
            var result = RecipeValues.melting(helper.getLevel(), item.getDefaultInstance()).result();
            helper.assertTrue(result.fluid().value() == ModFluids.source(output) && result.amount() > 0,
                "Wrong melting result for " + item);
        }
    }

    private static void verifyAlloy(GameTestHelper helper, SmelteryEntity furnace, Metal output, Metal... inputs) {
        var recipe = RecipeValues.alloy(helper.getLevel(), output, inputs);
        for(var input : inputs) insert(helper, furnace.liquids(), input, RecipeValues.amount(recipe, input));
        helper.assertTrue(furnace.alloy() && furnace.drainVolume(output, recipe.result().amount())
            && furnace.totalMb() == 0, "Wrong alloy ratio: " + output);
    }

    private static void test(GameTestHelper helper) {
        for (var metal : Metal.values()) {
            var fluid = community.masterforge.registry.ModFluids.source(metal);
            if (metal == Metal.WATER || metal == Metal.LAVA || metal == Metal.MILK) continue;
            var contents = net.neoforged.neoforge.transfer.fluid.FluidUtil.getFirstStackContained(new ItemStack(fluid.getBucket()));
            helper.assertTrue(!contents.isEmpty() && contents.getFluid() == fluid, "Wrong bucket fluid for " + metal);
        }
        verifyProtection(helper);
        verifyRoseGold(helper);
        CapacitorCheck.run(helper.getLevel());
        verifyCobaltReload(helper);
        verifyWorkshop(helper);
        verifySword(helper);
        // Three-part sword with distinct handle materials and no fourth component.
        var oldSword=com.google.gson.JsonParser.parseString("""
            {"id":"masterforge:sword","count":1,"components":{"masterforge:composition":{
              "head":"iron","handle":"wood","binding":"bronze"}}}
            """);
        var ops=helper.getLevel().registryAccess().createSerializationContext(com.mojang.serialization.JsonOps.INSTANCE);
        var decoded=ItemStack.CODEC.parse(ops,oldSword).getOrThrow();
        var parts=decoded.get(ModDataComponents.COMPOSITION.get());
        helper.assertTrue(parts!=null && parts.head()==Material.IRON && parts.handle()==Material.WOOD
                && parts.binding()==Material.BRONZE && parts.fourth().isEmpty(),"Legacy sword composition");
        var encodedSword=ItemStack.CODEC.encodeStart(ops,decoded).getOrThrow();
        helper.assertTrue(ItemStack.isSameItemSameComponents(decoded,ItemStack.CODEC.parse(ops,encodedSword).getOrThrow()),
                "Legacy equipment round trip");
        System.out.println("ARMORY LEGACY STACK PASSED");
        MaterialCheck.run();
        RecipeCodecCheck.run();
        var origin = helper.absolutePos(new BlockPos(1, 6, 1));
        var interior = new FurnaceInterior(helper.getLevel(), origin, 8, 8);
        helper.assertTrue(interior.knownEmpty(helper.getLevel(), origin.getY()), "Empty interior");
        var blocker = origin.offset(7, 0, 7);
        helper.getLevel().setBlock(blocker, net.minecraft.world.level.block.Blocks.GLASS.defaultBlockState(), 2);
        helper.assertTrue(!interior.knownEmpty(helper.getLevel(), origin.getY()), "Last interior cell skipped");
        helper.getLevel().removeBlock(blocker, false);
        helper.assertTrue(interior.knownEmpty(helper.getLevel(), origin.getY()), "Stale interior");
        verifyRanged(helper);
        community.masterforge.station.StationTabCheck.run(helper);
        var level = helper.getLevel();
        var controller = helper.absolutePos(new BlockPos(2, 2, 1));
        var tankPos = helper.absolutePos(new BlockPos(3, 2, 1));
        var drainPos = helper.absolutePos(new BlockPos(4, 2, 1));
        plant(helper, controller, tankPos, drainPos);
        var secondPos = helper.absolutePos(new BlockPos(5, 2, 1));
        level.setBlock(secondPos, ModBlocks.SEARED_TANK.get().defaultBlockState(), 2);
        var secondTank = (SearedTankEntity) level.getBlockEntity(secondPos);
        var furnace = (SmelteryEntity) level.getBlockEntity(controller);
        var tank = (SearedTankEntity) level.getBlockEntity(tankPos);
        var drain = (FoundryDrainEntity) level.getBlockEntity(drainPos);
        furnace.refreshStructure(level, controller);
        var probe = new SmelteryEntity(controller, furnace.getBlockState());
        probe.setLevel(level);
        probe.refreshStructure(level, controller);
        helper.assertValueEqual(SmelteryFuel.find(level.registryAccess(), Fluids.LAVA).temperature(),
            1300, "Exact fluid wins over a matching fuel tag");
        insert(helper, tank.fluids(), Metal.WATER, 74);
        helper.assertValueEqual(probe.availableFuelTemperature(), 0, "Below the custom fuel cost");
        insert(helper, tank.fluids(), Metal.WATER, 1);
        helper.assertTrue(probe.availableFuelTemperature() == 1050 && probe.start(Metal.IRON), "Tagged custom fuel");
        probe.tick();
        helper.assertTrue(tank.amount() == 0 && probe.burnTicks() == 639, "Custom cost and duration");
        var savedHeat = probe.saveWithoutMetadata(level.registryAccess());
        probe.loadWithComponents(net.minecraft.world.level.storage.TagValueInput.create(
            net.minecraft.util.ProblemReporter.DISCARDING, level.registryAccess(), savedHeat));
        helper.assertValueEqual(probe.burnTicks(), 639, "Long custom burn survives reload");
        verifyMetalForms(helper, furnace);
        var pick = new ItemStack(Items.NETHERITE_PICKAXE);
        var ore = ModBlocks.COBALT_ORE.get().defaultBlockState();
        var drops = net.minecraft.world.level.block.Block.getDrops(ore, level, controller, null, null, pick);
        helper.assertTrue(drops.size() == 1 && drops.getFirst().is(ModItems.RAW_COBALT.get()), "Raw cobalt drop");
        pick.enchant(level.registryAccess().lookupOrThrow(net.minecraft.core.registries.Registries.ENCHANTMENT)
            .getOrThrow(net.minecraft.world.item.enchantment.Enchantments.SILK_TOUCH), 1);
        var silkDrops = net.minecraft.world.level.block.Block.getDrops(ore, level, controller, null, null, pick);
        helper.assertTrue(silkDrops.size() == 1 && silkDrops.getFirst().is(ModItems.COBALT_ORE_ITEM.get()), "Silk touch cobalt");
        helper.assertTrue(Metal.ROSE_GOLD.basinVolume() == 810 && Metal.ROSE_GOLD.block() == ModBlocks.ROSE_GOLD_BLOCK.get().asItem(),
            "Rose gold basin output");
        var lookup = level.registryAccess();
        helper.assertValueEqual(MeltingPoint.resolve(lookup, Fluids.FLOWING_WATER), 812, "Tag temperature");
        helper.assertValueEqual(MeltingPoint.resolve(lookup, Fluids.FLOWING_LAVA),
            Fluids.FLOWING_LAVA.getFluidType().getTemperature(), "Unmatched fluid fallback");
        var ironPoint = lookup.lookupOrThrow(MeltingPoint.KEY).listElements().map(holder -> holder.value())
            .filter(point -> point.fluid().right().orElse(null) == ModFluids.source(Metal.IRON)).findFirst().orElseThrow();
        helper.assertValueEqual(MeltingPoint.resolve(lookup, ModFluids.source(Metal.IRON)), ironPoint.temperature(), "Direct fluid beats tag");
        var rod = RecipeValues.melting(level, Items.BLAZE_ROD.getDefaultInstance());
        helper.assertTrue(rod.temperature() >= 0 && rod.requiredTemperature(lookup) == rod.temperature(), "Recipe beats fluid");
        helper.assertValueEqual(Melting.workPerThousand(1300), 1000, "Lava speed");
        helper.assertValueEqual(Melting.workPerThousand(1800), 1500, "Blazing blood speed");
        int previousTicks = 0;
        for(var item : java.util.List.of(Items.IRON_NUGGET, Items.IRON_INGOT, Items.IRON_BLOCK)) {
            var recipe = RecipeValues.melting(level, item.getDefaultInstance());
            int heat = recipe.requiredTemperature(lookup);
            int ticks = recipe.heatingTicks(heat);
            helper.assertTrue(heat == ironPoint.temperature() && ticks > previousTicks, "Iron heating order for " + item);
            previousTicks = ticks;
        }
        verifyMelting(helper, Metal.IRON, Items.IRON_NUGGET, Items.IRON_INGOT, Items.IRON_BLOCK);
        verifyMelting(helper, Metal.ROSE_GOLD, ModItems.ROSE_GOLD_NUGGET.get(), ModItems.ROSE_GOLD_BLOCK_ITEM.get());
        verifyMelting(helper, Metal.COBALT, ModItems.RAW_COBALT.get(), ModItems.RAW_COBALT_BLOCK_ITEM.get());
        verifyMelting(helper, Metal.REDSTONE, Items.REDSTONE, Items.REDSTONE_BLOCK);
        verifyMelting(helper, Metal.DEBRIS, Items.ANCIENT_DEBRIS, Items.NETHERITE_SCRAP);
        verifyMelting(helper, Metal.CLAY, Items.CLAY_BALL, Items.CLAY);
        verifyMelting(helper, Metal.SEARED_STONE, Items.COBBLESTONE);
        verifyMelting(helper, Metal.OBSIDIAN, Items.OBSIDIAN);
        verifyMelting(helper, Metal.EMERALD, Items.EMERALD, Items.EMERALD_ORE, Items.EMERALD_BLOCK);
        helper.assertTrue(Metal.CLAY.ingotCastVolume() == 250 && Metal.SEARED_STONE.ingotCastVolume() == 250
            && Metal.CLAY.basinVolume() == 1000 && Metal.SEARED_STONE.basinVolume() == 1000
            && CastItem.CLAY_VOLUME == 500, "Clay or seared stone casting volume");
        var casts = level.getServer().getRecipeManager().recipeMap().byType(
            community.masterforge.registry.ModRecipes.TABLE_CASTING.type().get());
        for(var item : java.util.List.of(Items.OBSIDIAN, Items.EMERALD, Items.EMERALD_BLOCK,
                ModParts.part(Material.OBSIDIAN, Kind.HEAD).getItem(),
                ModParts.part(Material.OBSIDIAN, Kind.LARGE_PLATE).getItem())) {
            var melt = RecipeValues.melting(level, item.getDefaultInstance());
            helper.assertTrue(casts.stream().anyMatch(holder -> holder.value().output().create().is(item)
                && holder.value().fluid().amount() == melt.result().amount()
                && holder.value().fluid().test(FluidResource.of(melt.result()).toStack(melt.result().amount()))),
                "Casting and remelting disagree for " + item);
        }
        helper.assertTrue(Metal.OBSIDIAN.partVolume(Kind.SHARD) == 250 && Metal.OBSIDIAN.partVolume(Kind.HEAD) == 1000
            && Metal.OBSIDIAN.partVolume(Kind.LARGE_PLATE) == 4000, "Obsidian clay cast volumes");
        var obsidian = RecipeValues.alloy(level, Metal.OBSIDIAN, Metal.WATER, Metal.LAVA);
        int waterCost = RecipeValues.amount(obsidian, Metal.WATER);
        int lavaCost = RecipeValues.amount(obsidian, Metal.LAVA);
        insert(helper, furnace.liquids(), Metal.WATER, waterCost);
        insert(helper, furnace.liquids(), Metal.LAVA, lavaCost);
        Player player = helper.makeMockServerPlayer(GameType.SURVIVAL);
        player.setPos(net.minecraft.world.phys.Vec3.atCenterOf(controller));
        var controls = new SmelteryMenu(2, player.getInventory(), ContainerLevelAccess.create(level, controller), furnace);
        helper.assertTrue(controls.alloyEnabled() && controls.clickMenuButton(player, SmelteryMenu.TOGGLE_ALLOY)
            && !controls.alloyEnabled() && !furnace.alloy() && furnace.amountMb(Metal.WATER) == waterCost
            && furnace.amountMb(Metal.LAVA) == lavaCost, "Disabled alloying preserves both liquids");
        helper.assertTrue(level.getCapability(net.neoforged.neoforge.capabilities.Capabilities.Fluid.BLOCK,
            drainPos, null) == furnace.liquids(), "Unsided drain capability exposes shared tank");
        insert(helper, furnace.liquids(), Metal.IRON, 90);
        int ironId = Metal.IRON.ordinal(), water = Metal.WATER.ordinal(), lava = Metal.LAVA.ordinal();
        controls.reorder(java.util.List.of(ironId, lava, water));
        helper.assertTrue(furnace.selected() == Metal.IRON && controls.layer(0) == Metal.IRON
            && controls.layer(1) == Metal.LAVA && controls.layer(2) == Metal.WATER, "Changed actual drain order");
        for(var invalid : java.util.List.of(java.util.List.of(water, water, ironId), java.util.List.of(water, lava),
            java.util.List.of(water, lava, -1), java.util.List.of(water, lava, Metal.GOLD.ordinal()))) {
            helper.assertTrue(!furnace.reorder(invalid) && furnace.selected() == Metal.IRON, "Invalid fluid permutation");
        }
        var reloaded = new SmelteryEntity(controller, furnace.getBlockState());
        reloaded.loadWithComponents(net.minecraft.world.level.storage.TagValueInput.create(
            net.minecraft.util.ProblemReporter.DISCARDING, level.registryAccess(), furnace.saveWithoutMetadata(level.registryAccess())));
        helper.assertTrue(!reloaded.alloyEnabled(), "Alloy mode survives reload");
        helper.assertTrue(reloaded.layer(0) == Metal.IRON && reloaded.layer(1) == Metal.LAVA
            && reloaded.layer(2) == Metal.WATER, "All fluid layers survive reload");
        helper.assertTrue(furnace.drainVolume(Metal.IRON, 90) && furnace.selected() == Metal.LAVA,
            "Draining the first fluid promotes the next one");
        helper.assertTrue(controls.clickMenuButton(player, SmelteryMenu.TOGGLE_ALLOY) && controls.alloyEnabled(),
            "Re-enable alloying from the controller");
        helper.assertTrue(furnace.alloy() && furnace.drainVolume(Metal.OBSIDIAN, obsidian.result().amount())
            && furnace.totalMb() == 0, "Obsidian alloy ratio");
        boolean withoutInputs = Boolean.getBoolean("masterforge.withoutAlloyInputs");
        helper.assertTrue(Metal.SILVER.hasIngotCast() == !withoutInputs && Metal.ELECTRUM.hasIngotCast() == !withoutInputs,
            "Unexpected alloy input tags");
        helper.assertTrue((Metal.SILVER.toolMaterial(level.registryAccess()) != null) == !withoutInputs
            && Metal.LEAD.toolMaterial(level.registryAccess()) == null, "External metal tags gate material availability");
        if (withoutInputs) {
            helper.assertTrue(level.getServer().getRecipeManager().recipeMap().byType(
                community.masterforge.registry.ModRecipes.ALLOY.type().get()).stream().noneMatch(holder ->
                    holder.value().result().fluid().value() == ModFluids.source(Metal.ENERGIZED_ELECTRUM)),
                "Alloy recipes should be hidden without inputs");
        } else {
            verifyAlloy(helper, furnace, Metal.ENERGIZED_ELECTRUM, Metal.GOLD, Metal.SILVER, Metal.REDSTONE);
            verifyAlloy(helper, furnace, Metal.ENERGIZED_ELECTRUM, Metal.ELECTRUM, Metal.REDSTONE);
        }
        verifyAlloy(helper, furnace, Metal.MANYULLYN, Metal.COBALT, Metal.DEBRIS);

        helper.assertValueEqual(furnace.inputCount(), 36, "6x6 chamber");
        helper.assertTrue(drain.controller() == furnace, "Drain resolves the actual controller");
        helper.assertTrue(FoundryPortBlock.fluidAt(level, drainPos) == furnace.liquids(), "Drain exposes controller liquid");
        var ironInput = net.neoforged.neoforge.transfer.item.ItemResource.of(Items.IRON_INGOT);
        try (var tx = Transaction.openRoot()) {
            helper.assertValueEqual(furnace.items().insert(0, ironInput, 64, tx), 1, "One item per automation slot");
        }
        helper.assertTrue(furnace.displayedInput(0).isEmpty(), "Aborted insertion restores slot");
        int speed = 1000;
        for(int kelvin = 1300; kelvin <= 10000; kelvin++) {
            int next = Melting.workPerThousand(kelvin);
            helper.assertTrue(next >= speed && next <= 3000, "Monotonic bounded heat curve");
            speed = next;
        }
        var copy = new SmelteryEntity(controller, furnace.getBlockState());
        copy.input().setItem(35, new ItemStack(Items.IRON_INGOT, 7));
        var saved = copy.saveWithoutMetadata(level.registryAccess());
        helper.assertValueEqual(saved.getIntArray("occupied_inputs").orElseThrow().length, 1, "Sparse index");
        for (boolean legacy : new boolean[]{false, true}) {
            if (legacy) saved.remove("occupied_inputs");
            var restored = new SmelteryEntity(controller, furnace.getBlockState());
            restored.loadWithComponents(net.minecraft.world.level.storage.TagValueInput.create(
                net.minecraft.util.ProblemReporter.DISCARDING, level.registryAccess(), saved));
            helper.assertValueEqual(restored.input().getItem(35).getCount(), 7, "Preserve queued stacks, legacy=" + legacy);
        }
        var menu = new SmelteryMenu(1, player.getInventory(), ContainerLevelAccess.create(level, controller), furnace);
        furnace.input().setItem(0, new ItemStack(Items.STICK));
        furnace.input().setItem(1, new ItemStack(Items.IRON_INGOT));
        int ironVolume = RecipeValues.melting(level, Items.IRON_INGOT.getDefaultInstance()).result().amount();
        int fill = furnace.capacityMb() - ironVolume + 1;
        insert(helper, furnace.liquids(), Metal.IRON, fill);
        menu.broadcastChanges();
        helper.assertValueEqual(menu.meltingIssue(0), SmelteryMenu.UNMELTABLE, "Invalid queued item");
        helper.assertValueEqual(menu.meltingIssue(1), SmelteryMenu.NO_SPACE, "One mB short of an ingot");
        helper.assertValueEqual(menu.meltingIssue(2), 0, "Empty slot has no warning");
        helper.assertTrue(furnace.drainVolume(Metal.IRON, fill), "Free molten space");
        menu.broadcastChanges();
        helper.assertTrue(menu.requiredHeat(1) > 0, "Fuel warning after freeing space");
        furnace.takeInput(0, 1);
        furnace.takeInput(1, 1);
        var small = new ItemStack(Items.IRON_INGOT);
        helper.assertTrue(furnace.insertInputs(small, 4), "Scrolled view can insert");
        helper.assertTrue(furnace.displayedInput(0).isEmpty() && furnace.displayedInput(4).is(Items.IRON_INGOT),
            "Visible cells receive inputs before hidden cells above");
        furnace.takeInput(4, 1);
        int playerSlot = SmelteryMenu.VISIBLE;
        menu.getSlot(playerSlot).set(new ItemStack(Items.IRON_INGOT, 64));
        helper.assertTrue(!menu.quickMoveStack(player, playerSlot).isEmpty(), "Shift-click moves items");
        helper.assertValueEqual(menu.getSlot(playerSlot).getItem().getCount(), 28, "Exactly 36 items sent");
        helper.assertValueEqual(furnace.displayedInput(35).getCount(), 1, "Hidden cell populated");
        helper.assertValueEqual(menu.maxPage(), 1, "Five visible rows in a six-row controller");
        helper.assertTrue(menu.clickMenuButton(player, SmelteryMenu.PAGE_BUTTON_START + 1)
            && menu.firstVisibleSlot() == 6 && menu.getSlot(29).getItem().is(Items.IRON_INGOT), "Last row visible after scrolling");
        helper.assertTrue(menu.clickMenuButton(player, SmelteryMenu.PAGE_BUTTON_START), "Return to first row");
        helper.assertTrue(furnace.displayedInput(36).isEmpty(), "No insertion beyond structure");
        helper.assertTrue(menu.quickMoveStack(player, playerSlot).isEmpty(), "Full furnace rejects shift click");
        helper.assertValueEqual(furnace.takeInput(0, 1).getCount(), 1, "Original input recoverable");
        furnace.input().setItem(0, new ItemStack(Items.SUGAR));
        helper.assertTrue(furnace.canMelt(new ItemStack(Items.SUGAR)), "External osmium dust tag loaded");
        helper.assertTrue(furnace.canMelt(new ItemStack(Items.CLAY_BALL)), "Existing clay recipe loads");
        helper.assertTrue(!Metal.LEAD.hasIngotCast() && Metal.LEAD.ingot() == Items.AIR, "Lead disabled without external ingots");
        helper.assertTrue(furnace.canMelt(new ItemStack(Items.FERN)), "External silver ore tag loaded");
        var hotFuel = SmelteryFuel.find(lookup, ModFluids.source(Metal.BLAZING_BLOOD));
        int lavaLeft = 550 - RecipeValues.lava(level).amount();
        int osmiumHeat = RecipeValues.melting(level, Items.SUGAR.getDefaultInstance()).requiredTemperature(lookup);
        insert(helper, secondTank.fluids(), Metal.LAVA, 550);
        menu.broadcastChanges();
        helper.assertTrue(!menu.hasNextFuel(), "Only one fuel available");
        insert(helper, tank.fluids(), Metal.BLAZING_BLOOD, 1000);
        menu.broadcastChanges();
        helper.assertTrue(menu.nextFuelFluid() == Fluids.LAVA && menu.fuelTemperature() == hotFuel.temperature(), "Default hottest fuel");
        menu.clickMenuButton(player, SmelteryMenu.CYCLE_FUEL);
        menu.broadcastChanges();
        helper.assertValueEqual(menu.requiredHeat(0), osmiumHeat, "Osmium shows insufficient temperature on lava");
        helper.assertValueEqual(menu.requiredHeat(1), 0, "Iron is compatible with lava");
        helper.assertValueEqual(menu.meltingIssue(1), 0, "Iron can melt normally");
        furnace.tickStructure(level, controller);
        helper.runAfterDelay(4, () -> {
            helper.assertTrue(furnace.progress(1) > 0 && furnace.progress(0) == 0, "Cold fuel blocks only the hot recipe");
            int before = furnace.progress(1);
            helper.assertTrue(tank.amount() == 1000 && secondTank.amount() == lavaLeft, "Only consume selected lava");
            menu.clickMenuButton(player, SmelteryMenu.CYCLE_FUEL);
            helper.assertValueEqual(menu.requiredHeat(0), 0, "Hot fuel clears osmium warning");
            helper.runAfterDelay(4, () -> {
                helper.assertTrue(furnace.progress(0) > 0, "Osmium starts with blazing blood");
                helper.assertValueEqual(before - furnace.progress(1), 4 * Melting.workPerThousand(hotFuel.temperature()) / 1000, "Hot fuel work rate");
                menu.broadcastChanges();
                int hotTicks = menu.burnTicks();
                int hotAmount = tank.amount();
                helper.assertValueEqual(menu.fuel(), hotAmount, "Only selected fuel is shown");
                helper.assertTrue(menu.clickMenuButton(player, SmelteryMenu.CYCLE_FUEL)
                    && menu.fuelFluid() == Fluids.LAVA && menu.fuel() == lavaLeft, "Cycle to lava");
                int osmium = furnace.progress(0);
                furnace.tick();
                helper.assertTrue(furnace.progress(0) == osmium && tank.amount() == hotAmount
                    && secondTank.amount() == lavaLeft, "Lava credit resumes without consuming hotter fuel");
                var savedFuel = furnace.saveWithoutMetadata(level.registryAccess());
                var restoredFuel = new SmelteryEntity(controller, furnace.getBlockState());
                restoredFuel.loadWithComponents(net.minecraft.world.level.storage.TagValueInput.create(
                    net.minecraft.util.ProblemReporter.DISCARDING, level.registryAccess(), savedFuel));
                helper.assertValueEqual(restoredFuel.availableFuelTemperature(), Melting.LAVA_TEMPERATURE, "Restore fuel selection");
                menu.clickMenuButton(player, SmelteryMenu.CYCLE_FUEL);
                helper.assertTrue(menu.fuelTemperature() == Melting.BLAZING_BLOOD_TEMPERATURE
                    && menu.burnTicks() == hotTicks, "Restore blazing blood credit");
                insert(helper, furnace.liquids(), Metal.GOLD, 1000);
                insert(helper, furnace.liquids(), Metal.LEAD, 1000);
                furnace.select(Metal.LEAD);
                player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.BUCKET));
                var state = level.getBlockState(drainPos);
                var hit = new BlockHitResult(Vec3.atCenterOf(drainPos), Direction.NORTH, drainPos, false);
                ((FoundryPortBlock) state.getBlock()).useItemOn(player.getItemInHand(InteractionHand.MAIN_HAND),
                    state, level, drainPos, player, InteractionHand.MAIN_HAND, hit);
                helper.assertValueEqual(furnace.amountMb(Metal.LEAD), 0, "Drain transfers a full bucket to the hand");
                helper.assertValueEqual(furnace.amountMb(Metal.GOLD), 1000, "Drain respects selected metal");
                player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.PAPER));
                insert(helper, PORTABLE, Metal.LEAD, 5000);
                var port = (FoundryPortBlock) state.getBlock();
                port.useItemOn(player.getItemInHand(InteractionHand.MAIN_HAND), state, level, drainPos, player, InteractionHand.MAIN_HAND, hit);
                helper.assertValueEqual(furnace.amountMb(Metal.LEAD), 5000, "One click deposits five buckets' worth");
                furnace.select(Metal.LEAD);
                helper.assertValueEqual(PORTABLE.getAmountAsInt(0), 0, "Portable source emptied exactly once");
                port.useItemOn(player.getItemInHand(InteractionHand.MAIN_HAND), state, level, drainPos, player, InteractionHand.MAIN_HAND, hit);
                helper.assertValueEqual(PORTABLE.getAmountAsInt(0), 5000, "One click retrieves five buckets' worth");
                helper.assertValueEqual(furnace.amountMb(Metal.LEAD), 0, "Furnace source emptied exactly once");
                try (var tx = Transaction.openRoot()) {
                    PORTABLE.extract(0, ModFluids.resource(Metal.LEAD), 5000, tx);
                    tank.fluids().extract(0, ModFluids.resource(Metal.BLAZING_BLOOD), tank.amount(), tx);
                    tx.commit();
                }
                insert(helper, PORTABLE, Metal.LAVA, 3500);
                var tankBlock = level.getBlockState(tankPos);
                var tankHit = new BlockHitResult(Vec3.atCenterOf(tankPos), Direction.NORTH, tankPos, false);
                ((FoundryPortBlock) tankBlock.getBlock()).useItemOn(player.getItemInHand(InteractionHand.MAIN_HAND),
                    tankBlock, level, tankPos, player, InteractionHand.MAIN_HAND, tankHit);
                helper.assertValueEqual(tank.amount(), 3500, "Fuel tank takes large container fluid");
                ((FoundryPortBlock) tankBlock.getBlock()).useItemOn(player.getItemInHand(InteractionHand.MAIN_HAND),
                    tankBlock, level, tankPos, player, InteractionHand.MAIN_HAND, tankHit);
                helper.assertValueEqual(PORTABLE.getAmountAsInt(0), 3500, "Fuel tank fills large container");
                helper.assertValueEqual(ModItems.INGOT_CAST.get().getDefaultInstance().getMaxStackSize(), 64, "Reusable cast stack limit");
                helper.assertValueEqual(ModParts.clayCast(community.masterforge.tool.ToolPartItem.Kind.HEAD).getMaxStackSize(),
                    16, "Clay cast stack limit");
                var castPos = helper.absolutePos(new BlockPos(4, 2, 0));
                level.setBlock(castPos, ModBlocks.CASTING_TABLE.get().defaultBlockState(), 2);
                var table = (CastingEntity) level.getBlockEntity(castPos);
                var cast = ModParts.clayCast(community.masterforge.tool.ToolPartItem.Kind.HEAD);
                helper.assertTrue(table.place(cast.copyWithCount(16)), "Place one clay cast from a stack");
                helper.assertValueEqual(table.visibleCast().getCount(), 1, "Display a single clay cast");
                var fluid = table.fluids(Direction.UP);
                try (var tx = Transaction.openRoot()) {
                    var iron = ModFluids.resource(Metal.IRON);
                    int volume = (int) fluid.getCapacityAsLong(0, iron);
                    helper.assertTrue(volume > 0, "Clay cast accepts iron");
                    helper.assertValueEqual(fluid.insert(0, iron, volume, tx), volume, "Fill mold");
                    tx.commit();
                }
                table.tick();
                helper.assertTrue(table.cooling() > 0 && table.visibleCast().is(cast.getItem()),
                    "Consumed cast stays visible while cooling");
                for (int tick = 0; tick < 120 && table.cooling() > 0; tick++) table.tick();
                helper.assertTrue(table.visibleCast().isEmpty() && table.hasCooledResult(),
                    "Consumed mold stays consumed and the cast product remains");
                var master=table.take();
                helper.assertTrue(table.place(master.copy()),"Place casting master");
                try(var tx=Transaction.openRoot()) {
                    var gold=ModFluids.resource(Metal.GOLD);
                    int volume=(int)fluid.getCapacityAsLong(0,gold);
                    helper.assertTrue(volume>0 && fluid.insert(0,gold,volume,tx)==volume,"Gold around master");
                    tx.commit();
                }
                table.tick();
                helper.assertTrue(table.formingCast() && table.displayedItem().is(master.getItem()),"Master must remain visible during cooling");
                helper.succeed();
            });
        });
    }
}
