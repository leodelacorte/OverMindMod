package com.modtek.core.client;

import com.modtek.core.ModSounds;
import net.minecraft.client.Minecraft;
import net.minecraft.client.resources.sounds.AbstractTickableSoundInstance;
import net.minecraft.client.resources.sounds.SoundInstance;
import net.minecraft.core.BlockPos;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.api.distmarker.OnlyIn;

import java.util.HashMap;
import java.util.Map;

/**
 * Sons das maquinas no cliente. Chamar {@link #tick} todo tick do cliente com a intensidade (0..1):
 * mantem um loop que segue a maquina (volume e tom acompanham a intensidade, com suavizacao) e toca
 * "start"/"stop" quando ela liga/desliga. {@link #once} toca um efeito avulso (done, pulse, strike...).
 * Tudo so no cliente: as maquinas chamam a partir do clientTick.
 */
@OnlyIn(Dist.CLIENT)
public final class MachineSounds {
    private static final float ON = 0.08f, OFF = 0.03f;
    private static final Map<BlockPos, Loop> LOOPS = new HashMap<>();
    private static final Map<BlockPos, Boolean> ACTIVE = new HashMap<>();
    /** Camada por baixo do loop (area 8): engrenagens nas mecanicas, zumbido eletrico nas eletricas. */
    private static final Map<BlockPos, Loop> LAYERS = new HashMap<>();
    private static final Map<String, String> LAYER_OF = new HashMap<>();
    /** Multiblocos grandes: os sons avulsos voltam em eco (duas reflexoes mais baixas e atrasadas). */
    private static final java.util.Set<String> ECHO = java.util.Set.of("crystallizer", "supercritical", "arc_reactor",
            "electrochem", "accelerator", "surgery");

    static {
        for (String m : new String[]{"mechanical_drill", "mechanical_saw", "mechanical_harvester", "mechanical_arm", "cnc_lathe",
                "resonant_hammer", "leaching_vat", "supercritical", "auto_assembler", "farm_station", "mega_press", "mega_crusher"}) LAYER_OF.put(m, "machine.gears");
        for (String m : new String[]{"laser_quarry", "matter_synthesizer", "acid_recycler", "cryo_plant", "induction_furnace",
                "arc_cutter", "crystallizer", "arc_reactor", "electrochem", "accelerator", "surgery", "photon_prism", "peltier"})
            LAYER_OF.put(m, "machine.hum");
    }

    private MachineSounds() {}

    /**
     * @param machine  prefixo do som ("induction_furnace" -> induction_furnace.loop/start/stop)
     * @param at       de onde o som sai (centro da maquina)
     * @param volume   volume maximo do loop
     * @param pitchLo  tom com intensidade baixa; pitchHi com intensidade 1
     */
    public static void tick(BlockEntity be, String machine, BlockPos at, float intensity,
                            float volume, float pitchLo, float pitchHi) {
        tick(be, machine, at, intensity, volume, pitchLo, pitchHi, machine + ".loop");
    }

    /** Igual, com o id do som continuo dado (ex.: "security_camera.servo"). */
    public static void tick(BlockEntity be, String machine, BlockPos at, float intensity,
                            float volume, float pitchLo, float pitchHi, String loopId) {
        Level level = be.getLevel();
        if (level == null || !level.isClientSide) return;
        BlockPos key = be.getBlockPos().immutable();
        boolean was = ACTIVE.getOrDefault(key, false);
        boolean on = was ? intensity > OFF : intensity > ON;
        if (on != was) {
            ACTIVE.put(key, on);
            once(level, at, machine + (on ? ".start" : ".stop"), volume, 1f);
        }
        Loop loop = LOOPS.get(key);
        if (loop != null && (loop.isStopped() || loop.be != be)) {
            LOOPS.remove(key);
            loop = null;
        }
        if (on && loop == null) {
            SoundEvent ev = ModSounds.get(loopId);
            if (ev == null) return;
            loop = new Loop(ev, be, at, volume, pitchLo, pitchHi);
            LOOPS.put(key, loop);
            Minecraft.getInstance().getSoundManager().play(loop);
        }
        if (loop != null) {
            loop.target = on ? Mth.clamp(intensity, 0f, 1f) : 0f;
            loop.pHi = pitchHi;                                   // o tom alto acompanha modulos/Overclock em tempo real
        }
        String layerId = LAYER_OF.get(machine);
        if (layerId == null) return;
        Loop layer = LAYERS.get(key);
        if (layer != null && (layer.isStopped() || layer.be != be)) {
            LAYERS.remove(key);
            layer = null;
        }
        var pl = Minecraft.getInstance().player;
        boolean close = pl != null && pl.blockPosition().distSqr(at) < 16 * 16;    // camada so de perto: poupa canais de som
        if (layer != null && !close) {
            layer.target = 0f;
            return;
        }
        if (on && layer == null && close) {
            SoundEvent ev = ModSounds.get(layerId);
            if (ev == null) return;
            layer = new Loop(ev, be, at, volume * 0.45f, 0.8f, 1.1f);
            layer.base = pitchHi;
            LAYERS.put(key, layer);
            Minecraft.getInstance().getSoundManager().play(layer);
        }
        if (layer != null) {
            layer.target = on ? Mth.clamp(intensity, 0f, 1f) : 0f;
            layer.pHi = 1.1f * pitchHi / Math.max(0.01f, layer.base);   // sobe na mesma proporcao do loop principal
        }
    }

