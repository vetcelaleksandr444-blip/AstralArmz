package ru.astral.arms.logic;

import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import ru.astral.arms.AstralArms;
import ru.astral.arms.Net;
import ru.astral.arms.entity.LightDrone;
import ru.astral.arms.entity.SpaceRift;

import java.util.HashMap;
import java.util.Iterator;
import java.util.Map;
import java.util.UUID;

public final class TimeStop {
    public static final int HALF_WIDTH = 45;   // 90 x 90 blocks
    public static final int HALF_HEIGHT = 35;  // 70 blocks tall
    public static final int COOLDOWN = 90 * 20;
    private static final String FLAG = "aw_frozen";

    private record Frozen(Entity entity, Vec3 pos) {}

    private static final class Zone {
        final UUID caster;
        final BlockPos center;
        final AABB box;
        int ticks;
        final Map<UUID, Frozen> frozen = new HashMap<>();

        Zone(UUID caster, BlockPos c, int ticks) {
            this.caster = caster;
            this.center = c;
            this.ticks = ticks;
            this.box = new AABB(c.getX() - HALF_WIDTH, c.getY() - HALF_HEIGHT, c.getZ() - HALF_WIDTH,
                    c.getX() + HALF_WIDTH, c.getY() + HALF_HEIGHT, c.getZ() + HALF_WIDTH);
        }
    }

    /** At most one active time stop per dimension. */
    private static final Map<ServerLevel, Zone> ZONES = new HashMap<>();

    public static void cast(ServerPlayer player) {
        ServerLevel level = player.serverLevel();
        long left = Progress.cooldownLeft(player, "stopReady");
        if (left > 0 && !player.isCreative()) {
            player.displayClientMessage(Component.translatable("msg.astralarms.cooldown", (left + 19) / 20).withStyle(ChatFormatting.RED), true);
            return;
        }
        if (ZONES.containsKey(level)) return;
        int ticks = Progress.stopSeconds(Progress.get(player, Progress.SWORD)) * 20;
        Zone zone = new Zone(player.getUUID(), player.blockPosition(), ticks);
        ZONES.put(level, zone);
        Progress.setCooldown(player, "stopReady", COOLDOWN);
        Net.toDimension(level, new Net.StopState(zone.caster, zone.center, ticks));
        Fx.send(level, Fx.Type.TIME_DOME, -1, player.position().add(0, 1, 0), player.position(), HALF_WIDTH, ticks);
        level.playSound(null, player.blockPosition(), AstralArms.S_TIME_STOP.get(), SoundSource.PLAYERS, 4f, 1f);
    }

    public static boolean isFrozen(Entity e) {
        if (!(e.level() instanceof ServerLevel level)) return false;
        Zone z = ZONES.get(level);
        return z != null && z.frozen.containsKey(e.getUUID());
    }

    private static boolean exempt(Zone z, Entity e) {
        if (e.getUUID().equals(z.caster) || e instanceof SpaceRift) return true;
        if (e instanceof ru.astral.arms.entity.ThrownTrident t && z.caster.equals(t.ownerId())) return true;
        if (e instanceof LightDrone d && z.caster.equals(d.ownerId())) return true;
        if (e instanceof ServerPlayer p && (p.isSpectator() || p.isCreative())) return true;
        // Freshly fired projectiles fly a little and then hang in the air.
        return e instanceof net.minecraft.world.entity.projectile.Projectile && e.tickCount < 4;
    }

    public static void tick(ServerLevel level) {
        Zone z = ZONES.get(level);
        if (z == null) return;
        if (--z.ticks <= 0 || level.getPlayerByUUID(z.caster) == null) {
            end(level);
            return;
        }
        for (Entity e : level.getEntities((Entity) null, z.box, x -> !exempt(z, x))) {
            if (!z.frozen.containsKey(e.getUUID())) {
                z.frozen.put(e.getUUID(), new Frozen(e, e.position()));
                if (!(e instanceof ServerPlayer)) {
                    e.canUpdate(false);
                    e.getPersistentData().putBoolean(FLAG, true);
                }
            }
        }
        // Pin everything in place, even if something still tried to move it.
        for (Iterator<Frozen> it = z.frozen.values().iterator(); it.hasNext(); ) {
            Frozen f = it.next();
            Entity e = f.entity();
            if (e.isRemoved()) { it.remove(); continue; }
            if (e.position().distanceToSqr(f.pos()) > 1.0e-4) {
                if (e instanceof ServerPlayer p) p.teleportTo(f.pos().x, f.pos().y, f.pos().z);
                else e.setPos(f.pos().x, f.pos().y, f.pos().z);
            }
        }
        // Players who enter the dimension or reconnect still get the visuals.
        if (z.ticks % 10 == 0) {
            for (ServerPlayer p : level.players()) Net.toPlayer(p, new Net.StopState(z.caster, z.center, z.ticks));
        }
    }

    private static void release(Entity e) {
        e.canUpdate(true);
        e.getPersistentData().remove(FLAG);
        e.hurtMarked = true;
    }

    public static void end(ServerLevel level) {
        Zone z = ZONES.remove(level);
        if (z == null) return;
        Fx.stop(level, Fx.Type.TIME_DOME, -1);
        z.frozen.values().forEach(f -> { if (!(f.entity() instanceof ServerPlayer)) release(f.entity()); });
        Net.toDimension(level, new Net.StopState(z.caster, z.center, 0));
        level.playSound(null, z.center, AstralArms.S_TIME_RESUME.get(), SoundSource.PLAYERS, 4f, 1f);
    }

    public static void endAll() {
        for (ServerLevel l : ZONES.keySet().toArray(new ServerLevel[0])) end(l);
    }

    /** Safety net for entities saved to disk while frozen. */
    public static void onLoad(Entity e) {
        if (e.getPersistentData().getBoolean(FLAG) && !isFrozen(e)) release(e);
    }
}
