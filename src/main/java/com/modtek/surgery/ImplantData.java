package com.modtek.surgery;

import com.modtek.ModTek;
import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraftforge.common.capabilities.*;
import net.minecraftforge.common.util.INBTSerializable;
import net.minecraftforge.common.util.LazyOptional;
import net.minecraftforge.event.AttachCapabilitiesEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

import javax.annotation.Nonnull;
import javax.annotation.Nullable;
import java.util.EnumMap;
import java.util.EnumSet;
import java.util.Map;

/**
 * Capability dos chips implantados no jogador (Fase 4): quais estao instalados, quais estao pausados e a
 * calibracao de cada um (0-100, vem da precisao da cirurgia; pilares da Fase 5 escalam por ela).
 * Salva com o jogador, copia na morte ({@code ImplantEvents.onPlayerClone}) e sincroniza com o cliente.
 */
public final class ImplantData implements INBTSerializable<CompoundTag> {
    public static final Capability<ImplantData> CAP = CapabilityManager.get(new CapabilityToken<>() {});
    private static final ResourceLocation KEY = ModTek.id("implants");

    private final EnumSet<ImplantType> installed = EnumSet.noneOf(ImplantType.class);
    private final EnumSet<ImplantType> paused = EnumSet.noneOf(ImplantType.class);
    private final Map<ImplantType, Integer> calibration = new EnumMap<>(ImplantType.class);
    /** Fase 5: reserva de Sinal dos pilares (recarrega perto da rede publicada do Data-Center). */
    public static final int MAX_SIGNAL = 10_000;
    private int signal;

    public int signal() { return signal; }
    public void setSignal(int v) { signal = Math.max(0, Math.min(MAX_SIGNAL, v)); }

    /** Gasta {@code cost} de Sinal se houver (criativo nao gasta: quem chama decide). */
    public boolean useSignal(int cost) {
        if (signal < cost) return false;
        signal -= cost;
        return true;
    }

    /** Tem algum chip de pilar ligado. */
    public boolean anyPillar() {
        for (ImplantType t : installed) if (t.pillar() && !paused.contains(t)) return true;
        return false;
    }

    public boolean has(ImplantType t) { return installed.contains(t); }
    public boolean enabled(ImplantType t) { return has(t) && !paused.contains(t); }
    public int calibration(ImplantType t) { return has(t) ? calibration.getOrDefault(t, 100) : 0; }

    public void install(ImplantType t, int calib) {
        installed.add(t);
        paused.remove(t);
        calibration.put(t, Math.max(0, Math.min(100, calib)));
    }

    public void remove(ImplantType t) {
        installed.remove(t);
        paused.remove(t);
        calibration.remove(t);
    }

    public void setEnabled(ImplantType t, boolean on) {
        if (on) paused.remove(t);
        else paused.add(t);
    }

    /** Carga neural usada (soma das cargas dos chips instalados). */
    public int load() {
        int l = 0;
        for (ImplantType t : installed) l += t.load;
        return l;
    }

    public int count() { return installed.size(); }

    public void copyFrom(ImplantData o) {
        deserializeNBT(o.serializeNBT());
    }

    @Override
    public CompoundTag serializeNBT() {
        CompoundTag tag = new CompoundTag();
        for (ImplantType t : installed) {
            CompoundTag c = new CompoundTag();
            c.putBoolean("Off", paused.contains(t));
            c.putInt("Calib", calibration.getOrDefault(t, 100));
            tag.put(t.id, c);
        }
        tag.putInt("_Signal", signal);
        return tag;
    }

    @Override
    public void deserializeNBT(CompoundTag tag) {
        installed.clear();
        paused.clear();
        calibration.clear();
        for (ImplantType t : ImplantType.values()) {
            if (!tag.contains(t.id)) continue;
            CompoundTag c = tag.getCompound(t.id);
            installed.add(t);
            if (c.getBoolean("Off")) paused.add(t);
            calibration.put(t, c.contains("Calib") ? c.getInt("Calib") : 100);
        }
        signal = tag.getInt("_Signal");
    }

    /** Liga a capability em todo jogador (servidor e cliente). */
    @Mod.EventBusSubscriber(modid = ModTek.MOD_ID, bus = Mod.EventBusSubscriber.Bus.FORGE)
    public static final class Attach {
        private Attach() {}

        @SubscribeEvent
        public static void attach(AttachCapabilitiesEvent<Entity> e) {
            if (!(e.getObject() instanceof Player)) return;
            ImplantData data = new ImplantData();
            LazyOptional<ImplantData> opt = LazyOptional.of(() -> data);
            e.addCapability(KEY, new ICapabilitySerializable<CompoundTag>() {
                @Nonnull
                @Override
                public <T> LazyOptional<T> getCapability(@Nonnull Capability<T> cap, @Nullable Direction side) {
                    return cap == CAP ? opt.cast() : LazyOptional.empty();
                }

                @Override
                public CompoundTag serializeNBT() {
                    return data.serializeNBT();
                }

                @Override
                public void deserializeNBT(CompoundTag tag) {
                    data.deserializeNBT(tag);
                }
            });
        }
    }

    @Mod.EventBusSubscriber(modid = ModTek.MOD_ID, bus = Mod.EventBusSubscriber.Bus.MOD)
    public static final class Register {
        private Register() {}

        @SubscribeEvent
        public static void register(RegisterCapabilitiesEvent e) {
            e.register(ImplantData.class);
        }
    }
}
