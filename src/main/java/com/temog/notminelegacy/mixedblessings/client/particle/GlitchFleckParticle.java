package com.temog.notminelegacy.mixedblessings.client.particle;

import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.particle.Particle;
import net.minecraft.client.particle.ParticleProvider;
import net.minecraft.client.particle.ParticleRenderType;
import net.minecraft.client.particle.SpriteSet;
import net.minecraft.client.particle.TextureSheetParticle;
import net.minecraft.core.particles.SimpleParticleType;

/**
 * Glitch Fleck particle: one-shot pixel-burst FX for Masquerade's signal-corruption glitch
 * windows (SE-01) — plays its 5-frame animation exactly once (2 ticks held per frame, 10-tick
 * lifetime total) and dies; it never loops, flicker instead comes from rapid re-spawning by the
 * FX driver. Design source: UM missing_cube-style one-shot pixel burst
 * (reference/UntaggedMobs-1.0.0/analysis/glitch-aesthetic-style-spec.md).
 */
public class GlitchFleckParticle extends TextureSheetParticle {
    // 5 frames: glitch_fleck_00..04, zero-indexed.
    private static final int MAX_FRAME_INDEX = 4;

    private final SpriteSet sprites;

    protected GlitchFleckParticle(ClientLevel level, double x, double y, double z,
                                    double xSpeed, double ySpeed, double zSpeed,
                                    SpriteSet sprites) {
        super(level, x, y, z);
        this.sprites = sprites;

        // Direct assignment — the vanilla (level,x,y,z,xSpeed,ySpeed,zSpeed) super constructor
        // randomizes+normalizes velocity, which this particle deliberately avoids.
        this.xd = xSpeed;
        this.yd = ySpeed;
        this.zd = zSpeed;

        this.gravity = 0.0f;
        this.hasPhysics = true;
        this.lifetime = 10;
        this.quadSize *= 1.5f;

        this.setFrameForAge();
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

        this.move(this.xd, this.yd, this.zd);
        this.setFrameForAge();
    }

    /**
     * Explicit 2-ticks-per-frame indexing via {@link SpriteSet}'s index-based
     * {@code get(int, int)} accessor — deliberately NOT {@code setSpriteFromAge}, whose
     * {@code age * (frames - 1) / lifetime} mapping gives uneven per-frame holds. Passing
     * {@code MAX_FRAME_INDEX} as both the divisor and the sprite list's own
     * {@code size() - 1} makes the accessor return the index unchanged.
     */
    private void setFrameForAge() {
        int index = Math.min(this.age / 2, MAX_FRAME_INDEX);
        this.setSprite(this.sprites.get(index, MAX_FRAME_INDEX));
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
            return new GlitchFleckParticle(level, x, y, z, xSpeed, ySpeed, zSpeed, this.sprites);
        }
    }
}
