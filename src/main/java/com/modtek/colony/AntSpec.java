package com.modtek.colony;

import java.util.Locale;

import net.minecraft.network.chat.Component;

/**
 * Uma formiga forjada: classe, material e tamanho. peso = tamanho x material; carga = peso x forca do material.
 * Gravada num numero so (classe | material | tamanho).
 */
public record AntSpec(AntRole role, Material material, Size size) {
    /** So acrescentar no fim. */
    public enum Material {
        COPPER(1.1, 4, 1.15, 1.0, "forge:ingots/copper", 0xFF9A66),
        IRON(1.0, 5, 1.0, 1.0, "forge:ingots/iron", 0xFFFFFF),
        BRASS(1.05, 4, 1.0, 1.5, "forge:ingots/brass", 0xFFD45A),
        STEEL(1.0, 7, .9, 1.0, "forge:ingots/steel", 0x8A93AC),
        TITANIUM(.6, 10, 1.15, 1.2, "forge:ingots/titanium", 0xCDEBFF);

        /** peso relativo, quantas vezes o proprio peso carrega, velocidade, precisao na bancada, lingote e cor. */
        public final double density, strength, speed, craft;
        public final String ingot;
        public final int color;

        Material(double density, double strength, double speed, double craft, String ingot, int color) {
            this.density = density;
            this.strength = strength;
            this.speed = speed;
            this.craft = craft;
            this.ingot = ingot;
            this.color = color;
        }
    }

    public enum Size {
        SMALL(1, 3, .75f), MEDIUM(3, 6, 1f), LARGE(8, 12, 1.45f);

        public final double kg;
        public final int ingots;
        public final float scale;

        Size(double kg, int ingots, float scale) {
            this.kg = kg;
            this.ingots = ingots;
            this.scale = scale;
        }
    }

    public static AntSpec basic(AntRole role) { return new AntSpec(role, Material.IRON, Size.MEDIUM); }

    public double weight() { return size.kg * material.density; }

    public double capacity() { return weight() * material.strength; }

    /** Multiplicador de velocidade ao andar: leve corre, pesada arrasta. */
    public double speed() { return material.speed * Math.max(.7, Math.min(1.2, 1.15 - .035 * weight())); }

    /** FE por tick de trabalho. */
    public int fe() { return 2 + (int) Math.round(weight() / 1.5); }

    /** Quanto ela adianta a bancada por tick (10 = uma montadora media de ferro). */
    public int craftPower() { return (int) Math.round(10 * material.craft * (size == Size.SMALL ? .8 : size == Size.MEDIUM ? 1 : 1.3)); }

    public int code() { return role.ordinal() | material.ordinal() << 4 | size.ordinal() << 8; }

    public static AntSpec of(int code) {
        return new AntSpec(AntRole.values()[Math.floorMod(code & 15, AntRole.values().length)],
                Material.values()[Math.floorMod(code >> 4 & 15, Material.values().length)],
                Size.values()[Math.floorMod(code >> 8 & 15, Size.values().length)]);
    }

    public static Component name(Enum<?> e) {
        return Component.translatable("gui.modtek.ant." + e.getClass().getSimpleName().toLowerCase(Locale.ROOT) + "." + e.name().toLowerCase(Locale.ROOT));
    }

    public static String kg(double v) { return v == Math.floor(v) ? Integer.toString((int) v) : String.format(Locale.ROOT, "%.1f", v); }
}
