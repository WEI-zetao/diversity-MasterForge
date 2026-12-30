package community.masterforge.registry;

import static community.masterforge.registry.ModRegistries.ITEMS;

import community.masterforge.MasterForge;
import community.masterforge.parts.MaterialShardItem;
import community.masterforge.parts.PatternItem;
import community.masterforge.smeltery.CastItem;
import community.masterforge.tool.Material;
import community.masterforge.tool.ToolPartItem;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.List;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.registries.DeferredItem;

public final class ModParts {
    private ModParts() {}

    // TEXTURE_REWORK[masterforge:wood_shovel_head]: replace provisional tinted part artwork.
    // TEXTURE_REWORK[masterforge:wood_small_blade]: replace provisional tinted part artwork.
    // TEXTURE_REWORK[masterforge:stone_shovel_head]: replace provisional tinted part artwork.
    // TEXTURE_REWORK[masterforge:stone_small_blade]: replace provisional tinted part artwork.
    // TEXTURE_REWORK[masterforge:iron_shovel_head]: replace provisional tinted part artwork.
    // TEXTURE_REWORK[masterforge:iron_small_blade]: replace provisional tinted part artwork.
    // TEXTURE_REWORK[masterforge:flint_shovel_head]: replace provisional tinted part artwork.
    // TEXTURE_REWORK[masterforge:flint_small_blade]: replace provisional tinted part artwork.
    // TEXTURE_REWORK[masterforge:bone_shovel_head]: replace provisional tinted part artwork.
    // TEXTURE_REWORK[masterforge:bone_small_blade]: replace provisional tinted part artwork.
    // TEXTURE_REWORK[masterforge:wood_axe_head]: replace provisional tinted axe head.
    // TEXTURE_REWORK[masterforge:stone_axe_head]: replace provisional tinted axe head.
    // TEXTURE_REWORK[masterforge:iron_axe_head]: replace provisional tinted axe head.
    // TEXTURE_REWORK[masterforge:flint_axe_head]: replace provisional tinted axe head.
    // TEXTURE_REWORK[masterforge:bone_axe_head]: replace provisional tinted axe head.
    // TEXTURE_REWORK[masterforge:wood_head]: replace tinted prototype part artwork.
    // TEXTURE_REWORK[masterforge:wood_handle]: replace tinted prototype part artwork.
    // TEXTURE_REWORK[masterforge:wood_binding]: replace tinted prototype part artwork.
    // TEXTURE_REWORK[masterforge:stone_head]: replace tinted prototype part artwork.
    // TEXTURE_REWORK[masterforge:stone_handle]: replace tinted prototype part artwork.
    // TEXTURE_REWORK[masterforge:stone_binding]: replace tinted prototype part artwork.
    // TEXTURE_REWORK[masterforge:iron_head]: replace tinted prototype part artwork.
    // TEXTURE_REWORK[masterforge:iron_handle]: replace tinted prototype part artwork.
    // TEXTURE_REWORK[masterforge:iron_binding]: replace tinted prototype part artwork.
    // TEXTURE_REWORK[masterforge:flint_head]: replace tinted prototype artwork.
    // TEXTURE_REWORK[masterforge:flint_handle]: replace tinted prototype artwork.
    // TEXTURE_REWORK[masterforge:flint_binding]: replace tinted prototype artwork.
    // TEXTURE_REWORK[masterforge:bone_head]: replace tinted prototype artwork.
    // TEXTURE_REWORK[masterforge:bone_handle]: replace tinted prototype artwork.
    // TEXTURE_REWORK[masterforge:bone_binding]: replace tinted prototype artwork.
    // TEXTURE_REWORK[masterforge:cactus_head]: replace provisional tinted part artwork.
    // TEXTURE_REWORK[masterforge:cactus_handle]: replace provisional tinted part artwork.
    // TEXTURE_REWORK[masterforge:cactus_binding]: replace provisional tinted part artwork.
    // TEXTURE_REWORK[masterforge:cactus_axe_head]: replace provisional tinted part artwork.
    // TEXTURE_REWORK[masterforge:cactus_shovel_head]: replace provisional tinted part artwork.
    // TEXTURE_REWORK[masterforge:cactus_small_blade]: replace provisional tinted part artwork.
    // TEXTURE_REWORK[masterforge:paper_head]: replace provisional tinted part artwork.
    // TEXTURE_REWORK[masterforge:paper_handle]: replace provisional tinted part artwork.
    // TEXTURE_REWORK[masterforge:paper_binding]: replace provisional tinted part artwork.
    // TEXTURE_REWORK[masterforge:paper_axe_head]: replace provisional tinted part artwork.
    // TEXTURE_REWORK[masterforge:paper_shovel_head]: replace provisional tinted part artwork.
    // TEXTURE_REWORK[masterforge:paper_small_blade]: replace provisional tinted part artwork.
    // TEXTURE_REWORK[masterforge:sponge_head]: replace provisional tinted part artwork.
    // TEXTURE_REWORK[masterforge:sponge_handle]: replace provisional tinted part artwork.
    // TEXTURE_REWORK[masterforge:sponge_binding]: replace provisional tinted part artwork.
    // TEXTURE_REWORK[masterforge:sponge_axe_head]: replace provisional tinted part artwork.
    // TEXTURE_REWORK[masterforge:sponge_shovel_head]: replace provisional tinted part artwork.
    // TEXTURE_REWORK[masterforge:sponge_small_blade]: replace provisional tinted part artwork.
    // TEXTURE_REWORK[masterforge:wood_repair_kit]: replace provisional repair kit sprite.
    // TEXTURE_REWORK[masterforge:stone_repair_kit]: replace provisional repair kit sprite.
    // TEXTURE_REWORK[masterforge:flint_repair_kit]: replace provisional repair kit sprite.
    // TEXTURE_REWORK[masterforge:bone_repair_kit]: replace provisional repair kit sprite.
    // TEXTURE_REWORK[masterforge:iron_repair_kit]: replace provisional repair kit sprite.
    // TEXTURE_REWORK[masterforge:cactus_repair_kit]: replace provisional repair kit sprite.
    // TEXTURE_REWORK[masterforge:paper_repair_kit]: replace provisional repair kit sprite.
    // TEXTURE_REWORK[masterforge:sponge_repair_kit]: replace provisional repair kit sprite.
    static final List<DeferredItem<ToolPartItem>> PARTS = new ArrayList<>();
    // TEXTURE_REWORK[masterforge:head_pattern]: replace the silhouette for this stencil.
    // TEXTURE_REWORK[masterforge:handle_pattern]: replace the silhouette for this stencil.
    // TEXTURE_REWORK[masterforge:binding_pattern]: replace the silhouette for this stencil.
    // TEXTURE_REWORK[masterforge:axe_head_pattern]: replace the silhouette for this stencil.
    // TEXTURE_REWORK[masterforge:shovel_head_pattern]: replace the silhouette for this stencil.
    // TEXTURE_REWORK[masterforge:small_blade_pattern]: replace the silhouette for this stencil.
    // TEXTURE_REWORK[masterforge:repair_kit_pattern]: replace repair kit stencil silhouette.
    static final EnumMap<ToolPartItem.Kind, DeferredItem<PatternItem>> PATTERNS =
        new EnumMap<>(ToolPartItem.Kind.class);
    // TEXTURE_REWORK[masterforge:copper_head]: revise copper pickaxe head.
    // TEXTURE_REWORK[masterforge:copper_handle]: revise copper handle.
    // TEXTURE_REWORK[masterforge:copper_binding]: revise copper binding.
    // TEXTURE_REWORK[masterforge:copper_axe_head]: revise copper axe head.
    // TEXTURE_REWORK[masterforge:copper_shovel_head]: revise copper shovel head.
    // TEXTURE_REWORK[masterforge:copper_small_blade]: revise copper sword blade.
    // TEXTURE_REWORK[masterforge:copper_repair_kit]: revise copper sharpening kit.
    // TEXTURE_REWORK[masterforge:bronze_head]: revise bronze pickaxe head.
    // TEXTURE_REWORK[masterforge:bronze_handle]: revise bronze handle.
    // TEXTURE_REWORK[masterforge:bronze_binding]: revise bronze binding.
    // TEXTURE_REWORK[masterforge:bronze_axe_head]: revise bronze axe head.
    // TEXTURE_REWORK[masterforge:bronze_shovel_head]: revise bronze shovel head.
    // TEXTURE_REWORK[masterforge:bronze_small_blade]: revise bronze sword blade.
    // TEXTURE_REWORK[masterforge:bronze_repair_kit]: revise bronze sharpening kit.
    // TEXTURE_REWORK[masterforge:obsidian_head]: revise this tinted tool part.
    // TEXTURE_REWORK[masterforge:obsidian_handle]: revise this tinted tool part.
    // TEXTURE_REWORK[masterforge:obsidian_binding]: revise this tinted tool part.
    // TEXTURE_REWORK[masterforge:obsidian_axe_head]: revise this tinted tool part.
    // TEXTURE_REWORK[masterforge:obsidian_shovel_head]: revise this tinted tool part.
    // TEXTURE_REWORK[masterforge:obsidian_small_blade]: revise this tinted tool part.
    // TEXTURE_REWORK[masterforge:obsidian_repair_kit]: revise this tinted tool part.
    // TEXTURE_REWORK[masterforge:prismarine_head]: revise this tinted tool part.
    // TEXTURE_REWORK[masterforge:prismarine_handle]: revise this tinted tool part.
    // TEXTURE_REWORK[masterforge:prismarine_binding]: revise this tinted tool part.
    // TEXTURE_REWORK[masterforge:prismarine_axe_head]: revise this tinted tool part.
    // TEXTURE_REWORK[masterforge:prismarine_shovel_head]: revise this tinted tool part.
    // TEXTURE_REWORK[masterforge:prismarine_small_blade]: revise this tinted tool part.
    // TEXTURE_REWORK[masterforge:prismarine_repair_kit]: revise this tinted tool part.
    // TEXTURE_REWORK[masterforge:netherrack_head]: revise this tinted tool part.
    // TEXTURE_REWORK[masterforge:netherrack_handle]: revise this tinted tool part.
    // TEXTURE_REWORK[masterforge:netherrack_binding]: revise this tinted tool part.
    // TEXTURE_REWORK[masterforge:netherrack_axe_head]: revise this tinted tool part.
    // TEXTURE_REWORK[masterforge:netherrack_shovel_head]: revise this tinted tool part.
    // TEXTURE_REWORK[masterforge:netherrack_small_blade]: revise this tinted tool part.
    // TEXTURE_REWORK[masterforge:netherrack_repair_kit]: revise this tinted tool part.
    // TEXTURE_REWORK[masterforge:firewood_head]: revise the firewood tool-part sprite.
    // TEXTURE_REWORK[masterforge:firewood_handle]: revise the firewood tool-part sprite.
    // TEXTURE_REWORK[masterforge:firewood_binding]: revise the firewood tool-part sprite.
    // TEXTURE_REWORK[masterforge:firewood_axe_head]: revise the firewood tool-part sprite.
    // TEXTURE_REWORK[masterforge:firewood_shovel_head]: revise the firewood tool-part sprite.
    // TEXTURE_REWORK[masterforge:firewood_small_blade]: revise the firewood tool-part sprite.
    // TEXTURE_REWORK[masterforge:firewood_repair_kit]: revise the firewood tool-part sprite.
    // TEXTURE_REWORK[masterforge:hammer_head_pattern]: revise the template silhouette.
    // TEXTURE_REWORK[masterforge:hammer_head_cast]: revise the cast silhouette.
    // TEXTURE_REWORK[masterforge:bone_hammer_head]: revise the material-specific part sprite.
    // TEXTURE_REWORK[masterforge:bronze_hammer_head]: revise the material-specific part sprite.
    // TEXTURE_REWORK[masterforge:cactus_hammer_head]: revise the material-specific part sprite.
    // TEXTURE_REWORK[masterforge:copper_hammer_head]: revise the material-specific part sprite.
    // TEXTURE_REWORK[masterforge:firewood_hammer_head]: revise the material-specific part sprite.
    // TEXTURE_REWORK[masterforge:flint_hammer_head]: revise the material-specific part sprite.
    // TEXTURE_REWORK[masterforge:iron_hammer_head]: revise the material-specific part sprite.
    // TEXTURE_REWORK[masterforge:netherrack_hammer_head]: revise the material-specific part sprite.
    // TEXTURE_REWORK[masterforge:obsidian_hammer_head]: revise the material-specific part sprite.
    // TEXTURE_REWORK[masterforge:paper_hammer_head]: revise the material-specific part sprite.
    // TEXTURE_REWORK[masterforge:prismarine_hammer_head]: revise the material-specific part sprite.
    // TEXTURE_REWORK[masterforge:sponge_hammer_head]: revise the material-specific part sprite.
    // TEXTURE_REWORK[masterforge:stone_hammer_head]: revise the material-specific part sprite.
    // TEXTURE_REWORK[masterforge:wood_hammer_head]: revise the material-specific part sprite.
    // TEXTURE_REWORK[masterforge:tough_handle_pattern]: revise the template silhouette.
    // TEXTURE_REWORK[masterforge:tough_handle_cast]: revise the cast silhouette.
    // TEXTURE_REWORK[masterforge:bone_tough_handle]: revise the material-specific part sprite.
    // TEXTURE_REWORK[masterforge:bronze_tough_handle]: revise the material-specific part sprite.
    // TEXTURE_REWORK[masterforge:cactus_tough_handle]: revise the material-specific part sprite.
    // TEXTURE_REWORK[masterforge:copper_tough_handle]: revise the material-specific part sprite.
    // TEXTURE_REWORK[masterforge:firewood_tough_handle]: revise the material-specific part sprite.
    // TEXTURE_REWORK[masterforge:flint_tough_handle]: revise the material-specific part sprite.
    // TEXTURE_REWORK[masterforge:iron_tough_handle]: revise the material-specific part sprite.
    // TEXTURE_REWORK[masterforge:netherrack_tough_handle]: revise the material-specific part sprite.
    // TEXTURE_REWORK[masterforge:obsidian_tough_handle]: revise the material-specific part sprite.
    // TEXTURE_REWORK[masterforge:paper_tough_handle]: revise the material-specific part sprite.
    // TEXTURE_REWORK[masterforge:prismarine_tough_handle]: revise the material-specific part sprite.
    // TEXTURE_REWORK[masterforge:sponge_tough_handle]: revise the material-specific part sprite.
    // TEXTURE_REWORK[masterforge:stone_tough_handle]: revise the material-specific part sprite.
    // TEXTURE_REWORK[masterforge:wood_tough_handle]: revise the material-specific part sprite.
    // TEXTURE_REWORK[masterforge:large_plate_pattern]: revise the template silhouette.
    // TEXTURE_REWORK[masterforge:large_plate_cast]: revise the cast silhouette.
    // TEXTURE_REWORK[masterforge:bone_large_plate]: revise the material-specific part sprite.
    // TEXTURE_REWORK[masterforge:bronze_large_plate]: revise the material-specific part sprite.
    // TEXTURE_REWORK[masterforge:cactus_large_plate]: revise the material-specific part sprite.
    // TEXTURE_REWORK[masterforge:copper_large_plate]: revise the material-specific part sprite.
    // TEXTURE_REWORK[masterforge:firewood_large_plate]: revise the material-specific part sprite.
    // TEXTURE_REWORK[masterforge:flint_large_plate]: revise the material-specific part sprite.
    // TEXTURE_REWORK[masterforge:iron_large_plate]: revise the material-specific part sprite.
    // TEXTURE_REWORK[masterforge:netherrack_large_plate]: revise the material-specific part sprite.
    // TEXTURE_REWORK[masterforge:obsidian_large_plate]: revise the material-specific part sprite.
    // TEXTURE_REWORK[masterforge:paper_large_plate]: revise the material-specific part sprite.
    // TEXTURE_REWORK[masterforge:prismarine_large_plate]: revise the material-specific part sprite.
    // TEXTURE_REWORK[masterforge:sponge_large_plate]: revise the material-specific part sprite.
    // TEXTURE_REWORK[masterforge:stone_large_plate]: revise the material-specific part sprite.
    // TEXTURE_REWORK[masterforge:wood_large_plate]: revise the material-specific part sprite.
    // TEXTURE_REWORK[masterforge:excavator_head_pattern]: revise the template silhouette.
    // TEXTURE_REWORK[masterforge:excavator_head_cast]: revise the cast silhouette.
    // TEXTURE_REWORK[masterforge:bone_excavator_head]: revise the material-specific part sprite.
    // TEXTURE_REWORK[masterforge:bronze_excavator_head]: revise the material-specific part sprite.
    // TEXTURE_REWORK[masterforge:cactus_excavator_head]: revise the material-specific part sprite.
    // TEXTURE_REWORK[masterforge:copper_excavator_head]: revise the material-specific part sprite.
    // TEXTURE_REWORK[masterforge:firewood_excavator_head]: revise the material-specific part sprite.
    // TEXTURE_REWORK[masterforge:flint_excavator_head]: revise the material-specific part sprite.
    // TEXTURE_REWORK[masterforge:iron_excavator_head]: revise the material-specific part sprite.
    // TEXTURE_REWORK[masterforge:netherrack_excavator_head]: revise the material-specific part sprite.
    // TEXTURE_REWORK[masterforge:obsidian_excavator_head]: revise the material-specific part sprite.
    // TEXTURE_REWORK[masterforge:paper_excavator_head]: revise the material-specific part sprite.
    // TEXTURE_REWORK[masterforge:prismarine_excavator_head]: revise the material-specific part sprite.
    // TEXTURE_REWORK[masterforge:sponge_excavator_head]: revise the material-specific part sprite.
    // TEXTURE_REWORK[masterforge:stone_excavator_head]: revise the material-specific part sprite.
    // TEXTURE_REWORK[masterforge:wood_excavator_head]: revise the material-specific part sprite.
    // TEXTURE_REWORK[masterforge:tough_binding_pattern]: revise the template silhouette.
    // TEXTURE_REWORK[masterforge:tough_binding_cast]: revise the cast silhouette.
    // TEXTURE_REWORK[masterforge:bone_tough_binding]: revise the material-specific part sprite.
    // TEXTURE_REWORK[masterforge:bronze_tough_binding]: revise the material-specific part sprite.
    // TEXTURE_REWORK[masterforge:cactus_tough_binding]: revise the material-specific part sprite.
    // TEXTURE_REWORK[masterforge:copper_tough_binding]: revise the material-specific part sprite.
    // TEXTURE_REWORK[masterforge:firewood_tough_binding]: revise the material-specific part sprite.
    // TEXTURE_REWORK[masterforge:flint_tough_binding]: revise the material-specific part sprite.
    // TEXTURE_REWORK[masterforge:iron_tough_binding]: revise the material-specific part sprite.
    // TEXTURE_REWORK[masterforge:netherrack_tough_binding]: revise the material-specific part sprite.
    // TEXTURE_REWORK[masterforge:obsidian_tough_binding]: revise the material-specific part sprite.
    // TEXTURE_REWORK[masterforge:paper_tough_binding]: revise the material-specific part sprite.
    // TEXTURE_REWORK[masterforge:prismarine_tough_binding]: revise the material-specific part sprite.
    // TEXTURE_REWORK[masterforge:sponge_tough_binding]: revise the material-specific part sprite.
    // TEXTURE_REWORK[masterforge:stone_tough_binding]: revise the material-specific part sprite.
    // TEXTURE_REWORK[masterforge:wood_tough_binding]: revise the material-specific part sprite.
    // TEXTURE_REWORK[masterforge:broad_axe_head_pattern]: revise the template silhouette.
    // TEXTURE_REWORK[masterforge:broad_axe_head_cast]: revise the cast silhouette.
    // TEXTURE_REWORK[masterforge:bone_broad_axe_head]: revise the material-specific part sprite.
    // TEXTURE_REWORK[masterforge:bronze_broad_axe_head]: revise the material-specific part sprite.
    // TEXTURE_REWORK[masterforge:cactus_broad_axe_head]: revise the material-specific part sprite.
    // TEXTURE_REWORK[masterforge:copper_broad_axe_head]: revise the material-specific part sprite.
    // TEXTURE_REWORK[masterforge:firewood_broad_axe_head]: revise the material-specific part sprite.
    // TEXTURE_REWORK[masterforge:flint_broad_axe_head]: revise the material-specific part sprite.
    // TEXTURE_REWORK[masterforge:iron_broad_axe_head]: revise the material-specific part sprite.
    // TEXTURE_REWORK[masterforge:netherrack_broad_axe_head]: revise the material-specific part sprite.
    // TEXTURE_REWORK[masterforge:obsidian_broad_axe_head]: revise the material-specific part sprite.
    // TEXTURE_REWORK[masterforge:paper_broad_axe_head]: revise the material-specific part sprite.
    // TEXTURE_REWORK[masterforge:prismarine_broad_axe_head]: revise the material-specific part sprite.
    // TEXTURE_REWORK[masterforge:sponge_broad_axe_head]: revise the material-specific part sprite.
    // TEXTURE_REWORK[masterforge:stone_broad_axe_head]: revise the material-specific part sprite.
    // TEXTURE_REWORK[masterforge:wood_broad_axe_head]: revise the material-specific part sprite.
    // TEXTURE_REWORK[masterforge:large_blade_pattern]: revise the template silhouette.
    // TEXTURE_REWORK[masterforge:large_blade_cast]: revise the cast silhouette.
    // TEXTURE_REWORK[masterforge:bone_large_blade]: revise the material-specific part sprite.
    // TEXTURE_REWORK[masterforge:bronze_large_blade]: revise the material-specific part sprite.
    // TEXTURE_REWORK[masterforge:cactus_large_blade]: revise the material-specific part sprite.
    // TEXTURE_REWORK[masterforge:copper_large_blade]: revise the material-specific part sprite.
    // TEXTURE_REWORK[masterforge:firewood_large_blade]: revise the material-specific part sprite.
    // TEXTURE_REWORK[masterforge:flint_large_blade]: revise the material-specific part sprite.
    // TEXTURE_REWORK[masterforge:iron_large_blade]: revise the material-specific part sprite.
    // TEXTURE_REWORK[masterforge:netherrack_large_blade]: revise the material-specific part sprite.
    // TEXTURE_REWORK[masterforge:obsidian_large_blade]: revise the material-specific part sprite.
    // TEXTURE_REWORK[masterforge:paper_large_blade]: revise the material-specific part sprite.
    // TEXTURE_REWORK[masterforge:prismarine_large_blade]: revise the material-specific part sprite.
    // TEXTURE_REWORK[masterforge:sponge_large_blade]: revise the material-specific part sprite.
    // TEXTURE_REWORK[masterforge:stone_large_blade]: revise the material-specific part sprite.
    // TEXTURE_REWORK[masterforge:wood_large_blade]: revise the material-specific part sprite.
    // TEXTURE_REWORK[masterforge:kama_head_pattern]: revise the silhouette.
    // TEXTURE_REWORK[masterforge:kama_head_cast]: revise the silhouette.
    // TEXTURE_REWORK[masterforge:bone_kama_head]: revise the material-specific part sprite.
    // TEXTURE_REWORK[masterforge:bronze_kama_head]: revise the material-specific part sprite.
    // TEXTURE_REWORK[masterforge:cactus_kama_head]: revise the material-specific part sprite.
    // TEXTURE_REWORK[masterforge:copper_kama_head]: revise the material-specific part sprite.
    // TEXTURE_REWORK[masterforge:firewood_kama_head]: revise the material-specific part sprite.
    // TEXTURE_REWORK[masterforge:flint_kama_head]: revise the material-specific part sprite.
    // TEXTURE_REWORK[masterforge:iron_kama_head]: revise the material-specific part sprite.
    // TEXTURE_REWORK[masterforge:netherrack_kama_head]: revise the material-specific part sprite.
    // TEXTURE_REWORK[masterforge:obsidian_kama_head]: revise the material-specific part sprite.
    // TEXTURE_REWORK[masterforge:paper_kama_head]: revise the material-specific part sprite.
    // TEXTURE_REWORK[masterforge:prismarine_kama_head]: revise the material-specific part sprite.
    // TEXTURE_REWORK[masterforge:sponge_kama_head]: revise the material-specific part sprite.
    // TEXTURE_REWORK[masterforge:stone_kama_head]: revise the material-specific part sprite.
    // TEXTURE_REWORK[masterforge:wood_kama_head]: revise the material-specific part sprite.
    // TEXTURE_REWORK[masterforge:cross_guard_pattern]: revise the silhouette.
    // TEXTURE_REWORK[masterforge:cross_guard_cast]: revise the silhouette.
    // TEXTURE_REWORK[masterforge:bone_cross_guard]: revise the material-specific part sprite.
    // TEXTURE_REWORK[masterforge:bronze_cross_guard]: revise the material-specific part sprite.
    // TEXTURE_REWORK[masterforge:cactus_cross_guard]: revise the material-specific part sprite.
    // TEXTURE_REWORK[masterforge:copper_cross_guard]: revise the material-specific part sprite.
    // TEXTURE_REWORK[masterforge:firewood_cross_guard]: revise the material-specific part sprite.
    // TEXTURE_REWORK[masterforge:flint_cross_guard]: revise the material-specific part sprite.
    // TEXTURE_REWORK[masterforge:iron_cross_guard]: revise the material-specific part sprite.
    // TEXTURE_REWORK[masterforge:netherrack_cross_guard]: revise the material-specific part sprite.
    // TEXTURE_REWORK[masterforge:obsidian_cross_guard]: revise the material-specific part sprite.
    // TEXTURE_REWORK[masterforge:paper_cross_guard]: revise the material-specific part sprite.
    // TEXTURE_REWORK[masterforge:prismarine_cross_guard]: revise the material-specific part sprite.
    // TEXTURE_REWORK[masterforge:sponge_cross_guard]: revise the material-specific part sprite.
    // TEXTURE_REWORK[masterforge:stone_cross_guard]: revise the material-specific part sprite.
    // TEXTURE_REWORK[masterforge:wood_cross_guard]: revise the material-specific part sprite.
    // TEXTURE_REWORK[masterforge:sign_head_pattern]: revise the silhouette.
    // TEXTURE_REWORK[masterforge:sign_head_cast]: revise the silhouette.
    // TEXTURE_REWORK[masterforge:bone_sign_head]: revise the material-specific part sprite.
    // TEXTURE_REWORK[masterforge:bronze_sign_head]: revise the material-specific part sprite.
    // TEXTURE_REWORK[masterforge:cactus_sign_head]: revise the material-specific part sprite.
    // TEXTURE_REWORK[masterforge:copper_sign_head]: revise the material-specific part sprite.
    // TEXTURE_REWORK[masterforge:firewood_sign_head]: revise the material-specific part sprite.
    // TEXTURE_REWORK[masterforge:flint_sign_head]: revise the material-specific part sprite.
    // TEXTURE_REWORK[masterforge:iron_sign_head]: revise the material-specific part sprite.
    // TEXTURE_REWORK[masterforge:netherrack_sign_head]: revise the material-specific part sprite.
    // TEXTURE_REWORK[masterforge:obsidian_sign_head]: revise the material-specific part sprite.
    // TEXTURE_REWORK[masterforge:paper_sign_head]: revise the material-specific part sprite.
    // TEXTURE_REWORK[masterforge:prismarine_sign_head]: revise the material-specific part sprite.
    // TEXTURE_REWORK[masterforge:sponge_sign_head]: revise the material-specific part sprite.
    // TEXTURE_REWORK[masterforge:stone_sign_head]: revise the material-specific part sprite.
    // TEXTURE_REWORK[masterforge:wood_sign_head]: revise the material-specific part sprite.
    // TEXTURE_REWORK[masterforge:pan_head_pattern]: revise the silhouette.
    // TEXTURE_REWORK[masterforge:pan_head_cast]: revise the silhouette.
    // TEXTURE_REWORK[masterforge:bone_pan_head]: revise the material-specific part sprite.
    // TEXTURE_REWORK[masterforge:bronze_pan_head]: revise the material-specific part sprite.
    // TEXTURE_REWORK[masterforge:cactus_pan_head]: revise the material-specific part sprite.
    // TEXTURE_REWORK[masterforge:copper_pan_head]: revise the material-specific part sprite.
    // TEXTURE_REWORK[masterforge:firewood_pan_head]: revise the material-specific part sprite.
    // TEXTURE_REWORK[masterforge:flint_pan_head]: revise the material-specific part sprite.
    // TEXTURE_REWORK[masterforge:iron_pan_head]: revise the material-specific part sprite.
    // TEXTURE_REWORK[masterforge:netherrack_pan_head]: revise the material-specific part sprite.
    // TEXTURE_REWORK[masterforge:obsidian_pan_head]: revise the material-specific part sprite.
    // TEXTURE_REWORK[masterforge:paper_pan_head]: revise the material-specific part sprite.
    // TEXTURE_REWORK[masterforge:prismarine_pan_head]: revise the material-specific part sprite.
    // TEXTURE_REWORK[masterforge:sponge_pan_head]: revise the material-specific part sprite.
    // TEXTURE_REWORK[masterforge:stone_pan_head]: revise the material-specific part sprite.
    // TEXTURE_REWORK[masterforge:wood_pan_head]: revise the material-specific part sprite.
    // TEXTURE_REWORK[masterforge:bone_bow_limb]: revise the ranged part silhouette.
    // TEXTURE_REWORK[masterforge:bow_limb_cast]: revise the ranged part silhouette.
    // TEXTURE_REWORK[masterforge:bow_limb_pattern]: revise the ranged part silhouette.
    // TEXTURE_REWORK[masterforge:bowstring_pattern]: revise the ranged part silhouette.
    // TEXTURE_REWORK[masterforge:bronze_bow_limb]: revise the ranged part silhouette.
    // TEXTURE_REWORK[masterforge:cactus_bow_limb]: revise the ranged part silhouette.
    // TEXTURE_REWORK[masterforge:copper_bow_limb]: revise the ranged part silhouette.
    // TEXTURE_REWORK[masterforge:firewood_bow_limb]: revise the ranged part silhouette.
    // TEXTURE_REWORK[masterforge:flint_bow_limb]: revise the ranged part silhouette.
    // TEXTURE_REWORK[masterforge:iron_bow_limb]: revise the ranged part silhouette.
    // TEXTURE_REWORK[masterforge:netherrack_bow_limb]: revise the ranged part silhouette.
    // TEXTURE_REWORK[masterforge:obsidian_bow_limb]: revise the ranged part silhouette.
    // TEXTURE_REWORK[masterforge:paper_bow_limb]: revise the ranged part silhouette.
    // TEXTURE_REWORK[masterforge:prismarine_bow_limb]: revise the ranged part silhouette.
    // TEXTURE_REWORK[masterforge:sponge_bow_limb]: revise the ranged part silhouette.
    // TEXTURE_REWORK[masterforge:stone_bow_limb]: revise the ranged part silhouette.
    // TEXTURE_REWORK[masterforge:wood_bow_limb]: revise the ranged part silhouette.
    // TEXTURE_REWORK[masterforge:string_bowstring]: revise the ranged part silhouette.
    // TEXTURE_REWORK[masterforge:arrow_head_cast]: revise the projectile part silhouette.
    // TEXTURE_REWORK[masterforge:arrow_head_pattern]: revise the projectile part silhouette.
    // TEXTURE_REWORK[masterforge:arrow_shaft_pattern]: revise the projectile part silhouette.
    // TEXTURE_REWORK[masterforge:bone_arrow_head]: revise the projectile part silhouette.
    // TEXTURE_REWORK[masterforge:bone_arrow_shaft]: revise the projectile part silhouette.
    // TEXTURE_REWORK[masterforge:bone_knife_blade]: revise the projectile part silhouette.
    // TEXTURE_REWORK[masterforge:bronze_arrow_head]: revise the projectile part silhouette.
    // TEXTURE_REWORK[masterforge:bronze_knife_blade]: revise the projectile part silhouette.
    // TEXTURE_REWORK[masterforge:cactus_arrow_head]: revise the projectile part silhouette.
    // TEXTURE_REWORK[masterforge:cactus_knife_blade]: revise the projectile part silhouette.
    // TEXTURE_REWORK[masterforge:copper_arrow_head]: revise the projectile part silhouette.
    // TEXTURE_REWORK[masterforge:copper_knife_blade]: revise the projectile part silhouette.
    // TEXTURE_REWORK[masterforge:feather_fletching]: revise the projectile part silhouette.
    // TEXTURE_REWORK[masterforge:firewood_arrow_head]: revise the projectile part silhouette.
    // TEXTURE_REWORK[masterforge:firewood_knife_blade]: revise the projectile part silhouette.
    // TEXTURE_REWORK[masterforge:fletching_pattern]: revise the projectile part silhouette.
    // TEXTURE_REWORK[masterforge:flint_arrow_head]: revise the projectile part silhouette.
    // TEXTURE_REWORK[masterforge:flint_knife_blade]: revise the projectile part silhouette.
    // TEXTURE_REWORK[masterforge:iron_arrow_head]: revise the projectile part silhouette.
    // TEXTURE_REWORK[masterforge:iron_knife_blade]: revise the projectile part silhouette.
    // TEXTURE_REWORK[masterforge:knife_blade_cast]: revise the projectile part silhouette.
    // TEXTURE_REWORK[masterforge:knife_blade_pattern]: revise the projectile part silhouette.
    // TEXTURE_REWORK[masterforge:netherrack_arrow_head]: revise the projectile part silhouette.
    // TEXTURE_REWORK[masterforge:netherrack_knife_blade]: revise the projectile part silhouette.
    // TEXTURE_REWORK[masterforge:obsidian_arrow_head]: revise the projectile part silhouette.
    // TEXTURE_REWORK[masterforge:obsidian_knife_blade]: revise the projectile part silhouette.
    // TEXTURE_REWORK[masterforge:paper_arrow_head]: revise the projectile part silhouette.
    // TEXTURE_REWORK[masterforge:paper_knife_blade]: revise the projectile part silhouette.
    // TEXTURE_REWORK[masterforge:prismarine_arrow_head]: revise the projectile part silhouette.
    // TEXTURE_REWORK[masterforge:prismarine_knife_blade]: revise the projectile part silhouette.
    // TEXTURE_REWORK[masterforge:sponge_arrow_head]: revise the projectile part silhouette.
    // TEXTURE_REWORK[masterforge:sponge_knife_blade]: revise the projectile part silhouette.
    // TEXTURE_REWORK[masterforge:stone_arrow_head]: revise the projectile part silhouette.
    // TEXTURE_REWORK[masterforge:stone_knife_blade]: revise the projectile part silhouette.
    // TEXTURE_REWORK[masterforge:wood_arrow_head]: revise the projectile part silhouette.
    // TEXTURE_REWORK[masterforge:wood_arrow_shaft]: revise the projectile part silhouette.
    // TEXTURE_REWORK[masterforge:wood_knife_blade]: revise the projectile part silhouette.
    // TEXTURE_REWORK[masterforge:vine_bowstring]: revise material-specific ranged part.
    // TEXTURE_REWORK[masterforge:leaf_fletching]: revise material-specific ranged part.
    // TEXTURE_REWORK[masterforge:blaze_arrow_shaft]: revise material-specific ranged part.
    // TEXTURE_REWORK[masterforge:reed_arrow_shaft]: revise material-specific ranged part.
    // TEXTURE_REWORK[masterforge:ice_arrow_shaft]: revise material-specific ranged part.
    // TEXTURE_REWORK[masterforge:end_rod_arrow_shaft]: revise material-specific ranged part.
    // TEXTURE_REWORK[masterforge:cobalt_arrow_head]: revise Nether metal part sprite.
    // TEXTURE_REWORK[masterforge:cobalt_axe_head]: revise Nether metal part sprite.
    // TEXTURE_REWORK[masterforge:cobalt_binding]: revise Nether metal part sprite.
    // TEXTURE_REWORK[masterforge:cobalt_bow_limb]: revise Nether metal part sprite.
    // TEXTURE_REWORK[masterforge:cobalt_broad_axe_head]: revise Nether metal part sprite.
    // TEXTURE_REWORK[masterforge:cobalt_cross_guard]: revise Nether metal part sprite.
    // TEXTURE_REWORK[masterforge:cobalt_excavator_head]: revise Nether metal part sprite.
    // TEXTURE_REWORK[masterforge:cobalt_hammer_head]: revise Nether metal part sprite.
    // TEXTURE_REWORK[masterforge:cobalt_handle]: revise Nether metal part sprite.
    // TEXTURE_REWORK[masterforge:cobalt_head]: revise Nether metal part sprite.
    // TEXTURE_REWORK[masterforge:cobalt_kama_head]: revise Nether metal part sprite.
    // TEXTURE_REWORK[masterforge:cobalt_knife_blade]: revise Nether metal part sprite.
    // TEXTURE_REWORK[masterforge:cobalt_large_plate]: revise Nether metal part sprite.
    // TEXTURE_REWORK[masterforge:cobalt_large_blade]: revise Nether metal part sprite.
    // TEXTURE_REWORK[masterforge:cobalt_pan_head]: revise Nether metal part sprite.
    // TEXTURE_REWORK[masterforge:cobalt_repair_kit]: revise Nether metal part sprite.
    // TEXTURE_REWORK[masterforge:cobalt_shovel_head]: revise Nether metal part sprite.
    // TEXTURE_REWORK[masterforge:cobalt_sign_head]: revise Nether metal part sprite.
    // TEXTURE_REWORK[masterforge:cobalt_small_blade]: revise Nether metal part sprite.
    // TEXTURE_REWORK[masterforge:cobalt_tough_binding]: revise Nether metal part sprite.
    // TEXTURE_REWORK[masterforge:cobalt_tough_handle]: revise Nether metal part sprite.
    // TEXTURE_REWORK[masterforge:manyullyn_arrow_head]: revise Nether metal part sprite.
    // TEXTURE_REWORK[masterforge:manyullyn_axe_head]: revise Nether metal part sprite.
    // TEXTURE_REWORK[masterforge:manyullyn_binding]: revise Nether metal part sprite.
    // TEXTURE_REWORK[masterforge:manyullyn_bow_limb]: revise Nether metal part sprite.
    // TEXTURE_REWORK[masterforge:manyullyn_broad_axe_head]: revise Nether metal part sprite.
    // TEXTURE_REWORK[masterforge:manyullyn_cross_guard]: revise Nether metal part sprite.
    // TEXTURE_REWORK[masterforge:manyullyn_excavator_head]: revise Nether metal part sprite.
    // TEXTURE_REWORK[masterforge:manyullyn_hammer_head]: revise Nether metal part sprite.
    // TEXTURE_REWORK[masterforge:manyullyn_handle]: revise Nether metal part sprite.
    // TEXTURE_REWORK[masterforge:manyullyn_head]: revise Nether metal part sprite.
    // TEXTURE_REWORK[masterforge:manyullyn_kama_head]: revise Nether metal part sprite.
    // TEXTURE_REWORK[masterforge:manyullyn_knife_blade]: revise Nether metal part sprite.
    // TEXTURE_REWORK[masterforge:manyullyn_large_plate]: revise Nether metal part sprite.
    // TEXTURE_REWORK[masterforge:manyullyn_large_blade]: revise Nether metal part sprite.
    // TEXTURE_REWORK[masterforge:manyullyn_pan_head]: revise Nether metal part sprite.
    // TEXTURE_REWORK[masterforge:manyullyn_repair_kit]: revise Nether metal part sprite.
    // TEXTURE_REWORK[masterforge:manyullyn_shovel_head]: revise Nether metal part sprite.
    // TEXTURE_REWORK[masterforge:manyullyn_sign_head]: revise Nether metal part sprite.
    // TEXTURE_REWORK[masterforge:manyullyn_small_blade]: revise Nether metal part sprite.
    // TEXTURE_REWORK[masterforge:manyullyn_tough_binding]: revise Nether metal part sprite.
    // TEXTURE_REWORK[masterforge:manyullyn_tough_handle]: revise Nether metal part sprite.
    static final EnumMap<ToolPartItem.Kind, DeferredItem<CastItem>> CASTS = new EnumMap<>(ToolPartItem.Kind.class);

