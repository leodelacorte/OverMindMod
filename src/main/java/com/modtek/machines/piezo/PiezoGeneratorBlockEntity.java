package com.modtek.machines.piezo;

import com.modtek.machines.MonitoredPlant;

import javax.annotation.Nonnull;
import javax.annotation.Nullable;

import org.joml.Vector3f;

import com.modtek.core.ModBlockEntities;
import com.modtek.core.ModItems;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.DustParticleOptions;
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
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ContainerData;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.gameevent.BlockPositionSource;
import net.minecraft.world.level.gameevent.GameEvent;
import net.minecraft.world.level.gameevent.GameEventListener;
import net.minecraft.world.level.gameevent.PositionSource;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.common.capabilities.Capability;
import net.minecraftforge.common.capabilities.ForgeCapabilities;
import net.minecraftforge.common.util.LazyOptional;
import net.minecraftforge.energy.EnergyStorage;
import net.minecraftforge.energy.IEnergyStorage;
import net.minecraftforge.items.ItemStackHandler;

/**
 * Gerador de Vibracao / Impacto (Era 1). Sem cristal nao gera. Com o Cristal Piezoeletrico encaixado, cada impacto
 * ou vibracao vira um pulso de FE:
 * <ul>
 * <li><b>impacto no topo</b> ({@link PiezoGeneratorBlock#fallOn}): pulo ~150-250 FE, queda alta / bigorna 400-800;</li>
 * <li><b>pistao encostado</b> (vizinho muda): 150-250 FE;</li>
 * <li><b>vibracoes num raio de 6 blocos</b> (game events do vanilla, como o sensor sculk): passos, pistoes, sinos,
 * blocos postos/quebrados, projeteis 40-80 FE; quedas proximas ate 250; explosoes 400-800 (mais perto, mais forte).</li>
 * </ul>
 * O evento mais forte de cada janela vira 1 pulso (recarga de 5 ticks). Cada pulso gasta 1 de integridade do
 * cristal (500); em 0 ele racha e a maquina volta a ficar vazia. Buffer de 16000 FE, sai pelos lados e por baixo.
 */
public class PiezoGeneratorBlockEntity extends BlockEntity implements MenuProvider, GameEventListener.Holder<GameEventListener>, MonitoredPlant {
    public static final int CAPACITY = 16_000, MAX_PUSH = 2_000, COOLDOWN = 5, RADIUS = 6;
    public static final int HISTORY = 24, HISTORY_STEP = 5;
    public static final int DATA_COUNT = 8 + HISTORY / 2;
    /** Classes de pulso (para a tela). */
    public static final int LIGHT = 1, MEDIUM = 2, STRONG = 3;

    private final ItemStackHandler items = new ItemStackHandler(1) {
        @Override
        public boolean isItemValid(int slot, @Nonnull ItemStack stack) {
            return stack.is(ModItems.PIEZO_CRYSTAL.get());
        }

        @Override
        public int getSlotLimit(int slot) {
            return 1;
        }

        @Override
        protected void onContentsChanged(int slot) {
            setChanged();
            updateState();
        }
    };
    private final Storage energy = new Storage();
    private final LazyOptional<IEnergyStorage> energyCap = LazyOptional.of(() -> energy);
    private final Listener listener;

    private int cooldown, pendingFe, pendingClass, lastFe, lastClass, sinceLast = 999, activeTicks, pushed;
    private boolean connected;
    private final int[] history = new int[HISTORY];
    private int windowMax, historyTimer;

    // ---- cliente (animacao)
    private float plate, plateVel, flash, prevPlate;

