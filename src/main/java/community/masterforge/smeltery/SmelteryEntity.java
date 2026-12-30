package community.masterforge.smeltery;

import community.masterforge.registry.ModFluids.Metal;
import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import community.masterforge.MasterForge;
import community.masterforge.registry.ModBlockEntities;
import community.masterforge.registry.ModDataComponents;
import community.masterforge.registry.ModFluids;
import community.masterforge.registry.ModRecipes;
import it.unimi.dsi.fastutil.ints.Int2ObjectOpenHashMap;
import java.util.BitSet;
import java.util.List;
import java.util.TreeMap;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.WorldlyContainer;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageType;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.RecipeManager;
import net.minecraft.world.item.crafting.RecipeMap;
import net.minecraft.world.item.crafting.SingleRecipeInput;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.minecraft.world.phys.AABB;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.transfer.ResourceHandler;
import net.neoforged.neoforge.transfer.fluid.FluidResource;
import net.neoforged.neoforge.transfer.item.ItemResource;
import net.neoforged.neoforge.transfer.item.WorldlyContainerWrapper;

public final class SmelteryEntity extends BlockEntity {
    static final int LEGACY_MELT_COST = 62;
    static final int CAPACITY = 16;
    private static final int TANK_UNIT_MB = 144;
    private static final int MAX_FLUID = 4 * ((CAPACITY * FurnaceStructure.MAX_WIDTH * FurnaceStructure.MAX_WIDTH * FurnaceStructure.MAX_HEIGHT + 8) / 9) * TANK_UNIT_MB;
    static final int TICKS_PER_INGOT = Melting.STANDARD_TICKS;
    static final int LAVA_PER_BURN = 50;
    static final int TICKS_PER_BURN = 400;
    private static final ResourceKey<DamageType> MELTING_DAMAGE = ResourceKey.create(Registries.DAMAGE_TYPE,
        Identifier.fromNamespaceAndPath(MasterForge.MOD_ID, "smeltery"));
    private RecipeMap lastAlloys;
    private List<net.minecraft.world.item.crafting.RecipeHolder<Alloy>> orderedAlloys = List.of();
    private static final int ALLOY_VOLUME_PER_PULSE = 10;
    private boolean needsAlloyCheck = true;
    private final RecipeManager.CachedCheck<SingleRecipeInput, Melting> meltingRecipes = RecipeManager.createCheck(ModRecipes.MELTING.type().get());
    private final FoundryDrainLinks drainLinks = new FoundryDrainLinks();
    private final Intake input = new Intake();
    private final ResourceHandler<ItemResource> itemIntake = new WorldlyContainerWrapper(input, Direction.UP);

    public ResourceHandler<ItemResource> items() { return itemIntake; }

    private boolean inputsDirty = true;
    private int previousHeat = -1;
    private int previousSpace = -1;
    private RecipeMap previousRecipes;

    private final class Intake implements WorldlyContainer {
        private static final int[] NO_SLOTS = {};
        private int[] exposed = NO_SLOTS;
        private final BitSet occupied = new BitSet();
        private final Int2ObjectOpenHashMap<ItemStack> stacks = new Int2ObjectOpenHashMap<>();

        @Override public int getContainerSize() { return SmelteryMenu.MAX_INPUT; }
        @Override public int getMaxStackSize() { return 1; }
        @Override public boolean isEmpty() { return occupied.isEmpty(); }
        @Override public boolean stillValid(net.minecraft.world.entity.player.Player player) {
            return net.minecraft.world.Container.stillValidBlockEntity(SmelteryEntity.this, player);
        }
        @Override public ItemStack getItem(int slot) { return stacks.getOrDefault(slot, ItemStack.EMPTY); }

        @Override public void setItem(int slot, ItemStack stack) { setItem(slot, stack, false); }

        @Override public void setItem(int slot, ItemStack stack, boolean insideTransaction) {
            if(slot < 0 || slot >= getContainerSize()) throw new IndexOutOfBoundsException(slot);
            if(stack.isEmpty()) stacks.remove(slot);
            else stacks.put(slot, stack);
            occupied.set(slot, !stack.isEmpty());
            inputsDirty = true;
            if(!insideTransaction) setChanged();
        }

