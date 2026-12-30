package community.masterforge.smeltery;

import community.masterforge.registry.ModFluids.Metal;
import community.masterforge.registry.ModBlockEntities;
import community.masterforge.registry.ModBlocks;
import community.masterforge.registry.ModFluids;
import community.masterforge.registry.ModItems;
import community.masterforge.registry.ModParts;
import community.masterforge.registry.ModRecipes;
import community.masterforge.tool.Material;
import community.masterforge.tool.ToolPartItem;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.Containers;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.RecipeManager;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.transfer.ResourceHandler;
import net.neoforged.neoforge.transfer.fluid.FluidResource;
import net.neoforged.neoforge.transfer.fluid.FluidStacksResourceHandler;
import net.neoforged.neoforge.transfer.item.ItemResource;
import net.neoforged.neoforge.transfer.item.ItemStackResourceHandler;
import net.neoforged.neoforge.transfer.transaction.TransactionContext;

public final class CastingEntity extends BlockEntity {
    static final int COOLING_TICKS = 60;
    private ItemStack mold = ItemStack.EMPTY;
    private ItemStack consumedCast = ItemStack.EMPTY;
    private ItemStack result = ItemStack.EMPTY;
    private int cooling;
    private int totalCooling;
    private int visualCooling;
    private int visualRate = 1;
    private Metal liquid;
    private FluidStack recipeFluid = FluidStack.EMPTY;
    private int targetVolume;
    private final RecipeIntake intake = new RecipeIntake();
    private final RecipeManager.CachedCheck<TableCastingRecipe.Input, TableCastingRecipe> castingRecipes =
        RecipeManager.createCheck(ModRecipes.TABLE_CASTING.type().get());
    private boolean stream;
    private long receivedAt;
    private final ItemStackResourceHandler moldHandler = new ItemStackResourceHandler() {
        @Override protected ItemStack getStack() { return mold; }
        @Override protected void setStack(ItemStack stack) { mold = stack; }
        @Override protected boolean isValid(ItemResource resource) {
            return !isRemoved() && result.isEmpty() && cooling == 0 && !hasPendingFluid() && accepts(resource.toStack());
        }
        @Override protected int getCapacity(ItemResource resource) { return 1; }
        @Override public int extract(int slot, ItemResource resource, int amount, TransactionContext tx) { return 0; }
        @Override protected void onRootCommit(ItemStack original) { synchronize(); }
    };
    private final ItemStackResourceHandler resultHandler = new ItemStackResourceHandler() {
        @Override protected ItemStack getStack() { return hasCooledResult() ? result : ItemStack.EMPTY; }
        @Override protected void setStack(ItemStack stack) { result = stack; }
        @Override protected boolean isValid(ItemResource resource) { return false; }
        @Override protected void onRootCommit(ItemStack original) { synchronize(); }
    };

    public ResourceHandler<ItemResource> items(Direction side) {
        return side == Direction.DOWN ? resultHandler : moldHandler;
    }

    public ResourceHandler<FluidResource> fluids(Direction side) {
        return side == Direction.DOWN ? null : intake;
    }

    private final class RecipeIntake extends FluidStacksResourceHandler {
        RecipeIntake() { super(1, 0); }

        @Override public boolean isValid(int index, FluidResource resource) {
            return !isRemoved() && result.isEmpty()
                && planFor(resource) != null;
        }

        @Override protected int getCapacity(int index, FluidResource resource) {
            var plan = planFor(resource);
            return plan == null ? 0 : plan.volume();
        }

        @Override protected void onContentsChanged(int index, FluidStack previous) {
            var fluid = getResource(0);
            var plan = planFor(fluid);
            targetVolume = plan == null ? 0 : plan.volume();
            if(level == null || previous.isEmpty() || fluid.isEmpty() || (level.getGameTime() & 3) == 0) synchronize();
            else setChanged();
        }

        void clear() { stacks.set(0, FluidStack.EMPTY); }
    }

    private TableCastingRecipe recipeFor(ItemStack stack, FluidResource fluid) {
        if(!(level instanceof ServerLevel server)) return null;
        return castingRecipes.getRecipeFor(new TableCastingRecipe.Input(stack, fluid, isBasin()), server).map(net.minecraft.world.item.crafting.RecipeHolder::value).orElse(null);
    }

    public FluidStack visibleRecipeFluid() {
        return recipeFluid.isEmpty() ? intake.getResource(0).toStack(intake.getAmountAsInt(0)) : recipeFluid;
    }

