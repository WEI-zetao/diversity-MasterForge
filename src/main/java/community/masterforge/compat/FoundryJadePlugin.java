package community.masterforge.compat;

import community.masterforge.MasterForge;
import community.masterforge.registry.ModFluids;
import community.masterforge.smeltery.CastingEntity;
import community.masterforge.smeltery.FaucetEntity;
import community.masterforge.smeltery.FoundryPortBlock;
import community.masterforge.smeltery.FoundryBlock;
import community.masterforge.smeltery.FoundryDrainEntity;
import community.masterforge.smeltery.TinkerTankEntity;
import java.util.ArrayList;
import java.util.List;
import net.neoforged.neoforge.fluids.FluidStack;
import snownee.jade.api.Accessor;
import snownee.jade.api.view.ProgressView;
import snownee.jade.api.fluid.JadeFluidObject;
import snownee.jade.api.view.ClientViewGroup;
import snownee.jade.api.view.FluidView;
import snownee.jade.api.view.IClientExtensionProvider;
import snownee.jade.api.view.IServerExtensionProvider;
import snownee.jade.api.view.ViewGroup;
import community.masterforge.smeltery.SmelteryEntity;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.world.level.block.entity.BlockEntity;
import snownee.jade.api.BlockAccessor;
import snownee.jade.api.IBlockComponentProvider;
import snownee.jade.api.IServerDataProvider;
import snownee.jade.api.ITooltip;
import snownee.jade.api.IWailaClientRegistration;
import snownee.jade.api.IWailaCommonRegistration;
import snownee.jade.api.IWailaPlugin;
import snownee.jade.api.WailaPlugin;
import snownee.jade.api.config.IPluginConfig;

@WailaPlugin
public final class FoundryJadePlugin implements IWailaPlugin {
    @Override public void register(IWailaCommonRegistration registration) {
        registration.registerFluidStorage(Storage.INSTANCE, SmelteryEntity.class);
        registration.registerFluidStorage(Storage.INSTANCE, FoundryDrainEntity.class);
        registration.registerFluidStorage(Storage.INSTANCE, CastingEntity.class);
        registration.registerProgress(Cooling.INSTANCE, CastingEntity.class);
        registration.registerBlockDataProvider(ServerContents.INSTANCE, CastingEntity.class);
    }

    @Override public void registerClient(IWailaClientRegistration registration) {
        registration.registerBlockComponent(ClientContents.INSTANCE, FoundryBlock.class);
        registration.registerBlockComponent(FaucetFilter.INSTANCE, FoundryPortBlock.class);
        registration.registerProgressClient(CoolingClient.INSTANCE);
        registration.registerFluidStorageClient(StorageClient.INSTANCE);
    }

    private static final Identifier UID = Identifier.fromNamespaceAndPath(MasterForge.MOD_ID, "foundry_contents");

    private enum FaucetFilter implements IBlockComponentProvider {
        INSTANCE;

        private static final Identifier ID = Identifier.fromNamespaceAndPath(MasterForge.MOD_ID, "faucet_filter");
        @Override public Identifier getUid() { return ID; }

        @Override public void appendTooltip(ITooltip tooltip, BlockAccessor accessor, IPluginConfig config) {
            if(accessor.getBlockEntity() instanceof FaucetEntity faucet && !faucet.filter().isEmpty()) {
                tooltip.add(Component.translatable("message.masterforge.faucet_filter",
                    faucet.filter().getFluid().getFluidType().getDescription()));
            }
        }
    }

    private static final Identifier FLUIDS = Identifier.fromNamespaceAndPath(MasterForge.MOD_ID, "foundry_fluids");

    private static final Identifier COOLING = Identifier.fromNamespaceAndPath(MasterForge.MOD_ID, "casting_progress");

    private enum Cooling implements IServerExtensionProvider<ProgressView.Data> {
        INSTANCE;

        @Override public Identifier getUid() { return COOLING; }

        @Override public List<ViewGroup<ProgressView.Data>> getGroups(Accessor<?> accessor) {
            if(!(accessor instanceof BlockAccessor block) || !(block.getBlockEntity() instanceof CastingEntity table)
                || table.cooling() == 0) return null;
            var progress = new ProgressView.Data(table.coolingProgress(0F));
            return List.of(new ViewGroup<>(List.of(progress), java.util.Optional.empty(), java.util.Optional.empty()));
        }
    }

    private enum CoolingClient implements IClientExtensionProvider<ProgressView.Data, ProgressView> {
        INSTANCE;

        @Override public Identifier getUid() { return COOLING; }

        @Override public List<ClientViewGroup<ProgressView>> getClientGroups(Accessor<?> accessor, List<ViewGroup<ProgressView.Data>> groups) {
            return ClientViewGroup.map(groups, ProgressView::read, (source, target) -> {
                for(var view : target.views) {
                    view.text = Component.translatable("jade.masterforge.casting_progress");
                    view.style.canDecrease(true);
                }
            });
        }
    }

    private enum Storage implements IServerExtensionProvider<FluidView.Data> {
        INSTANCE;

        @Override public Identifier getUid() { return FLUIDS; }

