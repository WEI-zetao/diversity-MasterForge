package community.masterforge.smeltery;

import community.masterforge.registry.ModFluids.Metal;
import community.masterforge.MasterForge;
import java.util.List;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;

public record FluidOrderPayload(int menu, List<Integer> order) implements CustomPacketPayload {
    private static final Type<FluidOrderPayload> TYPE =
        new Type<>(Identifier.fromNamespaceAndPath(MasterForge.MOD_ID, "fluid_order"));
    private static final StreamCodec<FriendlyByteBuf, FluidOrderPayload> CODEC = StreamCodec.composite(
        ByteBufCodecs.VAR_INT, FluidOrderPayload::menu,
        ByteBufCodecs.VAR_INT.apply(ByteBufCodecs.list(Metal.values().length)), FluidOrderPayload::order,
        FluidOrderPayload::new);

    @Override public Type<FluidOrderPayload> type() { return TYPE; }

    public static void register(RegisterPayloadHandlersEvent event) {
        event.registrar("1").playToServer(TYPE, CODEC, (message, context) -> {
            var player = context.player();
            if(player.containerMenu instanceof SmelteryMenu screen && screen.containerId == message.menu()
                && screen.stillValid(player)) screen.reorder(message.order());
        });
    }
}
