package com.modtek.sovereign.event;

import com.modtek.ModTek;
import com.modtek.sovereign.artillery.ArtilleryServer;
import com.modtek.sovereign.item.SovereignArmorItem;
import com.modtek.sovereign.registry.ModSounds;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraftforge.event.entity.player.PlayerEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/** Marcar alvo: quem esta na mira brilha por 20 s, e a salva de misseis se reparte entre os marcados (ate 4). */
@Mod.EventBusSubscriber(modid = ModTek.MOD_ID)
public final class TargetMarking {
    public static final int TICKS = 400, MAX = 4;

    private record Mark(int entity, long until) {}

    private static final Map<UUID, List<Mark>> MARKS = new HashMap<>();

    private TargetMarking() {}

    public static List<LivingEntity> marked(Player p) {
        List<LivingEntity> out = new ArrayList<>();
        List<Mark> list = MARKS.get(p.getUUID());
        if (list == null || !(p instanceof ServerPlayer sp)) return out;
        long now = p.level().getGameTime();
        list.removeIf(m -> m.until() < now || !(p.level().getEntity(m.entity()) instanceof LivingEntity e) || !ArtilleryServer.canHit(sp, e));
        for (Mark m : list) out.add((LivingEntity) p.level().getEntity(m.entity()));
        return out;
    }

    public static void mark(ServerPlayer p) {
        if (!SovereignArmorItem.hasFullSet(p)) return;
        LivingEntity target = ArtilleryServer.aimed(p);
        if (target == null) {
            p.displayClientMessage(Component.translatable("message.modtek.mark.none"), true);
            return;
        }
        marked(p);
        List<Mark> list = MARKS.computeIfAbsent(p.getUUID(), k -> new ArrayList<>());
        list.removeIf(m -> m.entity() == target.getId());
        while (list.size() >= MAX) list.remove(0);
        list.add(new Mark(target.getId(), p.level().getGameTime() + TICKS));
        target.addEffect(new MobEffectInstance(MobEffects.GLOWING, TICKS, 0, false, false));
        p.level().playSound(null, p.blockPosition(), ModSounds.CHIME.get(), SoundSource.PLAYERS, 0.6f, 1.6f);
        p.displayClientMessage(Component.translatable("message.modtek.mark.ok", target.getDisplayName(), list.size(), MAX), true);
    }

    @SubscribeEvent
    public static void onLogout(PlayerEvent.PlayerLoggedOutEvent e) {
        MARKS.remove(e.getEntity().getUUID());
    }
}
