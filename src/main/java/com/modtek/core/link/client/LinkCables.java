package com.modtek.core.link.client;

import com.modtek.ModTek;
import com.modtek.core.ModClientConfig;
import com.modtek.core.ModSounds;
import com.modtek.core.client.Fx;
import com.modtek.core.link.BlockLinks;
import com.modtek.core.link.BlockLinks.Kind;
import com.modtek.core.link.BlockLinks.Link;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.core.BlockPos;
import net.minecraft.core.SectionPos;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.RenderLevelStageEvent;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

import javax.annotation.Nullable;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Desenha os cabos de {@link BlockLinks} em volta do jogador. A cada meio segundo procura as ligacoes de novo; um cabo novo
 * cresce de um bloco ao outro, encaixa com um estalo e, se tem algo passando, leva pulsos de luz.
 */
@Mod.EventBusSubscriber(modid = ModTek.MOD_ID, value = Dist.CLIENT)
public final class LinkCables {
    private static final int EVERY = 10, GROW = 14, RANGE = 40, METAL = 0xC9CED6;

    private record Shown(Link link, AABB box, long born) {}

    private static Map<String, Shown> shown = new HashMap<>();
    @Nullable
    private static Level level;
    private static int age;

    private LinkCables() {}

    @SubscribeEvent
    public static void onTick(TickEvent.ClientTickEvent e) {
        Minecraft mc = Minecraft.getInstance();
        if (e.phase != TickEvent.Phase.END || mc.isPaused()) return;
        if (mc.level != level) {
            level = mc.level;
            shown = new HashMap<>();
            age = 0;
        }
        if (level == null || mc.player == null) return;
        for (Shown s : shown.values()) {
            if (level.getGameTime() != s.born + GROW) continue;
            Vec3 at = s.link.path().get(s.link.path().size() - 1);
            level.playLocalSound(at.x, at.y, at.z, ModSounds.get("build.place"), SoundSource.BLOCKS, .25f, 1.7f, false);
        }
        if (age++ % EVERY == 0) scan(level, mc.gameRenderer.getMainCamera().getPosition());
    }

    private static void scan(Level level, Vec3 eye) {
        Map<String, Shown> now = new HashMap<>();
        if (ModClientConfig.links()) {
            int r = 2, cx = SectionPos.posToSectionCoord(eye.x), cz = SectionPos.posToSectionCoord(eye.z);
            List<Link> found = new ArrayList<>();
            for (int x = cx - r; x <= cx + r; x++) for (int z = cz - r; z <= cz + r; z++) {
                if (!level.hasChunk(x, z)) continue;
                for (BlockEntity be : List.copyOf(level.getChunk(x, z).getBlockEntities().values()))
                    if (!be.isRemoved() && be.getBlockPos().distToCenterSqr(eye) < RANGE * RANGE) BlockLinks.of(level, be, found::add);
            }
            long time = level.getGameTime();
            for (Link l : found) {
                Shown old = shown.get(l.key());
                boolean fresh = old == null && age > 40 && l.a().distToCenterSqr(eye) < 144;             // quem ja estava ali nao cresce de novo
                AABB box = new AABB(l.a()).minmax(new AABB(l.b())).inflate(.6);
                now.put(l.key(), new Shown(l, box, old != null ? old.born : fresh ? time : time - 1000));
            }
        }
        shown = now;
    }

    @SubscribeEvent
    public static void onDraw(RenderLevelStageEvent e) {
        if (e.getStage() != RenderLevelStageEvent.Stage.AFTER_BLOCK_ENTITIES || shown.isEmpty() || level == null) return;
        MultiBufferSource.BufferSource buf = Minecraft.getInstance().renderBuffers().bufferSource();
        PoseStack ps = e.getPoseStack();
        Vec3 c = e.getCamera().getPosition();
        float pt = e.getPartialTick(), t = level.getGameTime() % 100000 + pt;
        List<Shown> seen = shown.values().stream().filter(s -> e.getFrustum().isVisible(s.box)).toList();
        if (seen.isEmpty()) return;
        ps.pushPose();
        ps.translate(-c.x, -c.y, -c.z);
        VertexConsumer vc = buf.getBuffer(Tube.TYPE);
        for (Shown s : seen) {
            Link l = s.link;
            Kind k = l.kind();
            float g = Mth.clamp((level.getGameTime() - s.born + pt) / GROW, 0, 1);
            g = 1 - (1 - g) * (1 - g);
            Tube.draw(vc, ps.last(), l.path(), g, k.radius, k.radius > .04f ? 6 : 4, k.color, LinkCables::light);
            plug(vc, ps, l, true);
            if (g >= 1) plug(vc, ps, l, false);
        }
        buf.endBatch(Tube.TYPE);
        for (Shown s : seen) {
            long lived = level.getGameTime() - s.born;
            if (s.box.getCenter().distanceToSqr(c) > 18 * 18) continue;
            List<Vec3> path = s.link.path();
            if (lived >= GROW && lived < GROW + 10) glow(ps, buf, path.get(path.size() - 1), .22f, s.link.kind().pulse, 1 - (lived - GROW + pt) / 10f);      // encaixou
            if (!s.link.on() || lived < GROW) continue;
            float r = s.link.kind().radius * 2.6f;
            for (int i = 0; i < 2; i++) {
                float f = (t * .018f + i * .5f + (s.link.a().hashCode() & 15) / 16f) % 1;
                glow(ps, buf, point(path, f), r, s.link.kind().pulse, .85f * Mth.sin(f * Mth.PI));
            }
        }
        ps.popPose();
        buf.endBatch(net.minecraft.client.renderer.RenderType.lightning());
    }

    /** Conector de metal nas pontas, um pouco mais grosso que o cabo. */
    private static void plug(VertexConsumer vc, PoseStack ps, Link l, boolean first) {
        List<Vec3> p = l.path();
        Vec3 a = first ? p.get(0) : p.get(p.size() - 1), b = first ? p.get(1) : p.get(p.size() - 2);
        Vec3 d = b.subtract(a);
        if (d.lengthSqr() < 1e-6) return;
        float r = l.kind().radius;
        d = d.normalize();
        Tube.draw(vc, ps.last(), List.of(a.subtract(d.scale(r)), a.add(d.scale(r * 2.2))), 1, r * 1.45f, r > .04f ? 6 : 4, METAL, LinkCables::light);
    }

    private static Vec3 point(List<Vec3> p, float f) {
        float x = f * (p.size() - 1);
        int i = Math.min(p.size() - 2, (int) x);
        return p.get(i).lerp(p.get(i + 1), x - i);
    }

    private static void glow(PoseStack ps, MultiBufferSource buf, Vec3 p, float r, int rgb, float a) { Fx.glow(ps, buf, (float) p.x, (float) p.y, (float) p.z, r, rgb, a); }

    /** Luz do lugar; dentro de um bloco cheio, a do bloco de cima. */
    private static int light(Vec3 p) {
        BlockPos at = BlockPos.containing(p);
        int a = LevelRenderer.getLightColor(level, at), b = LevelRenderer.getLightColor(level, at.above());
        return net.minecraft.client.renderer.LightTexture.pack(Math.max(a >> 4 & 15, b >> 4 & 15), Math.max(a >> 20 & 15, b >> 20 & 15));
    }
}
