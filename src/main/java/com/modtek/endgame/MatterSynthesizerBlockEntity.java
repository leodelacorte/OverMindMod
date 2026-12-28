package com.modtek.endgame;

import com.modtek.core.ModBlockEntities;
import com.modtek.core.ModConfig;
import com.modtek.core.ModItems;
import com.modtek.core.ModParticles;
import com.modtek.core.machine.UpgradeItem;
import com.modtek.core.machine.UtilityMachine;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.state.BlockState;

import java.util.List;

/**
 * Sintetizador de Materia: 500.000 FE/t por 5 s + 1 Isotopo Exotico = uma copia do item molde. O molde e um item de
 * verdade, colocado pelo jogador e devolvido ao tirar; automacao so poe isotopo e so tira copia.
 */
public class MatterSynthesizerBlockEntity extends UtilityMachine {
    public static final int CAPACITY = 50_000_000;
    public static final int FE_PER_TICK = 500_000;
    public static final int CYCLE_TICKS = 100;
    public static final int TEMPLATE = 0, CATALYST = 1, OUTPUT = 2;

    private int progress = 0;

    public MatterSynthesizerBlockEntity(BlockPos pos, BlockState state) {
        super(ModBlockEntities.MATTER_SYNTHESIZER.get(), pos, state, "matter_synthesizer", 3, CAPACITY, 4_000_000);
    }

    public static final net.minecraft.tags.TagKey<net.minecraft.world.item.Item> REPLICABLE_TAG =
            net.minecraft.tags.ItemTags.create(com.modtek.ModTek.id("replicable"));

    public static boolean isReplicable(ItemStack s) {
        if (s.isEmpty() || s.hasTag()) return false;
        if (s.is(REPLICABLE_TAG)) return true;
        return s.is(Items.DIAMOND) || s.is(Items.EMERALD) || s.is(Items.NETHERITE_SCRAP)
                || s.is(Items.GOLD_INGOT) || s.is(Items.QUARTZ) || s.is(Items.AMETHYST_SHARD)
                || s.is(ModItems.TITANIUM_INGOT.get()) || s.is(ModItems.PRECIPITATED_CRYSTAL.get())
                || s.is(ModItems.SILICON.get());
    }

    @Override
    protected boolean validItem(int slot, ItemStack s) {
        return slot == TEMPLATE ? isReplicable(s) : slot == CATALYST && s.is(ModItems.EXOTIC_ISOTOPE.get());
    }

    @Override
    protected int slotLimit(int slot) {
        return slot == TEMPLATE ? 1 : 64;
    }

    @Override
    protected boolean canInsert(int slot) {
        return slot == CATALYST;
    }

    @Override
    protected boolean canExtract(int slot) {
        return slot == OUTPUT;
    }

    @Override
    public boolean accepts(UpgradeItem.Type t) {
        return t != UpgradeItem.Type.RANGE;
    }

    @Override
    protected List<Direction> ejectSides() {
        return List.of(Direction.values());
    }

    @Override
    public boolean hasInfo() {
        return true;
    }

    @Override
    public int info(int i) {
        return Math.min(100, progress * 100 / Math.max(1, interval(CYCLE_TICKS)));
    }

    private ItemStack shown = ItemStack.EMPTY;

    /** Molde que aparece flutuando na camara (cliente). */
    public ItemStack shownTemplate() {
        return shown;
    }

    @Override
    protected int visualHash() {
        return super.visualHash() * 31 + net.minecraft.world.item.Item.getId(items.getStackInSlot(TEMPLATE).getItem());
    }

    @Override
    protected void writeVisual(CompoundTag t) {
        super.writeVisual(t);
        t.put("Mold", items.getStackInSlot(TEMPLATE).save(new CompoundTag()));
    }

    @Override
    protected void readVisual(CompoundTag t) {
        super.readVisual(t);
        shown = ItemStack.of(t.getCompound("Mold"));
    }

    @Override
    protected void particles(net.minecraft.world.level.Level level, net.minecraft.util.RandomSource r) {
        if (r.nextInt(4) == 0) level.addParticle(ModParticles.HOLO_SHARD.get(), worldPosition.getX() + .5 + (r.nextDouble() - .5) * .4,
                worldPosition.getY() + .35 + r.nextDouble() * .3, worldPosition.getZ() + .5 + (r.nextDouble() - .5) * .4, 0, .01, 0);
    }

    @Override
    protected Status work(ServerLevel level) {
        if (!ModConfig.SYNTHESIZER_ENABLED.get()) return Status.DISABLED;
        ItemStack mold = items.getStackInSlot(TEMPLATE), out = items.getStackInSlot(OUTPUT);
        if (mold.isEmpty()) return Status.NO_TEMPLATE;
        if (items.getStackInSlot(CATALYST).isEmpty()) return Status.NO_INPUT;
        if (!out.isEmpty() && (!ItemStack.isSameItemSameTags(out, mold) || out.getCount() >= out.getMaxStackSize())) return Status.FULL;
        if (!energy.consume(cost(FE_PER_TICK))) return Status.NO_POWER;
        if (++progress % 20 == 0) {
            level.sendParticles(ModParticles.DATA_PIXEL.get(), worldPosition.getX() + 0.5, worldPosition.getY() + 1.15, worldPosition.getZ() + 0.5, 4, 0.2, 0.2, 0.2, 0.02);
        }
        if (progress >= interval(CYCLE_TICKS)) {
            progress = 0;
            items.extractItem(CATALYST, 1, false);
            items.setStackInSlot(OUTPUT, mold.copyWithCount(out.getCount() + 1));
            com.modtek.core.ModSounds.play(level, worldPosition, "matter_synthesizer.done", 0.6f, 1f);
        }
        return Status.WORKING;
    }

    @Override
    protected void saveAdditional(CompoundTag tag) {
        super.saveAdditional(tag);
        tag.putInt("Progress", progress);
    }

    @Override
    public void load(CompoundTag tag) {
        super.load(tag);
        progress = tag.getInt("Progress");
    }
}
