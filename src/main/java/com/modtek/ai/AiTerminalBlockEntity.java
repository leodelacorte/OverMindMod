package com.modtek.ai;

import javax.annotation.Nonnull;
import javax.annotation.Nullable;

import com.modtek.core.ModBlockEntities;
import com.modtek.datacenter.DataNetwork;
import com.modtek.datacenter.DatacenterRackBlockEntity;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientGamePacketListener;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.MenuProvider;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ContainerData;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;

/**
 * Terminal de IA: ligado ao Data Center pela Fibra Optica. A cada segundo varre o cluster e:
 * <ul>
 * <li><b>Boot</b>: online se ligado, com versao treinada cujo hardware o cluster ainda suporta e racks rodando
 * (versao efetiva = a maior treinada que o hardware atual aguenta);</li>
 * <li><b>Treinar</b>: treina a proxima versao se o cluster atende os requisitos; racks com consumo e calor em
 * dobro; velocidade = 1 + pontos de CPU / 20;</li>
 * <li><b>Publicar</b>: registra a rede em {@link ModNetworkSavedData} (nome, versao, posicao, online, global se
 * houver Antena ativa, roteadores para o Wi-Fi de 64 blocos).</li>
 * </ul>
 */
public class AiTerminalBlockEntity extends BlockEntity implements MenuProvider {
    public static final int DATA_COUNT = 23;
    public static final int F_BOOTED = 1, F_ONLINE = 2, F_TRAINING = 4, F_PUBLISHED = 8, F_ROUTER = 16, F_ANTENNA = 32,
            F_HOT = 64, F_NO_HW = 128;

    private boolean booted, published, autoOptimize;
    private int trained, target, progress;
    /** Auto-Pilot ja avisou que o treino parou por calor (avisa uma vez por aquecimento). */
    private boolean heatPaused;
    private AiPersonality personality = AiPersonality.ANALYST;

    public AiPersonality personality() {
        return personality != null ? personality : AiPersonality.ANALYST;
    }

    /** Um chip de verdade foi encaixado (so entao ele volta ao trocar; a personalidade de fabrica nao vira item). */
    private boolean chipInstalled;
    /** Capricho do chip e do Nucleo feitos a mao (0 = nao sei, vale como bom). */
    private int chipQuality, coreQuality;
    private boolean core;

    public int chipQuality() { return chipInstalled ? chipQuality : 0; }

    /** Poe o Nucleo feito na Bancada Neural: a mente ja acorda na v1 (ou no treino que ela trazia). Falso se ja tem um. */
    public boolean installCore(net.minecraft.world.item.ItemStack s) {
        if (core || trained > 0) return false;
        core = true;
        coreQuality = com.modtek.ai.bench.BenchQuality.of(s);
        trained = Math.max(1, Math.min(AiVersion.V4.ordinal(), s.hasTag() ? s.getTag().getInt(com.modtek.ai.bench.AiCoreItem.TRAINED) : 1));
        booted = true;
        scanTimer = 0;
        setChanged();
        syncMind();
        return true;
    }

    /** Ha um Nucleo na capsula? (o cliente recebe so este sim/nao) */
    public boolean hasMind() { return level != null && level.isClientSide ? mindShown : core || trained > 0; }

    private void syncMind() {
        if (level != null && !level.isClientSide) level.sendBlockUpdated(worldPosition, getBlockState(), getBlockState(), Block.UPDATE_CLIENTS);
    }

    /** O Nucleo de volta, com o que ela aprendeu; vazio num Terminal sem mente. */
    public net.minecraft.world.item.ItemStack takeCore() {
        if (!core && trained == 0) return net.minecraft.world.item.ItemStack.EMPTY;
        net.minecraft.world.item.ItemStack s = com.modtek.ai.bench.BenchQuality.put(new net.minecraft.world.item.ItemStack(com.modtek.core.ModItems.AI_CORE.get()), coreQuality);
        s.getOrCreateTag().putInt(com.modtek.ai.bench.AiCoreItem.TRAINED, Math.max(1, trained));
        core = false;
        trained = 0;
        syncMind();
        return s;
    }

    public void installChip(AiPersonality p, int quality) {
        installChip(p);
        chipQuality = quality;
    }

    public boolean chipInstalled() { return chipInstalled; }

    public void installChip(AiPersonality p) {
        if (!chipInstalled || p != personality) focus = 0;                             // chip novo comeca do zero
        chipInstalled = true;
        setPersonality(p);
    }

    /** Este jogador pode mexer nesta rede? (sem senha: todos; com senha: dono e quem entrou com ela) */
    public boolean allows(Player player) {
        if (!(level instanceof ServerLevel sl)) return true;
        return ModNetworkSavedData.get(sl.getServer()).canControl(dimension(), worldPosition.asLong(), player.getUUID());
    }

    /** Esta rede pode ligar e desligar esta usina? */
    public boolean controls(PlantScanner.Found f) {
        return f.plant().plantControllable() && level instanceof ServerLevel sl
                && !ModNetworkSavedData.get(sl.getServer()).guardedByOther(dimension(), f.pos(), worldPosition);
    }

    private String dimension() { return level.dimension().location().toString(); }

