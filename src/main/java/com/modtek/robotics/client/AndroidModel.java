package com.modtek.robotics.client;

import com.modtek.ModTek;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.model.geom.builders.CubeListBuilder;
import net.minecraft.client.model.geom.builders.LayerDefinition;
import net.minecraft.client.model.geom.builders.MeshDefinition;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.api.distmarker.OnlyIn;

/**
 * Corpo robotico desenhado osso a osso (androides, corpo sintetico do jogador e braco em 1a pessoa usam o mesmo).
 * A pose ja deve estar no osso (translateAndRotate do modelo de jogador: y para baixo, frente = -z).
 */
@OnlyIn(Dist.CLIENT)
public final class AndroidModel {
    private static final ResourceLocation TEX = ModTek.id("textures/entity/android.png");
    private static final int STEEL = 0xA9B2BC;
    private static final ModelPart[] PARTS = bake(false), MIRRORED = bake(true);

    /** Cores do corpo; {@code style}: 1 tatico, 2 esguio, 3 furtivo. */
    public record Look(int body, int trim, int primary, int accent, int style) {}

    private AndroidModel() {}

    private static ModelPart[] bake(boolean mirror) {
        ModelPart[] out = new ModelPart[AndroidParts.ALL.length];
        for (int i = 0; i < out.length; i++) {
            AndroidParts.Part p = AndroidParts.ALL[i];
            MeshDefinition mesh = new MeshDefinition();
            mesh.getRoot().addOrReplaceChild("p", CubeListBuilder.create().texOffs(p.u(), p.v()).mirror(mirror)
                    .addBox(mirror ? -p.x() - p.w() : p.x(), p.y(), p.z(), p.w(), p.h(), p.d()), PartPose.ZERO);
            out[i] = LayerDefinition.create(mesh, AndroidParts.TEX_W, AndroidParts.TEX_H).bakeRoot();
        }
        return out;
    }

    public static VertexConsumer buffer(MultiBufferSource buf) {
        return buf.getBuffer(RenderType.entityCutoutNoCull(TEX));
    }

    /** @param bone head, body, pack, arm, pauldron ou leg; {@code left} espelha o lado direito. */
    public static void bone(PoseStack ps, MultiBufferSource buf, String bone, boolean left, Look k, int light) {
        VertexConsumer vc = buffer(buf);
        ps.pushPose();
        ps.scale(0.5f, 0.5f, 0.5f);                                    // as caixas estao em meio pixel
        for (int i = 0; i < PARTS.length; i++) {
            AndroidParts.Part p = AndroidParts.ALL[i];
            if (!p.bone().equals(bone) || p.style() >= 0 && p.style() != k.style()) continue;
            boolean glow = p.tint() == 'P' || p.tint() == 'A';
            int rgb = switch (p.tint()) {
                case 'B' -> lift(k.body(), 122);
                case 'T' -> lift(k.trim(), 176);
                case 'P' -> k.primary();
                case 'A' -> k.accent();
                default -> STEEL;
            };
            (left ? MIRRORED : PARTS)[i].render(ps, vc, glow ? LightTexture.FULL_BRIGHT : light, OverlayTexture.NO_OVERLAY,
                    (rgb >> 16 & 255) / 255f, (rgb >> 8 & 255) / 255f, (rgb & 255) / 255f, 1f);
        }
        ps.popPose();
    }

    /** Cor escolhida muito escura vira mancha preta: garante um minimo (acabamento mais claro que o corpo) para o desenho aparecer. */
    private static int lift(int rgb, int floor) {
        int r = rgb >> 16 & 255, g = rgb >> 8 & 255, b = rgb & 255, max = Math.max(r, Math.max(g, b));
        if (max >= floor) return rgb;
        int add = floor - max;
        return r + add << 16 | g + add << 8 | b + add;
    }
}
