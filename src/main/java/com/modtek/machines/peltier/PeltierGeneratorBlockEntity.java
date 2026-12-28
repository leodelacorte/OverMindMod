package com.modtek.machines.peltier;

import com.modtek.machines.MonitoredPlant;

import javax.annotation.Nonnull;
import javax.annotation.Nullable;

import com.modtek.core.ModBlockEntities;
import com.modtek.core.energy.MachineEnergyStorage;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientGamePacketListener;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.MenuProvider;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ContainerData;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraftforge.common.capabilities.Capability;
import net.minecraftforge.common.capabilities.ForgeCapabilities;
import net.minecraftforge.common.util.LazyOptional;
import net.minecraftforge.energy.IEnergyStorage;

/**
 * Celula Termoeletrica (Peltier) 1x1. Frente = entrada quente, tras = radiador frio, lateral esquerda (de quem olha
 * a frente) = saida de FE. Mecanica em docs/GERADORES_ENERGIA.md.
 *
 * <p>Sem placas nem slots: a conversao termoeletrica ja faz parte do bloco. Encostou quente na frente e frio atras,
 * gera {@code FE/t = K x deltaT} na hora. A progressao vem do ambiente (fontes melhores), nao de upgrade interno.
 *
 * <p>Fisica: o nucleo puxa calor do lado quente para o frio ({@code G x (T_quente - T_fria)}); o radiador devolve
 * {@code D x (T_fria - T_base)} para a fonte fria. Sem dissipacao (ar) T_fria sobe ate encostar em T_quente
 * (equilibrio termico, ~12 s) e a geracao cai a 0. Nada quebra: se o frio secar ou esquentar, deltaT empata e a
 * celula so para ate voce resfriar de novo.
 *
 * <p>Fontes frias que se gastam (agua parada, neve, gelo, gelo compactado) aguentam um fluxo de calor maximo; acima
 * dele fervem/derretem. A ventoinha traseira (10 FE/t) dissipa mais e dobra essa tolerancia.
 */
public class PeltierGeneratorBlockEntity extends BlockEntity implements MenuProvider, MonitoredPlant, com.modtek.core.machine.Configurable {
    public static final int BUFFER = 32_000, MAX_PUSH = 4_096;
    /** Condutancia do nucleo, capacidade termica do lado frio e fator de conversao (FE/t por grau C). */
    private static final float G = 25f, C = 80f, K = 0.21f;
    /** Teto de geracao da celula (cogeracao com radiador da Era 2). */
    public static final float MAX_OUTPUT = 220f;
    public static final float BOIL_TEMP = 100f;
    public static final int FAN_COST = 10;
    private static final float FAN_BOOST = 1.35f, FAN_TOLERANCE = 2.25f;

    public static final int CAP_CONTINUOUS = 0, CAP_PEAK = 1;
    /** Status da fonte fria mostrado na tela. */
    public static final int ST_STABLE = 0, ST_SATURATING = 1, ST_BOILING = 2, ST_MELTING = 3, ST_NO_HEAT = 4;

    private final MachineEnergyStorage energy = new MachineEnergyStorage(BUFFER, 0, this::setChanged);
    private final LazyOptional<IEnergyStorage> energyCap = LazyOptional.of(() -> new IEnergyStorage() {
        @Override public int receiveEnergy(int max, boolean sim) { return 0; }
        @Override public int extractEnergy(int max, boolean sim) {
            int got = Math.min(max, energy.getEnergyStored());
            if (!sim && got > 0) energy.consume(got);
            return got;
        }
        @Override public int getEnergyStored() { return energy.getEnergyStored(); }
        @Override public int getMaxEnergyStored() { return energy.getMaxEnergyStored(); }
        @Override public boolean canExtract() { return true; }
        @Override public boolean canReceive() { return false; }
    });

    // ---- estado (salvo)
    private boolean fanOn;
    private int capMode = CAP_CONTINUOUS;
    private boolean discharging;
    protected float tHot = 25f, tCold = 25f;
    private int consumeTicks;
    private float energyRemainder;

    // ---- estado calculado (tela)
    protected float output;          // FE/t gerados (bruto)
    private boolean fanRunning;
    private int pushed;              // FE/t entregues no ultimo tick
    private boolean connected;
    private PeltierSources.Hot hotSource = PeltierSources.Hot.NONE;
    private PeltierSources.Cold coldSource = PeltierSources.Cold.AIR;
    private int coldStatus = ST_NO_HEAT;
    private int coldSeconds;         // segundos ate ferver/derreter
    private int syncTimer;

    // ---- cliente (animacao)
    private boolean clientFan;
    private float fanAngle, prevFanAngle;
    private float shownOutput, prevShownOutput, shownHot, prevShownHot, shownCold, prevShownCold;

