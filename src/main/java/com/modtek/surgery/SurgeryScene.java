package com.modtek.surgery;

import com.modtek.ModTek;
import com.modtek.core.ModNetwork;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.entity.living.LivingAttackEvent;
import net.minecraftforge.event.entity.player.PlayerEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.BooleanSupplier;

/**
 * As cenas de cirurgia, lado do servidor: avisa o cliente para filmar, protege quem esta na mesa e, nas voltas ao corpo
 * humano, segura o jogador no lugar e troca o corpo na hora certa. Se algo der errado antes da troca, nada mudou.
 * O filme em si (camera, luz, textos) e do cliente: {@code surgery.client.SurgeryScenes}.
 */
@Mod.EventBusSubscriber(modid = ModTek.MOD_ID)
public final class SurgeryScene {
    /** Chassi na maca; corpo pronto; volta na maca; volta com carne sintetica; volta na camara; guardar o corpo; implante. */
    public static final String TRANSFER = "transfer", ENTER = "enter", RETURN = "return", FLESH = "flesh", THAW = "thaw", FREEZE = "freeze", IMPLANT = "implant", RESULT = "result", REPAIR = "repair", MODULE = "module", RESERVE = "reserve";
    /** Ticks ate a troca de corpo, e quanto dura o acordar depois dela. */
    public static final int RETURN_AT = 100, WAKE = 80, FREEZE_TICKS = 110;

    private static final class Run {
        final Level level;
        final Vec3 spot;
        final BooleanSupplier commit;
        final Runnable end;
        int t;

        Run(Level level, Vec3 spot, BooleanSupplier commit, Runnable end) {
            this.level = level;
            this.spot = spot;
            this.commit = commit;
            this.end = end;
        }
    }

    private static final Map<UUID, Run> RUNS = new ConcurrentHashMap<>();
    /** Ate quando (tempo do jogo) este jogador esta em cena. */
    private static final Map<UUID, Long> SAFE = new ConcurrentHashMap<>();

    private SurgeryScene() {}

    /** Esta esperando a volta ao corpo humano? */
    public static boolean waiting(Player p) { return RUNS.containsKey(p.getUUID()); }

    public static boolean busy(Player p) { return RUNS.containsKey(p.getUUID()) || SAFE.getOrDefault(p.getUUID(), 0L) > p.level().getGameTime(); }

    /** Comeca o filme no cliente e protege o jogador enquanto ele dura. */
    public static void show(ServerPlayer p, String kind, BlockPos at, Vec3 to, int data, int ticks) {
        SAFE.put(p.getUUID(), p.level().getGameTime() + ticks);
        ModNetwork.sendTo(p, new ModNetwork.ScenePacket(kind, at, to, data));
    }

    public static void stop(ServerPlayer p) {
        SAFE.remove(p.getUUID());
        ModNetwork.sendTo(p, new ModNetwork.ScenePacket("", BlockPos.ZERO, Vec3.ZERO, 0));
    }

    /**
     * Volta ao corpo humano: {@code commit} roda daqui a {@link #RETURN_AT} ticks e responde se deu certo; {@code end} roda
     * sempre que a espera acaba, tendo dado certo ou nao.
     */
    public static void back(ServerPlayer p, String kind, BlockPos at, Vec3 spot, BooleanSupplier commit, Runnable end) {
        if (waiting(p)) return;
        p.stopRiding();
        RUNS.put(p.getUUID(), new Run(p.level(), spot, commit, end));
        show(p, kind, at, spot, Math.floorMod(Math.round(p.getYRot()), 360), RETURN_AT + WAKE);
    }

    /** Um tick da espera. */
    public static void tick(ServerPlayer p) {
        Run r = RUNS.get(p.getUUID());
        if (r == null) return;
        boolean ok = p.isAlive() && p.level() == r.level && PlayerBodyState.isSynthetic(p) && !p.isSpectator() && p.position().distanceToSqr(r.spot) < 64;
        if (ok) hold(p, r.spot);
        if (ok && ++r.t < RETURN_AT) return;
        RUNS.remove(p.getUUID());
        boolean done = ok && r.commit.getAsBoolean();
        r.end.run();
        if (!done) stop(p);
    }

    public static void hold(ServerPlayer p, Vec3 at) {
        p.setDeltaMovement(Vec3.ZERO);
        p.fallDistance = 0;
        if (p.position().distanceToSqr(at) > .04) p.teleportTo(at.x, at.y, at.z);
    }

    /** Onde o jogador fica: em pe na frente da mesa (que tem 2 blocos), ou onde ja esta se ali nao couber. */
    public static Vec3 beside(ServerPlayer p, BlockPos master) {
        var s = p.level().getBlockState(master);
        Direction f = s.getValue(BodyBedBlock.FACING);
        Vec3 c = BodyBedBlock.area(s, master).getCenter(), at = new Vec3(c.x + f.getStepX() * 1.2, master.getY(), c.z + f.getStepZ() * 1.2);
        var box = p.getDimensions(net.minecraft.world.entity.Pose.STANDING).makeBoundingBox(at);
        boolean floor = !p.level().getBlockState(BlockPos.containing(at).below()).getCollisionShape(p.level(), BlockPos.containing(at).below()).isEmpty();
        if (!floor || !p.level().noCollision(p, box.deflate(.01))) return p.position();
        p.setYRot(f.getOpposite().toYRot());
        p.setYHeadRot(p.getYRot());
        p.connection.teleport(at.x, at.y, at.z, p.getYRot(), 0);
        return at;
    }

    /** Acorda em {@code at} olhando para {@code yaw}; se nao couber em pe ali, so vira a cabeca. */
    public static void wakeAt(Player p, Vec3 at, float yaw) {
        boolean fits = p.level().noCollision(p, p.getDimensions(net.minecraft.world.entity.Pose.STANDING).makeBoundingBox(at).deflate(.01));
        Vec3 to = fits ? at : p.position();
        if (p instanceof ServerPlayer sp && sp.connection != null) sp.connection.teleport(to.x, to.y, to.z, yaw, 0);
        else p.moveTo(to.x, to.y, to.z, yaw, 0);
        p.setYHeadRot(yaw);
    }

    @SubscribeEvent
    public static void onTick(TickEvent.PlayerTickEvent e) {
        if (e.phase == TickEvent.Phase.END && e.player instanceof ServerPlayer p) tick(p);
    }

    /** Ninguem morre assistindo a propria cirurgia. */
    @SubscribeEvent
    public static void onAttack(LivingAttackEvent e) {
        if (e.getEntity() instanceof ServerPlayer p && busy(p) && !e.getSource().is(DamageTypeTags.BYPASSES_INVULNERABILITY)) e.setCanceled(true);
    }

    @SubscribeEvent
    public static void onLogout(PlayerEvent.PlayerLoggedOutEvent e) {
        Run r = RUNS.remove(e.getEntity().getUUID());
        if (r != null) r.end.run();
        SAFE.remove(e.getEntity().getUUID());
    }
}
