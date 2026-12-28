package com.modtek.core;

import net.minecraft.network.chat.Component;

/** Texto ja na lingua de quem joga. So para telas: o servidor nao sabe a lingua de ninguem e deve mandar Component. */
public final class Lang {
    private Lang() {}

    public static String of(String key, Object... args) { return Component.translatable(key, args).getString(); }
}