    public static final int DATA_COUNT = 14;
    private final ContainerData data = new ContainerData() {
        @Override
        public int get(int i) {
            return switch (i) {
                case 0 -> Math.round(tHot);
                case 1 -> Math.round(tCold);
                case 2 -> Math.round(output * 10);
                case 3 -> energy.getEnergyStored() & 0xFFFF;
                case 4 -> energy.getEnergyStored() >>> 16;
                case 5 -> fanOn ? (fanRunning ? 2 : 1) : 0;
                case 6 -> capMode;
                case 7 -> coldStatus;
                case 8 -> hotSource.ordinal();
                case 9 -> coldSource.ordinal();
                case 10 -> pushed;
                case 11 -> coldSeconds;
                case 12 -> connected ? 1 : 0;
                case 13 -> Math.round(coldSource.base);
                default -> 0;
            };
        }

        @Override
        public void set(int i, int value) {
        }

        @Override
        public int getCount() {
            return DATA_COUNT;
        }
    };

    public PeltierGeneratorBlockEntity(BlockPos pos, BlockState state) {
        super(ModBlockEntities.PELTIER_GENERATOR.get(), pos, state);
    }

    public ContainerData data() {
        return data;
    }

    // =============================================================================================
    // Botoes da tela (AbstractContainerMenu.clickMenuButton)
    // =============================================================================================
    /** 0 ventoinha traseira (Off/On); 1 modo dos capacitores (Continuo/Pico). */
    public void pressButton(int id) {
        if (id == 0) {
            fanOn = !fanOn;
            click(fanOn ? 1.2f : 0.9f);
        } else if (id == 1) {
            capMode = 1 - capMode;
            discharging = false;
            click(1.4f);
        }
        setChanged();
    }

    @Override
    public net.minecraft.nbt.CompoundTag copyConfig() {
        net.minecraft.nbt.CompoundTag t = new net.minecraft.nbt.CompoundTag();
        t.putString("Kind", "peltier");
        t.putBoolean("Fan", fanOn);
        t.putInt("Cap", capMode);
        return t;
    }

    @Override
    public boolean pasteConfig(net.minecraft.nbt.CompoundTag t) {
        if (!t.getString("Kind").equals("peltier")) return false;
        fanOn = t.getBoolean("Fan");
        capMode = t.getInt("Cap") == CAP_PEAK ? CAP_PEAK : CAP_CONTINUOUS;
        discharging = false;
        setChanged();
        return true;
    }

    private void click(float pitch) {
        if (level != null) {
            level.playSound(null, worldPosition, SoundEvents.LEVER_CLICK, SoundSource.BLOCKS, 0.5f, pitch);
        }
    }

    // =============================================================================================
    // Servidor
    // =============================================================================================
    void serverTick(Level level, BlockState state) {
        Direction front = state.getValue(PeltierGeneratorBlock.FACING);
        BlockPos hotPos = worldPosition.relative(front), coldPos = worldPosition.relative(front.getOpposite());
        Direction outSide = front.getClockWise();

        hotSource = PeltierSources.hot(level, hotPos);
        coldSource = PeltierSources.cold(level, coldPos);
        float hotTarget = PeltierSources.hotTemp(level, hotPos, hotSource);

        // ventoinha: gasta FE da propria geracao (ou do buffer) e aumenta a dissipacao
        fanRunning = fanOn && energy.getEnergyStored() + output >= FAN_COST;
        float d = coldSource.dissipation * (fanRunning ? FAN_BOOST : 1f)
                + (fanRunning && coldSource == PeltierSources.Cold.AIR ? 0.4f : 0f);

        // temperaturas
        tHot += (hotTarget - tHot) * 0.05f;
        float heatIn = G * Math.max(0, tHot - tCold);
        float heatOut = d * (tCold - coldSource.base);
        if (hotSource == PeltierSources.Hot.NONE) {
            heatOut += 0.5f * (tCold - 25f);                     // sem calor: volta a temperatura ambiente
        }
        tCold += (heatIn - heatOut) / C;
        tCold = Mth.clamp(tCold, -100f, Math.max(tHot, 25f));

        float dT = Math.max(0, tHot - tCold);
        output = hotSource == PeltierSources.Hot.NONE ? 0f : Math.min(MAX_OUTPUT, dT * K);

        // energia: geracao - ventoinha
        float net = output * com.modtek.surgery.Docking.boost(this) - (fanRunning ? FAN_COST : 0);
        energyRemainder += net;
        int whole = (int) energyRemainder;
        energyRemainder -= whole;
        if (whole != 0) {
            energy.setStored(Mth.clamp(energy.getEnergyStored() + whole, 0, BUFFER));
        }

        pushEnergy(level, outSide);
        consumeCold(level, coldPos, d);

        boolean lit = output > 0.5f;
        if (lit && level.getGameTime() % 20 == 0) com.modtek.core.diary.Diary.near(level, worldPosition, "generate");
        if (state.getValue(PeltierGeneratorBlock.LIT) != lit) {
            level.setBlock(worldPosition, state.setValue(PeltierGeneratorBlock.LIT, lit), Block.UPDATE_ALL);
        }
        setChanged();
        if (++syncTimer >= 10) {
            syncTimer = 0;
            level.sendBlockUpdated(worldPosition, getBlockState(), getBlockState(), Block.UPDATE_CLIENTS);
        }
    }