    // TEXTURE_REWORK[masterforge:head_clay_cast]: refine the single-use clay impression.
    // TEXTURE_REWORK[masterforge:handle_clay_cast]: refine the single-use clay impression.
    // TEXTURE_REWORK[masterforge:binding_clay_cast]: refine the single-use clay impression.
    // TEXTURE_REWORK[masterforge:axe_head_clay_cast]: refine the single-use clay impression.
    // TEXTURE_REWORK[masterforge:shovel_head_clay_cast]: refine the single-use clay impression.
    // TEXTURE_REWORK[masterforge:small_blade_clay_cast]: refine the single-use clay impression.
    // TEXTURE_REWORK[masterforge:repair_kit_clay_cast]: refine the single-use clay impression.
    // TEXTURE_REWORK[masterforge:hammer_head_clay_cast]: refine the single-use clay impression.
    // TEXTURE_REWORK[masterforge:tough_handle_clay_cast]: refine the single-use clay impression.
    // TEXTURE_REWORK[masterforge:large_plate_clay_cast]: refine the single-use clay impression.
    // TEXTURE_REWORK[masterforge:excavator_head_clay_cast]: refine the single-use clay impression.
    // TEXTURE_REWORK[masterforge:tough_binding_clay_cast]: refine the single-use clay impression.
    // TEXTURE_REWORK[masterforge:broad_axe_head_clay_cast]: refine the single-use clay impression.
    // TEXTURE_REWORK[masterforge:large_blade_clay_cast]: refine the single-use clay impression.
    // TEXTURE_REWORK[masterforge:kama_head_clay_cast]: refine the single-use clay impression.
    // TEXTURE_REWORK[masterforge:cross_guard_clay_cast]: refine the single-use clay impression.
    // TEXTURE_REWORK[masterforge:sign_head_clay_cast]: refine the single-use clay impression.
    // TEXTURE_REWORK[masterforge:pan_head_clay_cast]: refine the single-use clay impression.
    // TEXTURE_REWORK[masterforge:bow_limb_clay_cast]: refine the single-use clay impression.
    // TEXTURE_REWORK[masterforge:arrow_head_clay_cast]: refine the single-use clay impression.
    // TEXTURE_REWORK[masterforge:knife_blade_clay_cast]: refine the single-use clay impression.
    static final EnumMap<ToolPartItem.Kind, DeferredItem<CastItem>> CLAY_CASTS = new EnumMap<>(ToolPartItem.Kind.class);