        @Override public ItemStack removeItem(int slot, int count) {
            if(count <= 0 || !occupied.get(slot)) return ItemStack.EMPTY;
            var stack = getItem(slot);
            var removed = stack.split(count);
            setItem(slot, stack);
            return removed;
        }

        @Override public ItemStack removeItemNoUpdate(int slot) {
            var old = getItem(slot);
            setItem(slot, ItemStack.EMPTY, true);
            return old;
        }

        @Override public void clearContent() {
            stacks.clear();
            occupied.clear();
            inputsDirty = true;
        }

        @Override public int[] getSlotsForFace(Direction side) {
            if(center == null || isRemoved()) return NO_SLOTS;
            int count = inputCount();
            if(exposed.length != count) exposed = java.util.stream.IntStream.range(0, count).toArray();
            return exposed;
        }

        @Override public boolean canPlaceItem(int slot, ItemStack stack) {
            return !isRemoved() && center != null && slot < inputCount() && !heating.containsKey(slot) && canMelt(stack);
        }

        @Override public boolean canPlaceItemThroughFace(int slot, ItemStack stack, Direction side) {
            return canPlaceItem(slot, stack);
        }

        @Override public boolean canTakeItemThroughFace(int slot, ItemStack stack, Direction side) { return false; }

        @Override public void setChanged() {
            inputsDirty = true;
            SmelteryEntity.this.setChanged();
        }
    }
    private final SmelteryLiquids liquidTransfer = new SmelteryLiquids(this);

    public ResourceHandler<FluidResource> liquids() { return liquidTransfer; }

    private final SmelteryHeat heat = new SmelteryHeat(this);
    static final String POWER = "power";

    // A tank can be emptied or refilled while its last purchase is still burning.
    record Fuel(String id, int temperature) {
        static final Fuel NONE = new Fuel("", 0);
    }
    private boolean alloyEnabled = true;

    boolean alloyEnabled() { return alloyEnabled; }

    void toggleAlloy() {
        alloyEnabled = !alloyEnabled;
        setChanged();
    }

    private int height = 1, width = 3, depth = 3;
    private final TreeMap<Integer, Charge> heating = new TreeMap<>();
    private long reservedVolume;

    private static final class Charge {
        private static final Codec<Metal> METAL = net.minecraft.util.StringRepresentable.fromEnum(Metal::values);
        private static final Codec<Charge> CODEC = RecordCodecBuilder.create(instance -> instance.group(
            Codec.intRange(-1, SmelteryMenu.MAX_INPUT - 1).fieldOf("slot").forGetter(charge -> charge.slot),
            METAL.fieldOf("metal").forGetter(charge -> charge.metal),
            Codec.intRange(1, CAPACITY * SmelteryMenu.MAX_INPUT * TANK_UNIT_MB)
                .fieldOf("volume").forGetter(charge -> charge.volume),
            ItemStack.OPTIONAL_CODEC.fieldOf("input").forGetter(charge -> charge.input),
            Melting.TICKS.fieldOf("remaining").forGetter(charge -> charge.remaining),
            Melting.TICKS.optionalFieldOf("ticks", TICKS_PER_INGOT).forGetter(charge -> charge.ticks),
            Codec.BOOL.optionalFieldOf("prepaid", true).forGetter(charge -> charge.prepaid),
            Codec.intRange(0, 10000).optionalFieldOf("temperature", 0).forGetter(charge -> charge.temperature)
        ).apply(instance, Charge::new));
        private static final Codec<List<Charge>> LIST_CODEC = CODEC.listOf();

        private final int slot;
        private final Metal metal;
        private final int volume;
        private final ItemStack input;
        private final int ticks;
        private final boolean prepaid;
        private final int temperature;
        private int remaining;
        private boolean spaceBlocked;

        Charge(int slot, Metal metal, int volume, ItemStack input, int remaining, int ticks, boolean prepaid, int temperature) {
            this.temperature = temperature;
            this.prepaid = prepaid;
            this.slot = slot;
            this.metal = metal;
            this.volume = volume;
            this.input = input;
            this.ticks = ticks;
            this.remaining = Math.min(remaining, ticks);
        }
    }

