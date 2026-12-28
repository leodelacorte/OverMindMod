package com.modtek.surgery.client;

import com.modtek.core.client.Fx;
import com.modtek.surgery.CryoChamberBlock;
import com.modtek.surgery.CryoChamberBlockEntity;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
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
 * Capsula criogenica (tools/beleza/gerar_fase1.py): a tampa de vidro abre quando ela esta vazia e alguem chega perto,
 * e fica fechada, com luz de gelo, quando guarda um corpo.
 */
@OnlyIn(Dist.CLIENT)
public class CryoChamberRenderer implements BlockEntityRenderer<CryoChamberBlockEntity> {
    private static final int ICE = 0xA8DEF0;
    /** Abertura da tampa (0..1) e o ultimo instante. */
    private static final Map<CryoChamberBlockEntity, float[]> LID = new WeakHashMap<>();
    private final Font font;

    public CryoChamberRenderer(BlockEntityRendererProvider.Context ctx) {
        this.font = ctx.getFont();
    }

    @Override
    public void render(CryoChamberBlockEntity be, float pt, PoseStack ps, MultiBufferSource buf, int light, int ov) {
        if (be.getLevel() == null) return;
        BlockState st = be.getBlockState();
        float t = be.getLevel().getGameTime() + pt;
        var pl = Minecraft.getInstance().player;
        boolean open = !be.hasBody() && pl != null && pl.distanceToSqr(be.getBlockPos().getCenter()) < 4 * 4;
        float[] a = LID.computeIfAbsent(be, k -> new float[]{0f, t});
        float dt = Mth.clamp(t - a[1], 0f, 5f);
        a[1] = t;
        a[0] = Mth.clamp(a[0] + (open ? 0.05f : -0.05f) * dt, 0f, 1f);
        float k = a[0] * a[0] * (3 - 2 * a[0]);

        ps.pushPose();
        Fx.face(ps, st.getValue(CryoChamberBlock.FACING));
        if (be.hasBody()) {
            ps.pushPose();                                                            // o corpo do dono, com a skin dele
            ps.translate(0, 8.9f / 16f, .5f);
            com.modtek.robotics.client.BodyDraw.layDown(ps, .78f);
            com.modtek.robotics.client.BodyDraw.owner(ps, buf, be.storedOwner(), com.modtek.robotics.client.BodyDraw.Pose.LYING, light);
            ps.popPose();
            if (Fx.near(be.getBlockPos(), 24)) Fx.glow(ps, buf, 0f, 12f / 16f, 0.5f, 0.7f, ICE, 0.35f + 0.1f * Mth.sin(t * 0.06f));
        }
        Fx.spin(ps, Axis.XP, 62f * k, 0, 8.3f, 15.3f);                               // dobradica no lado de tras
        Fx.part(ps, buf, st, "cryo_chamber_tampa", light, ov);
        Fx.part(ps, buf, st, "cryo_chamber_vidro", light, ov, 0xFFFFFF, 1f, RenderType.translucent());
        ps.popPose();

        String name = be.storedName();
        if (!be.hasBody() || name == null || name.isEmpty() || SurgeryScenes.running()) return;
        String label = "ESTASE: " + name;                                            // placa flutuante, para os outros jogadores
        ps.pushPose();
        var mid = com.modtek.surgery.BodyBedBlock.area(st, be.getBlockPos()).getCenter().subtract(net.minecraft.world.phys.Vec3.atLowerCornerOf(be.getBlockPos()));
        ps.translate(mid.x, 1.35 + Mth.sin(t * 0.08f) * 0.02f, mid.z);
        ps.mulPose(Minecraft.getInstance().getEntityRenderDispatcher().cameraOrientation());
        ps.scale(-0.018f, -0.018f, 0.018f);
        font.drawInBatch(label, -font.width(label) * 0.5f, 0f, 0xFF9EE8FF, false, ps.last().pose(), buf, Font.DisplayMode.NORMAL, 0x66001A2E, 0xF000F0);
        ps.popPose();
    }
}
