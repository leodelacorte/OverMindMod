package com.modtek.machines.arcreactor;

import com.modtek.machines.MonitoredPlant;

import java.util.ArrayList;
import java.util.List;

import javax.annotation.Nonnull;
import javax.annotation.Nullable;

import com.modtek.core.ModBlockEntities;
import com.modtek.core.ModBlocks;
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
import net.minecraft.tags.FluidTags;
import net.minecraft.util.Mth;
import net.minecraft.world.MenuProvider;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ContainerData;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.Fluid;
import net.minecraft.world.phys.AABB;
import net.minecraftforge.common.capabilities.ForgeCapabilities;
import net.minecraftforge.common.util.LazyOptional;
import net.minecraftforge.energy.EnergyStorage;
import net.minecraftforge.energy.IEnergyStorage;
import net.minecraftforge.fluids.FluidStack;
import net.minecraftforge.fluids.capability.IFluidHandler;
import net.minecraftforge.fluids.capability.templates.FluidTank;
import net.minecraftforge.items.IItemHandler;
import net.minecraftforge.items.ItemStackHandler;
import net.minecraftforge.items.wrapper.RangedWrapper;

/**
 * Terminal do Reator de Arco em Gas Nobre (multibloco 3x5x3, Era 2). Confere a estrutura a cada segundo; com a
 * Ignicao ligada abre um arco continuo entre o eletrodo de baixo e o de cima dentro do gas nobre. O gas define a
 * potencia, a tensao e o calor; o arco esquenta o vidro e o refrigerante (agua ou fluido frio) segura a temperatura.
 * Passou do limite seguro, a estabilidade cai; chegou no limite de desarme, o reator desliga sozinho (faiscas e
 * fumaca) e so religa depois de esfriar. Alta Tensao: +40% FE/t, calor e consumo de refrigerante em dobro.
 */
public class ArcReactorControllerBlockEntity extends BlockEntity implements MenuProvider, MonitoredPlant, com.modtek.core.machine.LitMultiblock {
    public static final int GAS_MAX = 8_000, CANISTER_MB = 1_000, COOL_MAX = 16_000, BUFFER = 1_000_000, MAX_PUSH = 60_000;
    public static final int SLOT_GAS = 0, SLOTS = 1;
    public static final float AMBIENT = 25f, SAFE_TEMP = 500f, TRIP_TEMP = 650f, REARM_TEMP = 300f, OC_BOOST = 1.4f;
    static final float COOL_K = 0.006f, PASSIVE_K = 0.0008f;
    static final int CHECK_INTERVAL = 20, MIN_GAS = 100;

    public static final int F_FORMED = 1, F_RUNNING = 2, F_OVERCLOCK = 4, F_TRIPPED = 8, F_CONNECTED = 16,
            F_NO_COOLANT = 32, F_DANGER = 64, F_ARC = 128;
    public static final int DATA_COUNT = 13;

