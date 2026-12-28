package com.modtek.robotics;

import com.modtek.ai.builder.AiBlueprintLibrary;
import com.modtek.core.ModBlockEntities;
import com.modtek.core.ModConfig;
import com.modtek.core.ModEntities;
import com.modtek.core.ModParticles;
import com.modtek.core.machine.Protection;
import com.modtek.core.machine.UpgradeItem;
import com.modtek.core.machine.UtilityMachine;
import com.modtek.simulation.BuildParts;
import com.modtek.surgery.ImplantType;
import com.modtek.surgery.PlayerImplants;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraftforge.common.capabilities.ForgeCapabilities;
import net.minecraftforge.items.IItemHandler;

import javax.annotation.Nullable;
import java.util.List;
import java.util.UUID;

/**
 * Estacao de Drone Construtor: guarda material (27 slots ou baus encostados) e FE, e comanda um drone. Serve a obra
 * propria da IA (casas e farms procedurais, {@link #startJob}) e as obras do Projetor Holografico ({@link #reserve}).
 * A obra propria so troca terreno natural; construcao do jogador, bau e maquina no caminho fazem ela parar e avisar.
 */
public class DroneDockBlockEntity extends UtilityMachine {
    public static final int CAPACITY = 2_000_000;

    private String jobBlueprintId = "";
    private BlockPos jobOrigin = BlockPos.ZERO;
    private Direction jobFacing = Direction.NORTH;
    private int jobIndex = 0;
    private boolean jobPaused = false;
    private boolean jobCreativeFree = false;
    private Item missing = Items.AIR;
    @Nullable private BlockPos blockedAt;
    private int buildTimer = 0;
    /** O drone nao e salvo com o mundo: a estacao cria outro quando precisa. */
    @Nullable private AiDroneEntity drone;

    @Nullable private BlockPos assistOf;
    private long assistUntil;

    public DroneDockBlockEntity(BlockPos pos, BlockState state) {
        super(ModBlockEntities.DRONE_DOCK.get(), pos, state, "drone_dock", 27, CAPACITY, 100_000);
    }

    @Override
    public boolean accepts(UpgradeItem.Type t) {
        return t != UpgradeItem.Type.RANGE;
    }

    public boolean hasJob() { return !jobBlueprintId.isEmpty(); }
    public boolean isPaused() { return jobPaused; }
    public String jobBlueprintId() { return jobBlueprintId; }
    public int jobIndex() { return jobIndex; }

    /** O que esta travando a obra, ja traduzido (vazio = nada). */
    public Component missingHint() {
        if (status() == Status.MISSING) return missing.getDescription();
        if (status() == Status.BLOCKED && blockedAt != null) return Component.literal(blockedAt.getX() + " " + blockedAt.getY() + " " + blockedAt.getZ());
        return status() == Status.NO_POWER ? Component.translatable("gui.modtek.machine.status.no_power") : Component.empty();
    }

    public int jobTotal() {
        AiBlueprintLibrary.Blueprint bp = AiBlueprintLibrary.byId(jobBlueprintId);
        return bp == null ? 0 : bp.blocks().size();
    }

    @Override
    public boolean hasInfo() {
        return true;
    }

    @Override
    public int info(int i) {
        return i == 0 ? jobIndex : jobTotal();
    }

    @Override
    protected Item statusItem() {
        return missing;
    }

    public boolean startJob(String blueprintId, BlockPos origin, Direction facing, boolean creativeFree) {
        AiBlueprintLibrary.Blueprint bp = AiBlueprintLibrary.byId(blueprintId);
        if (bp == null) return false;
        jobBlueprintId = bp.id();
        jobOrigin = origin.immutable();
        jobFacing = facing.getAxis().isHorizontal() ? facing : Direction.NORTH;
        jobIndex = 0;
        jobPaused = false;
        jobCreativeFree = creativeFree;
        buildTimer = 0;
        setChanged();
        return true;
    }

    public void setPaused(boolean paused) {
        jobPaused = paused;
        setChanged();
    }

