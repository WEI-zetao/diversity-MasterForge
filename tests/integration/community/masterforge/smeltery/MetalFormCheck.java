package community.masterforge.smeltery;

import community.masterforge.registry.ModFluids.Metal;
import community.masterforge.MasterForge;
import community.masterforge.registry.ModBlocks;
import community.masterforge.registry.ModDataComponents;
import community.masterforge.registry.ModFluids;
import community.masterforge.registry.ModItems;
import community.masterforge.registry.ModParts;
import community.masterforge.registry.ModRecipes;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.item.crafting.SingleRecipeInput;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.transfer.ResourceHandler;
import net.neoforged.neoforge.transfer.fluid.FluidResource;
import net.neoforged.neoforge.transfer.transaction.Transaction;

public final class MetalFormCheck {
    private MetalFormCheck() {}

    private record Form(String name, Item template, Item cast, Item productItem) {}

    public static void run(ServerLevel level) {
        var pos = new BlockPos(8, 160, 12);
        level.setBlockAndUpdate(pos, ModBlocks.CASTING_TABLE.get().defaultBlockState());
        var table = (CastingEntity)level.getBlockEntity(pos);
        var fill = level.getCapability(Capabilities.Fluid.BLOCK, pos, Direction.UP);
        var gold = ModFluids.resource(Metal.GOLD);
        var brass = ModFluids.resource(Metal.ALUBRASS);
        var molten = ModFluids.resource(Metal.MANYULLYN);
        var forms = List.of(new Form("nugget", Items.IRON_NUGGET, ModItems.NUGGET_CAST.get(), item("manyullyn_nugget")),
            new Form("plate", item("cobalt_plate"), ModItems.PLATE_CAST.get(), item("manyullyn_plate")),
            new Form("gear", item("cobalt_gear"), ModItems.GEAR_CAST.get(), item("manyullyn_gear")));
        checkSteelRecycling(level);
        var cobalt = new SingleRecipeInput(ModItems.COBALT_INGOT.get().getDefaultInstance());
        var recipes = level.getServer().getRecipeManager();
        check(recipes.getRecipeFor(RecipeType.STONECUTTING, cobalt, level).orElseThrow().value().assemble(cobalt).is(item("cobalt_plate")),
            "cobalt plate bootstrap missing");
        for(var form : forms) {
            check(table.place(form.template().getDefaultInstance()), "template refused: " + form.name());
            check(insert(fill, brass, 90) == 0, "aluminum brass formed a cast: " + form.name());
            int castCost = RecipeValues.casting(level, form.template().getDefaultInstance(), gold, false);
            check(insert(fill, gold, castCost + 1) == castCost, "wrong template cost: " + form.name());
            finish(table);
            var goldCast = table.take();
            check(goldCast.is(form.cast()) && table.take().isEmpty(), "template did not create exactly one cast and consume master");
            check(table.place(goldCast), "mold refused: " + form.name());
            int volume = RecipeValues.casting(level, goldCast, molten, false);
            for(int repetition = 0; repetition < 2; repetition++) {
                check(insert(fill, molten, volume - 1) == volume - 1, "partial metal rejected");
                table.tick();
                check(table.cooling() == 0 && table.take().isEmpty(), "incomplete volume released the mold or product");
                check(insert(fill, molten, 999) == 1, "exact final mB was not accepted");
                finish(table);
                check(table.visibleCast().is(form.cast()) && table.castingResult().is(form.productItem())
                    && table.coolingProgress(0F) == 1F, "cooled product must remain visible with the reusable cast");
                check(table.take().is(form.productItem()) && table.displayedItem().is(form.cast()), "product or reusable cast missing");
            }
            check(table.take().is(form.cast()) && table.take().isEmpty(), "cast could not be removed safely");
            var product = new SingleRecipeInput(form.productItem().getDefaultInstance());
            check(recipes.getRecipeFor(ModRecipes.MELTING.type().get(), product, level).orElseThrow().value().result().amount() == volume,
                "remelting did not conserve metal volume for " + form.name());
        }
        check(table.place(Items.DIAMOND.getDefaultInstance()), "gem template refused diamond");
        check(insert(fill, brass, 90) == 0, "aluminum brass formed a gem cast");
        int gemCost = RecipeValues.casting(level, Items.DIAMOND.getDefaultInstance(), gold, false);
        check(insert(fill, gold, gemCost + 1) == gemCost, "wrong gem template cost");
        finish(table);
        check(table.take().is(ModItems.GEM_CAST.get()) && table.take().isEmpty(), "gem cast did not consume the template");
        int blankCost = RecipeValues.casting(level, net.minecraft.world.item.ItemStack.EMPTY, gold, false);
        check(insert(fill, gold, blankCost + 1) == blankCost, "wrong blank cast cost");
        finish(table);
        check(table.take().is(ModItems.BLANK_GOLD_CAST.get()) && table.take().isEmpty(),
            "empty table did not yield one blank gold cast");
        checkInteractions(level, table, fill);
        var basinPos = pos.east();
        level.setBlockAndUpdate(basinPos, ModBlocks.CASTING_BASIN.get().defaultBlockState());
        var basin = (CastingEntity)level.getBlockEntity(basinPos);
        var basinFill = level.getCapability(Capabilities.Fluid.BLOCK, basinPos, Direction.UP);
        for(var metal : List.of(Metal.GOLD, Metal.EMERALD, Metal.SEARED_STONE)) {
            var input = new TableCastingRecipe.Input(net.minecraft.world.item.ItemStack.EMPTY, ModFluids.resource(metal), true);
            int volume = recipes.getRecipeFor(ModRecipes.TABLE_CASTING.type().get(), input, level)
                .map(recipe -> recipe.value().fluid().amount()).orElseGet(metal::basinVolume);
            check(insert(basinFill, ModFluids.resource(metal), volume) == volume, "basin fill " + metal);
            finish(basin);
            check(basin.coolingProgress(0F) == 1F && basin.take().is(metal.block())
                && basin.coolingProgress(0F) == 0F, "basin completion or reset " + metal);
        }
        var stone = item("seared_stone");
        check(Metal.SEARED_STONE.block() == stone, "empty basin must produce seared stone");
        var remelt = RecipeValues.melting(level, stone.getDefaultInstance()).result();
        check(remelt.fluid().value() == ModFluids.source(Metal.SEARED_STONE)
            && remelt.amount() == Metal.SEARED_STONE.basinVolume(), "seared stone remelting lost volume");
        var cuts = recipes.recipeMap().byType(RecipeType.STONECUTTING);
        for(var source : List.of(stone, ModItems.SEARED_BRICKS_ITEM.get(), item("seared_paver"))) {
            var input = new SingleRecipeInput(source.getDefaultInstance());
            var outputs = cuts.stream().map(holder -> holder.value()).filter(recipe -> recipe.matches(input, level))
                .map(recipe -> recipe.assemble(input)).toList();
            for(String name : List.of("seared_stone", "seared_cobblestone", "seared_bricks", "seared_paver",
                    "seared_road", "seared_tiles", "chiseled_seared_bricks", "smooth_seared_bricks",
                    "small_seared_bricks", "triangular_seared_bricks", "creeper_seared_bricks")) {
                var target = item(name);
                if(target != source) check(outputs.stream().filter(stack -> stack.is(target) && stack.getCount() == 1).count() == 1,
                    "missing or duplicate stonecutting recipe for " + source + " -> " + name);
            }
        }
        for(String name : List.of("seared_stone", "seared_cobblestone", "seared_bricks", "seared_paver",
                "seared_road", "seared_tiles", "chiseled_seared_bricks", "smooth_seared_bricks", "cracked_seared_bricks",
                "small_seared_bricks", "triangular_seared_bricks", "creeper_seared_bricks")) {
            var input = new SingleRecipeInput(item(name).getDefaultInstance());
            String base = name.endsWith("s") ? name.substring(0, name.length() - 1) : name;
            for(String suffix : List.of("_stairs", "_slab")) {
                var target = item(base + suffix);
                int count = suffix.equals("_stairs") ? 1 : 2;
                check(cuts.stream().map(holder -> holder.value()).filter(recipe -> recipe.matches(input, level))
                    .map(recipe -> recipe.assemble(input)).filter(stack -> stack.is(target) && stack.getCount() == count).count() == 1,
                    "wrong stonecutting output for " + name + suffix);
            }
        }
        for(boolean basinMode : List.of(false, true)) {
            checkBreakDrops(level, pos.offset(0, 0, basinMode ? 6 : 3), basinMode, false);
            checkBreakDrops(level, pos.offset(3, 0, basinMode ? 6 : 3), basinMode, true);
        }
        System.out.println("METAL_FORMS_CHECK_PASSED: reusable molds, remelting, basin cooling and break drops");
    }

