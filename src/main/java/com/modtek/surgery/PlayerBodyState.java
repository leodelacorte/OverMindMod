package com.modtek.surgery;

import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.Consumer;

import com.modtek.ModTek;
import com.modtek.core.ModConfig;
import net.minecraft.ChatFormatting;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerBossEvent;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.Mth;
import net.minecraft.world.BossEvent;
import net.minecraft.world.entity.player.Player;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.entity.player.PlayerEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

/**
 * Estado modular de Transferencia de Consciencia do jogador:
 * - Corpo sintetico ativo + bodyId (Sovereign como corpo oficial)
 * - Skin customizada do corpo cibernetico (body, trim, primary, accent, style)
 * - Prazo (15 minutos por padrao, ajustavel ou desligavel na configuracao) para preservar o corpo humano original
 *   numa Camara Criogenica; se expirar, so e possivel voltar com um Corpo Sintetico de Carne.
 */
@Mod.EventBusSubscriber(modid = ModTek.MOD_ID)
public final class PlayerBodyState {
    private static final String KEY_SYNTHETIC = "ModTekSyntheticBody";
    private static final String KEY_BODY_ID = "ModTekBodyId";
    private static final String KEY_SKIN_BODY = "ModTekSkinBody";
    private static final String KEY_SKIN_TRIM = "ModTekSkinTrim";
    private static final String KEY_SKIN_PRIM = "ModTekSkinPrim";
    private static final String KEY_SKIN_ACC = "ModTekSkinAcc";
    private static final String KEY_SKIN_STYLE = "ModTekSkinStyle";
    private static final String KEY_EXPIRE = "ModTekOrigExpire";
    private static final String KEY_PRESERVED = "ModTekOrigPreserved";
    private static final String KEY_SKIN_TEX = "ModTekSkinTex";
    private static final String KEY_SKIN_BOT = "ModTekSkinBot";
    private static final String KEY_LOST = "ModTekOrigLost";
    private static final String KEY_CRYO_DIM = "ModTekCryoDim";
    private static final String KEY_CRYO_POS = "ModTekCryoPos";
    /** Ticks que faltavam quando o jogador saiu do servidor: fora dele o prazo nao corre. */
    private static final String KEY_LEFT = "ModTekOrigLeft";

    public static final String DEFAULT_BODY_ID = "modtek:android_chassis";

    /** Prazo para guardar o corpo original, em ticks (configuracao minutosDoCorpo; padrao 15 minutos). */
    public static long decayTicks() { return ModConfig.BODY_MINUTES.get() * 1200L; }

    /** O corpo original se perde no fim do prazo? (configuracao perdaDoCorpo) */
    public static boolean lossEnabled() { return ModConfig.BODY_LOSS.get(); }

    public record BodyAdapter(String bodyId, Consumer<Player> onEnter, Consumer<Player> onExit) {}
    /** {@code tex}: skin de Minecraft ({@link com.modtek.robotics.BodySkin}); vazio = pintura robotica com as cores. */
    public record Skin(int body, int trim, int primary, int accent, int style, String tex, com.modtek.robotics.RobotTraits bot) {
        public Skin(int body, int trim, int primary, int accent, int style, String tex) { this(body, trim, primary, accent, style, tex, com.modtek.robotics.RobotTraits.DEFAULT); }

        public Skin(int body, int trim, int primary, int accent, int style) { this(body, trim, primary, accent, style, ""); }

        public CompoundTag save() {
            CompoundTag t = new CompoundTag();
            t.putIntArray("Colors", new int[]{body, trim, primary, accent, style});
            t.putString("Tex", tex);
            t.putString("Bot", bot.save());
            return t;
        }

        public static Skin load(CompoundTag t) {
            int[] c = t.getIntArray("Colors");
            return c.length != 5 ? DEFAULT_SKIN : new Skin(c[0], c[1], c[2], c[3], c[4], t.getString("Tex"), com.modtek.robotics.RobotTraits.load(t.getString("Bot")));
        }
    }
    public static final Skin DEFAULT_SKIN = new Skin(0xFF262D38, 0xFF3E4858, 0xFF35D6F0, 0xFFAFF4FF, 0);

