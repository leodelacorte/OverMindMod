package com.modtek.core.transport;

import com.modtek.core.ModBlockEntities;
import com.modtek.core.machine.UpgradeItem;
import com.modtek.core.machine.UtilityMachine;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraftforge.items.ItemHandlerHelper;

import javax.annotation.Nullable;
import java.util.HashSet;
import java.util.Set;
import java.util.UUID;

/**
 * Plataforma de Transporte: liga-se a outra da mesma dimensao (chave inglesa). Jogador agachado em cima viaja;
 * o que entra nos 9 slots de cima sai nos 9 de baixo da outra. Custa FE pela distancia.
 */
public class TransportPadBlockEntity extends UtilityMachine {
    public static final int CAPACITY = 500_000, BASE_FE = 2_000, FE_PER_BLOCK = 10, SEND = 9;

    @Nullable
    private BlockPos link;
    /** Quem acabou de chegar: so viaja de novo depois de levantar ou sair de cima. */
    private final Set<UUID> arrived = new HashSet<>();

    public TransportPadBlockEntity(BlockPos pos, BlockState state) {
        super(ModBlockEntities.TRANSPORT_PAD.get(), pos, state, "transport_pad", SEND * 2, CAPACITY, 20_000);
    }

    @Nullable
    public BlockPos link() { return link; }

    public void setLink(@Nullable BlockPos other) {
        link = other == null ? null : other.immutable();
        setChanged();
    }

    private boolean linkedShown;

    /** Ligada a outra plataforma (vale no cliente). */
    public boolean linked() { return level != null && level.isClientSide ? linkedShown : link != null; }

    @Override protected int visualHash() { return super.visualHash() + (link != null ? 1_000_000 : 0); }

    @Override
    protected void writeVisual(CompoundTag t) {
        super.writeVisual(t);
        t.putBoolean("Linked", link != null);
    }

    @Override
    protected void readVisual(CompoundTag t) {
        super.readVisual(t);
        linkedShown = t.getBoolean("Linked");
    }

    public int travelCost() {
        return link == null ? 0 : BASE_FE + (int) Math.min(100_000, Math.sqrt(link.distSqr(worldPosition))) * FE_PER_BLOCK;
    }

    @Override protected boolean canInsert(int slot) { return slot < SEND; }
    @Override protected boolean canExtract(int slot) { return slot >= SEND; }
    @Override public boolean accepts(UpgradeItem.Type t) { return false; }

    @Override
    protected Status work(ServerLevel level) {
        AABB above = new AABB(worldPosition.above());
        var players = level.getEntitiesOfClass(Player.class, above, p -> !p.isSpectator());
        arrived.removeIf(id -> players.stream().noneMatch(p -> p.getUUID().equals(id) && p.isShiftKeyDown()));
        if (link == null) return Status.NO_TARGET;
        var waiting = players.stream().filter(p -> p.isShiftKeyDown() && !arrived.contains(p.getUUID())).findFirst();
        boolean cargo = false;
        for (int i = 0; i < SEND; i++) cargo |= !items.getStackInSlot(i).isEmpty();
        boolean cargoTick = cargo && level.getGameTime() % 20 == 0;
        if (waiting.isEmpty() && !cargoTick) return Status.IDLE;
        level.getChunkAt(link);                                     // carrega o destino
        if (!(level.getBlockEntity(link) instanceof TransportPadBlockEntity other)) {
            setLink(null);
            return Status.NO_TARGET;
        }
        int cost = travelCost();
        if (waiting.isPresent()) {
            if (!level.getBlockState(link.above()).getCollisionShape(level, link.above()).isEmpty()
                    || !level.getBlockState(link.above(2)).getCollisionShape(level, link.above(2)).isEmpty()) return Status.BLOCKED;
            if (!energy.consume(cost)) return Status.NO_POWER;
            Player p = waiting.get();
            other.arrived.add(p.getUUID());
            p.teleportTo(link.getX() + 0.5, link.getY() + 0.25, link.getZ() + 0.5);
            level.playSound(null, link, SoundEvents.ENDERMAN_TELEPORT, SoundSource.BLOCKS, 0.6f, 1.4f);
        }
        if (cargoTick) {
            for (int i = 0; i < SEND; i++) {
                ItemStack stack = items.getStackInSlot(i);
                if (stack.isEmpty()) continue;
                ItemStack rest = stack.copy();
                for (int s = SEND; s < SEND * 2 && !rest.isEmpty(); s++) rest = other.items.insertItem(s, rest, false);
                if (rest.getCount() == stack.getCount()) continue;                 // destino cheio
                if (!energy.consume(cost)) return Status.NO_POWER;
                items.setStackInSlot(i, rest);
                return Status.WORKING;                                             // uma pilha por viagem
            }
            return Status.FULL;
        }
        return Status.WORKING;
    }

    @Override
    protected void saveAdditional(CompoundTag tag) {
        super.saveAdditional(tag);
        if (link != null) tag.putLong("Link", link.asLong());
    }

    @Override
    public void load(CompoundTag tag) {
        super.load(tag);
        link = tag.contains("Link") ? BlockPos.of(tag.getLong("Link")) : null;
    }
}