    public void setPersonality(AiPersonality p) {
        this.personality = p != null ? p : AiPersonality.ANALYST;
        setChanged();
        if (level != null && !level.isClientSide) {
            level.sendBlockUpdated(worldPosition, getBlockState(), getBlockState(), Block.UPDATE_ALL);
        }
    }
    @Nullable
    private String customName;
    @Nullable
    private AiSiteDesign site;

    // ---- snapshot do cluster
    private long ram, vram, storage;
    private int cpu, racks, runningRacks, hot, draw, effective, scanTimer, completeRacks, linkTier;
    private float maxTemp;
    private boolean online, router, antenna, lastNoHw;

    // ---- cliente
    private boolean mindShown;

    // ---- telemetria historica e alertas proativos (Fase 2 + Fase 3)
    private final java.util.List<String> eventLogs = new java.util.ArrayList<>();
    private final int[] powerHistory = new int[24];
    private int alertCooldown;
    private int visits;
    private int blackoutTicks;
    private boolean hasUps;
    private int upsPct;
    private int checkpoint;
    private float prevMaxTemp = 25f;

    public int checkpointPct() {
        if (target <= 0) return 0;
        AiVersion t = AiVersion.byId(target);
        return t.trainTicks <= 0 ? 0 : Math.min(100, Math.round(checkpoint * 100f / t.trainTicks));
    }

    /** Calcula o checkpoint automatico (25%, 50%, 75%) salvo no SSD do cluster. */
    public static int computeCheckpoint(int progress, int totalTicks) {
        if (totalTicks <= 0) return 0;
        float frac = progress / (float) totalTicks;
        if (frac >= 0.75f) return Math.round(totalTicks * 0.75f);
        if (frac >= 0.50f) return Math.round(totalTicks * 0.50f);
        if (frac >= 0.25f) return Math.round(totalTicks * 0.25f);
        return 0;
    }
    private final java.util.List<AiRuleEngine.Rule> rules = new java.util.ArrayList<>();

    public java.util.List<AiRuleEngine.Rule> rules() { return rules; }

    public boolean addRule(AiRuleEngine.Rule r) {
        if (rules.size() >= AiRuleEngine.MAX_RULES) return false;
        rules.add(r);
        setChanged();
        return true;
    }

    public boolean removeRule(int idx) {
        if (idx < 0 || idx >= rules.size()) return false;
        rules.remove(idx);
        setChanged();
        return true;
    }

    public void clearRules() {
        rules.clear();
        setChanged();
    }

    private final ContainerData data = new ContainerData() {
        @Override
        public int get(int i) {
            return switch (i) {
                case 0 -> flags();
                case 1 -> trained;
                case 2 -> effective;
                case 3 -> target;
                case 4 -> target == 0 ? 0 : (int) (progress * 1000L / AiVersion.byId(target).trainTicks);
                case 5 -> (int) Math.min(ram, 32_000);
                case 6 -> (int) Math.min(vram, 32_000);
                case 7 -> (int) (storage & 0xFFFF);
                case 8 -> (int) ((storage >>> 16) & 0xFFFF);
                case 9 -> cpu;
                case 10 -> racks;
                case 11 -> runningRacks;
                case 12 -> hot;
                case 13 -> draw;
                case 14 -> Math.round(maxTemp * 10);
                case 15 -> speedTimes10();
                case 16 -> hint();
                case 17 -> overclockSeconds();
                case 18 -> claimed("routine");
                case 19 -> 0;
                case 20 -> com.modtek.simulation.SimulationManager.projectCount();
                case 21 -> focus;
                case 22 -> chipInstalled ? personality().ordinal() + 1 : 0;
                default -> 0;
            };
        }

        @Override
        public void set(int i, int v) {
        }

        @Override
        public int getCount() {
            return DATA_COUNT;
        }
    };

    public AiTerminalBlockEntity(BlockPos pos, BlockState state) {
        super(ModBlockEntities.AI_TERMINAL.get(), pos, state);
    }

    public boolean isOnline() {
        return online;
    }

    // ---- Overclock (Fase 3, item 5): por um tempo a rede acelera as maquinas e os racks esquentam o dobro
    private long overclockUntil, overclockReady;

    public boolean overclocked() {
        return level != null && level.getGameTime() < overclockUntil;
    }

    /** Segundos restantes do Overclock (positivo) ou do descanso (negativo); 0 = pronto. */
    public int overclockSeconds() {
        if (level == null) return 0;
        long now = level.getGameTime();
        return now < overclockUntil ? (int) ((overclockUntil - now) / 20) + 1 : now < overclockReady ? -(int) ((overclockReady - now) / 20) - 1 : 0;
    }

    private int claimed(String pool) {
        return level == null || level.isClientSide ? 0 : DataNetwork.claimed(level, worldPosition, pool);
    }

    // ---- Poder do chip: a IA junta Foco enquanto esta online e gasta tudo de uma vez
    private int focus;

    public int focus() { return focus; }

