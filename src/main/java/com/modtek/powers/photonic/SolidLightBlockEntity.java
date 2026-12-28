package com.modtek.powers.photonic;

import com.modtek.core.ModBlockEntities;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;

/** Prazo da Luz Solida (tick do mundo em que ela some). */
public class SolidLightBlockEntity extends BlockEntity {
    long expireAt;
    /** Agua ou lava que estava aqui: volta quando a luz some. */
    BlockState under = net.minecraft.world.level.block.Blocks.AIR.defaultBlockState();

    public SolidLightBlockEntity(BlockPos pos, BlockState state) {
        super(ModBlockEntities.SOLID_LIGHT.get(), pos, state);
    }

    @Override
    protected void saveAdditional(CompoundTag tag) {
        super.saveAdditional(tag);
        tag.putLong("Expire", expireAt);
        if (!under.isAir()) tag.put("Under", net.minecraft.nbt.NbtUtils.writeBlockState(under));
    }

    @Override
    public void load(CompoundTag tag) {
        super.load(tag);
        expireAt = tag.getLong("Expire");
        under = tag.contains("Under") ? net.minecraft.nbt.NbtUtils.readBlockState(
                net.minecraft.core.registries.BuiltInRegistries.BLOCK.asLookup(), tag.getCompound("Under"))
                : net.minecraft.world.level.block.Blocks.AIR.defaultBlockState();
    }

    // ------------------------------------------------------------------ lista nova, area 4: aparecer e se desfazer
    @Override
    public void onLoad() {
        super.onLoad();
        burst(true);
    }

    @Override
    public void setRemoved() {
        burst(false);
        super.setRemoved();
    }

    private void burst(boolean appear) {
        if (level != null && level.isClientSide)                              // classe so do cliente: chamada isolada
            com.modtek.powers.client.SolidLightFx.burst(level, worldPosition, appear);
    }
}
