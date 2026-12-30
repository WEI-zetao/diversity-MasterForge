package community.masterforge.station;

import community.masterforge.registry.ModBlocks;
import community.masterforge.registry.ModItems;
import community.masterforge.tool.Material;
import community.masterforge.tool.ToolComposition;
import community.masterforge.tool.ToolStacks;
import community.masterforge.tool.ToolType;
import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.Registries;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.inventory.ContainerLevelAccess;
import net.minecraft.world.item.enchantment.Enchantments;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.chat.Component;
import net.minecraft.util.ProblemReporter;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.storage.TagValueInput;

public final class WorkshopRegression {
    static void run(GameTestHelper helper, ServerPlayer player) {
        var registry = helper.getLevel().registryAccess();
        for(int missing = 0; missing < 3; missing++) {
            var station = new CraftingStationEntity(BlockPos.ZERO, ModBlocks.CRAFTING_STATION.get().defaultBlockState());
            var items = java.util.List.of(Items.STONE, Items.GOLD_INGOT, Items.DIAMOND);
            for(int i = 0; i < 3; i++) station.grid.setItem(i * 4, new ItemStack(items.get(i), i + 1));
            var saved = station.saveWithoutMetadata(registry);
            if (missing == 0) {
                var legacy = new net.minecraft.nbt.CompoundTag();
                legacy.store("grid", ItemStack.OPTIONAL_CODEC.listOf(),
                    registry.createSerializationContext(net.minecraft.nbt.NbtOps.INSTANCE), station.grid.getItems());
                var migrated = new CraftingStationEntity(BlockPos.ZERO, station.getBlockState());
                migrated.loadWithComponents(TagValueInput.create(ProblemReporter.DISCARDING, registry, legacy));
                for(int slot = 0; slot < 9; slot++)
                    helper.assertTrue(ItemStack.matches(station.grid.getItem(slot), migrated.grid.getItem(slot)),
                        "Legacy grid changed at slot " + slot);
            }
            saved.getListOrEmpty("items").getCompoundOrEmpty(missing).remove("stack");
            station.loadWithComponents(TagValueInput.create(ProblemReporter.DISCARDING, registry, saved));
            var second = new CraftingStationEntity(BlockPos.ZERO, station.getBlockState());
            second.loadWithComponents(TagValueInput.create(ProblemReporter.DISCARDING, registry, station.saveWithoutMetadata(registry)));
            for(int i = 0; i < 9; i++) {
                var stack = second.grid.getItem(i);
                helper.assertTrue(i % 4 != 0 || i / 4 == missing ? stack.isEmpty()
                    : stack.is(items.get(i / 4)) && stack.getCount() == i / 4 + 1, "Ingredient changed at slot " + i);
            }
        }

        var inventory = player.getInventory();
        verifyEquipment(helper, player);
        var menu = new ToolStationMenu(63, inventory);
        menu.getSlot(0).set(new ItemStack(ModItems.MOMS_SPAGHETTI.get()));
        menu.getSlot(1).set(new ItemStack(Items.BEETROOT_SOUP));
        for(int i = 0; i < 36; i++) inventory.setItem(i, new ItemStack(Items.DIRT, 64));
        helper.assertTrue(menu.quickMoveStack(player, menu.inputCount()).isEmpty()
            && menu.getSlot(1).getItem().is(Items.BEETROOT_SOUP), "Full inventory consumed an input");
        inventory.clearContent();
        var output = menu.quickMoveStack(player, menu.inputCount());
        helper.assertTrue(output.is(ModItems.MOMS_SPAGHETTI.get()) && inventory.countItem(Items.BOWL) == 1
            && inventory.countItem(ModItems.MOMS_SPAGHETTI.get()) == 1 && menu.getSlot(1).getItem().isEmpty()
            && menu.quickMoveStack(player, menu.inputCount()).isEmpty(), "Wrong quick-move remainder");

        menu.getSlot(0).set(new ItemStack(ModItems.MOMS_SPAGHETTI.get()));
        menu.getSlot(1).set(new ItemStack(Items.BEETROOT_SOUP));
        var result = menu.getSlot(menu.inputCount());
        var taken = result.remove(1);
        result.onTake(player, taken);
        helper.assertTrue(taken.is(ModItems.MOMS_SPAGHETTI.get()) && inventory.countItem(Items.BOWL) == 2
            && menu.getSlot(1).getItem().isEmpty() && result.getItem().isEmpty(), "Wrong ordinary-click remainder");

        for(var handle : java.util.List.of(Material.STONE, Material.WOOD)) {
            var pick = ToolStacks.createTool(new ToolComposition(Material.STONE, handle, Material.STONE), ToolType.PICKAXE);
            helper.assertValueEqual(pick.getMaxDamage(), handle == Material.STONE ? 465 : 520, "Guide durability");
            pick.set(DataComponents.CUSTOM_NAME, Component.literal("Workshop"));
            var ops = registry.createSerializationContext(net.minecraft.nbt.NbtOps.INSTANCE);
            var encoded = ItemStack.CODEC.encodeStart(ops, pick).getOrThrow();
            helper.assertTrue(ItemStack.isSameItemSameComponents(pick, ItemStack.CODEC.parse(ops, encoded).getOrThrow()),
                "Equipped tool lost data on reload");
        }
    }

