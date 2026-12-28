package com.modtek.ai.bench.client;

import com.modtek.ModTek;
import com.modtek.core.ModClientConfig;
import com.mojang.blaze3d.platform.GlStateManager;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.BufferUploader;
import net.minecraft.client.Minecraft;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.api.distmarker.OnlyIn;
import net.minecraftforge.client.event.RenderLevelStageEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import org.lwjgl.opengl.GL11;
import org.lwjgl.opengl.GL13;
import org.lwjgl.opengl.GL14;
import org.lwjgl.opengl.GL20;
import org.lwjgl.opengl.GL30;

/** Luz de cinema no mundo (opcional): sombra de contato e brilho nas luzes, por cima do quadro pronto do jogo. */
@OnlyIn(Dist.CLIENT)
@Mod.EventBusSubscriber(modid = ModTek.MOD_ID, value = Dist.CLIENT)
public final class WorldLight {
    private static final int MIPS = 5;
    private static final int[] fbo = new int[MIPS], tex = new int[MIPS];
    private static int color, depth, airFbo, airTex, w, h;
    private static boolean ready, broken = net.minecraftforge.fml.ModList.get().isLoaded("oculus");          // mod de shader ja faz a propria luz

    private WorldLight() {}

    @SubscribeEvent
    public static void after(RenderLevelStageEvent e) {
        if (e.getStage() != RenderLevelStageEvent.Stage.AFTER_LEVEL || broken || !ModClientConfig.worldLight() || BenchView.running() || !Cine.ready()) return;
        var main = Minecraft.getInstance().getMainRenderTarget();
        try {
            if (!ready) {
                for (String s : new String[]{"mundo_ar", "mundo_brilho", "mundo_fim"}) Cine.program(s, "tela.vsh", s + ".fsh");
                ready = true;
            }
            size(main.width, main.height);
            frame(e, main.frameBufferId);
        } catch (Exception | LinkageError x) {
            broken = true;
            ModTek.LOGGER.warn("Luz de cinema no mundo desligada: {}", x.toString());
        }
        GL30.glBindVertexArray(0);
        BufferUploader.invalidate();
        GL20.glUseProgram(0);
        GlStateManager._activeTexture(GL13.GL_TEXTURE0);
        main.bindWrite(true);
        RenderSystem.depthMask(true);
        RenderSystem.enableDepthTest();
        RenderSystem.enableCull();
        RenderSystem.defaultBlendFunc();
        RenderSystem.disableBlend();
    }

    private static void size(int ww, int hh) {
        if (ww == w && hh == h) return;
        if (w > 0) {
            for (int i = 0; i < MIPS; i++) {
                GlStateManager._glDeleteFramebuffers(fbo[i]);
                GlStateManager._deleteTexture(tex[i]);
            }
            GlStateManager._glDeleteFramebuffers(airFbo);
            for (int t : new int[]{airTex, color, depth}) GlStateManager._deleteTexture(t);
        }
        w = ww;
        h = hh;
        color = Cine.texture(w, h, GL11.GL_RGBA8, GL11.GL_RGBA, GL11.GL_UNSIGNED_BYTE, GL11.GL_LINEAR);
        depth = Cine.texture(w, h, GL14.GL_DEPTH_COMPONENT24, GL11.GL_DEPTH_COMPONENT, GL11.GL_FLOAT, GL11.GL_NEAREST);
        airTex = Cine.texture(Math.max(1, w / 2), Math.max(1, h / 2), GL11.GL_RGBA8, GL11.GL_RGBA, GL11.GL_UNSIGNED_BYTE, GL11.GL_LINEAR);
        airFbo = Cine.target(airTex, 0);
        for (int i = 0; i < MIPS; i++) {
            tex[i] = Cine.texture(Math.max(1, w >> i + 1), Math.max(1, h >> i + 1), GL30.GL_RGBA16F, GL11.GL_RGBA, GL11.GL_FLOAT, GL11.GL_LINEAR);
            fbo[i] = Cine.target(tex[i], 0);
        }
    }

    private static void copy(int to) {
        GlStateManager._activeTexture(GL13.GL_TEXTURE0);
        GlStateManager._bindTexture(to);
        GL11.glCopyTexSubImage2D(GL11.GL_TEXTURE_2D, 0, 0, 0, 0, 0, w, h);
    }

    private static void frame(RenderLevelStageEvent e, int main) {
        GlStateManager._glBindFramebuffer(GL30.GL_FRAMEBUFFER, main);
        copy(color);
        copy(depth);
        RenderSystem.disableDepthTest();
        RenderSystem.depthMask(false);
        RenderSystem.disableCull();
        RenderSystem.disableBlend();
        GL30.glBindVertexArray(Cine.blank);
        double far = Minecraft.getInstance().gameRenderer.getDepthFar();
        Cine.use("mundo_ar");
        Cine.t("uDepth", 0, depth);
        Cine.f("uFar", far);
        Cine.f("uProj", e.getProjectionMatrix().m00(), e.getProjectionMatrix().m11());
        Cine.screen(airFbo, Math.max(1, w / 2), Math.max(1, h / 2));
        Cine.use("mundo_brilho");
        Cine.t("uColor", 0, color);
        Cine.t("uDepth", 1, depth);
        Cine.screen(fbo[0], Math.max(1, w / 2), Math.max(1, h / 2));
        Cine.use("desce");
        Cine.f("uFirst", 0);
        for (int i = 1; i < MIPS; i++) {
            Cine.t("uColor", 0, tex[i - 1]);
            Cine.screen(fbo[i], Math.max(1, w >> i + 1), Math.max(1, h >> i + 1));
        }
        Cine.use("sobe");
        RenderSystem.enableBlend();
        RenderSystem.blendFunc(GL11.GL_ONE, GL11.GL_ONE);
        for (int i = MIPS - 1; i > 0; i--) {
            Cine.t("uColor", 0, tex[i]);
            Cine.screen(fbo[i - 1], Math.max(1, w >> i), Math.max(1, h >> i));
        }
        RenderSystem.disableBlend();
        Cine.use("mundo_fim");
        Cine.t("uColor", 0, color);
        Cine.t("uAir", 1, airTex);
        Cine.t("uDepth", 2, depth);
        Cine.t("uBloom", 3, tex[0]);
        Cine.f("uFar", far);
        Cine.screen(main, w, h);
    }
}
