package com.modtek.core.client;

import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.util.Mth;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.api.distmarker.OnlyIn;

/**
 * Luz de estado das maquinas tek com renderizador proprio: gelo respirando = trabalhando, vermelha piscando = parada com
 * problema, apagada = sem nada para fazer. As cascas acesas ({@code nome_on} e {@code nome_erro}) saem de tools/fabrica.
 */
@OnlyIn(Dist.CLIENT)
public final class StatusLed {
    public enum State {
        WORKING, PROBLEM, IDLE;

        public static State of(boolean working, boolean problem) { return working ? WORKING : problem ? PROBLEM : IDLE; }
    }

    private StatusLed() {}

    /** Acende as pecas {@code names}, desenhadas na pose atual. */
    public static void shine(PoseStack pose, MultiBufferSource buf, BlockState state, State st, float time, int overlay, String... names) {
        if (st == State.IDLE) return;
        boolean ok = st == State.WORKING;
        float glow = ok ? .8f + .2f * Mth.sin(time * .09f) : time % 20 < 11 ? 1f : .35f;
        for (String n : names) Fx.shine(pose, buf, state, n, ok, overlay, glow);
    }
}