    private static void verifyEquipment(GameTestHelper helper, ServerPlayer player) {
        var inventory = player.getInventory();
        var access = ContainerLevelAccess.NULL;
        var menus = java.util.List.of(
            new ToolStationMenu(1, inventory, access, true), new ToolStationMenu(2, inventory),
            new ToolStationMenu(3, inventory, access, false, true),
            new community.masterforge.parts.PartTableMenu(4, inventory, access, false),
            new community.masterforge.parts.PartTableMenu(5, inventory, access, true),
            new community.masterforge.parts.PartStorageMenu(6, inventory, new net.minecraft.world.SimpleContainer(27), false),
            new community.masterforge.parts.PartStorageMenu(7, inventory, new net.minecraft.world.SimpleContainer(27), true),
            new CraftingStationMenu(8, inventory, null, new net.minecraft.world.SimpleContainer(27), access),
            new community.masterforge.smeltery.SmelteryMenu(9, inventory),
            new community.masterforge.smeltery.SearedFurnaceMenu(10, inventory),
            new community.masterforge.gadget.WoodenHopperMenu(11, inventory));
        var items = java.util.List.of(Items.IRON_HELMET, Items.IRON_CHESTPLATE, Items.IRON_LEGGINGS, Items.IRON_BOOTS, Items.SHIELD);
        var types = java.util.List.of(EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET, EquipmentSlot.OFFHAND);
        for (var menu : menus) {
            inventory.clearContent();
            int first = menu.slots.size() - 5;
            int bag = menu.findSlot(inventory, 9).orElseThrow();
            for (int i = 0; i < types.size(); i++) {
                var gear = menu.getSlot(first + i);
                helper.assertTrue(gear.mayPlace(new ItemStack(Items.STONE)) == (i == 4), "Equipment filters");
                inventory.setItem(9, new ItemStack(items.get(i)));
                helper.assertTrue(!menu.quickMoveStack(player, bag).isEmpty() && menu.getSlot(bag).getItem().isEmpty()
                    && player.getItemBySlot(types.get(i)).is(items.get(i)), "Equip " + types.get(i) + " in " + menu);
                helper.assertTrue(!menu.quickMoveStack(player, first + i).isEmpty() && !gear.hasItem()
                    && inventory.getItem(9).is(items.get(i)), "Unequip " + types.get(i));
            }
            var helmet = new ItemStack(Items.IRON_HELMET);
            player.setItemSlot(EquipmentSlot.HEAD, helmet);
            for (int i = 0; i < 36; i++) inventory.setItem(i, new ItemStack(Items.DIRT, 64));
            helper.assertTrue(menu.quickMoveStack(player, first).isEmpty() && menu.getSlot(first).hasItem(), "Full inventory");
            inventory.setItem(9, ItemStack.EMPTY);
            helmet.enchant(player.registryAccess().lookupOrThrow(Registries.ENCHANTMENT).getOrThrow(Enchantments.BINDING_CURSE), 1);
            helper.assertTrue(menu.quickMoveStack(player, first).isEmpty() && !menu.getSlot(first).mayPickup(player), "Binding curse");
        }
        inventory.clearContent();
        System.out.println("WORKSHOP_EQUIPMENT_PASSED menus=" + menus.size());
    }
}
