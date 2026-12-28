package com.modtek.core;

import com.modtek.ModTek;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundEvent;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.ForgeRegistries;
import net.minecraftforge.registries.RegistryObject;

import java.util.HashMap;
import java.util.Map;

/**
 * Sons das maquinas (gerados por tools/sons/gerar_sons.py; ids "maquina.nome" = sounds.json).
 * Cada maquina pode ter: loop (trabalhando), start, stop e extras (done, pulse, collision, strike).
 */
public final class ModSounds {
    public static final DeferredRegister<SoundEvent> SOUNDS = DeferredRegister.create(ForgeRegistries.SOUND_EVENTS, ModTek.MOD_ID);
    private static final Map<String, RegistryObject<SoundEvent>> BY_ID = new HashMap<>();

    private static final String[] IDS = {
            "induction_furnace.loop", "induction_furnace.start", "induction_furnace.stop", "induction_furnace.done",
            "crystallizer.loop", "crystallizer.start", "crystallizer.stop", "crystallizer.pulse",
            "supercritical.loop", "supercritical.start", "supercritical.stop",
            "arc_reactor.loop", "arc_reactor.start", "arc_reactor.stop",
            "electrochem.loop", "electrochem.start", "electrochem.stop",
            "accelerator.loop", "accelerator.start", "accelerator.stop", "accelerator.collision",
            "peltier.loop", "wind_turbine.loop", "piezo_generator.strike", "cnc_lathe.loop", "arc_cutter.loop",
            "surgery.loop", "surgery.start", "surgery.done", "surgery.fail",
            "photonic.weave", "photon_prism.loop", "resonant_hammer.loop",
            "mechanical_arm.loop", "mechanical_arm.grab", "mechanical_arm.drop", "mechanical_drill.loop", "mechanical_saw.loop",
            "mechanical_harvester.loop", "laser_quarry.loop", "laser_quarry.hit", "matter_synthesizer.loop", "matter_synthesizer.done",
            "leaching_vat.loop", "leaching_vat.done", "acid_recycler.loop", "cryo_plant.loop", "drone.hover",
            "build.place", "shaping.done",
    };

    static {
        java.util.Set<String> ids = new java.util.LinkedHashSet<>(java.util.Arrays.asList(IDS));
        // todo evento do sounds.json (gerado por tools/sons/gerar_sons.py) e registrado: som novo nao precisa mexer aqui
        try (var in = ModSounds.class.getResourceAsStream("/assets/modtek/sounds.json")) {
            if (in != null) ids.addAll(com.google.gson.JsonParser.parseReader(
                    new java.io.InputStreamReader(in, java.nio.charset.StandardCharsets.UTF_8)).getAsJsonObject().keySet());
        } catch (Exception e) {
            ModTek.LOGGER.warn("sounds.json nao lido: {}", e.toString());
        }
        for (String id : ids) {
            BY_ID.put(id, SOUNDS.register(id, () -> SoundEvent.createVariableRangeEvent(new ResourceLocation(ModTek.MOD_ID, id))));
        }
    }

    private ModSounds() {}

    /** Som pelo id "maquina.nome", ou null se a maquina nao tiver esse som. */
    public static SoundEvent get(String id) {
        RegistryObject<SoundEvent> r = BY_ID.get(id);
        return r == null ? null : r.get();
    }

    /** Toca no servidor, para todos por perto; id desconhecido nao faz nada. */
    public static void play(net.minecraft.world.level.Level level, net.minecraft.core.BlockPos at, String id, float volume, float pitch) {
        SoundEvent s = get(id);
        if (s != null) level.playSound(null, at, s, net.minecraft.sounds.SoundSource.BLOCKS, volume, pitch);
    }

    public static void register(IEventBus bus) {
        SOUNDS.register(bus);
    }
}
