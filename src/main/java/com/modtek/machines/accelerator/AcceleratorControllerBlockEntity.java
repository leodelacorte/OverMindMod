package com.modtek.machines.accelerator;

import com.modtek.machines.MonitoredPlant;

import java.util.ArrayList;
import java.util.List;

import javax.annotation.Nonnull;
import javax.annotation.Nullable;

import com.modtek.core.ModBlockEntities;
import com.modtek.core.ModBlocks;
import com.modtek.core.ModItems;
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
import net.minecraft.world.item.Items;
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

/**
 * Terminal do Acelerador de Particulas em Anel (multibloco 7x3x7, Era 3). Confere o anel a cada segundo e simula:
 * <ul>
 * <li><b>Aceleracao:</b> com os superimas supercondutores (abaixo de 6 K) o feixe sobe ate 0,999c, gastando FE da
 * Entrada de Ignicao (depois, da propria geracao);</li>
 * <li><b>Criogenia:</b> refrigerante criogenico (ou agua, gastando 3x) puxa os imas para 4,2 K. Sem ele, o feixe
 * aquece os imas; em 9,2 K (critico do NbTi) acontece o <b>quench</b>: desligamento de emergencia, vapor e faiscas
 * nos 4 cantos, feixe zerado, imas a 40 K (sem destruir blocos);</li>
 * <li><b>Colisao:</b> acima de 0,80c, com Colisao Continua ligada e materia-alvo no slot, gera 250 mil FE/t (padrao),
 * 750 mil (avancado) ou 1,5 milhao (exotico), escalando com a velocidade; cada ciclo gasta 1 alvo e produz 1 Isotopo
 * Exotico (menos quando o proprio isotopo e o alvo).</li>
 * </ul>
 */
public class AcceleratorControllerBlockEntity extends BlockEntity implements MenuProvider, MonitoredPlant, com.modtek.core.machine.LitMultiblock {
    public static final int SLOT_TARGET = 0, SLOT_ISOTOPE = 1, SLOTS = 2;
    public static final int IN_BUFFER = 2_000_000, OUT_BUFFER = 50_000_000, IN_RATE = 100_000, MAX_PUSH = 2_000_000, COOL_MAX = 16_000;
    public static final int ACCEL_COST = 15_000, CYCLE_STANDARD = 600, CYCLE_ADVANCED = 400;
    public static final float V_MAX = 0.999f, V_COLLIDE = 0.80f, T_SUPER = 6f, T_QUENCH = 9.2f, T_BASE = 4.2f, T_AMBIENT = 300f;
    static final int CHECK_INTERVAL = 20;

    public static final int F_FORMED = 1, F_RUNNING = 2, F_COLLIDE = 4, F_COLLIDING = 8, F_QUENCHED = 16, F_CONNECTED = 32,
            F_NO_COOLANT = 64, F_DUMPING = 128, F_NO_POWER = 256;
    public static final int DATA_COUNT = 16;