    private final ItemStackHandler items = new ItemStackHandler(SLOTS) {
        @Override
        public boolean isItemValid(int slot, @Nonnull ItemStack stack) {
            return ArcGas.of(stack) != ArcGas.NONE;
        }

        @Override
        protected void onContentsChanged(int slot) {
            setChanged();
        }
    };
    private final GenStorage energy = new GenStorage();
    private final FluidTank coolant = new FluidTank(COOL_MAX, fs -> isCoolant(fs.getFluid())) {
        @Override
        protected void onContentsChanged() {
            setChanged();
        }
    };
    private final IFluidHandler coolantIn = new IFluidHandler() {
        @Override public int getTanks() { return 1; }
        @Nonnull @Override public FluidStack getFluidInTank(int tank) { return coolant.getFluid(); }
        @Override public int getTankCapacity(int tank) { return COOL_MAX; }
        @Override public boolean isFluidValid(int tank, @Nonnull FluidStack stack) { return isCoolant(stack.getFluid()); }
        @Override public int fill(FluidStack resource, FluidAction action) { return formed ? coolant.fill(resource, action) : 0; }
        @Nonnull @Override public FluidStack drain(FluidStack resource, FluidAction action) { return FluidStack.EMPTY; }
        @Nonnull @Override public FluidStack drain(int maxDrain, FluidAction action) { return FluidStack.EMPTY; }
    };
    /** Gas por fluido (de outro mod com argonio/neonio/xenonio no nome). */
    private final IFluidHandler gasIn = new IFluidHandler() {
        @Override public int getTanks() { return 1; }
        @Nonnull @Override public FluidStack getFluidInTank(int tank) { return FluidStack.EMPTY; }
        @Override public int getTankCapacity(int tank) { return GAS_MAX; }
        @Override public boolean isFluidValid(int tank, @Nonnull FluidStack stack) { return ArcGas.of(stack.getFluid()) != ArcGas.NONE; }

        @Override
        public int fill(FluidStack resource, FluidAction action) {
            ArcGas g = ArcGas.of(resource.getFluid());
            if (!formed || g == ArcGas.NONE || gas != ArcGas.NONE && gas != g) return 0;
            int mv = Math.min(resource.getAmount(), GAS_MAX - gasMb);
            if (mv > 0 && action.execute()) {
                gas = g;
                gasMb += mv;
                setChanged();
            }
            return mv;
        }

        @Nonnull @Override public FluidStack drain(FluidStack resource, FluidAction action) { return FluidStack.EMPTY; }
        @Nonnull @Override public FluidStack drain(int maxDrain, FluidAction action) { return FluidStack.EMPTY; }
    };
    private LazyOptional<IEnergyStorage> energyCap = LazyOptional.of(() -> energy);
    private LazyOptional<IFluidHandler> coolantCap = LazyOptional.of(() -> coolantIn);
    private LazyOptional<IFluidHandler> gasFluidCap = LazyOptional.of(() -> gasIn);
    private LazyOptional<IItemHandler> gasItemCap = LazyOptional.of(() -> new RangedWrapper(items, SLOT_GAS, SLOTS));

    // ---- estado salvo
    private boolean formed, running, overclock, tripped;
    private ArcGas gas = ArcGas.NONE;
    private int gasMb;
    private float temperature = AMBIENT, arc, coolAccum, gasAccum;

    // ---- calculado
    private float output, stability, kv;
    private int pushed, checkTimer;
    private boolean connected;
    private final List<BlockPos> energyPorts = new ArrayList<>(), linked = new ArrayList<>();

    // ---- cliente
    private float clientArc;

