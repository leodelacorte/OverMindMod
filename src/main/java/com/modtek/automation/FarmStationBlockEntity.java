package com.modtek.automation;

import java.util.ArrayList;
import java.util.List;

import com.modtek.core.ModBlockEntities;
import com.modtek.core.ModBlocks;
import com.modtek.core.ModItems;
import com.modtek.core.machine.Protection;
import com.modtek.core.machine.UpgradeItem;
import com.modtek.core.machine.UtilityMachine;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.FluidTags;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.CropBlock;
import net.minecraft.world.level.block.FarmBlock;
import net.minecraft.world.level.block.NetherWartBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;

/**
 * Estacao da farm modular. Os Trilhos a frente dao o comprimento, as Vigas a largura (a direita do trilho) e as
 * cabecas, na ordem dos dois primeiros slots, o que o carro faz em cada casa. Sementes no silo, colheita na saida.
 */
public class FarmStationBlockEntity extends UtilityMachine {
    public static final int HEAD_A = 0, HEAD_B = 1, BEAM = 2, SEED = 3, OUT = 10, SLOTS = 19;
    public static final int MAX_LENGTH = 16, CAPACITY = 64_000;
    public static final int FE_MOVE = 20, FE_BLADE = 40, FE_PLANT = 20, FE_WATER = 10, FE_COLLECT = 10;

    /** Sem avisar as vizinhas: no escuro elas se soltariam e a colheita se espalharia. */
    private static final int QUIET = Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE;

    private int timer, row, step = 1, length;
    private Item missing = Items.AIR;

    public FarmStationBlockEntity(BlockPos pos, BlockState state) {
        super(ModBlockEntities.FARM_STATION.get(), pos, state, "farm_station", SLOTS, CAPACITY, 4_000);
    }

    /** Para onde o trilho se estende (a frente da estacao olha para quem a colocou). */
    public Direction forward() {
        return getBlockState().getValue(FarmStationBlock.FACING).getOpposite();
    }

    public int width() {
        return 3 + 2 * Math.min(2, items.getStackInSlot(BEAM).getCount());
    }

    private static boolean isHead(ItemStack s) {
        return s.is(ModItems.FARM_HEAD_BLADE.get()) || s.is(ModItems.FARM_HEAD_PLANTER.get())
                || s.is(ModItems.FARM_HEAD_SPRINKLER.get()) || s.is(ModItems.FARM_HEAD_COLLECTOR.get());
    }

    private static boolean isSeed(ItemStack s) {
        return s.getItem() instanceof BlockItem b && (b.getBlock() instanceof CropBlock || b.getBlock() instanceof NetherWartBlock);
    }

    private boolean has(Item head) {
        return items.getStackInSlot(HEAD_A).is(head) || items.getStackInSlot(HEAD_B).is(head);
    }

    @Override
    protected boolean validItem(int slot, ItemStack s) {
        if (slot == HEAD_A || slot == HEAD_B) return isHead(s);
        if (slot == BEAM) return s.is(ModItems.FARM_BEAM.get());
        if (slot < OUT) return isSeed(s);
        return true;
    }

    @Override
    protected int slotLimit(int slot) {
        return slot < BEAM ? 1 : slot == BEAM ? 2 : 64;
    }

    /** Automacao so abastece o silo e so tira a colheita. */
    @Override
    protected boolean canInsert(int slot) {
        return slot >= SEED && slot < OUT;
    }

    @Override
    protected boolean canExtract(int slot) {
        return slot >= OUT;
    }

    @Override
    public boolean accepts(UpgradeItem.Type t) {
        return t != UpgradeItem.Type.RANGE;
    }

    @Override
    protected List<Direction> ejectSides() {
        return List.of(getBlockState().getValue(FarmStationBlock.FACING));
    }

    @Override
    protected Item statusItem() {
        return missing;
    }

    @Override
    public boolean hasInfo() {
        return true;
    }

    @Override
    public int info(int i) {
        return i == 0 ? length : width();
    }

    private int countRails(ServerLevel level) {
        Direction f = forward();
        int n = 0;
        while (n < MAX_LENGTH) {
            BlockPos p = worldPosition.relative(f, n + 1);
            if (!level.isLoaded(p) || !level.getBlockState(p).is(ModBlocks.FARM_RAIL.get())) break;
            n++;
        }
        return n;
    }