    private final ItemStackHandler items = new ItemStackHandler(SLOTS) {
        @Override
        public boolean isItemValid(int slot, @Nonnull ItemStack stack) {
            return slot == SLOT_TARGET ? targetTier(stack) > 0 : stack.is(ModItems.EXOTIC_ISOTOPE.get());
        }

        @Override
        protected void onContentsChanged(int slot) {
            setChanged();
        }
    };
    /** Porta de particulas: so poe alvo (slot 0) e so tira isotopo (slot 1). */
    private final IItemHandler port = new IItemHandler() {
        @Override public int getSlots() { return 2; }
        @Nonnull @Override public ItemStack getStackInSlot(int slot) { return items.getStackInSlot(slot); }
        @Nonnull @Override public ItemStack insertItem(int slot, @Nonnull ItemStack stack, boolean simulate) {
            return slot == SLOT_TARGET ? items.insertItem(SLOT_TARGET, stack, simulate) : stack;
        }
        @Nonnull @Override public ItemStack extractItem(int slot, int amount, boolean simulate) {
            return slot == SLOT_ISOTOPE ? items.extractItem(SLOT_ISOTOPE, amount, simulate) : ItemStack.EMPTY;
        }
        @Override public int getSlotLimit(int slot) { return 64; }
        @Override public boolean isItemValid(int slot, @Nonnull ItemStack stack) { return slot == SLOT_TARGET && targetTier(stack) > 0; }
    };
    private final Storage input = new Storage(IN_BUFFER, IN_RATE, 0);
    private final Storage output = new Storage(OUT_BUFFER, 0, MAX_PUSH);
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
    private LazyOptional<IEnergyStorage> inCap = LazyOptional.of(() -> input);
    private LazyOptional<IEnergyStorage> outCap = LazyOptional.of(() -> output);
    private LazyOptional<IFluidHandler> coolantCap = LazyOptional.of(() -> coolantIn);
    private LazyOptional<IItemHandler> itemCap = LazyOptional.of(() -> port);

    // ---- estado salvo
    private boolean formed, running, collideMode = true, quenched, dumping;
    private float speed, temperature = T_AMBIENT, coolAccum;
    private int progress, cycleTier;
    /** O alvo deste ciclo era um Isotopo Exotico: rende o FE maximo, mas nao devolve isotopo (senao seria combustivel infinito). */
    private boolean burningIsotope;

    // ---- calculado
    private float generated, consumed;
    private int pushed, checkTimer;
    private boolean connected, colliding, noPower;
    private final List<BlockPos> outPorts = new ArrayList<>(), linked = new ArrayList<>();

    // ---- cliente
    private float clientSpeed, beamPhase, prevBeamPhase, flash;

