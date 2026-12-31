package com.modtek.automation;

import java.util.ArrayList;
import java.util.List;

import com.modtek.core.ModBlockEntities;
import com.modtek.core.ModBlocks;
import com.modtek.core.ModRecipes;
import com.modtek.core.machine.UpgradeItem;
import com.modtek.core.machine.UtilityMachine;
import com.modtek.machines.shaping.ShapingRecipe;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.item.crafting.SmeltingRecipe;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;

/**
 * As tres maquinas grandes (Prensa, Triturador e Alto-forno): o controlador no meio da frente, carcacas em volta da
 * base 3x3 e nos quatro cantos de cima, meio aberto para ver trabalhar. Faz ate 16 pecas de cada vez.
 */
public class MegaMachineBlockEntity extends UtilityMachine {
    public enum Kind { PRESS, CRUSHER, FURNACE }

    public static final int IN = 0, OUT = 9, SLOTS = 18, BATCH = 16;
    public static final int CAPACITY = 256_000, CYCLE = 120;

    /** O que sai de uma peca: quanto gasta, o produto e o subproduto. */
    private record Job(int count, ItemStack result, ItemStack byproduct, float chance) {}

    private int timer;
    private boolean formed, checked;
    private int shownInput;

    public MegaMachineBlockEntity(BlockPos pos, BlockState state) {
        super(ModBlockEntities.MEGA_MACHINE.get(), pos, state, BuiltInRegistries.BLOCK.getKey(state.getBlock()).getPath(),
                SLOTS, CAPACITY, 16_000);
    }

    public Kind kind() {
        BlockState s = getBlockState();
        return s.is(ModBlocks.MEGA_PRESS.get()) ? Kind.PRESS : s.is(ModBlocks.MEGA_CRUSHER.get()) ? Kind.CRUSHER : Kind.FURNACE;
    }

    /** Cerca de 40% do que a maquina pequena gasta por peca (Martelo: 48 FE/t por 2 a 5 s). */
    private int fePerItem() {
        return switch (kind()) {
            case PRESS -> 2_000;
            case CRUSHER -> 1_000;
            case FURNACE -> 400;
        };
    }

    /** Para dentro da estrutura (a frente do controlador olha para fora). */
    public Direction inward() {
        return getBlockState().getValue(MegaMachineBlock.FACING).getOpposite();
    }

    /** As 12 posicoes das carcacas. */
    public static List<BlockPos> casings(BlockPos controller, Direction inward) {
        Direction right = inward.getClockWise();
        List<BlockPos> out = new ArrayList<>(12);
        for (int depth = 0; depth < 3; depth++) {
            for (int side = -1; side <= 1; side++) {
                if (depth != 0 || side != 0) out.add(controller.relative(inward, depth).relative(right, side));
                if (depth != 1 && side != 0) out.add(controller.relative(inward, depth).relative(right, side).above());
            }
        }
        return out;
    }

    private boolean check(ServerLevel level) {
        for (BlockPos p : casings(worldPosition, inward())) {
            if (!level.isLoaded(p) || !level.getBlockState(p).is(ModBlocks.INDUSTRIAL_CASING.get())) return false;
        }
        return true;
    }

    public boolean formed() { return formed; }

    /** Esconde as carcacas da estrutura fechada (o renderer desenha a maquina inteira no lugar) ou mostra de volta. */
    void dress(ServerLevel level, boolean on) {
        for (BlockPos p : casings(worldPosition, inward())) {
            if (!level.isLoaded(p)) continue;
            BlockState s = level.getBlockState(p);
            if (s.is(ModBlocks.INDUSTRIAL_CASING.get()) && s.getValue(IndustrialCasingBlock.FORMED) != on)
                level.setBlock(p, s.setValue(IndustrialCasingBlock.FORMED, on), 2);
        }
    }

    private Job job(Level level, ItemStack in) {
        if (in.isEmpty()) return null;
        if (kind() == Kind.FURNACE) {
            SmeltingRecipe r = level.getRecipeManager().getRecipeFor(RecipeType.SMELTING, new SimpleContainer(in), level).orElse(null);
            return r == null ? null : new Job(1, r.getResultItem(level.registryAccess()), ItemStack.EMPTY, 0f);
        }
        for (ShapingRecipe r : level.getRecipeManager().getAllRecipesFor(ModRecipes.HAMMER_TYPE.get())) {
            boolean plate = BuiltInRegistries.ITEM.getKey(r.result().getItem()).getPath().endsWith("_plate");
            if (plate == (kind() == Kind.PRESS) && r.matches(in, "crush")) return new Job(r.count(), r.result(), r.byproduct(), r.chance());
        }
        return null;
    }

    @Override
    protected boolean validItem(int slot, ItemStack s) {
        return slot >= OUT || level != null && job(level, s.copyWithCount(64)) != null;
    }

    /** Automacao so poe o que esta maquina sabe fazer, para nada entupir a entrada. */
    @Override
    protected boolean canInsert(int slot) {
        return slot < OUT;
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
        return List.of(Direction.DOWN);
    }