    /** Solta o poder do chip para este jogador; devolve o que a IA responde. */
    public Component usePower(net.minecraft.server.level.ServerPlayer p) {
        String no = !chipInstalled ? "no_chip" : !online ? "offline" : focus < AiPower.FULL ? "charging" : null;
        if (no != null || p.isSpectator() || !p.isAlive() || !(level instanceof ServerLevel sl))
            return Component.translatable("ai.modtek.power." + (no == null ? "offline" : no), focus * 100 / AiPower.FULL).withStyle(net.minecraft.ChatFormatting.GOLD);
        AiPower.Result r = AiPower.fire(sl, worldPosition, personality(), effective, p);
        if (r.spent()) {
            focus = 0;
            addLog(Component.translatable("ai.modtek.power.log", Component.translatable("ai.modtek.power." + personality().id), p.getName()));
            setChanged();
        }
        return r.text();
    }

    private void startOverclock(Level level, Player player) {
        DataNetwork.Cluster c = DataNetwork.scan(level, worldPosition);
        boolean cooled = c.racks().stream().anyMatch(r -> r.coolers() > 0);
        String no = !online || effective < AiVersion.V3.ordinal() ? "ai" : overclockSeconds() != 0 ? "wait" : !cooled ? "cooler" : maxTemp >= 60f ? "hot" : null;
        if (no != null) {
            player.displayClientMessage(Component.translatable("message.modtek.overclock." + no, Math.abs(overclockSeconds())).withStyle(net.minecraft.ChatFormatting.RED), true);
            return;
        }
        int ticks = com.modtek.core.ModConfig.OVERCLOCK_SECONDS.get() * 20;
        overclockUntil = level.getGameTime() + ticks;
        overclockReady = overclockUntil + ticks * 4L;
        addLog(Component.translatable("ai.modtek.log.oc_on"));
        com.modtek.core.ModSounds.play(level, worldPosition, "gui.open", 0.7f, 1.35f);
        player.displayClientMessage(Component.translatable("message.modtek.overclock.on", ticks / 20).withStyle(net.minecraft.ChatFormatting.AQUA), true);
    }

    /** Sem resfriador ou quente demais, o Overclock cai na hora. */
    private void checkOverclock(Level level, DataNetwork.Cluster c) {
        if (!overclocked()) return;
        boolean cooled = c.racks().stream().anyMatch(r -> r.coolers() > 0);
        if (!online || !cooled || c.overheated() > 0 || maxTemp >= 88f) {
            overclockUntil = 0;
            addLog(Component.translatable("ai.modtek.log.oc_off"));
            announce(level, Component.translatable("message.modtek.overclock.off").withStyle(net.minecraft.ChatFormatting.GOLD));
            return;
        }
        c.racks().forEach(DatacenterRackBlockEntity::markOverclock);
    }

    public AiVersion effectiveVersion() {
        return AiVersion.byId(effective);
    }

    public String networkName() {
        return customName != null ? customName : "IA-" + Integer.toHexString((int) (worldPosition.asLong() & 0xFFFFF)).toUpperCase();
    }

    public AiSiteDesign site() {
        if (site == null) site = AiSiteDesign.defaultFor(networkName());
        return site;
    }

    /** Salvar no editor ja poe no ar. Repetir nunca tira: para isso existe o botao da aba Cluster. */
    public void publishSite(AiSiteDesign newSite) {
        published = true;
        setSite(newSite);
    }

    public boolean published() { return published; }

    public void setSite(AiSiteDesign newSite) {
        site = AiSiteDesign.sanitize(newSite, networkName());
        claimDomain();
        addLog(Component.translatable("ai.modtek.log.site", site.domain()));
        if (level != null && !level.isClientSide) {
            publish(level);
            level.sendBlockUpdated(worldPosition, getBlockState(), getBlockState(), Block.UPDATE_CLIENTS);
        }
        setChanged();
    }

    private void claimDomain() {
        if (!(level instanceof ServerLevel sl)) return;
        String free = ModNetworkSavedData.get(sl.getServer()).uniqueDomain(dimension(), worldPosition.asLong(), site().domain());
        if (free.equals(site.domain())) return;
        site = site.withDomain(free);
        setChanged();
        level.sendBlockUpdated(worldPosition, getBlockState(), getBlockState(), Block.UPDATE_CLIENTS);
    }

    public java.util.List<String> eventLogs() {
        return java.util.List.copyOf(eventLogs);
    }

    public int[] powerHistory() {
        return powerHistory.clone();
    }

    public int visits() {
        return visits;
    }

    public int trainingTarget() {
        return target;
    }

    public int trainingPct() {
        if (target <= 0) return 0;
        int total = AiVersion.byId(target).trainTicks;
        return total <= 0 ? 0 : Math.min(100, Math.round(progress * 100f / total));
    }

    public int trainingEtaSeconds() {
        if (target <= 0) return 0;
        int remaining = Math.max(0, AiVersion.byId(target).trainTicks - progress);
        int perTick = Math.max(1, speedTimes10() / 10);
        return Math.max(1, Math.round(remaining / (float) (perTick * 20)));
    }

    public void addVisit() {
        visits++;
        setChanged();
    }

    public void addLog(Component msg) {
        eventLogs.add(Component.Serializer.toJson(msg));
        while (eventLogs.size() > 12) eventLogs.remove(0);
    }