    private void addCharge(Charge charge) {
        if(heating.putIfAbsent(charge.slot, charge) == null) reservedVolume += charge.volume;
    }

    private BlockPos center;
    private BlockPos tank;
    private long nextStructureCheck;
    private long nextEntityCheck;
    private FurnaceStructure.Check structureCheck;

    public FurnaceStructure.Check structureCheck() { return structureCheck; }

    public SmelteryEntity(BlockPos pos, BlockState state) {
        super(ModBlockEntities.SMELTERY_ENTITY.get(), pos, state);
    }

    boolean start(Metal metal) {
        if(!heating.isEmpty() || availableFuelTemperature() == 0 || !start(-1, metal, ModFluids.INGOT, metal.ingot().getDefaultInstance(), TICKS_PER_INGOT, 0)) return false;
        setChanged();
        return true;
    }

    private boolean start(int slot, Metal metal, int volume, ItemStack stack, int ticks, int temperature) {
        if(volume <= 0 || volume > transferSpace()) return false;
        addCharge(new Charge(slot, metal, volume, stack.copyWithCount(1), ticks, ticks, false, temperature));
        return true;
    }

    @SuppressWarnings("deprecation")
    void tickStructure(net.minecraft.world.level.Level world, BlockPos pos) {
        long time = world.getGameTime();
        if(time >= nextStructureCheck || (center != null && !FurnaceStructure.chunksLoaded(world, center, width, depth))) {
            refreshStructure(world, pos);
            // Form immediately. Spread subsequent inspections over their existing time budget.
            int interval = width * depth > 49 ? 40 : 10;
            int phase = Math.floorMod(Long.hashCode(net.minecraft.util.Mth.getSeed(pos)), interval);
            nextStructureCheck = time + 1 + Math.floorMod(phase - time - 1, interval);
        }
        if(center == null) return;
        if(world instanceof ServerLevel server && time >= nextEntityCheck) {
            nextEntityCheck = time + 20;
            processInterior(server);
        }
        tick();
        if((time & 3) == 0) alloy();
        if(world instanceof ServerLevel server) startQueuedInputs(server);
    }

    private void startQueuedInputs(ServerLevel world) {
        if(transferSpace() == 0 || input.occupied.isEmpty()) return;
        int availableHeat = availableFuelTemperature();
        var recipes = world.getServer().getRecipeManager().recipeMap();
        int space = transferSpace();
        if(!inputsDirty && previousHeat == availableHeat && previousSpace == space && previousRecipes == recipes) return;
        previousRecipes = recipes;
        previousSpace = space;
        previousHeat = availableHeat;
        inputsDirty = false;
        if(availableHeat == 0) return;
        for(int slot = input.occupied.nextSetBit(0), count = inputCount();
                slot >= 0 && slot < count; slot = input.occupied.nextSetBit(slot + 1)) {
            if(heating.containsKey(slot)) continue;
            ItemStack stack = input.getItem(slot);
            var recipe = meltingRecipe(stack);
            if(recipe == null) continue;
            var result = recipe.result();
            var metal = ModFluids.metal(result.fluid().value());
            int volume = result.amount();
            int required = recipe.requiredTemperature(level.registryAccess());
            if(metal != null && availableHeat >= required && start(slot, metal, volume, stack, recipe.heatingTicks(required), required)) {
                input.removeItem(slot, 1);
                if(transferSpace() == 0) break;
            }
        }
    }

