package com.modtek.ai;

import com.modtek.datacenter.PcMonitorBlockEntity;
import com.modtek.datacenter.os.OsState;
import com.modtek.machines.MonitoredPlant;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;

import javax.annotation.Nullable;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.Consumer;

/**
 * Executa o que o jogador escreveu para a IA, igual no PC e no Link Neural ("!ia"): uma so checagem de permissao e
 * uma so confirmacao antes de desligar tudo.
 */
public final class AiCommands {
    /** Tempo para responder "sim", em ticks. */
    private static final long CONFIRM_TICKS = 600;

    private record Pending(String network, long until, List<AiAssistant.Reply> replies) {}

    private static final Map<UUID, Pending> PENDING = new ConcurrentHashMap<>();

    private AiCommands() {}

    /** @param at quem pergunta (alcance da busca de sites) @param nearPlayer obras nascem perto do jogador, nao da estacao */
    public static void handle(ServerLevel level, BlockPos at, OsState s, @Nullable AiTerminalBlockEntity t, ServerPlayer player,
                              String text, Consumer<Component> say, boolean nearPlayer) {
        String network = t == null ? s.network() : level.dimension().location() + "|" + t.getBlockPos().asLong();
        long now = level.getGameTime();
        Pending asked = PENDING.remove(player.getUUID());
        if (asked != null && asked.network.equals(network) && now <= asked.until && AiWords.yes(text)) {
            for (AiAssistant.Reply r : asked.replies) if (!run(level, at, s, t, r, player, say, nearPlayer)) return;
            return;
        }
        if (com.modtek.robotics.WorkerRobots.hear(player, t, text, say)) return;
        if (com.modtek.robotics.BodyOrders.hear(player, text, say)) return;
        List<AiAssistant.Reply> replies = AiAssistant.answerAll(text, s.version(), s, t != null ? t.personality() : AiPersonality.ANALYST,
                s.version() < AiPast.VERSION ? new com.modtek.ai.brain.AiMemory() : com.modtek.ai.brain.AiMemory.of(player.getUUID(), network, now), new com.modtek.ai.brain.AiSenses(t, s.version(), player));
        if (s.version() >= AiPast.VERSION) AiPast.habit(AiMemorySavedData.get(level.getServer()), s.network(), replies.get(0).effect(), AiPast.day(level));
        long stops = replies.stream().filter(r -> r.effect() == AiAssistant.Effect.STOP_ONE).count();
        for (int i = 0; i < replies.size(); i++) {
            AiAssistant.Reply r = replies.get(i);
            boolean many = r.effect() == AiAssistant.Effect.STOP_ONE && stops >= 3;                  // "desliga tudo menos o reator" tambem confirma
            if ((many || r.effect() == AiAssistant.Effect.STOP_ALL) && t != null && t.allows(player)) {
                int count = many ? (int) stops : (int) plants(level, t, s.version()).stream().filter(f -> t.controls(f)).count();
                if (count > 0) {
                    PENDING.put(player.getUUID(), new Pending(network, now + CONFIRM_TICKS, List.copyOf(replies.subList(i, replies.size()))));
                    say.accept(Component.translatable("message.modtek.ai.confirm_stop", count).withStyle(ChatFormatting.GOLD));
                    return;
                }
            }
            if (!run(level, at, s, t, r, player, say, nearPlayer)) return;
        }
    }

    /** false = sem permissao: as outras ordens da frase tambem param. */
    private static boolean run(ServerLevel level, BlockPos at, OsState s, @Nullable AiTerminalBlockEntity t, AiAssistant.Reply r,
                            ServerPlayer player, Consumer<Component> say, boolean nearPlayer) {
        if (r.effect().changesNetwork()) {
            if (t == null) {
                say.accept(Component.translatable("text.modtek.ai.terminal_unloaded").withStyle(ChatFormatting.RED));
                return false;
            }
            if (!t.allows(player)) {
                say.accept(denied());
                return false;
            }
        }
        r.lines().forEach(say);
        apply(level, at, s, t, r, player, say, nearPlayer);
        return true;
    }

