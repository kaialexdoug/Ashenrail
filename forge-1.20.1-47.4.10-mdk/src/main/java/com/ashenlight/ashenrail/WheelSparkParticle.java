package com.ashenlight.ashenrail;

import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.particle.Particle;
import net.minecraft.client.particle.ParticleProvider;
import net.minecraft.client.particle.ParticleRenderType;
import net.minecraft.client.particle.SpriteSet;
import net.minecraft.client.particle.TextureSheetParticle;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.core.particles.SimpleParticleType;

// One spark thrown up where a wheel grinds on the rail: a single glowing pixel that flies off,
// falls, and cools from yellow to dull red. WheelSparks decides where and when they appear.
public class WheelSparkParticle extends TextureSheetParticle {

    protected WheelSparkParticle(ClientLevel level, double x, double y, double z, double xSpeed, double ySpeed, double zSpeed) {
        super(level, x, y, z);

        this.xd = xSpeed;
        this.yd = ySpeed;
        this.zd = zSpeed;

        this.gravity = 0.9f;
        this.friction = 0.97f;
        this.hasPhysics = true;
        this.lifetime = 6 + this.random.nextInt(9);
        // about one pixel of a train car across
        this.quadSize = 0.022f + this.random.nextFloat() * 0.014f;

        // white-hot yellow to orange
        this.rCol = 1.0f;
        this.gCol = 0.8f + this.random.nextFloat() * 0.2f;
        this.bCol = 0.35f + this.random.nextFloat() * 0.35f;
    }

    @Override
    public void tick() {
        super.tick();

        // it cools as it flies
        this.gCol *= 0.93f;
        this.bCol *= 0.82f;

        // and goes out soon after it lands
        if (this.onGround) this.age += 2;
    }

    // sparks glow: they are as bright in the dark as in daylight
    @Override
    protected int getLightColor(float partialTick) {
        return LightTexture.FULL_BRIGHT;
    }

    @Override
    public ParticleRenderType getRenderType() {
        return ParticleRenderType.PARTICLE_SHEET_OPAQUE;
    }

    public static class Provider implements ParticleProvider<SimpleParticleType> {
        private final SpriteSet sprites;

        public Provider(SpriteSet sprites) {
            this.sprites = sprites;
        }

        @Override
        public Particle createParticle(SimpleParticleType type, ClientLevel level, double x, double y, double z, double xSpeed, double ySpeed, double zSpeed) {
            WheelSparkParticle spark = new WheelSparkParticle(level, x, y, z, xSpeed, ySpeed, zSpeed);
            spark.pickSprite(this.sprites);
            return spark;
        }
    }
}
