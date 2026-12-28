package com.modtek.core.client;

import com.modtek.ModTek;
import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.util.Mth;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.ViewportEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

/** Tremor de tela curto perto de eventos fortes (colisao do Acelerador). Cai com a distancia; some em ~1 s. */
@Mod.EventBusSubscriber(modid = ModTek.MOD_ID, value = Dist.CLIENT)
public final class CameraShake {
    private static float strength;
    private static long until;

    private CameraShake() {}

    /** @param power 0..1 no centro; ate {@code radius} blocos ainda treme. */
    public static void kick(BlockPos at, float power, float radius) {
        var pl = Minecraft.getInstance().player;
        if (pl == null || pl.level() == null) return;
        double d = Math.sqrt(pl.blockPosition().distSqr(at));
        if (d > radius) return;
        strength = Math.max(strength, power * (float) (1 - d / radius));
        until = pl.level().getGameTime() + 20;
    }

    @SubscribeEvent
    public static void angles(ViewportEvent.ComputeCameraAngles e) {
        var mc = Minecraft.getInstance();
        if (strength <= 0 || mc.level == null) return;
        float left = (until - mc.level.getGameTime() - (float) e.getPartialTick()) / 20f;
        if (left <= 0) {
            strength = 0;
            return;
        }
        float t = (mc.level.getGameTime() + (float) e.getPartialTick());
        float a = strength * left * 1.6f;                                    // graus
        e.setPitch(e.getPitch() + Mth.sin(t * 2.3f) * a);
        e.setYaw(e.getYaw() + Mth.sin(t * 1.7f + 1f) * a * 0.7f);
        e.setRoll(e.getRoll() + Mth.sin(t * 3.1f) * a * 0.4f);
    }
}