    private static final Map<String, BodyAdapter> ADAPTERS = new ConcurrentHashMap<>();

    private PlayerBodyState() {}

    public static void registerBodyAdapter(BodyAdapter adapter) {
        if (adapter != null && adapter.bodyId() != null) ADAPTERS.put(adapter.bodyId(), adapter);
    }

    public static boolean isSynthetic(Player player) {
        return player != null && player.getPersistentData().getBoolean(KEY_SYNTHETIC);
    }

    public static String bodyId(Player player) {
        return player == null ? "" : player.getPersistentData().getString(KEY_BODY_ID);
    }

    public static boolean isOriginalPreserved(Player player) {
        return player != null && player.getPersistentData().getBoolean(KEY_PRESERVED);
    }

    public static boolean isOriginalLost(Player player) {
        return player != null && player.getPersistentData().getBoolean(KEY_LOST);
    }

    public static long originalExpireTick(Player player) {
        return player == null ? 0L : player.getPersistentData().getLong(KEY_EXPIRE);
    }

    public static int remainingSeconds(Player player) {
        if (player == null || isOriginalPreserved(player) || isOriginalLost(player)) return 0;
        long exp = originalExpireTick(player);
        if (exp <= 0L) return 0;
        return (int) Math.max(0L, (exp - player.level().getGameTime()) / 20L);
    }

    public static void preserveOriginalBody(Player player) {
        preserveOriginalBody(player, "", 0L);
    }

    public static void preserveOriginalBody(Player player, String dim, long pos) {
        if (player == null) return;
        CompoundTag pd = player.getPersistentData();
        pd.putBoolean(KEY_PRESERVED, true);
        pd.remove(OriginalBody.KEY);
        pd.putBoolean(KEY_LOST, false);
        pd.remove(KEY_EXPIRE);
        if (dim != null && !dim.isEmpty()) {
            pd.putString(KEY_CRYO_DIM, dim);
            pd.putLong(KEY_CRYO_POS, pos);
        }
    }

    public static String cryoDim(Player player) {
        return player == null ? "" : player.getPersistentData().getString(KEY_CRYO_DIM);
    }

    public static long cryoPos(Player player) {
        return player == null ? 0L : player.getPersistentData().getLong(KEY_CRYO_POS);
    }

    public static void markOriginalLost(Player player) {
        if (player == null) return;
        CompoundTag pd = player.getPersistentData();
        pd.putBoolean(KEY_LOST, true);
        pd.putBoolean(KEY_PRESERVED, false);
        pd.remove(KEY_EXPIRE);
        pd.remove(KEY_CRYO_DIM);
        pd.remove(KEY_CRYO_POS);
    }

    public static void enterBody(Player player, String bodyId) {
        if (player == null) return;
        String id = (bodyId == null || bodyId.isBlank()) ? DEFAULT_BODY_ID : bodyId;
        CompoundTag pd = player.getPersistentData();
        if (!pd.getBoolean(KEY_SYNTHETIC)) RobotBody.setBattery(player, RobotBody.CAPACITY);
        pd.putBoolean(KEY_SYNTHETIC, true);
        pd.putString(KEY_BODY_ID, id);
        if (lossEnabled() && !pd.getBoolean(KEY_PRESERVED) && !pd.getBoolean(KEY_LOST)) {
            pd.putLong(KEY_EXPIRE, player.level().getGameTime() + decayTicks());
        }
        BodyAdapter adapter = ADAPTERS.get(id);
        if (adapter != null && adapter.onEnter() != null) adapter.onEnter().accept(player);
        sync(player);
    }

