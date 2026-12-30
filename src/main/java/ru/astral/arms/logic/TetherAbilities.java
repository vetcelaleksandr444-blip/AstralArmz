package ru.astral.arms.logic;

import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;
import ru.astral.arms.AstralArms;

import java.util.*;

/** "Eclipse Tether": three phase combo, vector dash and the astral web. */
public final class TetherAbilities {
    private static final int MARK_TIME = 80;
    private static final double WEB_RADIUS = 8;
    private static final int WEB_TIME = 6 * 20;

    private static final class State {
        int phase;              // 0 thrust, 1 sweep, 2 slam
        long lastSwing;
        int pulled;
        long finisherUntil;
    }

    private static final class Web {
        final ServerLevel level;
        final Vec3 center;
        final long until;
        final Set<LivingEntity> caught = new HashSet<>();
        Web(ServerLevel l, Vec3 c, long u) { level = l; center = c; until = u; }
    }

    private record Mark(long until, UUID owner) {}

    private static final Map<UUID, State> STATES = new HashMap<>();
    private static final Map<LivingEntity, Mark> MARKS = new HashMap<>();
    private static final Map<UUID, Web> WEBS = new HashMap<>();
    private static final Map<LivingEntity, Long> STUNNED = new HashMap<>();

    public static boolean isStunned(Entity e) {
        return e instanceof LivingEntity l && STUNNED.getOrDefault(l, 0L) > e.level().getGameTime();
    }

    private static boolean marked(LivingEntity e, ServerPlayer p) {
        Mark m = MARKS.get(e);
        return m != null && m.owner().equals(p.getUUID()) && m.until() > p.level().getGameTime();
    }

    private static void mark(LivingEntity e, ServerPlayer p, int ticks) {
        MARKS.put(e, new Mark(p.level().getGameTime() + ticks, p.getUUID()));
        Fx.send(p.serverLevel(), Fx.Type.ANCHOR, e.getId(), e.position(), e.position(), 0.7f, ticks);
    }

    private static void unmark(LivingEntity e) {
        MARKS.remove(e);
        if (e.level() instanceof ServerLevel l) Fx.stop(l, Fx.Type.ANCHOR, e.getId());
    }

