package com.modtek.machines.wind;

import com.modtek.machines.MonitoredPlant;

import javax.annotation.Nonnull;
import javax.annotation.Nullable;

import com.modtek.core.ModBlockEntities;
import com.modtek.core.ModItems;
import com.modtek.core.energy.MachineEnergyStorage;
import com.modtek.machines.TallPart;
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
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ContainerData;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.AABB;
import net.minecraftforge.common.capabilities.Capability;
import net.minecraftforge.common.capabilities.ForgeCapabilities;
import net.minecraftforge.common.util.LazyOptional;
import net.minecraftforge.energy.IEnergyStorage;
import net.minecraftforge.items.ItemStackHandler;

/**
 * Block entity mestre (BOTTOM) da Turbina Eolica Vertical (Darrieus 1x3). Mecanica em docs/GERADORES_ENERGIA.md.
 *
 * <p>A cada 2 s o servidor varre o ambiente: ceu aberto acima do topo (vidro e folhas tambem bloqueiam), anel de
 * 3 blocos livres na altura do rotor (radar 5x5; sombra de vento ate -80%) e outras turbinas a menos de 5 blocos
 * (-35% cada). O "indice de vento" (FE/t equivalentes a um Tier 1 desobstruido) vem da altitude e do clima, com
 * rajadas. Acima do limite do rolamento e sobregiro: sem freio o rotor vibra e gasta o rolamento; com Auto-Freio a
 * geracao fica presa no teto seguro e o excesso sai em calor pelas aletas traseiras.
 *
 * <p>Saida de FE pelo soquete traseiro (lado oposto a FACING), buffer de 16.000 FE.
 */
public class WindTurbineBlockEntity extends BlockEntity implements MenuProvider, MonitoredPlant {
    public static final int CAPACITY = 16_000, MAX_PUSH = 1_024;
    public static final int LUBE_MAX = 1_000, LUBE_PER_ITEM = 250;
    public static final int SLOT_BEARING = 0, SLOT_LUBE = 1, SLOTS = 2;
    public static final int SCAN_INTERVAL = 40;
    public static final int RS_IGNORE = 0, RS_LOCK = 1, RS_RUN = 2;
    public static final int WEATHER_CLEAR = 0, WEATHER_RAIN = 1, WEATHER_STORM = 2;
    /** Flags (ContainerData). */
    public static final int F_BRAKE = 1, F_AUTO = 2, F_OVERSPEED = 4, F_AUTO_BRAKING = 8, F_JAMMED = 16,
            F_SPINNING = 32, F_CONNECTED = 64, F_REDSTONE = 128;
    /** Turbina vizinha: -35% por vizinha a menos de 5 blocos. */
    public static final float TURBULENCE = 0.65f, MAX_SHADE = 0.8f;
    /** Escala de referencia para o anemometro e o relogio de vento (indice maximo da tabela). */
    private static final float WIND_SCALE = 250f;
    // curva de altitude (Tier 1, ceu limpo, 100% desobstruida): (Y, FE/t)
    private static final float[][] ALTITUDE = {{0, 0}, {64, 18}, {110, 55}, {160, 105}, {220, 145}};

    private final ItemStackHandler items = new ItemStackHandler(SLOTS) {
        @Override
        protected void onContentsChanged(int slot) {
            setChanged();
        }

        @Override
        public boolean isItemValid(int slot, @Nonnull ItemStack stack) {
            return slot == SLOT_BEARING ? stack.getItem() instanceof AxialBearingItem : stack.is(ModItems.INDUSTRIAL_GREASE.get());
        }

        @Override
        public int getSlotLimit(int slot) {
            return slot == SLOT_BEARING ? 1 : 64;
        }
    };
    private final MachineEnergyStorage energy = new MachineEnergyStorage(CAPACITY, 0, this::setChanged);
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

    // ---- estado salvo
    private boolean manualBrake;
    private boolean autoBrake = true;
    private int redstoneMode = RS_IGNORE;
    private int lube;
    private float wearAccum, energyRemainder;
    private int lubeTicks;