    private boolean fits(ItemStack add, int count) {
        int room = 0;
        for (int s = OUT; s < SLOTS; s++) {
            ItemStack cur = items.getStackInSlot(s);
            if (cur.isEmpty()) room += add.getMaxStackSize();
            else if (ItemStack.isSameItemSameTags(cur, add)) room += cur.getMaxStackSize() - cur.getCount();
        }
        return room >= count;
    }

    private ItemStack store(ItemStack add) {
        ItemStack rest = add;
        for (int s = OUT; s < SLOTS && !rest.isEmpty(); s++) rest = items.insertItem(s, rest, false);
        return rest;
    }

    @Override
    protected Status work(ServerLevel level) {
        if ((level.getGameTime() + worldPosition.asLong()) % 20 == 0 || !formed) {
            boolean now = check(level);
            if (now || formed || !checked) dress(level, now);
            formed = now;
            checked = true;
        }
        if (!formed) return Status.NO_STRUCTURE;
        int slot = -1;
        Job job = null;
        for (int s = IN; s < OUT && job == null; s++) {
            job = job(level, items.getStackInSlot(s));
            if (job != null) slot = s;
        }
        if (job == null) {
            timer = 0;
            shownInput = 0;
            return Status.IDLE;
        }
        shownInput = Item.getId(items.getStackInSlot(slot).getItem());
        if (!fits(job.result(), job.result().getCount())) return Status.FULL;
        if (energy.getEnergyStored() < cost(fePerItem())) return Status.NO_POWER;
        if (++timer < interval(CYCLE)) return Status.WORKING;
        timer = 0;
        int done = 0, made = 0;
        while (done < BATCH && items.getStackInSlot(slot).getCount() >= job.count() && energy.getEnergyStored() >= cost(fePerItem())
                && fits(job.result(), job.result().getCount())) {
            energy.consume(cost(fePerItem()));
            items.extractItem(slot, job.count(), false);
            store(job.result().copy());
            made += job.result().getCount();
            if (!job.byproduct().isEmpty() && level.random.nextFloat() < job.chance()) {
                ItemStack rest = store(job.byproduct().copy());
                if (!rest.isEmpty()) drop(rest);
            }
            done++;
        }
        produced(made);
        SoundEvent sound = kind() == Kind.PRESS ? SoundEvents.ANVIL_LAND : kind() == Kind.CRUSHER ? SoundEvents.GRINDSTONE_USE : SoundEvents.FIRECHARGE_USE;
        if (made > 0) level.playSound(null, worldPosition, sound, SoundSource.BLOCKS, 0.4f, 0.8f);
        return Status.WORKING;
    }

    @Override
    protected int visualHash() {
        return 31 * (31 * super.visualHash() + shownInput) + (formed ? 1 : 0);
    }

    @Override
    protected void writeVisual(CompoundTag t) {
        super.writeVisual(t);
        t.putInt("Input", shownInput);
        t.putBoolean("Formed", formed);
    }

    @Override
    protected void readVisual(CompoundTag t) {
        super.readVisual(t);
        shownInput = t.getInt("Input");
        formed = t.getBoolean("Formed");
    }

    /** Faiscas na prensa, poeira no triturador, chama e fumaca no alto-forno. */
    @Override
    protected void particles(Level level, net.minecraft.util.RandomSource r) {
        if (!formed) return;
        Direction in = inward();
        double x = worldPosition.getX() + 0.5 + in.getStepX(), y = worldPosition.getY(), z = worldPosition.getZ() + 0.5 + in.getStepZ();
        double dx = r.nextDouble() - 0.5, dz = r.nextDouble() - 0.5;
        switch (kind()) {
            case PRESS -> {
                if (Math.abs(Math.sin(angle(1f) * 0.05f)) > 0.93) level.addParticle(net.minecraft.core.particles.ParticleTypes.CRIT,
                        x + dx, y + 1.4, z + dz, dx, 0.15, dz);
            }
            case CRUSHER -> {
                if (shownInput != 0) level.addParticle(new net.minecraft.core.particles.ItemParticleOption(
                        net.minecraft.core.particles.ParticleTypes.ITEM, shownInput()), x + dx * 0.4, y + 2.1, z + dz * 0.4, dx * 0.1, 0.08, dz * 0.1);
            }
            case FURNACE -> {
                if (r.nextInt(3) == 0) level.addParticle(net.minecraft.core.particles.ParticleTypes.FLAME, x + dx * 0.6, y + 4.1, z + dz * 0.6, 0, 0.02, 0);
                if (r.nextInt(4) == 0) level.addParticle(net.minecraft.core.particles.ParticleTypes.LARGE_SMOKE, x + dx * 0.5, y + 4.3, z + dz * 0.5, 0, 0.04, 0);
            }
        }
    }

    public ItemStack shownInput() { return new ItemStack(Item.byId(shownInput)); }

    @Override
    public AABB getRenderBoundingBox() {
        return new AABB(worldPosition).inflate(3).expandTowards(0, 4, 0);
    }
}
