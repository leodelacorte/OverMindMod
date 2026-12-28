package com.modtek.simulation;

import com.modtek.core.ModBlockEntities;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientGamePacketListener;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;

import javax.annotation.Nullable;

/**
 * Projetor Holografico: guarda qual simulacao projetar e a rotacao (0..3 = 0/90/180/270 graus).
 * O canto (0,0,0) da estrutura fica em cima do projetor (y + 1), girado pela rotacao; o
 * {@code HoloProjectorRenderer} (cliente) desenha os blocos que faltam (ciano) e os errados (vermelho).
 */
public class HoloProjectorBlockEntity extends BlockEntity implements SimTarget {
    private String simId = "";
    private int rotation;
    private final AutoBuilder builder = new AutoBuilder(this);

    public HoloProjectorBlockEntity(BlockPos pos, BlockState state) {
        super(ModBlockEntities.HOLO_PROJECTOR.get(), pos, state);
    }

    public String simId() {
        return simId;
    }

    /** Construcao automatica da simulacao projetada (Fase 6). */
    public AutoBuilder builder() {
        return builder;
    }

    /** Botao "Construir": comeca, pausa ou retoma a obra. */
    public void toggleBuild(net.minecraft.server.level.ServerPlayer player) {
        if (simId.isEmpty()) return;
        if (!builder.active()) builder.start(player);
        else if (builder.status() == AutoBuilder.Status.PAUSED) builder.resume();
        else builder.pause();
    }

    void sync() {
        setChanged();
        if (level != null && !level.isClientSide) level.sendBlockUpdated(worldPosition, getBlockState(), getBlockState(), Block.UPDATE_CLIENTS);
    }

    public int rotation() {
        return rotation;
    }

    @Override
    public void select(String id, int rot) {
        builder.cancel();                                  // trocar/girar/desligar encerra a obra
        simId = id == null ? "" : id;
        rotation = Math.floorMod(rot, 4);
        setChanged();
        if (level != null) {
            level.setBlock(worldPosition, getBlockState().setValue(HoloProjectorBlock.ACTIVE, !simId.isEmpty()), Block.UPDATE_ALL);
            level.sendBlockUpdated(worldPosition, getBlockState(), getBlockState(), Block.UPDATE_CLIENTS);
        }
    }

    /** Posicao no mundo do bloco (x, y, z) da estrutura, com a rotacao. */
    public BlockPos worldOf(BlockPos local) {
        int x = local.getX(), z = local.getZ();
        int rx = switch (rotation) { case 1 -> -z; case 2 -> -x; case 3 -> z; default -> x; };
        int rz = switch (rotation) { case 1 -> x; case 2 -> -z; case 3 -> -x; default -> z; };
        return worldPosition.offset(rx, local.getY() + 1, rz);
    }

    @Override
    protected void saveAdditional(CompoundTag tag) {
        super.saveAdditional(tag);
        tag.putString("Sim", simId);
        tag.putInt("Rot", rotation);
        tag.put("Build", builder.save());
    }

    @Override
    public void load(CompoundTag tag) {
        super.load(tag);
        simId = tag.getString("Sim");
        rotation = tag.getInt("Rot");
        builder.load(tag.getCompound("Build"));
    }

    @Override
    public CompoundTag getUpdateTag() {
        CompoundTag t = super.getUpdateTag();
        saveAdditional(t);
        return t;
    }

    @Nullable
    @Override
    public Packet<ClientGamePacketListener> getUpdatePacket() {
        return ClientboundBlockEntityDataPacket.create(this);
    }

    @Override
    public AABB getRenderBoundingBox() {
        return INFINITE_EXTENT_AABB;
    }
}
