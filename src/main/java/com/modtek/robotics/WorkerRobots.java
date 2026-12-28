package com.modtek.robotics;

import com.modtek.ModTek;
import com.modtek.ai.AiTerminalBlockEntity;
import com.modtek.ai.AiWords;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.phys.AABB;
import net.minecraftforge.event.entity.player.PlayerEvent;
import net.minecraftforge.event.entity.player.PlayerInteractEvent;
import net.minecraftforge.event.server.ServerStoppedEvent;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

import javax.annotation.Nullable;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.function.Consumer;
import java.util.regex.Pattern;

/** Ensinar os Robos Trabalhadores com cliques e mandar neles pela IA: "robos, parem", "robos, trabalhem", "robos, venham". */
@Mod.EventBusSubscriber(modid = ModTek.MOD_ID)
public final class WorkerRobots {
    private static final int LESSON_TICKS = 1200;

    /** Aula em curso: {@code from} null = ainda falta mostrar o primeiro lugar. */
    private record Lesson(UUID robot, @Nullable BlockPos from, long until) {}

    private static final Map<UUID, Lesson> LESSONS = new HashMap<>();

    private static final Pattern WHO = Pattern.compile("\\b(?:robos?|robozinhos?|trabalhador(?:es)?|robots?|workers?)\\b"),
            STOP = Pattern.compile("\\b(?:par[ae]m?|pausa|pausem?|descans[ae]m?|durmam?|stop|pause|rest|sleep)\\b"),
            WORK = Pattern.compile("\\b(?:trabalh[ae]m?|continu[ae]m?|volt[ae]m? (?:a|ao|para o) (?:trabalh\\w+|servico)|acord[ae]m?|(?:back to )?work|resume|continue|wake up)\\b"),
            COME = Pattern.compile("\\b(?:venham?|vem|come|aqui|here)\\b"),
            REPORT = Pattern.compile("\\b(?:status|fazendo|como estao|quantos|cade|onde|relatorio|doing|report|how many|where)\\b");

    private WorkerRobots() {}

    static void say(ServerPlayer p, String key, Object... args) {
        p.displayClientMessage(Component.translatable("message.modtek.worker." + key, args).withStyle(ChatFormatting.AQUA), true);
    }

    static void forget(ServerPlayer p) { LESSONS.remove(p.getUUID()); }

    /** Clicou no robo: comeca a aula, ou fecha ela com um lugar so (recolhedor). */
    static void clicked(ServerPlayer p, WorkerRobotEntity w) {
        Lesson l = LESSONS.get(p.getUUID());
        if (l != null && l.robot.equals(w.getUUID()) && l.from != null && p.level().getGameTime() <= l.until) {
            LESSONS.remove(p.getUUID());
            w.teach(null, l.from);
            w.showRoute(p);
            say(p, "collector");
            return;
        }
        LESSONS.put(p.getUUID(), new Lesson(w.getUUID(), null, p.level().getGameTime() + LESSON_TICKS));
        w.showRoute(p);
        say(p, "first");
    }

    /** Ultimo na fila de eventos: se um mod de protecao negou o clique, o robo nao aprende aquele bau. */
    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void onBlock(PlayerInteractEvent.RightClickBlock e) {
        if (!(e.getEntity() instanceof ServerPlayer p) || e.getHand() != InteractionHand.MAIN_HAND || !LESSONS.containsKey(p.getUUID())) return;
        if (show(p, e.getPos())) {
            e.setCanceled(true);
            e.setCancellationResult(InteractionResult.SUCCESS);
        }
    }

