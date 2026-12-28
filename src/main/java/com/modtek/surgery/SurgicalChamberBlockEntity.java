package com.modtek.surgery;

import com.modtek.ai.AiTerminalBlockEntity;
import com.modtek.ai.ModNetworkSavedData;
import com.modtek.core.AdvancementHelper;
import com.modtek.core.ModBlockEntities;
import com.modtek.core.ModNetwork;
import com.modtek.core.ModParticles;
import com.modtek.core.ModSounds;
import com.modtek.core.energy.MachineEnergyStorage;
import com.modtek.datacenter.DataNetwork;
import com.modtek.datacenter.DatacenterRackBlockEntity;
import com.modtek.machines.supercritical.SupercriticalPartBlock;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientGamePacketListener;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.Containers;
import net.minecraft.world.MenuProvider;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ContainerData;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.common.capabilities.Capability;
import net.minecraftforge.common.capabilities.ForgeCapabilities;
import net.minecraftforge.common.util.LazyOptional;
import net.minecraftforge.energy.IEnergyStorage;

import javax.annotation.Nonnull;
import javax.annotation.Nullable;
import java.util.UUID;

/**
 * Controlador da Camara Cirurgica (Fase 4). A IA do Data-Center opera:
 * <ol>
 * <li>ESCANEAMENTO (3 s): a luz varre o paciente;</li>
 * <li>SEDACAO (2 s): visao escurece, paciente imobilizado no centro;</li>
 * <li>OPERACAO (duracao do chip): os 2 Bracos de Precisao trabalham na cabeca, gastando a energia do chip aos poucos
 *     (sem energia a operacao pausa, nao falha);</li>
 * <li>FECHAMENTO (2 s) e resultado.</li>
 * </ol>
 * Precisao = CPU do cluster vs exigida e folga de temperatura dos racks. Ela define a calibracao do chip (60-100) e a
 * chance de complicacao (ate 35%: o paciente se machuca, fica nauseado e o chip volta inteiro, nada se perde).
 * Sair da camara aborta e devolve o chip. Remover um chip tambem e uma operacao (mais curta).
 */
public class SurgicalChamberBlockEntity extends BlockEntity implements MenuProvider, com.modtek.core.machine.LitMultiblock {
    public static final int CAPACITY = 200_000, MAX_RECEIVE = 8_000;
    public static final int IDLE = 0, SCAN = 1, SEDATE = 2, OPERATE = 3, CLOSE = 4;
    private static final int SCAN_T = 60, SEDATE_T = 40, CLOSE_T = 40;

    private final MachineEnergyStorage energy = new MachineEnergyStorage(CAPACITY, MAX_RECEIVE, this::setChanged);
    private final LazyOptional<IEnergyStorage> energyCap = LazyOptional.of(() -> energy);

    private boolean formed;
    private int stage = IDLE, timer, stageLen, checkTimer;
    private boolean removing, paused;
    @Nullable
    private UUID patient;
    @Nullable
    private ImplantType target;
    private ItemStack chip = ItemStack.EMPTY;
    private float precision = 1f;
    // cliente
    private int clientStage;
    private float clientProgress, armOut, prevArmOut;

    public SurgicalChamberBlockEntity(BlockPos pos, BlockState state) {
        super(ModBlockEntities.SURGICAL_CHAMBER.get(), pos, state);
    }

    public Direction facing() {
        return getBlockState().getValue(SurgicalChamberBlock.FACING);
    }

    public BlockPos patientCell() {
        return SurgicalStructure.patientCell(worldPosition, facing());
    }

    public boolean isFormed() {
        return formed;
    }

    public int storedEnergy() {
        return energy.getEnergyStored();
    }

    // =============================================================================================
    // O que o Data-Center oferece agora
    // =============================================================================================
    public record Report(boolean ai, int cpu, int coolers, float maxTemp) {}