    private boolean water(ServerLevel level) {
        for (Direction d : Direction.values()) {
            if (d != Direction.UP && level.getFluidState(worldPosition.relative(d)).is(FluidTags.WATER)) return true;
        }
        return false;
    }

    @Override
    protected Status work(ServerLevel level) {
        missing = Items.AIR;
        if ((level.getGameTime() + worldPosition.asLong()) % 20 == 0 || length == 0) length = countRails(level);
        if (length == 0) return Status.NO_TARGET;
        ItemStack a = items.getStackInSlot(HEAD_A), b = items.getStackInSlot(HEAD_B);
        if (a.isEmpty() && b.isEmpty()) return Status.NO_INPUT;
        if (has(ModItems.FARM_HEAD_SPRINKLER.get()) && !water(level)) {
            missing = Items.WATER_BUCKET;
            return Status.MISSING;
        }
        if (energy.getEnergyStored() < cost(FE_MOVE)) return Status.NO_POWER;
        if (++timer < interval(10)) return Status.WORKING;
        timer = 0;
        energy.consume(cost(FE_MOVE));
        if (row >= length) row = 0;
        Direction f = forward(), right = f.getClockWise();
        for (int c = 0; c < width(); c++) {
            BlockPos p = worldPosition.relative(f, row + 1).relative(right, c + 1);
            if (!level.isLoaded(p)) continue;
            act(level, p, c, a);
            act(level, p, c, b);
        }
        if (row + step >= length || row + step < 0) step = -step;              // vai e volta
        if (length > 1) row += step;
        row = Math.max(0, Math.min(length - 1, row));
        setChanged();
        return Status.WORKING;
    }

    private void act(ServerLevel level, BlockPos p, int column, ItemStack head) {
        if (head.is(ModItems.FARM_HEAD_BLADE.get())) cut(level, p);
        else if (head.is(ModItems.FARM_HEAD_PLANTER.get())) plant(level, p, column);
        else if (head.is(ModItems.FARM_HEAD_SPRINKLER.get())) sprinkle(level, p);
        else if (head.is(ModItems.FARM_HEAD_COLLECTOR.get())) gather(level, p);
    }

    /** Colhe o maduro e deixa a casa vazia: quem replanta e a Plantadora. */
    private void cut(ServerLevel level, BlockPos p) {
        if (energy.getEnergyStored() < cost(FE_BLADE)) return;
        BlockState st = level.getBlockState(p);
        if (MechanicalHarvesterBlockEntity.harvested(level, p, st) == null || !Protection.canBreak(level, p, st, owner())) return;
        energy.consume(cost(FE_BLADE));
        List<ItemStack> drops = Block.getDrops(st, level, p, null);
        level.setBlock(p, Blocks.AIR.defaultBlockState(), QUIET);
        level.playSound(null, p, SoundEvents.CROP_BREAK, SoundSource.BLOCKS, 0.3f, 1.1f);
        if (has(ModItems.FARM_HEAD_COLLECTOR.get())) for (ItemStack d : drops) keep(d);
        else for (ItemStack d : drops) Block.popResource(level, p, d);
        com.modtek.core.diary.Diary.near(level, worldPosition, "farm");
    }

    /** Semente do slot da fileira; vazio, a primeira que houver. */
    private void plant(ServerLevel level, BlockPos p, int column) {
        if (energy.getEnergyStored() < cost(FE_PLANT) || !level.getBlockState(p).isAir()) return;
        int slot = SEED + column % 7;
        if (items.getStackInSlot(slot).isEmpty()) {
            slot = -1;
            for (int s = SEED; s < OUT && slot < 0; s++) if (!items.getStackInSlot(s).isEmpty()) slot = s;
        }
        if (slot < 0 || !(items.getStackInSlot(slot).getItem() instanceof BlockItem b)) return;
        BlockState young = b.getBlock().defaultBlockState();
        if (!young.canSurvive(level, p) || !Protection.canBreak(level, p, level.getBlockState(p), owner())) return;
        energy.consume(cost(FE_PLANT));
        items.extractItem(slot, 1, false);
        level.setBlock(p, young, QUIET);
    }

