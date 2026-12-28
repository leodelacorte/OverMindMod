package com.modtek.core;

import com.modtek.ModTek;
import net.minecraft.core.particles.ParticleType;
import net.minecraft.core.particles.SimpleParticleType;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.ForgeRegistries;
import net.minecraftforge.registries.RegistryObject;

/** Particulas proprias (texturas por tools/particulas/gerar_particulas.py; comportamento em core/client/ModParticle). */
public final class ModParticles {
    public static final DeferredRegister<ParticleType<?>> PARTICLES = DeferredRegister.create(ForgeRegistries.PARTICLE_TYPES, ModTek.MOD_ID);

    /** Fagulha de latao: cai com gravidade, brilha (forno, torno, corte a arco, piezo). */
    public static final RegistryObject<SimpleParticleType> BRASS_SPARK = PARTICLES.register("brass_spark", () -> new SimpleParticleType(false));
    /** Faisca de arco ciano-branca: rapida, sem gravidade (reator de arco, acelerador). */
    public static final RegistryObject<SimpleParticleType> ARC_SPARK = PARTICLES.register("arc_spark", () -> new SimpleParticleType(false));
    /** Vapor: sobe, cresce e some (peltier, supercritica, eletroquimica, acelerador). */
    public static final RegistryObject<SimpleParticleType> STEAM = PARTICLES.register("steam", () -> new SimpleParticleType(false));
    /** Bolha: sobe balancando e estoura (eletroquimica). */
    public static final RegistryObject<SimpleParticleType> BUBBLE = PARTICLES.register("bubble", () -> new SimpleParticleType(false));
    /** Floco de gelo: cai devagar girando (cristalizacao). */
    public static final RegistryObject<SimpleParticleType> FROST = PARTICLES.register("frost", () -> new SimpleParticleType(false));
    /** Pixel de dado ciano: sobe piscando (acelerador, sintetizador). */
    public static final RegistryObject<SimpleParticleType> DATA_PIXEL = PARTICLES.register("data_pixel", () -> new SimpleParticleType(false));

    /** Hexagono de holograma: abre e some onde um bloco da obra se materializa (construcao automatica). */
    public static final RegistryObject<SimpleParticleType> HOLO_HEX = PARTICLES.register("holo_hex", () -> new SimpleParticleType(false));
    /** Estilhaco triangular de luz: gira e encolhe em volta do bloco que acabou de surgir. */
    public static final RegistryObject<SimpleParticleType> HOLO_SHARD = PARTICLES.register("holo_shard", () -> new SimpleParticleType(false));

    /** Lasca de metal: espirala e cai quicando (torno, serra no metal, corte). */
    public static final RegistryObject<SimpleParticleType> METAL_CHIP = PARTICLES.register("metal_chip", () -> new SimpleParticleType(false));
    /** Serragem: cai devagar (serra mecanica). */
    public static final RegistryObject<SimpleParticleType> SAWDUST = PARTICLES.register("sawdust", () -> new SimpleParticleType(false));
    /** Gota: pinga e respinga no chao (tanques com liquido, quimicas). */
    public static final RegistryObject<SimpleParticleType> DRIP = PARTICLES.register("drip", () -> new SimpleParticleType(false));
    /** Brilho de cristal: estrela curta (cristalizador, cristais piezo). */
    public static final RegistryObject<SimpleParticleType> GLINT = PARTICLES.register("glint", () -> new SimpleParticleType(false));
    /** Onda de som: anel que abre e some (sino e martelo ressonante). */
    public static final RegistryObject<SimpleParticleType> SOUND_RING = PARTICLES.register("sound_ring", () -> new SimpleParticleType(false));

    private ModParticles() {}

    public static void register(IEventBus bus) {
        PARTICLES.register(bus);
    }
}