    private final ContainerData data = new ContainerData() {
        @Override
        public int get(int i) {
            return switch (i) {
                case 0 -> output.getEnergyStored() & 0xFFFF;
                case 1 -> output.getEnergyStored() >>> 16;
                case 2 -> input.getEnergyStored() & 0xFFFF;
                case 3 -> input.getEnergyStored() >>> 16;
                case 4 -> Math.round(speed * 1000);
                case 5 -> Math.round(Math.min(temperature, 3000f) * 10);
                case 6 -> coolant.getFluidAmount();
                case 7 -> coolantKind();
                case 8 -> flags();
                case 9 -> Math.round(generated) & 0xFFFF;
                case 10 -> Math.round(consumed);
                case 11 -> cycleTier == 0 ? 0 : progress * 1000 / cycleLength(cycleTier);
                case 12 -> pushed & 0xFFFF;
                case 13 -> targetTier(items.getStackInSlot(SLOT_TARGET));
                case 14 -> Math.round(generated) >>> 16;
                case 15 -> pushed >>> 16;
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

    public AcceleratorControllerBlockEntity(BlockPos pos, BlockState state) {
        super(ModBlockEntities.ACCELERATOR_CONTROLLER.get(), pos, state);
    }

    /** 1 = padrao (250k FE/t); 2 = avancado (750k FE/t); 3 = exotico (Nether Star / Isotopo Exotico: 1.5M FE/t). */
    public static int targetTier(ItemStack stack) {
        if (stack.is(Items.NETHER_STAR) || stack.is(ModItems.EXOTIC_ISOTOPE.get())) return 3;
        if (stack.is(ModItems.PRECIPITATED_CRYSTAL.get()) || stack.is(Items.DIAMOND) || stack.is(Items.AMETHYST_SHARD)) return 2;
        if (stack.is(Items.QUARTZ) || stack.is(Items.IRON_INGOT) || stack.is(Items.GOLD_INGOT)) return 1;
        return 0;
    }

    public static int tierOutput(int tier) {
        return tier == 3 ? 1_500_000 : tier == 2 ? 750_000 : tier == 1 ? 250_000 : 0;
    }

    static int cycleLength(int tier) {
        return tier == 2 ? CYCLE_ADVANCED : CYCLE_STANDARD;
    }

    /** Criogenico (fluido abaixo de 150 K de outro mod) ou agua como reserva (gasta 3x). */
    public static boolean isCoolant(Fluid fluid) {
        return fluid.is(FluidTags.WATER) || fluid.getFluidType().getTemperature() < 150;
    }

    private int coolantKind() {
        if (coolant.isEmpty()) return 0;
        return coolant.getFluid().getFluid().is(FluidTags.WATER) ? 1 : 2;
    }

    // =============================================================================================
    // Estrutura 7x3x7 (anel oco)
    // =============================================================================================
    public record Problem(@Nullable Block expected, BlockPos pos) {}

    private Direction facing() {
        return getBlockState().getValue(AcceleratorControllerBlock.FACING);
    }

    /** Centro do anel (3 blocos atras do terminal, na camada da base). */
    public BlockPos ringCenter() {
        return worldPosition.relative(facing().getOpposite(), 3);
    }

    /** a = lado (-3..3), d = profundidade (-3 = fileira do terminal .. 3 = fundo), y = camada (0..2). */
    public BlockPos cell(int a, int d, int y) {
        Direction back = facing().getOpposite();
        return ringCenter().relative(back, d).relative(back.getClockWise(), a).above(y);
    }

    public BlockPos chamber() {
        return cell(0, 3, 1);
    }

    private boolean onRing(BlockPos p) {
        BlockPos c = ringCenter();
        int dx = Math.abs(p.getX() - c.getX()), dz = Math.abs(p.getZ() - c.getZ());
        return dx <= 3 && dz <= 3 && (dx == 3 || dz == 3) && p.getY() >= c.getY() && p.getY() <= c.getY() + 2;
    }

    @Nullable
    private Problem check(List<BlockPos> in, List<BlockPos> out, List<BlockPos> cool, List<BlockPos> item) {
        if (level == null) return new Problem(null, worldPosition);
        for (int y = 0; y <= 2; y++) {
            for (int a = -3; a <= 3; a++) {
                for (int d = -3; d <= 3; d++) {
                    if (Math.abs(a) != 3 && Math.abs(d) != 3) continue;           // interior livre
                    BlockPos p = cell(a, d, y);
                    if (p.equals(worldPosition)) continue;
                    BlockState s = level.getBlockState(p);
                    boolean corner = Math.abs(a) == 3 && Math.abs(d) == 3;
                    Block want;
                    if (corner) {
                        want = ModBlocks.ACCELERATOR_SUPERMAGNET.get();
                    } else if (y == 0) {
                        if (s.is(ModBlocks.ACCELERATOR_ENERGY_IN.get()) && in.isEmpty()) { in.add(p); continue; }
                        if (s.is(ModBlocks.ACCELERATOR_ENERGY_OUT.get()) && out.isEmpty()) { out.add(p); continue; }
                        if (s.is(ModBlocks.ACCELERATOR_COOLANT_PORT.get()) && cool.isEmpty()) { cool.add(p); continue; }
                        if (s.is(ModBlocks.ACCELERATOR_ITEM_PORT.get()) && item.isEmpty()) { item.add(p); continue; }
                        want = ModBlocks.ACCELERATOR_CASING.get();
                    } else if (y == 1) {
                        want = a == 0 && d == 3 ? ModBlocks.ACCELERATOR_COLLISION_CHAMBER.get() : ModBlocks.ACCELERATOR_BEAM_GLASS.get();
                    } else {
                        want = ModBlocks.ACCELERATOR_CASING.get();
                    }
                    if (!s.is(want)) return new Problem(want, p);
                }
            }
        }
        return null;
    }

    public void tryFormBy(Player player) {
        List<BlockPos> in = new ArrayList<>(), out = new ArrayList<>(), cool = new ArrayList<>(), item = new ArrayList<>();
        Problem problem = check(in, out, cool, item);
        if (problem == null) {
            setFormed(true, in, out, cool, item);
            return;
        }
        BlockPos p = problem.pos();
        Component where = Component.literal(p.getX() + " " + p.getY() + " " + p.getZ());
        player.displayClientMessage(Component.translatable("message.modtek.accelerator.missing",
                problem.expected() == null ? Component.literal("?") : problem.expected().getName(), where), true);
    }

    private void setFormed(boolean value, List<BlockPos> in, List<BlockPos> out, List<BlockPos> cool, List<BlockPos> item) {
        if (level == null) return;
        if (value) com.modtek.core.diary.Diary.near(level, worldPosition, "form");
        if (value) com.modtek.core.diary.Diary.near(level, worldPosition, "collider");
        for (BlockPos p : linked) link(p, false);
        linked.clear();
        outPorts.clear();
        outPorts.addAll(out);
        for (List<BlockPos> list : List.of(in, out, cool, item)) {
            for (BlockPos p : list) {
                link(p, true);
                linked.add(p);
            }
        }
        if (value == formed) return;
        formed = value;
        setShellFormed(value);
        level.setBlock(worldPosition, getBlockState().setValue(AcceleratorControllerBlock.FORMED, value), Block.UPDATE_ALL);
        if (!value) {
            running = false;
            speed = 0f;
            for (LazyOptional<?> cap : List.of(inCap, outCap, coolantCap, itemCap)) cap.invalidate();
            inCap = LazyOptional.of(() -> input);
            outCap = LazyOptional.of(() -> output);
            coolantCap = LazyOptional.of(() -> coolantIn);
            itemCap = LazyOptional.of(() -> port);
        }
        Component msg = Component.translatable(value ? "message.modtek.accelerator.formed" : "message.modtek.accelerator.broken");
        for (Player pl : level.players()) {
            if (pl.distanceToSqr(worldPosition.getX() + .5, worldPosition.getY() + .5, worldPosition.getZ() + .5) < 32 * 32) {
                pl.displayClientMessage(msg, true);
            }
        }
        if (value) {
            com.modtek.core.ModSounds.play(level, worldPosition, "accelerator.start", 1.1f, 0.95f);
            level.playSound(null, worldPosition, SoundEvents.RESPAWN_ANCHOR_CHARGE, SoundSource.BLOCKS, 0.6f, 0.65f);
        } else {
            com.modtek.core.ModSounds.play(level, worldPosition, "accelerator.stop", 1.0f, 0.95f);
        }
        setChanged();
        sync();
    }

    private void link(BlockPos p, boolean on) {
        if (level != null && level.getBlockEntity(p) instanceof AcceleratorPortBlockEntity port) {
            port.setController(on ? worldPosition : null);
        }
    }

    public void onBroken() {
        for (BlockPos p : linked) link(p, false);
        setShellFormed(false);
    }

    private void setShellFormed(boolean value) {
        if (level == null) return;
        for (int y = 0; y <= 2; y++) {
            for (int a = -3; a <= 3; a++) {
                for (int d = -3; d <= 3; d++) {
                    if (Math.abs(a) != 3 && Math.abs(d) != 3) continue;
                    BlockPos p = cell(a, d, y);
                    if (p.equals(worldPosition)) continue;
                    BlockState s = level.getBlockState(p);
                    if (s.hasProperty(AcceleratorControllerBlock.FORMED) && s.getValue(AcceleratorControllerBlock.FORMED) != value) {
                        level.setBlock(p, s.setValue(AcceleratorControllerBlock.FORMED, value), Block.UPDATE_ALL);
                    }
                }
            }
        }
    }

    public boolean isFormed() {
        return formed;
    }

    public LazyOptional<?> portCap(AcceleratorPortBlock.Kind kind) {
        if (!formed) return LazyOptional.empty();
        return switch (kind) {
            case ENERGY_IN -> inCap;
            case ENERGY_OUT -> outCap;
            case COOLANT -> coolantCap;
            case ITEM -> itemCap;
        };
    }

    // =============================================================================================
    // Servidor
    // =============================================================================================
    public void serverTick(Level level) {
        if (--checkTimer <= 0) {
            checkTimer = CHECK_INTERVAL;
            List<BlockPos> in = new ArrayList<>(), out = new ArrayList<>(), cool = new ArrayList<>(), item = new ArrayList<>();
            boolean ok = check(in, out, cool, item) == null;
            if (ok || formed) setFormed(ok, in, out, cool, item);
        }
        boolean wasColliding = colliding, wasRunning = running, wasQuenched = quenched, wasDumping = dumping;
        float oldSpeed = speed;

        // ---- criogenia dos superimas: o refrigerante puxa para 4,2 K; o feixe aquece com v^2
        int kind = coolantKind();
        if (kind > 0) {
            temperature += -0.03f * (temperature - T_BASE) - 0.05f + 0.02f * speed * speed;
            temperature = Math.max(T_BASE, temperature);
            if (formed) {
                coolAccum += (0.1f + 2f * speed + 0.05f * (temperature - T_BASE)) * (kind == 1 ? 3f : 1f);
                int u = (int) coolAccum;
                if (u > 0) {
                    coolAccum -= u;
                    coolant.drain(u, IFluidHandler.FluidAction.EXECUTE);
                }
            }
        } else {
            temperature += 0.002f + (formed ? 0.4f * speed * speed : 0f);
            if (speed < 0.01f) temperature += 0.01f * (T_AMBIENT - temperature);   // sem criogenia volta ao ambiente
        }

        // ---- quench
        if (formed && speed > 0.05f && temperature >= T_QUENCH) quench(level);
        if (quenched && temperature < T_SUPER) quenched = false;

        // ---- aceleracao e manutencao do feixe
        consumed = 0f;
        noPower = false;
        boolean superconducting = temperature < T_SUPER;
        if (formed && running && superconducting && !dumping) {
            if (drawPower(ACCEL_COST)) {
                consumed = ACCEL_COST;
                speed += (V_MAX - speed) * 0.004f;
            } else {
                noPower = true;
                speed *= 0.995f;
            }
        } else {
            speed *= dumping ? 0.9f : 0.995f;
        }
        if (speed < 0.001f) {
            speed = 0f;
            dumping = false;
        }

        // ---- colisoes
        colliding = formed && running && collideMode && speed >= V_COLLIDE && !dumping;
        generated = 0f;
        if (colliding) {
            if (cycleTier == 0) {
                int tier = targetTier(items.getStackInSlot(SLOT_TARGET));
                ItemStack out = items.getStackInSlot(SLOT_ISOTOPE);
                if (tier > 0 && out.getCount() < out.getMaxStackSize()) {
                    burningIsotope = items.getStackInSlot(SLOT_TARGET).is(ModItems.EXOTIC_ISOTOPE.get());
                    items.extractItem(SLOT_TARGET, 1, false);
                    cycleTier = tier;
                    progress = 0;
                }
            }
            if (cycleTier > 0) {
                float vFactor = 0.6f + 0.4f * Mth.clamp((speed - V_COLLIDE) / (V_MAX - V_COLLIDE), 0f, 1f);
                generated = tierOutput(cycleTier) * vFactor * com.modtek.surgery.Docking.boost(this);
                output.add(com.modtek.core.ModConfig.scaleGen(generated));
                if (++progress >= cycleLength(cycleTier)) {
                    if (!burningIsotope) items.insertItem(SLOT_ISOTOPE, new ItemStack(ModItems.EXOTIC_ISOTOPE.get()), false);
                    com.modtek.core.ModSounds.play(level, chamber(), "accelerator.collision", 0.95f, 1.0f);
                    cycleTier = 0;
                    progress = 0;
                }
                if (level.getGameTime() % 20 == 0) {
                    com.modtek.core.ModSounds.play(level, chamber(), "accelerator.loop", 0.55f, 0.75f + speed * 0.4f);
                }
            } else {
                colliding = false;
            }
        }
        if (formed && speed > 0.1f && level.getGameTime() % 40 == 0) {
            level.playSound(null, cell(0, 0, 1), SoundEvents.CONDUIT_AMBIENT, SoundSource.BLOCKS, 0.4f + speed * 0.4f, 0.5f + speed);
        }
        pushed = formed ? pushEnergy(level) : 0;

        if (wasColliding != colliding || wasRunning != running || wasQuenched != quenched || wasDumping != dumping
                || Math.abs(oldSpeed - speed) > 0.001f && level.getGameTime() % 10 == 0) {
            sync();
        }
        setChanged();
    }

    /** Primeiro da Entrada de Ignicao; sem ela, o anel se mantem com a propria geracao. */
    private boolean drawPower(int fe) {
        if (input.getEnergyStored() >= fe) {
            input.take(fe);
            return true;
        }
        if (output.getEnergyStored() >= fe) {
            output.take(fe);
            return true;
        }
        return false;
    }

    private void quench(Level level) {
        speed = 0f;
        running = false;
        quenched = true;
        temperature = 40f;
        cycleTier = 0;
        progress = 0;
        level.playSound(null, chamber(), SoundEvents.GENERIC_EXTINGUISH_FIRE, SoundSource.BLOCKS, 1.5f, 0.5f);
        level.playSound(null, worldPosition, SoundEvents.LIGHTNING_BOLT_IMPACT, SoundSource.BLOCKS, 0.8f, 1.6f);
        if (level instanceof ServerLevel sl) {
            for (int a = -3; a <= 3; a += 6) {
                for (int d = -3; d <= 3; d += 6) {
                    BlockPos c = cell(a, d, 1);
                    sl.sendParticles(com.modtek.core.ModParticles.STEAM.get(), c.getX() + .5, c.getY() + 1.2, c.getZ() + .5, 25, .4, .5, .4, 0.06);
                    sl.sendParticles(com.modtek.core.ModParticles.ARC_SPARK.get(), c.getX() + .5, c.getY() + .5, c.getZ() + .5, 30, .6, .8, .6, 0.4);
                }
            }
        }
        for (Player pl : level.players()) {
            if (pl.distanceToSqr(worldPosition.getX() + .5, worldPosition.getY() + .5, worldPosition.getZ() + .5) < 32 * 32) {
                pl.displayClientMessage(Component.translatable("message.modtek.accelerator.quench"), true);
            }
        }
    }

    private int pushEnergy(Level level) {
        int total = 0;
        boolean any = false;
        for (BlockPos p : outPorts) {
            for (Direction d : Direction.values()) {
                BlockPos n = p.relative(d);
                if (onRing(n)) continue;
                BlockEntity target = level.getBlockEntity(n);
                if (target == null) continue;
                IEnergyStorage dest = target.getCapability(ForgeCapabilities.ENERGY, d.getOpposite()).orElse(null);
                if (dest == null || !dest.canReceive()) continue;
                any = true;
                int can = Math.min(MAX_PUSH - total, output.getEnergyStored());
                if (can <= 0) break;
                int got = dest.receiveEnergy(can, false);
                output.take(got);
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
        if (collideMode) f |= F_COLLIDE;
        if (colliding) f |= F_COLLIDING;
        if (quenched) f |= F_QUENCHED;
        if (connected) f |= F_CONNECTED;
        if (coolant.isEmpty()) f |= F_NO_COOLANT;
        if (dumping) f |= F_DUMPING;
        if (noPower) f |= F_NO_POWER;
        return f;
    }

    /** 0 = Acelerar/Parar, 1 = Colisao Continua, 2 = Drenagem de Emergencia (descarga segura do feixe). */
    public void pressButton(int id) {
        switch (id) {
            case 0 -> {
                running = !running && formed && !quenched;
                if (running) dumping = false;
            }
            case 1 -> collideMode = !collideMode;
            case 2 -> {
                if (formed && speed > 0f) {
                    dumping = true;
                    running = false;
                    cycleTier = 0;
                    progress = 0;
                    if (level != null) com.modtek.core.ModSounds.play(level, chamber(), "accelerator.stop", 0.9f, 1.15f);
                }
            }
            default -> {
            }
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
    private boolean lastColliding;

    public void clientTick(Level level) {
        clientSpeed += (speed - clientSpeed) * 0.1f;
        com.modtek.core.client.MachineSounds.tick(this, "accelerator", ringCenter().above(1), formed ? Mth.clamp(clientSpeed, 0f, 1f) : 0f, 1.2f, 0.5f, 1.4f);
        com.modtek.core.machine.LitMultiblock.update(this);
        if (formed && colliding && !lastColliding) {
            com.modtek.core.client.MachineSounds.once(level, chamber(), "accelerator.collision", 1.2f, 1f);
            com.modtek.core.client.CameraShake.kick(chamber(), 1f, 16f);       // tremor de tela perto da camara
        }
        lastColliding = colliding;
        prevBeamPhase = beamPhase;
        beamPhase = (beamPhase + clientSpeed * 1.6f) % PERIMETER;                // blocos por tick ao longo do anel
        flash += ((colliding ? 1f : 0f) - flash) * 0.15f;
        if (formed && colliding && level.random.nextInt(2) == 0) {
            BlockPos c = chamber();
            for (int i = 0; i < 2; i++) {
                level.addParticle(level.random.nextBoolean() ? com.modtek.core.ModParticles.DATA_PIXEL.get() : com.modtek.core.ModParticles.ARC_SPARK.get(),
                        c.getX() + .5, c.getY() + .5, c.getZ() + .5,
                        (level.random.nextDouble() - .5) * .25, (level.random.nextDouble() - .5) * .25, (level.random.nextDouble() - .5) * .25);
            }
        }
        if (formed && dumping && level.random.nextInt(2) == 0) {
            BlockPos c = cell(level.random.nextInt(7) - 3, level.random.nextBoolean() ? -3 : 3, 1);
            level.addParticle(com.modtek.core.ModParticles.STEAM.get(), c.getX() + .5, c.getY() + 1.1, c.getZ() + .5, 0, 0.05, 0);
        }
    }

    /** Comprimento do caminho do feixe (quadrado de lado 6 pelos centros dos blocos do anel). */
    public static final float PERIMETER = 24f;

    public float beamPhase(float pt) {
        float d = beamPhase - prevBeamPhase;
        if (d < 0) d += PERIMETER;
        return (prevBeamPhase + d * pt) % PERIMETER;
    }

    public float clientSpeed() { return clientSpeed; }
    public float flash() { return flash; }
    public Direction facingDir() { return facing(); }

    // =============================================================================================
    // Menu, NBT e sincronia
    // =============================================================================================
    public ItemStackHandler items() {
        return items;
    }

    @Override
    public Component getDisplayName() {
        return Component.translatable("gui.modtek.accelerator.title");
    }

    @Nullable
    @Override
    public AbstractContainerMenu createMenu(int id, Inventory inv, Player player) {
        return new AcceleratorMenu(id, inv, this, data);
    }

    @Override
    public void invalidateCaps() {
        super.invalidateCaps();
        for (LazyOptional<?> cap : List.of(inCap, outCap, coolantCap, itemCap)) cap.invalidate();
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
        tag.putInt("In", input.getEnergyStored());
        tag.putInt("Out", output.getEnergyStored());
        tag.put("Coolant", coolant.writeToNBT(new CompoundTag()));
        tag.putBoolean("Formed", formed);
        tag.putBoolean("Running", running);
        tag.putBoolean("Collide", collideMode);
        tag.putBoolean("Quenched", quenched);
        tag.putBoolean("Dumping", dumping);
        tag.putFloat("Speed", speed);
        tag.putFloat("Temp", temperature);
        tag.putInt("Progress", progress);
        tag.putByte("CycleTier", (byte) cycleTier);
        tag.putBoolean("BurningIsotope", burningIsotope);
    }

    @Override
    public void load(CompoundTag tag) {
        super.load(tag);
        if (tag.contains("Items")) items.deserializeNBT(tag.getCompound("Items"));
        input.set(tag.getInt("In"));
        output.set(tag.getInt("Out"));
        coolant.readFromNBT(tag.getCompound("Coolant"));
        formed = tag.getBoolean("Formed");
        running = tag.getBoolean("Running");
        collideMode = !tag.contains("Collide") || tag.getBoolean("Collide");
        quenched = tag.getBoolean("Quenched");
        dumping = tag.getBoolean("Dumping");
        speed = tag.getFloat("Speed");
        temperature = tag.contains("Temp") ? tag.getFloat("Temp") : T_AMBIENT;
        progress = tag.getInt("Progress");
        cycleTier = tag.getByte("CycleTier");
        burningIsotope = tag.getBoolean("BurningIsotope");
    }

    @Override
    public CompoundTag getUpdateTag() {
        CompoundTag tag = super.getUpdateTag();
        tag.putBoolean("Formed", formed);
        tag.putBoolean("Colliding", colliding);
        tag.putBoolean("Dumping", dumping);
        tag.putFloat("Speed", speed);
        return tag;
    }

    @Override
    public void handleUpdateTag(CompoundTag tag) {
        formed = tag.getBoolean("Formed");
        colliding = tag.getBoolean("Colliding");
        dumping = tag.getBoolean("Dumping");
        speed = tag.getFloat("Speed");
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
        return new AABB(worldPosition.offset(-8, -1, -8), worldPosition.offset(9, 4, 9));
    }

    /** Bateria com entrada/saida configuravel. */
    static final class Storage extends EnergyStorage {
        Storage(int capacity, int maxReceive, int maxExtract) {
            super(capacity, maxReceive, maxExtract);
        }

        void add(int fe) {
            energy = Math.min(capacity, energy + Math.max(0, fe));
        }

        void take(int fe) {
            energy = Math.max(0, energy - fe);
        }

        void set(int fe) {
            energy = Mth.clamp(fe, 0, capacity);
        }
    }

    // ---- Monitor de Usinas (PC / IA)
    @Override
    public java.util.Map<String, Double> plantStocks() {
        return java.util.Map.of("cryo", (double) coolant.getFluidAmount(), "target", com.modtek.ai.AiForecast.left(items.getStackInSlot(SLOT_TARGET)));
    }

    @Override
    public String plantIssue() {
        if (!formed) return "unformed";
        if (quenched) return "quench";
        if (temperature >= T_SUPER) return coolantKind() == 0 ? "no_cryo" : running ? "cooling" : "off";
        if (coolantKind() == 0) return "no_cryo";
        if (!running) return "off";
        if (noPower) return "no_ignition";
        if (!collideMode) return "no_collide";
        if (cycleTier == 0 && targetTier(items.getStackInSlot(SLOT_TARGET)) == 0) return "no_target";
        ItemStack made = items.getStackInSlot(SLOT_ISOTOPE);
        if (cycleTier == 0 && made.getCount() >= made.getMaxStackSize()) return "full";
        if (speed < V_COLLIDE) return "speeding";
        return !connected && output.getEnergyStored() >= OUT_BUFFER ? "no_cable" : "";
    }

    @Override
    public float plantOutput() {
        return generated;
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
        return 3 * Math.round(4 * net.minecraft.util.Mth.clamp(clientSpeed(), 0f, 1f));   // degraus de 3
    }
}
