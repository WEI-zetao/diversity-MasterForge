package community.masterforge.compat;

import community.masterforge.MasterForge;
import community.masterforge.client.screen.ToolStationScreen;
import community.masterforge.registry.ModBlocks;
import community.masterforge.registry.ModDataComponents;
import community.masterforge.registry.ModFluids;
import community.masterforge.registry.ModItems;
import community.masterforge.registry.ModParts;
import community.masterforge.station.ToolStationMenu;
import community.masterforge.tool.Material;
import community.masterforge.tool.ToolStacks;
import community.masterforge.tool.ToolType;
import java.util.List;
import mezz.jei.api.IModPlugin;
import mezz.jei.api.JeiPlugin;
import mezz.jei.api.runtime.IJeiRuntime;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Screenshot;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.resources.Identifier;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.inventory.ContainerInput;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientTickEvent;

@JeiPlugin
@EventBusSubscriber(modid = MasterForge.MOD_ID, value = Dist.CLIENT)
public final class ForgeClientCheck implements IModPlugin {
    private static final BlockPos FORGE = new BlockPos(0, 150, 0);
    private static final ToolType TOOL = ToolType.HAMMER;
    private static final List<Material> MATERIALS = List.of(Material.WOOD, Material.IRON, Material.BRONZE, Material.STONE);
    private static IJeiRuntime jei;
    private static int stage;
    private static int ticks;
    private static int inserted;
    private static int embossingInputs;
    private static int shownIslandAt;
    private static final BlockPos ISLAND = new BlockPos(32, 170, 0);
    private static volatile boolean shieldChecked;
    private static net.minecraft.world.entity.projectile.arrow.Arrow incoming;
    private static net.minecraft.server.level.ServerPlayer blocker;

    @Override public Identifier getPluginUid() { return Identifier.fromNamespaceAndPath(MasterForge.MOD_ID, "client_check"); }
    @Override public void onRuntimeAvailable(IJeiRuntime runtime) { jei = runtime; }

