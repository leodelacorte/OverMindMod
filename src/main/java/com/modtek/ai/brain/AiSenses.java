package com.modtek.ai.brain;

import com.modtek.ai.AiTerminalBlockEntity;
import com.modtek.ai.AiVersion;
import com.modtek.ai.PlantScanner;
import com.modtek.core.machine.Explains;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.chunk.LevelChunk;

import javax.annotation.Nullable;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/** O que a IA sente da base na hora da pergunta: o motivo de cada usina e maquina, e o que o jogador carrega. So olha quando precisa. */
public final class AiSenses {
    /** {@code why} null = trabalhando. {@code resting} = parada sem defeito. */
    public record Machine(Component name, BlockPos pos, @Nullable Component why, boolean starved, boolean resting, int perMinute) {
        public Machine(Component name, BlockPos pos, @Nullable Component why, boolean starved, boolean resting) {
            this(name, pos, why, starved, resting, -1);
        }
    }

    @Nullable
    private final AiTerminalBlockEntity terminal;
    private final int version;
    @Nullable
    public final ServerPlayer player;
    private Map<Long, String> issues;
    private List<Machine> machines;

    public AiSenses(@Nullable AiTerminalBlockEntity terminal, int version, @Nullable ServerPlayer player) {
        this.terminal = terminal;
        this.version = version;
        this.player = player;
    }

    /** Para os testes. */
    public AiSenses(Map<Long, String> issues, List<Machine> machines, @Nullable ServerPlayer player) {
        this(null, 4, player);
        this.issues = issues;
        this.machines = machines;
    }

    /** Ve a base? (o Terminal pode estar em um chunk descarregado) */
    public boolean seesBase() { return issues != null || terminal != null && terminal.getLevel() instanceof ServerLevel; }

    private void look() {
        if (issues != null) return;
        issues = new HashMap<>();
        machines = new ArrayList<>();
        if (terminal == null || !(terminal.getLevel() instanceof ServerLevel level)) return;
        BlockPos c = terminal.getBlockPos();
        int r = PlantScanner.radius(AiVersion.byId(version));
        for (PlantScanner.Found f : PlantScanner.scan(level, c, r)) issues.put(f.pos().asLong(), f.plant().plantIssue());
        for (int cx = c.getX() - r >> 4; cx <= c.getX() + r >> 4; cx++) for (int cz = c.getZ() - r >> 4; cz <= c.getZ() + r >> 4; cz++) {
            LevelChunk chunk = level.getChunkSource().getChunkNow(cx, cz);
            if (chunk == null) continue;
            for (BlockEntity be : chunk.getBlockEntities().values())
                if (be instanceof Explains e && be.getBlockPos().distSqr(c) <= (double) r * r)
                    machines.add(new Machine(be.getBlockState().getBlock().getName(), be.getBlockPos(), e.whyStopped(), e.starved(), e.resting(), e.perMinute()));
        }
        machines.sort(Comparator.comparingDouble(m -> m.pos.distSqr(c)));
    }

    /** Final de ai.modtek.cause.*, "" se esta tudo certo. */
    public String issue(long plant) {
        look();
        return issues.getOrDefault(plant, "");
    }

    public List<Machine> machines() {
        look();
        return machines;
    }

    /** Maquinas paradas com defeito (as sem servico ficam de fora). */
    public List<Machine> stuck() {
        return machines().stream().filter(m -> m.why != null && !m.resting).toList();
    }
}
