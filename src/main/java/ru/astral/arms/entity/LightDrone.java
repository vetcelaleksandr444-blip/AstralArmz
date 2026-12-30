package ru.astral.arms.entity;

import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import ru.astral.arms.AstralArms;
import ru.astral.arms.logic.Charm;
import ru.astral.arms.logic.Damage;
import ru.astral.arms.logic.Progress;

import java.util.Comparator;
import java.util.UUID;

/** Hovers over its owner, lights up an enemy and kills it, leaving a holy pike behind. */
public class LightDrone extends BaseEntity {
    private static final int LIFE = 15 * 20;
    private static final EntityDataAccessor<Integer> TARGET = SynchedEntityData.defineId(LightDrone.class, EntityDataSerializers.INT);

    private UUID owner;
    private LivingEntity target;
    private int charge;

    public LightDrone(EntityType<?> type, Level level) { super(type, level); }

    @Override protected void defineSynchedData() { entityData.define(TARGET, -1); }

    public void setOwner(UUID id) { owner = id; }
    public UUID ownerId() { return owner; }

    public Entity beamTarget() {
        int id = entityData.get(TARGET);
        return id < 0 ? null : level().getEntity(id);
    }

    @Override
    public void tick() {
        super.tick();
        if (!(level() instanceof ServerLevel level)) return;
        Player p = owner == null ? null : level.getPlayerByUUID(owner);
        if (p == null || !p.isAlive() || tickCount > LIFE) {
            discard();
            return;
        }
        Vec3 side = Vec3.directionFromRotation(0, p.getYRot() + 90);
        Vec3 want = p.position().add(side.x * 1.4, 2.6 + Math.sin(tickCount * 0.12) * 0.15, side.z * 1.4);
        Vec3 next = position().distanceToSqr(want) > 400 ? want : position().lerp(want, 0.25);
        setPos(next.x, next.y, next.z);

        if (target == null) {
            if (tickCount % 30 == 0) acquire(level, p);
            return;
        }
        if (!target.isAlive() || target.isRemoved()) {
            release();
            return;
        }
        Vec3 c = target.getBoundingBox().getCenter();
        level.sendParticles(ParticleTypes.END_ROD, c.x, c.y, c.z, 4, target.getBbWidth() / 2, target.getBbHeight() / 2, target.getBbWidth() / 2, 0.03);
        if (++charge >= 12) strike(level, p);
    }

    private void acquire(ServerLevel level, Player p) {
        target = level.getEntitiesOfClass(Mob.class, getBoundingBox().inflate(24),
                        m -> m instanceof Enemy && m.isAlive() && !Charm.isCharmed(m) && canSee(m))
                .stream().min(Comparator.comparingDouble(p::distanceToSqr)).orElse(null);
        if (target == null) return;
        charge = 0;
        entityData.set(TARGET, target.getId());
        target.setGlowingTag(true);
        level.playSound(null, blockPosition(), AstralArms.S_BEAM.get(), SoundSource.PLAYERS, 1.5f, 1f);
    }

    private boolean canSee(Entity e) {
        return level().clip(new ClipContext(position(), e.getBoundingBox().getCenter(),
                ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, this)).getType() == HitResult.Type.MISS;
    }

    private void strike(ServerLevel level, Player p) {
        LivingEntity victim = target;
        Vec3 at = victim.getBoundingBox().getCenter();
        float amount = 22f;      // a ravager (100 HP) falls after five shots
        Damage.deal(victim, level.damageSources().indirectMagic(this, p), amount, owner, Progress.RIFLE);
        HolyPike pike = new HolyPike(AstralArms.PIKE.get(), level);
        pike.setPos(at.x, at.y + 0.5, at.z);
        pike.launch(owner, victim.getId());
        if (!victim.isAlive()) level.addFreshEntity(pike);    // the pike only rises from the fallen
        release();
    }

    private void release() {
        if (target != null) target.setGlowingTag(false);
        target = null;
        charge = 0;
        entityData.set(TARGET, -1);
    }

    @Override
    public void remove(RemovalReason reason) {
        if (target != null) target.setGlowingTag(false);
        super.remove(reason);
    }
}
