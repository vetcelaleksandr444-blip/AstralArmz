package ru.astral.arms.logic;

import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.network.PacketDistributor;
import ru.astral.arms.Net;

/** Server side helper: tells clients to show a temporary effect or a weapon animation. */
public final class Fx {
    public enum Type { TIME_DOME, CHAIN, WEB, STRIP, STORM, ORBS, WATERFALL, WAVE, ARC, PORTAL, BURST, ANCHOR }
    public enum Anim { THRUST, SWEEP, SLAM, CHOP, JAB, FLICK, SHOVE, FLIP }

    /** duration 0 removes the effect of that type bound to that entity. */
    public static void send(ServerLevel level, Type type, int entityId, Vec3 from, Vec3 to, float radius, int duration) {
        Net.CHANNEL.send(PacketDistributor.DIMENSION.with(level::dimension),
                new Net.FxMsg(type, entityId, from, to, radius, duration));
    }

    public static void at(ServerLevel level, Type type, Vec3 pos, float radius, int duration) {
        send(level, type, -1, pos, pos, radius, duration);
    }

    public static void stop(ServerLevel level, Type type, int entityId) {
        send(level, type, entityId, Vec3.ZERO, Vec3.ZERO, 0, 0);
    }

    public static void anim(Entity who, Anim anim) {
        Net.CHANNEL.send(PacketDistributor.TRACKING_ENTITY_AND_SELF.with(() -> who),
                new Net.AnimMsg(who.getId(), anim));
    }
}
