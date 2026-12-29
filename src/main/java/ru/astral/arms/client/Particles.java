package ru.astral.arms.client;

import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.particle.ParticleRenderType;
import net.minecraft.client.particle.SpriteSet;
import net.minecraft.client.particle.TextureSheetParticle;

public final class Particles {

    public static class Gear extends TextureSheetParticle {
        private final float spin;

        Gear(ClientLevel level, double x, double y, double z, SpriteSet sprites) {
            super(level, x, y, z);
            pickSprite(sprites);
            lifetime = 30 + random.nextInt(30);
            quadSize = 0.25f + random.nextFloat() * 0.6f;
            spin = (random.nextBoolean() ? 1 : -1) * (0.03f + random.nextFloat() * 0.08f);
            hasPhysics = false;
            xd = 0; yd = 0.004; zd = 0;
        }

        @Override
        public void tick() {
            super.tick();
            oRoll = roll;
            roll += spin;
            alpha = Math.min(1f, (lifetime - age) / 10f);
        }

        @Override public ParticleRenderType getRenderType() { return ParticleRenderType.PARTICLE_SHEET_TRANSLUCENT; }
        @Override protected int getLightColor(float partial) { return 0xF000F0; }
    }

    public static class Slash extends TextureSheetParticle {
        Slash(ClientLevel level, double x, double y, double z, SpriteSet sprites) {
            super(level, x, y, z);
            pickSprite(sprites);
            lifetime = 6;
            quadSize = 1.3f;
            roll = oRoll = (random.nextFloat() - 0.5f) * 1.6f;
            hasPhysics = false;
            xd = 0; yd = 0; zd = 0;
        }

        @Override
        public void tick() {
            super.tick();
            quadSize *= 1.12f;
            alpha = 1f - (float) age / lifetime;
        }

        @Override public ParticleRenderType getRenderType() { return ParticleRenderType.PARTICLE_SHEET_TRANSLUCENT; }
        @Override protected int getLightColor(float partial) { return 0xF000F0; }
    }

    public static class Flame extends TextureSheetParticle {
        Flame(ClientLevel level, double x, double y, double z, double dx, double dy, double dz, SpriteSet sprites) {
            super(level, x, y, z);
            pickSprite(sprites);
            lifetime = 12 + random.nextInt(12);
            quadSize = 0.2f + random.nextFloat() * 0.25f;
            hasPhysics = false;
            xd = dx; yd = 0.03 + Math.abs(dy); zd = dz;
        }

        @Override
        public void tick() {
            super.tick();
            quadSize *= 0.96f;
        }

        @Override public ParticleRenderType getRenderType() { return ParticleRenderType.PARTICLE_SHEET_TRANSLUCENT; }
    }
}