    private final ContainerData data = new ContainerData() {
        @Override
        public int get(int i) {
            return switch (i) {
                case 0 -> energy.getEnergyStored() & 0xFFFF;
                case 1 -> energy.getEnergyStored() >>> 16;
                case 2 -> Math.round(output);
                case 3 -> Math.round(temperature * 10);
                case 4 -> gasMb;
                case 5 -> gas.ordinal();
                case 6 -> coolant.getFluidAmount();
                case 7 -> coolant.isEmpty() ? 0 : coolant.getFluid().getFluid().is(FluidTags.WATER) ? 1 : 2;
                case 8 -> flags();
                case 9 -> Math.round(stability);
                case 10 -> Math.round(kv * 10);
                case 11 -> pushed;
                case 12 -> Math.round(arc * 100);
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

    public ArcReactorControllerBlockEntity(BlockPos pos, BlockState state) {
        super(ModBlockEntities.ARC_REACTOR_CONTROLLER.get(), pos, state);
    }

    public static boolean isCoolant(Fluid fluid) {
        return fluid.is(FluidTags.WATER) || fluid.getFluidType().getTemperature() < 250;
    }

    // =============================================================================================
    // Estrutura 3x5x3
    // =============================================================================================
    public record Problem(@Nullable Block expected, BlockPos pos) {}

    private Direction facing() {
        return getBlockState().getValue(ArcReactorControllerBlock.FACING);
    }

    public BlockPos baseCenter() {
        return worldPosition.relative(facing().getOpposite());
    }

    private BlockPos cell(int a, int b, int y) {
        Direction back = facing().getOpposite();
        return baseCenter().relative(back, b).relative(back.getClockWise(), a).above(y);
    }

    /** Centro da camara (camada do meio, onde o arco danca). */
    public BlockPos chamber() {
        return baseCenter().above(2);
    }

    private boolean inside(BlockPos p) {
        BlockPos c = baseCenter();
        return Math.abs(p.getX() - c.getX()) <= 1 && Math.abs(p.getZ() - c.getZ()) <= 1
                && p.getY() >= c.getY() && p.getY() <= c.getY() + 4;
    }

    @Nullable
    private Problem check(List<BlockPos> gasPorts, List<BlockPos> coolPorts, List<BlockPos> power) {
        if (level == null) return new Problem(null, worldPosition);
        for (int y = 0; y <= 4; y++) {
            for (int a = -1; a <= 1; a++) {
                for (int b = -1; b <= 1; b++) {
                    BlockPos p = cell(a, b, y);
                    if (p.equals(worldPosition)) continue;
                    BlockState s = level.getBlockState(p);
                    boolean center = a == 0 && b == 0;
                    Block want;
                    if (y == 0) {
                        if (s.is(ModBlocks.ARC_REACTOR_GAS_PORT.get()) && gasPorts.isEmpty()) { gasPorts.add(p); continue; }
                        if (s.is(ModBlocks.ARC_REACTOR_COOLANT_PORT.get()) && coolPorts.isEmpty()) { coolPorts.add(p); continue; }
                        if (s.is(ModBlocks.ARC_REACTOR_ENERGY_PORT.get()) && power.isEmpty()) { power.add(p); continue; }
                        want = ModBlocks.ARC_REACTOR_BASE.get();
                    } else if (y == 4) {
                        want = ModBlocks.ARC_REACTOR_COOLING_CAP.get();
                    } else if (!center) {
                        want = ModBlocks.ARC_REACTOR_GLASS.get();
                    } else if (y == 2) {
                        if (s.isAir()) continue;
                        return new Problem(null, p);
                    } else {
                        want = ModBlocks.ARC_REACTOR_ELECTRODE.get();
                    }
                    if (!s.is(want)) return new Problem(want, p);
                }
            }
        }
        return null;
    }

    public void tryFormBy(Player player) {
        List<BlockPos> g = new ArrayList<>(), c = new ArrayList<>(), e = new ArrayList<>();
        Problem problem = check(g, c, e);
        if (problem == null) {
            setFormed(true, g, c, e);
            return;
        }
        BlockPos p = problem.pos();
        Component where = Component.literal(p.getX() + " " + p.getY() + " " + p.getZ());
        player.displayClientMessage(problem.expected() == null
                ? Component.translatable("message.modtek.arc_reactor.need_air", where)
                : Component.translatable("message.modtek.arc_reactor.missing", problem.expected().getName(), where), true);
    }

    private void setFormed(boolean value, List<BlockPos> gasPorts, List<BlockPos> coolPorts, List<BlockPos> power) {
        if (level == null) return;
        if (value) com.modtek.core.diary.Diary.near(level, worldPosition, "form");
        for (BlockPos p : linked) link(p, false);
        linked.clear();
        energyPorts.clear();
        energyPorts.addAll(power);
        for (List<BlockPos> list : List.of(gasPorts, coolPorts, power)) {
            for (BlockPos p : list) {
                link(p, true);
                linked.add(p);
            }
        }
        if (value) orientElectrodes();
        if (value == formed) return;
        formed = value;
        setShellFormed(value);
        level.setBlock(worldPosition, getBlockState().setValue(ArcReactorControllerBlock.FORMED, value), Block.UPDATE_ALL);
        if (!value) {
            running = false;
            setElectrodesLit(false);
            for (LazyOptional<?> cap : List.of(energyCap, coolantCap, gasFluidCap, gasItemCap)) cap.invalidate();
            energyCap = LazyOptional.of(() -> energy);
            coolantCap = LazyOptional.of(() -> coolantIn);
            gasFluidCap = LazyOptional.of(() -> gasIn);
            gasItemCap = LazyOptional.of(() -> new RangedWrapper(items, SLOT_GAS, SLOTS));
        }
        Component msg = Component.translatable(value ? "message.modtek.arc_reactor.formed" : "message.modtek.arc_reactor.broken");
        for (Player pl : level.players()) {
            if (pl.distanceToSqr(worldPosition.getX() + .5, worldPosition.getY() + .5, worldPosition.getZ() + .5) < 24 * 24) {
                pl.displayClientMessage(msg, true);
            }
        }
        if (value) {
            com.modtek.core.ModSounds.play(level, worldPosition, "arc_reactor.start", 0.95f, 1.0f);
            level.playSound(null, worldPosition, SoundEvents.ANVIL_PLACE, SoundSource.BLOCKS, 0.25f, 1.8f);
        } else {
            com.modtek.core.ModSounds.play(level, worldPosition, "arc_reactor.stop", 0.95f, 1.0f);
        }
        setChanged();
        sync();
    }

    /** Eletrodo de baixo aponta para cima; o de cima, para baixo (as pontas se olham). */
    private void orientElectrodes() {
        if (level == null) return;
        setElectrode(baseCenter().above(1), Direction.UP, null);
        setElectrode(baseCenter().above(3), Direction.DOWN, null);
    }

    private void setElectrodesLit(boolean lit) {
        if (level == null) return;
        setElectrode(baseCenter().above(1), null, lit);
        setElectrode(baseCenter().above(3), null, lit);
    }

    private void setShellFormed(boolean value) {
        if (level == null) return;
        for (int y = 0; y <= 4; y++) {
            for (int a = -1; a <= 1; a++) {
                for (int b = -1; b <= 1; b++) {
                    BlockPos p = cell(a, b, y);
                    if (p.equals(worldPosition)) continue;
                    BlockState s = level.getBlockState(p);
                    if (s.hasProperty(ArcReactorControllerBlock.FORMED) && s.getValue(ArcReactorControllerBlock.FORMED) != value) {
                        level.setBlock(p, s.setValue(ArcReactorControllerBlock.FORMED, value), Block.UPDATE_ALL);
                    }
                }
            }
        }
    }

    private void setElectrode(BlockPos p, @Nullable Direction dir, @Nullable Boolean lit) {
        BlockState s = level.getBlockState(p);
        if (!s.is(ModBlocks.ARC_REACTOR_ELECTRODE.get())) return;
        BlockState n = s;
        if (dir != null) n = n.setValue(ArcElectrodeBlock.TIP, dir);
        if (lit != null) n = n.setValue(ArcElectrodeBlock.LIT, lit);
        if (n != s) level.setBlock(p, n, Block.UPDATE_ALL);
    }

    private void link(BlockPos p, boolean on) {
        if (level != null && level.getBlockEntity(p) instanceof ArcReactorPortBlockEntity port) {
            port.setController(on ? worldPosition : null);
        }
    }

    public void onBroken() {
        for (BlockPos p : linked) link(p, false);
        setElectrodesLit(false);
    }

    public boolean isFormed() {
        return formed;
    }

    public LazyOptional<?> portCap(ArcReactorPortBlock.Kind kind, boolean items) {
        if (!formed) return LazyOptional.empty();
        return switch (kind) {
            case GAS -> items ? gasItemCap : gasFluidCap;
            case COOLANT -> coolantCap;
            case ENERGY -> energyCap;
        };
    }

    // =============================================================================================
    // Servidor
    // =============================================================================================
    public void serverTick(Level level) {
        if (--checkTimer <= 0) {
            checkTimer = CHECK_INTERVAL;
            List<BlockPos> g = new ArrayList<>(), c = new ArrayList<>(), e = new ArrayList<>();
            boolean ok = check(g, c, e) == null;
            if (ok || formed) setFormed(ok, g, c, e);
        }
        boolean wasRunning = running, wasTripped = tripped, wasOc = overclock;
        boolean wasArc = arc > 0.05f;

        refillGas();
        if (gasMb < 1) running = false;
        boolean on = formed && running && gas != ArcGas.NONE;
        arc = Mth.clamp(arc + (on ? 0.025f : -0.1f), 0f, 1f);              // arco abre em ~2 s

        // ---- calor no vidro
        float heatIn = on ? gas.heat * arc * (overclock ? 2f : 1f) : 0f;
        float coolOut = 0f;
        int kind = coolant.isEmpty() ? 0 : coolant.getFluid().getFluid().is(FluidTags.WATER) ? 1 : 2;
        if (kind > 0 && temperature > AMBIENT + 1) {
            coolOut = COOL_K * (kind == 2 ? 2f : 1f) * (temperature - AMBIENT);
            coolAccum += coolOut * (kind == 2 ? 0.4f : 1f);                 // mB por grau retirado
            int use = (int) coolAccum;
            if (use > 0) {
                coolAccum -= use;
                coolant.drain(use, IFluidHandler.FluidAction.EXECUTE);
            }
        }
        temperature += heatIn - coolOut - PASSIVE_K * (temperature - AMBIENT);
        temperature = Math.max(AMBIENT, temperature);

        // ---- desarme por superaquecimento
        if (on && temperature >= TRIP_TEMP) {
            running = false;
            tripped = true;
            level.playSound(null, chamber(), SoundEvents.GENERIC_EXTINGUISH_FIRE, SoundSource.BLOCKS, 1f, 0.6f);
            level.playSound(null, chamber(), SoundEvents.LIGHTNING_BOLT_IMPACT, SoundSource.BLOCKS, 0.4f, 1.8f);
            if (level instanceof ServerLevel sl) {
                BlockPos c = chamber();
                sl.sendParticles(ParticleTypes.LARGE_SMOKE, c.getX() + .5, c.getY() + .5, c.getZ() + .5, 20, .3, .6, .3, 0.02);
                sl.sendParticles(com.modtek.core.ModParticles.ARC_SPARK.get(), c.getX() + .5, c.getY() + .5, c.getZ() + .5, 40, .3, .6, .3, 0.3);
            }
            for (Player pl : level.players()) {
                if (pl.distanceToSqr(worldPosition.getX() + .5, worldPosition.getY() + .5, worldPosition.getZ() + .5) < 24 * 24) {
                    pl.displayClientMessage(Component.translatable("message.modtek.arc_reactor.tripped"), true);
                }
            }
        }
        if (tripped && temperature < REARM_TEMP) tripped = false;
        if (tripped && level.getGameTime() % 6 == 0 && level instanceof ServerLevel sl) {      // fumaca enquanto esfria
            BlockPos c = chamber();
            sl.sendParticles(ParticleTypes.SMOKE, c.getX() + .5, c.getY() + .5, c.getZ() + .5, 2, .2, .5, .2, 0.01);
        }

        // ---- estabilidade, tensao e geracao
        stability = computeStability();
        kv = on ? gas.kv * (overclock ? OC_BOOST : 1f) * arc : 0f;
        output = 0f;
        if (on) {
            output = gas.baseOutput * (overclock ? OC_BOOST : 1f) * arc * stability / 100f;
            output *= com.modtek.surgery.Docking.boost(this);
            energy.add(com.modtek.core.ModConfig.scaleGen(output));
            gasAccum += overclock ? 0.2f : 0.1f;                           // ionizacao gasta 2 mB/s (4 em Alta Tensao)
            if (gasAccum >= 1f) {
                int use = (int) gasAccum;
                gasAccum -= use;
                gasMb = Math.max(0, gasMb - use);
                if (gasMb == 0) gas = ArcGas.NONE;
            }
            if (level.getGameTime() % 30 == 0) {
                com.modtek.core.ModSounds.play(level, chamber(), "arc_reactor.loop", 0.45f, 1.1f);
            }
        }
        pushed = formed ? pushEnergy(level) : 0;

        boolean arcNow = arc > 0.05f;
        if (formed && arcNow != wasArc) setElectrodesLit(arcNow);
        if (wasRunning != running || wasTripped != tripped || wasOc != overclock || arcNow != wasArc
                || level.getGameTime() % 20 == 0 && formed) {
            sync();
        }
        setChanged();
    }

    private float computeStability() {
        if (gas == ArcGas.NONE) return 0f;
        float s = 100f;
        if (temperature > 400f) s -= (temperature - 400f) / 6f;              // vidro quente: o arco oscila
        if (overclock) s -= 10f;
        if (gasMb < GAS_MAX / 10) s -= 20f * (1f - gasMb / (GAS_MAX / 10f)); // pouco gas: arco falha
        return Mth.clamp(s, 0f, 100f);
    }

    private void refillGas() {
        ItemStack stack = items.getStackInSlot(SLOT_GAS);
        ArcGas g = ArcGas.of(stack);
        if (g == ArcGas.NONE || gasMb + CANISTER_MB > GAS_MAX) return;
        if (gas != ArcGas.NONE && gas != g) return;                           // nao mistura gases
        items.extractItem(SLOT_GAS, 1, false);
        gas = g;
        gasMb += CANISTER_MB;
    }

    private int pushEnergy(Level level) {
        int total = 0;
        boolean any = false;
        for (BlockPos port : energyPorts) {
            for (Direction d : Direction.values()) {
                BlockPos n = port.relative(d);
                if (inside(n)) continue;
                BlockEntity target = level.getBlockEntity(n);
                if (target == null) continue;
                IEnergyStorage dest = target.getCapability(ForgeCapabilities.ENERGY, d.getOpposite()).orElse(null);
                if (dest == null || !dest.canReceive()) continue;
                any = true;
                int can = Math.min(MAX_PUSH - total, energy.getEnergyStored());
                if (can <= 0) break;
                int got = dest.receiveEnergy(can, false);
                energy.extractEnergy(got, false);
                total += got;
            }
        }
        connected = any;
        return total;
    }

    private int flags() {
        int f = 0;
        if (formed) f |= F_FORMED;
        if (running) f |= F_RUNNING;
        if (overclock) f |= F_OVERCLOCK;
        if (tripped) f |= F_TRIPPED;
        if (connected) f |= F_CONNECTED;
        if (running && coolant.isEmpty()) f |= F_NO_COOLANT;
        if (temperature >= SAFE_TEMP) f |= F_DANGER;
        if (arc > 0.05f) f |= F_ARC;
        return f;
    }

    /** 0 = Ignicao/Desligar, 1 = Alta Tensao. */
    public void pressButton(int id) {
        if (id == 0) {
            running = !running && formed && !tripped && gasMb >= MIN_GAS;
            if (running && level != null) {
                level.playSound(null, chamber(), SoundEvents.LIGHTNING_BOLT_THUNDER, SoundSource.BLOCKS, 0.25f, 2f);
            }
        } else if (id == 1) {
            overclock = !overclock;
        }
        setChanged();
        sync();
    }

    private void sync() {
        if (level != null && !level.isClientSide) {
            level.sendBlockUpdated(worldPosition, getBlockState(), getBlockState(), Block.UPDATE_CLIENTS);
        }
    }

    // =============================================================================================
    // Cliente
    // =============================================================================================
    public void clientTick(Level level) {
        clientArc += (arc - clientArc) * 0.2f;
        com.modtek.core.client.MachineSounds.tick(this, "arc_reactor", chamber(), formed ? Mth.clamp(clientArc, 0f, 1f) : 0f, 0.9f, 0.85f, overclock ? 1.35f : 1.15f);
        com.modtek.core.machine.LitMultiblock.update(this);
        if (formed && clientArc > 0.1f && level.random.nextInt(overclock ? 2 : 4) == 0) {
            BlockPos c = chamber();
            level.addParticle(com.modtek.core.ModParticles.ARC_SPARK.get(), c.getX() + .3 + level.random.nextDouble() * .4,
                    c.getY() - .2 + level.random.nextDouble() * 1.4, c.getZ() + .3 + level.random.nextDouble() * .4,
                    (level.random.nextDouble() - .5) * .1, (level.random.nextDouble() - .5) * .1, (level.random.nextDouble() - .5) * .1);
        }
    }

    public float arcStrength() { return clientArc; }
    public ArcGas gas() { return gas; }
    public boolean overclock() { return overclock; }

    // =============================================================================================
    // Menu, NBT e sincronia
    // =============================================================================================
    public ItemStackHandler items() {
        return items;
    }

    @Override
    public Component getDisplayName() {
        return Component.translatable("gui.modtek.arc_reactor.title");
    }

    @Nullable
    @Override
    public AbstractContainerMenu createMenu(int id, Inventory inv, Player player) {
        return new ArcReactorMenu(id, inv, this, data);
    }

    @Override
    public void invalidateCaps() {
        super.invalidateCaps();
        for (LazyOptional<?> cap : List.of(energyCap, coolantCap, gasFluidCap, gasItemCap)) cap.invalidate();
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
        tag.put("Coolant", coolant.writeToNBT(new CompoundTag()));
        tag.putBoolean("Formed", formed);
        tag.putBoolean("Running", running);
        tag.putBoolean("Overclock", overclock);
        tag.putBoolean("Tripped", tripped);
        tag.putByte("Gas", (byte) gas.ordinal());
        tag.putInt("GasMb", gasMb);
        tag.putFloat("Temp", temperature);
        tag.putFloat("Arc", arc);
    }

    @Override
    public void load(CompoundTag tag) {
        super.load(tag);
        if (tag.contains("Items")) items.deserializeNBT(tag.getCompound("Items"));
        energy.set(tag.getInt("Energy"));
        coolant.readFromNBT(tag.getCompound("Coolant"));
        formed = tag.getBoolean("Formed");
        running = tag.getBoolean("Running");
        overclock = tag.getBoolean("Overclock");
        tripped = tag.getBoolean("Tripped");
        gas = ArcGas.byId(tag.getByte("Gas"));
        gasMb = tag.getInt("GasMb");
        temperature = tag.contains("Temp") ? tag.getFloat("Temp") : AMBIENT;
        arc = tag.getFloat("Arc");
    }

    @Override
    public CompoundTag getUpdateTag() {
        CompoundTag tag = super.getUpdateTag();
        tag.putBoolean("Formed", formed);
        tag.putBoolean("Overclock", overclock);
        tag.putByte("Gas", (byte) gas.ordinal());
        tag.putFloat("Arc", arc);
        return tag;
    }

    @Override
    public void handleUpdateTag(CompoundTag tag) {
        formed = tag.getBoolean("Formed");
        overclock = tag.getBoolean("Overclock");
        gas = ArcGas.byId(tag.getByte("Gas"));
        arc = tag.getFloat("Arc");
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
        return new AABB(worldPosition.offset(-3, 0, -3), worldPosition.offset(4, 6, 4));
    }

    /** Bateria do terminal: so sai (pela Tomada FE). */
    static final class GenStorage extends EnergyStorage {
        GenStorage() {
            super(BUFFER, 0, MAX_PUSH);
        }

        void add(int fe) {
            energy = Math.min(capacity, energy + Math.max(0, fe));
        }

        void set(int fe) {
            energy = Mth.clamp(fe, 0, capacity);
        }
    }

    // ---- Monitor de Usinas (PC / IA)
    @Override
    public java.util.Map<String, Double> plantStocks() {
        return java.util.Map.of("coolant", (double) coolant.getFluidAmount(), "gas", com.modtek.ai.AiForecast.left(items.getStackInSlot(SLOT_GAS)));
    }

    @Override
    public String plantIssue() {
        if (!formed) return "unformed";
        if (tripped) return "tripped";
        if (gasMb < 1) return "no_noble_gas";
        if (!running) return "off";
        if (coolant.isEmpty()) return "no_coolant";
        if (temperature > SAFE_TEMP) return "hot";
        return !connected && energy.getEnergyStored() >= BUFFER ? "no_cable" : "";
    }

    @Override
    public float plantOutput() {
        return output;
    }

    @Override
    public boolean plantRunning() {
        return running;
    }

    @Override
    public boolean plantControllable() {
        return true;
    }

    @Override
    public void plantSetRunning(boolean on) {
        if (running != on) pressButton(0);
    }

    /** Luz no mundo (area 4 da lista nova): intensidade com que a maquina esta trabalhando, vista no cliente. */
    @Override
    public int shellLight() {
        return 3 * Math.round(5 * net.minecraft.util.Mth.clamp(arcStrength(), 0f, 1f));   // degraus de 3: o arco treme, a luz nao
    }
}
