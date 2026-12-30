package ru.astral.arms.entity;

import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import ru.astral.arms.logic.Combat;
import ru.astral.arms.logic.Fx;

import java.util.HashSet;
import java.util.Set;
import java.util.UUID;

/** Flies up to 30 blocks trailing damaging waves, then returns. */
public class ThrownTrident extends BaseEntity {
    private static final double RANGE = 30, SPEED = 1.6;

    private UUID owner;
    private Vec3 direction = Vec3.ZERO;
    private double flown;
    private boolean returning;
    private final Set<LivingEntity> struck = new HashSet<>();

    public ThrownTrident(EntityType<?> type, Level level) { super(type, level); }

    public UUID ownerId() { return owner; }

    public void launch(UUID owner, Vec3 dir) {
        this.owner = owner;
        this.direction = dir.normalize();
        face(direction);
        setDeltaMovement(direction.scale(SPEED));
    }

    private void face(Vec3 v) {
        setYRot((float) (Math.atan2(-v.x, v.z) * 180 / Math.PI));
        setXRot((float) (-Math.atan2(v.y, v.horizontalDistance()) * 180 / Math.PI));
    }

    @Override
    public void tick() {
        super.tick();
        if (!(level() instanceof ServerLevel level)) {
            for (int i = 0; i < 4; i++) {
                level().addParticle(ParticleTypes.SPLASH, getX() + random.nextGaussian() * 0.4, getY(), getZ() + random.nextGaussian() * 0.4, 0, 0.1, 0);
                level().addParticle(ParticleTypes.BUBBLE_POP, getX() + random.nextGaussian() * 0.3, getY() + random.nextGaussian() * 0.3,
                        getZ() + random.nextGaussian() * 0.3, 0, 0, 0);
            }
            return;
        }
        Player player = owner == null ? null : level.getPlayerByUUID(owner);
        if (!(player instanceof ServerPlayer p) || !p.isAlive() || tickCount > 200) {
            discard();
            return;
        }
        Vec3 step;
        if (returning) {
            Vec3 to = p.getEyePosition().add(0, -0.3, 0).subtract(position());
            if (to.length() < SPEED + 0.5) {
                discard();
                return;
            }
            step = to.normalize().scale(SPEED * 1.2);
            face(to.scale(-1));
        } else {
            step = direction.scale(SPEED);
            var wall = level.clip(new ClipContext(position(), position().add(step), ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, this));
            flown += SPEED;
            if (wall.getType() != HitResult.Type.MISS || flown >= RANGE) {
                returning = true;
                struck.clear();
                return;
            }
        }
        for (LivingEntity e : level.getEntitiesOfClass(LivingEntity.class, getBoundingBox().expandTowards(step).inflate(0.8),
                x -> Combat.canHit(x, p))) {
            if (struck.add(e)) Combat.hurt(p, e, 14f);
        }
        if (tickCount % 3 == 0) {
            Fx.at(level, Fx.Type.WAVE, position(), 2.8f, 10);
            for (LivingEntity e : Combat.around(level, position(), 2.8, x -> Combat.canHit(x, p) && !struck.contains(x))) {
                Combat.hurt(p, e, 5f);
                Combat.push(e, direction.multiply(0.5, 0, 0.5).add(0, 0.2, 0));
            }
        }
        setDeltaMovement(step);
        setPos(getX() + step.x, getY() + step.y, getZ() + step.z);
    }
}
