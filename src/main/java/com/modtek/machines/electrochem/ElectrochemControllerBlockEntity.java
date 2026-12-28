package com.modtek.machines.electrochem;

import com.modtek.machines.MonitoredPlant;

import java.util.ArrayList;
import java.util.List;

import javax.annotation.Nonnull;
import javax.annotation.Nullable;

import com.modtek.core.ModBlockEntities;
import com.modtek.core.ModBlocks;
import com.modtek.machines.electrochem.ElectrochemMetal.Pair;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientGamePacketListener;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.BlockTags;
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
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.CampfireBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.Fluid;
import net.minecraft.world.level.material.Fluids;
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
import net.minecraftforge.registries.ForgeRegistries;

/**
 * Terminal da Usina Eletroquimica (multibloco 5x4x3, Era 2). Confere a estrutura a cada segundo e simula a pilha:
 * um par de placas (Anodo + Catodo) mergulhado no banho de acido gera FE; as placas se desgastam e o acido vai
 * saturando. A Entrada de Acido Limpo enche o banho e a bomba troca acido gasto (vai para a Saida) por limpo.
 * Saturacao 100% = para. Sobrecarga (botao ou calor sob a base) dobra a geracao, o desgaste e a saturacao, e solta
 * vapor acido pelos exaustores do teto. O FE fica no terminal e sai pela Tomada FE.
 */
public class ElectrochemControllerBlockEntity extends BlockEntity implements MenuProvider, MonitoredPlant, com.modtek.core.machine.LitMultiblock {
    public static final int SLOT_ANODE = 0, SLOT_CATHODE = 1, SLOT_RESERVE_A = 2, SLOT_RESERVE_B = 3, SLOTS = 4;
    public static final int BATH_MAX = 6_000, TANK_MAX = 8_000, BUFFER = 500_000, MAX_PUSH = 32_768;
    static final int FILL_RATE = 50, PUMP_RATE = 3, CHECK_INTERVAL = 20;

    public static final int F_FORMED = 1, F_RUNNING = 2, F_OVERLOAD = 4, F_HEAT = 8, F_GENERATING = 16, F_CONNECTED = 32,
            F_SPENT_FULL = 64, F_SATURATED = 128;
    public static final int DATA_COUNT = 15;

    private final ItemStackHandler items = new ItemStackHandler(SLOTS) {
        @Override
        public boolean isItemValid(int slot, @Nonnull ItemStack stack) {
            return ElectrochemMetal.of(stack) != ElectrochemMetal.NONE;
        }

        @Override
        public int getSlotLimit(int slot) {
            return slot < SLOT_RESERVE_A ? 1 : 64;                          // placa ativa: uma de cada vez
        }

        @Override
        protected void onContentsChanged(int slot) {
            setChanged();
        }
    };
    private final GenStorage energy = new GenStorage();
    private final FluidTank clean = new FluidTank(TANK_MAX, fs -> isAcid(fs.getFluid())) {
        @Override
        protected void onContentsChanged() {
            setChanged();
        }
    };
    private final FluidTank spent = new FluidTank(TANK_MAX) {
        @Override
        protected void onContentsChanged() {
            setChanged();
        }
    };
    private final IFluidHandler inHandler = new IFluidHandler() {
        @Override public int getTanks() { return 1; }
        @Nonnull @Override public FluidStack getFluidInTank(int tank) { return clean.getFluid(); }
        @Override public int getTankCapacity(int tank) { return TANK_MAX; }
        @Override public boolean isFluidValid(int tank, @Nonnull FluidStack stack) { return isAcid(stack.getFluid()); }
        @Override public int fill(FluidStack resource, FluidAction action) { return formed ? clean.fill(resource, action) : 0; }
        @Nonnull @Override public FluidStack drain(FluidStack resource, FluidAction action) { return FluidStack.EMPTY; }
        @Nonnull @Override public FluidStack drain(int maxDrain, FluidAction action) { return FluidStack.EMPTY; }
    };
    private final IFluidHandler outHandler = new IFluidHandler() {
        @Override public int getTanks() { return 1; }
        @Nonnull @Override public FluidStack getFluidInTank(int tank) { return spent.getFluid(); }
        @Override public int getTankCapacity(int tank) { return TANK_MAX; }
        @Override public boolean isFluidValid(int tank, @Nonnull FluidStack stack) { return false; }
        @Override public int fill(FluidStack resource, FluidAction action) { return 0; }
        @Nonnull @Override public FluidStack drain(FluidStack resource, FluidAction action) { return spent.drain(resource, action); }
        @Nonnull @Override public FluidStack drain(int maxDrain, FluidAction action) { return spent.drain(maxDrain, action); }
    };
    private LazyOptional<IEnergyStorage> energyCap = LazyOptional.of(() -> energy);
    private LazyOptional<IFluidHandler> inCap = LazyOptional.of(() -> inHandler);
    private LazyOptional<IFluidHandler> outCap = LazyOptional.of(() -> outHandler);
    private LazyOptional<IItemHandler> feederCap = LazyOptional.of(() -> new RangedWrapper(items, SLOT_RESERVE_A, SLOTS));