    public boolean autoOptimize() {
        return autoOptimize;
    }

    public void toggleAutoOptimize() {
        autoOptimize = !autoOptimize;
        setChanged();
    }

    public void setCustomName(String name) {
        customName = name;
        setChanged();
    }

    /** Velocidade de treino x10: (1 + CPU/20) * bonus do cabo * perk do Chip de Personalidade. */
    public int speedTimes10() {
        return Math.round((10 + cpu / 2) * DataNetwork.trainBonus(linkTier) * com.modtek.ai.bench.BenchQuality.scale(personality().trainSpeedMultiplier(), chipQuality) * (coreQuality == 3 ? 1.25f : coreQuality == 2 ? 1.1f : 1f));
    }

    // =============================================================================================
    public void serverTick(Level level) {
        if (--scanTimer <= 0) {
            scanTimer = 20;
            scan(level);
        }
        if (alertCooldown > 0) alertCooldown--;
        if (online && effective >= AiVersion.V2.ordinal() && alertCooldown <= 0) {
            boolean spike = prevMaxTemp >= 50f && maxTemp >= 65f && (maxTemp - prevMaxTemp) >= 6f && hot == 0;
            if (hot > 0 || maxTemp >= 82f || spike) {
                alertCooldown = spike ? 400 : 600;
                Component msg = hot > 0 ? Component.translatable("ai.modtek.log.hot", networkName(), hot)
                        : spike ? Component.translatable("ai.modtek.log.spike", networkName(), Math.round(prevMaxTemp), Math.round(maxTemp))
                        : Component.translatable("ai.modtek.log.warm", networkName(), Math.round(maxTemp));
                if (hot > 0) accident(level, "heat");
                addLog(msg);
                if (level instanceof ServerLevel sl) AiMemorySavedData.get(sl.getServer()).record(networkName(), msg);
                announce(level, msg.copy().withStyle(hot > 0 ? net.minecraft.ChatFormatting.RED : net.minecraft.ChatFormatting.GOLD));
            }
        }
        // Execucao real das regras automaticas "se X entao Y" a cada 2 segundos
        if (online && effective >= AiVersion.V2.ordinal() && !rules.isEmpty() && level.getGameTime() % 40 == 0 && level instanceof ServerLevel sl) {
            evaluateRules(sl);
        }
        if (autoOptimize && online && effective >= AiVersion.V4.ordinal() && level.getGameTime() % 100 == 0
                && level instanceof ServerLevel sl) {
            // Auto-Pilot v4.0: reinicia usinas paradas e protege contra sobrecarga termica
            if (hot > 0) {
                if (target > 0 && !heatPaused) {                              // quente: o treino ja nao avanca; o progresso fica guardado
                    heatPaused = true;
                    addLog(Component.translatable("ai.modtek.log.auto_pause"));
                    announce(level, Component.translatable("text.modtek.ai.autopilot_pause").withStyle(net.minecraft.ChatFormatting.GOLD));
                }
            } else {
                heatPaused = false;
                int started = 0;
                for (PlantScanner.Found f : PlantScanner.scan(sl, worldPosition, PlantScanner.radius(AiVersion.V4))) {
                    if (controls(f) && !f.plant().plantRunning()) {
                        f.plant().plantSetRunning(true);
                        started++;
                    }
                }
                if (started > 0) addLog(Component.translatable("ai.modtek.log.auto_start", started));
            }
        }
        if (target > 0) {
            AiVersion t = AiVersion.byId(target);
            boolean canTrain = t.meets(ram, vram, storage, runningRacks) && runningRacks > 0 && hot == 0;
            if (canTrain) {
                blackoutTicks = 0;
                progress += Math.max(1, speedTimes10() / 10);
                int nextCp = computeCheckpoint(progress, t.trainTicks);
                if (nextCp > checkpoint) {
                    checkpoint = nextCp;
                    Component cpMsg = Component.translatable("ai.modtek.log.checkpoint", Math.round(checkpoint * 100f / t.trainTicks), t.label());
                    addLog(cpMsg);
                    if (level instanceof ServerLevel slCp) AiMemorySavedData.get(slCp.getServer()).record(networkName(), cpMsg);
                    setChanged();
                }
                if (progress >= t.trainTicks) {
                    trained = target;
                    syncMind();
                    target = 0;
                    progress = 0;
                    checkpoint = 0;
                    com.modtek.core.ModSounds.play(level, worldPosition, "matter_synthesizer.done", 0.85f, 1.15f);
                    addLog(Component.translatable("ai.modtek.log.trained", AiVersion.byId(trained).label()));
                    if (level instanceof ServerLevel slMem) {
                        AiMemorySavedData.get(slMem.getServer()).record(networkName(), Component.translatable("ai.modtek.log.trained", AiVersion.byId(trained).label()));
                    }
                    if (trained >= AiVersion.V4.ordinal() && level instanceof ServerLevel sl) {
                        for (Player p : sl.players()) {
                            if (p instanceof net.minecraft.server.level.ServerPlayer sp
                                    && p.distanceToSqr(worldPosition.getX() + .5, worldPosition.getY() + .5, worldPosition.getZ() + .5) < 48 * 48) {
                                com.modtek.core.AdvancementHelper.award(sp, "ai_v4");
                            }
                        }
                    }
                    announce(level, Component.translatable("message.modtek.ai.trained", AiVersion.byId(trained).label()));
                    scan(level);
                }
            } else if (runningRacks == 0 && !hasUps && progress > 0) {
                if (++blackoutTicks >= 100) {
                    blackoutTicks = 0;
                    int saved = Math.min(progress, checkpoint);
                    int lostPct = Math.round((progress - saved) * 100f / Math.max(1, t.trainTicks));
                    progress = saved;
                    Component bMsg = saved > 0 ? Component.translatable("ai.modtek.log.blackout", Math.round(saved * 100f / t.trainTicks), lostPct) : Component.translatable("ai.modtek.log.blackout_all");
                    accident(level, "blackout");
                    addLog(bMsg);
                    if (level instanceof ServerLevel slMem) {
                        AiMemorySavedData.get(slMem.getServer()).record(networkName(), bMsg);
                    }
                    announce(level, bMsg.copy().withStyle(net.minecraft.ChatFormatting.RED));
                    setChanged();
                }
            }
        }
    }

