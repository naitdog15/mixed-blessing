package com.temog.notminelegacy.mixedblessings.client.particle;

import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.particle.Particle;
import net.minecraft.client.particle.ParticleProvider;
import net.minecraft.client.particle.ParticleRenderType;
import net.minecraft.client.particle.SpriteSet;
import net.minecraft.client.particle.TextureSheetParticle;
import net.minecraft.core.particles.SimpleParticleType;
import net.minecraft.util.Mth;

/**
 * Mind Swirl particle: shared by Masquerade's and Vertigo's swirl effects (SE-01/SE-02) — color
 * comes entirely from the four sprite frames, so this class carries no tint of its own. Drifts
 * gently upward with a slow horizontal wander, mirroring RemnantStars' StardustParticle
 * structure/Provider pattern but tuned for a short-lived, dizzying swirl instead of falling dust.
 */
public class MindSwirlParticle extends TextureSheetParticle {
    private final SpriteSet sprites;
    private final double wanderPhase;

    protected MindSwirlParticle(ClientLevel level, double x, double y, double z,
                                 double xSpeed, double ySpeed, double zSpeed,
                                 SpriteSet sprites) {
        super(level, x, y, z, xSpeed, ySpeed, zSpeed);
        this.sprites = sprites;

        this.friction = 0.94f;
        this.xd *= 0.1;
        this.yd = 0.02 + this.random.nextDouble() * 0.01;
        this.zd *= 0.1;

        this.gravity = 0.0f;
        this.hasPhysics = false;

        this.lifetime = 25 + this.random.nextInt(15);
        this.quadSize = 0.12f * (this.random.nextFloat() * 0.3f + 0.85f);
        this.wanderPhase = this.random.nextDouble() * Math.PI * 2.0;

        this.alpha = 1.0f;

        this.setSpriteFromAge(sprites);
    }

    @Override
    public void tick() {
        this.xo = this.x;
        this.yo = this.y;
        this.zo = this.z;

        if (this.age++ >= this.lifetime) {
            this.remove();
            return;
        }

        this.xd *= this.friction;
        this.zd *= this.friction;

        double wander = Math.sin((this.age + this.wanderPhase) * 0.2) * 0.008;
        double drift = Math.cos((this.age + this.wanderPhase) * 0.17) * 0.008;
        this.move(this.xd + wander, this.yd, this.zd + drift);

        float lifeFrac = this.age / (float) this.lifetime;
        if (lifeFrac > 0.75f) {
            this.alpha = Mth.clamp((1.0f - lifeFrac) / 0.25f, 0.0f, 1.0f);
        }

        this.setSpriteFromAge(sprites);
    }

    @Override
    public ParticleRenderType getRenderType() {
        return ParticleRenderType.PARTICLE_SHEET_TRANSLUCENT;
    }

    @Override
    public int getLightColor(float partialTick) {
        return 0xF000F0;
    }

    public static class Provider implements ParticleProvider<SimpleParticleType> {
        private final SpriteSet sprites;

        public Provider(SpriteSet sprites) {
            this.sprites = sprites;
        }

        @Override
        public Particle createParticle(SimpleParticleType type, ClientLevel level,
                                      double x, double y, double z,
                                      double xSpeed, double ySpeed, double zSpeed) {
            return new MindSwirlParticle(level, x, y, z, xSpeed, ySpeed, zSpeed, this.sprites);
        }
    }
}