    @SubscribeEvent
    public static void tick(ClientTickEvent.Post event) {
        if(community.masterforge.client.RangedClientCheck.ENABLED || community.masterforge.client.FoundryClientCheck.ENABLED) return;
        var mc = Minecraft.getInstance();
        var server = mc.getSingleplayerServer();
        var player = mc.player;
        if(server == null || player == null || mc.level == null || mc.gameMode == null || jei == null) return;
        if(stage == 15) {
            SlimeTravelClientCheck.tick(mc);
            return;
        }
        if(stage == 16) {
            RackClientCheck.tick(mc);
            return;
        }
        if(stage == 17) {
            TransportClientCheck.tick(mc);
            return;
        }
        if(stage == 18) {
            FrameClientCheck.tick(mc);
            return;
        }
        if(stage == 19) {
            PiggybackClientCheck.tick(mc);
            return;
        }
        if(stage == 20) {
            SpaghettiClientCheck.tick(mc);
            return;
        }
        if(++ticks > 700) throw new AssertionError("Forge client check timed out at stage " + stage + " slot " + inserted);
        if(stage == 0) {
            check(jei.getRecipeManager().createRecipeLookup(ToolAssemblyCategory.FORGE).get().count() == java.util.Arrays.stream(ToolType.values())
                .filter(ToolType::requiresForge).mapToInt(type -> type.head().materials().size()).sum(), "missing JEI advanced tool recipes");
            check(jei.getRecipeManager().createRecipeLookup(ToolAssemblyCategory.STATION).get().count() == java.util.Arrays.stream(ToolType.values())
                .filter(type -> !type.requiresForge()).mapToInt(type -> type.head().materials().size()).sum(), "missing JEI basic tool recipes");
            var focusFactory = jei.getJeiHelpers().getFocusFactory();
            var role = mezz.jei.api.recipe.RecipeIngredientRole.OUTPUT;
            var item = mezz.jei.api.constants.VanillaTypes.ITEM_STACK;
            var bow = ToolStacks.createTool(ToolType.SHORTBOW.composition(Material.COBALT, Material.BONE, Material.VINE), ToolType.SHORTBOW);
            var arrow = ToolStacks.createTool(ToolType.ARROW.composition(Material.MANYULLYN, Material.END_ROD, Material.LEAF), ToolType.ARROW);
            var manager = jei.getRecipeManager();
            var spaghetti = manager.createRecipeLookup(TableCastingCategory.TYPE).limitFocus(List.of(focusFactory.createFocus(
                role, item, ModItems.WET_SPAGHETTI.get().getDefaultInstance()))).get().toList();
            check(spaghetti.size() == 1 && spaghetti.getFirst().fluid().amount() == 3000 && spaghetti.getFirst().ticks() == 18000,
                "JEI did not show the synced pasta casting recipe");
            var beefDrying = manager.createRecipeLookup(DryingCategory.TYPE).limitFocus(List.of(focusFactory.createFocus(
                mezz.jei.api.recipe.RecipeIngredientRole.INPUT, item, net.minecraft.world.item.Items.BEEF.getDefaultInstance()))).get().toList();
            check(beefDrying.isEmpty(), "removed beef drying recipe still visible");
            check(manager.createRecipeLookup(ToolAssemblyCategory.STATION).limitFocus(List.of(focusFactory.createFocus(role, item, bow)))
                .get().count() == 1, "mixed bow recipe not found at tool station");
            check(manager.createRecipeLookup(ToolAssemblyCategory.STATION).limitFocus(List.of(focusFactory.createFocus(role, item, arrow)))
                .get().count() == 1, "mixed arrow recipe not found at station");
            var alloy = manager.createRecipeLookup(ProductionCategory.ALLOY).limitFocus(List.of(focusFactory.createFocus(role, item,
                ModItems.MANYULLYN_INGOT.get().getDefaultInstance()))).get().toList();
            check(alloy.size() == 1 && alloy.getFirst().template().is(ModItems.COBALT_INGOT.get())
                && alloy.getFirst().materials().getFirst().is(net.minecraft.world.item.Items.ANCIENT_DEBRIS), "JEI Manyullyn selected wrong recipe");
            var pigiron = manager.createRecipeLookup(ProductionCategory.ALLOY).limitFocus(List.of(focusFactory.createFocus(role, item,
                ModItems.PIGIRON_INGOT.get().getDefaultInstance()))).get()
                .filter(recipe -> recipe.id().getNamespace().equals(MasterForge.MOD_ID)).toList();
            check(pigiron.size() == 1 && pigiron.getFirst().liquids().stream().map(ProductionCategory.Liquid::amount).toList()
                .equals(List.of(90, 40, 125)), "JEI did not receive pig iron's three exact liquid charges");
            check(manager.createRecipeLookup(ProductionCategory.BUILDER).limitFocus(List.of(focusFactory.createFocus(role, item,
                ModParts.part(Material.ENDSTONE, community.masterforge.tool.ToolPartItem.Kind.HEAD)))).get().count() == 2,
                "JEI did not derive endstone part recipes from the material definition");
            checkMelting(jei.getJeiHelpers().getPlatformFluidHelper());
            if(Boolean.getBoolean("masterforge.validation.datapack")) {
                var leather = net.minecraft.world.item.Items.LEATHER.getDefaultInstance();
                var lookup = manager.createRecipeLookup(ProductionCategory.MELTING).limitFocus(List.of(focusFactory.createFocus(
                    mezz.jei.api.recipe.RecipeIngredientRole.INPUT, item, leather))).get().toList();
                check(lookup.size() == 1 && lookup.getFirst().liquidResult().amount() == 73,
                    "JEI did not receive the external item's melting recipe and exact mB amount");
                check(community.masterforge.client.recipe.FoundryRecipeView.canMelt(leather), "client input validation skipped external item tag");
                var tagged = manager.createRecipeLookup(ProductionCategory.ALLOY).get()
                    .filter(recipe -> recipe.id().getNamespace().equals("validation")).findFirst().orElseThrow();
                check(tagged.liquids().getFirst().materials().size() == 2,
                    "JEI hid alternative fluids for the tagged charge");
                System.out.println("DATAPACK_CLIENT_CHECK_PASSED: independent datapack recipes synchronized to JEI and intake");
            }
            System.out.println("RANGED_JEI_CHECK_PASSED: station bows, station arrows and Manyullyn alloy");
            var id = player.getUUID();
            server.execute(() -> {
                var host = server.getPlayerList().getPlayer(id);
                if(host == null) throw new AssertionError("missing integrated server host");
                server.getCommands().performPrefixedCommand(server.createCommandSourceStack(), "time set noon");
                host.setGameMode(net.minecraft.world.level.GameType.CREATIVE);
                host.level().setBlockAndUpdate(FORGE, ModBlocks.TOOL_FORGE.get().defaultBlockState().setValue(
                    community.masterforge.station.ToolStationForgeBlock.BASE, community.masterforge.registry.ModFluids.Metal.GOLD));
                host.level().setBlockAndUpdate(FORGE.east(), ModBlocks.TOOL_STATION.get().defaultBlockState());
                for(BlockPos pos : BlockPos.betweenClosed(FORGE.offset(-2, -2, -2), FORGE.offset(2, -2, 3))) {
                    host.level().setBlockAndUpdate(pos, Blocks.STONE.defaultBlockState());
                }
                host.teleportTo(0.5, 149, 2.5);
                host.getInventory().setSelectedSlot(8);
                host.getInventory().setItem(8, net.minecraft.world.item.ItemStack.EMPTY);
                host.getInventory().setItem(7, ToolStacks.createTool(
                    new community.masterforge.tool.ToolComposition(Material.ENDSTONE, Material.WOOD, Material.WOOD), ToolType.PICKAXE));
                for(int i = 0; i < 4; i++) host.getInventory().setItem(i, ModParts.part(MATERIALS.get(i), TOOL.parts().get(i)));
            });
            stage++;
            return;
        }
        if(stage == 1) {
            if(!mc.level.getBlockState(FORGE).is(ModBlocks.TOOL_FORGE.get()) || player.getY() < 148) return;

            stage++;
            return;
        }
        if(stage == 7) {
            if(mc.gui.screen() instanceof ToolStationScreen) return;
            Screenshot.grab(mc.gameDirectory, "forge-020-jei.png", mc.gameRenderer.mainRenderTarget(), 1,
                result -> System.out.println("FORGE_CLIENT_JEI_SCREENSHOT: " + result.getString()));
            stage++;
            var id = player.getUUID();
            server.execute(() -> {
                blocker = server.getPlayerList().getPlayer(id);
                check(blocker != null, "missing shield fixture player");
                blocker.closeContainer();
                blocker.setGameMode(net.minecraft.world.level.GameType.SURVIVAL);
                blocker.teleportTo(blocker.level(), 2.5, 149, 2.5, java.util.Set.of(), 0F, 0F, false);
                var type = ToolType.BATTLE_SIGN;
                blocker.setItemSlot(net.minecraft.world.entity.EquipmentSlot.MAINHAND,
                    ToolStacks.createTool(type.composition(Material.IRON, Material.WOOD, Material.WOOD), type));

            });
            return;
        }
        if(stage == 8) {
            if(mc.gui.screen() != null) mc.gui.setScreen(null);
            if(player.getMainHandItem().is(ModItems.BATTLE_SIGN.get()) && !player.isUsingItem() && ticks % 10 == 0) {
                mc.options.keyUse.setDown(true);
                var result = mc.gameMode.useItem(player, InteractionHand.MAIN_HAND);
                System.out.println("SIGN_TEST_RIGHT_CLICK " + result);
            }
            if(!shieldChecked) return;
            mc.options.keyUse.setDown(false);
            System.out.println("BATTLE_SIGN_CLIENT_CHECK_PASSED: actual arrow reflected in the integrated world");
            stage = 9;
            return;
        }
        if(stage == 9) {
            var pick = player.getInventory().getItem(7);
            var growth = pick.get(ModDataComponents.ALIEN_GROWTH.get());
            if(growth == null) return;
            check(growth.durability() + growth.speed() + growth.attack() > 0, "alien tool did not progress during actual inventory ticks");
            check(pick.get(ModDataComponents.COMPOSITION.get()).head() == Material.ENDSTONE, "tool lost its material while syncing alien growth");
            var rendered = ToolStacks.createTool(new community.masterforge.tool.ToolComposition(Material.ENDSTONE, Material.WOOD, Material.WOOD), ToolType.PICKAXE);
            check(!rendered.getHoverName().getString().contains("item.masterforge"), "endstone tool translation missing");
            System.out.println("MATERIAL_CLIENT_CHECK_PASSED: synchronized alloy and builder recipes, actual Alien inventory growth");
            var upgrades = jei.getRecipeManager().createRecipeLookup(ProductionCategory.UPGRADE).get()
                .filter(entry -> !community.masterforge.tool.ToolModifiers.of(entry.result()).progress().isEmpty()).toList();
            for (var upgrade : community.masterforge.tool.TraitRegistry.upgrades()) {
                var matches = upgrades.stream().filter(entry -> community.masterforge.tool.ToolModifiers.of(entry.result())
                    .points(upgrade) > 0).toList();
                if (matches.isEmpty() || upgrade.id.equals("haste") && matches.size() != 2)
                    throw new AssertionError("Missing material recipes for " + upgrade.id);
                for (var group : matches) {
                    var first = group.variants().getFirst();
                    for (var variant : group.variants()) {
                        if (variant.materials().getFirst().getItem() != first.materials().getFirst().getItem()
                                || !variant.required().stream().map(s -> s.getItem()).toList()
                                    .equals(first.required().stream().map(s -> s.getItem()).toList()))
                            throw new AssertionError("Rotating material for " + upgrade.id);
                    }
                    for (var variant : group.variants()) {
                        if (variant.template().getItem() != variant.result().getItem()
                                || community.masterforge.tool.ToolModifiers.of(variant.result()).points(upgrade) <= 0)
                            throw new AssertionError("Mismatched JEI variant " + upgrade.id);
                    }
                    for (var toolType : community.masterforge.tool.ToolType.values()) {
                        boolean present = group.variants().stream().anyMatch(v -> v.template().is(community.masterforge.tool.ToolStacks.toolItem(toolType)));
                        if (present != upgrade.supports(toolType)) throw new AssertionError(upgrade.id + " on " + toolType);
                    }
                }
            }
            var groups = jei.getRecipeManager().createRecipeLookup(ProductionCategory.UPGRADE).get()
                .filter(e -> e.result().has(community.masterforge.registry.ModDataComponents.EMBOSSMENT.get())).toList();
            if (groups.size() != 1) throw new AssertionError("Expected one embossment recipe");
            for (var v : groups.getFirst().variants()) {
                var donor = v.result().get(community.masterforge.registry.ModDataComponents.EMBOSSMENT.get());
                var parts = v.template().get(community.masterforge.registry.ModDataComponents.COMPOSITION.get());
                if (v.required().size() != 4 || parts.contains(donor.material())
                        || !((community.masterforge.tool.ModularTool)v.template().getItem()).type.parts().contains(donor.part()))
                    throw new AssertionError("Invalid embossment example");
            }
            System.out.println("EMBOSSMENT_JEI_PASS " + groups.getFirst().variants().size());
            System.out.println("UPGRADE_JEI_CHECK_PASSED " + upgrades.size());

            var id = player.getUUID();
            server.execute(() -> {
                var host = server.getPlayerList().getPlayer(id);
                host.teleportTo(host.level(), .5, 149, 2.5, java.util.Set.of(), 180F, 0F, false);
                host.getInventory().setSelectedSlot(8);
                host.getInventory().setItem(8, net.minecraft.world.item.ItemStack.EMPTY);
                host.getInventory().setItem(0, ToolStacks.createTool(
                    new community.masterforge.tool.ToolComposition(Material.IRON, Material.WOOD, Material.WOOD), ToolType.SWORD));
                host.getInventory().setItem(1, ModParts.part(Material.BONE, community.masterforge.tool.ToolPartItem.Kind.SMALL_BLADE));
                var reagents = community.masterforge.tool.Embossment.ingredients();
                for(int i = 0; i < reagents.size(); i++) host.getInventory().setItem(i + 2, reagents.get(i).getDefaultInstance());
            });
            stage = 10;
            return;
        }
        if(stage >= 10) {
            if(stage >= 13) showIsland(mc);
            else emboss(mc);
            return;
        }
        if(!(mc.gui.screen() instanceof ToolStationScreen) || !(player.containerMenu instanceof ToolStationMenu menu)) {
            if(stage == 2 && ticks % 10 == 0) {
                var hit = new BlockHitResult(new Vec3(FORGE.getX() + .5, FORGE.getY() + .9, FORGE.getZ() + 1),
                    Direction.SOUTH, FORGE, false);
                var result = mc.gameMode.useItemOn(player, InteractionHand.MAIN_HAND, hit);
                if(ticks % 100 == 0) System.out.println("FORGE_CLIENT_INTERACT: " + result + " " + player.position()
                    + " screen=" + mc.gui.screen());
            }
            return;
        }
        if(stage == 2) {
            check(menu.forge() && menu.inputCount() == 6, "client opened the wrong workstation");
            if(menu.stationTabs() == 0) return;
            check((menu.stationTabs() & (1 << 2)) != 0, "adjacent tool station tab missing");
            mc.gameMode.handleInventoryButtonClick(menu.containerId, TOOL.ordinal() + 1);
            stage++;
            return;
        }
        if(stage == 3) {
            if(menu.mode() != TOOL.ordinal() + 1) return;
            if(inserted > 0 && !menu.getSlot(inserted - 1).hasItem()) return;
            if(inserted < 4) {
                int inventoryIndex = menu.inputCount() + 1 + 27 + inserted;
                if(!menu.getSlot(inventoryIndex).hasItem()) return;
                mc.gameMode.handleContainerInput(menu.containerId, inventoryIndex, 0, ContainerInput.PICKUP, player);
                mc.gameMode.handleContainerInput(menu.containerId, inserted, 0, ContainerInput.PICKUP, player);
                inserted++;
            } else if(menu.getSlot(menu.inputCount()).hasItem()) {
                stage++;
            }
            return;
        }
        if(stage == 4) {
            var result = menu.getSlot(menu.inputCount()).getItem();
            check(result.is(ModItems.HAMMER.get()) && result.get(ModDataComponents.COMPOSITION.get()).fourth().orElseThrow() == Material.STONE,
                "client preview lost second plate");
            Screenshot.grab(mc.gameDirectory, "forge-020-hammer.png", mc.gameRenderer.mainRenderTarget(), 1,
                message -> System.out.println("FORGE_CLIENT_SCREENSHOT: " + message.getString()));
            stage++;
            return;
        }
        if(stage == 5) {
            mc.gameMode.handleContainerInput(menu.containerId, menu.inputCount(), 0, ContainerInput.QUICK_MOVE, player);
            stage++;
            return;
        }
        if(stage == 6 && !menu.getSlot(0).hasItem() && menu.getSlot(menu.inputCount()).getItem().isEmpty()) {
            check(player.getInventory().getNonEquipmentItems().stream().anyMatch(stack ->
                stack.is(ModItems.HAMMER.get()) && stack.get(ModDataComponents.COMPOSITION.get()).fourth().orElseThrow() == Material.STONE),
                "shift-click did not give the assembled hammer");
            System.out.println("FORGE_CLIENT_CHECK_PASSED: live interaction packet, four synchronized input slots, mixed-material hammer, JEI recipes");
            var hammer = player.getInventory().getNonEquipmentItems().stream().filter(stack -> stack.is(ModItems.HAMMER.get())).findFirst().orElseThrow();
            var focusFactory = jei.getJeiHelpers().getFocusFactory();
            var focus = focusFactory.createFocus(mezz.jei.api.recipe.RecipeIngredientRole.OUTPUT,
                mezz.jei.api.constants.VanillaTypes.ITEM_STACK, hammer);
            check(jei.getRecipeManager().createRecipeLookup(ToolAssemblyCategory.FORGE).limitFocus(List.of(focus)).get().count() == 1,
                "JEI could not find recipes for the mixed-material hammer");
            var manager = jei.getRecipeManager();
            var display = manager.createRecipeLookup(ToolAssemblyCategory.FORGE).limitFocus(List.of(focus)).get().toList();
            jei.getRecipesGui().showRecipes(manager.getRecipeCategory(ToolAssemblyCategory.FORGE), display, List.of(focus));
            stage++;
        }
    }

