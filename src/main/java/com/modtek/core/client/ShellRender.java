package com.modtek.core.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.api.distmarker.OnlyIn;
import net.minecraftforge.client.model.data.ModelData;

import java.util.Map;
import java.util.WeakHashMap;

/**
 * Desenha a carcaca de um multibloco formado (malhas de tools/era2/era2.py): "<base>" (opaca), "<base>_glass",
 * "<base>_lights" (pecas acesas, brilho pela intensidade da maquina, pulso leve) e, se houver, "<base>_fan"
 * (helice do teto girando na velocidade da maquina). O pose ja deve estar no centro da base, virado para a frente.
 */
@OnlyIn(Dist.CLIENT)
public final class ShellRender {
    /** Estado por maquina: [intensidade suavizada, angulo da helice, ultimo tempo]. */
    private static final Map<BlockEntity, float[]> STATE = new WeakHashMap<>();

    /** Animacao de "formar": a carcaca sobe do chao em 2 s quando a estrutura fica pronta na frente do jogador. */
    private static final Map<BlockEntity, Boolean> SEEN_UNFORMED = new WeakHashMap<>();
    private static final Map<BlockEntity, Float> FORMING = new WeakHashMap<>();
    private static final float FORM_TICKS = 40f;

    /** Desmontar (lista nova, area 3): a carcaca afunda no chao em 25 ticks quando a estrutura quebra. */
    private static final float DIE_TICKS = 25f;
    private static final Map<BlockEntity, org.joml.Matrix4f> ORIGIN = new WeakHashMap<>();
    private record Last(float x, float y, float z, float yaw, ResourceLocation base, int light, float time) {}
    private static final Map<BlockEntity, Last> LAST = new WeakHashMap<>();

    private ShellRender() {}

    /** Chamar no inicio do render do controlador (pose ainda na origem do bloco). */
    public static void begin(BlockEntity be, PoseStack pose) {
        ORIGIN.put(be, new org.joml.Matrix4f(pose.last().pose()));
    }

    /**
     * Ramo "nao formada" com animacao de desmontar: se a carcaca estava de pe ha pouco, desenha ela afundando no
     * lugar em que estava (posicao guardada no ultimo draw).
     */
    public static void unformed(BlockEntity be, PoseStack pose, MultiBufferSource buffers) {
        unformed(be);
        Last l = LAST.get(be);
        if (l == null || be.getLevel() == null) return;
        float age = (be.getLevel().getGameTime() - l.time()) / DIE_TICKS;
        if (age < 0f || age >= 1f) {
            LAST.remove(be);
            return;
        }
        float sink = 1f - age * age;                                              // comeca devagar e assenta no chao
        pose.pushPose();
        pose.translate(l.x(), l.y(), l.z());
        pose.mulPose(Axis.YP.rotationDegrees(l.yaw()));
        pose.scale(1f + 0.03f * age, Math.max(0.02f, sink), 1f + 0.03f * age);
        var state = be.getBlockState();
        model(pose, buffers.getBuffer(RenderType.cutout()), state, l.base(), l.light(), net.minecraft.client.renderer.texture.OverlayTexture.NO_OVERLAY, 1f, RenderType.cutout());
        model(pose, buffers.getBuffer(RenderType.translucent()), state, part(l.base(), "_glass"), l.light(),
                net.minecraft.client.renderer.texture.OverlayTexture.NO_OVERLAY, 1f, RenderType.translucent());
        model(pose, buffers.getBuffer(RenderType.cutout()), state, part(l.base(), "_lights"), l.light(),
                net.minecraft.client.renderer.texture.OverlayTexture.NO_OVERLAY, 0.28f * sink, RenderType.cutout());
        pose.popPose();
    }

    /** Guarda onde a carcaca esta (relativo a origem do bloco) para poder desmontar depois. */
    private static void remember(BlockEntity be, PoseStack pose, ResourceLocation base, int light, float time) {
        org.joml.Matrix4f o = ORIGIN.get(be);
        if (o == null) return;
        org.joml.Matrix4f rel = new org.joml.Matrix4f(o).invert().mul(pose.last().pose());
        org.joml.Vector3f t = rel.getTranslation(new org.joml.Vector3f());
        org.joml.Vector3f x = rel.transformDirection(new org.joml.Vector3f(1, 0, 0));
        float yaw = (float) Math.toDegrees(Math.atan2(-x.z(), x.x()));
        LAST.put(be, new Last(t.x(), t.y(), t.z(), yaw, base, light, time));
    }

    /** Chamar no ramo "nao formada" do renderizador: assim so anima quem o jogador viu se completar. */
    public static void unformed(BlockEntity be) {
        SEEN_UNFORMED.put(be, Boolean.TRUE);
        FORMING.remove(be);
    }

    public static ResourceLocation part(ResourceLocation base, String suffix) {
        return new ResourceLocation(base.getNamespace(), base.getPath() + suffix);
    }

