package com.modtek.machines.crystallizer;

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
import net.minecraftforge.registries.ForgeRegistries;

/**
 * Terminal da Torre de Cristalizacao Reativa (multibloco 3x6x3, Era 2). Confere a estrutura a cada segundo e simula a
 * cristalizacao exotermica: o Nucleo Termico do teto resfria a solucao abaixo do ponto de precipitacao, o reagente
 * solido cristaliza no meio do liquido e o calor liberado vira FE. Os Cristais Precipitados caem e se acumulam no
 * fundo (slot de saida, 64 = 100%): acima de 75% a eficiencia cai; em 100% a torre entope e para ate drenar pelo
 * Extrator (funil/tubo) ou pela tela. Pulso Termico: 5 s de pico (2,2x FE, 3x cristais, mais calor), recarga de 15 s.
 */
public class CrystallizerControllerBlockEntity extends BlockEntity implements MenuProvider, MonitoredPlant, com.modtek.core.machine.LitMultiblock {
    public static final int SLOT_REAGENT = 0, SLOT_OUTPUT = 1, SLOTS = 2;
    public static final int TANK_MAX = 8_000, BUFFER = 750_000, MAX_PUSH = 50_000, PILE_MAX = 64;
    public static final int REAGENT_TICKS = 600, PULSE_TICKS = 100, PULSE_COOLDOWN = 300, SOLUTION_PER_TICK = 2;
    public static final float AMBIENT = 25f, PRECIP_TEMP = 20f, CORE_TEMP = 5f;
    static final int CHECK_INTERVAL = 20, CRYSTAL_TICKS = 100;

    public static final int F_FORMED = 1, F_RUNNING = 2, F_CLOGGED = 4, F_PULSE = 8, F_CONNECTED = 16,
            F_NO_SOLUTION = 32, F_NO_REAGENT = 64, F_GENERATING = 128;
    public static final int DATA_COUNT = 13;

    private static final TagKey<Item> QUARTZ_DUST = forge("dusts/quartz"), SALT = forge("dusts/salt"), CERTUS = forge("gems/certus_quartz");

    private static TagKey<Item> forge(String path) {
        return ItemTags.create(new ResourceLocation("forge", path));
    }

    private final ItemStackHandler items = new ItemStackHandler(SLOTS) {
        @Override
        public boolean isItemValid(int slot, @Nonnull ItemStack stack) {
            return slot == SLOT_REAGENT ? reagentTier(stack) > 0 : stack.is(ModItems.PRECIPITATED_CRYSTAL.get());
        }

        @Override
        protected void onContentsChanged(int slot) {
            setChanged();
        }
    };
    /** Extrator: so tira cristais do fundo. */
    private final IItemHandler extractor = new IItemHandler() {
        @Override public int getSlots() { return 1; }
        @Nonnull @Override public ItemStack getStackInSlot(int slot) { return items.getStackInSlot(SLOT_OUTPUT); }
        @Nonnull @Override public ItemStack insertItem(int slot, @Nonnull ItemStack stack, boolean simulate) { return stack; }
        @Nonnull @Override public ItemStack extractItem(int slot, int amount, boolean simulate) { return items.extractItem(SLOT_OUTPUT, amount, simulate); }
        @Override public int getSlotLimit(int slot) { return PILE_MAX; }
        @Override public boolean isItemValid(int slot, @Nonnull ItemStack stack) { return false; }
    };
    private final GenStorage energy = new GenStorage();
    private final FluidTank solution = new FluidTank(TANK_MAX, fs -> isSolution(fs.getFluid())) {
        @Override
        protected void onContentsChanged() {
            setChanged();
        }
    };
    private final IFluidHandler solutionIn = new IFluidHandler() {
        @Override public int getTanks() { return 1; }
        @Nonnull @Override public FluidStack getFluidInTank(int tank) { return solution.getFluid(); }
        @Override public int getTankCapacity(int tank) { return TANK_MAX; }
        @Override public boolean isFluidValid(int tank, @Nonnull FluidStack stack) { return isSolution(stack.getFluid()); }
        @Override public int fill(FluidStack resource, FluidAction action) { return formed ? solution.fill(resource, action) : 0; }
        @Nonnull @Override public FluidStack drain(FluidStack resource, FluidAction action) { return FluidStack.EMPTY; }
        @Nonnull @Override public FluidStack drain(int maxDrain, FluidAction action) { return FluidStack.EMPTY; }
    };
    private LazyOptional<IEnergyStorage> energyCap = LazyOptional.of(() -> energy);
    private LazyOptional<IFluidHandler> fluidCap = LazyOptional.of(() -> solutionIn);
    private LazyOptional<IItemHandler> itemCap = LazyOptional.of(() -> extractor);

