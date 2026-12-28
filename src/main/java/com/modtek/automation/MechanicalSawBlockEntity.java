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
import net.minecraft.world.level.Level;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.BlockTags;
import net.minecraft.tags.ItemTags;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;

import java.util.ArrayDeque;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/**
 * Serra Mecanica Industrial: derruba a arvore inteira (ate 128 toras) quando ha tora a frente, replanta se tiver muda
 * no inventario (guarda 4 de cada pilha) e empurra o resto para tras.
 */
public class MechanicalSawBlockEntity extends UtilityMachine {
    public static final int CAPACITY = 128_000;
    public static final int FE_PER_TICK = 120;
    public static final int CUT_TICKS = 20;

    private int cutTimer = 0;

    public MechanicalSawBlockEntity(BlockPos pos, BlockState state) {
        super(ModBlockEntities.MECHANICAL_SAW.get(), pos, state, "mechanical_saw", 9, CAPACITY, 8_000);
    }

    @Override
    public boolean accepts(UpgradeItem.Type t) {
        return t != UpgradeItem.Type.RANGE;
    }

    private Direction facing() {
        return getBlockState().getValue(MechanicalSawBlock.FACING);
    }

    @Override
    protected List<Direction> ejectSides() {
        return List.of(facing().getOpposite());
    }

    @Override
    protected int ejectable(int slot) {
        ItemStack s = items.getStackInSlot(slot);
        return s.is(ItemTags.SAPLINGS) ? Math.max(0, s.getCount() - 4) : s.getCount();
    }

    @Override
    protected Status work(ServerLevel level) {
        BlockPos front = worldPosition.relative(facing());
        BlockState fs = level.getBlockState(front);
        if (!fs.is(BlockTags.LOGS)) {
            cutTimer = 0;
            return Status.NO_TARGET;
        }
        if (!energy.consume(cost(FE_PER_TICK))) return Status.NO_POWER;
        if (++cutTimer % 5 == 0) {
            level.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, fs), front.getX() + 0.5, front.getY() + 0.5, front.getZ() + 0.5, 5, 0.25, 0.25, 0.25, 0.05);
        }
        if (cutTimer >= interval(CUT_TICKS)) {
            cutTimer = 0;
            return fellTree(level, front);
        }
        return Status.WORKING;
    }

    private Status fellTree(ServerLevel level, BlockPos start) {
        Set<BlockPos> seen = new HashSet<>();
        ArrayDeque<BlockPos> q = new ArrayDeque<>();
        q.add(start.immutable());
        seen.add(start.immutable());
        int cut = 0;
        while (!q.isEmpty() && cut < 128) {
            BlockPos p = q.poll();
            BlockState st = level.getBlockState(p);
            if (!st.is(BlockTags.LOGS) || !Protection.canBreak(level, p, st, owner())) continue;
            cut++;
            List<ItemStack> drops = Block.getDrops(st, level, p, null);
            level.setBlock(p, Blocks.AIR.defaultBlockState(), Block.UPDATE_ALL);
            collect(drops);
            for (BlockPos n : BlockPos.betweenClosed(p.offset(-1, 0, -1), p.offset(1, 1, 1))) {
                BlockPos k = n.immutable();
                if (seen.add(k) && level.getBlockState(k).is(BlockTags.LOGS)) q.add(k);
            }
        }
        if (cut == 0) return Status.PROTECTED;
        level.playSound(null, start, SoundEvents.WOOD_BREAK, SoundSource.BLOCKS, 0.8f, 0.9f);
        replant(level, start);
        return Status.WORKING;
    }

    private void replant(ServerLevel level, BlockPos at) {
        if (!level.getBlockState(at.below()).is(BlockTags.DIRT) || !level.getBlockState(at).isAir()) return;
        for (int i = 0; i < items.getSlots(); i++) {
            ItemStack st = items.getStackInSlot(i);
            if (st.is(ItemTags.SAPLINGS) && st.getItem() instanceof BlockItem bi) {
                level.setBlock(at, bi.getBlock().defaultBlockState(), Block.UPDATE_ALL);
                items.extractItem(i, 1, false);
                return;
            }
        }
    }

    @Override
    protected float spinRate() {
        return 34f;
    }

    @Override
    protected void particles(Level level, net.minecraft.util.RandomSource r) {
        Direction f = facing();
        level.addParticle(com.modtek.core.ModParticles.SAWDUST.get(), worldPosition.getX() + .5 + f.getStepX() * .85, worldPosition.getY() + .35,
                worldPosition.getZ() + .5 + f.getStepZ() * .85, -f.getStepX() * .08 + (r.nextDouble() - .5) * .08, .12 + r.nextDouble() * .1, -f.getStepZ() * .08 + (r.nextDouble() - .5) * .08);
    }
}
