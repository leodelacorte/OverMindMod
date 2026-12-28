package com.modtek.endgame;

import com.modtek.core.ModBlockEntities;
import com.modtek.core.ModConfig;
import com.modtek.core.machine.Protection;
import com.modtek.core.machine.UpgradeItem;
import com.modtek.core.machine.UtilityMachine;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraftforge.common.Tags;

import java.util.List;

/**
 * Mineradora a Laser: varre o chunk abaixo dela (+1 chunk para cada lado por Modulo de Alcance), tira so minerios
 * (#forge:ores) e deixa pedra/ardosia no lugar. 250.000 FE por minerio. So mexe em chunks carregados.
 */
public class LaserQuarryBlockEntity extends UtilityMachine {
    public static final int CAPACITY = 25_000_000;
    public static final int FE_PER_ORE = 250_000;
    private static final int TRIES = 64;

    private int curX, curZ, curY, minedCount, foundThisPass;
    private boolean emptyPass;
    private int timer;

    public LaserQuarryBlockEntity(BlockPos pos, BlockState state) {
        super(ModBlockEntities.LASER_QUARRY.get(), pos, state, "laser_quarry", 27, CAPACITY, 2_000_000);
        curY = pos.getY() - 1;
    }

    @Override
    protected List<Direction> ejectSides() {
        return List.of(Direction.values());
    }

    @Override
    protected boolean canInsert(int slot) {
        return false;
    }

    @Override
    public boolean hasInfo() {
        return true;
    }

    @Override
    public int info(int i) {
        return i == 0 ? curY : minedCount;
    }

    @Override
    protected Status work(ServerLevel level) {
        if (!ModConfig.QUARRY_ENABLED.get()) return Status.DISABLED;
        if (energy.getEnergyStored() < cost(FE_PER_ORE)) return Status.NO_POWER;
        Status idle = emptyPass ? Status.NO_TARGET : Status.WORKING;
        if (++timer < interval(4)) return idle;
        timer = 0;
        int r = upgrade(UpgradeItem.Type.RANGE), side = (2 * r + 1) * 16;
        int baseX = ((worldPosition.getX() >> 4) - r) << 4, baseZ = ((worldPosition.getZ() >> 4) - r) << 4;
        int unloaded = 0;
        for (int tries = 0; tries < TRIES; tries++) {
            BlockPos p = new BlockPos(baseX + curX, curY, baseZ + curZ);
            advance(side, level.getMinBuildHeight() + 1);
            if (!level.isLoaded(p)) {
                unloaded++;
                continue;
            }
            BlockState st = level.getBlockState(p);
            if (!st.is(Tags.Blocks.ORES) || !Protection.canBreak(level, p, st, owner())) continue;
            energy.consume(cost(FE_PER_ORE));
            List<ItemStack> drops = Block.getDrops(st, level, p, null);
            level.setBlock(p, (p.getY() < 0 ? Blocks.DEEPSLATE : Blocks.STONE).defaultBlockState(), Block.UPDATE_CLIENTS);
            minedCount++;
            foundThisPass++;
            emptyPass = false;
            com.modtek.core.ModSounds.play(level, worldPosition, "laser_quarry.hit", 0.3f, 1f);
            collect(drops);
            return Status.WORKING;
        }
        return unloaded == TRIES ? Status.BLOCKED : idle;
    }

    @Override
    protected float spinRate() {
        return 7f;
    }

    @Override
    protected void particles(net.minecraft.world.level.Level level, net.minecraft.util.RandomSource r) {
        if (r.nextInt(3) == 0) level.addParticle(com.modtek.core.ModParticles.DATA_PIXEL.get(), worldPosition.getX() + .5 + (r.nextDouble() - .5) * .5,
                worldPosition.getY() + .25, worldPosition.getZ() + .5 + (r.nextDouble() - .5) * .5, 0, .03, 0);
    }

    @Override
    public net.minecraft.world.phys.AABB getRenderBoundingBox() {
        return super.getRenderBoundingBox().expandTowards(0, -12, 0);
    }

    private void advance(int side, int minY) {
        if (++curX < side) return;
        curX = 0;
        if (++curZ < side) return;
        curZ = 0;
        if (--curY >= minY) return;
        curY = worldPosition.getY() - 1;                       // recomeca do topo
        emptyPass = foundThisPass == 0;
        foundThisPass = 0;
    }

    @Override
    protected void saveAdditional(CompoundTag tag) {
        super.saveAdditional(tag);
        tag.putInt("CX", curX);
        tag.putInt("CY", curY);
        tag.putInt("CZ", curZ);
        tag.putInt("Mined", minedCount);
        tag.putInt("Found", foundThisPass);
    }

    @Override
    public void load(CompoundTag tag) {
        super.load(tag);
        curX = tag.getInt("CX");
        curY = tag.contains("CY") ? tag.getInt("CY") : worldPosition.getY() - 1;
        curZ = tag.getInt("CZ");
        minedCount = tag.getInt("Mined");
        foundThisPass = tag.getInt("Found");
    }
}