    private void processInterior(ServerLevel server) {
        var chamber = new AABB(center.getX(), center.getY(), center.getZ(),
            center.getX() + width, center.getY() + height, center.getZ() + depth);
        int slot = 0;
        for(ItemEntity drop : server.getEntitiesOfClass(ItemEntity.class, chamber, ItemEntity::isAlive)) {
            ItemStack stack = drop.getItem();
            if(!canMelt(stack)) continue;
            stack = stack.copy();
            while(!stack.isEmpty() && slot < inputCount()) {
                if(input.getItem(slot).isEmpty() && !heating.containsKey(slot)) {
                    input.setItem(slot, stack.copyWithCount(1));
                    stack.shrink(1);
                }
                slot++;
            }
            if(stack.isEmpty()) drop.discard();
            else drop.setItem(stack);
            if(slot == inputCount()) break;
        }
        if(totalMb() == 0) return;
        var type = server.registryAccess().lookupOrThrow(Registries.DAMAGE_TYPE).getOrThrow(MELTING_DAMAGE);
        var damage = new DamageSource(type);
        boolean changed = false;
        for(LivingEntity entity : server.getEntitiesOfClass(LivingEntity.class, chamber, LivingEntity::isAlive)) {
            Metal fluid;
            int volume;
            if(entity.getType() == EntityTypes.IRON_GOLEM) {
                fluid = Metal.IRON;
                volume = 18;
            } else if(entity.getType() == EntityTypes.SNOW_GOLEM) {
                fluid = Metal.WATER;
                volume = 100;
            } else if(entity instanceof net.minecraft.world.entity.npc.villager.Villager
                || entity instanceof net.minecraft.world.entity.monster.illager.AbstractIllager) {
                fluid = Metal.EMERALD;
                volume = 6;
            } else {
                fluid = Metal.BLOOD;
                volume = 20;
            }
            if(!entity.hurtServer(server, damage, 2F)) continue;
            int accepted = Math.min(volume, transferSpace());
            if(accepted > 0) {
                liquidTransfer.restore(fluid, amountMb(fluid) + accepted);
                changed = true;
            }
        }
        if(changed) synchronize();
    }

    boolean insertInputs(ItemStack stack, int firstVisible) {
        if(center == null || isRemoved() || !canMelt(stack)) return false;
        int before = stack.getCount();
        int count = inputCount();
        int start = Math.min(firstVisible, count);
        fillInputRange(stack, start, count);
        fillInputRange(stack, 0, start);
        return before != stack.getCount();
    }

    private void fillInputRange(ItemStack stack, int from, int limit) {
        for(int slot = input.occupied.nextClearBit(from); slot < limit && !stack.isEmpty();
                slot = input.occupied.nextClearBit(slot + 1)) {
            if(heating.containsKey(slot)) continue;
            input.setItem(slot, stack.copyWithCount(1));
            stack.shrink(1);
        }
    }

    // Positive values carry the missing temperature requirement for the tooltip.
    int meltingIssue(int slot, int availableHeat) {
        Charge charge = heating.get(slot);
        int required;
        if(charge != null) {
            if(charge.spaceBlocked) return SmelteryMenu.NO_SPACE;
            required = charge.prepaid ? 0 : Math.max(1, charge.temperature);
        } else {
            var stack = input.getItem(slot);
            if(stack.isEmpty()) return 0;
            var recipe = meltingRecipe(stack);
            if(recipe == null || ModFluids.metal(recipe.result().fluid().value()) == null) return SmelteryMenu.UNMELTABLE;
            if(recipe.result().amount() > transferSpace()) return SmelteryMenu.NO_SPACE;
            required = Math.max(1, recipe.requiredTemperature(level.registryAccess()));
        }
        return required > availableHeat ? required : 0;
    }

    int progress(int slot) {
        Charge charge = heating.get(slot);
        return charge == null ? 0 : charge.remaining;
    }

    int remainingPercent(int slot) {
        Charge charge = heating.get(slot);
        return charge == null ? 0 : Math.ceilDiv(100 * charge.remaining, charge.ticks);
    }

    ItemStack displayedInput(int slot) {
        Charge charge = heating.get(slot);
        return charge == null ? input.getItem(slot) : charge.input;
    }

    ItemStack takeInput(int slot, int amount) {
        if(amount <= 0) return ItemStack.EMPTY;
        Charge charge = heating.remove(slot);
        if(charge == null) return input.removeItem(slot, amount);
        inputsDirty = true;
        reservedVolume -= charge.volume;
        setChanged();
        return charge.input;
    }