    // ---- estado salvo
    private boolean formed, running, overload;
    private int bath, lifeA, lifeB;
    private float saturation;
    private Fluid bathFluid = Fluids.EMPTY;
    private ElectrochemMetal lastA = ElectrochemMetal.NONE, lastB = ElectrochemMetal.NONE;

    // ---- calculado
    private boolean heatBelow, generating, connected;
    private float output;
    private int pushed, checkTimer;
    private Pair pair = Pair.NONE;
    private final List<BlockPos> energyPorts = new ArrayList<>(), linked = new ArrayList<>();

    // ---- cliente (renderizador)
    private ElectrochemMetal metalA = ElectrochemMetal.NONE, metalB = ElectrochemMetal.NONE;
    private float wearA, wearB, shownBath, shownSat;

    private final ContainerData data = new ContainerData() {
        @Override
        public int get(int i) {
            return switch (i) {
                case 0 -> energy.getEnergyStored() & 0xFFFF;
                case 1 -> energy.getEnergyStored() >>> 16;
                case 2 -> Math.round(output);
                case 3 -> bath;
                case 4 -> Math.round(saturation * 1000);
                case 5 -> clean.getFluidAmount();
                case 6 -> spent.getFluidAmount();
                case 7 -> flags();
                case 8 -> lifeLeft(SLOT_ANODE, lifeA);
                case 9 -> lifeLeft(SLOT_CATHODE, lifeB);
                case 10 -> pair.ordinal();
                case 11 -> pushed;
                case 12 -> ElectrochemMetal.of(items.getStackInSlot(SLOT_ANODE)).ordinal();
                case 13 -> ElectrochemMetal.of(items.getStackInSlot(SLOT_CATHODE)).ordinal();
                case 14 -> clean.isEmpty() ? 0 : clean.getFluid().getFluid().is(FluidTags.WATER) ? 1 : 2;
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

    public ElectrochemControllerBlockEntity(BlockPos pos, BlockState state) {
        super(ModBlockEntities.ELECTROCHEM_CONTROLLER.get(), pos, state);
    }

    /** Acido de outro mod (nome com "acid") ou agua, como reserva para testes. */
    public static boolean isAcid(Fluid fluid) {
        if (fluid == Fluids.EMPTY) return false;
        if (fluid.is(FluidTags.WATER)) return true;
        ResourceLocation id = ForgeRegistries.FLUIDS.getKey(fluid);
        return id != null && id.getPath().contains("acid");
    }

    /** Vida restante da placa ativa em milesimos (0 sem placa). */
    private int lifeLeft(int slot, int used) {
        if (items.getStackInSlot(slot).isEmpty()) return 0;
        Pair p = pair == Pair.NONE ? Pair.BASIC : pair;
        return Mth.clamp(1000 - used * 1000 / p.life, 0, 1000);
    }

    // =============================================================================================
    // Estrutura 5x4x3
    // =============================================================================================
    public record Problem(@Nullable Block expected, BlockPos pos) {}

    private Direction facing() {
        return getBlockState().getValue(ElectrochemControllerBlock.FACING);
    }

    public BlockPos baseCenter() {
        return worldPosition.relative(facing().getOpposite());
    }

    /** a = largura (-2..2), b = profundidade (-1 = fileira do terminal .. 1), y = camada (0..3). */
    public BlockPos cell(int a, int b, int y) {
        Direction back = facing().getOpposite();
        return baseCenter().relative(back, b).relative(back.getClockWise(), a).above(y);
    }

    /** Eixo do comprimento do tanque (3 blocos de interior). */
    public Direction.Axis longAxis() {
        return facing().getClockWise().getAxis();
    }

    /** Caixa do interior (3x2x1) em coordenadas de mundo. */
    public AABB interior() {
        return new AABB(cell(-1, 0, 1)).minmax(new AABB(cell(1, 0, 2)));
    }

    private boolean inside(BlockPos p) {
        BlockPos c = baseCenter();
        int along = longAxis() == Direction.Axis.X ? p.getX() - c.getX() : p.getZ() - c.getZ();
        int across = longAxis() == Direction.Axis.X ? p.getZ() - c.getZ() : p.getX() - c.getX();
        return Math.abs(along) <= 2 && Math.abs(across) <= 1 && p.getY() >= c.getY() && p.getY() <= c.getY() + 3;
    }

    @Nullable
    private Problem check(List<BlockPos> in, List<BlockPos> out, List<BlockPos> power, List<BlockPos> feeder) {
        if (level == null) return new Problem(null, worldPosition);
        for (int y = 0; y <= 3; y++) {
            for (int a = -2; a <= 2; a++) {
                for (int b = -1; b <= 1; b++) {
                    BlockPos p = cell(a, b, y);
                    if (p.equals(worldPosition)) continue;
                    BlockState s = level.getBlockState(p);
                    boolean interior = b == 0 && Math.abs(a) <= 1;
                    Block want;
                    if (y == 0) {
                        if (s.is(ModBlocks.ELECTROCHEM_FLUID_IN.get()) && in.isEmpty()) { in.add(p); continue; }
                        if (s.is(ModBlocks.ELECTROCHEM_FLUID_OUT.get()) && out.isEmpty()) { out.add(p); continue; }
                        if (s.is(ModBlocks.ELECTROCHEM_ENERGY_PORT.get()) && power.isEmpty()) { power.add(p); continue; }
                        want = ModBlocks.ELECTROCHEM_TANK_BASE.get();
                    } else if (y == 3) {
                        if (interior) {
                            want = ModBlocks.ELECTROCHEM_ELECTRODE_RACK.get();
                        } else {
                            if (s.is(ModBlocks.ELECTROCHEM_PLATE_FEEDER.get()) && feeder.isEmpty()) { feeder.add(p); continue; }
                            want = ModBlocks.ELECTROCHEM_EXHAUST.get();
                        }
                    } else if (interior) {
                        if (s.isAir()) continue;
                        return new Problem(null, p);
                    } else {
                        want = ModBlocks.ELECTROCHEM_GLASS.get();
                    }
                    if (!s.is(want)) return new Problem(want, p);
                }
            }
        }
        return null;
    }

    public void tryFormBy(Player player) {
        List<BlockPos> in = new ArrayList<>(), out = new ArrayList<>(), power = new ArrayList<>(), feeder = new ArrayList<>();
        Problem problem = check(in, out, power, feeder);
        if (problem == null) {
            setFormed(true, in, out, power, feeder);
            return;
        }
        BlockPos p = problem.pos();
        Component where = Component.literal(p.getX() + " " + p.getY() + " " + p.getZ());
        player.displayClientMessage(problem.expected() == null
                ? Component.translatable("message.modtek.electrochem.need_air", where)
                : Component.translatable("message.modtek.electrochem.missing", problem.expected().getName(), where), true);
    }

    private void setFormed(boolean value, List<BlockPos> in, List<BlockPos> out, List<BlockPos> power, List<BlockPos> feeder) {
        if (level == null) return;
        if (value) com.modtek.core.diary.Diary.near(level, worldPosition, "form");
        for (BlockPos p : linked) link(p, false);
        linked.clear();
        energyPorts.clear();
        energyPorts.addAll(power);
        for (List<BlockPos> list : List.of(in, out, power, feeder)) {
            for (BlockPos p : list) {
                link(p, true);
                linked.add(p);
            }
        }
        if (value == formed) return;
        formed = value;
        setShellFormed(value);
        level.setBlock(worldPosition, getBlockState().setValue(ElectrochemControllerBlock.FORMED, value), Block.UPDATE_ALL);
        if (!value) {
            running = false;
            for (LazyOptional<?> cap : List.of(energyCap, inCap, outCap, feederCap)) cap.invalidate();
            energyCap = LazyOptional.of(() -> energy);
            inCap = LazyOptional.of(() -> inHandler);
            outCap = LazyOptional.of(() -> outHandler);
            feederCap = LazyOptional.of(() -> new RangedWrapper(items, SLOT_RESERVE_A, SLOTS));
        }
        Component msg = Component.translatable(value ? "message.modtek.electrochem.formed" : "message.modtek.electrochem.broken");
        for (Player pl : level.players()) {
            if (pl.distanceToSqr(worldPosition.getX() + .5, worldPosition.getY() + .5, worldPosition.getZ() + .5) < 24 * 24) {
                pl.displayClientMessage(msg, true);
            }
        }
        com.modtek.core.ModSounds.play(level, worldPosition, value ? "electrochem.start" : "electrochem.stop",
                0.85f, value ? 1.05f : 0.95f);
        setChanged();
        sync();
    }

    private void link(BlockPos p, boolean on) {
        if (level != null && level.getBlockEntity(p) instanceof ElectrochemPortBlockEntity port) {
            port.setController(on ? worldPosition : null);
        }
    }

    public void onBroken() {
        for (BlockPos p : linked) link(p, false);
        setShellFormed(false);
    }

    private void setShellFormed(boolean value) {
        if (level == null) return;
        for (int y = 0; y <= 3; y++) {
            for (int a = -2; a <= 2; a++) {
                for (int b = -1; b <= 1; b++) {
                    BlockPos p = cell(a, b, y);
                    if (p.equals(worldPosition)) continue;
                    BlockState s = level.getBlockState(p);
                    if (s.hasProperty(ElectrochemControllerBlock.FORMED) && s.getValue(ElectrochemControllerBlock.FORMED) != value) {
                        level.setBlock(p, s.setValue(ElectrochemControllerBlock.FORMED, value), Block.UPDATE_ALL);
                    }
                }
            }
        }
    }

    public boolean isFormed() {
        return formed;
    }

    public LazyOptional<?> portCap(ElectrochemPortBlock.Kind kind) {
        if (!formed) return LazyOptional.empty();
        return switch (kind) {
            case FLUID_IN -> inCap;
            case FLUID_OUT -> outCap;
            case ENERGY -> energyCap;
            case FEEDER -> feederCap;
        };
    }

    // =============================================================================================
    // Servidor
    // =============================================================================================
    public void serverTick(Level level) {
        if (--checkTimer <= 0) {
            checkTimer = CHECK_INTERVAL;
            List<BlockPos> in = new ArrayList<>(), out = new ArrayList<>(), power = new ArrayList<>(), feeder = new ArrayList<>();
            boolean ok = check(in, out, power, feeder) == null;
            if (ok || formed) setFormed(ok, in, out, power, feeder);
            heatBelow = formed && heatUnderBase(level);
        }
        boolean wasGen = generating, wasOver = overloadActive();
        int oldBath = bath;
        float oldSat = saturation;

        refillPlates();
        circulate();

        ElectrochemMetal a = ElectrochemMetal.of(items.getStackInSlot(SLOT_ANODE));
        ElectrochemMetal b = ElectrochemMetal.of(items.getStackInSlot(SLOT_CATHODE));
        if (a != lastA) { lifeA = 0; lastA = a; }
        if (b != lastB) { lifeB = 0; lastB = b; }
        pair = ElectrochemMetal.pair(a, b);

        float submerged = Mth.clamp(bath / (BATH_MAX * 0.6f), 0f, 1f);
        generating = formed && running && pair != Pair.NONE && bath > 0 && saturation < 1f;
        output = 0f;
        if (generating) {
            int mult = overloadActive() ? 2 : 1;
            output = pair.output * (1f - saturation) * submerged * mult;
            output *= com.modtek.surgery.Docking.boost(this);
            energy.add(com.modtek.core.ModConfig.scaleGen(output));
            saturation = Math.min(1f, saturation + pair.saturation * mult);
            lifeA += mult;
            lifeB += mult;
            if (lifeA >= pair.life) { items.extractItem(SLOT_ANODE, 1, false); lifeA = 0; lastA = ElectrochemMetal.NONE; }
            if (lifeB >= pair.life) { items.extractItem(SLOT_CATHODE, 1, false); lifeB = 0; lastB = ElectrochemMetal.NONE; }
            refillPlates(a, b);
            long t = level.getGameTime();
            if (t % 40 == 0) {
                level.playSound(null, cell(0, 0, 1), SoundEvents.BUBBLE_COLUMN_UPWARDS_AMBIENT, SoundSource.BLOCKS, 0.35f, 1.2f);
            }
            if (overloadActive() && t % 30 == 0) {
                level.playSound(null, cell(0, 0, 3), SoundEvents.FIRE_EXTINGUISH, SoundSource.BLOCKS, 0.3f, 1.4f);
            }
        }
        pushed = formed ? pushEnergy(level) : 0;

        if (wasGen != generating || wasOver != overloadActive() || level.getGameTime() % 10 == 0
                && (oldBath != bath || Math.abs(oldSat - saturation) > 0f || generating)) {
            sync();
        }
        setChanged();
    }

    public boolean overloadActive() {
        return formed && (overload || heatBelow);
    }

    private boolean heatUnderBase(Level level) {
        for (int a = -2; a <= 2; a++) {
            for (int b = -1; b <= 1; b++) {
                BlockState s = level.getBlockState(cell(a, b, 0).below());
                if (s.is(Blocks.LAVA) || s.is(Blocks.MAGMA_BLOCK) || s.is(BlockTags.FIRE)
                        || s.is(BlockTags.CAMPFIRES) && s.getValue(CampfireBlock.LIT)) {
                    return true;
                }
            }
        }
        return false;
    }

    /** Enche o banho com acido limpo e, com a bomba, troca acido gasto por limpo. */
    private void circulate() {
        if (!formed || clean.isEmpty()) return;
        Fluid fluid = clean.getFluid().getFluid();
        if (bath > 0 && bathFluid != fluid && bathFluid != Fluids.EMPTY) {         // outro acido: escoa o velho pela Saida e so depois enche
            bath -= spent.fill(new FluidStack(bathFluid, Math.min(FILL_RATE, bath)), IFluidHandler.FluidAction.EXECUTE);
            if (bath > 0) return;
            saturation = 0f;
        }
        int space = BATH_MAX - bath;
        if (space > 0) {
            int mv = Math.min(FILL_RATE, Math.min(space, clean.getFluidAmount()));
            saturation = bath + mv > 0 ? saturation * bath / (bath + mv) : 0f;
            bath += mv;
            bathFluid = fluid;
            clean.drain(mv, IFluidHandler.FluidAction.EXECUTE);
        } else if (saturation > 0.001f && clean.getFluidAmount() >= PUMP_RATE
                && spent.fill(new FluidStack(bathFluid, PUMP_RATE), IFluidHandler.FluidAction.SIMULATE) == PUMP_RATE) {
            spent.fill(new FluidStack(bathFluid, PUMP_RATE), IFluidHandler.FluidAction.EXECUTE);
            clean.drain(PUMP_RATE, IFluidHandler.FluidAction.EXECUTE);
            saturation *= (bath - PUMP_RATE) / (float) bath;
        }
    }

    private void refillPlates() {
        refillPlates(lastA, lastB);
    }

    /** Placa ativa vazia: puxa da reserva, preferindo o mesmo metal que estava; senao um que feche par. */
    private void refillPlates(ElectrochemMetal prevA, ElectrochemMetal prevB) {
        for (int slot = SLOT_ANODE; slot <= SLOT_CATHODE; slot++) {
            if (!items.getStackInSlot(slot).isEmpty()) continue;
            ElectrochemMetal prev = slot == SLOT_ANODE ? prevA : prevB;
            ElectrochemMetal other = ElectrochemMetal.of(items.getStackInSlot(slot == SLOT_ANODE ? SLOT_CATHODE : SLOT_ANODE));
            int pick = -1;
            for (int r = SLOT_RESERVE_A; r < SLOTS && pick < 0; r++) {
                if (prev != ElectrochemMetal.NONE && ElectrochemMetal.of(items.getStackInSlot(r)) == prev) pick = r;
            }
            for (int r = SLOT_RESERVE_A; r < SLOTS && pick < 0; r++) {
                ElectrochemMetal m = ElectrochemMetal.of(items.getStackInSlot(r));
                if (m != ElectrochemMetal.NONE && (other == ElectrochemMetal.NONE || ElectrochemMetal.pair(m, other) != Pair.NONE)) pick = r;
            }
            if (pick >= 0) {
                items.setStackInSlot(slot, items.extractItem(pick, 1, false));
            }
        }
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
        if (overload) f |= F_OVERLOAD;
        if (heatBelow) f |= F_HEAT;
        if (generating) f |= F_GENERATING;
        if (connected) f |= F_CONNECTED;
        if (spent.getFluidAmount() >= TANK_MAX) f |= F_SPENT_FULL;
        if (saturation >= 1f) f |= F_SATURATED;
        return f;
    }

    /** 0 = Ligar/Desligar, 1 = Sobrecarga. */
    public void pressButton(int id) {
        if (id == 0) running = formed && !running;
        else if (id == 1) overload = !overload;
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
        shownBath += (bath - shownBath) * 0.1f;
        com.modtek.core.client.MachineSounds.tick(this, "electrochem", baseCenter().above(1), formed && generating ? (overloadActive() ? 1f : 0.7f) : 0f, 0.8f, 0.95f, 1.1f);
        com.modtek.core.machine.LitMultiblock.update(this);
        shownSat += (saturation - shownSat) * 0.05f;
        if (formed && generating && overloadActive()) {                       // vapor acido nos exaustores
            for (int i = 0; i < 2; i++) {
                int a = level.random.nextInt(5) - 2, b = level.random.nextInt(3) - 1;
                if (b == 0 && Math.abs(a) <= 1) b = level.random.nextBoolean() ? -1 : 1;
                BlockPos p = cell(a, b, 3);
                double x = p.getX() + .2 + level.random.nextDouble() * .6, z = p.getZ() + .2 + level.random.nextDouble() * .6;
                level.addParticle(level.random.nextInt(3) == 0 ? com.modtek.core.ModParticles.BUBBLE.get() : com.modtek.core.ModParticles.STEAM.get(),
                        x, p.getY() + 1.05, z, 0, 0.05 + level.random.nextDouble() * 0.05, 0);
            }
        }
    }

    public float bathLevel() { return Mth.clamp(shownBath / BATH_MAX, 0f, 1f); }
    public float shownSaturation() { return shownSat; }
    public boolean generating() { return generating; }
    public boolean overloadVisual() { return overloadActive(); }
    public ElectrochemMetal metalA() { return metalA; }
    public ElectrochemMetal metalB() { return metalB; }
    /** Fracao de placa que sobra (1 nova .. 0 gasta). */
    public float wearA() { return wearA; }
    public float wearB() { return wearB; }

    // =============================================================================================
    // Menu, capabilities, NBT e sincronia
    // =============================================================================================
    public ItemStackHandler items() {
        return items;
    }

    @Override
    public Component getDisplayName() {
        return Component.translatable("gui.modtek.electrochem.title");
    }

    @Nullable
    @Override
    public AbstractContainerMenu createMenu(int id, Inventory inv, Player player) {
        return new ElectrochemMenu(id, inv, this, data);
    }

    @Override
    public void invalidateCaps() {
        super.invalidateCaps();
        for (LazyOptional<?> cap : List.of(energyCap, inCap, outCap, feederCap)) cap.invalidate();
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
        tag.put("Clean", clean.writeToNBT(new CompoundTag()));
        tag.put("Spent", spent.writeToNBT(new CompoundTag()));
        tag.putBoolean("Formed", formed);
        tag.putBoolean("Running", running);
        tag.putBoolean("Overload", overload);
        tag.putInt("Bath", bath);
        tag.putFloat("Saturation", saturation);
        ResourceLocation fid = ForgeRegistries.FLUIDS.getKey(bathFluid);
        if (fid != null) tag.putString("BathFluid", fid.toString());
        tag.putInt("LifeA", lifeA);
        tag.putInt("LifeB", lifeB);
        tag.putByte("LastA", (byte) lastA.ordinal());
        tag.putByte("LastB", (byte) lastB.ordinal());
    }

    @Override
    public void load(CompoundTag tag) {
        super.load(tag);
        if (tag.contains("Items")) items.deserializeNBT(tag.getCompound("Items"));
        energy.set(tag.getInt("Energy"));
        clean.readFromNBT(tag.getCompound("Clean"));
        spent.readFromNBT(tag.getCompound("Spent"));
        formed = tag.getBoolean("Formed");
        running = tag.getBoolean("Running");
        overload = tag.getBoolean("Overload");
        bath = tag.getInt("Bath");
        saturation = tag.getFloat("Saturation");
        Fluid f = tag.contains("BathFluid") ? ForgeRegistries.FLUIDS.getValue(new ResourceLocation(tag.getString("BathFluid"))) : null;
        bathFluid = f == null ? Fluids.EMPTY : f;
        lifeA = tag.getInt("LifeA");
        lifeB = tag.getInt("LifeB");
        lastA = ElectrochemMetal.byId(tag.getByte("LastA"));
        lastB = ElectrochemMetal.byId(tag.getByte("LastB"));
    }

    @Override
    public CompoundTag getUpdateTag() {
        CompoundTag tag = super.getUpdateTag();
        tag.putBoolean("Formed", formed);
        tag.putBoolean("Gen", generating);
        tag.putBoolean("Over", overloadActive());
        tag.putInt("Bath", bath);
        tag.putFloat("Sat", saturation);
        tag.putByte("MA", (byte) ElectrochemMetal.of(items.getStackInSlot(SLOT_ANODE)).ordinal());
        tag.putByte("MB", (byte) ElectrochemMetal.of(items.getStackInSlot(SLOT_CATHODE)).ordinal());
        tag.putFloat("WA", lifeLeft(SLOT_ANODE, lifeA) / 1000f);
        tag.putFloat("WB", lifeLeft(SLOT_CATHODE, lifeB) / 1000f);
        return tag;
    }

    @Override
    public void handleUpdateTag(CompoundTag tag) {
        formed = tag.getBoolean("Formed");
        generating = tag.getBoolean("Gen");
        heatBelow = false;
        overload = tag.getBoolean("Over");
        bath = tag.getInt("Bath");
        saturation = tag.getFloat("Sat");
        metalA = ElectrochemMetal.byId(tag.getByte("MA"));
        metalB = ElectrochemMetal.byId(tag.getByte("MB"));
        wearA = tag.getFloat("WA");
        wearB = tag.getFloat("WB");
        if (shownBath == 0f) shownBath = bath;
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
        return new AABB(worldPosition.offset(-4, 0, -4), worldPosition.offset(5, 5, 5));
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
        return java.util.Map.of("acid", (double) clean.getFluidAmount(), "plates", Math.min(com.modtek.ai.AiForecast.left(items.getStackInSlot(SLOT_ANODE)), com.modtek.ai.AiForecast.left(items.getStackInSlot(SLOT_CATHODE))) + com.modtek.ai.AiForecast.left(items.getStackInSlot(SLOT_RESERVE_A)) + com.modtek.ai.AiForecast.left(items.getStackInSlot(SLOT_RESERVE_B)));
    }

    @Override
    public String plantIssue() {
        if (!formed) return "unformed";
        if (pair == Pair.NONE) return "no_plates";
        if (bath <= 0) return "no_acid";
        if (saturation >= 0.95f) return spent.getFluidAmount() >= TANK_MAX - PUMP_RATE ? "spent_full" : "saturated";
        if (!running) return "off";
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
        return generating ? 10 : 0;
    }
}
