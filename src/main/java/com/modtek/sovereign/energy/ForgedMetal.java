package com.modtek.sovereign.energy;

import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

/**
 * Metal em que uma peça do Soberano foi forjada. Define as cores dela, e a reserva do peitoral só se
 * recompõe com o mesmo metal derretido na Forja.
 */
public enum ForgedMetal {
    /** Como sai da fabricação; aceita ferro para repor. */
    ORIGINAL("none", 0x6FF6FF, 0xFFFFFF, 0x52728F),
    COPPER("copper", 0x6FE8C0, 0xFFB890, 0xC06A45),
    IRON("iron", 0xBFE0FF, 0xF2F4F8, 0xB8BCC0),
    GOLD("gold", 0xFFD76A, 0xFFD870, 0xE0A91C),
    NETHERITE("netherite", 0xFF6A3A, 0x8C7E88, 0x5A525C),
    ZARKIO("zarkio", 0x56ECFF, 0xD8F6FF, 0x70E4FF),
    KIRAL("kiral", 0xF4B4FF, 0xF8F2FF, 0xE2CCFF),
    TARNIO("tarnio", 0x48FF96, 0xA8FFD0, 0x28D474),
    BARKON("barkon", 0xFF4A1C, 0xFF7852, 0xD82818),
    SULEN("sulen", 0x7CE8FF, 0xC6F2FF, 0x62C8F8),
    // Ligas de gemas: não forjam a armadura nem abastecem, só colorem os detalhes
    DIAMOND("diamond", 0x7FFFF4, 0xB8FFF8, 0x38CFC8),
    EMERALD("emerald", 0x6BFF9A, 0xA8FFC4, 0x1FAE52),
    REDSTONE("redstone", 0xFF5A48, 0xFF9488, 0xC4241A),
    LAPIS("lapis", 0x7FA0FF, 0xA8BEFF, 0x2A55C8),
    AMETHYST("amethyst", 0xCFA0FF, 0xDCC0FF, 0x8E58D8),
    QUARTZ("quartz", 0xFFF6E8, 0xFFFCF4, 0xE6E0D6);

    public static final String TAG = "ForgedMetal";
    /** Liga aplicada nos detalhes cinza da peça. */
    public static final String DETAIL_TAG = "DetailMetal";
    /** Unidades de metal derretido de um lingote comum. */
    public static final int INGOT = 100;
    private static final int NETHERITE_INGOT = 400;

    /** O que um item vira no tanque. */
    public record Melt(ForgedMetal metal, int units) {
    }

    private final String id;
    private final int glow;
    private final int tint;
    private final int liquid;

    ForgedMetal(String id, int glow, int tint, int liquid) {
        this.id = id;
        this.glow = glow;
        this.tint = tint;
        this.liquid = liquid;
    }

    /** Sufixo das texturas. */
    public String id() {
        return id;
    }

    public net.minecraft.network.chat.Component displayName() { return net.minecraft.network.chat.Component.translatable("metal.modtek." + id); }

    /** Cor das luzes, jatos e rastros. */
    public int glow() {
        return glow;
    }

    /** Sombra, meio-tom e realce da liga, os mesmos tons das placas da armadura. */
    public int[] ramp() {
        return switch (this) {
            case COPPER -> new int[]{0x34180D, 0xB5623F, 0xFFD2B4};
            case IRON -> new int[]{0x2B2F35, 0x969DA6, 0xF7F9FB};
            case GOLD -> new int[]{0x442903, 0xD69A16, 0xFFF0A4};
            case NETHERITE -> new int[]{0x0E0C10, 0x423B44, 0xB4A6B2};
            case ZARKIO -> new int[]{0x2B5B82, 0x8CE2FF, 0xF2FCFF};
            case KIRAL -> new int[]{0x523E7A, 0xDCBFF8, 0xFFFFFF};
            case TARNIO -> new int[]{0x104428, 0x2ECC76, 0xC8FFE0};
            case BARKON -> new int[]{0x380A08, 0xC82E18, 0xFFA84C};
            case SULEN -> new int[]{0x1E4E7A, 0x76D4F8, 0xF0FCFF};
            default -> new int[]{0x182A3E, 0x52728F, 0xCDE2F4};
        };
    }

    /** Cor do metal derretido no tanque. */
    public int liquid() {
        return liquid;
    }

    /** Tinge a cor cromada do metal líquido na tonalidade desta liga. */
    public int tint(int rgb) {
        int r = ((rgb >> 16) & 0xFF) * ((tint >> 16) & 0xFF) / 255;
        int g = ((rgb >> 8) & 0xFF) * ((tint >> 8) & 0xFF) / 255;
        int b = (rgb & 0xFF) * (tint & 0xFF) / 255;
        return (r << 16) | (g << 8) | b;
    }

    /** Metal que precisa estar no tanque para repor esta liga. */
    public ForgedMetal refill() {
        return this == ORIGINAL ? IRON : this;
    }

    /**
     * Quanto desta liga a armadura queima, em relação ao ferro: quanto mais puro o material, menos líquido
     * cada coisa gasta.
     */
    public float thirst() {
        return switch (this) {
            case COPPER -> 1.35F;
            case GOLD -> 0.8F;
            case NETHERITE -> 0.6F;
            case ZARKIO -> 0.5F;
            case KIRAL, TARNIO -> 0.45F;
            case BARKON, SULEN -> 0.4F;
            default -> 1.0F;
        };
    }

    /** Serve só para os detalhes. */
    public boolean detailOnly() {
        return ordinal() > SULEN.ordinal();
    }