    private final AiCompanion companion = new AiCompanion();
    /** O que a IA viu na ultima olhada; null antes de ligar. */
    @javax.annotation.Nullable
    private AiCompanion.Facts facts;

    @javax.annotation.Nullable
    public AiCompanion.Facts facts() { return facts; }

    public void setQuiet(boolean quiet) {
        companion.quiet = quiet;
        setChanged();
    }

    // ------------------------------------------------------------------ v2 lembra, v4 planeja e preve
    private final AiForecast forecast = new AiForecast();
    @javax.annotation.Nullable
    private AiGoals.Goal goal;
    /** O que ela quis dizer com o dono longe; fala quando ele voltar a ouvir. */
    private final java.util.ArrayDeque<Component> unsaid = new java.util.ArrayDeque<>();

    public AiForecast forecast() { return forecast; }

    @javax.annotation.Nullable
    public AiGoals.Goal goal() { return goal; }

    public void dropGoal() {
        goal = null;
        setChanged();
    }

    /** Faz o plano e devolve ele escrito. */
    public java.util.List<Component> setGoal(AiGoals.Ask ask, @javax.annotation.Nullable net.minecraft.server.level.ServerPlayer owner) {
        AiGoals.World w = world(PlantScanner.scan((ServerLevel) level, worldPosition, PlantScanner.radius(AiVersion.V4)), owner);
        goal = new AiGoals.Goal(ask, AiGoals.plan(ask, w));
        java.util.List<Component> say = goal.second(w);
        setChanged();
        if (!goal.won()) return goal.lines();
        goal = null;
        return say;
    }

    private AiGoals.World world(java.util.List<PlantScanner.Found> found, @javax.annotation.Nullable net.minecraft.server.level.ServerPlayer owner) {
        java.util.Map<String, int[]> blocks = new java.util.HashMap<>();
        long gen = 0;
        int issues = 0;
        for (PlantScanner.Found f : found) {
            float out = f.plant().plantOutput();
            gen += Math.round(out);
            if (!f.plant().plantIssue().isEmpty()) issues++;
            int[] n = blocks.computeIfAbsent(blockId(f), k -> new int[2]);
            n[0]++;
            if (out > 0) n[1]++;
        }
        return new AiGoals.World(gen, issues, blocks, runningRacks, ram, vram, storage, trained, owner);
    }

    private String blockId(PlantScanner.Found f) { return String.valueOf(net.minecraftforge.registries.ForgeRegistries.BLOCKS.getKey(level.getBlockState(f.pos()).getBlock())); }

    private void accident(Level level, String kind) {
        if (effective >= AiPast.VERSION && level instanceof ServerLevel sl) AiPast.accident(AiMemorySavedData.get(sl.getServer()), networkName(), kind, AiPast.day(level));
    }

