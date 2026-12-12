package com.temog.notminelegacy.mixedblessings.client.particle;

import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.particle.Particle;
import net.minecraft.client.particle.ParticleProvider;
import net.minecraft.client.particle.ParticleRenderType;
import net.minecraft.client.particle.SpriteSet;
import net.minecraft.client.particle.TextureSheetParticle;
import net.minecraft.core.particles.SimpleParticleType;

/** Drifting snowflake shed by a Freezing victim: spins as it falls, settles when it lands. */
public class FreezingParticle extends TextureSheetParticle {
    private final float rotSpeed;

    protected FreezingParticle(ClientLevel level, double x, double y, double z, SpriteSet sprites) {
        super(level, x, y, z, 0.0, 0.0, 0.0);
        this.xd = (this.random.nextFloat() * 2.0f - 1.0f) * 0.01;
        this.yd = (this.random.nextFloat() * 2.0f - 1.0f) * 0.0025;
        this.zd = (this.random.nextFloat() * 2.0f - 1.0f) * 0.01;
        this.gravity = 0.125f;
        this.friction = 1.0f;
        this.quadSize *= 0.81f;
        this.lifetime = (int) (32.0 / (this.random.nextFloat() * 0.8 + 0.2));
        this.rotSpeed = (this.random.nextFloat() - 0.5f) * 0.3f;
        this.pickSprite(sprites);
    }

    @Override
    public void tick() {
        this.oRoll = this.roll;
        if (!this.onGround) this.roll += this.rotSpeed;
        super.tick();
    }

    @Override
    public ParticleRenderType getRenderType() {
        return ParticleRenderType.PARTICLE_SHEET_TRANSLUCENT;
    }

    public static class Provider implements ParticleProvider<SimpleParticleType> {
        private final SpriteSet sprites;

        public Provider(SpriteSet sprites) {
            this.sprites = sprites;
        }

        @Override
        public Particle createParticle(SimpleParticleType type, ClientLevel level,
                                       double x, double y, double z, double xs, double ys, double zs) {
            return new FreezingParticle(level, x, y, z, this.sprites);
        }
    }
}
