package com.modtek.machines.electrochem;

import java.util.Set;

import com.modtek.core.ModItems;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.ItemTags;
import net.minecraft.tags.TagKey;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

/**
 * Metais aceitos como placa (eletrodo). Sem placas proprias no mod ainda: os lingotes (ou tags forge) servem de placa.
 * O par Anodo + Catodo define o tier da celula (ordem tanto faz).
 */
public enum ElectrochemMetal {
    NONE(0x000000),
    COPPER(0xD9804A),
    ZINC(0xA9B7C2),
    IRON(0xD8D8D8),
    STEEL(0x8C939C),
    NICKEL(0xC9C59A),
    TITANIUM(0xB9AFC9),
    LITHIUM(0xE6E2DA),
    GOLD(0xF2C84B),
    DIAMOND(0x7EE3E0);

    /** Cor da placa no tanque (renderizador). */
    public final int color;

    ElectrochemMetal(int color) {
        this.color = color;
    }

    private static TagKey<Item> forge(String path) {
        return ItemTags.create(new ResourceLocation("forge", path));
    }

    private static final TagKey<Item> ZINC_TAG = forge("ingots/zinc"), STEEL_TAG = forge("ingots/steel"),
            NICKEL_TAG = forge("ingots/nickel"), TITANIUM_TAG = forge("ingots/titanium"), LITHIUM_TAG = forge("ingots/lithium");

    public static ElectrochemMetal of(ItemStack stack) {
        if (stack.isEmpty()) return NONE;
        if (stack.is(Items.COPPER_INGOT)) return COPPER;
        if (stack.is(ModItems.ZINC_INGOT.get()) || stack.is(ZINC_TAG)) return ZINC;
        if (stack.is(Items.IRON_INGOT)) return IRON;
        if (stack.is(STEEL_TAG)) return STEEL;
        if (stack.is(NICKEL_TAG)) return NICKEL;
        if (stack.is(ModItems.TITANIUM_INGOT.get()) || stack.is(TITANIUM_TAG)) return TITANIUM;
        if (stack.is(LITHIUM_TAG)) return LITHIUM;
        if (stack.is(Items.GOLD_INGOT)) return GOLD;
        if (stack.is(Items.DIAMOND)) return DIAMOND;
        return NONE;
    }

    public static ElectrochemMetal byId(int id) {
        ElectrochemMetal[] v = values();
        return id >= 0 && id < v.length ? v[id] : NONE;
    }

    /** Tier do par (0 = nao reage). */
    public static Pair pair(ElectrochemMetal a, ElectrochemMetal b) {
        if (a == b || a == NONE || b == NONE) return Pair.NONE;         // Set.of nao aceita repetido
        Set<ElectrochemMetal> s = Set.of(a, b);
        if (s.equals(Set.of(COPPER, ZINC)) || s.equals(Set.of(COPPER, IRON))) return Pair.BASIC;
        if (s.equals(Set.of(IRON, NICKEL)) || s.equals(Set.of(IRON, STEEL)) || s.equals(Set.of(STEEL, NICKEL))) return Pair.DURABLE;
        if (s.equals(Set.of(TITANIUM, LITHIUM)) || s.equals(Set.of(GOLD, DIAMOND)) || s.equals(Set.of(TITANIUM, GOLD))) return Pair.ADVANCED;
        return Pair.NONE;
    }

    /** Tier: FE/t base, vida de cada placa (ticks gerando a 1x) e quanto o acido satura por tick. */
    public enum Pair {
        NONE(0, 1, 0f),
        /** Cobre + Zinco / Cobre + Ferro: desgaste medio. */
        BASIC(2_400, 3_600, 1f / 14_400),
        /** Ferro + Niquel / Ferro + Aco / Aco + Niquel: dura bem mais. */
        DURABLE(6_000, 9_600, 1f / 12_000),
        /** Titanio + Litio / Ouro + Diamante / Titanio + Ouro. */
        ADVANCED(12_000, 7_200, 1f / 9_000);

        public final int output, life;
        public final float saturation;

        Pair(int output, int life, float saturation) {
            this.output = output;
            this.life = life;
            this.saturation = saturation;
        }
    }
}