    public Report report(ServerLevel level) {
        DataNetwork.Cluster c = DataNetwork.scan(level, worldPosition);
        int coolers = 0;
        for (DatacenterRackBlockEntity r : c.racks()) if (r.isRunning()) coolers += r.coolers();
        return new Report(hasAiV3(level), c.cpuScore(), coolers, c.racks().isEmpty() ? 0f : c.maxTemp());
    }

    public boolean hasAiV3(ServerLevel level) {
        for (AiTerminalBlockEntity t : DataNetwork.scan(level, worldPosition).terminals()) {
            if (t.isOnline() && t.effectiveVersion().ordinal() >= 3) return true;
        }
        ModNetworkSavedData.Entry e = ModNetworkSavedData.get(level.getServer()).reachable(level, worldPosition);
        return e != null && e.online() && e.version() >= 3;
    }

    public boolean inside(Player p) {
        BlockPos c = patientCell();
        return new AABB(c).inflate(0.2, 0, 0.2).expandTowards(0, 1, 0).contains(p.position());
    }

    /** Precisao 0..1: CPU acima de 1,5x a exigida = 100%; racks quentes perto do limite derrubam. */
    public static float precision(ImplantType t, Report r) {
        float cpu = Mth.clamp(r.cpu() / (t.cpu * 1.5f), 0f, 1f);
        float temp = Mth.clamp((t.maxTemp - r.maxTemp()) / 15f, 0f, 1f);
        return Mth.clamp(0.55f * cpu + 0.45f * temp, 0f, 1f);
    }

    /** Motivo que impede a operacao, ou null se pode operar. */
    @Nullable
    public Component blocker(ServerPlayer p, ImplantType t, boolean remove) {
        if (!(level instanceof ServerLevel sl)) return Component.literal("?");
        if (stage != IDLE) return Component.translatable("surgery.modtek.busy");
        if (!formed) return Component.translatable("surgery.modtek.not_formed");
        if (!inside(p)) return Component.translatable("surgery.modtek.not_inside");
        Report r = report(sl);
        if (!r.ai()) return Component.translatable("surgery.modtek.no_ai");
        if (remove) {
            if (!PlayerImplants.has(p, t)) return Component.translatable("surgery.modtek.not_installed");
            return energy.getEnergyStored() < removeFe(t) ? Component.translatable("surgery.modtek.no_energy", removeFe(t)) : null;
        }
        if (PlayerImplants.has(p, t)) return Component.translatable("surgery.modtek.already");
        if (PlayerImplants.load(p) + t.load > ImplantType.MAX_LOAD) return Component.translatable("surgery.modtek.load", PlayerImplants.load(p), t.load, ImplantType.MAX_LOAD);
        if (!p.isCreative() && findChip(p, t) < 0) return Component.translatable("surgery.modtek.no_chip");
        if (r.cpu() < t.cpu) return Component.translatable("surgery.modtek.cpu", r.cpu(), t.cpu);
        if (r.coolers() < t.coolers) return Component.translatable("surgery.modtek.coolers", r.coolers(), t.coolers);
        if (r.maxTemp() > t.maxTemp) return Component.translatable("surgery.modtek.hot", Math.round(r.maxTemp()), Math.round(t.maxTemp));
        if (energy.getEnergyStored() < t.fe / 4) return Component.translatable("surgery.modtek.no_energy", t.fe);
        return null;
    }

    private static int removeFe(ImplantType t) {
        return t.fe / 4;
    }

    private static int findChip(Player p, ImplantType t) {
        for (int i = 0; i < p.getInventory().getContainerSize(); i++) {
            if (p.getInventory().getItem(i).getItem() instanceof ImplantItem it && it.type == t) return i;
        }
        return -1;
    }

