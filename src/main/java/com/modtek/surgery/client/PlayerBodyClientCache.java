package com.modtek.surgery.client;

import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

import javax.annotation.Nullable;

import com.modtek.surgery.PlayerBodyState;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.api.distmarker.OnlyIn;

/**
 * Cache cliente do estado de Corpo Cibernetico de todos os jogadores rastreados (multiplayer).
 * Preenchido via {@code ModNetwork.SyncPlayerBodyPacket}.
 */
@OnlyIn(Dist.CLIENT)
public final class PlayerBodyClientCache {
    public record CachedBody(boolean synthetic, PlayerBodyState.Skin skin) {}

    private static final Map<UUID, CachedBody> MAP = new ConcurrentHashMap<>();

    private PlayerBodyClientCache() {}

    public static void put(UUID id, boolean synthetic, int body, int trim, int primary, int accent, int style, String tex, String bot, String rig) {
        if (id == null) return;
        com.modtek.surgery.Rig.seen(id, synthetic ? com.modtek.surgery.Rig.load(rig) : null);
        if (!synthetic) {
            MAP.remove(id);
        } else {
            MAP.put(id, new CachedBody(true, new PlayerBodyState.Skin(body, trim, primary, accent, style, tex, com.modtek.robotics.RobotTraits.load(bot))));
        }
    }

    @Nullable
    public static CachedBody get(UUID id) {
        return id == null ? null : MAP.get(id);
    }

    public static boolean isSynthetic(UUID id) {
        CachedBody cb = get(id);
        return cb != null && cb.synthetic();
    }

    public static void clear() {
        MAP.clear();
        com.modtek.surgery.Rig.forget();
    }
}