    // TEXTURE_REWORK[masterforge:shard_pattern]: refine the half-unit part silhouette.
    // TEXTURE_REWORK[masterforge:shard_cast]: refine the half-unit gold cast.
    // TEXTURE_REWORK[masterforge:shard_clay_cast]: refine the half-unit clay cast.
    // TEXTURE_REWORK[masterforge:stone_shard]: refine the stone material shard.
    // TEXTURE_REWORK[masterforge:flint_shard]: refine the flint material shard.
    // TEXTURE_REWORK[masterforge:bone_shard]: refine the bone material shard.
    // TEXTURE_REWORK[masterforge:iron_shard]: refine the iron material shard.
    // TEXTURE_REWORK[masterforge:cactus_shard]: refine the cactus material shard.
    // TEXTURE_REWORK[masterforge:paper_shard]: refine the paper material shard.
    // TEXTURE_REWORK[masterforge:sponge_shard]: refine the sponge material shard.
    // TEXTURE_REWORK[masterforge:copper_shard]: refine the copper material shard.
    // TEXTURE_REWORK[masterforge:bronze_shard]: refine the bronze material shard.
    // TEXTURE_REWORK[masterforge:obsidian_shard]: refine the obsidian material shard.
    // TEXTURE_REWORK[masterforge:prismarine_shard]: refine the prismarine material shard.
    // TEXTURE_REWORK[masterforge:netherrack_shard]: refine the netherrack material shard.
    // TEXTURE_REWORK[masterforge:endstone_shard]: refine the endstone material shard.
    // TEXTURE_REWORK[masterforge:slime_shard]: refine the slime material shard.
    // TEXTURE_REWORK[masterforge:blueslime_shard]: refine the blueslime material shard.
    // TEXTURE_REWORK[masterforge:magmaslime_shard]: refine the magmaslime material shard.
    // TEXTURE_REWORK[masterforge:firewood_shard]: refine the firewood material shard.
    // TEXTURE_REWORK[masterforge:cobalt_shard]: refine the cobalt material shard.
    // TEXTURE_REWORK[masterforge:manyullyn_shard]: refine the manyullyn material shard.
    // TEXTURE_REWORK[masterforge:pigiron_shard]: refine the pigiron material shard.
    // TEXTURE_REWORK[masterforge:knightslime_shard]: refine the knightslime material shard.
    private static final EnumMap<ToolPartItem.Kind, Identifier> CARRIERS = new EnumMap<>(ToolPartItem.Kind.class);