    private static Component line(String key, Object... args) { return Component.translatable("ai.modtek.tag").append(" ").append(Component.translatable(key, args)); }

    public static Component denied() {
        return Component.translatable("message.modtek.net.denied").withStyle(ChatFormatting.RED);
    }

    private static List<PlantScanner.Found> plants(ServerLevel level, AiTerminalBlockEntity t, int version) {
        return PlantScanner.scan(level, t.getBlockPos(), PlantScanner.radius(AiVersion.byId(version)));
    }

    private static void apply(ServerLevel level, BlockPos at, OsState s, @Nullable AiTerminalBlockEntity t, AiAssistant.Reply r,
                              ServerPlayer player, Consumer<Component> say, boolean nearPlayer) {
        ModNetworkSavedData net = ModNetworkSavedData.get(level.getServer());
        String dim = level.dimension().location().toString();
        long pos = t == null ? 0L : t.getBlockPos().asLong();
        switch (r.effect()) {
            case SHOW_RECIPE -> {
                boolean build = r.blueprintId().endsWith("#3d");
                com.modtek.core.ModNetwork.sendTo(player, new com.modtek.core.ModNetwork.RecipeCardPacket(
                        new net.minecraft.resources.ResourceLocation(r.blueprintId().replace("#3d", "")), Math.max(1, r.index()), build));
            }
            case TOGGLE_AUTO -> t.toggleAutoOptimize();
            case SUGGEST -> {
                if (t == null || t.facts() == null) say.accept(Component.translatable("text.modtek.ai.terminal_unloaded").withStyle(ChatFormatting.RED));
                else AiCompanion.answer(t.facts(), t.personality(), player).forEach(say);
            }
            case QUIET, TALK -> {
                boolean quiet = r.effect() == AiAssistant.Effect.QUIET;
                t.setQuiet(quiet);
                say.accept(Component.translatable(quiet ? "ai.modtek.quiet" : "ai.modtek.talk"));
            }
            case ADD_RULE -> {
                AiRuleEngine.Rule rule = AiRuleEngine.parse(r.blueprintId());
                if (rule != null && !t.addRule(rule)) say.accept(line("ai.modtek.cmd.rule_max", AiRuleEngine.MAX_RULES));
            }
            case LIST_RULES -> {
                if (t == null || t.rules().isEmpty()) {
                    say.accept(line("ai.modtek.cmd.rule_none"));
                } else {
                    for (int i = 0; i < t.rules().size(); i++) say.accept(Component.literal(" " + (i + 1) + ". ").append(t.rules().get(i).describe()));
                }
            }
            case DEL_RULE -> say.accept(line(t.removeRule(r.index()) ? "ai.modtek.cmd.rule_gone" : "ai.modtek.cmd.rule_missing", r.index() + 1));
            case CLEAR_RULES -> {
                t.clearRules();
                say.accept(line("ai.modtek.cmd.rule_clear"));
            }
            case SHOW_MEMORY -> {
                var mem = AiMemorySavedData.get(level.getServer()).recent(s.network(), 8);
                if (mem.isEmpty()) say.accept(line("ai.modtek.cmd.no_incident", s.network()));
                else mem.forEach(m -> say.accept(Component.literal(" • ").append(AiMemorySavedData.read(m))));
            }
            case SEARCH_SITES -> {
                var found = net.search(level, at, r.blueprintId());
                if (found.isEmpty()) {
                    say.accept(Component.translatable("ai.modtek.cmd.no_site"));
                } else {
                    say.accept(Component.translatable("ai.modtek.cmd.sites", found.size()));
                    for (var e : found) {
                        Component lock = Component.translatable(net.isProtected(e.dimension(), e.pos()) ? "ai.modtek.cmd.locked" : "ai.modtek.cmd.public");
                        say.accept(Component.literal(" • tek://" + (e.site() != null ? e.site().domain() : e.name()) + " (v" + e.version() + ".0) ").append(lock));
                    }
                }
            }
            case SET_PASSWORD, CLEAR_PASSWORD -> {
                if (!net.isOwner(dim, pos, player.getUUID())) {
                    say.accept(Component.translatable("message.modtek.net.owner_only").withStyle(ChatFormatting.RED));
                    break;
                }
                boolean set = r.effect() == AiAssistant.Effect.SET_PASSWORD;
                net.setOwner(dim, pos, player.getUUID());
                net.setPassword(dim, pos, set ? r.blueprintId() : "");
                say.accept(Component.translatable(set ? "message.modtek.net.password_on" : "message.modtek.net.password_off").withStyle(ChatFormatting.GREEN));
            }
            case ENTER_PASSWORD -> {
                if (t == null) {
                    say.accept(Component.translatable("text.modtek.ai.terminal_unloaded").withStyle(ChatFormatting.RED));
                    break;
                }
                var login = net.login(dim, pos, player.getUUID(), r.blueprintId(), level.getGameTime());
                say.accept(Component.translatable("message.modtek.net.login." + login.name().toLowerCase(java.util.Locale.ROOT))
                        .withStyle(login == ModNetworkSavedData.Login.OK || login == ModNetworkSavedData.Login.OPEN ? ChatFormatting.GREEN : ChatFormatting.RED));
            }
            case POST_GUESTBOOK -> {
                if (t == null) break;
                net.postMessage(dim, pos, player.getName().getString(), r.blueprintId());
                say.accept(Component.translatable("ai.modtek.cmd.posted"));
            }
            case READ_GUESTBOOK -> {
                if (t == null) break;
                var msgs = net.messages(dim, pos, 8);
                if (msgs.isEmpty()) say.accept(Component.translatable("ai.modtek.cmd.no_note"));
                else msgs.forEach(m -> say.accept(Component.literal(" • " + m)));
            }
            case GREET -> {
                Component past = s.version() < AiPast.VERSION ? null : AiPast.hello(AiMemorySavedData.get(level.getServer()).past(s.network()), AiPast.day(level));
                if (past != null) say.accept(line("ai.modtek.past.hello", past));
            }
            case REMEMBER -> AiPast.tell(AiMemorySavedData.get(level.getServer()).past(s.network()), AiPast.day(level)).forEach(x -> say.accept(line("ai.modtek.past.hello", x)));
            case SET_GOAL -> {
                AiGoals.Ask ask = AiGoals.Ask.load(r.blueprintId());
                if (ask != null) t.setGoal(ask, player).forEach(say);
            }
            case DROP_GOAL -> {
                say.accept(line(t.goal() == null ? "ai.modtek.goal.none" : "ai.modtek.goal.dropped"));
                t.dropGoal();
            }
            case SHOW_GOAL -> {
                if (t == null || t.goal() == null) say.accept(line("ai.modtek.goal.none"));
                else t.goal().lines().forEach(say);
            }
            case FORECAST -> {
                List<AiForecast.Soon> soon = t == null ? List.of() : t.forecast().all();
                if (soon.isEmpty()) say.accept(line("ai.modtek.soon.none"));
                soon.stream().limit(5).forEach(x -> say.accept(line("ai.modtek.past.hello", x.text())));
            }
            case START_ALL, STOP_ALL -> {
                for (PlantScanner.Found f : plants(level, t, s.version())) {
                    if (t.controls(f)) f.plant().plantSetRunning(r.effect() == AiAssistant.Effect.START_ALL);
                }
            }
            case START_ONE, STOP_ONE -> {
                if (r.index() >= 0 && r.index() < s.plants().size() && s.plants().get(r.index()).controllable()
                        && level.getBlockEntity(BlockPos.of(s.plants().get(r.index()).pos())) instanceof MonitoredPlant mp && mp.plantControllable()) {
                    mp.plantSetRunning(r.effect() == AiAssistant.Effect.START_ONE);
                }
            }
            case USE_POWER -> {
                if (r.index() == 1) say.accept(AiPower.describe(t.personality()));
                else say.accept(t.usePower(player));
            }
            case BUILD_STRUCTURE, BUILD_SIM, PAUSE_BUILD, RESUME_BUILD, CANCEL_BUILD, BUILD_STATUS, CAMERA_STATUS, OVERCLOCK ->
                    PcMonitorBlockEntity.handleBuildEffect(level, t, r, player, nearPlayer);
            default -> {}
        }
    }
}