    public static String exitBody(Player player) {
        if (player == null) return "";
        CompoundTag pd = player.getPersistentData();
        String prev = pd.getString(KEY_BODY_ID);
        RigEffects.clear(player);
        if (player instanceof ServerPlayer sp) BodyForms.end(sp, false);
        pd.remove(KEY_SYNTHETIC);
        pd.remove(KEY_BODY_ID);
        pd.remove(KEY_EXPIRE);
        pd.remove(KEY_LEFT);
        pd.remove(KEY_PRESERVED);
        pd.remove(KEY_LOST);
        pd.remove(OriginalBody.KEY);
        pd.remove(KEY_CRYO_DIM);
        pd.remove(KEY_CRYO_POS);
        BodyAdapter adapter = ADAPTERS.get(prev);
        if (adapter != null && adapter.onExit() != null) adapter.onExit().accept(player);
        sync(player);
        return prev;
    }

    public static void setSkin(Player player, int body, int trim, int primary, int accent, int style) {
        setSkin(player, new Skin(body, trim, primary, accent, style, getSkin(player).tex(), getSkin(player).bot()));
    }

    public static void setSkin(Player player, Skin s) {
        int body = s.body(), trim = s.trim(), primary = s.primary(), accent = s.accent(), style = s.style();
        if (player == null) return;
        CompoundTag pd = player.getPersistentData();
        pd.putInt(KEY_SKIN_BODY, body | 0xFF000000);
        pd.putInt(KEY_SKIN_TRIM, trim | 0xFF000000);
        pd.putInt(KEY_SKIN_PRIM, primary | 0xFF000000);
        pd.putInt(KEY_SKIN_ACC, accent | 0xFF000000);
        pd.putInt(KEY_SKIN_STYLE, Math.floorMod(style, 4));
        pd.putString(KEY_SKIN_TEX, com.modtek.robotics.BodySkin.valid(s.tex()) ? s.tex() : "");
        pd.putString(KEY_SKIN_BOT, s.bot().save());
        sync(player);
    }

    /** Envia o estado + skin do corpo cibernetico para o proprio jogador e todos os que o enxergam (MP). */
    public static void sync(Player player) {
        if (!(player instanceof net.minecraft.server.level.ServerPlayer sp)) return;
        Skin s = getSkin(sp);
        var pkt = new com.modtek.core.ModNetwork.SyncPlayerBodyPacket(
                sp.getUUID(), isSynthetic(sp), s.body(), s.trim(), s.primary(), s.accent(), s.style(), s.tex(), s.bot().save(), Rig.of(sp).save());
        com.modtek.core.ModNetwork.CHANNEL.send(
                net.minecraftforge.network.PacketDistributor.TRACKING_ENTITY_AND_SELF.with(() -> sp), pkt);
        BodyArmor.sync(sp);
    }

    public static void syncTo(Player target, net.minecraft.server.level.ServerPlayer viewer) {
        if (target == null || viewer == null) return;
        Skin s = getSkin(target);
        var pkt = new com.modtek.core.ModNetwork.SyncPlayerBodyPacket(
                target.getUUID(), isSynthetic(target), s.body(), s.trim(), s.primary(), s.accent(), s.style(), s.tex(), s.bot().save(), Rig.of(target).save());
        com.modtek.core.ModNetwork.sendTo(viewer, pkt);
        BodyArmor.syncTo(target, viewer);
    }

    public static Skin getSkin(Player player) {
        if (player == null) return DEFAULT_SKIN;
        CompoundTag pd = player.getPersistentData();
        if (!pd.contains(KEY_SKIN_BODY)) return DEFAULT_SKIN;
        return new Skin(pd.getInt(KEY_SKIN_BODY), pd.getInt(KEY_SKIN_TRIM),
                pd.getInt(KEY_SKIN_PRIM), pd.getInt(KEY_SKIN_ACC), pd.getInt(KEY_SKIN_STYLE), pd.getString(KEY_SKIN_TEX), com.modtek.robotics.RobotTraits.load(pd.getString(KEY_SKIN_BOT)));
    }

