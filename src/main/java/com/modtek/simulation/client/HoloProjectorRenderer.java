package com.modtek.simulation.client;

import com.modtek.core.client.MultiblockHologramHelper;
import com.modtek.simulation.HoloProjectorBlockEntity;
import com.modtek.simulation.Simulation;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.api.distmarker.OnlyIn;

/**
 * Holograma do Projetor: moldura ciano da obra inteira + cada bloco que falta (fantasma em miniatura + caixa
 * ciano) ou que esta errado (caixa vermelha). Blocos certos somem. Para nao pesar, desenha so ate
 * {@value #MAX_GHOSTS} pendencias, das camadas de baixo para cima (a camada que voce esta construindo primeiro).
 */
@OnlyIn(Dist.CLIENT)
public class HoloProjectorRenderer implements BlockEntityRenderer<HoloProjectorBlockEntity> {
    private static final int MAX_GHOSTS = 1500;

    public HoloProjectorRenderer(BlockEntityRendererProvider.Context ctx) {
    }

    @Override
    public void render(HoloProjectorBlockEntity be, float pt, PoseStack pose, MultiBufferSource buffers, int light, int overlay) {
        com.modtek.core.client.MovingRenderers.hum(be, "holo_projector.loop", be.simId().isEmpty() ? 0f : 1f, 0.22f);
        Level level = be.getLevel();
        if (level == null) return;
        if (be.simId().isEmpty()) {                                          // sem projeto: a casinha de luz girando sobre a lente
            float t = level.getGameTime() + pt;
            pose.pushPose();
            com.modtek.core.client.Fx.part(pose, buffers, be.getBlockState(), "holo_projector_feixe", com.modtek.core.client.Fx.FULL, overlay, 0xFFFFFF, 1f, RenderType.translucent());
            pose.translate(0, 0.02f * net.minecraft.util.Mth.sin(t * 0.08f), 0);
            com.modtek.core.client.Fx.spin(pose, com.mojang.math.Axis.YP, t * 0.8f % 360f, 8, 0, 8);
            com.modtek.core.client.Fx.part(pose, buffers, be.getBlockState(), "holo_projector_holo", com.modtek.core.client.Fx.FULL, overlay, 0xFFFFFF, 1f, RenderType.translucent());
            pose.popPose();
            return;
        }
        Simulation sim = SimulationClient.byId(be.simId()).orElse(null);
        if (sim == null) return;
        BlockPos origin = be.getBlockPos();
        // moldura da obra
        BlockPos a = be.worldOf(BlockPos.ZERO), b = be.worldOf(new BlockPos(sim.size().getX() - 1, sim.size().getY() - 1, sim.size().getZ() - 1));
        LevelRenderer.renderLineBox(pose, buffers.getBuffer(RenderType.lines()),
                Math.min(a.getX(), b.getX()) - origin.getX(), Math.min(a.getY(), b.getY()) - origin.getY(), Math.min(a.getZ(), b.getZ()) - origin.getZ(),
                Math.max(a.getX(), b.getX()) + 1 - origin.getX(), Math.max(a.getY(), b.getY()) + 1 - origin.getY(), Math.max(a.getZ(), b.getZ()) + 1 - origin.getZ(),
                0.15f, 0.85f, 1f, 0.6f);
        boolean building = be.builder().active();
        if (building) scanPlane(be, pt, pose, buffers, a, b, origin);
        int limit = building ? MAX_GHOSTS / 4 : MAX_GHOSTS, drawn = 0;
        float time = level.getGameTime() + pt;
        if (!building) idleScan(pose, buffers, a, b, origin, time);
        long glitchSeed = (long) (time / 3);
        boolean glitch = Math.floorMod(glitchSeed * 7919L + origin.asLong(), 23L) == 0;   // falha rapida de vez em quando
        pose.pushPose();
        if (glitch) pose.translate((((glitchSeed * 31) % 5) - 2) * 0.02f, 0, (((glitchSeed * 17) % 5) - 2) * 0.02f);
        for (Simulation.Block bl : sim.blocks()) {                       // ja vem ordenado de baixo para cima
            BlockPos p = be.worldOf(bl.pos());
            BlockState want = sim.state(bl), cur = level.getBlockState(p);
            boolean ok = cur.getBlock() == want.getBlock();
            if (ok) continue;
            MultiblockHologramHelper.drawGhostSlot(level, origin, p, want.getBlock(), false, pose, buffers);
            if (++drawn >= limit) break;
        }
        pose.popPose();
    }