    public boolean hasPendingFluid() { return intake.getAmountAsInt(0) > 0; }

    public boolean canInteractWithFluidContainer() {
        return hasPendingFluid() || !isBasin() && acceptsLegacyMold(mold)
            || (level != null && level.isClientSide()
                ? TableCastingRecipe.clientAccepts(mold, isBasin()) : recipeFor(mold, FluidResource.EMPTY) != null);
    }

    public boolean hasCooledResult() { return !isRemoved() && cooling == 0 && !result.isEmpty(); }

    public float fill(float partialTick) {
        if(hasPendingFluid()) return Math.min(1F, intake.getAmountAsInt(0) / (float)Math.max(1, targetVolume));
        if(!stream || level == null) return 1F;
        return Math.clamp((level.getGameTime() - receivedAt + partialTick) / 20F, 0F, 1F);
    }

    public boolean isBasin() { return getBlockState().is(ModBlocks.CASTING_BASIN.get()); }
    public boolean formingCast() {
        return !isBasin() && cooling > 0 && isCast(result) && !consumedCast.isEmpty() && !isCast(consumedCast);
    }

    public ItemStack displayedItem() {
        if(formingCast()) return consumedCast;
        return cooling > 0 && (recipeFluid.isEmpty() || !mold.isEmpty()) || result.isEmpty() ? mold : result;
    }
    public ItemStack visibleCast() {
        if(isBasin()) return ItemStack.EMPTY;
        ItemStack stack = consumedCast.isEmpty() ? mold : consumedCast;
        return isCast(stack) ? stack : ItemStack.EMPTY;
    }

    private static boolean isCast(ItemStack stack) {
        return stack.getItem() instanceof CastItem || stack.is(ModItems.INGOT_CAST.get())
            || stack.is(ModItems.GEM_CAST.get()) || stack.is(ModItems.NUGGET_CAST.get())
            || stack.is(ModItems.PLATE_CAST.get()) || stack.is(ModItems.GEAR_CAST.get());
    }

    public float liquidSurface(float partialTick) {
        float fill = fill(partialTick);
        if(isBasin()) return .26F + (.54F + 2F / 16F) * fill;
        return visibleCast().isEmpty() ? .939F + .011F * fill : .943F + .050F * fill;
    }

    public Metal liquid() { return liquid; }
    public boolean streaming() { return stream; }

    private void synchronize() {
        setChanged();
        if(level instanceof ServerLevel server) {
            server.sendBlockUpdated(worldPosition, getBlockState(), getBlockState(), 2);
            server.updateNeighbourForOutputSignal(worldPosition, getBlockState().getBlock());
        }
    }

    @Override public net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket getUpdatePacket() {
        return net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket.create(this);
    }

    @Override public net.minecraft.nbt.CompoundTag getUpdateTag(net.minecraft.core.HolderLookup.Provider registries) {
        return saveWithoutMetadata(registries);
    }

    public CastingEntity(BlockPos pos, BlockState state) {
        super(ModBlockEntities.CASTING_ENTITY.get(), pos, state);
    }

    static boolean acceptsLegacyMold(ItemStack stack) {
        return stack.getItem() instanceof CastItem || stack.getItem() instanceof ToolPartItem
            || stack.is(ModItems.INGOT_CAST.get()) || Metal.isIngot(stack);
    }

    boolean accepts(ItemStack stack) {
        return !stack.isEmpty() && (!isBasin() && acceptsLegacyMold(stack) || recipeFor(stack, FluidResource.EMPTY) != null);
    }

    boolean place(ItemStack stack) {
        if(!mold.isEmpty() || !result.isEmpty() || hasPendingFluid()
            || !accepts(stack)) return false;
        mold = stack.copyWithCount(1);
        synchronize();
        return true;
    }

    boolean canTake() {
        return cooling == 0 && !hasPendingFluid() && (!result.isEmpty() || !mold.isEmpty());
    }

    ItemStack take() {
        if(!canTake()) return ItemStack.EMPTY;
        ItemStack taken;
        if(!result.isEmpty()) {
            taken = result;
            result = ItemStack.EMPTY;
        } else {
            taken = mold;
            mold = ItemStack.EMPTY;
        }
        synchronize();
        return taken;
    }

    private record PourPlan(int volume, int ticks, ItemStack result, boolean consume, Metal legacyMetal) {}