    private static void checkBreakDrops(ServerLevel level, BlockPos pos, boolean basin, boolean cooled) {
        var block = basin ? ModBlocks.CASTING_BASIN.get() : ModBlocks.CASTING_TABLE.get();
        level.setBlockAndUpdate(pos, block.defaultBlockState());
        var casting = (CastingEntity)level.getBlockEntity(pos);
        var mold = ModItems.INGOT_CAST.get();
        if(!basin) check(casting.place(mold.getDefaultInstance()), "place reusable mold before breaking");
        int volume = basin ? Metal.IRON.basinVolume() : Metal.IRON.ingotCastVolume();
        var fill = level.getCapability(Capabilities.Fluid.BLOCK, pos, Direction.UP);
        check(insert(fill, ModFluids.resource(Metal.IRON), volume) == volume, "fill before breaking");
        if(cooled) finish(casting);
        else casting.tick();
        var product = basin ? Items.IRON_BLOCK : Items.IRON_INGOT;
        check(casting.castingResult().is(product) && (casting.cooling() > 0) == !cooled, "wrong state before breaking");
        check(level.destroyBlock(pos, true), "break casting block");
        var drops = level.getEntitiesOfClass(ItemEntity.class, new net.minecraft.world.phys.AABB(pos));
        check(drops.stream().filter(e -> e.getItem().is(product)).count() == (cooled ? 1 : 0),
            "incorrect product drop for " + block + " cooled=" + cooled);
        check(drops.stream().filter(e -> e.getItem().is(mold)).count() == (basin ? 0 : 1), "incorrect mold drop");
        drops.forEach(ItemEntity::discard);
    }