    private Melting meltingRecipe(ItemStack stack) {
        if(stack.isEmpty() || !(level instanceof ServerLevel server)) return null;
        var packedMaterial = stack.get(ModDataComponents.PACK_PART_MATERIAL.get());
        if (packedMaterial != null && stack.getItem() instanceof community.masterforge.tool.ToolPartItem part) {
            for (var metal : Metal.values()) {
                if (!packedMaterial.id.equals(MasterForge.MOD_ID + ":" + metal.id()) || !metal.hasIngotCast()) continue;
                return new Melting(net.minecraft.world.item.crafting.Ingredient.of(stack.getItem()),
                    new net.neoforged.neoforge.fluids.FluidStackTemplate(ModFluids.source(metal), metal.partVolume(part.kind)),
                    Melting.STANDARD_TICKS, Melting.INHERIT_TEMPERATURE);
            }
            return null;
        }
        return meltingRecipes.getRecipeFor(new SingleRecipeInput(stack), server).map(holder -> holder.value()).orElse(null);
    }

    boolean canMelt(ItemStack stack) {
        var recipe = meltingRecipe(stack);
        return recipe != null && ModFluids.metal(recipe.result().fluid().value()) != null;
    }

    void refreshStructure(net.minecraft.world.level.Level world, BlockPos pos) {
        structureCheck = FurnaceStructure.inspect(world, pos);
        FurnaceStructure structure = structureCheck.structure();
        BlockPos validated = structure == null ? null : structure.center();
        BlockPos validatedTank = structure == null ? null : structure.tank();
        heat.connect(structure == null ? List.of() : structure.tanks());
        if(world instanceof net.minecraft.server.level.ServerLevel server && server.getBlockEntity(pos) == this) {
            drainLinks.update(server, pos, structure == null ? java.util.List.of() : structure.drains());
        }
        int validatedHeight = structure == null ? 1 : structure.height();
        if(!java.util.Objects.equals(center, validated) || !java.util.Objects.equals(tank, validatedTank)
            || height != validatedHeight || (structure != null && (width != structure.width() || depth != structure.depth()))) {
            height = validatedHeight;
            if(structure != null) {
                width = structure.width();
                depth = structure.depth();
            }
            inputsDirty = true;
            center = validated;
            tank = validatedTank;
            synchronize();
        }
    }

    public int height() { return height; }
    public int width() { return width; }
    public int depth() { return depth; }
    public int occupiedInputExtent() {
        return Math.max(input.occupied.length(), heating.isEmpty() ? 0 : heating.lastKey() + 1);
    }

    public int inputCount() { return Math.min(SmelteryMenu.MAX_INPUT, width * depth * height); }
    public int capacity() { return (CAPACITY * width * depth * height + 8) / 9; }

    public BlockPos center() { return center; }
    public Metal selected() { return liquidTransfer.selected(); }
    Metal layer(int index) { return liquidTransfer.layer(index); }

    public int amount(Metal metal) { return amountMb(metal) / ModFluids.INGOT; }
    public int amountMb(Metal metal) { return liquidTransfer.amountMb(metal); }
    public int totalAmount() { return totalMb() / ModFluids.INGOT; }
    public int totalMb() { return liquidTransfer.totalMb(); }
    public int capacityMb() { return capacity() * TANK_UNIT_MB * 4; }
    private int freeVolume() { return Math.max(0, capacityMb() - totalMb()); }
    int transferSpace() {
        return (int)Math.max(0, freeVolume() - reservedVolume);
    }

    boolean reorder(List<Integer> order) { return liquidTransfer.reorder(order); }
    void select(Metal metal) { liquidTransfer.select(metal); }
    void cycleMetal() { liquidTransfer.cycleMetal(); }

    net.minecraft.world.Container input() { return input; }

    @Override public void setRemoved() {
        drainLinks.clear(level, worldPosition);
        super.setRemoved();
    }

    @Override public void preRemoveSideEffects(BlockPos pos, BlockState state) {
        if(level != null) {
            for(var stack : input.stacks.values()) {
                net.minecraft.world.Containers.dropItemStack(level, pos.getX(), pos.getY(), pos.getZ(), stack);
            }
            input.clearContent();
            for(Charge charge : heating.values()) {
                if(!charge.input.isEmpty()) net.minecraft.world.Containers.dropItemStack(level, pos.getX(), pos.getY(), pos.getZ(), charge.input);
            }
            heating.clear();
            reservedVolume = 0;
        }
        super.preRemoveSideEffects(pos, state);
    }