    static {
        for(var kind : ToolPartItem.Kind.values()) {
            if(kind.castable()) {
                CASTS.put(kind, ITEMS.registerItem(kind.id() + "_cast", properties -> new CastItem(properties, kind, false)));
                CLAY_CASTS.put(kind, ITEMS.registerItem(kind.id() + "_clay_cast", properties -> new CastItem(properties, kind, true)));
            }
            PATTERNS.put(kind, ITEMS.registerItem(kind.id() + "_pattern", properties -> new PatternItem(properties, kind)));
        }
        for(Material material : Material.values()) {
            for(ToolPartItem.Kind kind : ToolPartItem.Kind.values()) {
                if (!material.hasStaticPart(kind)) continue;
                String id = material.id + "_" + kind.id();
                // Preserve the original carrier IDs even when a pack disables the carrier material.
                if (!CARRIERS.containsKey(kind) || material == Material.STONE && kind.supports(material))
                    CARRIERS.put(kind, Identifier.fromNamespaceAndPath(MasterForge.MOD_ID, id));
                // TEXTURE_REWORK[masterforge:endstone_*]: revise the tint and part surface.
                // TEXTURE_REWORK[masterforge:slime_*]: replace green slime part surfaces.
                // TEXTURE_REWORK[masterforge:blueslime_*]: replace blue slime part surfaces.
                // TEXTURE_REWORK[masterforge:magmaslime_*]: replace magma slime part surfaces.
                // TEXTURE_REWORK[masterforge:pigiron_*]: replace pig iron part surfaces.
                // TEXTURE_REWORK[masterforge:knightslime_*]: replace knightslime part surfaces.
                // TEXTURE_REWORK[masterforge:slimevine_blue_bowstring]: revise blue vine fiber.
                // TEXTURE_REWORK[masterforge:slimevine_purple_bowstring]: revise purple vine fiber.
                // TEXTURE_REWORK[masterforge:slimeleaf_blue_fletching]: revise blue leaf fletching.
                // TEXTURE_REWORK[masterforge:slimeleaf_orange_fletching]: revise magma leaf fletching.
                // TEXTURE_REWORK[masterforge:slimeleaf_purple_fletching]: revise purple leaf fletching.
                if(kind == ToolPartItem.Kind.SHARD) {
                    if(material != Material.WOOD) PARTS.add(ITEMS.registerItem(id, properties -> new MaterialShardItem(properties, material)));
                } else {
                    PARTS.add(ITEMS.registerItem(id, properties -> new ToolPartItem(properties, material, kind)));
                }
            }
        }
    }