    public static void attack(ServerPlayer p) {
        long now = p.level().getGameTime();
        State s = STATES.computeIfAbsent(p.getUUID(), k -> new State());
        if (now - s.lastSwing > 40) { s.phase = 0; s.pulled = 0; }
        if (s.finisherUntil > now) s.phase = 2;
        if (!Combat.ready(p, "aw_tether", s.phase == 2 ? 14 : 8)) return;
        s.lastSwing = now;
        s.finisherUntil = 0;
        ServerLevel level = p.serverLevel();
        p.swing(net.minecraft.world.InteractionHand.MAIN_HAND, true);
        Vec3 look = p.getLookAngle();
        Vec3 hand = p.getEyePosition().add(0, -0.4, 0);

        if (s.phase == 0) {                 // short thrust: anchors the target
            Fx.anim(p, Fx.Anim.THRUST);
            Vec3 end = Combat.lookEnd(p, 5.5);
            Fx.send(level, Fx.Type.CHAIN, p.getId(), hand, end, 0, 8);
            Combat.sound(p, AstralArms.S_CHAIN.get(), 1f, 1.2f);
            Combat.line(p, 5.5, 0.4).stream().findFirst().ifPresent(t -> {
                if (Combat.hurt(p, t, 8f)) ricochet(p, t, 8f);
                if (t.isAlive()) mark(t, p, MARK_TIME);
            });
        } else if (s.phase == 1) {          // sweeping arc: drags everything together
            Fx.anim(p, Fx.Anim.SWEEP);
            Vec3 flat = look.multiply(1, 0, 1).normalize();
            Vec3 focus = p.position().add(flat.scale(3)).add(0, 0.8, 0);
            Fx.send(level, Fx.Type.ARC, p.getId(), hand, p.position().add(0, 1, 0), 5f, 8);
            Combat.sound(p, AstralArms.S_CHAIN.get(), 1.3f, 0.8f);
            Set<LivingEntity> hit = new LinkedHashSet<>(Combat.around(level, p.position().add(0, 1, 0), 5,
                    e -> Combat.canHit(e, p) && e.position().subtract(p.position()).multiply(1, 0, 1).normalize().dot(flat) > 0.2));
            for (LivingEntity e : MARKS.keySet()) {
                if (marked(e, p) && e.isAlive() && e.level() == level && e.distanceTo(p) < 16) hit.add(e);
            }
            s.pulled = hit.size();
            LivingEntity first = null;
            for (LivingEntity t : hit) {
                if (Combat.hurt(p, t, 8f) && first == null) first = t;
                Vec3 to = focus.subtract(t.position());
                Combat.push(t, new Vec3(to.x * 0.28, 0.25, to.z * 0.28));
                if (t.isAlive()) mark(t, p, MARK_TIME);
            }
            if (first != null) ricochet(p, first, 8f);
        } else {                            // slam: detonates anchors
            Fx.anim(p, Fx.Anim.SLAM);
            Vec3 end = Combat.lookEnd(p, 7);
            var direct = Combat.line(p, 7, 0.5);
            if (!direct.isEmpty()) end = direct.get(0).getBoundingBox().getCenter();
            Fx.send(level, Fx.Type.CHAIN, p.getId(), hand, end, 0, 10);
            float power = 10f + Math.min(20f, s.pulled * 4f);
            Set<LivingEntity> victims = new LinkedHashSet<>(Combat.around(level, end, 3.5, e -> Combat.canHit(e, p)));
            for (LivingEntity e : new ArrayList<>(MARKS.keySet())) {
                if (marked(e, p) && e.isAlive() && e.level() == level && e.position().distanceTo(end) < 8) victims.add(e);
            }
            int exploded = 0;
            for (LivingEntity t : victims) {
                if (marked(t, p)) exploded++;
                Vec3 c = t.getBoundingBox().getCenter();
                level.sendParticles(ParticleTypes.REVERSE_PORTAL, c.x, c.y, c.z, 30, 0.3, 0.3, 0.3, 0.2);
                Combat.hurt(p, t, power);
                Combat.push(t, new Vec3(0, 0.6 + Math.min(0.5, s.pulled * 0.1), 0));
                unmark(t);
            }
            Fx.at(level, Fx.Type.BURST, end, 2.5f + s.pulled * 0.4f, 12);
            level.playSound(null, end.x, end.y, end.z, AstralArms.S_BURST.get(), net.minecraft.sounds.SoundSource.PLAYERS, 1.6f, 1f);
            // Exploded anchors charge the ultimate: 2 seconds each.
            if (exploded > 0) {
                long left = Progress.cooldownLeft(p, "webReady");
                if (left > 0) Progress.setCooldown(p, "webReady", (int) Math.max(0, left - exploded * 40L));
            }
            s.pulled = 0;
        }
        s.phase = (s.phase + 1) % 3;
    }

    /** A hit on anything inside the web travels to all other prisoners at 40%. */
    private static void ricochet(ServerPlayer p, LivingEntity source, float amount) {
        Web w = WEBS.get(p.getUUID());
        if (w == null || !w.caught.contains(source)) return;
        for (LivingEntity other : new ArrayList<>(w.caught)) {
            if (other == source || !other.isAlive()) continue;
            Fx.send(w.level, Fx.Type.CHAIN, -1, source.getBoundingBox().getCenter(), other.getBoundingBox().getCenter(), 0, 6);
            Combat.hurt(p, other, amount * 0.4f);
        }
    }