    void synchronize() {
        needsAlloyCheck = true;
        setChanged();
        if(level != null && !level.isClientSide()) {
            level.sendBlockUpdated(worldPosition, getBlockState(), getBlockState(), 2);
        }
    }

    @Override public net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket getUpdatePacket() {
        return net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket.create(this);
    }

    @Override public net.minecraft.nbt.CompoundTag getUpdateTag(net.minecraft.core.HolderLookup.Provider registries) {
        var tag = new net.minecraft.nbt.CompoundTag();
        tag.putBoolean("visual_only", true);
        tag.putInt("height", height);
        tag.putInt("width", width);
        tag.putInt("depth", depth);
        tag.putInt("legacy_lava", legacyLava());
        tag.store("liquids", FluidStack.CODEC.listOf(),
            registries.createSerializationContext(net.minecraft.nbt.NbtOps.INSTANCE), visibleFluids());
        if(center != null) tag.putLong("center", center.asLong());
        if(tank != null) tag.putLong("tank", tank.asLong());
        return tag;
    }

    void tick() {
        if(heating.isEmpty()) return;
        int available = freeVolume();
        boolean advanced = false;
        boolean completed = false;
        int minimum = Integer.MAX_VALUE;
        for(var charge : heating.values()) {
            if(!charge.prepaid && charge.volume <= available) {
                minimum = Math.min(minimum, Math.max(1, charge.temperature));
            }
        }
        Fuel fuel = minimum == Integer.MAX_VALUE ? Fuel.NONE : currentFuel();
        int paidWork = heat.work(fuel, minimum);
        var iterator = heating.values().iterator();
        while(iterator.hasNext()) {
            Charge charge = iterator.next();
            charge.spaceBlocked = charge.volume > available;
            if(charge.spaceBlocked) continue;
            if(!charge.prepaid && (paidWork == 0 || fuel.temperature() < charge.temperature)) continue;
            int work = charge.prepaid ? 1 : paidWork;
            available -= charge.volume;
            advanced = true;
            charge.remaining -= work;
            if(charge.remaining <= 0) {
                liquidTransfer.restore(charge.metal, amountMb(charge.metal) + charge.volume);
                reservedVolume -= charge.volume;
                iterator.remove();
                completed = true;
            }
        }
        if(completed) {
            inputsDirty = true;
            synchronize();
        }
        else if(advanced) setChanged();
    }

    public BlockPos tank() { return tank; }

    SmelteryHeat.FuelChoices fuelChoices() { return heat.fuelChoices(); }
    void cycleFuel() { heat.cycleFuel(); }
    Fuel currentFuel() { return heat.currentFuel(); }
    int availableFuelTemperature() { return currentFuel().temperature(); }
    int storedFuel(String id) { return heat.storedFuel(id); }
    public int legacyLava() { return heat.legacyLava(); }
    public int lavaAmount() { return heat.lavaAmount(); }
    public int lavaCapacity() { return heat.lavaCapacity(); }
    int burnTicks(Fuel fuel) { return heat.burnTicks(fuel); }
    int burnTicks() { return burnTicks(currentFuel()); }

    boolean alloy() {
        if(!alloyEnabled || !(level instanceof ServerLevel server) || totalMb() == 0) return false;
        var recipes = server.getServer().getRecipeManager().recipeMap();
        if(recipes != lastAlloys) {
            var ordered = new java.util.ArrayList<>(recipes.byType(ModRecipes.ALLOY.type().get()));
            ordered.sort(java.util.Comparator
                .<net.minecraft.world.item.crafting.RecipeHolder<Alloy>>comparingInt(
                    holder -> holder.value().ingredients().size())
                .reversed()
                .thenComparing(holder -> holder.id().identifier().toString()));
            orderedAlloys = List.copyOf(ordered);
            lastAlloys = recipes;
        } else if(!needsAlloyCheck) {
            return false;
        }
        needsAlloyCheck = false;
        int produced = 0;
        for(var holder : orderedAlloys) {
            var recipe = holder.value();
            int batch = recipe.result().amount();
            while(produced == 0 || batch <= ALLOY_VOLUME_PER_PULSE - produced) {
                if(!recipe.apply(liquidTransfer)) break;
                produced += batch;
                if(produced >= ALLOY_VOLUME_PER_PULSE) return true;
            }
        }
        return produced > 0;
    }