    /** Holograma parado: uma faixa de luz ciano sobe devagar pela obra, como linha de varredura de tela antiga. */
    private static void idleScan(PoseStack pose, MultiBufferSource buffers, BlockPos a, BlockPos b, BlockPos o, float time) {
        float x0 = Math.min(a.getX(), b.getX()) - o.getX(), x1 = Math.max(a.getX(), b.getX()) + 1 - o.getX();
        float z0 = Math.min(a.getZ(), b.getZ()) - o.getZ(), z1 = Math.max(a.getZ(), b.getZ()) + 1 - o.getZ();
        float y0 = Math.min(a.getY(), b.getY()) - o.getY(), h = Math.abs(a.getY() - b.getY()) + 1;
        float y = y0 + (time * 0.04f % 1f) * h;
        var vc = buffers.getBuffer(RenderType.lightning());
        var m = pose.last().pose();
        for (int k = 0; k < 3; k++) {                                         // linha forte + rastro mais fraco embaixo
            float yy = y - k * 0.08f, al = 0.22f - k * 0.07f;
            com.modtek.core.client.Fx.quad(vc, m, x0, yy, z0, x1, yy, z0, x1, yy, z1, x0, yy, z1, 0x58E4FF, al);
        }
    }

    /** Obra em andamento: um plano de luz varre a altura da obra (ciano trabalhando, ambar parada). */
    private static void scanPlane(HoloProjectorBlockEntity be, float pt, PoseStack pose, MultiBufferSource buffers, BlockPos a, BlockPos b, BlockPos o) {
        boolean ok = be.builder().status() == com.modtek.simulation.AutoBuilder.Status.BUILDING;
        float r = ok ? 0.2f : 1f, g = ok ? 0.92f : 0.72f, bl = ok ? 1f : 0.3f;
        float x0 = Math.min(a.getX(), b.getX()) - o.getX(), x1 = Math.max(a.getX(), b.getX()) + 1 - o.getX();
        float z0 = Math.min(a.getZ(), b.getZ()) - o.getZ(), z1 = Math.max(a.getZ(), b.getZ()) + 1 - o.getZ();
        float y0 = a.getY() - o.getY(), h = b.getY() + 1 - a.getY();
        float wave = ok ? (float) (0.5 - 0.5 * Math.cos((be.getLevel().getGameTime() % 120 + pt) / 120.0 * Math.PI * 2)) : 0.5f;
        float y = y0 + h * wave;
        LevelRenderer.renderLineBox(pose, buffers.getBuffer(RenderType.lines()), x0, y, z0, x1, y, z1, r, g, bl, 0.9f);
        var vc = buffers.getBuffer(RenderType.debugQuads());
        var m = pose.last().pose();
        vc.vertex(m, x0, y, z0).color(r, g, bl, 0.13f).endVertex();
        vc.vertex(m, x0, y, z1).color(r, g, bl, 0.13f).endVertex();
        vc.vertex(m, x1, y, z1).color(r, g, bl, 0.13f).endVertex();
        vc.vertex(m, x1, y, z0).color(r, g, bl, 0.13f).endVertex();
    }

    @Override
    public boolean shouldRenderOffScreen(HoloProjectorBlockEntity be) {
        return true;
    }

    @Override
    public int getViewDistance() {
        return 96;
    }
}
