package com.modtek.core.client;

import com.modtek.ModTek;
import com.modtek.core.ModParticles;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.particle.*;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.core.particles.SimpleParticleType;
import net.minecraft.util.Mth;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.api.distmarker.OnlyIn;
import net.minecraftforge.client.event.RegisterParticleProvidersEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

/** Particula generica do ModTek: 4 quadros pela idade, comportamento escolhido pelo {@link Kind}. */
@OnlyIn(Dist.CLIENT)
public class ModParticle extends TextureSheetParticle {
    public enum Kind {
        //          vida min..max, gravidade, atrito, tamanho, cresce, brilha, gira
        BRASS_SPARK(8, 14, 0.7f, 0.92f, 0.06f, 0.6f, true, false),
        ARC_SPARK(4, 8, 0f, 0.80f, 0.09f, 1.0f, true, false),
        STEAM(30, 50, -0.03f, 0.96f, 0.14f, 2.2f, false, false),
        BUBBLE(18, 28, -0.04f, 0.90f, 0.07f, 1.4f, false, false),
        FROST(40, 60, 0.015f, 0.95f, 0.07f, 0.8f, true, true),
        DATA_PIXEL(20, 30, -0.015f, 0.94f, 0.05f, 1.0f, true, false),
        HOLO_HEX(12, 16, 0f, 0.90f, 0.22f, 3.2f, true, false),
        HOLO_SHARD(14, 24, 0f, 0.90f, 0.09f, 0.2f, true, true),
        METAL_CHIP(14, 24, 0.9f, 0.94f, 0.05f, 1.0f, false, true),
        SAWDUST(20, 34, 0.25f, 0.92f, 0.04f, 1.0f, false, true),
        DRIP(16, 26, 0.8f, 0.98f, 0.05f, 1.0f, false, false),
        GLINT(6, 12, 0f, 0.85f, 0.07f, 0.4f, true, false),
        SOUND_RING(14, 18, 0f, 0.90f, 0.25f, 3.0f, true, false);

        final int lifeMin, lifeMax;
        final float gravity, friction, size, grow;
        final boolean glow, spin;

        Kind(int lifeMin, int lifeMax, float gravity, float friction, float size, float grow, boolean glow, boolean spin) {
            this.lifeMin = lifeMin;
            this.lifeMax = lifeMax;
            this.gravity = gravity;
            this.friction = friction;
            this.size = size;
            this.grow = grow;
            this.glow = glow;
            this.spin = spin;
        }
    }

    private final Kind kind;
    private final SpriteSet sprites;
    private final float baseSize;

    protected ModParticle(ClientLevel level, double x, double y, double z, double vx, double vy, double vz, Kind kind, SpriteSet sprites) {
        super(level, x, y, z, vx, vy, vz);
        this.kind = kind;
        this.sprites = sprites;
        this.xd = vx;
        this.yd = vy;
        this.zd = vz;
        this.gravity = kind.gravity;
        this.friction = kind.friction;
        this.lifetime = kind.lifeMin + random.nextInt(kind.lifeMax - kind.lifeMin + 1);
        this.baseSize = kind.size * (0.8f + 0.4f * random.nextFloat());
        this.quadSize = baseSize;
        this.hasPhysics = kind != Kind.ARC_SPARK && kind != Kind.DATA_PIXEL && kind != Kind.HOLO_HEX && kind != Kind.HOLO_SHARD
                && kind != Kind.GLINT && kind != Kind.SOUND_RING;
        if (kind.spin) this.roll = this.oRoll = random.nextFloat() * Mth.TWO_PI;
        setSpriteFromAge(sprites);
    }

    @Override
    public void tick() {
        double fall = yd;
        super.tick();
        if (!removed && onGround && fall < -0.03 && (kind == Kind.BRASS_SPARK || kind == Kind.METAL_CHIP)) {
            yd = -fall * 0.45;                                                // quica no chao e perde forca
            xd *= 0.7;
            zd *= 0.7;
            onGround = false;
        }
        if (removed) return;
        setSpriteFromAge(sprites);
        float t = (float) age / lifetime;
        quadSize = baseSize * Mth.lerp(t, 1f, kind.grow);
        if (kind == Kind.HOLO_HEX) alpha = 1f - t * t;
        if (kind == Kind.STEAM) alpha = 1f - t;
        if (kind == Kind.BUBBLE) xd += (random.nextFloat() - .5f) * 0.004f;
        if (kind == Kind.SOUND_RING || kind == Kind.GLINT) alpha = 1f - t;
        if (kind == Kind.DATA_PIXEL) alpha = (age / 2) % 3 == 0 ? 0.55f : 1f;          // pisca
        if (kind.spin) {
            oRoll = roll;
            roll += 0.08f;
        }
    }

    @Override
    public ParticleRenderType getRenderType() {
        return ParticleRenderType.PARTICLE_SHEET_TRANSLUCENT;
    }

    @Override
    protected int getLightColor(float pt) {
        return kind.glow ? LightTexture.FULL_BRIGHT : super.getLightColor(pt);
    }

    private record Provider(SpriteSet sprites, Kind kind) implements ParticleProvider<SimpleParticleType> {
        @Override
        public Particle createParticle(SimpleParticleType type, ClientLevel level, double x, double y, double z, double vx, double vy, double vz) {
            float chance = com.modtek.core.ModClientConfig.particleChance();     // opcao "particulas" do jogador
            if (chance < 1f && level.random.nextFloat() >= chance) return null;
            return new ModParticle(level, x, y, z, vx, vy, vz, kind, sprites);
        }
    }

    @Mod.EventBusSubscriber(modid = ModTek.MOD_ID, bus = Mod.EventBusSubscriber.Bus.MOD, value = Dist.CLIENT)
    public static final class Registration {
        private Registration() {}

        @SubscribeEvent
        public static void providers(RegisterParticleProvidersEvent event) {
            event.registerSpriteSet(ModParticles.BRASS_SPARK.get(), s -> new Provider(s, Kind.BRASS_SPARK));
            event.registerSpriteSet(ModParticles.ARC_SPARK.get(), s -> new Provider(s, Kind.ARC_SPARK));
            event.registerSpriteSet(ModParticles.STEAM.get(), s -> new Provider(s, Kind.STEAM));
            event.registerSpriteSet(ModParticles.BUBBLE.get(), s -> new Provider(s, Kind.BUBBLE));
            event.registerSpriteSet(ModParticles.FROST.get(), s -> new Provider(s, Kind.FROST));
            event.registerSpriteSet(ModParticles.DATA_PIXEL.get(), s -> new Provider(s, Kind.DATA_PIXEL));
            event.registerSpriteSet(ModParticles.HOLO_HEX.get(), s -> new Provider(s, Kind.HOLO_HEX));
            event.registerSpriteSet(ModParticles.HOLO_SHARD.get(), s -> new Provider(s, Kind.HOLO_SHARD));
            event.registerSpriteSet(ModParticles.METAL_CHIP.get(), s -> new Provider(s, Kind.METAL_CHIP));
            event.registerSpriteSet(ModParticles.SAWDUST.get(), s -> new Provider(s, Kind.SAWDUST));
            event.registerSpriteSet(ModParticles.DRIP.get(), s -> new Provider(s, Kind.DRIP));
            event.registerSpriteSet(ModParticles.GLINT.get(), s -> new Provider(s, Kind.GLINT));
            event.registerSpriteSet(ModParticles.SOUND_RING.get(), s -> new Provider(s, Kind.SOUND_RING));
        }
    }
}
