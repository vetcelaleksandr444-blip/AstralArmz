package ru.astral.arms;

import net.minecraft.core.BlockPos;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.fml.DistExecutor;
import net.minecraftforge.network.NetworkDirection;
import net.minecraftforge.network.NetworkEvent;
import net.minecraftforge.network.NetworkRegistry;
import net.minecraftforge.network.PacketDistributor;
import net.minecraftforge.network.simple.SimpleChannel;
import ru.astral.arms.item.SpaceBladeItem;
import ru.astral.arms.item.StormRifleItem;
import ru.astral.arms.logic.RifleAbilities;
import ru.astral.arms.logic.TimeStop;

import java.util.Optional;
import java.util.function.Supplier;

public final class Net {
    private static final String VERSION = "1";
    public static final SimpleChannel CHANNEL = NetworkRegistry.newSimpleChannel(
            new ResourceLocation(AstralArms.ID, "main"), () -> VERSION, VERSION::equals, VERSION::equals);

    public enum Action { SHOOT, MARK, ACTIVATE, ABILITY }

    /** Client -> server: a button was pressed. */
    public record Press(Action action) {
        static void encode(Press p, FriendlyByteBuf b) { b.writeEnum(p.action); }
        static Press decode(FriendlyByteBuf b) { return new Press(b.readEnum(Action.class)); }

        static void handle(Press p, Supplier<NetworkEvent.Context> ctx) {
            ctx.get().enqueueWork(() -> {
                ServerPlayer player = ctx.get().getSender();
                if (player == null || player.isSpectator() || !player.isAlive() || TimeStop.isFrozen(player)) return;
                var held = player.getMainHandItem().getItem();
                if (held instanceof StormRifleItem) {
                    switch (p.action) {
                        case SHOOT -> RifleAbilities.shoot(player);
                        case MARK -> RifleAbilities.mark(player);
                        case ACTIVATE -> RifleAbilities.activate(player);
                        case ABILITY -> RifleAbilities.summonDrone(player);
                    }
                } else if (held instanceof SpaceBladeItem && p.action == Action.ABILITY) {
                    TimeStop.cast(player);
                }
            });
            ctx.get().setPacketHandled(true);
        }
    }

    /** Server -> client: time stop started (ticks > 0) or ended (ticks == 0). */
    public record StopState(java.util.UUID caster, BlockPos center, int ticks) {
        static void encode(StopState s, FriendlyByteBuf b) { b.writeUUID(s.caster); b.writeBlockPos(s.center); b.writeVarInt(s.ticks); }
        static StopState decode(FriendlyByteBuf b) { return new StopState(b.readUUID(), b.readBlockPos(), b.readVarInt()); }

        static void handle(StopState s, Supplier<NetworkEvent.Context> ctx) {
            ctx.get().enqueueWork(() -> DistExecutor.unsafeRunWhenOn(Dist.CLIENT,
                    () -> () -> ru.astral.arms.client.ClientTimeStop.receive(s.caster, s.center, s.ticks)));
            ctx.get().setPacketHandled(true);
        }
    }

    static void init() {
        CHANNEL.registerMessage(0, Press.class, Press::encode, Press::decode, Press::handle,
                Optional.of(NetworkDirection.PLAY_TO_SERVER));
        CHANNEL.registerMessage(1, StopState.class, StopState::encode, StopState::decode, StopState::handle,
                Optional.of(NetworkDirection.PLAY_TO_CLIENT));
    }

    public static void toDimension(net.minecraft.server.level.ServerLevel level, StopState msg) {
        CHANNEL.send(PacketDistributor.DIMENSION.with(level::dimension), msg);
    }

    public static void toPlayer(ServerPlayer player, StopState msg) {
        CHANNEL.send(PacketDistributor.PLAYER.with(() -> player), msg);
    }
}
