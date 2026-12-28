package com.modtek.powers.client;

import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.Level;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.api.distmarker.OnlyIn;

/** Luz Solida aparecendo (hexagonos nas faces) e se desfazendo (estilhacos saindo); so perto do jogador. */
@OnlyIn(Dist.CLIENT)
public final class SolidLightFx {
    private SolidLightFx() {}

    public static void burst(Level level, BlockPos pos, boolean appear) {
        var pl = Minecraft.getInstance().player;
        if (pl == null || pl.blockPosition().distSqr(pos) > 24 * 24) return;
        var r = level.random;
        for (int k = 0; k < (appear ? 6 : 10); k++) {
            Direction d = Direction.getRandom(r);
            double x = pos.getX() + .5 + d.getStepX() * .51 + (d.getStepX() == 0 ? (r.nextDouble() - .5) * .9 : 0);
            double y = pos.getY() + .5 + d.getStepY() * .51 + (d.getStepY() == 0 ? (r.nextDouble() - .5) * .9 : 0);
            double z = pos.getZ() + .5 + d.getStepZ() * .51 + (d.getStepZ() == 0 ? (r.nextDouble() - .5) * .9 : 0);
            if (appear) level.addParticle(com.modtek.core.ModParticles.HOLO_HEX.get(), x, y, z, 0, 0, 0);
            else level.addParticle(com.modtek.core.ModParticles.HOLO_SHARD.get(), x, y, z, d.getStepX() * .06, d.getStepY() * .06 + .02, d.getStepZ() * .06);
        }
    }
}