    /** O jogador mostrou este bloco. Falso = nao era parte da aula. */
    public static boolean show(ServerPlayer p, BlockPos pos) {
        Lesson l = LESSONS.get(p.getUUID());
        ServerLevel level = p.serverLevel();
        if (l == null) return false;
        if (level.getGameTime() > l.until || !(level.getEntity(l.robot) instanceof WorkerRobotEntity w) || !w.isAlive()) {
            LESSONS.remove(p.getUUID());
            return false;
        }
        if (WorkerRobotEntity.storage(level, pos, Direction.DOWN) == null) return false;
        pos = pos.immutable();
        if (w.terminal() == null || w.terminal().distSqr(pos) > WorkerRobotEntity.SIGNAL * WorkerRobotEntity.SIGNAL) {
            say(p, "far", WorkerRobotEntity.SIGNAL);
        } else if (l.from == null) {
            LESSONS.put(p.getUUID(), new Lesson(l.robot, pos, level.getGameTime() + LESSON_TICKS));
            say(p, "second", level.getBlockState(pos).getBlock().getName());
        } else if (l.from.equals(pos)) {
            say(p, "same");
        } else {
            LESSONS.remove(p.getUUID());
            w.teach(l.from, pos);
            w.showRoute(p);
            say(p, "route", level.getBlockState(l.from).getBlock().getName(), level.getBlockState(pos).getBlock().getName());
        }
        return true;
    }

    @SubscribeEvent
    public static void onQuit(PlayerEvent.PlayerLoggedOutEvent e) { LESSONS.remove(e.getEntity().getUUID()); }

    @SubscribeEvent
    public static void onStop(ServerStoppedEvent e) { LESSONS.clear(); }

    // ------------------------------------------------------------------ a equipe
    /** O Terminal mais perto que este jogador comanda. */
    @Nullable
    public static AiTerminalBlockEntity nearestTerminal(ServerLevel level, BlockPos at, ServerPlayer p) {
        AiTerminalBlockEntity best = null;
        int r = WorkerRobotEntity.SIGNAL;
        for (int x = (at.getX() - r) >> 4; x <= (at.getX() + r) >> 4; x++)
            for (int z = (at.getZ() - r) >> 4; z <= (at.getZ() + r) >> 4; z++) {
                var c = level.getChunkSource().getChunkNow(x, z);
                if (c == null) continue;
                for (var be : c.getBlockEntities().values())
                    if (be instanceof AiTerminalBlockEntity t && t.allows(p) && t.getBlockPos().distSqr(at) <= r * r
                            && (best == null || t.getBlockPos().distSqr(at) < best.getBlockPos().distSqr(at))) best = t;
            }
        return best;
    }

    public static List<WorkerRobotEntity> crew(ServerLevel level, BlockPos term) {
        return level.getEntitiesOfClass(WorkerRobotEntity.class, new AABB(term).inflate(WorkerRobotEntity.SIGNAL * 1.5), w -> w.isAlive() && term.equals(w.terminal()));
    }

    /** Ordem falada para a equipe deste Terminal. Falso = a frase nao era para os robos (ou nao ha nenhum). */
    public static boolean hear(ServerPlayer p, @Nullable AiTerminalBlockEntity t, String raw, Consumer<Component> say) {
        String s = AiWords.normalize(raw);
        if (t == null || !WHO.matcher(s).find() || !(t.getLevel() instanceof ServerLevel level)) return false;
        List<WorkerRobotEntity> l = crew(level, t.getBlockPos()).stream().filter(w -> w.ownedBy(p)).toList();
        if (l.isEmpty()) return false;
        String key;
        if (REPORT.matcher(s).find()) {
            say.accept(line("report", l.size(), WorkerRobotEntity.crew(t.effectiveVersion().ordinal())));
            for (WorkerRobotEntity w : l) say.accept(Component.literal("- ").append(w.getName()).append(": ").append(w.statusLine()).withStyle(ChatFormatting.GRAY));
            return true;
        } else if (WORK.matcher(s).find()) {
            l.forEach(w -> w.setPaused(false));
            key = "work";
        } else if (STOP.matcher(s).find()) {
            l.forEach(w -> w.setPaused(true));
            key = "stop";
        } else if (COME.matcher(s).find()) {
            if (p.level() != level) return false;
            l.forEach(w -> {
                w.setPaused(true);
                w.getNavigation().moveTo(p, 1.2);
            });
            key = "come";
        } else return false;
        say.accept(line(key, l.size()));
        return true;
    }

    private static Component line(String key, Object... args) {
        return Component.translatable("ai.modtek.tag").append(" ").append(Component.translatable("ai.modtek.worker." + key, args));
    }
}