    private static void alias(String from, String to) {
        ITEMS.addAlias(Identifier.fromNamespaceAndPath(MasterForge.MOD_ID, from),
            Identifier.fromNamespaceAndPath(MasterForge.MOD_ID, to));
    }

    private static void aliasArmorPart(String from, ToolPartItem.Kind to) {
        for (String suffix : List.of("_pattern", "_cast", "_clay_cast")) alias(from + suffix, to.id() + suffix);
        for (var material : Material.values()) {
            if (material.hasStaticPart(to)) alias(material.id + "_" + from, material.id + "_" + to.id());
        }
    }

    public static ItemStack cast(ToolPartItem.Kind kind) {
        return CASTS.get(kind).get().getDefaultInstance();
    }

    public static ItemStack clayCast(ToolPartItem.Kind kind) {
        return CLAY_CASTS.get(kind).get().getDefaultInstance();
    }

    public static ItemStack pattern(ToolPartItem.Kind kind) {
        return PATTERNS.get(kind).get().getDefaultInstance();
    }

    public static ItemStack carrier(ToolPartItem.Kind kind) {
        return BuiltInRegistries.ITEM.getValue(CARRIERS.get(kind)).getDefaultInstance();
    }

    public static ItemStack part(Material material, ToolPartItem.Kind kind) {
        if (!kind.supports(material)) return ItemStack.EMPTY;
        if (material.hasStaticPart(kind)) {
            var id = Identifier.fromNamespaceAndPath(MasterForge.MOD_ID, material.id + "_" + kind.id());
            return BuiltInRegistries.ITEM.getValue(id).getDefaultInstance();
        }
        var stack = carrier(kind);
        stack.set(ModDataComponents.PACK_PART_MATERIAL.get(), material);
        stack.set(DataComponents.ITEM_MODEL, Identifier.fromNamespaceAndPath(MasterForge.MOD_ID, "pack_part/" + kind.id()));
        return stack;
    }

    static void init() {
        aliasArmorPart("armor_plate", ToolPartItem.Kind.ARMOR_PLATING);
        aliasArmorPart("armor_lining", ToolPartItem.Kind.ARMOR_TRIM);
        for (var slot : List.of("helmet", "chestplate", "leggings", "boots")) {
            alias(slot + "_forge_pattern", slot + "_core_pattern");
        }
    }
}