    public ItemStack ingot() {
        return switch (this) {
            case ZARKIO -> new ItemStack(com.modtek.core.ModItems.TITANIUM_INGOT.get());
            case KIRAL -> new ItemStack(com.modtek.core.ModItems.TITANIUM_SILICON_INGOT.get());
            case TARNIO -> new ItemStack(com.modtek.core.ModItems.CARBON_STEEL_INGOT.get());
            case BARKON -> new ItemStack(com.modtek.core.ModItems.BRASS_INGOT.get());
            case SULEN -> new ItemStack(com.modtek.core.ModItems.CHAMPAGNE_GOLD_INGOT.get());
            case DIAMOND -> new ItemStack(Items.DIAMOND);
            case EMERALD -> new ItemStack(Items.EMERALD);
            case REDSTONE -> new ItemStack(Items.REDSTONE);
            case LAPIS -> new ItemStack(Items.LAPIS_LAZULI);
            case AMETHYST -> new ItemStack(Items.AMETHYST_SHARD);
            case QUARTZ -> new ItemStack(Items.QUARTZ);
            case COPPER -> new ItemStack(Items.COPPER_INGOT);
            case GOLD -> new ItemStack(Items.GOLD_INGOT);
            case NETHERITE -> new ItemStack(Items.NETHERITE_INGOT);
            default -> new ItemStack(Items.IRON_INGOT);
        };
    }

    public int unitsPerIngot() {
        return switch (this) {
            case NETHERITE, ZARKIO, KIRAL, TARNIO, BARKON, SULEN -> NETHERITE_INGOT;
            case REDSTONE, LAPIS -> INGOT / 4;
            case AMETHYST, QUARTZ -> INGOT / 2;
            default -> INGOT;
        };
    }

    public static ForgedMetal of(ItemStack stack) {
        if (stack.hasTag()) {
            String stored = stack.getTag().getString(TAG);
            for (ForgedMetal metal : values()) {
                if (metal.id.equals(stored)) {
                    return metal;
                }
            }
        }
        return ORIGINAL;
    }

    public void apply(ItemStack stack) {
        stack.getOrCreateTag().putString(TAG, id);
    }

    /** Liga dos detalhes da peça, ou nulo se estão como saíram da forja. */
    public static ForgedMetal detail(ItemStack stack) {
        if (stack.hasTag()) {
            String stored = stack.getTag().getString(DETAIL_TAG);
            for (ForgedMetal metal : values()) {
                if (metal.id.equals(stored)) {
                    return metal;
                }
            }
        }
        return null;
    }

    public void applyDetail(ItemStack stack) {
        stack.getOrCreateTag().putString(DETAIL_TAG, id);
    }

    public static void clearDetail(ItemStack stack) {
        if (stack.hasTag()) {
            stack.getTag().remove(DETAIL_TAG);
        }
    }

    /** Nulo se o item não pode ser derretido na Forja. */
    public static Melt melt(Item item) {
        if (item == Items.COPPER_INGOT || item == Items.RAW_COPPER) return new Melt(COPPER, INGOT);
        if (item == Items.COPPER_BLOCK) return new Melt(COPPER, INGOT * 9);
        if (item == Items.IRON_INGOT || item == Items.RAW_IRON) return new Melt(IRON, INGOT);
        if (item == Items.IRON_BLOCK) return new Melt(IRON, INGOT * 9);
        if (item == Items.GOLD_INGOT || item == Items.RAW_GOLD) return new Melt(GOLD, INGOT);
        if (item == Items.GOLD_BLOCK) return new Melt(GOLD, INGOT * 9);
        if (item == Items.NETHERITE_INGOT) return new Melt(NETHERITE, NETHERITE_INGOT);
        if (item == Items.NETHERITE_BLOCK) return new Melt(NETHERITE, NETHERITE_INGOT * 9);
        if (item == com.modtek.core.ModItems.TITANIUM_INGOT.get()) return new Melt(ZARKIO, NETHERITE_INGOT);
        if (item == com.modtek.core.ModItems.TITANIUM_SILICON_INGOT.get()) return new Melt(KIRAL, NETHERITE_INGOT);
        if (item == com.modtek.core.ModItems.CARBON_STEEL_INGOT.get()) return new Melt(TARNIO, NETHERITE_INGOT);
        if (item == com.modtek.core.ModItems.BRASS_INGOT.get()) return new Melt(BARKON, NETHERITE_INGOT);
        if (item == com.modtek.core.ModItems.CHAMPAGNE_GOLD_INGOT.get()) return new Melt(SULEN, NETHERITE_INGOT);
        if (item == Items.DIAMOND) return new Melt(DIAMOND, INGOT);
        if (item == Items.DIAMOND_BLOCK) return new Melt(DIAMOND, INGOT * 9);
        if (item == Items.EMERALD) return new Melt(EMERALD, INGOT);
        if (item == Items.EMERALD_BLOCK) return new Melt(EMERALD, INGOT * 9);
        if (item == Items.REDSTONE) return new Melt(REDSTONE, INGOT / 4);
        if (item == Items.REDSTONE_BLOCK) return new Melt(REDSTONE, INGOT / 4 * 9);
        if (item == Items.LAPIS_LAZULI) return new Melt(LAPIS, INGOT / 4);
        if (item == Items.LAPIS_BLOCK) return new Melt(LAPIS, INGOT / 4 * 9);
        if (item == Items.AMETHYST_SHARD) return new Melt(AMETHYST, INGOT / 2);
        if (item == Items.AMETHYST_BLOCK) return new Melt(AMETHYST, INGOT * 2);
        if (item == Items.QUARTZ) return new Melt(QUARTZ, INGOT / 2);
        if (item == Items.QUARTZ_BLOCK) return new Melt(QUARTZ, INGOT * 2);
        return null;
    }
}
