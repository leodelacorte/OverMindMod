package com.modtek.core.client;

import com.modtek.core.logistics.ConveyorBlock;
import com.modtek.core.logistics.ConveyorBlockEntity;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.util.Mth;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.api.distmarker.OnlyIn;

/** Itens andando na lona: blocos em pe, o resto deitado; pilhas grandes viram um montinho de ate 3. */
@OnlyIn(Dist.CLIENT)
public final class ConveyorRenderer implements BlockEntityRenderer<ConveyorBlockEntity> {
    @Override
    public void render(ConveyorBlockEntity be, float pt, PoseStack ps, MultiBufferSource buf, int light, int overlay) {
        com.modtek.core.logistics.LogisticsBlockEntity part = be instanceof com.modtek.core.logistics.LogisticsBlockEntity l ? l : null;
        if (part != null) tool(part, pt, ps, buf, light, overlay);
        if (be.loads().isEmpty()) return;
        int climb = part == null ? 0 : part.climb(), span = part == null ? 0 : part.span();
        var items = Minecraft.getInstance().getItemRenderer();
        ps.pushPose();
        Fx.face(ps, be.getBlockState().getValue(ConveyorBlock.FACING));                   // agora a lona anda para z menor
        for (ConveyorBlockEntity.Load a : be.loads()) {
            ItemStack s = a.stack;
            var model = items.getModel(s, be.getLevel(), null, 0);
            int n = s.getCount() >= 32 ? 3 : s.getCount() >= 8 ? 2 : 1;
            for (int k = 0; k < n; k++) {
                ps.pushPose();
                float x = .5f + Mth.lerp(pt, a.prevSide, a.side) + (k == 1 ? .07f : k == 2 ? -.06f : 0);
                float t = Mth.lerp(pt, a.prev, a.pos);
                if (climb != 0) ps.translate(.5f, ConveyorBlock.TOP + climb * t, .5f);                    // no elevador anda para cima ou para baixo
                else if (span > 0) ps.translate(x, ConveyorBlock.TOP + .75f * Mth.sin((float) Math.PI * t), 1 - t * span);     // por cima da ponte
                else ps.translate(x, ConveyorBlock.TOP, 1 - t);
                if (model.isGui3d()) {
                    ps.translate(0, .125f + k * .2f, 0);
                    ps.mulPose(Axis.YP.rotationDegrees(k * 25));
                    ps.scale(.5f, .5f, .5f);
                } else {
                    ps.translate(0, .02f + k * .032f, 0);
                    ps.mulPose(Axis.YP.rotationDegrees(k * 25));
                    ps.mulPose(Axis.XP.rotationDegrees(90));
                    ps.scale(.45f, .45f, .45f);
                }
                items.renderStatic(s, ItemDisplayContext.FIXED, light, overlay, ps, buf, be.getLevel(), 0);
                ps.popPose();
            }
        }
        ps.popPose();
    }

    /** O martelo ou a serra, e o item parado embaixo. */
    private void tool(com.modtek.core.logistics.LogisticsBlockEntity be, float pt, PoseStack ps, MultiBufferSource buf, int light, int overlay) {
        var piece = be.piece();
        if (piece == com.modtek.core.logistics.LogisticsPiece.BENCH) {
            bench(be, pt, ps, buf, light, overlay);
            return;
        }
        boolean press = piece == com.modtek.core.logistics.LogisticsPiece.PRESS;
        if (!press && piece != com.modtek.core.logistics.LogisticsPiece.SAW) return;
        float time = be.getLevel().getGameTime() + pt;
        float drop = !be.busy() ? 0 : press ? .25f * (float) Math.abs(Math.sin(time * .16f)) : .2f;
        ps.pushPose();
        Fx.face(ps, be.getBlockState().getValue(ConveyorBlock.FACING));
        ps.translate(0, -drop, 0);
        if (!press && be.busy()) {                                                                    // a lamina gira
            ps.translate(.5f, 12.5f / 16f, .5f);
            ps.mulPose(Axis.XP.rotationDegrees(time * 40 % 360));
            ps.translate(-.5f, -12.5f / 16f, -.5f);
        }
        Fx.part(ps, buf, be.getBlockState(), press ? "belt_press_head" : "belt_saw_blade", light, overlay);
        ps.popPose();
        ItemStack s = be.shownHeld();
        if (s.isEmpty()) return;
        ps.pushPose();
        ps.translate(.5f, ConveyorBlock.TOP + .03f, .5f);
        ps.mulPose(Axis.XP.rotationDegrees(90));
        ps.scale(.45f, .45f, .45f);
        Minecraft.getInstance().getItemRenderer().renderStatic(s, ItemDisplayContext.FIXED, light, overlay, ps, buf, be.getLevel(), 0);
        ps.popPose();
    }

    /** Os drones esperam nos cantos e, trabalhando, voam em volta da peca. */
    private void bench(com.modtek.core.logistics.LogisticsBlockEntity be, float pt, PoseStack ps, MultiBufferSource buf, int light, int overlay) {
        float time = be.getLevel().getGameTime() + pt;
        for (int i = 0; i < be.drones(); i++) {
            double a = Math.PI * 2 * i / be.drones() + Math.PI / 4 + (be.busy() ? time * .12 : 0);
            double r = be.busy() ? .3 + .08 * Math.sin(time * .3 + i * 2) : .55;
            double y = (be.busy() ? .72 : 1.05) + .05 * Math.sin(time * .2 + i);
            ps.pushPose();
            ps.translate(.5 + Math.cos(a) * r, y, .5 + Math.sin(a) * r);
            ps.mulPose(Axis.YP.rotationDegrees((float) -Math.toDegrees(a)));
            ps.translate(-.5, -.5, -.5);
            Fx.part(ps, buf, be.getBlockState(), "assembly_drone_fly", light, overlay);
            ps.popPose();
        }
        ItemStack s = be.shownHeld();
        if (s.isEmpty()) return;
        ps.pushPose();
        ps.translate(.5f, ConveyorBlock.TOP + .03f, .5f);
        ps.mulPose(Axis.XP.rotationDegrees(90));
        ps.scale(.45f, .45f, .45f);
        Minecraft.getInstance().getItemRenderer().renderStatic(s, ItemDisplayContext.FIXED, light, overlay, ps, buf, be.getLevel(), 0);
        ps.popPose();
    }

    @Override
    public boolean shouldRenderOffScreen(ConveyorBlockEntity be) {
        return be instanceof com.modtek.core.logistics.LogisticsBlockEntity;
    }
}
