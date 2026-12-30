package ru.astral.arms.logic;

import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;
import ru.astral.arms.AstralArms;
import ru.astral.arms.entity.ThrownTrident;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

public final class TridentAbilities {
    private static final int ORB_TIME = 40 * 20;
    private static final Map<UUID, Long> ORBS = new HashMap<>();

    /** 30% chance of a small waterfall on a melee hit. */
    public static void onHit(ServerPlayer p, LivingEntity target) {
        if (p.getRandom().nextFloat() >= 0.3f) return;
        ServerLevel level = p.serverLevel();
        Vec3 at = target.position();
        Fx.at(level, Fx.Type.WATERFALL, at, 1.2f, 20);
        level.sendParticles(ParticleTypes.SPLASH, at.x, at.y + 0.5, at.z, 60, 0.8, 0.5, 0.8, 0.3);
        level.playSound(null, target.blockPosition(), AstralArms.S_WATERFALL.get(), net.minecraft.sounds.SoundSource.PLAYERS, 1.4f, 1f);
        Combat.hurt(p, target, 8f);
        target.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 80, 2));
        Vec3 away = at.subtract(p.position()).multiply(1, 0, 1).normalize();
        Combat.push(target, new Vec3(away.x * 1.2, 0.4, away.z * 1.2));
    }

    public static boolean isFlying(ServerPlayer p) {
        return !p.serverLevel().getEntitiesOfClass(ThrownTrident.class, p.getBoundingBox().inflate(48),
                t -> p.getUUID().equals(t.ownerId())).isEmpty();
    }

    public static void throwTrident(ServerPlayer p) {
        if (isFlying(p)) return;
        ServerLevel level = p.serverLevel();
        ThrownTrident t = new ThrownTrident(AstralArms.TRIDENT.get(), level);
        Vec3 start = p.getEyePosition().add(p.getLookAngle().scale(1.0)).add(0, -0.2, 0);
        t.setPos(start.x, start.y, start.z);
        t.launch(p.getUUID(), p.getLookAngle());
        level.addFreshEntity(t);
        Fx.anim(p, Fx.Anim.SHOVE);
        Combat.sound(p, AstralArms.S_THROW.get(), 1.5f, 1f);
    }

    public static void orbs(ServerPlayer p) {
        if (!Combat.cooled(p, "orbsReady")) return;
        ORBS.put(p.getUUID(), p.level().getGameTime() + ORB_TIME);
        Progress.setCooldown(p, "orbsReady", 60 * 20);
        Fx.send(p.serverLevel(), Fx.Type.ORBS, p.getId(), p.position(), p.position(), 1.4f, ORB_TIME);
        Combat.sound(p, AstralArms.S_WATERFALL.get(), 1f, 1.6f);
    }

    public static boolean hasOrbs(ServerPlayer p) {
        return ORBS.getOrDefault(p.getUUID(), 0L) > p.level().getGameTime();
    }

    public static void forget(UUID id) { ORBS.remove(id); }
}