    private static void emboss(Minecraft mc) {
        var player = mc.player;
        if(!(player.containerMenu instanceof ToolStationMenu menu)) {
            if(ticks % 10 == 0) mc.gameMode.useItemOn(player, InteractionHand.MAIN_HAND,
                new BlockHitResult(Vec3.atCenterOf(FORGE).add(0, 0, .5), Direction.SOUTH, FORGE, false));
            return;
        }
        check(menu.mode() == 0 && menu.visibleInputCount() == 6, "maintenance did not show the six real input slots");
        if(stage == 10) {
            if(embossingInputs > 0 && !menu.getSlot(embossingInputs - 1).hasItem()) return;
            if(embossingInputs < 6) {
                int inventoryIndex = menu.inputCount() + 1 + 27 + embossingInputs;
                if(!menu.getSlot(inventoryIndex).hasItem()) return;
                mc.gameMode.handleContainerInput(menu.containerId, inventoryIndex, 0, ContainerInput.PICKUP, player);
                mc.gameMode.handleContainerInput(menu.containerId, embossingInputs++, 0, ContainerInput.PICKUP, player);
            } else if(menu.getSlot(menu.inputCount()).hasItem()) {
                check(menu.getSlot(menu.inputCount()).getItem().has(ModDataComponents.EMBOSSMENT.get()), "preview missing embossment");
                check(net.minecraft.locale.Language.getInstance().has("material.masterforge.bone"), "bone name missing from the loaded language");
                Screenshot.grab(mc.gameDirectory, "embossment-025.png", mc.gameRenderer.mainRenderTarget(), 1,
                    message -> System.out.println("EMBOSSMENT_SCREENSHOT: " + message.getString()));
                stage = 11;
            }
        } else if(stage == 11 && ticks % 10 == 0) {
            mc.gameMode.handleContainerInput(menu.containerId, menu.inputCount(), 0, ContainerInput.QUICK_MOVE, player);
            stage = 12;
        } else if(stage == 12 && !menu.getSlot(0).hasItem()) {
            check(player.getInventory().getNonEquipmentItems().stream().anyMatch(stack -> stack.has(ModDataComponents.EMBOSSMENT.get())),
                "client did not receive the embossed tool");
            for(int i = 0; i < 6; i++) check(!menu.getSlot(i).hasItem(), "embossment failed to consume input " + i);
            System.out.println("EMBOSSMENT_CLIENT_CHECK_PASSED: six inputs, synced preview, shift-take and JEI");
            player.closeContainer();
            var server = mc.getSingleplayerServer();
            var playerId = player.getUUID();
            server.execute(() -> {
                var host = server.getPlayerList().getPlayer(playerId);
                var level = host.level();
                boolean placed = new community.masterforge.world.SlimeIslandFeature(false).place(level, level.getChunkSource().getGenerator(),
                    net.minecraft.util.RandomSource.create(64), ISLAND);
                check(placed, "showcase island could not be placed");
                server.getCommands().performPrefixedCommand(server.createCommandSourceStack(), "weather clear");
                host.setGameMode(net.minecraft.world.level.GameType.CREATIVE);
                host.getAbilities().flying = true;
                host.onUpdateAbilities();
                host.teleportTo(level, 40.5, 175, 0, java.util.Set.of(), 0F, 25F, false);
                host.getInventory().setItem(4, ModItems.BLUE_SLIME_SAPLING_ITEM.get().getDefaultInstance());
                host.getInventory().setItem(5, ModItems.PURPLE_SLIME_SAPLING_ITEM.get().getDefaultInstance());
                host.getInventory().setItem(6, ModItems.MAGMA_SLIME_SAPLING_ITEM.get().getDefaultInstance());
                host.getInventory().setItem(7, ModItems.BLUE_SLIME_BUCKET.get().getDefaultInstance());
                host.getInventory().setItem(8, ModItems.workshopGuide());
            });
            stage = 13;
        }
    }