    public void cancelJob() {
        jobBlueprintId = "";
        jobIndex = 0;
        jobPaused = false;
        missing = Items.AIR;
        blockedAt = null;
        setChanged();
    }

    // ------------------------------------------------------------------ obra do Projetor Holografico (Fase 6)
    /** Reserva a estacao para a obra de um projetor; false se outro projetor ja esta usando. Vale 2 s por pedido. */
    public boolean reserve(BlockPos projector, long now) {
        if (redstoneStopped() || assistOf != null && !assistOf.equals(projector) && now < assistUntil) return false;
        assistOf = projector.immutable();
        assistUntil = now + 40;
        return true;
    }

    public boolean hasBuildEnergy() {
        return energy.getEnergyStored() >= cost(ModConfig.BUILD_FE.get());
    }

    /** Manda o drone voar ate {@code target} e gasta a energia de um bloco. */
    public void assist(BlockPos target, ItemStack block, boolean free) {
        if (!free) energy.consume(cost(ModConfig.BUILD_FE.get()));
        if (level instanceof ServerLevel sl) aim(sl, target, block);
    }

    public void endAssist() {
        assistOf = null;
        assistUntil = 0;                                   // o proximo tick chama o drone de volta
    }

    private boolean assisting(ServerLevel level) {
        return assistOf != null && level.getGameTime() < assistUntil;
    }

    // ------------------------------------------------------------------ drone
    public boolean owns(AiDroneEntity d) {
        return drone == d;
    }

    private void aim(ServerLevel level, @Nullable BlockPos target, ItemStack block) {
        if (drone == null || !drone.isAlive()) {
            drone = ModEntities.AI_DRONE.get().create(level);
            if (drone == null) return;
            drone.setPos(worldPosition.getX() + 0.5, worldPosition.getY() + 1.35, worldPosition.getZ() + 0.5);
            drone.setDockPos(worldPosition);
            level.addFreshEntity(drone);
        }
        drone.setTargetPos(target);
        drone.setLaserOn(target != null);
        drone.setCarried(target == null ? ItemStack.EMPTY : block);
    }

    @Override
    protected void alwaysTick(ServerLevel level) {
        if (assisting(level) && !hasJob()) return;
        if (!hasJob() || jobPaused || redstoneStopped()) aim(level, null, ItemStack.EMPTY);
    }

    @Override
    public void setRemoved() {
        super.setRemoved();
        if (drone != null && level != null && !level.isClientSide) drone.discard();
        drone = null;
    }

    // ------------------------------------------------------------------ obra propria da IA
    @Override
    protected Status work(ServerLevel level) {
        if (!hasJob()) return assisting(level) ? Status.WORKING : Status.IDLE;
        if (jobPaused) return Status.IDLE;
        AiBlueprintLibrary.Blueprint bp = AiBlueprintLibrary.byId(jobBlueprintId);
        if (bp == null) {
            cancelJob();
            return Status.IDLE;
        }
        List<AiBlueprintLibrary.Placement> list = bp.blocks();
        if (jobIndex >= list.size()) {
            cancelJob();
            notifyNearby(level, Component.translatable("message.modtek.drone.done", bp.displayName(), jobOrigin.getX(), jobOrigin.getY(), jobOrigin.getZ())
                    .withStyle(ChatFormatting.GREEN));
            return Status.IDLE;
        }
        if (++buildTimer < interval(4)) return status() == Status.REDSTONE ? Status.WORKING : status();
        buildTimer = 0;

        AiBlueprintLibrary.Placement pl = list.get(jobIndex);
        BlockPos target = jobOrigin.offset(AiBlueprintLibrary.rotateOffset(pl.offset(), jobFacing));
        BlockState want = AiBlueprintLibrary.rotateState(pl.state(), jobFacing), cur = level.getBlockState(target);
        if (!level.isLoaded(target)) {
            blockedAt = target;
            return Status.BLOCKED;
        }
        if (cur.equals(want) || want.isAir() && cur.isAir()) {
            jobIndex++;
            return Status.WORKING;
        }
        if (!replaceable(level, target, cur)) {
            blockedAt = target;
            return Status.BLOCKED;
        }
        if (!Protection.canPlace(level, target, owner())) return Status.PROTECTED;
        aim(level, target, BuildParts.cost(want));
        int fe = cost(ModConfig.BUILD_FE.get());
        if (!jobCreativeFree) {
            if (energy.getEnergyStored() < fe) return Status.NO_POWER;
            ItemStack need = BuildParts.cost(want);
            if (!need.isEmpty() && !want.liquid() && !take(level, need)) {
                missing = need.getItem();
                return Status.MISSING;
            }
            energy.consume(fe);
        }
        level.setBlock(target, want, Block.UPDATE_ALL);
        level.sendParticles(ModParticles.ARC_SPARK.get(), target.getX() + 0.5, target.getY() + 0.5, target.getZ() + 0.5, 4, 0.25, 0.25, 0.25, 0.02);
        com.modtek.core.ModSounds.play(level, target, "build.place", 0.3f, 1f);
        jobIndex++;
        setChanged();
        return Status.WORKING;
    }

