package com.modtek.automation;

import com.modtek.ModTek;
import com.modtek.core.ModBlockEntities;
import com.modtek.core.ModConfig;
import com.modtek.core.machine.Protection;
import com.modtek.core.machine.UpgradeItem;
import com.modtek.core.machine.UtilityMachine;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.Level;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraftforge.common.Tags;
import net.minecraftforge.registries.ForgeRegistries;

import java.util.List;

/**
 * Broca Mineradora Industrial. Modo 0: 1x1 a frente (gerador de pedra). Modo 1: tunel 3x3, bloco a bloco
 * (comprimento na configuracao, +8 por Modulo de Alcance). Coleta em 9 slots e ejeta atras. Nao quebra maquinas.
 */
public class MechanicalDrillBlockEntity extends UtilityMachine {
    public static final int CAPACITY = 250_000;
    public static final int FE_PER_BLOCK = 250;

    private int timer, scanDepth = 1;

    public MechanicalDrillBlockEntity(BlockPos pos, BlockState state) {
        super(ModBlockEntities.MECHANICAL_DRILL.get(), pos, state, "mechanical_drill", 9, CAPACITY, 16_000);
    }

    @Override
    public int modes() {
        return 2;
    }

    @Override
    protected void modeChanged() {
        scanDepth = 1;
    }

    private Direction facing() {
        return getBlockState().getValue(MechanicalDrillBlock.FACING);
    }

    @Override
    protected List<Direction> ejectSides() {
        return List.of(facing().getOpposite());
    }

    @Override
    public boolean hasInfo() {
        return true;
    }

    @Override
    public int info(int i) {
        return i == 0 ? (mode() == 0 ? 1 : scanDepth) : length();
    }

    private int length() {
        return mode() == 0 ? 1 : ModConfig.DRILL_TUNNEL.get() + 8 * upgrade(UpgradeItem.Type.RANGE);
    }

    @Override
    protected Status work(ServerLevel level) {
        if (energy.getEnergyStored() < cost(FE_PER_BLOCK)) return Status.NO_POWER;
        if (++timer < interval(12)) return status() == Status.NO_POWER || status() == Status.REDSTONE ? Status.IDLE : status();
        timer = 0;
        Direction f = facing();
        if (mode() == 0) return mine(level, worldPosition.relative(f));
        Direction right = f.getAxis().isHorizontal() ? f.getClockWise() : Direction.EAST;
        Direction up = f.getAxis().isHorizontal() ? Direction.UP : Direction.NORTH;
        Status last = Status.NO_TARGET;
        for (int d = scanDepth; d <= length(); d++) {
            BlockPos center = worldPosition.relative(f, d);
            for (int r = -1; r <= 1; r++) {
                for (int u = -1; u <= 1; u++) {
                    Status s = mine(level, center.relative(right, r).relative(up, u));
                    if (s == Status.WORKING) {
                        scanDepth = d;
                        return s;
                    }
                    if (s == Status.PROTECTED) last = s;
                }
            }
        }
        scanDepth = 1;
        return last;
    }

    private Status mine(ServerLevel level, BlockPos pos) {
        if (!level.isLoaded(pos)) return Status.NO_TARGET;
        BlockState st = level.getBlockState(pos);
        if (st.isAir() || st.liquid() || st.getDestroySpeed(level, pos) < 0) return Status.NO_TARGET;
        if (level.getBlockEntity(pos) != null || machinePart(st)) return Status.PROTECTED;
        if (!Protection.canBreak(level, pos, st, owner())) return Status.PROTECTED;
        energy.consume(cost(FE_PER_BLOCK));
        List<ItemStack> drops = Block.getDrops(st, level, pos, null);
        level.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, st), pos.getX() + 0.5, pos.getY() + 0.5, pos.getZ() + 0.5, 6, 0.25, 0.25, 0.25, 0.05);
        level.setBlock(pos, Blocks.AIR.defaultBlockState(), Block.UPDATE_ALL);
        level.playSound(null, pos, SoundEvents.STONE_BREAK, SoundSource.BLOCKS, 0.45f, 1.1f);
        collect(drops);
        return Status.WORKING;
    }

    /** Pecas de multibloco e cabos do mod nao sao minerio: a broca nao desmonta a base. */
    private static boolean machinePart(BlockState st) {
        var key = ForgeRegistries.BLOCKS.getKey(st.getBlock());
        return key != null && key.getNamespace().equals(ModTek.MOD_ID) && !st.is(Tags.Blocks.ORES) && !key.getPath().contains("piezo");
    }

    @Override
    protected float spinRate() {
        return 26f;
    }

    @Override
    protected void particles(Level level, net.minecraft.util.RandomSource r) {
        if (r.nextInt(3) != 0) return;
        Direction f = facing();
        double d = 0.95;
        level.addParticle(com.modtek.core.ModParticles.BRASS_SPARK.get(), worldPosition.getX() + .5 + f.getStepX() * d, worldPosition.getY() + .5 + f.getStepY() * d,
                worldPosition.getZ() + .5 + f.getStepZ() * d, (r.nextDouble() - .5) * .16, .05 + r.nextDouble() * .1, (r.nextDouble() - .5) * .16);
    }

    @Override
    protected void saveAdditional(CompoundTag tag) {
        super.saveAdditional(tag);
        tag.putInt("Depth", scanDepth);
    }

    @Override
    public void load(CompoundTag tag) {
        super.load(tag);
        scanDepth = Math.max(1, tag.getInt("Depth"));
    }
}
