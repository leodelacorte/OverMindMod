package com.modtek.sovereign.client;

import com.modtek.ModTek;
import net.minecraft.client.Minecraft;
import net.minecraft.util.Mth;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.ViewportEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

/** Tremor curto da camera nas pancadas. Respeita a opcao "Efeitos de distorcao" do Minecraft. */
@Mod.EventBusSubscriber(modid = ModTek.MOD_ID, value = Dist.CLIENT)
public final class ClientVfxHandler {
    private static final float DEGREES = 0.16F;
    private static float strength;
    private static long start, end;

    private ClientVfxHandler() {}

    /** {@code intensity} 0..10 e {@code duration} em segundos; um tremor mais fraco nao corta um mais forte. */
    public static void triggerCameraShake(float intensity, float duration) {
        long now = System.currentTimeMillis();
        if (intensity <= 0 || now < end && intensity < strength * (end - now) / Math.max(1f, end - start)) return;
        strength = Math.min(10f, intensity);
        start = now;
        end = now + (long) (duration * 1000);
    }

    @SubscribeEvent
    public static void onCamera(ViewportEvent.ComputeCameraAngles event) {
        Minecraft mc = Minecraft.getInstance();
        long now = System.currentTimeMillis();
        if (now >= end || mc.isPaused()) return;
        float left = (end - now) / (float) (end - start), t = (now - start) * 0.06f;
        float k = strength * DEGREES * left * left * mc.options.screenEffectScale().get().floatValue();
        event.setYaw(event.getYaw() + Mth.sin(t * 1.7f) * k);
        event.setPitch(event.getPitch() + Mth.cos(t * 2.3f) * k);
        event.setRoll(event.getRoll() + Mth.sin(t * 1.1f) * k * 0.6f);
    }
}