    /** Comeca a operacao (chamado pelo menu). */
    public void start(ServerPlayer p, ImplantType t, boolean remove) {
        Component why = blocker(p, t, remove);
        if (why != null) {
            p.displayClientMessage(why.copy().withStyle(ChatFormatting.RED), true);
            return;
        }
        if (!remove) {
            int slot = findChip(p, t);
            chip = slot >= 0 ? p.getInventory().removeItem(slot, 1) : new ItemStack(SurgicalChamberMenu.implantItem(t));
            precision = precision(t, report((ServerLevel) level));
        } else {
            chip = ItemStack.EMPTY;
            precision = 1f;
        }
        patient = p.getUUID();
        target = t;
        removing = remove;
        setStage(SCAN, SCAN_T);
        p.closeContainer();
        SurgeryScene.show(p, SurgeryScene.IMPLANT, patientCell(), Vec3.atLowerCornerOf(facing().getNormal()), t.ordinal() | (remove ? 256 : 0), SCAN_T + SEDATE_T + t.ticks + CLOSE_T);
        level.playSound(null, worldPosition, ModSounds.get("surgery.start"), SoundSource.BLOCKS, 1f, 1f);
        p.displayClientMessage(Component.translatable(remove ? "surgery.modtek.start_remove" : "surgery.modtek.start",
                t.displayName(), Math.round(precision * 100)).withStyle(ChatFormatting.AQUA), true);
    }

    private void setStage(int s, int len) {
        stage = s;
        timer = 0;
        stageLen = len;
        sync();
    }

    // =============================================================================================
    // Servidor
    // =============================================================================================
    public void serverTick(ServerLevel level) {
        if (++checkTimer >= 40) {
            checkTimer = 0;
            boolean ok = SurgicalStructure.firstWrong(level, worldPosition, facing()) == null;
            if (ok != formed) setFormed(ok);
        }
        if (stage == IDLE) return;
        ServerPlayer p = patient == null ? null : (ServerPlayer) level.getPlayerByUUID(patient);
        if (p == null || !formed || p.isDeadOrDying() || p.distanceToSqr(Vec3.atBottomCenterOf(patientCell())) > 2.5) {
            abort(level, p, "surgery.modtek.abort_left");
            return;
        }
        hold(p);
        if (stage == OPERATE && target != null) {
            int fe = removing ? Math.max(1, removeFe(target) / stageLen) : Math.max(1, Mth.ceil(target.fe / (float) stageLen));
            paused = !energy.consume(fe);
            if (paused) {
                if (timer % 40 == 0) p.displayClientMessage(Component.translatable("surgery.modtek.paused").withStyle(ChatFormatting.GOLD), true);
                if (level.getGameTime() % 10 == 0) sync();
                return;
            }
        }
        if (++timer < stageLen) {
            if (timer % 10 == 0) sync();
            return;
        }
        switch (stage) {
            case SCAN -> {
                setStage(SEDATE, SEDATE_T);
            }
            case SEDATE -> setStage(OPERATE, target == null ? 100 : (removing ? target.ticks / 2 : target.ticks));
            case OPERATE -> setStage(CLOSE, CLOSE_T);
            default -> finish(level, p);
        }
    }