    private void pushEnergy(Level level, Direction outSide) {
        pushed = 0;
        // primeiro a face de saida; se nao tiver nada la, qualquer outra face
        IEnergyStorage sink = com.modtek.core.energy.EnergyCableNetwork.findSink(level, worldPosition, outSide);
        for (Direction d : Direction.values()) {
            if (sink != null) break;
            sink = com.modtek.core.energy.EnergyCableNetwork.findSink(level, worldPosition, d);
        }
        connected = sink != null;
        if (!connected) {
            return;
        }
        int nominal = Math.max(20, Math.round(output));
        int limit;
        if (capMode == CAP_PEAK) {
            float fill = energy.getEnergyStored() / (float) energy.getMaxEnergyStored();
            if (fill >= 0.9f) discharging = true;
            if (fill <= 0.1f) discharging = false;
            limit = discharging ? nominal * 4 : 0;
        } else {
            limit = energy.getEnergyStored() > energy.getMaxEnergyStored() / 2 ? nominal * 2 : nominal;
        }
        limit = Math.min(Math.min(limit, MAX_PUSH), energy.getEnergyStored());
        if (limit > 0) {
            pushed = sink.receiveEnergy(limit, false);
            energy.consume(pushed);
        }
    }

    /**
     * Fontes frias que se gastam: aguentam um fluxo de calor maximo (calor/tick despejado nelas); acima disso fervem
     * ou derretem depois de {@code limit} ticks. A ventoinha ligada multiplica a tolerancia por {@link #FAN_TOLERANCE}.
     */
    private void consumeCold(Level level, BlockPos coldPos, float d) {
        coldSeconds = 0;
        float dT = tHot - tCold;
        if (hotSource == PeltierSources.Hot.NONE) {
            coldStatus = ST_NO_HEAT;
        } else if (dT < Math.max(20f, (tHot - coldSource.base) * 0.15f)) {
            coldStatus = ST_SATURATING;                          // lado frio quase empatado com o quente
        } else {
            coldStatus = ST_STABLE;
        }

        float flux = d * Math.max(0, tCold - coldSource.base);
        float tolerance;
        int limit;
        BlockState into;
        switch (coldSource) {
            case WATER_STILL -> { tolerance = 4_000; limit = 160; into = Blocks.AIR.defaultBlockState(); }
            case SNOW -> { tolerance = 3_000; limit = 120; into = Blocks.AIR.defaultBlockState(); }
            case ICE -> { tolerance = 3_500; limit = 200; into = Blocks.WATER.defaultBlockState(); }
            case PACKED_ICE -> { tolerance = 11_000; limit = 1_200; into = Blocks.ICE.defaultBlockState(); }
            default -> { tolerance = Float.MAX_VALUE; limit = 0; into = null; }
        }
        if (fanRunning) tolerance *= FAN_TOLERANCE;
        if (into == null || hotSource == PeltierSources.Hot.NONE || flux <= tolerance) {
            consumeTicks = Math.max(0, consumeTicks - 2);
            return;
        }
        consumeTicks++;
        coldSeconds = Math.max(0, (limit - consumeTicks) / 20);
        coldStatus = coldSource == PeltierSources.Cold.WATER_STILL ? ST_BOILING : ST_MELTING;
        if (consumeTicks >= limit) {
            consumeTicks = 0;
            level.setBlock(coldPos, into, Block.UPDATE_ALL);
            level.playSound(null, coldPos, coldSource == PeltierSources.Cold.WATER_STILL ? SoundEvents.FIRE_EXTINGUISH : SoundEvents.GLASS_BREAK,
                    SoundSource.BLOCKS, 0.7f, 1.2f);
            if (level instanceof ServerLevel sl) {
                sl.sendParticles(com.modtek.core.ModParticles.STEAM.get(), coldPos.getX() + 0.5, coldPos.getY() + 0.5, coldPos.getZ() + 0.5, 12, 0.3, 0.3, 0.3, 0.02);
            }
        }
    }

    // =============================================================================================
    // Cliente (animacao)
    // =============================================================================================
    /** Producao mostrada (0..1), suavizada no cliente. */
    public float shownOutput() {
        return shownOutput;
    }