    private PourPlan planFor(FluidResource resource) {
        if(resource.isEmpty()) return null;
        var recipe = recipeFor(mold, resource);
        if(recipe != null) {
            return new PourPlan(recipe.fluid().amount(), recipe.ticks(),
                recipe.assemble(new TableCastingRecipe.Input(mold, resource, isBasin())), recipe.consumeMold(), null);
        }
        Metal selected = ModFluids.metal(resource.getFluid());
        if(selected == null || !resource.isComponentsPatchEmpty()) return null;
        if(isBasin()) {
            return !mold.isEmpty() || selected.basinVolume() == 0 ? null
                : new PourPlan(selected.basinVolume(), selected.coolingTicks(level == null ? null : level.registryAccess(), selected.basinVolume()), new ItemStack(selected.block()), false, selected);
        }
        Material material = selected.toolMaterial(level == null ? null : level.registryAccess());
        if(mold.getItem() instanceof CastItem cast) {
            var castMaterial = selected == Metal.OBSIDIAN ? Material.OBSIDIAN : material;
            return castMaterial == null || !cast.kind.supports(castMaterial) ? null : standardPlan(selected, selected.partVolume(cast.kind),
                ModParts.part(castMaterial, cast.kind), cast.disposable);
        }
        if(mold.is(ModItems.INGOT_CAST.get())) {
            return !selected.hasIngotCast() ? null : standardPlan(selected, selected.ingotCastVolume(), new ItemStack(selected.castingIngot()), false);
        }
        if(Metal.isIngot(mold) && selected.castMetalVolume() > 0) {
            return standardPlan(selected, selected.castMetalVolume(), new ItemStack(ModItems.INGOT_CAST.get()), true);
        }
        if(mold.getItem() instanceof ToolPartItem part) {
            if(part.kind.castable()) {
                if(selected == Metal.CLAY && community.masterforge.CommunityConfig.CLAY_CASTS.get()) {
                    return standardPlan(selected, CastItem.CLAY_VOLUME, ModParts.clayCast(part.kind), true);
                }
                if(selected.castMetalVolume() > 0) {
                    return standardPlan(selected, selected.castMetalVolume(), ModParts.cast(part.kind), true);
                }
            }
        }
        return null;
    }

    private PourPlan standardPlan(Metal metal, int volume, ItemStack result, boolean consume) {
        return new PourPlan(volume, metal.coolingTicks(level == null ? null : level.registryAccess(), volume), result, consume, metal);
    }

    boolean pour(SmelteryEntity source) {
        if(!result.isEmpty() || hasPendingFluid()) return false;
        Metal selected = source.selected();
        var resource = ModFluids.resource(selected);
        var plan = planFor(resource);
        if(plan == null || !source.drainVolume(selected, plan.volume())) return false;
        startCasting(plan, resource, true);
        return true;
    }

    private void startCasting(PourPlan plan, FluidResource resource, boolean animatePour) {
        liquid = plan.legacyMetal();
        recipeFluid = liquid == null ? resource.toStack(plan.volume()) : FluidStack.EMPTY;
        result = plan.result();
        if(plan.consume()) {
            if(isCast(mold) || isCast(plan.result())) consumedCast = mold;
            mold = ItemStack.EMPTY;
        }
        intake.clear();
        targetVolume = plan.volume();
        startCooling(plan.ticks(), animatePour);
    }

    private void startCooling(int ticks, boolean animatePour) {
        totalCooling = cooling = ticks;
        stream = animatePour;
        if(level != null) receivedAt = level.getGameTime();
        synchronize();
    }

    public ItemStack castingResult() { return result; }

    public float coolingProgress(float partialTick) {
        if(cooling == 0) return result.isEmpty() ? 0F : 1F;
        float remaining = level != null && level.isClientSide() ? visualCooling - partialTick * visualRate : cooling;
        return Math.clamp(1F - remaining / totalCooling, 0F, 1F);
    }

    void tickVisualCooling() {
        if(visualCooling > 0) {
            visualRate = coolingRate();
            visualCooling = Math.max(0, visualCooling - visualRate);
        }
    }

    public int cooling() { return cooling; }

    public int targetVolume() { return targetVolume; }
    public int visibleCastingAmount() { return cooling > 0 ? targetVolume : 0; }

    private int coolingRate() {
        int rate = 1;
        if (level != null) {
            for (Direction direction : Direction.Plane.HORIZONTAL) {
                var medium = level.getBlockState(worldPosition.relative(direction));
                if (medium.is(net.minecraft.world.level.block.Blocks.BLUE_ICE)) rate += 4;
                else if (medium.is(net.minecraft.world.level.block.Blocks.PACKED_ICE)) rate += 2;
            }
        }
        return rate;
    }

