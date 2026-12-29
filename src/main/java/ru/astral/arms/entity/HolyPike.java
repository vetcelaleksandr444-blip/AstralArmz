package ru.astral.arms.entity;

import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import ru.astral.arms.logic.Charm;
import ru.astral.arms.logic.Damage;
import ru.astral.arms.logic.Progress;

import java.util.Comparator;
import java.util.UUID;

/** Rises from a fallen enemy and homes in on the nearest one. */
public class HolyPike extends BaseEntity {
    private static final float DAMAGE = 24f;
    private UUID owner;
    private int ignore = -1;
    private LivingEntity target;

    public HolyPike(EntityType<?> type, Level level) { super(type, level); }

    public void launch(UUID owner, int ignoreId) {
        this.owner = owner;
        this.ignore = ignoreId;
        setDeltaMovement(0, 0.35, 0);
        setYRot(0);
        setXRot(-90);
    }

    @Override
    public void tick() {
        super.tick();
        Vec3 v = getDeltaMovement();
        if (level() instanceof ServerLevel level) {
            if (tickCount > 100 || owner == null) {
                discard();
                return;
            }
            if (tickCount > 8) {
                if (target == null || !target.isAlive()) {
                    target = level.getEntitiesOfClass(Mob.class, getBoundingBox().inflate(32),
                                    m -> m instanceof Enemy && m.isAlive() && m.getId() != ignore && !Charm.isCharmed(m))
                            .stream().min(Comparator.comparingDouble(this::distanceToSqr)).orElse(null);
                }
                if (target != null) {
                    Vec3 to = target.getBoundingBox().getCenter().subtract(position());
                    if (to.length() < 1.3 + target.getBbWidth() / 2) {
                        var player = level.getPlayerByUUID(owner);
                        if (player != null) {
                            Damage.deal(target, level.damageSources().indirectMagic(this, player), DAMAGE, owner, Progress.RIFLE);
                        }
                        level.sendParticles(ParticleTypes.END_ROD, getX(), getY(), getZ(), 40, 0.2, 0.2, 0.2, 0.25);
                        discard();
                        return;
                    }
                    v = v.scale(0.6).add(to.normalize().scale(0.7));
                    if (v.length() > 1.2) v = v.normalize().scale(1.2);
                } else {
                    v = v.scale(0.85);
                }
            }
            setDeltaMovement(v);
            if (v.lengthSqr() > 0.01) {
                setYRot((float) (Math.atan2(-v.x, v.z) * 180 / Math.PI));
                setXRot((float) (-Math.atan2(v.y, v.horizontalDistance()) * 180 / Math.PI));
            }
            setPos(getX() + v.x, getY() + v.y, getZ() + v.z);
        } else {
            level().addParticle(ParticleTypes.END_ROD, getX(), getY(), getZ(), 0, 0, 0);
        }
    }
}