    public static void copy(Player from, Player to) {
        CompoundTag f = from.getPersistentData(), t = to.getPersistentData();
        for (String k : new String[]{BodyArmor.KEY_HUMAN, BodyArmor.KEY_BODY}) if (f.contains(k)) t.put(k, f.getCompound(k).copy());
        RobotBody.copy(f, t);
        BodyUnit.copy(f, t);
        Reserve.copy(f, t);
        if (f.contains(RigPowers.HOME)) t.put(RigPowers.HOME, f.getCompound(RigPowers.HOME).copy());
        if (f.getBoolean(KEY_SYNTHETIC)) {
            t.putBoolean(KEY_SYNTHETIC, true);
            t.putString(KEY_BODY_ID, f.getString(KEY_BODY_ID));
        }
        if (f.contains(KEY_SKIN_BODY)) {
            t.putInt(KEY_SKIN_BODY, f.getInt(KEY_SKIN_BODY));
            t.putInt(KEY_SKIN_TRIM, f.getInt(KEY_SKIN_TRIM));
            t.putInt(KEY_SKIN_PRIM, f.getInt(KEY_SKIN_PRIM));
            t.putInt(KEY_SKIN_ACC, f.getInt(KEY_SKIN_ACC));
            t.putInt(KEY_SKIN_STYLE, f.getInt(KEY_SKIN_STYLE));
            t.putString(KEY_SKIN_TEX, f.getString(KEY_SKIN_TEX));
            t.putString(KEY_SKIN_BOT, f.getString(KEY_SKIN_BOT));
        }
        if (f.hasUUID(OriginalBody.KEY)) t.putUUID(OriginalBody.KEY, f.getUUID(OriginalBody.KEY));
        if (f.contains(KEY_EXPIRE)) t.putLong(KEY_EXPIRE, f.getLong(KEY_EXPIRE));
        if (f.getBoolean(KEY_PRESERVED)) t.putBoolean(KEY_PRESERVED, true);
        if (f.getBoolean(KEY_LOST)) t.putBoolean(KEY_LOST, true);
        if (f.contains(KEY_CRYO_DIM)) {
            t.putString(KEY_CRYO_DIM, f.getString(KEY_CRYO_DIM));
            t.putLong(KEY_CRYO_POS, f.getLong(KEY_CRYO_POS));
        }
    }

    @SubscribeEvent
    public static void onClone(PlayerEvent.Clone event) {
        copy(event.getOriginal(), event.getEntity());
        if (usesArmor(event.getEntity())) BodyArmor.ensure(event.getEntity());
        sync(event.getEntity());
    }

    private static boolean usesArmor(Player p) {
        return isSynthetic(p) && DEFAULT_BODY_ID.equals(bodyId(p));
    }

    /** O jogador saiu: guarda quanto faltava do prazo. */
    public static void pauseDeadline(Player p, long now) {
        long exp = originalExpireTick(p);
        if (exp > 0L) p.getPersistentData().putLong(KEY_LEFT, Math.max(1L, exp - now));
    }

    /** Voltou: o prazo continua de onde parou. */
    public static void resumeDeadline(Player p, long now) {
        CompoundTag pd = p.getPersistentData();
        if (pd.contains(KEY_LEFT) && pd.contains(KEY_EXPIRE)) pd.putLong(KEY_EXPIRE, now + pd.getLong(KEY_LEFT));
        pd.remove(KEY_LEFT);
    }

    @SubscribeEvent
    public static void onLogin(PlayerEvent.PlayerLoggedInEvent event) {
        resumeDeadline(event.getEntity(), event.getEntity().level().getGameTime());
        sync(event.getEntity());
    }

    @SubscribeEvent
    public static void onRespawn(PlayerEvent.PlayerRespawnEvent event) {
        sync(event.getEntity());
    }

    @SubscribeEvent
    public static void onChangeDim(PlayerEvent.PlayerChangedDimensionEvent event) {
        sync(event.getEntity());
    }