    // ---- varredura (a cada 2 s)
    private int scanTimer = -1;
    private boolean skyOpen;
    private int weather;
    private int blockedMask, turbulenceMask, neighbours;
    private float shade;              // penalidade de obstrucao 0..0,8

    // ---- estado calculado (tela)
    private float freeWind;           // indice de vento livre (altitude x clima x rajada)
    private float airWind;            // o que chega no rotor (depois de sombra e turbulencia)
    private float output, ceiling;
    private int pushed;
    private boolean connected, overspeed, autoBraking, jammed, redstoneLocked, powered;
    private float serverSpin;
    private int syncTimer;

    // ---- sincronizado para o renderer
    /** Vento 0..1 (relogio esquerdo e anemometro). */
    protected float wind;
    /** Carga no mancal 0..1 (relogio direito; acima de 0,85 e sobregiro). */
    protected float load;
    /** Rotacao alvo do rotor, em graus por tick (0 = parado). */
    protected float spin;
    /** Alavanca puxada (freio manual ou trava por redstone). */
    protected boolean braked;
    /** Rotor parado (freado ou eixo travado). */
    protected boolean stopped;
    protected boolean vibrating;

    // ---- cliente (animacao)
    private float rotor, prevRotor, anemo, prevAnemo, rotorSpeed;
    private float shownWind, prevShownWind, shownLoad, prevShownLoad, lever, prevLever;

