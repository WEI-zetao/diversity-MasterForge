package community.masterforge.tool;

import com.mojang.serialization.Codec;
import java.util.Optional;
import com.mojang.serialization.codecs.RecordCodecBuilder;

/** Tools use three material slots with an optional fourth part. */
public record ToolComposition(Material head, Material handle, Material binding, Optional<Material> fourth) {
    public static final Codec<ToolComposition> CODEC = RecordCodecBuilder.create(instance -> instance.group(
        Material.CODEC.fieldOf("head").forGetter(ToolComposition::head),
        Material.CODEC.fieldOf("handle").forGetter(ToolComposition::handle),
        Material.CODEC.fieldOf("binding").forGetter(ToolComposition::binding),
        Material.CODEC.optionalFieldOf("fourth_part").forGetter(ToolComposition::fourth)
    ).apply(instance, ToolComposition::new));

    public ToolComposition(Material head, Material handle, Material binding) {
        this(head, handle, binding, Optional.empty());
    }

    public Material material(int slot) {
        return switch (slot) {
            case 0 -> handle;
            case 1 -> head;
            case 2 -> binding;
            case 3 -> fourthOrBinding();
            default -> throw new IllegalArgumentException("Invalid part slot " + slot);
        };
    }

    public ToolComposition replace(int slot, Material material) {
        return switch(slot) {
            case 0 -> new ToolComposition(head, material, binding, fourth);
            case 1 -> new ToolComposition(material, handle, binding, fourth);
            case 2 -> new ToolComposition(head, handle, material, fourth);
            case 3 -> withFourth(material);
            default -> throw new IllegalArgumentException("Invalid tool part slot: " + slot);
        };
    }

    public Material fourthOrBinding() { return fourth.orElse(binding); }

    public ToolComposition withFourth(Material material) {
        return new ToolComposition(head, handle, binding, Optional.of(material));
    }

    public boolean contains(Material material) {
        return head.equals(material) || handle.equals(material) || binding.equals(material) || fourth.filter(material::equals).isPresent();
    }

    public static final int MAX_OVERSLIME = 150;

    public int durability() {
        return Math.max(1, Math.round((head.headDurability() + binding.extraDurability()) * handle.handleMultiplier())
            + handle.handleDurability());
    }
}