    private final ContainerData data = new ContainerData() {
        @Override
        public int get(int i) {
            if (i >= 8) {
                int k = (i - 8) * 2;
                return history[k] | (history[k + 1] << 7);
            }
            return switch (i) {
                case 0 -> energy.getEnergyStored();
                case 1 -> hasCrystal() ? PiezoCrystalItem.integrity(items.getStackInSlot(0)) : 0;
                case 2 -> lastFe;
                case 3 -> lastClass;
                case 4 -> pushed;
                case 5 -> connected ? 1 : 0;
                case 6 -> Math.min(sinceLast, 999);
                case 7 -> hasCrystal() ? 1 : 0;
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

    public PiezoGeneratorBlockEntity(BlockPos pos, BlockState state) {
        super(ModBlockEntities.PIEZO_GENERATOR.get(), pos, state);
        this.listener = new Listener(new BlockPositionSource(pos));
    }

    public boolean hasCrystal() {
        return items.getStackInSlot(0).is(ModItems.PIEZO_CRYSTAL.get());
    }

    public ItemStackHandler items() {
        return items;
    }

    /** Encaixa (clique com o cristal) ou retira (clique de mao vazia agachado). */
    public boolean insertCrystal(ItemStack held) {
        if (hasCrystal() || !held.is(ModItems.PIEZO_CRYSTAL.get())) return false;
        items.setStackInSlot(0, held.split(1));
        if (level != null) level.playSound(null, worldPosition, SoundEvents.AMETHYST_BLOCK_PLACE, SoundSource.BLOCKS, 1f, 0.8f);
        return true;
    }

    private void updateState() {
        if (level == null || level.isClientSide) return;
        BlockState s = getBlockState();
        boolean has = hasCrystal(), active = activeTicks > 0;
        if (s.getValue(PiezoGeneratorBlock.HAS_CRYSTAL) != has || s.getValue(PiezoGeneratorBlock.ACTIVE) != active) {
            level.setBlock(worldPosition, s.setValue(PiezoGeneratorBlock.HAS_CRYSTAL, has).setValue(PiezoGeneratorBlock.ACTIVE, active), Block.UPDATE_ALL);
        }
    }

    // =============================================================================================
    // Entrada de impactos e vibracoes
    // =============================================================================================
    /** Registra um evento; o mais forte da janela vira pulso no proximo tick livre. */
    public void offer(int fe, int cls) {
        if (fe > pendingFe) {
            pendingFe = fe;
            pendingClass = cls;
        }
    }

    /** Impacto direto no topo (queda de entidade ou bloco caindo). */
    public void impactFromFall(Entity entity, float fallDistance) {
        if (level == null) return;
        boolean falling = entity instanceof net.minecraft.world.entity.item.FallingBlockEntity;
        boolean anvil = falling && ((net.minecraft.world.entity.item.FallingBlockEntity) entity).getBlockState().is(net.minecraft.tags.BlockTags.ANVIL);
        if (anvil) {
            offer(rand(600, 800), STRONG);
        } else if (falling) {
            offer(rand(150, 250), MEDIUM);
        } else if (fallDistance >= 3f) {
            float k = Mth.clamp((fallDistance - 3f) / 17f, 0f, 1f);                 // 3 a 20 blocos
            offer(Math.round(Mth.lerp(k, 400, 800)), STRONG);
        } else if (fallDistance >= 0.5f) {
            float k = Mth.clamp((fallDistance - 0.5f) / 2.5f, 0f, 1f);              // pulo (~1,25) a 3 blocos
            offer(Math.round(Mth.lerp(k, 150, 250)), MEDIUM);
        } else {
            offer(rand(40, 80), LIGHT);
        }
    }

    /** Pistao encostado no bloco (estendendo ou recolhendo). */
    public void impactFromPiston() {
        offer(rand(150, 250), MEDIUM);
    }

    private int rand(int lo, int hi) {
        return level == null ? lo : lo + level.random.nextInt(hi - lo + 1);
    }

    private boolean onVibration(GameEvent event, GameEvent.Context ctx, Vec3 origin) {
        double dist = origin.distanceTo(Vec3.atCenterOf(worldPosition));
        float near = (float) Mth.clamp(1.0 - dist / (RADIUS + 1), 0.0, 1.0);        // 1 encostado .. 0 no limite
        if (event == GameEvent.EXPLODE) {
            offer(Math.round(Mth.lerp(near, 400, 800)), STRONG);
        } else if (event == GameEvent.HIT_GROUND) {
            if (dist > 1.6) offer(Math.round(Mth.lerp(near, 40, 120)), LIGHT);          // em cima: fallOn cuida
        } else if (event == GameEvent.STEP) {
            boolean running = ctx.sourceEntity() != null && ctx.sourceEntity().isSprinting();
            offer(Math.round(Mth.lerp(near, running ? 60 : 40, running ? 80 : 60)), LIGHT);
        } else if (event == GameEvent.BLOCK_ACTIVATE || event == GameEvent.BLOCK_DEACTIVATE) {     // pistoes, alavancas, portas
            if (dist > 1.6) offer(Math.round(Mth.lerp(near, 50, 80)), LIGHT);             // encostado: neighborChanged
        } else if (event == GameEvent.BLOCK_PLACE || event == GameEvent.BLOCK_DESTROY || event == GameEvent.PROJECTILE_LAND
                || event == GameEvent.BLOCK_CHANGE || event == GameEvent.ENTITY_DAMAGE) {
            offer(Math.round(Mth.lerp(near, 40, 70)), LIGHT);
        } else {
            return false;
        }
        return true;
    }

    @Override
    public GameEventListener getListener() {
        return listener;
    }

    private final class Listener implements GameEventListener {
        private final PositionSource source;

        Listener(PositionSource source) {
            this.source = source;
        }

        @Override
        public PositionSource getListenerSource() {
            return source;
        }

        @Override
        public int getListenerRadius() {
            return RADIUS;
        }

        @Override
        public boolean handleGameEvent(ServerLevel level, GameEvent event, GameEvent.Context ctx, Vec3 origin) {
            return !isRemoved() && hasCrystal() && onVibration(event, ctx, origin);
        }
    }

    // =============================================================================================
    // Servidor
    // =============================================================================================
    public void serverTick(Level level) {
        if (cooldown > 0) cooldown--;
        if (sinceLast < 999) sinceLast++;
        if (activeTicks > 0 && --activeTicks == 0) updateState();

        if (pendingFe > 0 && cooldown == 0) {
            if (hasCrystal()) pulse(level, pendingFe, pendingClass);
            pendingFe = 0;
            pendingClass = 0;
        }

        // historico do osciloscopio: 1 coluna a cada 5 ticks com o pico da janela
        if (++historyTimer >= HISTORY_STEP) {
            historyTimer = 0;
            System.arraycopy(history, 1, history, 0, HISTORY - 1);
            history[HISTORY - 1] = windowMax;
            windowMax = 0;
        }
        pushed = pushEnergy(level);
    }

    private void pulse(Level level, int fe, int cls) {
        ItemStack crystal = items.getStackInSlot(0);
        int left = PiezoCrystalItem.integrity(crystal) - 1;
        energy.add(fe);
        com.modtek.core.diary.Diary.near(level, worldPosition, "generate");
        lastFe = fe;
        lastClass = cls;
        sinceLast = 0;
        cooldown = COOLDOWN;
        windowMax = Math.max(windowMax, Math.min(100, fe * 100 / 800));
        boolean wasActive = activeTicks > 0;
        activeTicks = 10;
        if (!wasActive) updateState();

        // flash e mola no cliente (evento de bloco: tipo 1, forca 1..3)
        level.blockEvent(worldPosition, getBlockState().getBlock(), 1, cls);
        float vol = cls == STRONG ? 1f : cls == MEDIUM ? 0.7f : 0.35f;
        level.playSound(null, worldPosition, SoundEvents.ANVIL_PLACE, SoundSource.BLOCKS, vol * 0.5f, cls == STRONG ? 0.5f : 0.8f);
        com.modtek.core.ModSounds.play(level, worldPosition, "piezo_generator.strike", vol, 0.7f + level.random.nextFloat() * 0.3f);
        if (level instanceof ServerLevel sl) {
            int n = cls == STRONG ? 14 : cls == MEDIUM ? 7 : 3;
            double x = worldPosition.getX() + .5, y = worldPosition.getY() + .45, z = worldPosition.getZ() + .5;
            sl.sendParticles(com.modtek.core.ModParticles.ARC_SPARK.get(), x, y, z, n, .3, .2, .3, 0.15);
            sl.sendParticles(new DustParticleOptions(new Vector3f(1f, 0.62f, 0.11f), 0.8f), x, y, z, n, .3, .25, .3, 0.02);
        }

        if (left <= 0) {                                                             // o cristal racha
            items.setStackInSlot(0, ItemStack.EMPTY);
            level.playSound(null, worldPosition, SoundEvents.AMETHYST_CLUSTER_BREAK, SoundSource.BLOCKS, 1f, 0.7f);
            level.playSound(null, worldPosition, SoundEvents.GLASS_BREAK, SoundSource.BLOCKS, 0.6f, 1.3f);
            for (Player p : level.players()) {
                if (p.distanceToSqr(Vec3.atCenterOf(worldPosition)) < 16 * 16) {
                    p.displayClientMessage(Component.translatable("message.modtek.piezo.cracked"), true);
                }
            }
        } else {
            PiezoCrystalItem.setIntegrity(crystal, left);
            items.setStackInSlot(0, crystal);
        }
        setChanged();
    }

    /** Sai pelos 4 lados e por baixo (o topo e a placa de impacto). */
    private int pushEnergy(Level level) {
        int total = 0;
        boolean any = false;
        for (Direction d : Direction.values()) {
            if (d == Direction.UP) continue;
            BlockEntity target = level.getBlockEntity(worldPosition.relative(d));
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
        connected = any;
        return total;
    }

    // =============================================================================================
    // Cliente: mola da placa e flash do cristal
    // =============================================================================================
    @Override
    public boolean triggerEvent(int id, int param) {
        if (id == 1) {
            if (level != null && level.isClientSide) {
                plateVel -= param == STRONG ? 0.9f : param == MEDIUM ? 0.6f : 0.3f;     // pixels por tick
                flash = Math.max(flash, param == STRONG ? 1f : param == MEDIUM ? 0.75f : 0.45f);
                com.modtek.core.client.MachineSounds.once(level, worldPosition, "piezo_generator.strike", param == STRONG ? 1f : param == MEDIUM ? 0.75f : 0.5f,
                        param == STRONG ? 0.9f : param == MEDIUM ? 1f : 1.15f);
            }
            return true;
        }
        return super.triggerEvent(id, param);
    }

    public void clientTick() {
        prevPlate = plate;
        plateVel += -0.35f * plate;                                                  // mola
        plateVel *= 0.72f;                                                           // amortecimento
        plate = Mth.clamp(plate + plateVel, -2.5f, 0.6f);
        if (Math.abs(plate) < 0.01f && Math.abs(plateVel) < 0.01f) plate = plateVel = 0f;
        flash *= 0.82f;
    }

    /** Deslocamento da placa em pixels (negativo = afundada). */
    public float plateOffset(float pt) {
        return Mth.lerp(pt, prevPlate, plate);
    }

    public float flash() {
        return flash;
    }

    // =============================================================================================
    // Menu, capabilities, NBT e sincronia
    // =============================================================================================
    @Override
    public Component getDisplayName() {
        return Component.translatable("block.modtek.piezo_generator");
    }

    @Nullable
    @Override
    public AbstractContainerMenu createMenu(int id, Inventory inv, Player player) {
        return new PiezoGeneratorMenu(id, inv, this, data);
    }

    @Nonnull
    @Override
    public <T> LazyOptional<T> getCapability(@Nonnull Capability<T> cap, @Nullable Direction side) {
        if (cap == ForgeCapabilities.ENERGY && side != Direction.UP) return energyCap.cast();
        return super.getCapability(cap, side);
    }

    @Override
    public void invalidateCaps() {
        super.invalidateCaps();
        energyCap.invalidate();
    }

    public void dropContents(Level level) {
        SimpleContainer c = new SimpleContainer(1);
        c.setItem(0, items.getStackInSlot(0));
        net.minecraft.world.Containers.dropContents(level, worldPosition, c);
    }

    @Override
    protected void saveAdditional(CompoundTag tag) {
        super.saveAdditional(tag);
        tag.put("Items", items.serializeNBT());
        tag.putInt("Energy", energy.getEnergyStored());
        tag.putInt("LastFe", lastFe);
        tag.putByte("LastClass", (byte) lastClass);
    }

    @Override
    public void load(CompoundTag tag) {
        super.load(tag);
        if (tag.contains("Items")) items.deserializeNBT(tag.getCompound("Items"));
        energy.set(tag.getInt("Energy"));
        lastFe = tag.getInt("LastFe");
        lastClass = tag.getByte("LastClass");
    }

    @Nullable
    @Override
    public Packet<ClientGamePacketListener> getUpdatePacket() {
        return ClientboundBlockEntityDataPacket.create(this);
    }

    /** Bateria: so sai (o FE vem dos pulsos). */
    static final class Storage extends EnergyStorage {
        Storage() {
            super(CAPACITY, 0, MAX_PUSH);
        }

        void add(int fe) {
            energy = Math.min(capacity, energy + Math.max(0, fe));
        }

        void set(int fe) {
            energy = Mth.clamp(fe, 0, capacity);
        }
    }

    // ---- Monitor de Usinas (PC / IA)
    /** Media aproximada: o ultimo pulso espalhado pelo segundo seguinte. */
    @Override
    public String plantIssue() {
        if (!hasCrystal()) return "no_crystal";
        if (sinceLast > 200) return "no_vibration";
        return !connected && energy.getEnergyStored() >= CAPACITY ? "no_cable" : "";
    }

    @Override
    public float plantOutput() {
        return sinceLast < 20 ? lastFe / 20f : 0f;
    }

    @Override
    public boolean plantRunning() {
        return hasCrystal();
    }
}