    void tick() {
        if (hasCooledResult() && level instanceof ServerLevel && (level.getGameTime() & 3) == 0) {
            var destination = level.getCapability(net.neoforged.neoforge.capabilities.Capabilities.Item.BLOCK,
                worldPosition.below(), Direction.UP);
            if (destination != null) {
                net.neoforged.neoforge.transfer.ResourceHandlerUtil.moveFirstStacking(
                    resultHandler, destination, resource -> true, result.getCount(), null);
            }
        }
        if(cooling == 0 && hasPendingFluid() && result.isEmpty()) {
            var resource = intake.getResource(0);
            var plan = planFor(resource);
            int stored = intake.getAmountAsInt(0);
            if(plan != null && stored == plan.volume()) {
                startCasting(plan, resource, false);
            } else {
                int reachableTarget = plan != null && stored < plan.volume() ? plan.volume() : 0;
                if(targetVolume != reachableTarget) {
                    targetVolume = reachableTarget;
                    synchronize();
                }
            }
            return;
        }
        if(cooling > 0) {
            int rate = coolingRate();
            cooling = Math.max(0, cooling - rate);
            if(cooling == 0) {
                targetVolume = 0;
                consumedCast = ItemStack.EMPTY;
                liquid = null;
                recipeFluid = FluidStack.EMPTY;
                stream = false;
                synchronize();
            } else if(stream && totalCooling - cooling >= 20) {
                stream = false;
                synchronize();
            } else setChanged();
        }
    }

    @Override public void preRemoveSideEffects(BlockPos pos, BlockState state) {
        if(level != null) {
            Containers.dropItemStack(level, pos.getX(), pos.getY(), pos.getZ(), mold);
            if(hasCooledResult()) Containers.dropItemStack(level, pos.getX(), pos.getY(), pos.getZ(), result);
            mold = ItemStack.EMPTY;
            result = ItemStack.EMPTY;
        }
        super.preRemoveSideEffects(pos, state);
    }

    @Override protected void saveAdditional(ValueOutput out) {
        super.saveAdditional(out);
        out.store("mold", ItemStack.OPTIONAL_CODEC, mold);
        if(!consumedCast.isEmpty()) out.store("consumed_cast", ItemStack.OPTIONAL_CODEC, consumedCast);
        out.store("result", ItemStack.OPTIONAL_CODEC, result);
        out.putInt("cooling", cooling);
        if(cooling > 0) out.putInt("total_cooling", totalCooling);
        if(liquid != null) out.putString("liquid", liquid.name());
        if(!recipeFluid.isEmpty()) out.store("recipe_fluid", FluidStack.CODEC, recipeFluid);
        intake.serialize(out);
        if(targetVolume > 0) out.putInt("target_volume", targetVolume);
        out.putBoolean("stream", stream);
    }

    @Override protected void loadAdditional(ValueInput in) {
        super.loadAdditional(in);
        mold = in.read("mold", ItemStack.OPTIONAL_CODEC).orElse(ItemStack.EMPTY);
        consumedCast = in.read("consumed_cast", ItemStack.OPTIONAL_CODEC).orElse(ItemStack.EMPTY);
        result = in.read("result", ItemStack.OPTIONAL_CODEC).orElse(ItemStack.EMPTY);
        totalCooling = Math.clamp(in.getIntOr("total_cooling", isBasin() ? COOLING_TICKS * 2 : COOLING_TICKS), 1, TableCastingRecipe.MAX_TICKS);
        cooling = result.isEmpty() ? 0 : Math.clamp(in.getIntOr("cooling", 0), 0, totalCooling);
        visualCooling = cooling;
        liquid = cooling == 0 ? null : Metal.read(in.getStringOr("liquid", ""));
        recipeFluid = cooling == 0 ? FluidStack.EMPTY : in.read("recipe_fluid", FluidStack.CODEC).orElse(FluidStack.EMPTY);
        intake.deserialize(in);
        targetVolume = Math.max(0, in.getIntOr("target_volume", intake.getAmountAsInt(0)));
        stream = (liquid != null || !recipeFluid.isEmpty()) && in.getBooleanOr("stream", false);
        if(level != null) receivedAt = level.getGameTime() - (stream ? totalCooling - cooling : 0);
    }
}
