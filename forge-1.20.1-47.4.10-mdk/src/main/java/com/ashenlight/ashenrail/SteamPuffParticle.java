package com.ashenlight.ashenrail;

import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.particle.Particle;
import net.minecraft.client.particle.ParticleProvider;
import net.minecraft.client.particle.ParticleRenderType;
import net.minecraft.client.particle.SpriteSet;
import net.minecraft.client.particle.TextureSheetParticle;
import net.minecraft.core.particles.SimpleParticleType;
import net.minecraft.util.Mth;

// A puff out of a locomotive: the dark smoke of the steam locomotive's fire, the light gray
// steam it blows with its whistle, or the thin exhaust of the diesel. Each comes out fast and
// is slowed down by the air within a second; after that it only drifts upward, spreading and
// thinning out. It is drawn with Minecraft's own smoke pictures (see particles/
// chimney_smoke.json, whistle_steam.json and diesel_exhaust.json). The speed it is made with
// is the speed it leaves the chimney at, in blocks per tick.
public class SteamPuffParticle extends TextureSheetParticle {
    private enum Kind { SMOKE, STEAM, EXHAUST }

    private final SpriteSet sprites;
    private final Kind kind;
    // how much of its speed is left after each tick
    private final float drag;
    // the upward speed it settles down to, in blocks per tick
    private final float drift;
    // how many times as big it is at the end of its life as at the start
    private final float growth;
    // how solid it is at the start, 0 to 1. steam and exhaust thin out from there; smoke
    // stays as it is.
    private final float startAlpha;

    protected SteamPuffParticle(ClientLevel level, double x, double y, double z, double xSpeed, double ySpeed, double zSpeed, SpriteSet sprites, Kind kind) {
        super(level, x, y, z);

        this.xd = xSpeed;
        this.yd = ySpeed;
        this.zd = zSpeed;
        this.sprites = sprites;
        this.kind = kind;
        this.hasPhysics = false;

        float gray;
        switch (kind) {
            case STEAM -> {
                this.drag = 0.82f;
                this.drift = 0.05f;
                this.growth = 2.6f;
                this.startAlpha = 0.8f;
                this.lifetime = 24 + this.random.nextInt(18);
                this.quadSize = 0.16f + this.random.nextFloat() * 0.12f;
                gray = 0.80f + this.random.nextFloat() * 0.14f;
            }
            case EXHAUST -> {
                // small, thin and soon gone: under a second
                this.drag = 0.86f;
                this.drift = 0.04f;
                this.growth = 2.4f;
                this.startAlpha = 0.55f;
                this.lifetime = 12 + this.random.nextInt(8);
                this.quadSize = 0.09f + this.random.nextFloat() * 0.07f;
                gray = 0.14f + this.random.nextFloat() * 0.16f;
            }
            default -> {
                this.drag = 0.90f;
                this.drift = 0.07f;
                this.growth = 1.5f;
                this.startAlpha = 1.0f;
                this.lifetime = 30 + this.random.nextInt(60);
                this.quadSize = 0.20f + this.random.nextFloat() * 0.18f;
                gray = 0.05f + this.random.nextFloat() * 0.22f;
            }
        }
        this.rCol = gray;
        this.gCol = gray;
        this.bCol = gray;
        this.alpha = this.startAlpha;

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
        this.setSpriteFromAge(this.sprites);

        this.move(this.xd, this.yd, this.zd);

        // the air takes its speed away, down to a slow drift upward
        this.xd *= this.drag;
        this.zd *= this.drag;
        this.yd = this.drift + (this.yd - this.drift) * this.drag;

        // steam holds together at first and then goes; exhaust thins out evenly from the start
        float life = this.age / (float) this.lifetime;
        if (this.kind == Kind.STEAM) this.alpha = this.startAlpha * (1.0f - life * life);
        if (this.kind == Kind.EXHAUST) this.alpha = this.startAlpha * (1.0f - life);
    }

    @Override
    public float getQuadSize(float partialTick) {
        float life = Mth.clamp((this.age + partialTick) / this.lifetime, 0.0f, 1.0f);
        return this.quadSize * (1.0f + (this.growth - 1.0f) * life);
    }

    @Override
    public ParticleRenderType getRenderType() {
        return this.kind == Kind.SMOKE ? ParticleRenderType.PARTICLE_SHEET_OPAQUE : ParticleRenderType.PARTICLE_SHEET_TRANSLUCENT;
    }

    public static class Smoke implements ParticleProvider<SimpleParticleType> {
        private final SpriteSet sprites;

        public Smoke(SpriteSet sprites) {
            this.sprites = sprites;
        }

        @Override
        public Particle createParticle(SimpleParticleType type, ClientLevel level, double x, double y, double z, double xSpeed, double ySpeed, double zSpeed) {
            return new SteamPuffParticle(level, x, y, z, xSpeed, ySpeed, zSpeed, this.sprites, Kind.SMOKE);
        }
    }

    public static class Steam implements ParticleProvider<SimpleParticleType> {
        private final SpriteSet sprites;

        public Steam(SpriteSet sprites) {
            this.sprites = sprites;
        }

        @Override
        public Particle createParticle(SimpleParticleType type, ClientLevel level, double x, double y, double z, double xSpeed, double ySpeed, double zSpeed) {
            return new SteamPuffParticle(level, x, y, z, xSpeed, ySpeed, zSpeed, this.sprites, Kind.STEAM);
        }
    }

    public static class Exhaust implements ParticleProvider<SimpleParticleType> {
        private final SpriteSet sprites;

        public Exhaust(SpriteSet sprites) {
            this.sprites = sprites;
        }

        @Override
        public Particle createParticle(SimpleParticleType type, ClientLevel level, double x, double y, double z, double xSpeed, double ySpeed, double zSpeed) {
            return new SteamPuffParticle(level, x, y, z, xSpeed, ySpeed, zSpeed, this.sprites, Kind.EXHAUST);
        }
    }
}
