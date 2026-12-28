package com.modtek.core.client;

import com.modtek.ModTek;
import com.modtek.core.ModClientConfig;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.Item;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.api.distmarker.OnlyIn;
import net.minecraftforge.client.event.RenderLevelStageEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.registries.ForgeRegistries;
import org.joml.Matrix4f;

import java.util.HashMap;
import java.util.Map;
import java.util.regex.Pattern;

/** Item do mod com energia propria, caido no chao: poca de luz na cor dele e um facho fino que respira. */
@OnlyIn(Dist.CLIENT)
@Mod.EventBusSubscriber(modid = ModTek.MOD_ID, value = Dist.CLIENT)
public final class GroundGlow {
    /** Mesma lista de tools/acabamento/icones.py (VIVO). */
    private static final Pattern ALIVE = Pattern.compile("(ai_core|chip_.*|.*_chip|core_.*|module_.*|.*_implant|neural_drive|resonator_crystal|piezo_crystal|precipitated_crystal|exotic_isotope|pure_fuel|atomized_fuel|echo_disc|routine_disc|.*_upgrade|shock_baton)");
    private static final Map<Item, Boolean> CACHE = new HashMap<>();
    private static final double RANGE = 24;
    private static final int MAX = 40;

    private GroundGlow() {}

    private static boolean alive(Item i) {
        return CACHE.computeIfAbsent(i, k -> {
            var id = ForgeRegistries.ITEMS.getKey(k);
            return id != null && id.getNamespace().equals(ModTek.MOD_ID) && ALIVE.matcher(id.getPath()).matches();
        });
    }

    @SubscribeEvent
    public static void render(RenderLevelStageEvent e) {
        Minecraft mc = Minecraft.getInstance();
        if (e.getStage() != RenderLevelStageEvent.Stage.AFTER_ENTITIES || mc.level == null || ModClientConfig.fxLevel() == 0) return;
        Vec3 cam = e.getCamera().getPosition();
        var near = mc.level.getEntitiesOfClass(ItemEntity.class, new net.minecraft.world.phys.AABB(cam, cam).inflate(RANGE), x -> x.onGround() && alive(x.getItem().getItem()));
        if (near.isEmpty()) return;
        var buf = mc.renderBuffers().bufferSource();
        VertexConsumer vc = buf.getBuffer(RenderType.lightning());
        PoseStack ps = e.getPoseStack();
        int n = 0;
        for (ItemEntity x : near) {
            if (n++ >= MAX) break;
            Vec3 p = x.getPosition(e.getPartialTick()).subtract(cam);
            int rgb = Fx.tint(x.getItem());
            float r = (rgb >> 16 & 255) / 255f, g = (rgb >> 8 & 255) / 255f, b = (rgb & 255) / 255f, top = Math.max(.2f, Math.max(r, Math.max(g, b)));
            r /= top;
            g /= top;
            b /= top;
            float breath = .75f + .25f * Mth.sin((x.getAge() + e.getPartialTick()) * .157f), fade = (float) Mth.clamp((RANGE - p.length()) / 6, 0, 1) * breath;
            ps.pushPose();
            ps.translate(p.x, p.y + .015, p.z);
            Matrix4f m = ps.last().pose();
            for (int k = 0; k < 8; k++) {                                                  // poca de luz de 8 lados
                float a0 = k * Mth.TWO_PI / 8, a1 = (k + 1) * Mth.TWO_PI / 8, rad = .55f;
                float x0 = Mth.cos(a0) * rad, z0 = Mth.sin(a0) * rad, x1 = Mth.cos(a1) * rad, z1 = Mth.sin(a1) * rad;
                v(vc, m, 0, 0, 0, r, g, b, .42f * fade);
                v(vc, m, x1, 0, z1, r, g, b, 0);
                v(vc, m, x0, 0, z0, r, g, b, 0);
                v(vc, m, 0, 0, 0, r, g, b, .42f * fade);
            }
            for (int k = 0; k < 2; k++) {                                                  // facho: duas laminas cruzadas, visiveis dos dois lados
                float dx = k == 0 ? .09f : 0, dz = k == 0 ? 0 : .09f;
                for (int s = -1; s <= 1; s += 2) {
                    v(vc, m, -dx * s, 0, -dz * s, r, g, b, .15f * fade);
                    v(vc, m, dx * s, 0, dz * s, r, g, b, .15f * fade);
                    v(vc, m, dx * s, 1.1f, dz * s, r, g, b, 0);
                    v(vc, m, -dx * s, 1.1f, -dz * s, r, g, b, 0);
                }
            }
            ps.popPose();
        }
        buf.endBatch(RenderType.lightning());
    }

    private static void v(VertexConsumer vc, Matrix4f m, float x, float y, float z, float r, float g, float b, float a) {
        vc.vertex(m, x, y, z).color(r, g, b, a).endVertex();
    }
}
