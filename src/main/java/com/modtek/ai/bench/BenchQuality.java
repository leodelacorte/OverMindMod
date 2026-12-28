package com.modtek.ai.bench;

import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.world.item.ItemStack;

/**
 * Capricho de uma peca feita na Bancada Neural: 1 bruto, 2 bom, 3 perfeito, guardado no item. 0 = peca antiga ou do criativo, que
 * vale como boa.
 */
public final class BenchQuality {
    public static final String TAG = "BenchQuality";

    private BenchQuality() {}

    public static int of(ItemStack s) { return s.hasTag() ? Math.max(0, Math.min(3, s.getTag().getInt(TAG))) : 0; }

    public static ItemStack put(ItemStack s, int q) {
        if (q > 0) s.getOrCreateTag().putInt(TAG, q);
        return s;
    }

    /** Media das etapas (0..100) -> nivel. */
    public static int grade(int score) { return score >= 88 ? 3 : score >= 60 ? 2 : 1; }

    /** O efeito do chip ({@code full} = o do chip bom) fica mais fraco ou mais forte com o capricho. */
    public static float scale(float full, int q) { return 1f + (full - 1f) * (q == 1 ? .6f : q == 3 ? 1.5f : 1f); }

    public static MutableComponent name(int q) {
        return Component.translatable("gui.modtek.bench.quality." + (q == 0 ? 2 : q)).withStyle(q == 1 ? ChatFormatting.GRAY : q == 3 ? ChatFormatting.GOLD : ChatFormatting.GREEN);
    }

    public static MutableComponent line(ItemStack s) { return Component.translatable("tooltip.modtek.bench_quality", name(of(s))).withStyle(ChatFormatting.GRAY); }
}
