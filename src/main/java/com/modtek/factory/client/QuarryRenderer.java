package com.modtek.factory.client;

import com.modtek.factory.QuarryBlockEntity;
import com.modtek.hardware.client.HwPaint;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.core.BlockPos;
import net.minecraft.util.Mth;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;

/** O portico da pedreira: quatro postes, trilhos, a ponte que anda, o carrinho e a broca descendo ate o bloco. */
public class QuarryRenderer implements BlockEntityRenderer<QuarryBlockEntity> {
    private static final int STEEL = 0x8A95AC, DARK = 0x333A4A, ORANGE = 0xF08A1C, CHROME = 0xD8DEE8;

    @Override
    public void render(QuarryBlockEntity be, float partial, PoseStack pose, MultiBufferSource buf, int light, int overlay) {
        BlockPos o = be.getBlockPos();
        var f = be.getBlockState().getValue(BlockStateProperties.HORIZONTAL_FACING);
        int n = be.size();
        BlockPos a = o.relative(f).relative(f.getClockWise(), -n / 2), b = o.relative(f, n).relative(f.getClockWise(), n / 2);
        double x0 = (Math.min(a.getX(), b.getX()) - o.getX()) * 16, x1 = (Math.max(a.getX(), b.getX()) - o.getX() + 1) * 16;
        double z0 = (Math.min(a.getZ(), b.getZ()) - o.getZ()) * 16, z1 = (Math.max(a.getZ(), b.getZ()) - o.getZ() + 1) * 16;
        var state = be.getBlockState();
        float spun = be.working() ? (be.getLevel().getGameTime() % 24000) + partial : 0;
        pose.pushPose();
        com.modtek.core.client.Fx.face(pose, f);
        Moving.part(pose, buf, state, "fab_tambor", light, overlay, 8, 7, 3.5f, 0, com.mojang.math.Axis.XP, spun * 12, 1);
        Moving.part(pose, buf, state, "fab_engrenagem", light, overlay, 15.6f, 7, 11.5f, 90, com.mojang.math.Axis.ZP, spun * 6, .9f);
        Moving.part(pose, buf, state, "fab_engrenagem", light, overlay, .4f, 7, 11.5f, 90, com.mojang.math.Axis.ZP, -spun * 6, .9f);
        pose.popPose();
        HwPaint g = new HwPaint(pose, buf, light);
        double top = 40;
        // em coordenadas do pincel, v = -z
        for (double x : new double[]{x0, x1}) for (double z : new double[]{z0, z1}) {
            g.at(x, 0, -z, 3, top, 3, DARK);
            g.at(x, 0, -z, 5, 2, 5, STEEL);
            g.light(x, top, -z, 2, 2, 2, be.working() ? 0x60FF80 : be.finished() ? 0x35D6F0 : 0xFF4040);
        }
        g.box(x0, top - 3, -z0 - 1.5, x1, top - 1, -z0 + 1.5, ORANGE);
        g.box(x0, top - 3, -z1 - 1.5, x1, top - 1, -z1 + 1.5, ORANGE);
        g.box(x0 - 1.5, top - 3, -z1, x0 + 1.5, top - 1, -z0, ORANGE);
        g.box(x1 - 1.5, top - 3, -z1, x1 + 1.5, top - 1, -z0, ORANGE);
        BlockPos t = be.target();
        double tx = (t.getX() - o.getX()) * 16 + 8, ty = (t.getY() - o.getY()) * 16 + 16, tz = (t.getZ() - o.getZ()) * 16 + 8;
        if (Double.isNaN(be.headX)) {
            be.headX = tx;
            be.headY = ty;
            be.headZ = tz;
        }
        double k = Math.min(1, Minecraft.getInstance().getDeltaFrameTime() * .35);
        be.headX = Mth.lerp(k, be.headX, tx);
        be.headY = Mth.lerp(k, be.headY, ty);
        be.headZ = Mth.lerp(k, be.headZ, tz);
        double x = be.headX, z = be.headZ, y = Math.min(be.headY, top - 14);
        g.box(x0, top - 1, -z - 2, x1, top + 1.5, -z + 2, STEEL);                          // a ponte
        g.at(x, top + 1.5, -z, 8, 4, 8, ORANGE);                                          // o carrinho
        g.at(x, top + 5.5, -z, 5, 1.5, 5, DARK);
        g.at(x, y + 8, -z, 2, top - y - 8, 2, CHROME);                                    // o eixo
        double spin = be.working() ? (be.getLevel().getGameTime() + partial) * 40 : 0;
        g.turn(x, 0, -z, spin, () -> {
            g.at(x, y + 5, -z, 7, 3, 7, DARK);
            g.at(x, y + 3, -z, 5, 2, 5, STEEL);
            g.at(x, y + 1.5, -z, 3, 1.5, 3, CHROME);
            g.at(x, y, -z, 1.2, 1.5, 1.2, CHROME);
            g.at(x + 3.8, y + 5, -z, 1, 3, 1.4, ORANGE);
            g.at(x - 3.8, y + 5, -z, 1, 3, 1.4, ORANGE);
        });
    }

    @Override
    public boolean shouldRenderOffScreen(QuarryBlockEntity be) { return true; }

    @Override
    public int getViewDistance() { return 96; }
}
