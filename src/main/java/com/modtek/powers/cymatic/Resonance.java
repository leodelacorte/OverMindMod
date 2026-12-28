package com.modtek.powers.cymatic;

import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.level.block.Block;

/**
 * Pilar 2 (Acustica & Cimatica): todo material e todo mob tem uma frequencia propria e fixa (100-999 Hz), derivada do
 * nome registrado. Afinar o Diapasao num bloco/mob copia a frequencia dele; os efeitos so pegam forte no que vibra igual.
 */
public final class Resonance {
    private Resonance() {}

    private static int hz(String key) {
        int h = key.hashCode() * 0x9E3779B1;
        return 100 + Math.floorMod(h ^ (h >>> 15), 900);
    }

    public static int of(Block b) {
        return hz("b:" + BuiltInRegistries.BLOCK.getKey(b));
    }

    public static int of(EntityType<?> t) {
        return hz("e:" + BuiltInRegistries.ENTITY_TYPE.getKey(t));
    }

    public static Component label(int hz) {
        return Component.literal(hz + " Hz");
    }
}