    void clientTick() {
        prevFanAngle = fanAngle;
        prevShownOutput = shownOutput;
        prevShownHot = shownHot;
        prevShownCold = shownCold;
        shownOutput += (Mth.clamp(output / MAX_OUTPUT, 0f, 1f) - shownOutput) * 0.1f;
        shownHot += (Mth.clamp(tHot / 1400f, 0f, 1f) - shownHot) * 0.1f;
        shownCold += (Mth.clamp((tCold + 100f) / 300f, 0f, 1f) - shownCold) * 0.1f;
        float fanSpeed = clientFan ? 32f : shownOutput * 10f;    // desligada: so a conveccao gira a helice
        com.modtek.core.client.MachineSounds.tick(this, "peltier", worldPosition, clientFan ? Math.max(0.5f, shownOutput) : shownOutput * 0.6f, 0.6f, 0.8f, 1.2f);
        fanAngle = (fanAngle + fanSpeed) % 360f;
    }

    public float fanAngle(float pt) {
        float a = prevFanAngle, b = fanAngle;
        if (b < a) b += 360f;
        return Mth.lerp(pt, a, b);
    }

    /** Relogio do lado quente, 0..1 da escala (0 a 1400 C). */
    public float hotDial(float pt) {
        return Mth.lerp(pt, prevShownHot, shownHot);
    }

    /** Relogio do lado frio, 0..1 da escala (-100 a +200 C). */
    public float coldDial(float pt) {
        return Mth.lerp(pt, prevShownCold, shownCold);
    }

    // =============================================================================================
    // Menu, capabilities, NBT e sincronia
    // =============================================================================================
    @Override
    public Component getDisplayName() {
        return Component.translatable("block.modtek.peltier_generator");
    }

    @Nullable
    @Override
    public AbstractContainerMenu createMenu(int id, Inventory inv, Player player) {
        return new PeltierGeneratorMenu(id, inv, this, data);
    }

    @Nonnull
    @Override
    public <T> LazyOptional<T> getCapability(@Nonnull Capability<T> cap, @Nullable Direction side) {
        if (cap == ForgeCapabilities.ENERGY) {
            return energyCap.cast();     // FE sai por qualquer face (cabo de energia em qualquer lado)
        }
        return super.getCapability(cap, side);
    }

    @Override
    public void invalidateCaps() {
        super.invalidateCaps();
        energyCap.invalidate();
    }

    @Override
    protected void saveAdditional(CompoundTag tag) {
        super.saveAdditional(tag);
        tag.putInt("Energy", energy.getEnergyStored());
        tag.putBoolean("Fan", fanOn);
        tag.putByte("CapMode", (byte) capMode);
        tag.putFloat("THot", tHot);
        tag.putFloat("TCold", tCold);
    }

    @Override
    public void load(CompoundTag tag) {
        super.load(tag);
        energy.setStored(Math.min(BUFFER, tag.getInt("Energy")));
        fanOn = tag.getBoolean("Fan");
        capMode = tag.getByte("CapMode");
        if (tag.contains("THot")) tHot = tag.getFloat("THot");
        if (tag.contains("TCold")) tCold = tag.getFloat("TCold");
    }

    @Override
    public CompoundTag getUpdateTag() {
        CompoundTag tag = super.getUpdateTag();
        tag.putFloat("THot", tHot);
        tag.putFloat("TCold", tCold);
        tag.putFloat("Output", output);
        tag.putBoolean("Fan", fanRunning);
        return tag;
    }

    @Override
    public void handleUpdateTag(CompoundTag tag) {
        tHot = tag.getFloat("THot");
        tCold = tag.getFloat("TCold");
        output = tag.getFloat("Output");
        clientFan = tag.getBoolean("Fan");
    }

    @Nullable
    @Override
    public Packet<ClientGamePacketListener> getUpdatePacket() {
        return ClientboundBlockEntityDataPacket.create(this);
    }

    @Override
    public void onDataPacket(net.minecraft.network.Connection net, ClientboundBlockEntityDataPacket pkt) {
        if (pkt.getTag() != null) {
            handleUpdateTag(pkt.getTag());
        }
    }

    @Override
    public AABB getRenderBoundingBox() {
        return new AABB(worldPosition).inflate(0.5); // capacitores passam de 1 bloco
    }

    // ---- Monitor de Usinas (PC / IA)
    @Override
    public String plantIssue() {
        if (coldStatus == ST_NO_HEAT) return "no_heat";
        if (output <= 0.5f) return "no_cold";
        if (coldStatus == ST_SATURATING) return "saturating";
        return !connected && energy.getEnergyStored() >= BUFFER ? "no_cable" : "";
    }

    @Override
    public float plantOutput() {
        return output;
    }

    @Override
    public boolean plantRunning() {
        return output > 0.5f;
    }
}
