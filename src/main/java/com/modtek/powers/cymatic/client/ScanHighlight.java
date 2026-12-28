package com.modtek.powers.cymatic.client;

import com.modtek.ModTek;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.core.BlockPos;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.RenderLevelStageEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

import java.util.List;

/** Contornos ciano dos blocos achados pelo escaneamento do Diapasao (10 s, vistos atraves das paredes). */
@Mod.EventBusSubscriber(modid = ModTek.MOD_ID, bus = Mod.EventBusSubscriber.Bus.FORGE, value = Dist.CLIENT)
public final class ScanHighlight {
    private static List<BlockPos> hits = List.of();
    private static long until;

    private ScanHighlight() {}

    public static void show(List<BlockPos> list) {
        hits = List.copyOf(list);
        until = Minecraft.getInstance().level == null ? 0 : Minecraft.getInstance().level.getGameTime() + 200;
    }

    @SubscribeEvent
    public static void render(RenderLevelStageEvent e) {
        if (e.getStage() != RenderLevelStageEvent.Stage.AFTER_TRANSLUCENT_BLOCKS || hits.isEmpty()) return;
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null || mc.level.getGameTime() > until) return;
        Vec3 cam = e.getCamera().getPosition();
        PoseStack pose = e.getPoseStack();
        MultiBufferSource.BufferSource buf = mc.renderBuffers().bufferSource();
        float pulse = 0.6f + 0.4f * (float) Math.sin(mc.level.getGameTime() * 0.3);
        com.mojang.blaze3d.systems.RenderSystem.disableDepthTest();
        for (BlockPos p : hits) {
            LevelRenderer.renderLineBox(pose, buf.getBuffer(RenderType.lines()),
                    p.getX() - cam.x + .02, p.getY() - cam.y + .02, p.getZ() - cam.z + .02,
                    p.getX() + 1 - cam.x - .02, p.getY() + 1 - cam.y - .02, p.getZ() + 1 - cam.z - .02, 0.3f, 0.9f, 1f, pulse);
        }
        buf.endBatch(RenderType.lines());
        com.mojang.blaze3d.systems.RenderSystem.enableDepthTest();
    }
}
