package com.modtek.automation;

import com.modtek.core.ModBlockEntities;
import com.modtek.core.machine.Protection;
import com.modtek.core.machine.UpgradeItem;
import com.modtek.core.machine.UtilityMachine;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.BambooStalkBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.CactusBlock;
import net.minecraft.world.level.block.CropBlock;
import net.minecraft.world.level.block.MelonBlock;
import net.minecraft.world.level.block.NetherWartBlock;
import net.minecraft.world.level.block.PumpkinBlock;
import net.minecraft.world.level.block.SugarCaneBlock;
import net.minecraft.world.level.block.state.BlockState;

import javax.annotation.Nullable;
import java.util.List;

/**
 * Ceifadeira Rotativa: varre 7x7 a frente (+2 de lado por Modulo de Alcance). Colhe plantacao madura e replanta
 * (gastando a semente da propria colheita); corta cana, bambu e cacto acima da raiz, abobora e melancia.
 */
public class MechanicalHarvesterBlockEntity extends UtilityMachine {
    public static final int CAPACITY = 64_000;
    public static final int FE_PER_HARVEST = 80;

    private int scanIdx, timer, dry;

    public MechanicalHarvesterBlockEntity(BlockPos pos, BlockState state) {
        super(ModBlockEntities.MECHANICAL_HARVESTER.get(), pos, state, "mechanical_harvester", 9, CAPACITY, 4_000);
    }

    private Direction facing() {
        return getBlockState().getValue(MechanicalHarvesterBlock.FACING);
    }

    @Override
    protected List<Direction> ejectSides() {
        return List.of(facing().getOpposite());
    }

    private int size() {
        return 7 + 2 * upgrade(UpgradeItem.Type.RANGE);
    }

    @Override
    public boolean hasInfo() {
        return true;
    }

    @Override
    public int info(int i) {
        return size();
    }

    @Override
    protected Status work(ServerLevel level) {
        if (energy.getEnergyStored() < cost(FE_PER_HARVEST)) return Status.NO_POWER;
        Status idle = dry > size() * size() ? Status.NO_TARGET : Status.WORKING;
        if (++timer < interval(6)) return idle;
        timer = 0;
        int n = size();
        scanIdx %= n * n;
        Direction f = facing();
        BlockPos p = worldPosition.relative(f, 1 + scanIdx / n).relative(f.getClockWise(), scanIdx % n - n / 2);
        scanIdx++;
        dry++;
        if (!level.isLoaded(p)) return idle;
        BlockState st = level.getBlockState(p), after = harvested(level, p, st);
        if (after == null) return idle;
        if (!Protection.canBreak(level, p, st, owner())) return Status.PROTECTED;
        dry = 0;
        energy.consume(cost(FE_PER_HARVEST));
        List<ItemStack> drops = Block.getDrops(st, level, p, null);
        if (!after.isAir()) seed(drops, st.getBlock().getCloneItemStack(level, p, st));
        level.setBlock(p, after, Block.UPDATE_ALL);
        level.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, st), p.getX() + 0.5, p.getY() + 0.3, p.getZ() + 0.5, 5, 0.25, 0.15, 0.25, 0.04);
        level.playSound(null, p, SoundEvents.CROP_BREAK, SoundSource.BLOCKS, 0.5f, 1.15f);
        collect(drops);
        return Status.WORKING;
    }

    /** Estado depois de colher, ou null se ainda nao da para colher. */
    @Nullable
    private static BlockState harvested(ServerLevel level, BlockPos p, BlockState st) {
        Block b = st.getBlock();
        if (b instanceof CropBlock crop) return crop.isMaxAge(st) ? crop.getStateForAge(0) : null;
        if (b instanceof NetherWartBlock) return st.getValue(NetherWartBlock.AGE) >= 3 ? st.setValue(NetherWartBlock.AGE, 0) : null;
        boolean tall = b instanceof SugarCaneBlock || b instanceof CactusBlock || b instanceof BambooStalkBlock;
        if (tall) return level.getBlockState(p.below()).is(b) ? Blocks.AIR.defaultBlockState() : null;
        return b instanceof MelonBlock || b instanceof PumpkinBlock ? Blocks.AIR.defaultBlockState() : null;
    }

    /** Replantar custa uma semente: tira da propria colheita, se veio alguma. */
    private static void seed(List<ItemStack> drops, ItemStack seed) {
        for (ItemStack d : drops) {
            if (d.is(seed.getItem())) {
                d.shrink(1);
                return;
            }
        }
    }

    @Override
    protected float spinRate() {
        return 17f;
    }
}