    /** Um segundo de lembrar, planejar e prever. */
    private void think(ServerLevel sl, java.util.List<PlantScanner.Found> found) {
        if (effective >= AiPast.VERSION) for (PlantScanner.Found f : found) if (f.plant().plantOutput() > 0 && AiPast.built(AiMemorySavedData.get(sl.getServer()), networkName(), blockId(f), AiPast.day(sl))) {
            AiMemorySavedData.get(sl.getServer()).record(networkName(), Component.translatable("ai.modtek.past.first", f.name(), AiPast.day(sl)));
            if (!companion.quiet) unsaid.add(personality().prefix().append(Component.translatable("ai.modtek.past.first_say", f.name())).withStyle(personality().chatColor));
        }
        net.minecraft.server.level.ServerPlayer owner = AiCompanion.listener(sl, this, antenna || router);
        if (effective >= AiGoals.VERSION) {
            forecast.begin((int) (sl.getGameTime() / 20));
            for (PlantScanner.Found f : found) if (f.plant().plantRunning()) f.plant().plantStocks().forEach((k, v) -> forecast.see(f.pos().toShortString(), f.name(), k, v));
            forecast.heat("racks", Component.translatable("ai.modtek.stock.racks"), maxTemp);
            if (hasUps) forecast.see("ups", Component.literal(networkName()), "ups", upsPct);
            forecast.end();
            AiForecast.Soon s = companion.quiet ? null : forecast.warn();
            if (s != null) {
                unsaid.add(personality().prefix().append(s.text()).withStyle(net.minecraft.ChatFormatting.GOLD));
                addLog(s.text());
            }
            if (goal != null) {
                java.util.List<Component> news = goal.second(world(found, owner));
                for (Component c : news) unsaid.add(personality().prefix().append(c).withStyle(personality().chatColor));
                if (goal.won()) {
                    AiMemorySavedData.get(sl.getServer()).record(networkName(), Component.translatable("ai.modtek.goal.won", goal.ask.title()));
                    com.modtek.core.ModSounds.play(sl, worldPosition, "matter_synthesizer.done", 0.8f, 1.3f);
                    goal = null;
                }
            }
        }
        while (unsaid.size() > 6) unsaid.removeFirst();
        if (owner == null || unsaid.isEmpty()) return;
        unsaid.forEach(owner::sendSystemMessage);
        unsaid.clear();
        com.modtek.core.ModSounds.play(sl, worldPosition, "gui.open", 0.35f, 1.5f);
    }

    private boolean canTrainNext() {
        return trained < AiVersion.V4.ordinal() && AiVersion.byId(trained + 1).meets(ram, vram, storage, runningRacks);
    }

    private void scan(Level level) {
        DataNetwork.Cluster c = DataNetwork.scan(level, worldPosition);
        ram = c.ramGb();
        vram = c.vramGb();
        storage = c.storageGb();
        cpu = c.cpuScore();
        racks = c.racks().size();
        runningRacks = c.runningRacks();
        hot = c.overheated();
        completeRacks = c.completeRacks();
        linkTier = c.linkTier();
        draw = c.feDraw();
        prevMaxTemp = maxTemp;
        maxTemp = c.maxTemp();
        router = c.hasLocalRouter();
        antenna = c.hasGlobalAntenna();
        hasUps = c.hasBackupUps();
        upsPct = c.upsPct();
        if (target > 0) c.racks().forEach(DatacenterRackBlockEntity::markTraining);
        checkOverclock(level, c);
        if (online) c.racks().forEach(r -> r.markChip(com.modtek.ai.bench.BenchQuality.scale(personality().rackHeatMultiplier(), chipQuality)));

        int eff = 0;
        for (int v = trained; v >= 1; v--) {
            if (AiVersion.byId(v).meets(ram, vram, storage, runningRacks)) {
                eff = v;
                break;
            }
        }
        effective = eff;
        boolean wasOnline = online;
        online = booted && effective > 0 && runningRacks > 0;
        if (online && chipInstalled) focus = Math.min(AiPower.FULL, focus + AiPower.gain(effective, chipQuality));
        if (online) com.modtek.core.diary.Diary.near(level, worldPosition, "ai");
        if (wasOnline && !online && booted) {
            addLog(Component.translatable("ai.modtek.log.offline"));
            announce(level, Component.translatable("message.modtek.ai.offline"));
        }
        // Sample real FE/t generation history every second
        if (level instanceof ServerLevel sl) {
            int totalGen = 0;
            java.util.List<PlantScanner.Found> found = PlantScanner.scan(sl, worldPosition, PlantScanner.radius(AiVersion.byId(Math.max(1, effective))));
            for (PlantScanner.Found f : found) totalGen += Math.round(f.plant().plantOutput());
            if (online) {
                facts = AiCompanion.facts(sl, this, effective, c, found, canTrainNext());
                AiCompanion.Line say = companion.second(facts);
                if (say != null && say.topic().equals("plant_stopped")) accident(sl, "stopped");
                think(sl, found);
                net.minecraft.server.level.ServerPlayer owner = say == null || companion.quiet ? null : AiCompanion.listener(sl, this, antenna || router);
                if (owner != null) {
                    owner.sendSystemMessage(AiCompanion.text(say, personality(), (int) (level.getGameTime() / 20)));
                    com.modtek.core.ModSounds.play(level, worldPosition, "gui.open", 0.35f, 1.5f);
                }
            }
            System.arraycopy(powerHistory, 1, powerHistory, 0, powerHistory.length - 1);
            powerHistory[powerHistory.length - 1] = totalGen;
        }
        publish(level);
        DataNetwork.updateCables(level, DataNetwork.scan(level, worldPosition));
        BlockState s = getBlockState();
        boolean training = target > 0;
        if (s.getValue(AiTerminalBlock.ONLINE) != online || s.getValue(AiTerminalBlock.TRAINING) != training) {
            level.setBlock(worldPosition, s.setValue(AiTerminalBlock.ONLINE, online).setValue(AiTerminalBlock.TRAINING, training), Block.UPDATE_ALL);
        }
        setChanged();
    }