    /** Molha a terra e da um tique extra de crescimento. */
    private void sprinkle(ServerLevel level, BlockPos p) {
        if (energy.getEnergyStored() < cost(FE_WATER)) return;
        BlockState soil = level.getBlockState(p.below());
        if (!(soil.getBlock() instanceof FarmBlock)) return;
        energy.consume(cost(FE_WATER));
        if (soil.getValue(FarmBlock.MOISTURE) < 7) level.setBlock(p.below(), soil.setValue(FarmBlock.MOISTURE, 7), Block.UPDATE_CLIENTS);
        BlockState st = level.getBlockState(p);
        if (st.getBlock() instanceof CropBlock) st.randomTick(level, p, level.random);
    }

    private void gather(ServerLevel level, BlockPos p) {
        if (energy.getEnergyStored() < cost(FE_COLLECT)) return;
        List<ItemEntity> near = level.getEntitiesOfClass(ItemEntity.class, new AABB(p));
        if (near.isEmpty()) return;
        energy.consume(cost(FE_COLLECT));
        for (ItemEntity e : near) {
            keep(e.getItem().copy());
            e.discard();
        }
    }

    /** Semente volta para o silo (onde ja ha da mesma); o resto vai para a saida. */
    private void keep(ItemStack drop) {
        ItemStack rest = drop.copy();
        for (int s = SEED; s < OUT && !rest.isEmpty(); s++) {
            if (ItemStack.isSameItemSameTags(items.getStackInSlot(s), rest)) rest = items.insertItem(s, rest, false);
        }
        for (int s = OUT; s < SLOTS && !rest.isEmpty(); s++) rest = items.insertItem(s, rest, false);
        produced(drop.getCount() - rest.getCount());
        if (!rest.isEmpty()) {
            List<ItemStack> left = new ArrayList<>();
            left.add(rest);
            collect(left);
        }
    }

    // ------------------------------------------------------------------ o carro, no cliente
    private int shownRow, lastRow, shownLength, shownWidth = 3, headA, headB;
    private long movedAt;

    @Override
    protected int visualHash() {
        int h = 31 * super.visualHash() + row;
        h = 31 * (31 * h + length) + width();
        return 31 * (31 * h + Item.getId(items.getStackInSlot(HEAD_A).getItem())) + Item.getId(items.getStackInSlot(HEAD_B).getItem());
    }

    @Override
    protected void writeVisual(CompoundTag t) {
        super.writeVisual(t);
        t.putInt("Row", row);
        t.putInt("Length", length);
        t.putInt("Width", width());
        t.putInt("HeadA", Item.getId(items.getStackInSlot(HEAD_A).getItem()));
        t.putInt("HeadB", Item.getId(items.getStackInSlot(HEAD_B).getItem()));
    }

    @Override
    protected void readVisual(CompoundTag t) {
        super.readVisual(t);
        int r = t.getInt("Row");
        if (r != shownRow && level != null) {
            lastRow = shownRow;
            movedAt = level.getGameTime();
        }
        shownRow = r;
        shownLength = t.getInt("Length");
        shownWidth = Math.max(3, t.getInt("Width"));
        headA = t.getInt("HeadA");
        headB = t.getInt("HeadB");
    }

    /** Fileira do carro, deslizando entre uma e outra. */
    public float carriage(float pt) {
        if (level == null) return shownRow;
        float k = Math.max(0f, Math.min(1f, (level.getGameTime() - movedAt + pt) / 8f));
        return lastRow + (shownRow - lastRow) * k;
    }

    public int shownLength() { return shownLength; }

    public int shownWidth() { return shownWidth; }

    public ItemStack shownHead(int i) { return new ItemStack(Item.byId(i == 0 ? headA : headB)); }

    @Override
    public AABB getRenderBoundingBox() {
        return new AABB(worldPosition).inflate(MAX_LENGTH + 2);
    }

    // ------------------------------------------------------------------ NBT
    @Override
    protected void saveAdditional(CompoundTag tag) {
        super.saveAdditional(tag);
        tag.putInt("Row", row);
        tag.putInt("Step", step);
    }

    @Override
    public void load(CompoundTag tag) {
        super.load(tag);
        row = Math.max(0, tag.getInt("Row"));
        step = tag.getInt("Step") < 0 ? -1 : 1;
    }
}