    private static void checkInteractions(ServerLevel level, CastingEntity table, ResourceHandler<FluidResource> fill) {
        var pos = table.getBlockPos();
        var block = ModBlocks.CASTING_TABLE.get();
        var state = table.getBlockState();
        var hit = new net.minecraft.world.phys.BlockHitResult(net.minecraft.world.phys.Vec3.atCenterOf(pos), Direction.UP, pos, false);
        var player = net.neoforged.neoforge.common.util.FakePlayerFactory.get(level,
            new com.mojang.authlib.GameProfile(java.util.UUID.randomUUID(), "CastingTest"));
        var iron = ModFluids.resource(Metal.IRON);
        check(table.place(ModItems.INGOT_CAST.get().getDefaultInstance()) && insert(fill, iron, Metal.IRON.ingotCastVolume()) == Metal.IRON.ingotCastVolume(), "prepare casting");
        finish(table);
        block.useWithoutItem(state, level, pos, player, hit);
        check(player.getInventory().countItem(Items.IRON_INGOT) == 1 && table.visibleCast().is(ModItems.INGOT_CAST.get()),
            "first click must collect only the product");
        var hand = net.minecraft.world.InteractionHand.MAIN_HAND;
        player.setItemInHand(hand, Items.IRON_INGOT.getDefaultInstance());
        block.useItemOn(player.getItemInHand(hand), state, level, pos, player, hand, hit);
        check(player.getInventory().countItem(ModItems.INGOT_CAST.get()) == 1 && !table.canTake(),
            "second click with the product in hand must recover the mold");
        check(table.place(ModItems.INGOT_CAST.get().getDefaultInstance()), "place idle mold");
        player.setItemInHand(hand, net.minecraft.world.item.ItemStack.EMPTY);
        block.useWithoutItem(state, level, pos, player, hit);
        check(!table.canTake(), "empty hand must recover the mold without sneaking");

        var outlet = pos.above();
        level.setBlockAndUpdate(outlet, ModBlocks.FAUCET.get().defaultBlockState());
        var faucet = (FaucetEntity)level.getBlockEntity(outlet);
        faucet.setFilter(level, iron);
        check(faucet.filter().equals(iron) && faucet.getUpdateTag(level.registryAccess()).contains("filter"), "idle filter sync");
        faucet.setFilter(level, FluidResource.EMPTY);
        check(faucet.filter().isEmpty() && !faucet.getUpdateTag(level.registryAccess()).contains("filter"), "clear filter sync");
        System.out.println("CASTING_INTERACTIONS_CHECK_PASSED");
    }