        @Override public List<ViewGroup<FluidView.Data>> getGroups(Accessor<?> accessor) {
            if(!(accessor instanceof BlockAccessor block)) return null;
            var entity = block.getBlockEntity();
            if(entity instanceof FoundryDrainEntity drain) entity = drain.controller();
            if(entity instanceof SmelteryEntity furnace) {
                if(furnace.center() == null) return List.of();
                return shared(furnace.visibleFluids(), furnace.capacityMb(), true);
            }
            if(entity instanceof TinkerTankEntity tank && tank.volume() != null) {
                return shared(tank.fluids().copyToList(), tank.volume().capacity(), false);
            }
            if(entity instanceof CastingEntity casting) {
                var fluid = casting.visibleRecipeFluid();
                if(fluid.isEmpty() && casting.liquid() != null && casting.visibleCastingAmount() > 0)
                    fluid = ModFluids.resource(casting.liquid()).toStack(casting.visibleCastingAmount());
                if(fluid.isEmpty()) return List.of();
                return shared(List.of(fluid), Math.max(fluid.getAmount(), casting.targetVolume()), false);
            }
            return null;
        }
    }

    // One tank per group. The first smeltery layer is the next fluid to drain.
    static List<ViewGroup<FluidView.Data>> shared(List<FluidStack> stacks, int capacity, boolean ordered) {
        var fluids = stacks.stream().filter(stack -> !stack.isEmpty())
            .map(stack -> JadeFluidObject.of(stack.getFluid(), stack.getAmount(), stack.getComponentsPatch())).toList();
        var group = new ViewGroup<>(List.of(new FluidView.Data(fluids, capacity)));
        if(ordered) group.getExtraData().putBoolean("ordered", true);
        return List.of(group);
    }

    enum StorageClient implements IClientExtensionProvider<FluidView.Data, FluidView> {
        INSTANCE;

        @Override public Identifier getUid() { return FLUIDS; }

        @Override public List<ClientViewGroup<FluidView>> getClientGroups(Accessor<?> accessor,
                List<ViewGroup<FluidView.Data>> groups) {
            var result = new ArrayList<ClientViewGroup<FluidView>>();
            for(var group : groups) {
                for(var tank : group.views) {
                    if(tank.capacity() <= 0) continue;
                    var views = new ArrayList<FluidView>();
                    boolean ordered = group.getExtraData().getBooleanOr("ordered", false);
                    long used = 0;
                    for(var fluid : tank.fluids()) {
                        var view = FluidView.readDefault(new FluidView.Data(fluid, tank.capacity()));
                        if(ordered && views.isEmpty()) view.fluidName = Component.literal("▶ ").append(view.fluidName);
                        if(tank.fluids().size() > 1)
                            view.overrideText = Component.empty().append(view.fluidName).append(" ").append(view.current);
                        views.add(view);
                        used += fluid.getAmount();
                    }
                    if(views.isEmpty()) views.add(FluidView.readDefault(tank));
                    var panel = new ClientViewGroup<>(views);
                    if(views.size() > 1) panel.title = Component.literal(used + "/" + tank.capacity() + " mB");
                    result.add(panel);
                }
            }
            return result;
        }
    }

    private static boolean collectContents(CompoundTag data, BlockEntity entity) {
        if(entity instanceof CastingEntity casting) {
            data.putBoolean("filled", casting.hasPendingFluid());
            data.putInt("cooling", casting.cooling());
            data.putBoolean("casting", true);
            if(casting.hasCooledResult()) {
                var result = casting.displayedItem();
                data.putString("casting_result", BuiltInRegistries.ITEM.getKey(result.getItem()).toString());
                data.putInt("casting_result_count", result.getCount());
            }
        } else {
            return false;
        }
        return true;
    }

    private enum ServerContents implements IServerDataProvider<BlockAccessor> {
        INSTANCE;

        @Override public Identifier getUid() {
            return UID;
        }

        @Override public void appendServerData(CompoundTag data, BlockAccessor accessor) {
            var contents = new CompoundTag();
            if (collectContents(contents, accessor.getBlockEntity())) data.put("masterforge_foundry", contents);
        }

    }

    private enum ClientContents implements IBlockComponentProvider {
        INSTANCE;

        @Override public Identifier getUid() {
            return UID;
        }

        @Override public void appendTooltip(ITooltip tooltip, BlockAccessor accessor, IPluginConfig config) {
            var serverContents = accessor.getServerData().getCompound("masterforge_foundry");
            CompoundTag data = serverContents.orElseGet(CompoundTag::new);
            // 方块实体已通过 Minecraft 同步，只有客户端安装 Jade 时也能显示。
            if(serverContents.isEmpty() && !collectContents(data, accessor.getBlockEntity())) return;
            int cooling = data.getIntOr("cooling", 0);
            int resultCount = data.getIntOr("casting_result_count", 0);
            if(resultCount > 0) {
                var resultId = Identifier.tryParse(data.getStringOr("casting_result", ""));
                if(resultId != null) {
                    var result = BuiltInRegistries.ITEM.getValue(resultId).getDefaultInstance();
                    tooltip.add(Component.translatable("jade.masterforge.casting_result", result.getHoverName(), resultCount));
                }
            } else if(data.getBooleanOr("casting", false) && !data.getBooleanOr("filled", false) && cooling == 0) {
                tooltip.add(Component.translatable("jade.masterforge.casting_empty"));
            }
        }
    }
}
