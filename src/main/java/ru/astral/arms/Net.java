package ru.astral.arms;

import net.minecraft.core.BlockPos;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.fml.DistExecutor;
import net.minecraftforge.network.NetworkDirection;
import net.minecraftforge.network.NetworkEvent;
import net.minecraftforge.network.NetworkRegistry;
import net.minecraftforge.network.PacketDistributor;
import net.minecraftforge.network.simple.SimpleChannel;
import ru.astral.arms.item.AstralWeapon;
import ru.astral.arms.logic.Fx;
import ru.astral.arms.logic.TimeStop;

import java.util.Optional;
import java.util.function.Supplier;

public final class Net {
    private static final String VERSION = "2";
    public static final SimpleChannel CHANNEL = NetworkRegistry.newSimpleChannel(
            new ResourceLocation(AstralArms.ID, "main"), () -> VERSION, VERSION::equals, VERSION::equals);

    public enum Action { PRIMARY, SECONDARY, MIDDLE, ABILITY }

    /** Client -> server: a button was pressed. */
    public record Press(Action action) {
        static void encode(Press p, FriendlyByteBuf b) { b.writeEnum(p.action); }
        static Press decode(FriendlyByteBuf b) { return new Press(b.readEnum(Action.class)); }

        static void handle(Press p, Supplier<NetworkEvent.Context> ctx) {
            ctx.get().enqueueWork(() -> {
                ServerPlayer player = ctx.get().getSender();
                if (player == null || player.isSpectator() || !player.isAlive() || TimeStop.isFrozen(player)) return;
                if (player.getMainHandItem().getItem() instanceof AstralWeapon w) {
                    switch (p.action) {
                        case PRIMARY -> w.primary(player);
                        case SECONDARY -> w.secondary(player);
                        case MIDDLE -> w.middle(player);
                        case ABILITY -> w.ability(player);
                    }
                }
            });
            ctx.get().setPacketHandled(true);
        }
    }

    public record FxMsg(Fx.Type type, int entity, Vec3 from, Vec3 to, float radius, int duration) {
        static void encode(FxMsg m, FriendlyByteBuf b) {
            b.writeEnum(m.type); b.writeInt(m.entity);
            b.writeDouble(m.from.x); b.writeDouble(m.from.y); b.writeDouble(m.from.z);
            b.writeDouble(m.to.x); b.writeDouble(m.to.y); b.writeDouble(m.to.z);
            b.writeFloat(m.radius); b.writeVarInt(m.duration);
        }
        static FxMsg decode(FriendlyByteBuf b) {
            return new FxMsg(b.readEnum(Fx.Type.class), b.readInt(),
                    new Vec3(b.readDouble(), b.readDouble(), b.readDouble()),
                    new Vec3(b.readDouble(), b.readDouble(), b.readDouble()), b.readFloat(), b.readVarInt());
        }
        static void handle(FxMsg m, Supplier<NetworkEvent.Context> ctx) {
            ctx.get().enqueueWork(() -> DistExecutor.unsafeRunWhenOn(Dist.CLIENT,
                    () -> () -> ru.astral.arms.client.ClientFx.receive(m)));
            ctx.get().setPacketHandled(true);
        }
    }

    public record AnimMsg(int entity, Fx.Anim anim) {
        static void encode(AnimMsg m, FriendlyByteBuf b) { b.writeInt(m.entity); b.writeEnum(m.anim); }
        static AnimMsg decode(FriendlyByteBuf b) { return new AnimMsg(b.readInt(), b.readEnum(Fx.Anim.class)); }
        static void handle(AnimMsg m, Supplier<NetworkEvent.Context> ctx) {
            ctx.get().enqueueWork(() -> DistExecutor.unsafeRunWhenOn(Dist.CLIENT,
                    () -> () -> ru.astral.arms.client.HandAnim.start(m.entity, m.anim)));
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
        CHANNEL.registerMessage(2, FxMsg.class, FxMsg::encode, FxMsg::decode, FxMsg::handle,
                Optional.of(NetworkDirection.PLAY_TO_CLIENT));
        CHANNEL.registerMessage(3, AnimMsg.class, AnimMsg::encode, AnimMsg::decode, AnimMsg::handle,
                Optional.of(NetworkDirection.PLAY_TO_CLIENT));
    }

    public static void toDimension(net.minecraft.server.level.ServerLevel level, StopState msg) {
        CHANNEL.send(PacketDistributor.DIMENSION.with(level::dimension), msg);
    }

    public static void toPlayer(ServerPlayer player, StopState msg) {
        CHANNEL.send(PacketDistributor.PLAYER.with(() -> player), msg);
    }
}
