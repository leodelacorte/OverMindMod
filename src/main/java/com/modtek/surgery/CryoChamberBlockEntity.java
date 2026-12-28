package com.modtek.surgery;

import javax.annotation.Nonnull;
import javax.annotation.Nullable;
import java.util.UUID;

import com.modtek.core.ModBlockEntities;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;

/**
 * Camara Criogenica: preserva o corpo humano original do jogador indefinidamente,
 * impedindo o limite de 15 minutos de decomposicao.
 */
public class CryoChamberBlockEntity extends BlockEntity {
    @Nullable
    private UUID storedOwner;
    private String storedName = "";
    private long lastTamperAlertTick = -200L;

    public CryoChamberBlockEntity(BlockPos pos, BlockState state) {
        super(ModBlockEntities.CRYO_CHAMBER.get(), pos, state);
    }

    public boolean hasBody() { return storedOwner != null; }
    @Nullable public UUID storedOwner() { return storedOwner; }
    public String storedName() { return storedName; }

    public boolean tryClaimTamperAlert(long gameTime) {
        if (gameTime - lastTamperAlertTick < 100L) return false;
        lastTamperAlertTick = gameTime;
        return true;
    }

    public void storeBody(UUID owner, String name) {
        this.storedOwner = owner;
        this.storedName = name == null ? "" : name;
        setChanged();
        if (level != null && !level.isClientSide) {
            level.sendBlockUpdated(worldPosition, getBlockState(), getBlockState(), 3);
        }
    }

    public void releaseBody() {
        this.storedOwner = null;
        this.storedName = "";
        setChanged();
        if (level != null && !level.isClientSide) {
            level.sendBlockUpdated(worldPosition, getBlockState(), getBlockState(), 3);
        }
    }

    /** A tampa aberta passa acima do bloco. */
    @Override
    public net.minecraft.world.phys.AABB getRenderBoundingBox() {
        return BodyBedBlock.area(getBlockState(), worldPosition).inflate(1);
    }

    @Override
    public CompoundTag getUpdateTag() {
        CompoundTag tag = super.getUpdateTag();
        saveAdditional(tag);
        return tag;
    }

    @Override
    public void handleUpdateTag(CompoundTag tag) {
        load(tag);
    }

    @Nullable
    @Override
    public net.minecraft.network.protocol.Packet<net.minecraft.network.protocol.game.ClientGamePacketListener> getUpdatePacket() {
        return net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket.create(this);
    }

    @Override
    protected void saveAdditional(@Nonnull CompoundTag tag) {
        super.saveAdditional(tag);
        if (storedOwner != null) tag.putUUID("Owner", storedOwner);
        tag.putString("OwnerName", storedName);
    }

    @Override
    public void load(@Nonnull CompoundTag tag) {
        super.load(tag);
        storedOwner = tag.hasUUID("Owner") ? tag.getUUID("Owner") : null;
        storedName = tag.getString("OwnerName");
    }
}
