package com.modtek.hardware;

import java.util.ArrayList;
import java.util.List;

import com.modtek.ai.bench.BenchQuality;
import com.modtek.core.ModBlockEntities;
import com.modtek.core.energy.MachineEnergyStorage;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientGamePacketListener;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraftforge.common.capabilities.Capability;
import net.minecraftforge.common.capabilities.ForgeCapabilities;
import net.minecraftforge.common.util.LazyOptional;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

/** As regras da Bancada de Hardware: materiais, energia, ordem das etapas e nota. Fechar a tela guarda tudo. */
public class HwBenchBlockEntity extends BlockEntity {
    public static final int START = 0, DONE = 1, SCRAP = 2, FE = 1_000, CAPACITY = 20_000, LEAST = 20;
    public static final double REACH = 8;

    private final MachineEnergyStorage energy = new MachineEnergyStorage(CAPACITY, 1_000, this::setChanged);
    private final LazyOptional<MachineEnergyStorage> cap = LazyOptional.of(() -> energy);
    @Nullable
    private HwProject project;
    private int step, total, lastQuality, made;
    private long since;
    private final List<ItemStack> used = new ArrayList<>();

    public HwBenchBlockEntity(BlockPos pos, BlockState s) { super(ModBlockEntities.HW_BENCH.get(), pos, s); }

    @Nullable
    public HwProject project() { return project; }
    public int index() { return step; }
    public int stored() { return energy.getEnergyStored(); }
    public int lastQuality() { return lastQuality; }
    /** Sobe a cada peca pronta, para a tela saber que acabou. */
    public int made() { return made; }

    public void charge(int fe) { energy.receiveEnergy(fe, false); }

    @Nullable
    public HwStep step() { return project == null || step >= project.steps.length ? null : project.steps[step]; }

    /** A mochila cobre a receita inteira? Devolve quanto tirar de cada casa, ou null. */
    @Nullable
    private static int[] pick(Player p, List<Ingredient> needs) {
        var inv = p.getInventory().items;
        int[] take = new int[inv.size()];
        next:
        for (Ingredient in : needs) {
            for (int i = 0; i < inv.size(); i++)
                if (inv.get(i).getCount() > take[i] && in.test(inv.get(i))) {
                    take[i]++;
                    continue next;
                }
            return null;
        }
        return take;
    }

    public boolean ready(Player p, HwProject pr) {
        List<Ingredient> needs = pr.needs(p.level());
        return energy.getEnergyStored() >= FE && !needs.isEmpty() && (p.getAbilities().instabuild || pick(p, needs) != null);
    }

    public void handle(Player p, int op, int arg) {
        if (level == null || !p.isAlive() || p.distanceToSqr(worldPosition.getX() + .5, worldPosition.getY() + .5, worldPosition.getZ() + .5) > REACH * REACH) return;
        if (op == START) start(p, arg);
        else if (op == DONE) done(p, arg);
        else if (op == SCRAP && project != null) {
            refund().forEach(s -> give(p, s));
            project = null;
            step = 0;
        }
        sync();
    }

    private void start(Player p, int arg) {
        if (project != null || arg < 0 || arg >= HwProject.values().length) return;
        HwProject want = HwProject.values()[arg];
        if (!ready(p, want)) return;
        used.clear();
        if (!p.getAbilities().instabuild) {
            int[] take = pick(p, want.needs(level));
            var inv = p.getInventory().items;
            for (int i = 0; i < take.length; i++) if (take[i] > 0) used.add(inv.get(i).split(take[i]));
        }
        energy.consume(FE);
        project = want;
        step = total = 0;
        since = level.getGameTime();
    }

    private void done(Player p, int score) {
        if (project == null || level.getGameTime() - since < LEAST) return;
        total += Math.max(0, Math.min(100, score));
        since = level.getGameTime();
        if (++step < project.steps.length) {
            level.playSound(null, worldPosition, SoundEvents.EXPERIENCE_ORB_PICKUP, SoundSource.BLOCKS, .5f, 1.2f);
            return;
        }
        lastQuality = BenchQuality.grade(total / step);
        give(p, project.result());
        // trabalho perfeito aproveita metade do material
        if (lastQuality == 3) used.forEach(s -> {
            if (s.getCount() > 1) give(p, s.copyWithCount(s.getCount() / 2));
        });
        if (lastQuality == 3 && used.stream().noneMatch(s -> s.getCount() > 1) && !used.isEmpty()) give(p, used.get(0).copyWithCount(1));
        level.playSound(null, worldPosition, SoundEvents.PLAYER_LEVELUP, SoundSource.BLOCKS, .6f, lastQuality == 3 ? 1.4f : 1f);
        p.displayClientMessage(Component.translatable("message.modtek.hw.done", project.result().getHoverName(), BenchQuality.name(lastQuality)), true);
        used.clear();
        project = null;
        step = 0;
        made++;
    }

    /** O que ja foi gasto na peca que esta na mesa. */
    public List<ItemStack> refund() {
        List<ItemStack> out = new ArrayList<>(used);
        used.clear();
        return out;
    }

    private static void give(Player p, ItemStack s) { if (!s.isEmpty() && !p.getInventory().add(s)) p.drop(s, false); }

    private void sync() {
        setChanged();
        if (level != null && !level.isClientSide) level.sendBlockUpdated(worldPosition, getBlockState(), getBlockState(), Block.UPDATE_CLIENTS);
    }

    @Override
    protected void saveAdditional(CompoundTag t) {
        super.saveAdditional(t);
        t.putInt("Energy", energy.getEnergyStored());
        t.putInt("Last", lastQuality);
        t.putInt("Made", made);
        if (project == null) return;
        t.putString("Project", project.name());
        t.putInt("Step", step);
        t.putInt("Total", total);
        ListTag l = new ListTag();
        used.forEach(s -> l.add(s.save(new CompoundTag())));
        t.put("Used", l);
    }

    @Override
    public void load(CompoundTag t) {
        super.load(t);
        energy.setStored(t.getInt("Energy"));
        lastQuality = t.getInt("Last");
        made = t.getInt("Made");
        project = null;
        for (HwProject p : HwProject.values()) if (p.name().equals(t.getString("Project"))) project = p;
        step = project == null ? 0 : Math.max(0, Math.min(project.steps.length - 1, t.getInt("Step")));
        total = t.getInt("Total");
        used.clear();
        for (Tag s : t.getList("Used", Tag.TAG_COMPOUND)) used.add(ItemStack.of((CompoundTag) s));
    }

    /** A cena em cima da mesa passa da casa mestra. */
    @Override
    public net.minecraft.world.phys.AABB getRenderBoundingBox() { return new net.minecraft.world.phys.AABB(worldPosition).inflate(2); }

    @Override
    public CompoundTag getUpdateTag() { return saveWithoutMetadata(); }

    @Override
    public Packet<ClientGamePacketListener> getUpdatePacket() { return ClientboundBlockEntityDataPacket.create(this); }

    @Override
    public @NotNull <T> LazyOptional<T> getCapability(@NotNull Capability<T> c, @Nullable Direction side) {
        return c == ForgeCapabilities.ENERGY ? cap.cast() : super.getCapability(c, side);
    }

    @Override
    public void invalidateCaps() {
        super.invalidateCaps();
        cap.invalidate();
    }
}