    boolean drain(Metal metal, int count) {
        if(count <= 0 || count > amount(metal)) return false;
        return drainVolume(metal, count * ModFluids.INGOT);
    }

    boolean drainVolume(Metal metal, int volume) { return liquidTransfer.drainVolume(metal, volume); }
    public List<FluidStack> visibleFluids() { return liquidTransfer.visibleFluids(); }

    @Override protected void saveAdditional(ValueOutput out) {
        super.saveAdditional(out);
        out.putIntArray("occupied_inputs", input.occupied.stream().toArray());
        for(int i = input.occupied.nextSetBit(0); i >= 0; i = input.occupied.nextSetBit(i + 1)) {
            out.store("input_" + i, ItemStack.OPTIONAL_CODEC, input.getItem(i));
        }
        out.putInt("height", height);
        out.putInt("width", width);
        out.putInt("depth", depth);
        out.store("liquids", FluidStack.CODEC.listOf(), visibleFluids());
        heat.save(out);
        out.putBoolean("alloy_enabled", alloyEnabled);
        if(center != null) out.putLong("center", center.asLong());
        if(tank != null) out.putLong("tank", tank.asLong());
        if(!heating.isEmpty()) out.store("heating", Charge.LIST_CODEC, List.copyOf(heating.values()));
    }

    @Override protected void loadAdditional(ValueInput in) {
        super.loadAdditional(in);
        needsAlloyCheck = true;
        boolean visualOnly = in.getBooleanOr("visual_only", false);
        if(!visualOnly) {
            input.clearContent();
            // 仅首次读取没有索引的旧世界需要全量查找。
            var indices = in.getIntArray("occupied_inputs").map(java.util.Arrays::stream)
                .orElseGet(() -> java.util.stream.IntStream.range(0, input.getContainerSize()));
            indices.filter(i -> i >= 0 && i < input.getContainerSize()).forEach(i -> {
                ItemStack stack = in.read("input_" + i, ItemStack.OPTIONAL_CODEC).orElse(ItemStack.EMPTY);
                if(!stack.isEmpty()) input.setItem(i, stack, true);
            });
        }
        width = Math.clamp(in.getIntOr("width", 3), 1, FurnaceStructure.MAX_WIDTH);
        depth = Math.clamp(in.getIntOr("depth", 3), 1, FurnaceStructure.MAX_WIDTH);
        height = Math.clamp(in.getIntOr("height", 1), 1, FurnaceStructure.MAX_HEIGHT);
        liquidTransfer.load(in, MAX_FLUID);
        heat.loadReserve(in);
        center = in.getLong("center").map(BlockPos::of).orElse(null);
        tank = in.getLong("tank").map(BlockPos::of).orElse(null);
        if(visualOnly) return;
        heat.load(in);
        alloyEnabled = in.getBooleanOr("alloy_enabled", true);
        heating.clear();
        reservedVolume = 0;
        var savedHeating = in.read("heating", Charge.LIST_CODEC);
        if(savedHeating.isPresent()) savedHeating.get().forEach(this::addCharge);
        else loadLegacyCharge(in);
    }

    private void loadLegacyCharge(ValueInput in) {
        Metal metal = Metal.read(in.getStringOr("pending", ""));
        int remaining = Math.clamp(in.getIntOr("progress", 0), 0, TICKS_PER_INGOT);
        int slot = Math.clamp(in.getIntOr("heating_slot", -1), -1, SmelteryMenu.MAX_INPUT - 1);
        int units = Math.clamp(in.getIntOr("pending_amount", 1), 1, 9);
        int volume = Math.clamp(in.getIntOr("pending_volume", units * ModFluids.INGOT), 0,
            CAPACITY * SmelteryMenu.MAX_INPUT * TANK_UNIT_MB);
        if(metal == null || remaining == 0 || volume == 0) return;
        ItemStack stack = in.read("pending_input", ItemStack.OPTIONAL_CODEC)
            .orElseGet(() -> new ItemStack(metal.ingot(), units));
        addCharge(new Charge(slot, metal, volume, stack, remaining, TICKS_PER_INGOT, true, 0));
    }
}