    private static void showIsland(Minecraft mc) {
        var pool = ISLAND.offset(8, 0, 7);
        var fluid = ModFluids.metal(mc.level.getFluidState(pool).getType());
        if(!ModFluids.isIslandSlime(fluid) || mc.player.getX() < 35) return;
        if(stage == 13) {
            shownIslandAt = ticks;
            stage++;
        } else if(ticks - shownIslandAt > 20) {
            Screenshot.grab(mc.gameDirectory, "slime-island-025.png", mc.gameRenderer.mainRenderTarget(), 1,
                message -> System.out.println("SLIME_ISLAND_SCREENSHOT: " + message.getString()));
            System.out.println("SLIME_ISLAND_CLIENT_CHECK_PASSED: island, canopy and real fluid source synced");
            stage = 15;
            SlimeTravelClientCheck.prepare(mc);
        }
    }

    static void prepareRack(Minecraft mc) {
        stage = 16;
        RackClientCheck.prepare(mc);
    }

    static void prepareTransport(Minecraft mc) {
        stage = 17;
        TransportClientCheck.prepare(mc);
    }

    static void prepareFrames(Minecraft mc) {
        stage = 18;
        FrameClientCheck.prepare(mc);
    }

    static void preparePiggyback(Minecraft mc) {
        stage = 19;
        PiggybackClientCheck.prepare(mc);
    }