    public static final int DATA_COUNT = 20;
    private final ContainerData data = new ContainerData() {
        @Override
        public int get(int i) {
            return switch (i) {
                case 0 -> energy.getEnergyStored();
                case 1 -> Math.round(output * 10);
                case 2 -> pushed;
                case 3 -> worldPosition.getY();
                case 4 -> Math.round(altitudeFactor(worldPosition.getY()) * 100);
                case 5 -> Math.round(windSpeed(freeWind) * 10);
                case 6 -> Math.round(obstruction() * 100);
                case 7 -> weather;
                case 8 -> skyOpen ? 1 : 0;
                case 9 -> blockedMask & 0xFFFF;
                case 10 -> blockedMask >>> 16;
                case 11 -> turbulenceMask & 0xFFFF;
                case 12 -> turbulenceMask >>> 16;
                case 13 -> neighbours;
                case 14 -> lube;
                case 15 -> flags();
                case 16 -> redstoneMode;
                case 17 -> Math.round(load * 1000);
                case 18 -> ceiling < 0 ? -1 : Math.round(ceiling);
                case 19 -> Math.round(rawOutput() * 10);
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

    public WindTurbineBlockEntity(BlockPos pos, BlockState state) {
        super(ModBlockEntities.WIND_TURBINE.get(), pos, state);
    }

    public ItemStackHandler items() {
        return items;
    }

    public ContainerData data() {
        return data;
    }

    private int flags() {
        int f = 0;
        if (manualBrake) f |= F_BRAKE;
        if (autoBrake) f |= F_AUTO;
        if (overspeed) f |= F_OVERSPEED;
        if (autoBraking) f |= F_AUTO_BRAKING;
        if (jammed) f |= F_JAMMED;
        if (rotorBusy()) f |= F_SPINNING;
        if (connected) f |= F_CONNECTED;
        if (powered) f |= F_REDSTONE;
        return f;
    }

    // =============================================================================================
    // Formulas
    // =============================================================================================
    /** FE/t de um Tier 1 desobstruido em ceu limpo, pela altitude Y. */
    public static float altitudeBase(int y) {
        if (y <= ALTITUDE[0][0]) return 0f;
        for (int i = 1; i < ALTITUDE.length; i++) {
            if (y <= ALTITUDE[i][0]) {
                float t = (y - ALTITUDE[i - 1][0]) / (ALTITUDE[i][0] - ALTITUDE[i - 1][0]);
                return Mth.lerp(t, ALTITUDE[i - 1][1], ALTITUDE[i][1]);
            }
        }
        return ALTITUDE[ALTITUDE.length - 1][1];
    }

    /** Multiplicador aerodinamico do ponto (1,0x no nivel do mar). */
    public static float altitudeFactor(int y) {
        return altitudeBase(y) / ALTITUDE[1][1];
    }

    public static float weatherFactor(int weather) {
        return weather == WEATHER_STORM ? 1.70f : weather == WEATHER_RAIN ? 1.35f : 1f;
    }

    /** Velocidade do vento em m/s (a potencia cresce com o cubo da velocidade). */
    public static float windSpeed(float index) {
        return index <= 0 ? 0f : 2.2f * (float) Math.cbrt(index);
    }

    private float obstruction() {
        return 1f - (1f - shade) * (float) Math.pow(TURBULENCE, neighbours);
    }

    /**
     * So visual (nao e mecanica: a energia continua sendo FE): quantos graus as pas andam por tick. Sobe junto com o
     * indice de vento, entao quanto mais alto (e com chuva/tempestade) mais rapido a helice gira. Teto de 24 graus/tick
     * para as pas nao "piscarem" na tela.
     */
    public static float rotorDegPerTick(float windIndex) {
        return windIndex <= 0 ? 0f : Mth.clamp(6f + windIndex * 0.09f, 0f, 24f);
    }

    /** Inercia: acelera devagar (rotor pesado), o freio para rapido e sem vento ela vai perdendo giro aos poucos. */
    static float spinRate(float now, float target, boolean braking) {
        if (braking) return 0.08f;
        return target > now ? 0.015f : 0.01f;
    }

    /** Geracao sem o freio (bruta), para comparar com a limitada na tela. */
    private float rawOutput() {
        ItemStack st = items.getStackInSlot(SLOT_BEARING);
        return st.getItem() instanceof AxialBearingItem b ? airWind * b.efficiency() : 0f;
    }

    private boolean rotorBusy() {
        return serverSpin > 0.5f && !items.getStackInSlot(SLOT_BEARING).isEmpty(); // sem rolamento: livre para instalar
    }

    // =============================================================================================
    // Botoes da tela e alavanca no mundo
    // =============================================================================================
    /** 0 freio manual; 1 Auto-Freio; 2 modo redstone. */
    public void pressButton(int id) {
        switch (id) {
            case 0 -> toggleBrake();
            case 1 -> {
                autoBrake = !autoBrake;
                click(1.4f);
            }
            case 2 -> {
                redstoneMode = (redstoneMode + 1) % 3;
                click(1.4f);
            }
            default -> { }
        }
        setChanged();
        sync();
    }

    /** Alavanca do painel (clique direito no bloco ou botao da tela). */
    public void toggleBrake() {
        manualBrake = !manualBrake;
        if (level != null) {
            level.playSound(null, worldPosition, SoundEvents.LEVER_CLICK, SoundSource.BLOCKS, 0.6f, manualBrake ? 0.7f : 0.9f);
            if (manualBrake) {
                level.playSound(null, worldPosition, SoundEvents.IRON_TRAPDOOR_CLOSE, SoundSource.BLOCKS, 0.5f, 0.8f);
            }
        }
        braked = manualBrake || redstoneLocked;
        setChanged();
        sync();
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
        long time = level.getGameTime();
        if (scanTimer < 0 || ++scanTimer >= SCAN_INTERVAL) {
            scanTimer = 0;
            scan(level);
        }
        refillLube();

        powered = false;
        redstoneLocked = false;
        braked = manualBrake;

        // vento: altitude x clima x rajada (ruido suave), depois sombra e turbulencia
        float gustAmp = weather == WEATHER_STORM ? 0.30f : weather == WEATHER_RAIN ? 0.15f : 0.08f;
        float seed = (worldPosition.getX() * 31 + worldPosition.getZ() * 17) % 100;
        float gust = 1f + gustAmp * Mth.sin(time * 0.013f + seed) * Mth.sin(time * 0.031f + seed * 0.5f);
        freeWind = skyOpen ? altitudeBase(worldPosition.getY()) * weatherFactor(weather) * gust : 0f;
        airWind = freeWind * (1f - obstruction());

        ItemStack bearingStack = items.getStackInSlot(SLOT_BEARING);
        AxialBearingItem bearing = bearingStack.getItem() instanceof AxialBearingItem b ? b : null;
        jammed = bearing != null && AxialBearingItem.worn(bearingStack);
        boolean lubed = lube > 0;

        float limit = bearing == null || bearing.unlimited() ? Float.MAX_VALUE : bearing.limit() * (lubed ? 1.1f : 1f);
        boolean running = bearing != null && !jammed && !braked && airWind > 0;
        overspeed = running && airWind > limit;
        autoBraking = overspeed && autoBrake;
        vibrating = overspeed && !autoBrake;
        ceiling = bearing == null ? 0 : bearing.unlimited() ? -1 : limit * bearing.efficiency();

        if (!running) {
            output = 0f;
        } else if (autoBraking) {
            output = ceiling;
        } else {
            output = airWind * bearing.efficiency();
        }

        // rotor (servidor acompanha para travar a troca do rolamento em movimento)
        // Gira so quando converte vento em energia de verdade (rolamento assentado, sem freio, gerando).
        // Velocidade pelo vento que chega ao rotor (m/s); no Auto-Freio fica presa na velocidade do teto seguro.
        stopped = braked || jammed;
        spin = running && output > 0.5f ? rotorDegPerTick(autoBraking ? limit : airWind) : 0f;
        serverSpin += (spin - serverSpin) * spinRate(serverSpin, spin, stopped);
        wind = Mth.clamp(freeWind / WIND_SCALE, 0f, 1f);
        float loadRef = bearing == null || bearing.unlimited() ? 430f : limit;
        load = running ? Mth.clamp(airWind / loadRef * 0.85f, 0f, 1f) : 0f;
        if (autoBraking) load = 0.85f;

        // desgaste do rolamento e consumo de lubrificante
        if (running && time % 20 == 0) {
            float w = bearing.wear() + (vibrating ? AxialBearingItem.OVERSPEED_WEAR : 0);
            wearAccum += w * (lubed ? 0.5f : 1f);
            int dmg = (int) wearAccum;
            if (dmg > 0) {
                wearAccum -= dmg;
                bearingStack.setDamageValue(Math.min(bearingStack.getMaxDamage() - 1, bearingStack.getDamageValue() + dmg));
                items.setStackInSlot(SLOT_BEARING, bearingStack);
                if (AxialBearingItem.worn(bearingStack)) {
                    level.playSound(null, worldPosition, SoundEvents.ANVIL_BREAK, SoundSource.BLOCKS, 0.8f, 0.6f);
                }
            }
        }
        if (running && lubed && ++lubeTicks >= 200) {
            lubeTicks = 0;
            lube--;
        }

        // energia
        if (output > 0.5f && time % 20 == 0) com.modtek.core.diary.Diary.near(level, worldPosition, "generate");
        energyRemainder += output * com.modtek.surgery.Docking.boost(this);
        int whole = (int) energyRemainder;
        energyRemainder -= whole;
        if (whole > 0) {
            energy.setStored(Math.min(CAPACITY, energy.getEnergyStored() + whole));
        }
        pushEnergy(level, state.getValue(WindTurbineBlock.FACING).getOpposite());

        effects(level, state, time);
        updateLit(level, state, time);
        setChanged();
        if (++syncTimer >= 10) {
            syncTimer = 0;
            sync();
        }
    }

    /** Varredura do ambiente: ceu, radar 5x5 de obstrucao, turbinas vizinhas e clima. */
    private void scan(Level level) {
        BlockPos top = worldPosition.above(2);
        skyOpen = level.getHeight(Heightmap.Types.MOTION_BLOCKING, top.getX(), top.getZ()) <= top.getY() + 1;

        BlockPos sky = top.above();
        boolean wet = level.getBiome(sky).value().getPrecipitationAt(sky) != Biome.Precipitation.NONE;
        weather = !wet || !level.isRaining() ? WEATHER_CLEAR : level.isThundering() ? WEATHER_STORM : WEATHER_RAIN;

        // anel de 3 blocos na altura do rotor (blocos MIDDLE e TOP); radar 5x5: o anel de fora junta as distancias 2 e 3
        blockedMask = 0;
        BlockPos.MutableBlockPos p = new BlockPos.MutableBlockPos();
        for (int dx = -3; dx <= 3; dx++) {
            for (int dz = -3; dz <= 3; dz++) {
                if (dx == 0 && dz == 0) continue;
                for (int dy = 1; dy <= 2; dy++) {
                    p.set(worldPosition.getX() + dx, worldPosition.getY() + dy, worldPosition.getZ() + dz);
                    BlockState bs = level.getBlockState(p);
                    if (!(bs.getBlock() instanceof WindTurbineBlock) && !bs.getCollisionShape(level, p).isEmpty()) {
                        blockedMask |= 1 << cell(dx, dz);
                        break;
                    }
                }
            }
        }
        shade = 0f;
        for (int bit = 0; bit < 25; bit++) {
            if ((blockedMask & (1 << bit)) != 0) {
                shade += innerCell(bit) ? 0.10f : 0.05f;
            }
        }
        shade = Math.min(MAX_SHADE, shade);

        // turbinas vizinhas (base a menos de 5 blocos entre centros)
        neighbours = 0;
        turbulenceMask = 0;
        for (int dx = -4; dx <= 4; dx++) {
            for (int dy = -4; dy <= 4; dy++) {
                for (int dz = -4; dz <= 4; dz++) {
                    if ((dx == 0 && dy == 0 && dz == 0) || dx * dx + dy * dy + dz * dz >= 25) continue;
                    p.set(worldPosition.getX() + dx, worldPosition.getY() + dy, worldPosition.getZ() + dz);
                    BlockState bs = level.getBlockState(p);
                    if (bs.getBlock() instanceof WindTurbineBlock && bs.getValue(WindTurbineBlock.PART) == TallPart.BOTTOM) {
                        neighbours++;
                        if (dx != 0 || dz != 0) {
                            turbulenceMask |= 1 << cell(dx, dz);
                        } else {
                            turbulenceMask |= 1 << 12;      // empilhada logo acima/abaixo: marca o centro
                        }
                    }
                }
            }
        }
    }

    /** Celula do radar 5x5 (bit = linha * 5 + coluna; linha 0 = norte). Distancias 2 a 4 caem no anel de fora. */
    public static int cell(int dx, int dz) {
        return (Mth.clamp(dz, -2, 2) + 2) * 5 + Mth.clamp(dx, -2, 2) + 2;
    }

    public static boolean innerCell(int bit) {
        int col = bit % 5, row = bit / 5;
        return col >= 1 && col <= 3 && row >= 1 && row <= 3;
    }

    private void refillLube() {
        ItemStack st = items.getStackInSlot(SLOT_LUBE);
        if (!st.isEmpty() && lube + LUBE_PER_ITEM <= LUBE_MAX) {
            st.shrink(1);
            items.setStackInSlot(SLOT_LUBE, st);
            lube += LUBE_PER_ITEM;
        }
    }

    private void pushEnergy(Level level, Direction outSide) {
        pushed = 0;
        // primeiro a traseira; se nao tiver nada la, qualquer lado das 3 partes (e o de baixo)
        IEnergyStorage sink = com.modtek.core.energy.EnergyCableNetwork.findSink(level, worldPosition, outSide);
        for (int h = 0; sink == null && h < 3; h++) {
            for (Direction d : Direction.values()) {
                if (d == Direction.UP || (d == Direction.DOWN && h > 0)) continue;
                sink = com.modtek.core.energy.EnergyCableNetwork.findSink(level, worldPosition.above(h), d);
                if (sink != null) break;
            }
        }
        connected = sink != null;
        if (!connected) {
            return;
        }
        int limit = Math.min(Math.min(MAX_PUSH, Math.max(64, Math.round(output * 2))), energy.getEnergyStored());
        if (limit > 0) {
            pushed = sink.receiveEnergy(limit, false);
            energy.consume(pushed);
        }
    }

    /** Vibracao (som metalico) em sobregiro; fumaca nas aletas traseiras quando o Auto-Freio segura o excesso. */
    private void effects(Level level, BlockState state, long time) {
        if (!(level instanceof ServerLevel sl)) return;
        if (vibrating && time % 20 == 0) {
            level.playSound(null, worldPosition.above(), SoundEvents.ANVIL_LAND, SoundSource.BLOCKS, 0.15f, 1.9f);
            level.playSound(null, worldPosition.above(), SoundEvents.CHAIN_HIT, SoundSource.BLOCKS, 0.6f, 1.6f);
        }
        if (autoBraking && time % 8 == 0) {
            Direction back = state.getValue(WindTurbineBlock.FACING).getOpposite();
            double x = worldPosition.getX() + 0.5 + back.getStepX() * 0.6;
            double z = worldPosition.getZ() + 0.5 + back.getStepZ() * 0.6;
            sl.sendParticles(ParticleTypes.SMOKE, x, worldPosition.getY() + 0.55, z, 2, 0.15, 0.12, 0.15, 0.01);
        }
    }

    /** Barra ambar acesa gerando; pisca no sobregiro. O farol do topo acompanha. */
    private void updateLit(Level level, BlockState state, long time) {
        boolean on = output > 0.5f;
        boolean bar = on && (!vibrating || (time / 10) % 2 == 0);
        for (int i = 0; i < 3; i++) {
            BlockPos at = i == 0 ? worldPosition : worldPosition.above(i);
            BlockState bs = i == 0 ? state : level.getBlockState(at);
            boolean want = i == 0 ? bar : on;
            if (bs.getBlock() instanceof WindTurbineBlock && bs.getValue(WindTurbineBlock.LIT) != want) {
                level.setBlock(at, bs.setValue(WindTurbineBlock.LIT, want), Block.UPDATE_CLIENTS);
            }
        }
    }

    private void sync() {
        if (level != null && !level.isClientSide) {
            level.sendBlockUpdated(worldPosition, getBlockState(), getBlockState(), Block.UPDATE_CLIENTS);
        }
    }

    // =============================================================================================
    // Cliente (animacao)
    // =============================================================================================
    /** Forca do vento (0..1), sincronizada com o cliente. */
    public float windNow() {
        return wind;
    }

    /** Velocidade do rotor no cliente (graus por tick). */
    public float rotorSpeedNow() {
        return rotorSpeed;
    }

    void clientTick() {
        prevRotor = rotor;
        prevAnemo = anemo;
        prevShownWind = shownWind;
        prevShownLoad = shownLoad;
        prevLever = lever;
        rotorSpeed += (spin - rotorSpeed) * spinRate(rotorSpeed, spin, stopped);   // spin ja vem em graus/tick
        if (rotorSpeed < 0.02f && spin == 0f) rotorSpeed = 0f;
        com.modtek.core.client.MachineSounds.tick(this, "wind_turbine", worldPosition.above(1), Mth.clamp(rotorSpeed / 24f, 0f, 1f), 0.9f, 0.7f, 1.3f);
        rotor = (rotor + rotorSpeed) % 360f;
        anemo = (anemo + wind * 30f) % 360f;
        shownWind += (wind - shownWind) * 0.1f;
        float shakeLoad = vibrating ? load + (float) (Math.random() - 0.5) * 0.06f : load;
        shownLoad += (shakeLoad - shownLoad) * 0.1f;
        lever += ((braked ? 1f : 0f) - lever) * 0.3f;
    }

    private static float angle(float prev, float now, float pt) {
        if (now < prev) now += 360f;
        return Mth.lerp(pt, prev, now);
    }

    public float rotorAngle(float pt) {
        return angle(prevRotor, rotor, pt);
    }

    public float anemoAngle(float pt) {
        return angle(prevAnemo, anemo, pt);
    }

    public float windDial(float pt) {
        return Mth.lerp(pt, prevShownWind, shownWind);
    }

    public float loadDial(float pt) {
        return Mth.lerp(pt, prevShownLoad, shownLoad);
    }

    /** Alavanca de freio: 0 = solta, 1 = puxada. */
    public float lever(float pt) {
        return Mth.lerp(pt, prevLever, lever);
    }

    /** Sobregiro sem protecao: o renderer treme o rotor. */
    public boolean vibrating() {
        return vibrating;
    }

    // =============================================================================================
    // Menu, capabilities, NBT e sincronia
    // =============================================================================================
    @Override
    public Component getDisplayName() {
        return Component.translatable("block.modtek.wind_turbine");
    }

    @Nullable
    @Override
    public AbstractContainerMenu createMenu(int id, Inventory inv, Player player) {
        return new WindTurbineMenu(id, inv, this, data);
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

    public void dropContents(Level level) {
        SimpleContainer c = new SimpleContainer(SLOTS);
        for (int i = 0; i < SLOTS; i++) c.setItem(i, items.getStackInSlot(i));
        net.minecraft.world.Containers.dropContents(level, worldPosition, c);
    }

    @Override
    protected void saveAdditional(CompoundTag tag) {
        super.saveAdditional(tag);
        tag.put("Items", items.serializeNBT());
        tag.putInt("Energy", energy.getEnergyStored());
        tag.putBoolean("Brake", manualBrake);
        tag.putBoolean("AutoBrake", autoBrake);
        tag.putByte("Redstone", (byte) redstoneMode);
        tag.putInt("Lube", lube);
        tag.putFloat("Wear", wearAccum);
    }

    @Override
    public void load(CompoundTag tag) {
        super.load(tag);
        if (tag.contains("Items")) items.deserializeNBT(tag.getCompound("Items"));
        energy.setStored(tag.getInt("Energy"));
        manualBrake = tag.getBoolean("Brake");
        if (tag.contains("AutoBrake")) autoBrake = tag.getBoolean("AutoBrake");
        redstoneMode = Mth.clamp(tag.getByte("Redstone"), 0, 2);
        lube = tag.getInt("Lube");
        wearAccum = tag.getFloat("Wear");
        braked = manualBrake;
    }

    @Override
    public CompoundTag getUpdateTag() {
        CompoundTag tag = super.getUpdateTag();
        tag.putFloat("Wind", wind);
        tag.putFloat("Load", load);
        tag.putFloat("Spin", spin);
        tag.putBoolean("Braked", braked);
        tag.putBoolean("Stopped", stopped);
        tag.putBoolean("Vibrating", vibrating);
        return tag;
    }

    @Override
    public void handleUpdateTag(CompoundTag tag) {
        wind = tag.getFloat("Wind");
        load = tag.getFloat("Load");
        spin = tag.getFloat("Spin");
        braked = tag.getBoolean("Braked");
        stopped = tag.getBoolean("Stopped");
        vibrating = tag.getBoolean("Vibrating");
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
        return new AABB(worldPosition).expandTowards(0, 2, 0).inflate(0.5); // rotor e anemometro nos blocos de cima
    }

    // ---- Monitor de Usinas (PC / IA)
    @Override
    public java.util.Map<String, Double> plantStocks() {
        return java.util.Map.of("bearing", com.modtek.ai.AiForecast.left(items.getStackInSlot(SLOT_BEARING)), "grease", com.modtek.ai.AiForecast.left(items.getStackInSlot(SLOT_LUBE)));
    }

    @Override
    public String plantIssue() {
        if (items.getStackInSlot(SLOT_BEARING).isEmpty()) return "no_bearing";
        if (jammed) return "worn_bearing";
        if (!skyOpen) return "no_sky";
        if (manualBrake) return "off";
        if (output <= 0.5f) return obstruction() >= 0.5f ? "shaded" : "low";
        if (vibrating) return "overspeed";
        if (obstruction() >= 0.5f) return "shaded";
        return !connected && energy.getEnergyStored() >= CAPACITY ? "no_cable" : "";
    }

    @Override
    public float plantOutput() {
        return output;
    }

    @Override
    public boolean plantRunning() {
        return !manualBrake && output > 0.5f;
    }

    @Override
    public boolean plantControllable() {
        return true;
    }

    /** Remoto: solta ou trava o freio manual. */
    @Override
    public void plantSetRunning(boolean on) {
        if (manualBrake == on) toggleBrake();
    }
}
