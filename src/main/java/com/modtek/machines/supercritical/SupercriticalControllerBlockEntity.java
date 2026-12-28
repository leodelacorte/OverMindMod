package com.modtek.machines.supercritical;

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
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.FluidTags;
import net.minecraft.tags.ItemTags;
import net.minecraft.tags.TagKey;
import net.minecraft.util.Mth;
import net.minecraft.world.MenuProvider;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ContainerData;
import net.minecraft.world.item.Item;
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
import net.minecraftforge.items.ItemStackHandler;

/**
 * Terminal da Camara de Gas Supercritico (multibloco 3x5x3, Era 2). Confere a estrutura a cada segundo, simula o
 * ciclo fechado (pressao, temperatura, estabilidade, giro do rotor) e guarda o FE gerado, que sai pela Tomada FE.
 * <p>
 * Ciclo: com a Partida ligada o compressor da base aquece e comprime o gas; o fluido de resfriamento (agua ou
 * refrigerante, pela Valvula de Fluido) segura a temperatura. A pressao segue a quantidade de gas e a temperatura.
 * Acima do ponto critico (P >= Pc e T >= Tc) o gas vira supercritico e a geracao vai ao maximo; fora dele despenca.
 * Pressao no limite seguro abre a valvula de alivio do teto (perde gas). O giro do rotor e so visual.
 */
public class SupercriticalControllerBlockEntity extends BlockEntity implements MenuProvider, MonitoredPlant, com.modtek.core.machine.LitMultiblock {
    public static final int GAS_MAX = 8_000, CANISTER_MB = 1_000, COOL_MAX = 16_000;
    public static final int BUFFER = 500_000, MAX_PUSH = 32_768;
    public static final int SLOT_GAS = 0, SLOT_CATALYST = 1, SLOTS = 2;
    public static final float AMBIENT = 20f, P_FULL = 13f, T_REF = 60f;
    static final float HEAT_IN = 0.35f, COOL_K = 0.008f, COOL_TEMP = 10f, PASSIVE_K = 0.004f;
    static final int CATALYST_TICKS = 2_400, CHECK_INTERVAL = 20;

    /** Flags (ContainerData). */
    public static final int F_FORMED = 1, F_RUNNING = 2, F_AUTO = 4, F_VENTING = 8, F_SUPER = 16, F_CONNECTED = 32,
            F_NO_COOLANT = 64, F_WARN = 128;
    public static final int DATA_COUNT = 15;

    private static final TagKey<Item> QUARTZ_DUST = ItemTags.create(new ResourceLocation("forge", "dusts/quartz"));