    static void prepareSpaghetti(Minecraft mc) {
        stage = 20;
        SpaghettiClientCheck.prepare(mc);
    }

    @SubscribeEvent
    public static void shield(net.neoforged.neoforge.event.tick.ServerTickEvent.Post event) {
        if(blocker == null || shieldChecked) return;
        if(!blocker.isBlocking()) {
            if(event.getServer().getTickCount() % 100 == 0) System.out.println("SIGN_TEST_WAITING: " + blocker.getUseItem());
            return;
        }
        if(incoming == null) {
            var level = blocker.level();
            var arrow = new net.minecraft.world.item.ItemStack(net.minecraft.world.item.Items.ARROW);
            incoming = new net.minecraft.world.entity.projectile.arrow.Arrow(level,
                blocker.getX(), blocker.getY() + 1.3, blocker.getZ() + 2.5, arrow, null);
            incoming.setDeltaMovement(0, 0, -1.3);
            incoming.setNoGravity(true);
            check(level.addFreshEntity(incoming), "could not spawn incoming arrow");
            System.out.println("SIGN_TEST_ARROW: " + incoming.position() + " to " + blocker.position());
        } else if(incoming.getOwner() == blocker) {
            check(incoming.getDeltaMovement().z > 0
                && blocker.getMainHandItem().getDamageValue() > 0, "battle sign deflection lost force or wear");
            shieldChecked = true;
        } else if(!incoming.isAlive() || event.getServer().getTickCount() % 100 == 0) {
            System.out.println("SIGN_TEST_MISS: " + incoming.position() + " player=" + blocker.position()
                + " direction=" + blocker.getLookAngle() + " removed=" + incoming.isRemoved());
            incoming.discard();
            incoming = null;
        }
    }

