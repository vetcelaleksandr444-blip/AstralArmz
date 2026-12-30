package ru.astral.arms.logic;

import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import ru.astral.arms.AstralArms;

import java.util.*;

/** "Shift Glass": grains of sand, vessel inversion and the sandstorm. */
public final class GlassAbilities {
    private static final double STORM_RADIUS = 7;
    private static final int MODE_TIME = 6 * 20;
    private static final UUID SHRED = UUID.fromString("5d1f6c1e-8a4b-4a0f-9a55-2f3a7a1c9b10");

    private static final class State {
        int phase;
        long lastSwing;
        long modeUntil;
        boolean ash;
        int bonus;          // extra grains from storm kills
    }

    private static final class Grains { int count; long until; }
    private record Strip(ServerLevel level, UUID owner, Vec3 a, Vec3 b, long until) {}
    private static final class Storm {
        final ServerLevel level;
        final Vec3 center;
        final long until;
        final Set<LivingEntity> inside = new HashSet<>();
        Storm(ServerLevel l, Vec3 c, long u) { level = l; center = c; until = u; }
    }
    private record Refund(UUID player, float amount, long at) {}
    private record Wall(ServerLevel level, BlockPos pos, long until) {}

    private static final Map<UUID, State> STATES = new HashMap<>();
    private static final Map<LivingEntity, Grains> GRAINS = new HashMap<>();
    private static final Map<LivingEntity, Long> SHREDDED = new HashMap<>();
    private static final Map<UUID, Storm> STORMS = new HashMap<>();
    private static final List<Strip> STRIPS = new ArrayList<>();
    private static final List<Refund> REFUNDS = new ArrayList<>();
    private static final List<Wall> WALLS = new ArrayList<>();

    private static State state(ServerPlayer p) { return STATES.computeIfAbsent(p.getUUID(), k -> new State()); }

    private static boolean mode(ServerPlayer p, boolean ash) {
        State s = STATES.get(p.getUUID());
        return s != null && s.ash == ash && s.modeUntil > p.level().getGameTime();
    }

    private static void addGrain(LivingEntity t, int n) {
        Grains g = GRAINS.computeIfAbsent(t, k -> new Grains());
        g.count = Math.min(5, g.count + n);
        g.until = t.level().getGameTime() + 160;
    }

    private static void sand(ServerLevel level, Vec3 at, int count, double spread) {
        level.sendParticles(new BlockParticleOption(ParticleTypes.FALLING_DUST, Blocks.SAND.defaultBlockState()),
                at.x, at.y, at.z, count, spread, spread, spread, 0.02);
    }