    public static void dash(ServerPlayer p) {
        if (!Combat.cooled(p, "dashReady")) return;
        ServerLevel level = p.serverLevel();
        State s = STATES.computeIfAbsent(p.getUUID(), k -> new State());
        Vec3 hand = p.getEyePosition().add(0, -0.4, 0);
        var targets = Combat.line(p, 24, 0.6);
        Vec3 end;
        if (!targets.isEmpty()) {
            LivingEntity t = targets.get(0);
            end = t.getBoundingBox().getCenter();
            if (RifleAbilities.isBoss(t)) {
                pullSelf(p, end);
            } else if (p.isShiftKeyDown()) {
                Vec3 mine = p.position(), theirs = t.position();
                Fx.at(level, Fx.Type.PORTAL, mine.add(0, 1, 0), 1.2f, 14);
                Fx.at(level, Fx.Type.PORTAL, theirs.add(0, 1, 0), 1.2f, 14);
                p.teleportTo(theirs.x, theirs.y, theirs.z);
                t.teleportTo(mine.x, mine.y, mine.z);
            } else {
                Vec3 to = p.position().add(p.getLookAngle().multiply(1, 0, 1).normalize().scale(1.8));
                t.teleportTo(to.x, p.getY(), to.z);
                t.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 20, 9));
                STUNNED.put(t, level.getGameTime() + 20);
                s.finisherUntil = level.getGameTime() + 40;
                s.lastSwing = level.getGameTime();
            }
        } else {
            end = Combat.lookEnd(p, 24);
            if (end.distanceTo(p.getEyePosition()) > 23.9) return;   // hit nothing
            pullSelf(p, end);
            s.finisherUntil = level.getGameTime() + 40;
            s.lastSwing = level.getGameTime();
        }
        Fx.send(level, Fx.Type.CHAIN, p.getId(), hand, end, 0, 10);
        Fx.anim(p, Fx.Anim.THRUST);
        Combat.sound(p, AstralArms.S_CHAIN.get(), 1.4f, 1.4f);
        Progress.setCooldown(p, "dashReady", 5 * 20);
    }

    private static void pullSelf(ServerPlayer p, Vec3 to) {
        Vec3 d = to.subtract(p.position());
        Vec3 v = d.normalize().scale(Math.min(2.4, 0.5 + d.length() * 0.11)).add(0, 0.25, 0);
        p.setDeltaMovement(v);
        p.hurtMarked = true;
        p.getPersistentData().putLong("aw_nofall", p.level().getGameTime() + 60);
    }

    public static void web(ServerPlayer p) {
        ServerLevel level = p.serverLevel();
        Web active = WEBS.get(p.getUUID());
        if (active != null) {           // second press: collapse into the center
            for (LivingEntity e : active.caught) {
                if (!e.isAlive() || RifleAbilities.isBoss(e)) continue;
                e.teleportTo(active.center.x, active.center.y, active.center.z);
                Combat.push(e, Vec3.ZERO);
                STUNNED.put(e, level.getGameTime() + 30);
            }
            Fx.at(level, Fx.Type.BURST, active.center.add(0, 1, 0), 3f, 14);
            Combat.sound(p, AstralArms.S_BURST.get(), 1.6f, 0.7f);
            WEBS.remove(p.getUUID());
            Fx.stop(active.level, Fx.Type.WEB, p.getId());
            return;
        }
        if (!Combat.cooled(p, "webReady")) return;
        WEBS.put(p.getUUID(), new Web(level, p.position(), level.getGameTime() + WEB_TIME));
        Progress.setCooldown(p, "webReady", 28 * 20);
        Fx.send(level, Fx.Type.WEB, p.getId(), p.position(), p.position(), (float) WEB_RADIUS, WEB_TIME);
        Fx.anim(p, Fx.Anim.SLAM);
        Combat.sound(p, AstralArms.S_BURST.get(), 1.4f, 1.3f);
    }

    public static void tick(ServerLevel level) {
        long now = level.getGameTime();
        MARKS.entrySet().removeIf(e -> e.getKey().level() == level && (!e.getKey().isAlive() || e.getValue().until() <= now));
        STUNNED.entrySet().removeIf(e -> e.getKey().level() == level && (!e.getKey().isAlive() || e.getValue() <= now));
        for (Iterator<Map.Entry<UUID, Web>> it = WEBS.entrySet().iterator(); it.hasNext(); ) {
            var entry = it.next();
            Web w = entry.getValue();
            if (w.level != level) continue;
            ServerPlayer owner = level.getServer().getPlayerList().getPlayer(entry.getKey());
            if (owner == null || owner.level() != level || now >= w.until) {
                it.remove();
                continue;
            }
            w.caught.addAll(Combat.around(level, w.center.add(0, 1, 0), WEB_RADIUS, e -> Combat.isFoe(e, owner)));
            for (LivingEntity e : w.caught) {
                if (!e.isAlive() || TimeStop.isFrozen(e)) continue;
                if (!marked(e, owner)) mark(e, owner, (int) (w.until - now));
                Vec3 out = e.position().subtract(w.center);
                if (out.length() > WEB_RADIUS - 0.6) Combat.push(e, out.normalize().scale(-0.7).add(0, 0.1, 0));
            }
        }
    }

    public static void forget(UUID id) {
        STATES.remove(id);
        WEBS.remove(id);
    }

    public static void clear() {
        STATES.clear();
        MARKS.clear();
        WEBS.clear();
        STUNNED.clear();
    }
}
