package com.modtek.surgery.client;

import com.modtek.core.client.Fx;
import com.modtek.robotics.client.BodyDraw;
import com.modtek.surgery.AdvancedSurgeryStationBlock;
import com.modtek.surgery.AdvancedSurgeryStationBlockEntity;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.util.Mth;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.api.distmarker.OnlyIn;

import java.util.Map;
import java.util.WeakHashMap;

/**
 * Arco do scanner correndo nos trilhos da mesa e o chassi vazio deitado (tools/beleza/gerar_fase1.py). Sem chassi o arco
 * fica parado no pe da mesa; com chassi varre devagar; na transferencia varre rapido com o feixe forte.
 */
@OnlyIn(Dist.CLIENT)
public class AdvancedSurgeryStationRenderer implements BlockEntityRenderer<AdvancedSurgeryStationBlockEntity> {
    private static final int ICE = 0xA8DEF0;
    /** Posicao do arco em px ao longo da mesa (da cabeceira para os pes), e o ultimo instante. */
    private static final Map<AdvancedSurgeryStationBlockEntity, float[]> ARC = new WeakHashMap<>();

    /** Quem esta deitado numa mesa a vista, e quando foi desenhado ali. */
    private static final Map<java.util.UUID, Long> LYING = new java.util.HashMap<>();

    /** Este jogador esta desenhado deitado na mesa? So vale para quem ainda e humano: na volta, o robo fica em pe ao lado. */
    static boolean onTable(net.minecraft.world.entity.player.Player p) {
        Long at = LYING.get(p.getUUID());
        return at != null && Math.abs(p.level().getGameTime() - at) <= 2 && !PlayerBodyClientCache.isSynthetic(p.getUUID());
    }

    public AdvancedSurgeryStationRenderer(BlockEntityRendererProvider.Context ctx) {}

    @Override
    public void render(AdvancedSurgeryStationBlockEntity be, float pt, PoseStack ps, MultiBufferSource buf, int light, int ov) {
        if (be.getLevel() == null) return;
        BlockState st = be.getBlockState();
        float t = be.getLevel().getGameTime() + pt;
        boolean body = be.hasChassis(), scan = be.scanning();
        float want = !body && !scan ? 28.5f : 16f - Mth.cos(t * (scan ? 0.2f : 0.03f)) * 11f;
        float[] a = ARC.computeIfAbsent(be, k -> new float[]{want, t});
        float dt = Mth.clamp(t - a[1], 0f, 5f);
        a[1] = t;
        a[0] += (want - a[0]) * Math.min(1f, (scan ? 0.5f : 0.12f) * dt);

        ps.pushPose();
        Fx.face(ps, st.getValue(AdvancedSurgeryStationBlock.FACING));
        if (body) {                                                                  // o chassi deitado, com as cores que ele vai ter
            ps.pushPose();
            ps.translate(0, 13.9f / 16f, .5f);
            BodyDraw.layDown(ps, .8f);
            BodyDraw.robot(ps, buf, be.look(), BodyDraw.Pose.LYING, light);
            ps.popPose();
        }
        if (be.lying() != null) {                                                    // o corpo humano na mesa, durante a troca
            ps.pushPose();
            ps.translate(0, 13.9f / 16f, .5f);
            BodyDraw.layDown(ps, .8f);
            BodyDraw.owner(ps, buf, be.lying(), BodyDraw.Pose.LYING, light);
            ps.popPose();
            LYING.put(be.lying(), be.getLevel().getGameTime());
        }
        ps.translate((8 - a[0]) / 16f, 0, 0);
        Fx.part(ps, buf, st, "advanced_surgery_station_arco", light, ov);
        float b = scan ? 0.85f + 0.15f * Mth.sin(t * 0.9f) : body ? 0.8f : 0.35f;
        Fx.part(ps, buf, st, "advanced_surgery_station_olho", Fx.FULL, ov, ICE, b, RenderType.cutout());
        if (body) {
            Fx.beam(ps, buf, 0.5f, 15.5f / 16f, 18.6f / 16f, 0.5f, scan ? 0.14f : 0.07f, ICE, scan ? 0.7f : 0.35f);
            if (Fx.near(be.getBlockPos(), 24)) Fx.glow(ps, buf, 0.5f, 18.4f / 16f, 0.5f, scan ? 0.4f : 0.2f, ICE, scan ? 0.6f : 0.35f);
        }
        ps.popPose();
    }
}
