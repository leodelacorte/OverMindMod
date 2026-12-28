package com.modtek.core.client;

import com.modtek.ModTek;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.core.BlockPos;
import net.minecraft.util.Mth;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.ClientPlayerNetworkEvent;
import net.minecraftforge.client.event.RenderLevelStageEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;

/**
 * Movimento dentro das redes, so visual: itens deslizando pelos Tubos de Item e pulsos de luz correndo pelos Cabos de
 * Energia, sempre da origem para o destino. O servidor avisa cada transporte de verdade; nada e desenhado parado.
 */
@Mod.EventBusSubscriber(modid = ModTek.MOD_ID, value = Dist.CLIENT)
public final class FlowFx {
    private static final int MAX_ITEMS = 96, CABLE_LIFE = 24;
    private static final float BLOCKS_PER_TICK = 0.22f;

    private record ItemFlow(ItemStack item, List<BlockPos> path, long start) {}

    private record CableFlow(long[] pos, byte[] dist, float power, long start) {}

    private record FluidFlow(net.minecraftforge.fluids.FluidStack fluid, List<BlockPos> path, long start) {}

    private static final List<ItemFlow> ITEMS = new ArrayList<>();
    private static final List<FluidFlow> FLUIDS = new ArrayList<>();
    private static final List<CableFlow> CABLES = new ArrayList<>();

    private FlowFx() {}

    private static long now() {
        var l = Minecraft.getInstance().level;
        return l == null ? 0 : l.getGameTime();
    }

    private static long lastFluidSound, lastItemSound;

    public static void item(ItemStack s, List<BlockPos> path) {
        if (path.size() >= 2 && ITEMS.size() < MAX_ITEMS) ITEMS.add(new ItemFlow(s, path, now()));
        if (path.size() >= 2 && now() - lastItemSound >= 6) {                     // no maximo ~3 por segundo
            lastItemSound = now();
            MachineSounds.once(Minecraft.getInstance().level, path.get(0), "pipe.item", 0.25f, 0.9f + (float) Math.random() * 0.2f);
        }
    }

    public static void fluid(net.minecraftforge.fluids.FluidStack f, List<BlockPos> path) {
        if (path.size() >= 2 && FLUIDS.size() < MAX_ITEMS) FLUIDS.add(new FluidFlow(f, path, now()));
        if (path.size() >= 2 && now() - lastFluidSound >= 10) {
            lastFluidSound = now();
            MachineSounds.once(Minecraft.getInstance().level, path.get(1), "pipe.fluid", 0.3f, 0.9f + (float) Math.random() * 0.2f);
        }
    }

    /** {@code dist} = distancia de cada cabo ate a fonte; {@code power} = 0..1 do limite do cabo. */
    public static void cables(long[] pos, byte[] dist, float power) {
        CABLES.removeIf(c -> c.pos.length > 0 && pos.length > 0 && c.pos[0] == pos[0]);   // mesma rede: renova
        CABLES.add(new CableFlow(pos, dist, power, now()));
    }

    @SubscribeEvent
    public static void logout(ClientPlayerNetworkEvent.LoggingOut e) {
        ITEMS.clear();
        FLUIDS.clear();
        CABLES.clear();
        Fx.clear();
    }