    private void publish(Level level) {
        if (!(level instanceof ServerLevel sl)) return;
        ModNetworkSavedData saved = ModNetworkSavedData.get(sl.getServer());
        String dim = level.dimension().location().toString();
        if (!published) {
            saved.remove(dim, worldPosition.asLong());
            return;
        }
        claimDomain();
        DataNetwork.Cluster c = DataNetwork.scan(level, worldPosition);
        saved.put(new ModNetworkSavedData.Entry(networkName(), effective, dim, worldPosition.asLong(), online, antenna,
                ModNetworkSavedData.routers(c.routers()), site()));
    }

    /** Terminal quebrado: tira a rede da Internet. */
    public void onBroken() {
        if (level instanceof ServerLevel sl) {
            ModNetworkSavedData.get(sl.getServer()).forget(dimension(), worldPosition.asLong());
        }
    }

    private void announce(Level level, Component msg) {
        for (Player p : level.players()) {
            boolean near = p.distanceToSqr(worldPosition.getX() + .5, worldPosition.getY() + .5, worldPosition.getZ() + .5) < 32 * 32;
            boolean neural = (antenna || router) && com.modtek.surgery.PlayerImplants.has(p, com.modtek.surgery.ImplantType.NEURAL_LINK);
            if (near || neural) {
                p.displayClientMessage(msg, true);
            }
        }
    }

    /**
     * O que falta para a IA ficar online (dica na tela): 0 nada, 1 sem rack ligado, 2 rack incompleto, 3 rack sem
     * energia, 4 racks superaquecidos, 5 falta o Nucleo de IA, 7 hardware abaixo da versao
     * treinada, 8 apertar BOOT.
     */
    private int hint() {
        if (racks == 0) return 1;
        if (runningRacks == 0) return hot > 0 ? 4 : completeRacks == 0 ? 2 : 3;
        if (target > 0 || online) return 0;
        if (trained == 0) return 5;
        if (effective == 0) return 7;
        return booted ? 0 : 8;
    }

    private int flags() {
        int f = 0;
        if (booted) f |= F_BOOTED;
        if (online) f |= F_ONLINE;
        if (target > 0) f |= F_TRAINING;
        if (published) f |= F_PUBLISHED;
        if (router) f |= F_ROUTER;
        if (antenna) f |= F_ANTENNA;
        if (hot > 0) f |= F_HOT;
        if (lastNoHw) f |= F_NO_HW;
        return f;
    }

    /** 0 = Boot/Desligar, 1 = Treinar/Cancelar, 2 = Publicar na Rede. */
    public void pressButton(int id, Player player) {
        if (level == null) return;
        switch (id) {
            case 0 -> {
                booted = !booted;
                com.modtek.core.ModSounds.play(level, worldPosition, booted ? "gui.open" : "gui.close", 0.75f, booted ? 1.15f : 0.9f);
            }
            case 1 -> {
                if (target > 0) {
                    target = 0;
                    progress = 0;
                } else if (trained == 0) {
                    player.displayClientMessage(Component.translatable("message.modtek.ai.no_core").withStyle(net.minecraft.ChatFormatting.GOLD), true);
                } else if (trained >= AiVersion.V4.ordinal()) {
                    player.displayClientMessage(Component.translatable("message.modtek.ai.max"), true);
                } else {
                    AiVersion next = AiVersion.byId(trained + 1);
                    lastNoHw = !next.meets(ram, vram, storage, runningRacks) || runningRacks == 0;
                    if (lastNoHw) {
                        player.displayClientMessage(Component.translatable("message.modtek.ai.no_hw", next.label()), true);
                    } else {
                        target = next.ordinal();
                        progress = 0;
                        com.modtek.core.ModSounds.play(level, worldPosition, "photonic.weave", 0.75f, 1.2f);
                    }
                }
            }
            case 2 -> {
                published = !published;
                level.playSound(null, worldPosition, SoundEvents.UI_BUTTON_CLICK.value(), SoundSource.BLOCKS, 0.6f, 1.2f);
            }
            case 3 -> startOverclock(level, player);
            case 4 -> {
                if (player instanceof net.minecraft.server.level.ServerPlayer sp) {
                    Component c = usePower(sp);
                    sp.sendSystemMessage(c);
                }
                return;                                                              // sem varrer de novo: clicar muito nao carrega mais rapido
            }
            default -> {
            }
        }
        scan(level);
        setChanged();
    }

    // =============================================================================================
    /** O desenho passa do bloco: sem isto ele some quando so a parte de cima esta na tela. */
    @Override
    public net.minecraft.world.phys.AABB getRenderBoundingBox() { return new net.minecraft.world.phys.AABB(worldPosition).inflate(0.4).expandTowards(0, 0.7, 0); }

    @Override
    public Component getDisplayName() {
        return Component.translatable("block.modtek.ai_terminal");
    }

    @Nullable
    @Override
    public AbstractContainerMenu createMenu(int id, Inventory inv, Player player) {
        return new AiTerminalMenu(id, this, data);
    }

