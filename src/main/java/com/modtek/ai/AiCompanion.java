package com.modtek.ai;

import com.modtek.core.diary.Diary;
import com.modtek.datacenter.DataNetwork;
import com.modtek.surgery.ImplantType;
import com.modtek.surgery.PlayerImplants;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;

import javax.annotation.Nullable;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

/**
 * A IA como companhia: uma vez por segundo olha a base, avisa de problema na hora, comemora recorde e, de tempos em
 * tempos, sugere o proximo projeto. Fala so com o dono (perto do Terminal, ou de longe com o Link Neural) e pouco.
 */
public final class AiCompanion {
    /** Entre duas falas, por tipo de fala, em segundos. */
    private static final int BAD_GAP = 60, GOOD_GAP = 180, IDEA_GAP = 900;

    /** O que ela ve. {@code gen}/{@code draw} em FE/t. */
    public record Facts(int version, int plants, int stopped, String stoppedName, long gen, int draw, boolean ups, int cameras,
                        int docks, boolean canTrainNext, boolean training, boolean accelerator, int temp) {}

    public enum Mood { BAD, GOOD, IDEA }

    public record Line(Mood mood, String topic, Object... args) {}

    /** Maior geracao ja vista; -1 ate a primeira olhada, que e so o ponto de partida. */
    private long record = -1, last;
    private int stopped = -1, sinceBad = BAD_GAP, sinceGood = GOOD_GAP, sinceIdea = IDEA_GAP - 120;
    private String lastIdea = "";
    public boolean quiet;

    /** Um segundo. Devolve o que ela tem a dizer agora, ou null. */
    @Nullable
    public Line second(Facts f) {
        sinceBad++;
        sinceGood++;
        sinceIdea++;
        Line out = null;
        if (stopped >= 0 && f.stopped > stopped && sinceBad >= BAD_GAP) out = new Line(Mood.BAD, "plant_stopped", f.stoppedName);
        else if (last > 200 && f.gen < last / 2 && f.gen < f.draw && sinceBad >= BAD_GAP) out = new Line(Mood.BAD, "power_drop", last, f.gen);
        stopped = f.stopped;
        if (record < 0) record = f.gen;
        if (out == null && f.gen >= 1_000 && f.gen > record * 3 / 2 && sinceGood >= GOOD_GAP) out = new Line(Mood.GOOD, "record", f.gen);
        if (out != null && out.mood == Mood.GOOD) record = f.gen;
        if (out == null && sinceIdea >= IDEA_GAP && !f.training) {
            List<Line> ideas = ideas(f);
            for (int i = 0; i < ideas.size(); i++) {                                             // nao repete a mesma ideia duas vezes seguidas
                if (ideas.size() > 1 && ideas.get(i).topic.equals(lastIdea)) continue;
                out = ideas.get(i);
                lastIdea = out.topic;
                break;
            }
            if (out == null) sinceIdea = 0;
        }
        last = Math.max(f.gen, last - Math.max(1, last / 60));                                   // cai devagar: nuvem ou vento nao e queda
        if (out == null) return null;
        if (out.mood == Mood.BAD) {
            sinceBad = 0;
            last = f.gen;
        } else if (out.mood == Mood.GOOD) sinceGood = 0;
        else sinceIdea = 0;
        return out;
    }

    /** O que vale a pena fazer agora nesta base, do mais importante para o menos. */
    public static List<Line> ideas(Facts f) {
        List<Line> out = new ArrayList<>();
        if (f.draw > f.gen) out.add(new Line(Mood.IDEA, "need_power", f.draw - f.gen));
        if (f.temp >= 70) out.add(new Line(Mood.IDEA, "cooling", f.temp));
        if (f.canTrainNext) out.add(new Line(Mood.IDEA, "train", f.version + 1));
        if (!f.ups) out.add(new Line(Mood.IDEA, "ups"));
        if (f.docks == 0 && f.version >= 2) out.add(new Line(Mood.IDEA, "dock"));
        if (f.gen - f.draw >= 20_000 && !f.accelerator) out.add(new Line(Mood.IDEA, "accelerator", f.gen - f.draw));
        if (f.cameras == 0) out.add(new Line(Mood.IDEA, "camera"));
        if (f.version < 4 && !f.canTrainNext) out.add(new Line(Mood.IDEA, "hardware", f.version + 1));
        return out;
    }

    public static Component text(Line l, AiPersonality p, int pick) {
        return p.prefix().append(Component.translatable("ai.modtek.open." + p.id + "." + l.mood.name().toLowerCase(java.util.Locale.ROOT) + "." + Math.floorMod(pick, 2)))
                .append(" ").append(Component.translatable("ai.modtek.say." + l.topic, l.args)).withStyle(l.mood == Mood.BAD ? ChatFormatting.GOLD : p.chatColor);
    }

    static Facts facts(ServerLevel level, AiTerminalBlockEntity t, int version, DataNetwork.Cluster c, List<PlantScanner.Found> plants, boolean canTrainNext) {
        int stopped = 0;
        String name = "";
        long gen = 0;
        boolean acc = false;
        for (PlantScanner.Found f : plants) {
            gen += Math.round(f.plant().plantOutput());
            acc |= f.plant() instanceof com.modtek.machines.accelerator.AcceleratorControllerBlockEntity;
            if (f.plant().plantControllable() && !f.plant().plantRunning()) {
                stopped++;
                if (name.isEmpty()) name = f.name().getString();
            }
        }
        return new Facts(version, plants.size(), stopped, name, gen, c.feDraw(), c.hasBackupUps(), c.cameras().size(), c.docks().size(),
                canTrainNext, t.trainingTarget() > 0, acc, Math.round(c.maxTemp()));
    }

    /** O dono, se estiver ouvindo: a ate 48 blocos do Terminal, ou em qualquer lugar com Link Neural e rede sem fio. */
    @Nullable
    static ServerPlayer listener(ServerLevel level, AiTerminalBlockEntity t, boolean wireless) {
        String owner = ModNetworkSavedData.get(level.getServer()).owner(level.dimension().location().toString(), t.getBlockPos().asLong());
        if (owner == null) return null;
        ServerPlayer p = level.getServer().getPlayerList().getPlayer(UUID.fromString(owner));
        if (p == null) return null;
        boolean near = p.level() == level && p.distanceToSqr(t.getBlockPos().getCenter()) < 48 * 48;
        return near || wireless && (PlayerImplants.has(p, ImplantType.NEURAL_LINK) || com.modtek.surgery.PlayerBodyState.isSynthetic(p)) ? p : null;
    }

    /** Resposta a "o que eu faco agora?": ate 3 ideias, e o objetivo do Diario. */
    static List<Component> answer(Facts f, AiPersonality p, ServerPlayer player) {
        List<Component> out = new ArrayList<>();
        List<Line> ideas = ideas(f);
        for (int i = 0; i < Math.min(3, ideas.size()); i++) {
            Line l = ideas.get(i);
            out.add(i == 0 ? text(l, p, player.tickCount) : Component.literal(" • ").append(Component.translatable("ai.modtek.say." + l.topic, l.args)));
        }
        Diary.Step s = Diary.current(Diary.state(player));
        if (s != null) out.add(Component.translatable("ai.modtek.say.diary", Component.translatable("diary.modtek." + s.name().toLowerCase(java.util.Locale.ROOT) + ".title")).withStyle(ChatFormatting.YELLOW));
        if (out.isEmpty()) out.add(p.prefix().append(Component.translatable("ai.modtek.say.all_good")).withStyle(p.chatColor));
        return out;
    }
}