    /**
     * @param intensity 0 (parada) .. 1 (a toda)
     * @param fanPx     centro da helice em pixels do modelo (x, y, z), ou null se a maquina nao tem ventoinha
     */
    /** Graus por tick da peca que gira: turbina rapida, anel do reator e cristais em orbita devagar. */
    public static float spin(ResourceLocation base) {
        return base.getPath().contains("arc_reactor") ? 3f : base.getPath().contains("crystallizer") ? 1.5f : 28f;
    }

    public static void draw(BlockEntity be, PoseStack pose, MultiBufferSource buffers, ResourceLocation base,
                            int light, int overlay, float intensity, float pt, float[] fanPx) {
        float time = (be.getLevel() == null ? 0 : be.getLevel().getGameTime()) + pt;
        float[] st = STATE.computeIfAbsent(be, k -> new float[]{0f, 0f, time});
        float dt = Mth.clamp(time - st[2], 0f, 5f);
        st[2] = time;
        st[0] += (Mth.clamp(intensity, 0f, 1f) - st[0]) * Math.min(1f, 0.06f * dt);   // acende/apaga devagar
        float on = st[0];
        st[1] = (st[1] + dt * spin(base) * on) % 360f;

        if (SEEN_UNFORMED.remove(be) != null) FORMING.put(be, time);
        remember(be, pose, base, light, time);
        Float formStart = FORMING.get(be);
        float grow = 1f;
        if (formStart != null) {
            float age = (time - formStart) / FORM_TICKS;
            if (age >= 1f || age < 0f) FORMING.remove(be);
            else grow = 1f - (1f - age) * (1f - age) * (1f - age);       // sai rapido e assenta devagar
        }
        pose.pushPose();
        if (grow < 1f) {
            pose.scale(1f, Math.max(0.02f, grow), 1f);                       // sobe do chao (origem = base da carcaca)
            light = LightTexture.FULL_BRIGHT;                                 // acesa enquanto se monta
        }
        var state = be.getBlockState();
        model(pose, buffers.getBuffer(RenderType.cutout()), state, base, light, overlay, 1f, RenderType.cutout());
        pending = new Glass(new org.joml.Matrix4f(pose.last().pose()), new org.joml.Matrix3f(pose.last().normal()), part(base, "_glass"), light, overlay);

        float pulse = 1f - 0.12f * on * (0.5f + 0.5f * Mth.sin(time * 0.12f));
        float b = (0.28f + 0.72f * on) * pulse;
        model(pose, buffers.getBuffer(RenderType.cutout()), state, part(base, "_lights"),
                on > 0.05f ? LightTexture.FULL_BRIGHT : light, overlay, b, RenderType.cutout());

        if (fanPx != null) {
            pose.pushPose();
            pose.translate(fanPx[0] / 16f, 0, fanPx[2] / 16f);
            pose.mulPose(Axis.YP.rotationDegrees(st[1]));
            pose.translate(-fanPx[0] / 16f, 0, -fanPx[2] / 16f);
            model(pose, buffers.getBuffer(RenderType.cutout()), state, part(base, "_fan"), light, overlay, 1f, RenderType.cutout());
            pose.popPose();
        }
        pose.popPose();
    }

    private record Glass(org.joml.Matrix4f pose, org.joml.Matrix3f normal, ResourceLocation id, int light, int overlay) {}

    private static Glass pending;

    /**
     * Vidro da carcaca. Chamar no FIM do render do controlador: o vidro grava profundidade, entao desenhado antes ele
     * escondia tudo o que esta dentro (acido, cristais, arco, feixe).
     */
    public static void glass(BlockEntity be, MultiBufferSource buffers) {
        Glass g = pending;
        pending = null;
        if (g == null) return;
        PoseStack p = new PoseStack();
        p.last().pose().set(g.pose());
        p.last().normal().set(g.normal());
        model(p, buffers.getBuffer(RenderType.translucent()), be.getBlockState(), g.id(), g.light(), g.overlay(), 1f, RenderType.translucent());
    }

    public static void model(PoseStack pose, com.mojang.blaze3d.vertex.VertexConsumer vc, net.minecraft.world.level.block.state.BlockState state,
                              ResourceLocation id, int light, int overlay, float b, RenderType type) {
        Minecraft mc = Minecraft.getInstance();
        Fx.mesh(pose.last(), vc, state, mc.getModelManager().getModel(id), b, b, b, light, overlay, type);
        String p = id.getPath();                                                    // pecas de tools/acabamento/acrescimos.py: metal junto da casca, luz junto das luzes dela
        ResourceLocation extra = p.endsWith("_shell") ? part(id, "_ac") : p.endsWith("_shell_lights") ? new ResourceLocation(id.getNamespace(), p.replace("_lights", "_ac_luz")) : null;
        if (extra != null) Fx.mesh(pose.last(), vc, state, mc.getModelManager().getModel(extra), b, b, b, light, overlay, type);
    }
}