    private static <T> void checkMelting(mezz.jei.api.helpers.IPlatformFluidHelper<T> fluids) {
        for(var fuel : List.of(net.minecraft.world.level.material.Fluids.LAVA,
                ModFluids.source(community.masterforge.registry.ModFluids.Metal.BLAZING_BLOOD))) {
            var input = fluids.create(net.minecraft.core.registries.BuiltInRegistries.FLUID.wrapAsHolder(fuel), 50);
            var use = jei.getJeiHelpers().getFocusFactory().createFocus(
                mezz.jei.api.recipe.RecipeIngredientRole.INPUT, fluids.getFluidIngredientType(), input);
            check(jei.getRecipeManager().createRecipeLookup(SmelteryFuelCategory.TYPE).limitFocus(List.of(use)).get()
                .anyMatch(entry -> entry.fluid() == fuel && entry.fuel().amount() == 50 && entry.fuel().duration() == 400),
                "Missing JEI fuel lookup for " + fuel);
        }
        var cobalt = ModFluids.source(community.masterforge.registry.ModFluids.Metal.COBALT);
        var holder = net.minecraft.core.registries.BuiltInRegistries.FLUID.wrapAsHolder(cobalt);
        var result = fluids.create(holder, 180);
        var focus = jei.getJeiHelpers().getFocusFactory().createFocus(
            mezz.jei.api.recipe.RecipeIngredientRole.OUTPUT, fluids.getFluidIngredientType(), result);
        var outputs = jei.getRecipeManager().createRecipeLookup(ProductionCategory.MELTING).limitFocus(List.of(focus)).get().toList();
        check(outputs.size() == 6 && outputs.stream().anyMatch(recipe ->
            recipe.materials().getFirst().is(ModItems.COBALT_ORE_ITEM.get()) && recipe.liquidResult().amount() == 180)
            && outputs.stream().anyMatch(recipe ->
                recipe.materials().getFirst().is(ModItems.COBALT_NUGGET.get()) && recipe.liquidResult().amount() == 10),
            "JEI cobalt fluid lookup should include the ore and nugget with their correct volumes");
        System.out.println("MELTING_JEI_CHECK_PASSED: cobalt lookup includes 180 mB ore and 10 mB nugget recipes");
    }

    private static void check(boolean ok, String message) {
        if(!ok) throw new AssertionError(message);
    }
}