    /** Ar, planta, agua e terreno natural podem dar lugar a obra; o resto e do jogador. */
    static boolean replaceable(ServerLevel level, BlockPos pos, BlockState s) {
        if (s.canBeReplaced()) return true;
        if (level.getBlockEntity(pos) != null || s.getDestroySpeed(level, pos) < 0) return false;
        return s.is(BlockTags.DIRT) || s.is(BlockTags.SAND) || s.is(BlockTags.BASE_STONE_OVERWORLD) || s.is(BlockTags.LEAVES)
                || s.is(BlockTags.FLOWERS) || s.is(BlockTags.SNOW) || s.is(net.minecraftforge.common.Tags.Blocks.GRAVEL);
    }

    /** Tira {@code need} do estoque proprio ou dos inventarios encostados (tudo ou nada). */
    private boolean take(ServerLevel level, ItemStack need) {
        if (takeFrom(items, need)) return true;
        for (Direction d : Direction.values()) {
            BlockEntity be = level.getBlockEntity(worldPosition.relative(d));
            if (be == null) continue;
            IItemHandler h = be.getCapability(ForgeCapabilities.ITEM_HANDLER, d.getOpposite()).orElse(null);
            if (h != null && takeFrom(h, need)) return true;
        }
        return false;
    }

    private static boolean takeFrom(IItemHandler h, ItemStack need) {
        for (int i = 0; i < h.getSlots(); i++) {
            ItemStack s = h.getStackInSlot(i);
            if (!s.is(need.getItem()) || s.hasTag() || h.extractItem(i, need.getCount(), true).getCount() < need.getCount()) continue;
            h.extractItem(i, need.getCount(), false);
            return true;
        }
        return false;
    }

    private void notifyNearby(ServerLevel level, Component msg) {
        for (Player p : level.players()) {
            if (p.distanceToSqr(worldPosition.getCenter()) < 96 * 96 || PlayerImplants.has(p, ImplantType.NEURAL_LINK)) p.sendSystemMessage(msg);
        }
    }

    @Override
    protected void saveAdditional(CompoundTag tag) {
        super.saveAdditional(tag);
        tag.putString("JobBp", jobBlueprintId);
        tag.putLong("JobOrigin", jobOrigin.asLong());
        tag.putInt("JobFacing", jobFacing.get2DDataValue());
        tag.putInt("JobIdx", jobIndex);
        tag.putBoolean("JobPaused", jobPaused);
        tag.putBoolean("JobFree", jobCreativeFree);
    }

    @Override
    public void load(CompoundTag tag) {
        super.load(tag);
        jobBlueprintId = tag.getString("JobBp");
        jobOrigin = BlockPos.of(tag.getLong("JobOrigin"));
        jobFacing = Direction.from2DDataValue(tag.getInt("JobFacing"));
        jobIndex = tag.getInt("JobIdx");
        jobPaused = tag.getBoolean("JobPaused");
        jobCreativeFree = tag.getBoolean("JobFree");
    }

    @Override
    protected String workEvent() { return "drone"; }
}