    @Override
    protected void saveAdditional(@Nonnull CompoundTag tag) {
        super.saveAdditional(tag);
        tag.putBoolean("Booted", booted);
        tag.putBoolean("Published", published);
        tag.putBoolean("Auto", autoOptimize);
        tag.putInt("Trained", trained);
        tag.putInt("Target", target);
        tag.putInt("Progress", progress);
        tag.putInt("Checkpoint", checkpoint);
        tag.putString("Personality", personality().id);
        tag.putBoolean("Quiet", companion.quiet);
        tag.putBoolean("ChipInstalled", chipInstalled);
        tag.putInt("ChipQ", chipQuality);
        tag.putInt("Focus", focus);
        tag.putBoolean("Core", core);
        tag.putInt("CoreQ", coreQuality);
        if (customName != null) tag.putString("Name", customName);
        if (site != null) tag.put("Site", site.save());
        net.minecraft.nbt.ListTag logTag = new net.minecraft.nbt.ListTag();
        for (String l : eventLogs) logTag.add(net.minecraft.nbt.StringTag.valueOf(l));
        tag.put("Logs", logTag);
        tag.putInt("Visits", visits);
        tag.putLong("OcUntil", overclockUntil);
        tag.putLong("OcReady", overclockReady);
        tag.put("Rules", AiRuleEngine.saveList(rules));
        if (goal != null) tag.put("Goal", goal.save());
    }

    private void evaluateRules(ServerLevel sl) {
        DataNetwork.Cluster c = DataNetwork.scan(sl, worldPosition);
        int gen = 0;
        var plants = PlantScanner.scan(sl, worldPosition, PlantScanner.radius(effectiveVersion()));
        for (PlantScanner.Found f : plants) gen += Math.round(f.plant().plantOutput());
        int netFe = gen - draw;
        boolean isNight = sl.isNight();
        long now = sl.getGameTime();
        int camThreats = DataNetwork.scan(sl, worldPosition).cameras().stream()
                .mapToInt(cam -> cam.hostilesDetected() + cam.intrudersDetected()).sum();
        for (AiRuleEngine.Rule r : rules) {
            boolean cond = AiRuleEngine.matches(r, maxTemp, hot, netFe, isNight, hasUps, camThreats, upsPct);
            boolean edge = cond && !r.lastState;
            r.lastState = cond;
            if (!edge || now - r.lastFiredTick < 100) continue;
            r.lastFiredTick = now;
            boolean on = r.action == AiRuleEngine.Action.START_ALL;
            for (PlantScanner.Found f : plants) {
                if (controls(f)) f.plant().plantSetRunning(on);
            }
            Component msg = Component.translatable("ai.modtek.log.rule", r.describe());
            addLog(msg);
            AiMemorySavedData.get(sl.getServer()).record(networkName(), msg);
            setChanged();
        }
    }

    @Override
    public void load(@Nonnull CompoundTag tag) {
        super.load(tag);
        booted = tag.getBoolean("Booted");
        published = tag.getBoolean("Published");
        autoOptimize = tag.getBoolean("Auto");
        trained = tag.getInt("Trained");
        target = tag.getInt("Target");
        progress = tag.getInt("Progress");
        checkpoint = tag.getInt("Checkpoint");
        personality = AiPersonality.byId(tag.getString("Personality"));
        companion.quiet = tag.getBoolean("Quiet");
        chipInstalled = tag.contains("ChipInstalled") ? tag.getBoolean("ChipInstalled") : personality != AiPersonality.ANALYST;
        chipQuality = tag.getInt("ChipQ");
        focus = Math.max(0, Math.min(AiPower.FULL, tag.getInt("Focus")));
        core = tag.getBoolean("Core");
        coreQuality = tag.getInt("CoreQ");
        customName = tag.contains("Name") ? tag.getString("Name") : null;
        site = tag.contains("Site") ? AiSiteDesign.load(tag.getCompound("Site"), networkName()) : null;
        eventLogs.clear();
        for (net.minecraft.nbt.Tag raw : tag.getList("Logs", net.minecraft.nbt.Tag.TAG_STRING)) {
            eventLogs.add(raw.getAsString());
        }
        visits = tag.getInt("Visits");
        overclockUntil = tag.getLong("OcUntil");
        overclockReady = tag.getLong("OcReady");
        rules.clear();
        goal = tag.contains("Goal") ? AiGoals.Goal.load(tag.getCompound("Goal")) : null;
        rules.addAll(AiRuleEngine.loadList(tag.getList("Rules", net.minecraft.nbt.Tag.TAG_COMPOUND)));
    }

    @Override
    public CompoundTag getUpdateTag() {
        CompoundTag tag = super.getUpdateTag();
        if (customName != null) tag.putString("Name", customName);
        tag.put("Site", site().save());
        tag.putBoolean("Mind", hasMind());
        return tag;
    }

    @Override
    public void handleUpdateTag(CompoundTag tag) {
        mindShown = tag.getBoolean("Mind");
        customName = tag.contains("Name") ? tag.getString("Name") : null;
        site = tag.contains("Site") ? AiSiteDesign.load(tag.getCompound("Site"), networkName()) : AiSiteDesign.defaultFor(networkName());
    }

    @Override
    public void onDataPacket(net.minecraft.network.Connection net, ClientboundBlockEntityDataPacket pkt) {
        if (pkt.getTag() != null) handleUpdateTag(pkt.getTag());
    }

    @Nullable
    @Override
    public Packet<ClientGamePacketListener> getUpdatePacket() {
        return ClientboundBlockEntityDataPacket.create(this);
    }
}
