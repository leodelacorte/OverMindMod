package com.modtek.powers.photonic;

import com.modtek.core.ModBlockEntities;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientGamePacketListener;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.util.Mth;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LightLayer;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;

import javax.annotation.Nullable;

/**
 * Fotons por segundo = luz do ceu x (1 de dia / 0,1 a noite) x 4 + luz de blocos em volta x 2 (ate ~90/s).
 * O cristal gira mais rapido quanto mais luz capta.
 */
public class PhotonPrismBlockEntity extends BlockEntity {
    public static final int CAPACITY = 20_000;
    private int photons, rate;
    private float angle, prevAngle;

    public PhotonPrismBlockEntity(BlockPos pos, BlockState state) {
        super(ModBlockEntities.PHOTON_PRISM.get(), pos, state);
    }

    public int photons() { return photons; }
    public int rate() { return rate; }

    /** Tira ate {@code n} fotons; devolve quanto tirou. */
    public int draw(int n) {
        int got = Math.min(n, photons);
        photons -= got;
        if (got > 0) setChanged();
        return got;
    }

    void serverTick(Level level) {
        if (level.getGameTime() % 20 != 0) return;
        float sky = level.getBrightness(LightLayer.SKY, worldPosition.above()) * (level.isDay() && !level.isRaining() ? 1f : 0.1f);
        int block = 0;
        for (Direction d : Direction.values()) block = Math.max(block, level.getBrightness(LightLayer.BLOCK, worldPosition.relative(d)));
        int r = Math.round(sky * 4 + block * 2);
        photons = Math.min(CAPACITY, photons + r);
        if (r > 0) com.modtek.core.diary.Diary.near(level, worldPosition, "prism");
        if (r != rate) {
            rate = r;
            level.sendBlockUpdated(worldPosition, getBlockState(), getBlockState(), Block.UPDATE_CLIENTS);
        }
        setChanged();
    }

    void clientTick() {
        prevAngle = angle;
        angle = (angle + 1f + rate * 0.12f) % 360f;
        com.modtek.core.client.MachineSounds.tick(this, "photon_prism", worldPosition, Math.min(1f, rate / 90f), 0.4f, 0.8f, 1.2f);
    }

    public float angle(float pt) {
        float a = prevAngle, b = angle;
        if (b < a) b += 360f;
        return Mth.lerp(pt, a, b);
    }

    @Override
    protected void saveAdditional(CompoundTag tag) {
        super.saveAdditional(tag);
        tag.putInt("Photons", photons);
        tag.putInt("Rate", rate);
    }

    @Override
    public void load(CompoundTag tag) {
        super.load(tag);
        photons = tag.getInt("Photons");
        rate = tag.getInt("Rate");
    }

    @Override
    public CompoundTag getUpdateTag() {
        CompoundTag t = super.getUpdateTag();
        t.putInt("Rate", rate);
        return t;
    }

    @Nullable
    @Override
    public Packet<ClientGamePacketListener> getUpdatePacket() {
        return ClientboundBlockEntityDataPacket.create(this);
    }
}