    /** Mantem o paciente parado no centro da camara. */
    private void hold(ServerPlayer p) {
        Vec3 c = Vec3.atBottomCenterOf(patientCell());
        p.setDeltaMovement(Vec3.ZERO);
        if (p.position().distanceToSqr(c) > 0.04) p.teleportTo(c.x, c.y, c.z);
        p.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 10, 6, false, false));
    }

    private void finish(ServerLevel level, ServerPlayer p) {
        ImplantType t = target;
        int result = 100;
        if (t != null && removing) {
            PlayerImplants.set(p, t, false);
            give(p, new ItemStack(SurgicalChamberMenu.implantItem(t)));
            p.displayClientMessage(Component.translatable("surgery.modtek.removed", t.displayName()).withStyle(ChatFormatting.AQUA), true);
            level.playSound(null, worldPosition, ModSounds.get("surgery.done"), SoundSource.BLOCKS, 1f, 0.9f);
        } else if (t != null) {
            float risk = (1f - precision) * 0.35f;
            if (level.random.nextFloat() < risk) {
                give(p, chip);
                result = 0;
                SurgeryScene.stop(p);
                p.hurt(level.damageSources().magic(), 4f);
                p.addEffect(new MobEffectInstance(MobEffects.CONFUSION, 200, 0));
                p.displayClientMessage(Component.translatable("surgery.modtek.complication", Math.round(risk * 100)).withStyle(ChatFormatting.RED), false);
                level.playSound(null, worldPosition, ModSounds.get("surgery.fail"), SoundSource.BLOCKS, 1f, 1f);
            } else {
                int calib = Math.round(60 + 40 * precision);
                PlayerImplants.data(p).install(t, calib);
                result = calib;
                p.addEffect(new MobEffectInstance(MobEffects.REGENERATION, 200, 1));
                p.displayClientMessage(Component.translatable("surgery.modtek.success", t.displayName(), calib).withStyle(ChatFormatting.GREEN), false);
                level.playSound(null, worldPosition, ModSounds.get("surgery.done"), SoundSource.BLOCKS, 1f, 1.1f);
                com.modtek.core.diary.Diary.event(p, "implant");
                if (t.pillar()) com.modtek.core.diary.Diary.event(p, "pillar");
            }
        }
        ModNetwork.sendTo(p, ModNetwork.SyncImplantsPacket.of(p));
        SurgeryScene.show(p, SurgeryScene.RESULT, patientCell(), Vec3.atLowerCornerOf(facing().getNormal()), result | (t == null ? 0 : t.ordinal() << 8) | (removing ? 1 << 16 : 0), 60);
        reset();
    }

    private void abort(ServerLevel level, @Nullable ServerPlayer p, String why) {
        if (!chip.isEmpty()) {
            if (p != null) give(p, chip);
            else Containers.dropItemStack(level, worldPosition.getX() + .5, worldPosition.getY() + 1.2, worldPosition.getZ() + .5, chip);
        }
        if (p != null) {
            SurgeryScene.stop(p);
            p.removeEffect(MobEffects.BLINDNESS);
            p.displayClientMessage(Component.translatable(why).withStyle(ChatFormatting.GOLD), true);
        }
        com.modtek.core.ModSounds.play(level, worldPosition, "surgery.done", 0.8f, 1.0f);
        reset();
    }

    private void give(ServerPlayer p, ItemStack s) {
        if (!s.isEmpty() && !p.getInventory().add(s.copy())) p.drop(s.copy(), false);
    }

    private void reset() {
        stage = IDLE;
        timer = stageLen = 0;
        patient = null;
        target = null;
        chip = ItemStack.EMPTY;
        paused = false;
        sync();
    }

    private void setFormed(boolean value) {
        formed = value;
        Level lvl = level;
        if (lvl == null) return;
        if (value) com.modtek.core.diary.Diary.near(lvl, worldPosition, "surgery");
        lvl.setBlock(worldPosition, getBlockState().setValue(SurgicalChamberBlock.FORMED, value), Block.UPDATE_ALL);
        SurgicalStructure.forEach(worldPosition, facing(), (p, want) -> {
            BlockState s = lvl.getBlockState(p);
            if (want != null && s.hasProperty(SupercriticalPartBlock.FORMED) && s.getValue(SupercriticalPartBlock.FORMED) != value) {
                lvl.setBlock(p, s.setValue(SupercriticalPartBlock.FORMED, value), Block.UPDATE_ALL);
            }
        });
        if (!value && stage != IDLE && lvl instanceof ServerLevel sl) {
            abort(sl, patient == null ? null : (ServerPlayer) sl.getPlayerByUUID(patient), "surgery.modtek.abort_broken");
        }
        sync();
    }

    /** Quebrou o controlador no meio da operacao: devolve tudo. */
    public void onBroken() {
        if (level instanceof ServerLevel sl) {
            if (stage != IDLE) abort(sl, patient == null ? null : (ServerPlayer) sl.getPlayerByUUID(patient), "surgery.modtek.abort_broken");
            if (formed) setFormed(false);
        }
    }

    // =============================================================================================
    // Cliente: progresso, bracos, faiscas e som
    // =============================================================================================
    /** Momento (tempo do jogo) em que o ultimo chip foi instalado: clarao no renderizador. */
    private long installFlash = -1000;
    private int lastClientStage;

    public float installFlash(float pt) {
        return level == null ? 0f : net.minecraft.util.Mth.clamp(1f - (level.getGameTime() + pt - installFlash) / 16f, 0f, 1f);
    }

    public void clientTick(Level level) {
        if (lastClientStage == OPERATE && clientStage == CLOSE && !paused) {              // operacao terminou: chip instalado
            installFlash = level.getGameTime();
            Vec3 c = Vec3.atBottomCenterOf(patientCell());
            for (int k = 0; k < 24; k++) {                                                   // espiral de brilhos subindo pelo corpo
                double a = k * 0.55, y = 0.1 + k * 0.075;
                level.addParticle(ModParticles.GLINT.get(), c.x + Math.cos(a) * .45, c.y + y, c.z + Math.sin(a) * .45, 0, 0.035, 0);
            }
        }
        lastClientStage = clientStage;
        prevArmOut = armOut;
        float want = clientStage == OPERATE ? 1f : clientStage == SCAN || clientStage == CLOSE ? 0.35f : 0f;
        armOut += (want - armOut) * 0.08f;
        if (stageLen > 0 && !paused) clientProgress = Math.min(1f, clientProgress + 1f / stageLen);
        com.modtek.core.client.MachineSounds.tick(this, "surgery", patientCell(),
                clientStage == OPERATE && !paused ? 1f : clientStage != IDLE ? 0.35f : 0f, 0.9f, 0.9f, 1.1f);
        com.modtek.core.machine.LitMultiblock.update(this);
        if (clientStage == OPERATE && !paused && level.random.nextInt(3) == 0) {
            Vec3 head = Vec3.atBottomCenterOf(patientCell()).add(0, 1.55, 0);
            level.addParticle(level.random.nextInt(4) == 0 ? ModParticles.DATA_PIXEL.get() : ModParticles.ARC_SPARK.get(),
                    head.x + (level.random.nextDouble() - .5) * .4, head.y + level.random.nextDouble() * .2, head.z + (level.random.nextDouble() - .5) * .4,
                    0, 0.01, 0);
        }
    }

    public int clientStage() {
        return clientStage;
    }

    public float clientProgress() {
        return clientProgress;
    }

    /** 0 (recolhido) .. 1 (na cabeca do paciente), suavizado. */
    public float armOut(float pt) {
        return Mth.lerp(pt, prevArmOut, armOut);
    }

    public boolean clientPaused() {
        return paused;
    }

    // =============================================================================================
    // Menu, capabilities, NBT e sincronia
    // =============================================================================================
    @Override
    public Component getDisplayName() {
        return Component.translatable("block.modtek.surgical_chamber");
    }

    @Nullable
    @Override
    public AbstractContainerMenu createMenu(int id, Inventory inv, Player player) {
        return new SurgicalChamberMenu(id, this, dataFor(player));
    }

    /** Dados da tela, calculados para o jogador que abriu (paciente dentro, carga neural dele). */
    private ContainerData dataFor(Player player) {
        return new ContainerData() {
            Report cached;
            long at = -1;

            private Report r() {
                if (level instanceof ServerLevel sl && level.getGameTime() != at) {
                    cached = report(sl);
                    at = level.getGameTime();
                }
                return cached == null ? new Report(false, 0, 0, 0f) : cached;
            }

            @Override
            public int get(int i) {
                return switch (i) {
                    case 0 -> energy.getEnergyStored() & 0xFFFF;
                    case 1 -> energy.getEnergyStored() >>> 16;
                    case 2 -> formed ? 1 : 0;
                    case 3 -> r().ai() ? 1 : 0;
                    case 4 -> r().cpu();
                    case 5 -> r().coolers();
                    case 6 -> Math.round(r().maxTemp() * 10);
                    case 7 -> inside(player) ? 1 : 0;
                    case 8 -> stage;
                    case 9 -> stageLen <= 0 ? 0 : Math.round(1000f * timer / stageLen);
                    case 10 -> target == null ? -1 : target.ordinal();
                    case 11 -> paused ? 1 : 0;
                    default -> 0;
                };
            }

            @Override
            public void set(int i, int v) {}

            @Override
            public int getCount() {
                return SurgicalChamberMenu.DATA_COUNT;
            }
        };
    }

    @Nonnull
    @Override
    public <T> LazyOptional<T> getCapability(@Nonnull Capability<T> cap, @Nullable Direction side) {
        if (cap == ForgeCapabilities.ENERGY) return energyCap.cast();
        return super.getCapability(cap, side);
    }

    @Override
    public void invalidateCaps() {
        super.invalidateCaps();
        energyCap.invalidate();
    }

    private void sync() {
        setChanged();
        if (level != null && !level.isClientSide) level.sendBlockUpdated(worldPosition, getBlockState(), getBlockState(), Block.UPDATE_CLIENTS);
    }

    @Override
    protected void saveAdditional(CompoundTag tag) {
        super.saveAdditional(tag);
        tag.putInt("Energy", energy.getEnergyStored());
        tag.putBoolean("Formed", formed);
        if (!chip.isEmpty()) tag.put("Chip", chip.save(new CompoundTag()));   // operacao interrompida: devolvido no load
    }

    @Override
    public void load(CompoundTag tag) {
        super.load(tag);
        energy.setStored(tag.getInt("Energy"));
        formed = tag.getBoolean("Formed");
        chip = tag.contains("Chip") ? ItemStack.of(tag.getCompound("Chip")) : ItemStack.EMPTY;   // devolvido em onLoad
    }

    @Override
    public void onLoad() {
        super.onLoad();
        if (level instanceof ServerLevel sl && !chip.isEmpty() && stage == IDLE) {   // servidor caiu no meio da cirurgia
            Containers.dropItemStack(sl, worldPosition.getX() + .5, worldPosition.getY() + 1.2, worldPosition.getZ() + .5, chip);
            chip = ItemStack.EMPTY;
            setChanged();
        }
    }

    @Override
    public CompoundTag getUpdateTag() {
        CompoundTag t = super.getUpdateTag();
        t.putBoolean("Formed", formed);
        t.putInt("Stage", stage);
        t.putInt("Len", stageLen);
        t.putFloat("Prog", stageLen <= 0 ? 0 : timer / (float) stageLen);
        t.putBoolean("Paused", paused);
        return t;
    }

    @Override
    public void handleUpdateTag(CompoundTag t) {
        formed = t.getBoolean("Formed");
        clientStage = t.getInt("Stage");
        stageLen = t.getInt("Len");
        clientProgress = t.getFloat("Prog");
        paused = t.getBoolean("Paused");
    }

    @Nullable
    @Override
    public Packet<ClientGamePacketListener> getUpdatePacket() {
        return ClientboundBlockEntityDataPacket.create(this);
    }

    @Override
    public void onDataPacket(net.minecraft.network.Connection net, ClientboundBlockEntityDataPacket pkt) {
        if (pkt.getTag() != null) handleUpdateTag(pkt.getTag());
    }

    @Override
    public AABB getRenderBoundingBox() {
        return new AABB(worldPosition).inflate(3);
    }

    /** Luz no mundo (area 4 da lista nova): intensidade com que a maquina esta trabalhando, vista no cliente. */
    @Override
    public int shellLight() {
        return clientStage == OPERATE ? 12 : clientStage != IDLE ? 6 : 0;
    }
}
