package ru.astral.arms.entity;

import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.level.Level;

/** The visible tear in space. Damage is dealt by the sword at the moment of the cut. */
public class SpaceRift extends BaseEntity {
    public static final int LIFE = 30;

    public SpaceRift(EntityType<?> type, Level level) { super(type, level); }

    @Override
    public void tick() {
        super.tick();
        if (level().isClientSide) {
            for (int i = 0; i < 3; i++) {
                level().addParticle(ParticleTypes.REVERSE_PORTAL,
                        getX() + random.nextGaussian() * 1.5, getY() + random.nextGaussian(), getZ() + random.nextGaussian() * 1.5, 0, 0, 0);
            }
        } else if (tickCount > LIFE) {
            discard();
        }
    }

    @Override
    public boolean shouldRenderAtSqrDistance(double d) { return d < 128 * 128; }
}
