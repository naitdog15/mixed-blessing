package com.temog.notminelegacy.mixedblessings.client.particle;

import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.particle.Particle;
import net.minecraft.client.particle.ParticleProvider;
import net.minecraft.client.particle.ParticleRenderType;
import net.minecraft.client.particle.SpriteSet;
import net.minecraft.client.particle.TextureSheetParticle;
import net.minecraft.core.particles.SimpleParticleType;

/**
 * Glitch Bar particle: UM censor-bar-style 1-tick occlusion flash for Masquerade's
 * signal-corruption glitch windows (SE-01) — a single opaque square that appears for exactly one
 * tick and is gone; no motion regardless of the spawn call's velocity args. Design source:
 * reference/UntaggedMobs-1.0.0/analysis/glitch-aesthetic-style-spec.md.
 */
public class GlitchBarParticle extends TextureSheetParticle {

    protected GlitchBarParticle(ClientLevel level, double x, double y, double z,
                                  double xSpeed, double ySpeed, double zSpeed,
                                  SpriteSet sprites) {
        super(level, x, y, z);

        // Forced to zero regardless of the args passed in — this is a static 1-tick flash.
        this.xd = 0.0;
        this.yd = 0.0;
        this.zd = 0.0;

        this.gravity = 0.0f;
        this.hasPhysics = false;
        this.lifetime = 1;

        // xSpeed is repurposed to carry the desired quad HALF-WIDTH in blocks (this particle's
        // real velocity is always forced to zero above, so the channel is otherwise unused) —
        // callers size it relative to the spawning entity's own bounding box so the flash scales
        // with whatever entity triggered it, rather than a flat multiplier that looked huge on
        // small mobs and tiny on large ones. See MasqueradeGlitchFx#addBar.
        this.quadSize = (float) xSpeed;

        // Single-frame sprite set (glitch_bar_00 only) — pickSprite is the vanilla convention
        // for one-frame particle providers and is equivalent to an explicit index-0 lookup here.
        this.pickSprite(sprites);
    }

    @Override
    public void tick() {
        this.xo = this.x;
        this.yo = this.y;
        this.zo = this.z;

        if (this.age++ >= this.lifetime) {
            this.remove();
        }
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
            return new GlitchBarParticle(level, x, y, z, xSpeed, ySpeed, zSpeed, this.sprites);
        }
    }
}