    /** Bipe de maquina parada com problema, so se o jogador estiver a ate 10 blocos. */
    public static void alarm(Level level, BlockPos at) {
        var pl = Minecraft.getInstance().player;
        if (pl != null && pl.blockPosition().distSqr(at) < 10 * 10) once(level, at, "machine.alarm", 0.35f, 1f);
    }

    /** Efeito avulso posicionado (sem loop). */
    public static void once(Level level, BlockPos at, String id, float volume, float pitch) {
        SoundEvent ev = ModSounds.get(id);
        if (ev == null || level == null) return;
        level.playLocalSound(at.getX() + .5, at.getY() + .5, at.getZ() + .5, ev, SoundSource.BLOCKS, volume, pitch, false);
        int dot = id.indexOf('.');
        if (dot > 0 && ECHO.contains(id.substring(0, dot))) {               // eco: a "sala" da maquina grande responde
            var sm = Minecraft.getInstance().getSoundManager();
            var rnd = SoundInstance.createUnseededRandom();
            sm.playDelayed(new net.minecraft.client.resources.sounds.SimpleSoundInstance(ev, SoundSource.BLOCKS, volume * 0.38f, pitch * 0.985f,
                    rnd, at.getX() + .5 + 2, at.getY() + 1.5, at.getZ() + .5), 5);
            sm.playDelayed(new net.minecraft.client.resources.sounds.SimpleSoundInstance(ev, SoundSource.BLOCKS, volume * 0.16f, pitch * 0.97f,
                    rnd, at.getX() + .5 - 2, at.getY() + 1.5, at.getZ() + .5 + 1), 12);
        }
    }

    /** Loop que segue a maquina; some sozinho quando ela para, quebra ou sai de alcance. */
    private static final class Loop extends AbstractTickableSoundInstance {
        final BlockEntity be;
        final float maxVol, pLo;
        float pHi, base = 1f;
        float target = 0f, cur = 0f;

        Loop(SoundEvent ev, BlockEntity be, BlockPos at, float maxVol, float pLo, float pHi) {
            super(ev, SoundSource.BLOCKS, SoundInstance.createUnseededRandom());
            this.be = be;
            this.maxVol = maxVol;
            this.pLo = pLo;
            this.pHi = pHi;
            this.looping = true;
            this.delay = 0;
            this.x = at.getX() + .5;
            this.y = at.getY() + .5;
            this.z = at.getZ() + .5;
            this.volume = 0.01f;
            this.pitch = pLo;
            this.attenuation = Attenuation.LINEAR;
        }

        @Override
        public boolean canStartSilent() {
            return true;
        }

        @Override
        public void tick() {
            if (be.isRemoved() || be.getLevel() != Minecraft.getInstance().level) {
                stop();
                return;
            }
            cur += (target - cur) * 0.08f;                     // suaviza: sobe e desce sem degrau
            if (target == 0f && cur < 0.01f) {
                stop();
                return;
            }
            volume = Math.max(0.01f, maxVol * (0.25f + 0.75f * cur));
            pitch = Mth.lerp(cur, pLo, pHi);
        }
    }
}
