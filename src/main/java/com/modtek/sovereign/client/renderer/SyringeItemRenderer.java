package com.modtek.sovereign.client.renderer;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.modtek.ModTek;
import com.modtek.sovereign.client.SyringeFx;
import com.modtek.sovereign.client.fx.SyringeShape;
import com.modtek.sovereign.client.fx.WeaponShapes;
import com.modtek.sovereign.item.InjectionItem;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.BlockEntityWithoutLevelRenderer;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import org.joml.Matrix3f;
import org.joml.Matrix4f;
import org.joml.Vector3f;

/** A seringa em três dimensões na mão, no inventário, no chão e na moldura. */
public final class SyringeItemRenderer extends BlockEntityWithoutLevelRenderer {
    private static final ResourceLocation WHITE =
            new ResourceLocation(ModTek.MOD_ID, "textures/armor/sovereign_liquid.png");
    private static SyringeItemRenderer instance;

    private SyringeItemRenderer() {
        super(Minecraft.getInstance().getBlockEntityRenderDispatcher(), Minecraft.getInstance().getEntityModels());
    }

    public static SyringeItemRenderer instance() {
        if (instance == null) {
            instance = new SyringeItemRenderer();
        }
        return instance;
    }

    @Override
    public void renderByItem(ItemStack stack, ItemDisplayContext context, PoseStack pose, MultiBufferSource buffers,
                             int packedLight, int packedOverlay) {
        boolean thirdPerson = context == ItemDisplayContext.THIRD_PERSON_LEFT_HAND
                || context == ItemDisplayContext.THIRD_PERSON_RIGHT_HAND;
        // Durante a aplicação a seringa é desenhada pela própria animação
        if (thirdPerson && SyringeFx.hidesHeldItem() || !(stack.getItem() instanceof InjectionItem injection)) {
            return;
        }
        Minecraft mc = Minecraft.getInstance();
        float time = mc.level == null ? 0.0F : mc.level.getGameTime() % 24000L + mc.getFrameTime();
        pose.pushPose();
        pose.translate(0.5F, 0.5F, 0.5F);
        float size = 1.1F / 16.0F;
        pose.scale(size, size, size);
        pose.translate(0.0F, -SyringeShape.LENGTH / 2.0F, 0.0F);
        Matrix4f matrix = pose.last().pose();
        Matrix3f normals = pose.last().normal();
        VertexConsumer buffer = buffers.getBuffer(SolidLayer.of(WHITE));
        Vector3f n = new Vector3f();
        SyringeShape.build(0.0F, time, (role, molten, p, normal) -> {
            int light = role == WeaponShapes.GLOW ? LightTexture.FULL_BRIGHT : packedLight;
            int[] colors = new int[4];
            for (int i = 0; i < 4; i++) {
                n.set(normal[i * 3], normal[i * 3 + 1], normal[i * 3 + 2]).mul(normals).normalize();
                colors[i] = SyringeShape.color(role, injection.warrior(), n.x, n.y, n.z, p[i * 3], p[i * 3 + 1], p[i * 3 + 2], time, 1.0F);
            }
            for (int i = 0; i < 4; i++) {
                put(buffer, matrix, p, i, colors[i], light);
            }
        });
        pose.popPose();
    }

    private static void put(VertexConsumer buffer, Matrix4f matrix, float[] p, int i, int color, int light) {
        buffer.vertex(matrix, p[i * 3], p[i * 3 + 1], p[i * 3 + 2])
                .color((color >> 16) & 0xFF, (color >> 8) & 0xFF, color & 0xFF, 255)
                .uv(0.5F, 0.5F)
                .uv2(light)
                .endVertex();
    }
}