    @SubscribeEvent
    public static void render(RenderLevelStageEvent e) {
        if (e.getStage() != RenderLevelStageEvent.Stage.AFTER_BLOCK_ENTITIES || ITEMS.isEmpty() && CABLES.isEmpty() && FLUIDS.isEmpty()) return;
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null) return;
        float pt = e.getPartialTick();
        long now = now();
        Vec3 cam = e.getCamera().getPosition();
        PoseStack ps = e.getPoseStack();
        MultiBufferSource.BufferSource buf = mc.renderBuffers().bufferSource();
        ps.pushPose();
        ps.translate(-cam.x, -cam.y, -cam.z);
        for (Iterator<ItemFlow> it = ITEMS.iterator(); it.hasNext(); ) {
            ItemFlow f = it.next();
            float at = (now - f.start + pt) * BLOCKS_PER_TICK;
            int i = (int) at;
            if (i >= f.path.size() - 1 || at < 0) {
                it.remove();
                continue;
            }
            Vec3 p = smooth(f.path, at);
            if (p.distanceToSqr(cam) > 32 * 32) continue;
            ps.pushPose();
            ps.translate(p.x, p.y + Mth.sin((now + pt) * 0.5f + f.start) * 0.015f, p.z);      // balanca de leve no tubo
            ps.mulPose(Axis.YP.rotationDegrees((now + pt) * 6));
            ps.scale(0.2f, 0.2f, 0.2f);
            mc.getItemRenderer().renderStatic(f.item, ItemDisplayContext.FIXED, LevelRenderer.getLightColor(mc.level, BlockPos.containing(p)),
                    OverlayTexture.NO_OVERLAY, ps, buf, mc.level, 0);
            ps.popPose();
        }
        for (Iterator<FluidFlow> it = FLUIDS.iterator(); it.hasNext(); ) {   // golfadas de fluido: 3 gotas em fila
            FluidFlow f = it.next();
            float head = (now - f.start + pt) * BLOCKS_PER_TICK;
            if (head - 0.6f >= f.path.size() - 1 || head < 0) {
                if (head >= 0) splash(mc, f);                                    // chegou: respinga na entrada da maquina
                it.remove();
                continue;
            }
            for (int k = 0; k < 3; k++) {
                float at = head - k * 0.3f;
                int i = (int) Math.floor(at);
                if (at < 0 || i >= f.path.size() - 1) continue;
                Vec3 p = Vec3.atCenterOf(f.path.get(i)).lerp(Vec3.atCenterOf(f.path.get(i + 1)), at - i);
                if (p.distanceToSqr(cam) > 32 * 32) continue;
                float r = 0.11f - k * 0.025f;                    // cabe dentro do tubo (4 px)
                ps.pushPose();
                ps.translate(p.x - 0.5, p.y - 0.5, p.z - 0.5);
                float a = (0.5f - r) * 16f, b = (0.5f + r) * 16f;
                Fx.fluidBox(ps, buf, f.fluid, a, a, a, b, b, b, LevelRenderer.getLightColor(mc.level, BlockPos.containing(p)));
                ps.popPose();
            }
        }
        CABLES.removeIf(c -> now - c.start > CABLE_LIFE || now < c.start);
        if (!CABLES.isEmpty()) {
            VertexConsumer vc = buf.getBuffer(RenderType.lightning());
            for (CableFlow c : CABLES) {
                int color = tierColor(mc.level.getBlockState(BlockPos.of(c.pos[0])));
                for (int i = 0; i < c.pos.length; i++) {
                    int x = BlockPos.getX(c.pos[i]), y = BlockPos.getY(c.pos[i]), z = BlockPos.getZ(c.pos[i]);
                    if (cam.distanceToSqr(x + .5, y + .5, z + .5) > 24 * 24) continue;
                    float wave = Mth.sin(((now % 1200 + pt) * 0.35f - c.dist[i] * 1.05f));       // crista andando para longe da fonte
                    float a = Mth.clamp((wave - 0.45f) * 1.8f, 0f, 1f) * (0.35f + 0.5f * c.power);
                    if (a > 0.02f) glow(vc, ps, x + .5f, y + .5f, z + .5f, 0.175f, a, color);
                }
            }
        }
        ps.popPose();
        buf.endBatch();
    }

    /**
     * Posicao do item no caminho com as curvas arredondadas: entre os meios de dois trechos ele segue uma curva de
     * Bezier com o centro do bloco da curva como controle (em linha reta continua reto).
     */
    private static Vec3 smooth(List<BlockPos> path, float at) {
        float u = at + 0.5f;
        int k = Mth.clamp((int) Math.floor(u), 0, path.size() - 1);
        float t = u - k;
        Vec3 c = Vec3.atCenterOf(path.get(k));
        Vec3 a = k == 0 ? c : c.lerp(Vec3.atCenterOf(path.get(k - 1)), 0.5);
        Vec3 b = k >= path.size() - 1 ? c : c.lerp(Vec3.atCenterOf(path.get(k + 1)), 0.5);
        Vec3 ac = a.lerp(c, t), cb = c.lerp(b, t);
        return ac.lerp(cb, t);
    }

    /** Gotas saindo do ultimo trecho do tubo para dentro da maquina (fluido entregue). */
    private static void splash(Minecraft mc, FluidFlow f) {
        if (mc.level == null || f.path.size() < 2) return;
        Vec3 a = Vec3.atCenterOf(f.path.get(f.path.size() - 2)), b = Vec3.atCenterOf(f.path.get(f.path.size() - 1));
        Vec3 at = a.lerp(b, 0.5);
        if (at.distanceToSqr(mc.gameRenderer.getMainCamera().getPosition()) > 16 * 16) return;
        var r = mc.level.random;
        for (int k = 0; k < 3; k++) {
            mc.level.addParticle(com.modtek.core.ModParticles.DRIP.get(), at.x + (r.nextDouble() - .5) * .15, at.y - .05,
                    at.z + (r.nextDouble() - .5) * .15, (b.x - a.x) * .04, .02, (b.z - a.z) * .04);
        }
    }

    /** Casulo de luz em volta do miolo do cabo. */
    /** Cor do pulso pelo nivel do cabo: T1 ambar, T2 azul, T3 roxo, T4 branco-dourado. */
    private static int tierColor(net.minecraft.world.level.block.state.BlockState st) {
        var key = net.minecraftforge.registries.ForgeRegistries.BLOCKS.getKey(st.getBlock());
        String p = key == null ? "" : key.getPath();
        return p.endsWith("_t4") ? 0xFFF0B0 : p.endsWith("_t3") ? 0xC080FF : p.endsWith("_t2") ? 0x58C8FF : 0xFFC860;
    }

    private static void glow(VertexConsumer vc, PoseStack ps, float x, float y, float z, float r, float a, int c) {
        var m = ps.last().pose();
        float x0 = x - r, x1 = x + r, y0 = y - r, y1 = y + r, z0 = z - r, z1 = z + r;
        Fx.quad(vc, m, x0, y0, z0, x1, y0, z0, x1, y1, z0, x0, y1, z0, c, a);
        Fx.quad(vc, m, x0, y0, z1, x1, y0, z1, x1, y1, z1, x0, y1, z1, c, a);
        Fx.quad(vc, m, x0, y0, z0, x0, y0, z1, x0, y1, z1, x0, y1, z0, c, a);
        Fx.quad(vc, m, x1, y0, z0, x1, y0, z1, x1, y1, z1, x1, y1, z0, c, a);
        Fx.quad(vc, m, x0, y1, z0, x1, y1, z0, x1, y1, z1, x0, y1, z1, c, a);
        Fx.quad(vc, m, x0, y0, z0, x1, y0, z0, x1, y0, z1, x0, y0, z1, c, a);
    }
}
