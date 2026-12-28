package com.modtek.surgery.client;

import com.modtek.ModTek;
import com.modtek.robotics.AiAndroidEntity;
import com.modtek.robotics.client.RobotSkin;
import com.modtek.sovereign.client.WeaponClient;
import com.modtek.sovereign.energy.MetalReserve;
import net.minecraft.client.Minecraft;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

import java.util.HashMap;
import java.util.Map;

/** O que o corpo robotico mostra agora: vida, bateria, arma, voo e metal gasto viram {@link RobotSkin.State}. */
@Mod.EventBusSubscriber(modid = ModTek.MOD_ID, value = Dist.CLIENT)
public final class RobotLook {
    /** {ultima reserva de metal, brilho das veias} por jogador a vista. */
    private static final Map<Integer, float[]> METAL = new HashMap<>();

    private RobotLook() {}

    private static int battery(Player p) { return p == Minecraft.getInstance().player ? RobotBodyClient.battery : RobotBodyClient.OTHERS.getOrDefault(p.getId(), 100); }

    /** Duas camadas: a skin de metal liquido cobre o robo, e some com o que for pior, a vida ou a reserva de metal. */
    private static int wear(LivingEntity e, float hp) {
        return com.modtek.surgery.SkinLayer.off(e) ? RobotSkin.BARE : Math.max(RobotSkin.wear(hp), RobotSkin.coat(MetalReserve.fraction(e)));
    }

    private static RobotSkin.State state(LivingEntity e, boolean weak, boolean busy, float metal, boolean open, boolean fly, float time) {
        float hp = e.getHealth() / Math.max(1f, e.getMaxHealth());
        return new RobotSkin.State(wear(e, hp), weak || hp <= .3f ? RobotSkin.RED : busy ? RobotSkin.YELLOW : RobotSkin.BLUE, metal, open, fly, weak, time, com.modtek.surgery.Rig.of(e));
    }

    public static RobotSkin.State of(Player p, float time) {
        float[] m = METAL.get(p.getId());
        boolean fly = p.isLocalPlayer() ? p.getAbilities().flying : !p.onGround() && PlayerBodyClientCache.isSynthetic(p.getUUID()) && com.modtek.sovereign.client.FlightVisuals.state(p).flying;
        return state(p, battery(p) <= 15, false, m == null ? 0 : m[1], WeaponClient.state(p).shown() != 0, fly, time);
    }

    public static RobotSkin.State of(AiAndroidEntity e, float time) { return state(e, e.energy() < e.maxEnergy() * .15f, e.busy(), 0, false, false, time); }

    @SubscribeEvent
    public static void onTick(TickEvent.ClientTickEvent ev) {
        Minecraft mc = Minecraft.getInstance();
        if (ev.phase != TickEvent.Phase.END || mc.isPaused()) return;
        if (mc.level == null) {
            METAL.clear();
            return;
        }
        for (var e : mc.level.entitiesForRendering()) {
            if (e instanceof Player p && PlayerBodyClientCache.isSynthetic(p.getUUID())) {
                float now = MetalReserve.fraction(p);
                float[] m = METAL.computeIfAbsent(p.getId(), k -> new float[]{now, 0});
                m[1] = now < m[0] - 1e-4f ? 1f : Math.max(0, m[1] - .025f);                    // gastou: acende, e apaga em 2 segundos
                m[0] = now;
                sparks(p, of(p, 0));
            } else if (e instanceof AiAndroidEntity a && a.isAlive() && !a.skinId().isEmpty()) sparks(a, of(a, 0));
        }
    }

    /** Bateria no fim ou corpo muito estragado: faiscas. */
    private static void sparks(LivingEntity e, RobotSkin.State s) {
        if (!s.weak() && e.getHealth() > e.getMaxHealth() * .4f || e.isInvisible() || e.getRandom().nextInt(s.weak() ? 14 : 30) != 0) return;
        if (e == Minecraft.getInstance().player && Minecraft.getInstance().options.getCameraType().isFirstPerson()) return;
        for (int i = 0; i < 4; i++) e.level().addParticle(ParticleTypes.ELECTRIC_SPARK, e.getRandomX(.6), e.getY() + e.getBbHeight() * (.45 + .5 * e.getRandom().nextFloat()), e.getRandomZ(.6),
                (e.getRandom().nextFloat() - .5) * .3, .1, (e.getRandom().nextFloat() - .5) * .3);
    }
}