    static void checkRoseGold(ServerLevel level, SmelteryEntity foundry) {
        var table = new CastingEntity(foundry.getBlockPos(), ModBlocks.CASTING_TABLE.get().defaultBlockState());
        table.setLevel(level);
        var alloy = RecipeValues.alloy(level, Metal.ROSE_GOLD, Metal.GOLD, Metal.COPPER);
        int yieldMb = alloy.result().amount();
        try (var tx = Transaction.openRoot()) {
            for (var metal : List.of(Metal.GOLD, Metal.COPPER)) {
                int amount = RecipeValues.amount(alloy, metal);
                check(foundry.liquids().insert(metal.ordinal(), ModFluids.resource(metal), amount, tx) == amount,
                    "rose gold fixture could not insert " + metal);
            }
            tx.commit();
        }
        check(foundry.alloy() && foundry.amountMb(Metal.ROSE_GOLD) == yieldMb
            && foundry.amountMb(Metal.GOLD) == 0 && foundry.amountMb(Metal.COPPER) == 0, "rose gold alloy did not conserve volume");
        var headCast = ModParts.cast(community.masterforge.tool.ToolPartItem.Kind.HEAD);
        foundry.select(Metal.ROSE_GOLD);
        check(table.place(headCast) && table.pour(foundry), "rose gold part casting failed");
        finish(table);
        var head = table.take();
        var material = head.get(ModDataComponents.PACK_PART_MATERIAL.get());
        check(material != null && material.id.equals("masterforge:rose_gold") && table.take().is(headCast.getItem()),
            "rose gold part composition or reusable cast was lost");
        var composition = new community.masterforge.tool.ToolComposition(material, community.masterforge.tool.Material.WOOD, material);
        check(community.masterforge.tool.ToolModifiers.capacity(composition) == 4,
            "rose gold must grant one extra upgrade slot even when used twice");
        foundry.input().setItem(0, head);
        for (int ticks = 0; ticks < 2000 && foundry.amountMb(Metal.ROSE_GOLD) < yieldMb; ticks++) {
            foundry.tickStructure(level, foundry.getBlockPos());
        }
        check(foundry.amountMb(Metal.ROSE_GOLD) == yieldMb && foundry.input().getItem(0).isEmpty(),
            "recycling a rose gold part did not restore its exact casting volume");
    }

    private static int insert(ResourceHandler<FluidResource> handler, FluidResource fluid, int amount) {
        try(var tx = Transaction.openRoot()) {
            int inserted = handler.insert(0, fluid, amount, tx);
            tx.commit();
            return inserted;
        }
    }

    private static void finish(CastingEntity table) {
        if(table.cooling() == 0) table.tick();
        check(table.cooling() > 0 && table.take().isEmpty(), "form did not start a locked casting cycle");
        check(!table.castingResult().isEmpty() && table.coolingProgress(0F) == 0F, "missing initial casting preview");
        int cooling = table.cooling();
        for(int tick = 0; tick < cooling; tick++) {
            float before = table.coolingProgress(0F);
            table.tick();
            check(table.coolingProgress(0F) > before, "casting progress stalled");
        }
    }

    private static void checkSteelRecycling(ServerLevel level) {
        var shard = ModItems.STEEL_SHARD.get().getDefaultInstance();
        var melt = RecipeValues.melting(level, shard).result();
        check(melt.fluid().value() == ModFluids.source(Metal.STEEL) && melt.amount() == ModFluids.INGOT / 2,
            "steel shard must recycle into half an ingot");
        var recipes = level.getServer().getRecipeManager();
        var input = new SingleRecipeInput(shard);
        var tag = net.minecraft.tags.TagKey.create(net.minecraft.core.registries.Registries.ITEM, Identifier.parse("c:nuggets/steel"));
        boolean available = BuiltInRegistries.ITEM.getTagOrEmpty(tag).iterator().hasNext();
        var blasting = recipes.getRecipeFor(RecipeType.BLASTING, input, level);
        check(blasting.isPresent() == available, "steel shard blasting must follow steel nugget availability");
        blasting.ifPresent(holder -> {
            var result = holder.value().assemble(input);
            check(result.is(tag) && result.getCount() == 1, "blasting must produce one steel nugget");
        });
        check(recipes.getRecipeFor(RecipeType.SMELTING, input, level).isEmpty(), "steel shard accepted in ordinary furnace");
    }

    private static Item item(String name) {
        return BuiltInRegistries.ITEM.getValue(Identifier.fromNamespaceAndPath(MasterForge.MOD_ID, name));
    }

    private static void check(boolean valid, String message) {
        if(!valid) throw new AssertionError(message);
    }
}