    // ---- estado salvo
    private boolean formed, running;
    private float temperature = AMBIENT, crystalAccum;
    private int reagentTicks, reagentTier, pulseTicks, cooldown;

    // ---- calculado
    private float output;
    private int pushed, checkTimer;
    private boolean connected, generating;
    private final List<BlockPos> energyPorts = new ArrayList<>(), linked = new ArrayList<>();

    // ---- cliente
    private int pile, level4;
    private float shownPile, shownLevel;

    private final ContainerData data = new ContainerData() {
        @Override
        public int get(int i) {
            return switch (i) {
                case 0 -> energy.getEnergyStored() & 0xFFFF;
                case 1 -> energy.getEnergyStored() >>> 16;
                case 2 -> Math.round(output);
                case 3 -> solution.getFluidAmount();
                case 4 -> Math.round(temperature * 10);
                case 5 -> items.getStackInSlot(SLOT_OUTPUT).getCount();
                case 6 -> flags();
                case 7 -> reagentTicks * 100 / REAGENT_TICKS;
                case 8 -> reagentTier;
                case 9 -> pulseTicks;
                case 10 -> cooldown;
                case 11 -> pushed;
                case 12 -> solution.isEmpty() ? 0 : solution.getFluid().getFluid().is(FluidTags.WATER) ? 1 : 2;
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

    public CrystallizerControllerBlockEntity(BlockPos pos, BlockState state) {
        super(ModBlockEntities.CRYSTALLIZER_CONTROLLER.get(), pos, state);
    }

    /** 1 = basico (quartzo, po de quartzo, sal): 8000 FE/t; 2 = avancado (ametista, certus): 18000 FE/t. */
    public static int reagentTier(ItemStack stack) {
        if (stack.is(Items.AMETHYST_SHARD) || stack.is(CERTUS)) return 2;
        if (stack.is(Items.QUARTZ) || stack.is(QUARTZ_DUST) || stack.is(SALT)) return 1;
        return 0;
    }

    public static int tierOutput(int tier) {
        return tier == 2 ? 18_000 : tier == 1 ? 8_000 : 0;
    }

    /** Solucao quimica de outro mod (nome com solution/brine/chemical) ou agua para testes. */
    public static boolean isSolution(Fluid fluid) {
        if (fluid == Fluids.EMPTY) return false;
        if (fluid.is(FluidTags.WATER)) return true;
        ResourceLocation id = ForgeRegistries.FLUIDS.getKey(fluid);
        if (id == null) return false;
        String p = id.getPath();
        return p.contains("solution") || p.contains("brine") || p.contains("chemical");
    }

    // =============================================================================================
    // Estrutura 3x6x3
    // =============================================================================================
    public record Problem(@Nullable Block expected, BlockPos pos) {}

    private Direction facing() {
        return getBlockState().getValue(CrystallizerControllerBlock.FACING);
    }

    public BlockPos baseCenter() {
        return worldPosition.relative(facing().getOpposite());
    }

    private BlockPos cell(int a, int b, int y) {
        Direction back = facing().getOpposite();
        return baseCenter().relative(back, b).relative(back.getClockWise(), a).above(y);
    }

    private boolean inside(BlockPos p) {
        BlockPos c = baseCenter();
        return Math.abs(p.getX() - c.getX()) <= 1 && Math.abs(p.getZ() - c.getZ()) <= 1
                && p.getY() >= c.getY() && p.getY() <= c.getY() + 5;
    }

    @Nullable
    private Problem check(List<BlockPos> in, List<BlockPos> out, List<BlockPos> power) {
        if (level == null) return new Problem(null, worldPosition);
        for (int y = 0; y <= 5; y++) {
            for (int a = -1; a <= 1; a++) {
                for (int b = -1; b <= 1; b++) {
                    BlockPos p = cell(a, b, y);
                    if (p.equals(worldPosition)) continue;
                    BlockState s = level.getBlockState(p);
                    boolean center = a == 0 && b == 0;
                    Block want;
                    if (y == 0) {
                        if (s.is(ModBlocks.CRYSTALLIZER_FLUID_IN.get()) && in.isEmpty()) { in.add(p); continue; }
                        if (s.is(ModBlocks.CRYSTALLIZER_ITEM_OUT.get()) && out.isEmpty()) { out.add(p); continue; }
                        if (s.is(ModBlocks.CRYSTALLIZER_ENERGY_PORT.get()) && power.isEmpty()) { power.add(p); continue; }
                        want = ModBlocks.CRYSTALLIZER_BASE.get();
                    } else if (y == 5) {
                        want = center ? ModBlocks.CRYSTALLIZER_THERMAL_CORE.get() : ModBlocks.CRYSTALLIZER_TOP_CAP.get();
                    } else if (center) {
                        if (s.isAir()) continue;
                        return new Problem(null, p);
                    } else {
                        want = ModBlocks.CRYSTALLIZER_GLASS.get();
                    }
                    if (!s.is(want)) return new Problem(want, p);
                }
            }
        }
        return null;
    }

    public void tryFormBy(Player player) {
        List<BlockPos> in = new ArrayList<>(), out = new ArrayList<>(), e = new ArrayList<>();
        Problem problem = check(in, out, e);
        if (problem == null) {
            setFormed(true, in, out, e);
            return;
        }
        BlockPos p = problem.pos();
        Component where = Component.literal(p.getX() + " " + p.getY() + " " + p.getZ());
        player.displayClientMessage(problem.expected() == null
                ? Component.translatable("message.modtek.crystallizer.need_air", where)
                : Component.translatable("message.modtek.crystallizer.missing", problem.expected().getName(), where), true);
    }

    private void setFormed(boolean value, List<BlockPos> in, List<BlockPos> out, List<BlockPos> power) {
        if (level == null) return;
        if (value) com.modtek.core.diary.Diary.near(level, worldPosition, "form");
        for (BlockPos p : linked) link(p, false);
        linked.clear();
        energyPorts.clear();
        energyPorts.addAll(power);
        for (List<BlockPos> list : List.of(in, out, power)) {
            for (BlockPos p : list) {
                link(p, true);
                linked.add(p);
            }
        }
        if (value == formed) return;
        formed = value;
        setShellFormed(value);
        level.setBlock(worldPosition, getBlockState().setValue(CrystallizerControllerBlock.FORMED, value), Block.UPDATE_ALL);
        if (!value) {
            running = false;
            pulseTicks = 0;
            setCoreLit(false);
            for (LazyOptional<?> cap : List.of(energyCap, fluidCap, itemCap)) cap.invalidate();
            energyCap = LazyOptional.of(() -> energy);
            fluidCap = LazyOptional.of(() -> solutionIn);
            itemCap = LazyOptional.of(() -> extractor);
        }
        Component msg = Component.translatable(value ? "message.modtek.crystallizer.formed" : "message.modtek.crystallizer.broken");
        for (Player pl : level.players()) {
            if (pl.distanceToSqr(worldPosition.getX() + .5, worldPosition.getY() + .5, worldPosition.getZ() + .5) < 24 * 24) {
                pl.displayClientMessage(msg, true);
            }
        }
        if (value) {
            level.playSound(null, worldPosition, SoundEvents.AMETHYST_BLOCK_CHIME, SoundSource.BLOCKS, 0.7f, 1.05f);
            com.modtek.core.ModSounds.play(level, worldPosition, "crystallizer.start", 0.9f, 1.0f);
        } else {
            com.modtek.core.ModSounds.play(level, worldPosition, "crystallizer.stop", 0.9f, 1.0f);
        }
        setChanged();
        sync();
    }

    private void setCoreLit(boolean lit) {
        if (level == null) return;
        BlockPos core = baseCenter().above(5);
        BlockState s = level.getBlockState(core);
        if (s.is(ModBlocks.CRYSTALLIZER_THERMAL_CORE.get()) && s.getValue(ThermalCoreBlock.LIT) != lit) {
            level.setBlock(core, s.setValue(ThermalCoreBlock.LIT, lit), Block.UPDATE_ALL);
        }
    }

    private void link(BlockPos p, boolean on) {
        if (level != null && level.getBlockEntity(p) instanceof CrystallizerPortBlockEntity port) {
            port.setController(on ? worldPosition : null);
        }
    }

    public void onBroken() {
        for (BlockPos p : linked) link(p, false);
        setShellFormed(false);
        setCoreLit(false);
    }

    private void setShellFormed(boolean value) {
        if (level == null) return;
        for (int y = 0; y <= 5; y++) {
            for (int a = -1; a <= 1; a++) {
                for (int b = -1; b <= 1; b++) {
                    BlockPos p = cell(a, b, y);
                    if (p.equals(worldPosition)) continue;
                    BlockState s = level.getBlockState(p);
                    if (s.hasProperty(CrystallizerControllerBlock.FORMED) && s.getValue(CrystallizerControllerBlock.FORMED) != value) {
                        level.setBlock(p, s.setValue(CrystallizerControllerBlock.FORMED, value), Block.UPDATE_ALL);
                    }
                }
            }
        }
    }

    public boolean isFormed() {
        return formed;
    }

    public LazyOptional<?> portCap(CrystallizerPortBlock.Kind kind) {
        if (!formed) return LazyOptional.empty();
        return switch (kind) {
            case FLUID_IN -> fluidCap;
            case ITEM_OUT -> itemCap;
            case ENERGY -> energyCap;
        };
    }

    // =============================================================================================
    // Servidor
    // =============================================================================================
    public void serverTick(Level level) {
        if (--checkTimer <= 0) {
            checkTimer = CHECK_INTERVAL;
            List<BlockPos> in = new ArrayList<>(), out = new ArrayList<>(), e = new ArrayList<>();
            boolean ok = check(in, out, e) == null;
            if (ok || formed) setFormed(ok, in, out, e);
        }
        boolean wasGen = generating, wasPulse = pulseTicks > 0;
        int oldPile = pileCount(), oldLevel = solution.getFluidAmount() / 200;

        if (cooldown > 0) cooldown--;
        if (pulseTicks > 0) pulseTicks--;
        boolean pulse = pulseTicks > 0;
        boolean clogged = pileCount() >= PILE_MAX;
        if (formed && running && reagentTicks <= 0 && !clogged) loadReagent();
        boolean on = formed && running;
        generating = on && !clogged && reagentTicks > 0 && solution.getFluidAmount() >= SOLUTION_PER_TICK;

        // ---- temperatura: o Nucleo Termico resfria; a precipitacao libera calor
        float tempF = Mth.clamp((PRECIP_TEMP - temperature) / 10f, 0f, 1f);
        if (on) temperature += -0.02f * (temperature - CORE_TEMP);
        else temperature += 0.01f * (AMBIENT - temperature);
        if (generating) temperature += 0.05f * tempF * (pulse ? 3f : 1f);

        // ---- reacao
        output = 0f;
        if (generating) {
            float pile = pileCount() / (float) PILE_MAX;
            float clogF = pile > 0.75f ? 1f - (pile - 0.75f) / 0.25f * 0.7f : 1f;   // 75% -> 100%: cai ate 30%
            output = tierOutput(reagentTier) * tempF * clogF * (pulse ? 2.2f : 1f);
            output *= com.modtek.surgery.Docking.boost(this);
            energy.add(com.modtek.core.ModConfig.scaleGen(output));
            solution.drain(SOLUTION_PER_TICK * (pulse ? 2 : 1), IFluidHandler.FluidAction.EXECUTE);
            reagentTicks -= pulse ? 2 : 1;
            crystalAccum += tempF * (pulse ? 3f : 1f) / CRYSTAL_TICKS;
            while (crystalAccum >= 1f) {
                crystalAccum -= 1f;
                items.insertItem(SLOT_OUTPUT, new ItemStack(ModItems.PRECIPITATED_CRYSTAL.get()), false);
            }
            if (level.getGameTime() % 25 == 0) {
                com.modtek.core.ModSounds.play(level, baseCenter().above(2), "crystallizer.pulse",
                        pulse ? 0.9f : 0.5f, 1.15f + level.random.nextFloat() * 0.3f);
            }
        }
        if (pileCount() >= PILE_MAX && !clogged) {
            level.playSound(null, baseCenter().above(1), SoundEvents.AMETHYST_BLOCK_BREAK, SoundSource.BLOCKS, 1f, 0.6f);
        }
        pushed = formed ? pushEnergy(level) : 0;

        if (formed) setCoreLit(generating);
        int newLevel = solution.getFluidAmount() / 200;
        if (wasGen != generating || wasPulse != pulseTicks > 0 || oldPile != pileCount() || oldLevel != newLevel) {
            sync();
        }
        setChanged();
    }

    private int pileCount() {
        return items.getStackInSlot(SLOT_OUTPUT).getCount();
    }

    private void loadReagent() {
        ItemStack s = items.getStackInSlot(SLOT_REAGENT);
        int tier = reagentTier(s);
        if (tier == 0) return;
        items.extractItem(SLOT_REAGENT, 1, false);
        reagentTier = tier;
        reagentTicks = REAGENT_TICKS;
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
        if (pileCount() >= PILE_MAX) f |= F_CLOGGED;
        if (pulseTicks > 0) f |= F_PULSE;
        if (connected) f |= F_CONNECTED;
        if (solution.getFluidAmount() < SOLUTION_PER_TICK) f |= F_NO_SOLUTION;
        if (reagentTicks <= 0 && reagentTier(items.getStackInSlot(SLOT_REAGENT)) == 0) f |= F_NO_REAGENT;
        if (generating) f |= F_GENERATING;
        return f;
    }

    /** 0 = Ligar/Desligar, 1 = Pulso Termico. */
    public void pressButton(int id) {
        if (id == 0) {
            running = formed && !running;
        } else if (id == 1 && formed && running && cooldown == 0) {
            pulseTicks = PULSE_TICKS;
            cooldown = PULSE_COOLDOWN;
            if (level != null) {
                level.playSound(null, baseCenter().above(5), SoundEvents.GLASS_BREAK, SoundSource.BLOCKS, 0.4f, 1.8f);
                level.playSound(null, baseCenter().above(3), SoundEvents.AMETHYST_CLUSTER_BREAK, SoundSource.BLOCKS, 0.8f, 1.2f);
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
    private boolean lastPulse;

    public void clientTick(Level level) {
        com.modtek.core.client.MachineSounds.tick(this, "crystallizer", baseCenter().above(2), formed && generating ? 1f : 0f, 0.9f, 0.95f, 1.05f);
        com.modtek.core.machine.LitMultiblock.update(this);
        boolean pulse = formed && pulseTicks > 0;
        if (pulse && !lastPulse) com.modtek.core.client.MachineSounds.once(level, baseCenter().above(2), "crystallizer.pulse", 1f, 1f);
        lastPulse = pulse;
        shownPile += (pile - shownPile) * 0.1f;
        shownLevel += (level4 - shownLevel) * 0.1f;
        if (formed && generating && level.random.nextInt(pulseTicks > 0 ? 1 : 3) == 0) {   // flocos de neve e brilho
            BlockPos c = baseCenter();
            double x = c.getX() + .25 + level.random.nextDouble() * .5, z = c.getZ() + .25 + level.random.nextDouble() * .5;
            double top = c.getY() + 1 + 3.8 * solutionFraction();
            level.addParticle(level.random.nextInt(3) == 0 ? com.modtek.core.ModParticles.GLINT.get() : com.modtek.core.ModParticles.FROST.get(),
                    x, top - level.random.nextDouble() * 0.3, z, 0, -0.03, 0);
        }
    }

    /** Altura da solucao na coluna (0..1 dos 4 blocos; meio tanque ja enche a coluna). */
    public float solutionFraction() {
        return Mth.clamp(shownLevel * 200f / (TANK_MAX * 0.5f), 0f, 1f);
    }

    /** Acumulo no fundo (0..1). */
    public float pileFraction() {
        return Mth.clamp(shownPile / PILE_MAX, 0f, 1f);
    }

    public boolean generatingVisual() { return generating; }
    public boolean pulseVisual() { return pulseTicks > 0; }

    // =============================================================================================
    // Menu, NBT e sincronia
    // =============================================================================================
    public ItemStackHandler items() {
        return items;
    }

    @Override
    public Component getDisplayName() {
        return Component.translatable("gui.modtek.crystallizer.title");
    }

    @Nullable
    @Override
    public AbstractContainerMenu createMenu(int id, Inventory inv, Player player) {
        return new CrystallizerMenu(id, inv, this, data);
    }

    @Override
    public void invalidateCaps() {
        super.invalidateCaps();
        for (LazyOptional<?> cap : List.of(energyCap, fluidCap, itemCap)) cap.invalidate();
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
        tag.put("Solution", solution.writeToNBT(new CompoundTag()));
        tag.putBoolean("Formed", formed);
        tag.putBoolean("Running", running);
        tag.putFloat("Temp", temperature);
        tag.putFloat("Crystal", crystalAccum);
        tag.putInt("ReagentTicks", reagentTicks);
        tag.putByte("ReagentTier", (byte) reagentTier);
        tag.putInt("Pulse", pulseTicks);
        tag.putInt("Cooldown", cooldown);
    }

    @Override
    public void load(CompoundTag tag) {
        super.load(tag);
        if (tag.contains("Items")) items.deserializeNBT(tag.getCompound("Items"));
        energy.set(tag.getInt("Energy"));
        solution.readFromNBT(tag.getCompound("Solution"));
        formed = tag.getBoolean("Formed");
        running = tag.getBoolean("Running");
        temperature = tag.contains("Temp") ? tag.getFloat("Temp") : AMBIENT;
        crystalAccum = tag.getFloat("Crystal");
        reagentTicks = tag.getInt("ReagentTicks");
        reagentTier = tag.getByte("ReagentTier");
        pulseTicks = tag.getInt("Pulse");
        cooldown = tag.getInt("Cooldown");
    }

    @Override
    public CompoundTag getUpdateTag() {
        CompoundTag tag = super.getUpdateTag();
        tag.putBoolean("Formed", formed);
        tag.putBoolean("Gen", generating);
        tag.putInt("PulseT", pulseTicks);
        tag.putInt("Pile", pileCount());
        tag.putInt("Level", solution.getFluidAmount() / 200);
        return tag;
    }

    @Override
    public void handleUpdateTag(CompoundTag tag) {
        formed = tag.getBoolean("Formed");
        generating = tag.getBoolean("Gen");
        pulseTicks = tag.getInt("PulseT");
        pile = tag.getInt("Pile");
        level4 = tag.getInt("Level");
        if (shownLevel == 0f) shownLevel = level4;
        if (shownPile == 0f) shownPile = pile;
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
        return new AABB(worldPosition.offset(-3, 0, -3), worldPosition.offset(4, 7, 4));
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
        return java.util.Map.of("solution", (double) solution.getFluidAmount(), "reagent", com.modtek.ai.AiForecast.left(items.getStackInSlot(SLOT_REAGENT)));
    }

    @Override
    public String plantIssue() {
        if (!formed) return "unformed";
        if (pileCount() >= PILE_MAX) return "clogged";
        if (solution.getFluidAmount() < SOLUTION_PER_TICK) return "no_solution";
        if (reagentTicks <= 0 && reagentTier(items.getStackInSlot(SLOT_REAGENT)) == 0) return "no_reagent";
        if (!running) return "off";
        if (temperature >= PRECIP_TEMP) return "chilling";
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
        return generating ? 12 : 0;
    }
}
