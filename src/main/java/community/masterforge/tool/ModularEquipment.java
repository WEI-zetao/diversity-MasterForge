package community.masterforge.tool;

import community.masterforge.power.PowerCell;
import community.masterforge.registry.ModDataComponents;
import java.util.function.Consumer;
import net.minecraft.network.chat.Component;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.component.TooltipDisplay;
import net.minecraft.world.item.context.UseOnContext;

/** Shared durability display, charging and part details for modular equipment. */
public abstract class ModularEquipment extends Item {
    protected ModularEquipment(Properties properties) { super(properties); }

    public abstract EquipmentDefinition definition();

    protected static InteractionResult tryCharge(UseOnContext context) {
        if (context.getPlayer() == null || !context.getPlayer().isShiftKeyDown()
                || context.getItemInHand().getOrDefault(ModDataComponents.BROKEN.get(), false)) return InteractionResult.PASS;
        return PowerCell.charge(context);
    }

    @Override
    public boolean isBarVisible(ItemStack stack) {
        return PowerCell.usableCharge(stack) > 0 || super.isBarVisible(stack);
    }

    @Override
    public int getBarWidth(ItemStack stack) {
        int energy = PowerCell.usableCharge(stack);
        if (energy <= 0) return super.getBarWidth(stack);
        int capacity = PowerCell.capacitorCapacity(stack);
        return capacity > 0 ? Math.ceilDiv(13 * Math.min(energy, capacity), capacity) : super.getBarWidth(stack);
    }

    @Override
    public int getBarColor(ItemStack stack) {
        return PowerCell.usableCharge(stack) > 0 ? 0xFF3030 : super.getBarColor(stack);
    }

    private static java.util.function.BooleanSupplier tooltipDetails = () -> false;

    public static void setTooltipDetails(java.util.function.BooleanSupplier details) {
        tooltipDetails = details;
    }

    private static void appendOverslimeTooltip(ItemStack stack, Consumer<Component> output) {
        int shield = stack.getOrDefault(ModDataComponents.OVERSLIME.get(), 0);
        var parts = stack.get(ModDataComponents.COMPOSITION.get());
        if (parts != null && (shield > 0 || TraitLevels.of(stack).startingOverslime() > 0)) {
            output.accept(Component.translatable("tooltip.masterforge.overslime_charge", shield, TraitLevels.of(stack).overslimeCapacity()));
        }
    }

    static int absorbOverslime(ItemStack stack, int damage) {
        if (damage <= 0) return damage;
        int shield = stack.getOrDefault(ModDataComponents.OVERSLIME.get(), 0);
        int absorbed = Math.min(shield, damage);
        if (absorbed == 0) return damage;
        if (absorbed == shield) stack.remove(ModDataComponents.OVERSLIME.get());
        else stack.set(ModDataComponents.OVERSLIME.get(), shield - absorbed);
        return damage - absorbed;
    }

    private static Component partName(Material material, ToolPartItem.Kind kind) {
        return ToolPartItem.partName(material, kind).withColor(material.color());
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, TooltipDisplay display,
                                Consumer<Component> output, TooltipFlag flag) {
        appendOverslimeTooltip(stack, output);
        PowerCell.tooltip(stack, output);
        switch (stack.getOrDefault(ModDataComponents.AE_UPGRADE.get(), 0)) {
            case 1 -> output.accept(Component.translatable("tooltip.masterforge.certus_upgrade"));
            case 2 -> output.accept(Component.translatable("tooltip.masterforge.fluix_upgrade"));
            default -> { }
        }
        ToolComposition composition = stack.get(ModDataComponents.COMPOSITION.get());
        boolean shift = tooltipDetails.getAsBoolean();
        boolean details = flag.isAdvanced() || shift;
        if (composition != null && !shift) MaterialTraits.addTooltips(stack, composition, output);
        if (composition != null && details) {
            if (this instanceof ModularArmor armor) {
                var names = armor.definition().parts().stream()
                    .map(part -> partName(ArmorDefinition.material(composition, part.item()), part.item())).toArray();
                output.accept(Component.translatable("tooltip.masterforge.parts", names));
            } else if (this instanceof ModularTool tool) {
                var type = tool.type;
                var head = partName(composition.head(), type.head());
                var handle = partName(composition.handle(), type.handle());
                if (type.extra() == null) output.accept(Component.translatable("tooltip.masterforge.two_parts", head, handle));
                else output.accept(Component.translatable("tooltip.masterforge.parts", head, handle,
                    partName(composition.binding(), type.extra())));
                if (type.parts().size() > 3) composition.fourth().ifPresent(plate -> output.accept(Component.translatable(
                    "tooltip.masterforge.fourth_part", partName(plate, type.parts().get(3)))));
            }
            var modifiers = ToolModifiers.of(stack);
            int mossLevel = TraitLevels.of(stack).strength(ToolModifiers.Upgrade.MENDING_MOSS);
            if(mossLevel > 0) output.accept(Component.translatable("tooltip.masterforge.moss_xp",
                stack.getOrDefault(ModDataComponents.MOSS_XP.get(), 0), MendingMoss.capacity(mossLevel)));
            var fortified = stack.get(ModDataComponents.FORTIFIED_MATERIAL.get());
            if(fortified != null) output.accept(Component.translatable("tooltip.masterforge.fortified",
                fortified.coloredName()));
            output.accept(modifiers.slots(stack, composition));
            output.accept(modifiers.abilitySlots(stack));
        }
        if (composition != null) {
            TraitLevels.of(stack).displayUpgrades(output);
            if (!details) output.accept(Component.translatable("tooltip.masterforge.shift_details"));
        }
        if(stack.getOrDefault(ModDataComponents.BROKEN.get(), false)) {
            output.accept(Component.translatable(this instanceof ModularArmor
                ? "tooltip.masterforge.armor_broken" : "tooltip.masterforge.broken"));
        } else {
            output.accept(Component.translatable("tooltip.masterforge.durability", stack.getMaxDamage() - stack.getDamageValue(), stack.getMaxDamage()));
        }
    }
}