    private final ItemStackHandler items = new ItemStackHandler(SLOTS) {
        @Override
        public boolean isItemValid(int slot, @Nonnull ItemStack stack) {
            return slot == SLOT_GAS ? gasOf(stack) != SupercriticalGas.NONE : catalystLevel(stack) > 0;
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
    /** A valvula so aceita fluido (nao deixa esvaziar a camara por canos). */
    private final IFluidHandler fillOnly = new IFluidHandler() {
        @Override public int getTanks() { return 1; }
        @Nonnull @Override public FluidStack getFluidInTank(int tank) { return coolant.getFluid(); }
        @Override public int getTankCapacity(int tank) { return COOL_MAX; }
        @Override public boolean isFluidValid(int tank, @Nonnull FluidStack stack) { return isCoolant(stack.getFluid()); }
        @Override public int fill(FluidStack resource, FluidAction action) { return formed ? coolant.fill(resource, action) : 0; }
        @Nonnull @Override public FluidStack drain(FluidStack resource, FluidAction action) { return FluidStack.EMPTY; }
        @Nonnull @Override public FluidStack drain(int maxDrain, FluidAction action) { return FluidStack.EMPTY; }
    };
    private LazyOptional<IEnergyStorage> energyCap = LazyOptional.of(() -> energy);
    private LazyOptional<IFluidHandler> fluidCap = LazyOptional.of(() -> fillOnly);

    // ---- estado salvo
    private boolean formed, running, autoCycle;
    private SupercriticalGas gas = SupercriticalGas.NONE;
    private int gasMb;
    private float pressure, temperature = AMBIENT;
    private int ventTicks, catalystTicks, catalystLevel;
    private float coolAccum, leakAccum;

    // ---- calculado
    private float rotor, output, stability;
    private int pushed;
    private boolean supercritical, venting;
    private final List<BlockPos> fluidPorts = new ArrayList<>(), energyPorts = new ArrayList<>();
    private int checkTimer;

    // ---- cliente (animacao)
    private float clientRotor, rotorAngle, prevRotorAngle, vortex, prevVortex, vortexGlow;

    private final ContainerData data = new ContainerData() {
        @Override
        public int get(int i) {
            return switch (i) {
                case 0 -> energy.getEnergyStored() & 0xFFFF;
                case 1 -> energy.getEnergyStored() >>> 16;
                case 2 -> Math.round(output);
                case 3 -> Math.round(pressure * 100);
                case 4 -> Math.round(temperature * 10);
                case 5 -> Math.round(rotor * 1000);
                case 6 -> Math.round(stability);
                case 7 -> gasMb;
                case 8 -> gas.ordinal();
                case 9 -> coolant.getFluidAmount();
                case 10 -> coolantKind();
                case 11 -> flags();
                case 12 -> ventTicks;
                case 13 -> pushed;
                case 14 -> catalystTicks > 0 ? catalystLevel * 1000 + Math.round(catalystTicks * 100f / CATALYST_TICKS) : 0;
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

    public SupercriticalControllerBlockEntity(BlockPos pos, BlockState state) {
        super(ModBlockEntities.SUPERCRITICAL_CONTROLLER.get(), pos, state);
    }

    // =============================================================================================
    // Itens aceitos
    // =============================================================================================
    public static SupercriticalGas gasOf(ItemStack stack) {
        if (stack.is(ModItems.CO2_CANISTER.get())) return SupercriticalGas.CO2;
        if (stack.is(ModItems.NOBLE_GAS_CANISTER.get())) return SupercriticalGas.NOBLE;
        return SupercriticalGas.NONE;
    }

    /** 0 = nao e catalisador; 1 = quartzo (po ou gema); 2 = cristal sintonizado (ametista). */
    public static int catalystLevel(ItemStack stack) {
        if (stack.is(Items.AMETHYST_SHARD)) return 2;
        if (stack.is(QUARTZ_DUST) || stack.is(Items.QUARTZ)) return 1;
        return 0;
    }

    public static boolean isCoolant(Fluid fluid) {
        return fluid.is(FluidTags.WATER) || fluid.getFluidType().getTemperature() < 250;
    }

    /** 0 = vazio, 1 = agua, 2 = refrigerante criogenico (rende 2,5x mais por mB). */
    private int coolantKind() {
        if (coolant.isEmpty()) return 0;
        return coolant.getFluid().getFluid().is(FluidTags.WATER) ? 1 : 2;
    }

    // =============================================================================================
    // Estrutura 3x5x3
    // =============================================================================================
    /** Resultado da checagem: null = ok; senao o bloco esperado e onde faltou. */
    public record Problem(Block expected, BlockPos pos) {}

    private Direction facing() {
        return getBlockState().getValue(SupercriticalControllerBlock.FACING);
    }

    /** Centro da base 3x3 (logo atras do terminal). */
    public BlockPos baseCenter() {
        return worldPosition.relative(facing().getOpposite());
    }

    public BlockPos rotorPos() {
        return baseCenter().above(2);
    }

    /** Celula (a = lado, b = profundidade, -1..1) da camada y. b = -1 e a fileira do terminal. */
    private BlockPos cell(int a, int b, int y) {
        Direction back = facing().getOpposite();
        return baseCenter().relative(back, b).relative(back.getClockWise(), a).above(y);
    }

    private boolean inside(BlockPos p) {
        BlockPos c = baseCenter();
        return Math.abs(p.getX() - c.getX()) <= 1 && Math.abs(p.getZ() - c.getZ()) <= 1
                && p.getY() >= c.getY() && p.getY() <= c.getY() + 4;
    }

    @Nullable
    private Problem check(List<BlockPos> fluid, List<BlockPos> power) {
        if (level == null) return new Problem(ModBlocks.SUPERCRITICAL_CONTROLLER.get(), worldPosition);
        for (int y = 0; y <= 4; y++) {
            for (int a = -1; a <= 1; a++) {
                for (int b = -1; b <= 1; b++) {
                    BlockPos p = cell(a, b, y);
                    if (p.equals(worldPosition)) continue;
                    BlockState s = level.getBlockState(p);
                    boolean center = a == 0 && b == 0;
                    Block want;
                    if (y == 0) {
                        if (s.is(ModBlocks.SUPERCRITICAL_FLUID_PORT.get()) && fluid.isEmpty()) { fluid.add(p); continue; }
                        if (s.is(ModBlocks.SUPERCRITICAL_ENERGY_PORT.get()) && power.isEmpty()) { power.add(p); continue; }
                        want = ModBlocks.SUPERCRITICAL_COMPRESSOR_BASE.get();
                    } else if (y == 4) {
                        want = ModBlocks.SUPERCRITICAL_RADIATOR.get();
                    } else if (!center) {
                        want = ModBlocks.SUPERCRITICAL_REINFORCED_GLASS.get();
                    } else if (y == 2) {
                        want = ModBlocks.SUPERCRITICAL_ROTOR_CORE.get();
                    } else {
                        if (s.isAir()) continue;
                        return new Problem(null, p);
                    }
                    if (!s.is(want)) return new Problem(want, p);
                }
            }
        }
        return null;
    }

    /** Clique no terminal desmontado: tenta formar e explica o que falta. */
    public void tryFormBy(Player player) {
        List<BlockPos> fluid = new ArrayList<>(), power = new ArrayList<>();
        Problem problem = check(fluid, power);
        if (problem == null) {
            setFormed(true, fluid, power);
            return;
        }
        BlockPos p = problem.pos();
        Component where = Component.literal(p.getX() + " " + p.getY() + " " + p.getZ());
        player.displayClientMessage(problem.expected() == null
                ? Component.translatable("message.modtek.supercritical.need_air", where)
                : Component.translatable("message.modtek.supercritical.missing", problem.expected().getName(), where), true);
    }

    private void setFormed(boolean value, List<BlockPos> fluid, List<BlockPos> power) {
        if (level == null) return;
        if (value) com.modtek.core.diary.Diary.near(level, worldPosition, "form");
        fluidPorts.clear();
        energyPorts.clear();
        fluidPorts.addAll(fluid);
        energyPorts.addAll(power);
        for (BlockPos p : fluid) linkPort(p, true);
        for (BlockPos p : power) linkPort(p, true);
        if (value == formed) return;
        formed = value;
        BlockState rotorState = level.getBlockState(rotorPos());
        if (rotorState.is(ModBlocks.SUPERCRITICAL_ROTOR_CORE.get())) {
            level.setBlock(rotorPos(), rotorState.setValue(SupercriticalRotorBlock.FORMED, value)
                    .setValue(SupercriticalRotorBlock.LIT, false), Block.UPDATE_ALL);
        }
        setShellFormed(value);
        level.setBlock(worldPosition, getBlockState().setValue(SupercriticalControllerBlock.FORMED, value), Block.UPDATE_ALL);
        if (!value) {
            running = false;
            ventTicks = 0;
            energyCap.invalidate();
            fluidCap.invalidate();
            energyCap = LazyOptional.of(() -> energy);
            fluidCap = LazyOptional.of(() -> fillOnly);
        }
        Component msg = Component.translatable(value ? "message.modtek.supercritical.formed" : "message.modtek.supercritical.broken");
        for (Player pl : level.players()) {
            if (pl.distanceToSqr(worldPosition.getX() + .5, worldPosition.getY() + .5, worldPosition.getZ() + .5) < 24 * 24) {
                pl.displayClientMessage(msg, true);
            }
        }
        com.modtek.core.ModSounds.play(level, worldPosition, value ? "supercritical.start" : "supercritical.stop",
                0.85f, value ? 1.05f : 0.95f);
        setChanged();
        sync();
    }

    private void linkPort(BlockPos p, boolean link) {
        if (level != null && level.getBlockEntity(p) instanceof SupercriticalPortBlockEntity port) {
            port.setController(link ? worldPosition : null);
        }
    }

    /** Terminal quebrado: solta o rotor e as portas. */
    public void onBroken() {
        if (level == null) return;
        for (BlockPos p : fluidPorts) linkPort(p, false);
        for (BlockPos p : energyPorts) linkPort(p, false);
        setShellFormed(false);
        BlockState rotorState = level.getBlockState(rotorPos());
        if (formed && rotorState.is(ModBlocks.SUPERCRITICAL_ROTOR_CORE.get())) {
            level.setBlock(rotorPos(), rotorState.setValue(SupercriticalRotorBlock.FORMED, false)
                    .setValue(SupercriticalRotorBlock.LIT, false), Block.UPDATE_ALL);
        }
    }

    private void setShellFormed(boolean value) {
        if (level == null) return;
        for (int y = 0; y <= 4; y++) {
            for (int a = -1; a <= 1; a++) {
                for (int b = -1; b <= 1; b++) {
                    BlockPos p = cell(a, b, y);
                    if (p.equals(worldPosition)) continue;
                    BlockState s = level.getBlockState(p);
                    if (s.hasProperty(SupercriticalControllerBlock.FORMED) && s.getValue(SupercriticalControllerBlock.FORMED) != value) {
                        level.setBlock(p, s.setValue(SupercriticalControllerBlock.FORMED, value), Block.UPDATE_ALL);
                    }
                }
            }
        }
    }

    public boolean isFormed() {
        return formed;
    }

    public LazyOptional<IEnergyStorage> energyCap() {
        return formed ? energyCap : LazyOptional.empty();
    }

    public LazyOptional<IFluidHandler> fluidCap() {
        return formed ? fluidCap : LazyOptional.empty();
    }

    // =============================================================================================
    // Servidor
    // =============================================================================================
    public void serverTick(Level level) {
        if (--checkTimer <= 0) {
            checkTimer = CHECK_INTERVAL;
            List<BlockPos> fluid = new ArrayList<>(), power = new ArrayList<>();
            boolean ok = check(fluid, power) == null;
            if (ok || formed) setFormed(ok, fluid, power);
        }
        boolean wasSuper = supercritical, wasVenting = venting, wasRunning = running;
        float oldRotor = rotor;

        refillGas();
        if (formed && autoCycle) autoControl();
        if (gasMb <= 0) running = false;
        boolean on = formed && running;

        // ---- temperatura: compressor aquece, resfriamento tira calor
        int kind = coolantKind();
        float heatIn = on ? HEAT_IN : 0f;
        float coolOut = 0f;
        if (on && kind > 0 && temperature > COOL_TEMP) {
            coolOut = COOL_K * (temperature - COOL_TEMP);
            coolAccum += coolOut / (kind == 2 ? 1.25f : 0.5f);              // mB gastos por grau retirado
            int use = (int) coolAccum;
            if (use > 0) {
                coolAccum -= use;
                coolant.drain(use, IFluidHandler.FluidAction.EXECUTE);
            }
        }
        float passive = PASSIVE_K * (temperature - AMBIENT) * (on ? 0.25f : 1f);
        temperature += heatIn - coolOut - passive;

        // ---- pressao: segue a quantidade de gas e a temperatura (gas ideal aproximado)
        float fill = gasMb / (float) GAS_MAX;
        float target = fill * P_FULL * (temperature + 273f) / (T_REF + 273f) * (on ? 1f : 0.45f);
        pressure += (target - pressure) * 0.02f;

        // ---- alivio de pressao no teto
        if (formed && gas != SupercriticalGas.NONE && pressure >= gas.safePressure) {
            ventTicks = Math.max(ventTicks, 40);                             // valvula de seguranca, sempre
        }
        venting = ventTicks > 0;
        if (venting) {
            ventTicks--;
            pressure = Math.max(0f, pressure - 0.3f);
            temperature -= 0.1f;                                             // expansao esfria
            gasMb = Math.max(0, gasMb - 6);
            if (level.getGameTime() % 10 == 0) {
                level.playSound(null, worldPosition.above(4), SoundEvents.FIRE_EXTINGUISH, SoundSource.BLOCKS, 0.5f, 0.7f);
            }
        }
        temperature = Mth.clamp(temperature, -40f, 400f);
        pressure = Mth.clamp(pressure, 0f, 25f);

        // ---- vazamento minimo do ciclo fechado
        if (on) {
            leakAccum += 1f / 200f;
            if (leakAccum >= 1f) {
                leakAccum -= 1f;
                gasMb = Math.max(0, gasMb - 1);
            }
        }
        if (gasMb <= 0) gas = SupercriticalGas.NONE;

        // ---- fase, estabilidade e geracao
        supercritical = formed && gas != SupercriticalGas.NONE && pressure >= gas.pc && temperature >= gas.tc;
        stability = computeStability();
        float rotorTarget = on ? (supercritical ? 1f : 0.3f) * (venting ? 0.6f : 1f) : 0f;
        rotor += Mth.clamp(rotorTarget - rotor, -0.008f, 0.004f);
        if (rotor < 0.001f) rotor = 0f;
        output = 0f;
        if (on && gas != SupercriticalGas.NONE) {
            float zone = supercritical ? 1f : 0.06f;
            float cat = catalystTicks > 0 ? (catalystLevel == 2 ? 1.20f : 1.10f) : 1f;
            output = gas.baseOutput * zone * rotor * (stability / 100f) * cat;
            useCatalyst(output > 0.5f);
            output *= com.modtek.surgery.Docking.boost(this);
            energy.add(com.modtek.core.ModConfig.scaleGen(output));
        }
        pushed = formed ? pushEnergy(level) : 0;

        // ---- luz do rotor e sincronia
        BlockState rs = level.getBlockState(rotorPos());
        if (formed && rs.is(ModBlocks.SUPERCRITICAL_ROTOR_CORE.get()) && rs.getValue(SupercriticalRotorBlock.LIT) != supercritical) {
            level.setBlock(rotorPos(), rs.setValue(SupercriticalRotorBlock.LIT, supercritical), Block.UPDATE_CLIENTS);
        }
        if (wasSuper != supercritical || wasVenting != venting || wasRunning != running
                || Math.abs(oldRotor - rotor) > 0 && level.getGameTime() % 10 == 0) {
            sync();
        }
        setChanged();
    }

    private void refillGas() {
        ItemStack stack = items.getStackInSlot(SLOT_GAS);
        SupercriticalGas g = gasOf(stack);
        if (g == SupercriticalGas.NONE || gasMb + CANISTER_MB > GAS_MAX) return;
        if (gas != SupercriticalGas.NONE && gas != g) return;               // nao mistura gases
        items.extractItem(SLOT_GAS, 1, false);
        gas = g;
        gasMb += CANISTER_MB;
    }

    private void useCatalyst(boolean generating) {
        if (!generating) return;
        if (catalystTicks > 0) {
            catalystTicks--;
            return;
        }
        int lvl = catalystLevel(items.getStackInSlot(SLOT_CATALYST));
        if (lvl > 0) {
            items.extractItem(SLOT_CATALYST, 1, false);
            catalystLevel = lvl;
            catalystTicks = CATALYST_TICKS;
        }
    }

    /** Auto-Ciclo: da a partida com gas e resfriamento, desliga sem resfriamento, alivia antes do limite. */
    private void autoControl() {
        boolean enoughGas = gasMb >= GAS_MAX / 4;
        if (!running && enoughGas && !coolant.isEmpty() && energy.getEnergyStored() < BUFFER) running = true;
        if (running && (coolant.isEmpty() || energy.getEnergyStored() >= BUFFER)) running = false;
        if (gas != SupercriticalGas.NONE && pressure >= gas.safePressure * 0.9f) ventTicks = Math.max(ventTicks, 20);
    }

    private float computeStability() {
        if (gas == SupercriticalGas.NONE) return 0f;
        int cat = catalystTicks > 0 ? catalystLevel : 0;
        float s = 85f + (cat == 2 ? 15f : cat == 1 ? 10f : 0f);
        float pr = pressure / gas.safePressure;
        if (pr > 0.8f) s -= (pr - 0.8f) * 150f;                              // perto do limite: vibra
        if (temperature > 150f) s -= (temperature - 150f) / 5f;
        if (supercritical && (pressure < gas.pc * 1.05f || temperature < gas.tc + 3f)) s -= 10f; // colado no ponto critico
        return Mth.clamp(s, 0f, 100f);
    }

    private int pushEnergy(Level level) {
        int total = 0;
        boolean connected = false;
        for (BlockPos port : energyPorts) {
            for (Direction d : Direction.values()) {
                BlockPos n = port.relative(d);
                if (inside(n)) continue;
                BlockEntity target = level.getBlockEntity(n);
                if (target == null) continue;
                IEnergyStorage dest = target.getCapability(ForgeCapabilities.ENERGY, d.getOpposite()).orElse(null);
                if (dest == null || !dest.canReceive()) continue;
                connected = true;
                int can = Math.min(MAX_PUSH - total, energy.getEnergyStored());
                if (can <= 0) break;
                int got = dest.receiveEnergy(can, false);
                energy.extractEnergy(got, false);
                total += got;
            }
        }
        this.connected = connected;
        return total;
    }

    private boolean connected;

    private int flags() {
        int f = 0;
        if (formed) f |= F_FORMED;
        if (running) f |= F_RUNNING;
        if (autoCycle) f |= F_AUTO;
        if (venting) f |= F_VENTING;
        if (supercritical) f |= F_SUPER;
        if (connected) f |= F_CONNECTED;
        if (running && coolant.isEmpty()) f |= F_NO_COOLANT;
        if (gas != SupercriticalGas.NONE && pressure >= gas.safePressure * 0.8f) f |= F_WARN;
        return f;
    }

    /** 0 = Partida/Parada, 1 = Alivio de Pressao (3 s), 2 = Auto-Ciclo. */
    public void pressButton(int id) {
        switch (id) {
            case 0 -> running = formed && !running && gasMb > 0;
            case 1 -> {
                if (formed && gasMb > 0) ventTicks = Math.max(ventTicks, 60);
            }
            case 2 -> autoCycle = !autoCycle;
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
    // Cliente: rotor, vortice e vapor
    // =============================================================================================
    public void clientTick(Level level) {
        clientRotor += (rotor - clientRotor) * 0.05f;
        com.modtek.core.client.MachineSounds.tick(this, "supercritical", rotorPos(), formed ? Mth.clamp(clientRotor, 0f, 1f) : 0f, 0.9f, 0.6f, 1.3f);
        com.modtek.core.machine.LitMultiblock.update(this);
        prevRotorAngle = rotorAngle;
        rotorAngle = (rotorAngle + clientRotor * 30f) % 360f;
        prevVortex = vortex;
        vortex = (vortex + 4f + clientRotor * 10f) % 360f;
        vortexGlow += ((supercritical ? 1f : 0f) - vortexGlow) * 0.04f;
        if (venting && formed) {
            BlockPos c = baseCenter();
            for (int i = 0; i < 3; i++) {
                double x = c.getX() - 1 + level.random.nextDouble() * 3, z = c.getZ() - 1 + level.random.nextDouble() * 3;
                level.addParticle(com.modtek.core.ModParticles.STEAM.get(), x, c.getY() + 5.05, z,
                        (level.random.nextDouble() - .5) * .04, 0.08 + level.random.nextDouble() * 0.06, (level.random.nextDouble() - .5) * .04);
            }
        }
        if (supercritical && level.random.nextInt(4) == 0) {
            BlockPos c = rotorPos();
            level.addParticle(ParticleTypes.WAX_ON, c.getX() + .3 + level.random.nextDouble() * .4,
                    c.getY() - 1 + level.random.nextDouble() * 3, c.getZ() + .3 + level.random.nextDouble() * .4, 0, 0.02, 0);
        }
    }

    public float rotorAngle(float pt) {
        float d = rotorAngle - prevRotorAngle;
        if (d < 0) d += 360f;
        return prevRotorAngle + d * pt;
    }

    public float vortexAngle(float pt) {
        float d = vortex - prevVortex;
        if (d < 0) d += 360f;
        return prevVortex + d * pt;
    }

    public float vortexGlow() {
        return vortexGlow;
    }

    public float clientRotor() {
        return clientRotor;
    }

    // =============================================================================================
    // Menu, NBT e sincronia
    // =============================================================================================
    public ItemStackHandler items() {
        return items;
    }

    public ContainerData data() {
        return data;
    }

    @Override
    public Component getDisplayName() {
        return Component.translatable("gui.modtek.supercritical.title");
    }

    @Nullable
    @Override
    public AbstractContainerMenu createMenu(int id, Inventory inv, Player player) {
        return new SupercriticalMenu(id, inv, this, data);
    }

    @Override
    public void invalidateCaps() {
        super.invalidateCaps();
        energyCap.invalidate();
        fluidCap.invalidate();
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
        tag.putBoolean("Auto", autoCycle);
        tag.putByte("Gas", (byte) gas.ordinal());
        tag.putInt("GasMb", gasMb);
        tag.putFloat("Pressure", pressure);
        tag.putFloat("Temp", temperature);
        tag.putFloat("Rotor", rotor);
        tag.putInt("Vent", ventTicks);
        tag.putInt("CatTicks", catalystTicks);
        tag.putByte("CatLevel", (byte) catalystLevel);
    }

    @Override
    public void load(CompoundTag tag) {
        super.load(tag);
        if (tag.contains("Items")) items.deserializeNBT(tag.getCompound("Items"));
        energy.set(tag.getInt("Energy"));
        coolant.readFromNBT(tag.getCompound("Coolant"));
        formed = tag.getBoolean("Formed");
        running = tag.getBoolean("Running");
        autoCycle = tag.getBoolean("Auto");
        gas = SupercriticalGas.byId(tag.getByte("Gas"));
        gasMb = tag.getInt("GasMb");
        pressure = tag.getFloat("Pressure");
        temperature = tag.contains("Temp") ? tag.getFloat("Temp") : AMBIENT;
        rotor = tag.getFloat("Rotor");
        ventTicks = tag.getInt("Vent");
        catalystTicks = tag.getInt("CatTicks");
        catalystLevel = tag.getByte("CatLevel");
    }

    @Override
    public CompoundTag getUpdateTag() {
        CompoundTag tag = super.getUpdateTag();
        tag.putBoolean("Formed", formed);
        tag.putBoolean("Running", running);
        tag.putBoolean("Super", supercritical);
        tag.putBoolean("Venting", venting);
        tag.putFloat("Rotor", rotor);
        return tag;
    }

    @Override
    public void handleUpdateTag(CompoundTag tag) {
        formed = tag.getBoolean("Formed");
        running = tag.getBoolean("Running");
        supercritical = tag.getBoolean("Super");
        venting = tag.getBoolean("Venting");
        rotor = tag.getFloat("Rotor");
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
        if (gasMb <= 0) return "no_gas";
        if (!running) return "off";
        if (venting) return "venting";
        if (coolant.isEmpty()) return "no_coolant";
        if (!supercritical) return gasMb < GAS_MAX / 2 ? "low_gas" : "pressurizing";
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
        return 3 * Math.round(4 * net.minecraft.util.Mth.clamp(Math.max(clientRotor(), vortexGlow()), 0f, 1f));   // degraus de 3: menos recalculo de luz
    }
}