    @SubscribeEvent
    public static void onStartTracking(PlayerEvent.StartTracking event) {
        if (event.getTarget() instanceof Player target && event.getEntity() instanceof net.minecraft.server.level.ServerPlayer viewer) {
            syncTo(target, viewer);
        }
    }

    @SubscribeEvent
    public static void onLogout(PlayerEvent.PlayerLoggedOutEvent event) {
        hideBar(event.getEntity());
        pauseDeadline(event.getEntity(), event.getEntity().level().getGameTime());
    }

    // ------------------------------------------------------------------ contagem do corpo original
    /** Barra fixa no topo da tela, uma por jogador, so enquanto a contagem corre. */
    private static final Map<java.util.UUID, ServerBossEvent> BARS = new ConcurrentHashMap<>();

    private static void hideBar(Player p) {
        ServerBossEvent bar = BARS.remove(p.getUUID());
        if (bar != null) bar.removeAllPlayers();
    }

    private static void showBar(Player p, long left) {
        if (!(p instanceof ServerPlayer sp)) return;
        ServerBossEvent bar = BARS.computeIfAbsent(p.getUUID(), k -> new ServerBossEvent(Component.empty(), BossEvent.BossBarColor.GREEN, BossEvent.BossBarOverlay.PROGRESS));
        if (!bar.getPlayers().contains(sp)) {                                         // entrou agora ou renasceu
            bar.removeAllPlayers();
            bar.addPlayer(sp);
        }
        long sec = left / 20L;
        bar.setName(Component.translatable("message.modtek.body.bar", String.format("%d:%02d", sec / 60, sec % 60)));
        bar.setProgress(Mth.clamp((float) left / decayTicks(), 0f, 1f));
        bar.setColor(left <= 1200L ? BossEvent.BossBarColor.RED : left <= 6000L ? BossEvent.BossBarColor.YELLOW : BossEvent.BossBarColor.GREEN);
    }

    /** Minuto a avisar (5 ou 1) no segundo em que a contagem passa por ele, ou 0. Checado a cada 20 ticks: avisa uma vez so. */
    public static int warningMinute(long left) {
        for (int min : new int[]{5, 1}) {
            long mark = min * 1200L;
            if (left <= mark && left > mark - 20L) return min;
        }
        return 0;
    }

    /** Uma vez por segundo: mostra a contagem, avisa e, no fim do prazo, perde o corpo original. */
    @SubscribeEvent
    public static void onPlayerTick(TickEvent.PlayerTickEvent event) {
        if (event.phase != TickEvent.Phase.END || event.player.level().isClientSide) return;
        Player p = event.player;
        long now = p.level().getGameTime();
        if (now % 4L == 0L && p instanceof ServerPlayer sp && isSynthetic(sp)) BodyArmor.tickSync(sp);
        if (now % 20L != 0L) return;
        if (p.isAlive() && usesArmor(p)) BodyArmor.ensure(p);
        tickBody(p, now);
    }

    public static void tickBody(Player p, long now) {
        long exp = originalExpireTick(p);
        if (exp > 0L && !lossEnabled()) {                                             // desligado na configuracao: para de contar
            p.getPersistentData().remove(KEY_EXPIRE);
            exp = 0L;
        }
        if (exp <= 0L || !isSynthetic(p) || isOriginalPreserved(p) || isOriginalLost(p)) {
            hideBar(p);
            return;
        }
        long left = exp - now;
        if (left <= 0L) {
            hideBar(p);
            markOriginalLost(p);
            p.displayClientMessage(Component.translatable("message.modtek.body.lost").withStyle(ChatFormatting.RED), false);
            return;
        }
        showBar(p, left);
        int min = warningMinute(left);
        if (min > 0) {
            p.displayClientMessage(Component.translatable("message.modtek.body.warn", min).withStyle(ChatFormatting.GOLD), false);
            com.modtek.core.ModSounds.play(p.level(), p.blockPosition(), "alarm.warn", 0.6f, 1f);
        }
    }
}
