package ru.astral.arms.entity;

import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientGamePacketListener;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.entity.projectile.ProjectileUtil;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.network.NetworkHooks;
import ru.astral.arms.logic.Damage;
import ru.astral.arms.logic.Progress;

/** A chunk of earth charged with electricity. */
public class DirtBolt extends Projectile {
    private static final float DAMAGE = 14f;

    public DirtBolt(EntityType<? extends DirtBolt> type, Level level) { super(type, level); }

    @Override protected void defineSynchedData() {}

    @Override
    public void tick() {
        super.tick();
        HitResult hit = ProjectileUtil.getHitResultOnMoveVector(this, this::canHitEntity);
        if (hit.getType() != HitResult.Type.MISS) {
            if (!level().isClientSide) explode(hit.getLocation());
            return;
        }
        Vec3 v = getDeltaMovement();
        setPos(getX() + v.x, getY() + v.y, getZ() + v.z);
        setDeltaMovement(v.x, v.y - 0.008, v.z);
        if (level().isClientSide) {
            for (int i = 0; i < 5; i++) {
                double k = random.nextDouble();
                level().addParticle(ParticleTypes.ELECTRIC_SPARK,
                        getX() - v.x * k + random.nextGaussian() * 0.15, getY() - v.y * k + random.nextGaussian() * 0.15,
                        getZ() - v.z * k + random.nextGaussian() * 0.15,
                        random.nextGaussian() * 0.2, random.nextGaussian() * 0.2, random.nextGaussian() * 0.2);
            }
        } else if (tickCount > 80) {
            discard();
        }
    }

    /** Direct damage plus a lightning-like chain to everything nearby. */
    private void explode(Vec3 at) {
        ServerLevel level = (ServerLevel) level();
        var owner = getOwner();
        if (owner != null) {
            var area = new net.minecraft.world.phys.AABB(at, at).inflate(3);
            for (LivingEntity e : level.getEntitiesOfClass(LivingEntity.class, area, e -> e != owner && e.isAlive())) {
                boolean direct = e.getBoundingBox().inflate(0.4).contains(at);
                if (Damage.deal(e, level.damageSources().indirectMagic(this, owner), direct ? DAMAGE : DAMAGE / 2,
                        owner.getUUID(), Progress.RIFLE)) {
                    arc(level, at, e.getBoundingBox().getCenter());
                }
            }
        }
        level.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, Blocks.DIRT.defaultBlockState()), at.x, at.y, at.z, 40, 0.3, 0.3, 0.3, 0.15);
        level.sendParticles(ParticleTypes.ELECTRIC_SPARK, at.x, at.y, at.z, 60, 0.6, 0.6, 0.6, 0.6);
        level.sendParticles(ParticleTypes.FLASH, at.x, at.y, at.z, 1, 0, 0, 0, 0);
        level.playSound(null, at.x, at.y, at.z, SoundEvents.LIGHTNING_BOLT_IMPACT, SoundSource.PLAYERS, 0.8f, 1.6f);
        discard();
    }

    private void arc(ServerLevel level, Vec3 a, Vec3 b) {
        for (int i = 0; i <= 12; i++) {
            Vec3 p = a.lerp(b, i / 12.0);
            level.sendParticles(ParticleTypes.ELECTRIC_SPARK, p.x, p.y, p.z, 2, 0.08, 0.08, 0.08, 0);
        }
    }

    @Override
    public Packet<ClientGamePacketListener> getAddEntityPacket() {
        return NetworkHooks.getEntitySpawningPacket(this);
    }
}