    public static void attack(ServerPlayer p) {
        long now = p.level().getGameTime();
        State s = state(p);
        if (now - s.lastSwing > 40) s.phase = 0;
        if (!Combat.ready(p, "aw_glass", mode(p, false) ? 5 : 10)) return;
        s.lastSwing = now;
        ServerLevel level = p.serverLevel();
        p.swing(InteractionHand.MAIN_HAND, true);
        Vec3 look = p.getLookAngle();

        if (s.phase == 0) {                 // edge jab: knocks grains loose
            Fx.anim(p, Fx.Anim.JAB);
            Combat.sound(p, AstralArms.S_SAND.get(), 0.8f, 1.4f);
            Combat.line(p, 4, 0.4).stream().findFirst().ifPresent(t -> {
                Combat.hurt(p, t, 6f);
                addGrain(t, 2 + s.bonus);
                s.bonus = 0;
                t.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 40, 0));
                sand(level, t.getBoundingBox().getCenter(), 14, 0.3);
            });
        } else if (s.phase == 1) {          // wrist flip: cone of sand
            Fx.anim(p, Fx.Anim.FLICK);
            Combat.sound(p, AstralArms.S_SAND.get(), 1.2f, 1f);
            for (int i = 1; i <= 12; i++) sand(level, p.getEyePosition().add(look.scale(i * 0.45)).add(0, -0.3, 0), 3 + i, i * 0.06);
            for (LivingEntity t : Combat.around(level, p.getEyePosition(), 6,
                    e -> Combat.canHit(e, p) && e.getBoundingBox().getCenter().subtract(p.getEyePosition()).normalize().dot(look) > 0.75)) {
                Combat.hurt(p, t, 7f);
                addGrain(t, 1);
                shred(t, now + 80);
                t.addEffect(new MobEffectInstance(MobEffects.WEAKNESS, 60, 1));
                if (t instanceof Mob m) m.setTarget(null);       // blinded: loses sight of you
            }
        } else {                            // shove: detonates grains, stronger on wounded targets
            Fx.anim(p, Fx.Anim.SHOVE);
            Combat.line(p, 5, 0.7).forEach(t -> {
                Grains g = GRAINS.remove(t);
                int grains = g == null ? 0 : g.count;
                float missing = 1f - t.getHealth() / t.getMaxHealth();
                Vec3 c = t.getBoundingBox().getCenter();
                sand(level, c, 20 + grains * 10, 0.5);
                level.sendParticles(ParticleTypes.CRIT, c.x, c.y, c.z, grains * 8, 0.3, 0.3, 0.3, 0.4);
                Combat.hurt(p, t, 8f + grains * 3f * (1f + missing));
                Combat.push(t, look.multiply(0.9, 0, 0.9).add(0, 0.3, 0));
            });
            Combat.sound(p, AstralArms.S_BURST.get(), 0.9f, 1.8f);
        }
        if (mode(p, false)) {
            Vec3 a = p.position().add(0, 0.1, 0);
            Vec3 b = a.add(look.multiply(1, 0, 1).normalize().scale(7));
            STRIPS.add(new Strip(level, p.getUUID(), a, b, now + 60));
            Fx.send(level, Fx.Type.STRIP, -1, a, b, 0.6f, 60);
        }
        s.phase = (s.phase + 1) % 3;
    }

    private static void shred(LivingEntity t, long until) {
        AttributeInstance armor = t.getAttribute(Attributes.ARMOR);
        if (armor == null) return;
        if (armor.getModifier(SHRED) == null) {
            armor.addTransientModifier(new AttributeModifier(SHRED, "aw_shred", -8, AttributeModifier.Operation.ADDITION));
        }
        SHREDDED.put(t, until);
    }

    public static void invert(ServerPlayer p) {
        if (!Combat.cooled(p, "flipReady")) return;
        ServerLevel level = p.serverLevel();
        State s = state(p);
        s.ash = !s.ash;
        s.modeUntil = level.getGameTime() + MODE_TIME;
        var tag = p.getMainHandItem().getOrCreateTag();
        tag.putBoolean("ash", s.ash);
        Progress.setCooldown(p, "flipReady", 4 * 20);
        Fx.anim(p, Fx.Anim.FLIP);
        Combat.sound(p, AstralArms.S_FLIP.get(), 1f, s.ash ? 0.8f : 1.2f);
        p.displayClientMessage(net.minecraft.network.chat.Component.translatable(s.ash ? "msg.astralarms.ash" : "msg.astralarms.quartz"), true);
        // Flipping in the middle of the combo skips the recovery and lunges into range.
        if (s.phase == 2 && level.getGameTime() - s.lastSwing < 20) {
            Vec3 v = p.getLookAngle().multiply(1, 0, 1).normalize().scale(1.3).add(0, 0.15, 0);
            p.setDeltaMovement(v);
            p.hurtMarked = true;
            p.getPersistentData().putLong("aw_glass", 0L);
        }
    }

    /** Ash mode: two seconds after a hit, part of it comes back as a shield. */
    public static void onPlayerHurt(ServerPlayer p, float amount) {
        if (mode(p, true)) REFUNDS.add(new Refund(p.getUUID(), amount * 0.5f, p.level().getGameTime() + 40));
    }

    public static void storm(ServerPlayer p) {
        ServerLevel level = p.serverLevel();
        Storm active = STORMS.remove(p.getUUID());
        if (active != null) {
            compress(p, active);
            return;
        }
        if (!Combat.cooled(p, "stormReady")) return;
        STORMS.put(p.getUUID(), new Storm(level, p.position(), level.getGameTime() + 100));
        Progress.setCooldown(p, "stormReady", 25 * 20);
        Fx.send(level, Fx.Type.STORM, p.getId(), p.position(), p.position(), (float) STORM_RADIUS, 100);
        Fx.anim(p, Fx.Anim.SLAM);
        Combat.sound(p, AstralArms.S_SAND.get(), 2f, 0.6f);
    }

    private static void compress(ServerPlayer p, Storm storm) {
        ServerLevel level = storm.level;
        Fx.stop(level, Fx.Type.STORM, p.getId());
        for (LivingEntity t : Combat.around(level, storm.center.add(0, 1, 0), STORM_RADIUS, e -> Combat.isFoe(e, p))) {
            Vec3 to = storm.center.subtract(t.position());
            Combat.push(t, to.scale(0.2).add(0, 0.5, 0));
            Combat.hurt(p, t, 20f);
        }
        BlockPos base = BlockPos.containing(storm.center);
        for (int x = -1; x <= 1; x++) for (int y = 0; y <= 2; y++) for (int z = -1; z <= 1; z++) {
            if (Math.abs(x) + Math.abs(z) + Math.abs(y - 1) > 2) continue;
            BlockPos at = base.offset(x, y, z);
            if (level.getBlockState(at).isAir() && level.getEntitiesOfClass(LivingEntity.class, new AABB(at)).isEmpty()) {
                level.setBlockAndUpdate(at, Blocks.SANDSTONE.defaultBlockState());
                WALLS.add(new Wall(level, at, level.getGameTime() + 120));
            }
        }
        sand(level, storm.center.add(0, 1, 0), 200, 2);
        Fx.at(level, Fx.Type.BURST, storm.center.add(0, 1, 0), 4f, 14);
        level.playSound(null, base, AstralArms.S_BURST.get(), net.minecraft.sounds.SoundSource.PLAYERS, 2f, 0.6f);
    }

    public static boolean isTemporary(net.minecraft.world.level.LevelAccessor level, BlockPos pos) {
        return WALLS.stream().anyMatch(w -> w.level() == level && w.pos().equals(pos));
    }

    private static void remove(Wall w) {
        if (w.level().getBlockState(w.pos()).is(Blocks.SANDSTONE)) w.level().removeBlock(w.pos(), false);
    }

    public static void tick(ServerLevel level) {
        long now = level.getGameTime();
        GRAINS.entrySet().removeIf(e -> e.getKey().level() == level && (!e.getKey().isAlive() || e.getValue().until <= now));
        SHREDDED.entrySet().removeIf(e -> {
            if (e.getKey().level() != level || (e.getKey().isAlive() && e.getValue() > now)) return false;
            AttributeInstance armor = e.getKey().getAttribute(Attributes.ARMOR);
            if (armor != null) armor.removeModifier(SHRED);
            return true;
        });
        WALLS.removeIf(w -> {
            if (w.level() != level || w.until() > now) return false;
            remove(w);
            return true;
        });
        STRIPS.removeIf(s -> s.until() <= now && s.level() == level);
        for (Strip s : STRIPS) {
            if (s.level() != level) continue;
            ServerPlayer owner = level.getServer().getPlayerList().getPlayer(s.owner());
            if (owner == null) continue;
            Vec3 mid = s.a().lerp(s.b(), 0.5);
            Vec3 ab = s.b().subtract(s.a());
            for (LivingEntity t : Combat.around(level, mid, 5, e -> Combat.isFoe(e, owner))) {
                double k = Math.max(0, Math.min(1, t.position().subtract(s.a()).dot(ab) / ab.lengthSqr()));
                Vec3 pull = s.a().add(ab.scale(k)).subtract(t.position()).multiply(1, 0, 1);
                if (pull.length() > 0.3 && pull.length() < 3.5) {
                    Combat.push(t, t.getDeltaMovement().add(pull.normalize().scale(0.09)));
                }
            }
        }
        List<Refund> due = new ArrayList<>();
        REFUNDS.removeIf(r -> {
            ServerPlayer p = level.getServer().getPlayerList().getPlayer(r.player());
            if (p == null) return true;
            if (p.level() != level || r.at() > now) return false;
            due.add(r);
            return true;
        });
        for (Refund r : due) {
            ServerPlayer p = level.getServer().getPlayerList().getPlayer(r.player());
            if (p == null || !p.isAlive()) continue;
            p.setAbsorptionAmount(Math.min(12f, p.getAbsorptionAmount() + r.amount()));
            for (LivingEntity t : Combat.around(level, p.position().add(0, 1, 0), 4, e -> Combat.isFoe(e, p))) {
                Vec3 away = t.position().subtract(p.position()).multiply(1, 0, 1).normalize();
                Combat.push(t, new Vec3(away.x, 0.35, away.z));
            }
            sand(level, p.position().add(0, 1, 0), 40, 0.9);
        }
        tickStorms(level, now);
    }

    private static void tickStorms(ServerLevel level, long now) {
        for (Iterator<Map.Entry<UUID, Storm>> it = STORMS.entrySet().iterator(); it.hasNext(); ) {
            var entry = it.next();
            Storm s = entry.getValue();
            if (s.level != level) continue;
            ServerPlayer owner = level.getServer().getPlayerList().getPlayer(entry.getKey());
            if (owner == null || now >= s.until) { it.remove(); continue; }
            // Kills inside the storm give an extra charge of grains.
            s.inside.removeIf(e -> {
                if (e.isAlive()) return false;
                if (e.getHealth() <= 0) state(owner).bonus = Math.min(5, state(owner).bonus + 1);
                return true;
            });
            Vec3 c = s.center.add(0, 1.5, 0);
            for (Projectile pr : level.getEntitiesOfClass(Projectile.class, new AABB(c, c).inflate(STORM_RADIUS),
                    x -> x.getOwner() != owner && !TimeStop.isFrozen(x))) {
                Vec3 v = pr.getDeltaMovement();
                if (v.lengthSqr() < 0.01) continue;
                pr.setDeltaMovement(v.yRot(0.45f).add(0, 0.05, 0));
                pr.hurtMarked = true;
            }
            for (LivingEntity t : Combat.around(level, c, STORM_RADIUS, e -> Combat.isFoe(e, owner))) {
                s.inside.add(t);
                if (now % 10 == 0) {
                    Vec3 keep = t.getDeltaMovement();
                    Combat.hurt(owner, t, 3f);
                    t.setDeltaMovement(keep);
                    addGrain(t, 1);
                }
                // Buffs and shields crumble quickly.
                t.setAbsorptionAmount(Math.max(0, t.getAbsorptionAmount() - 0.5f));
                if (now % 20 == 0) {
                    List<MobEffect> good = t.getActiveEffects().stream().map(MobEffectInstance::getEffect)
                            .filter(MobEffect::isBeneficial).toList();
                    good.forEach(t::removeEffect);
                }
            }
        }
    }

    public static void forget(UUID id) {
        STATES.remove(id);
        STORMS.remove(id);
    }

    public static void clear() {
        WALLS.forEach(GlassAbilities::remove);
        WALLS.clear();
        STATES.clear();
        GRAINS.clear();
        SHREDDED.clear();
        STORMS.clear();
        STRIPS.clear();
        REFUNDS.clear();
    }
}
