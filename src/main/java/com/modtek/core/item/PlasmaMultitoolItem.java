package com.modtek.core.item;

import java.util.List;
import javax.annotation.Nonnull;
import javax.annotation.Nullable;

import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraftforge.common.capabilities.Capability;
import net.minecraftforge.common.capabilities.ForgeCapabilities;
import net.minecraftforge.common.capabilities.ICapabilityProvider;
import net.minecraftforge.common.util.LazyOptional;
import net.minecraftforge.energy.IEnergyStorage;

/**
 * Multi-Ferramenta de Plasma (1 MFE):
 * - Funciona como Picareta + Machado + Pa de alta velocidade usando FE.
 * - Agachar + Clique direito no ar alterna modo 1x1 / 3x3!
 */
public class PlasmaMultitoolItem extends Item {
    public static final int CAPACITY = 1_000_000;
    public static final int FE_PER_BLOCK = 1_000;

    public PlasmaMultitoolItem() {
        super(new Properties().stacksTo(1));
    }

    public static int getEnergy(ItemStack s) {
        CompoundTag t = s.getTag();
        return t == null ? CAPACITY : (t.contains("Energy") ? t.getInt("Energy") : CAPACITY);
    }

    public static void setEnergy(ItemStack s, int fe) {
        s.getOrCreateTag().putInt("Energy", Math.max(0, Math.min(CAPACITY, fe)));
    }

    public static boolean isAreaMode(ItemStack s) {
        CompoundTag t = s.getTag();
        return t != null && t.getBoolean("Area3x3");
    }

    @Override
    public float getDestroySpeed(ItemStack stack, BlockState state) {
        return getEnergy(stack) >= FE_PER_BLOCK ? 18.0f : 1.0f;
    }

    @Override
    public boolean isCorrectToolForDrops(ItemStack stack, BlockState state) {
        return getEnergy(stack) >= FE_PER_BLOCK;
    }

    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);
        if (player.isShiftKeyDown()) {
            boolean next = !isAreaMode(stack);
            stack.getOrCreateTag().putBoolean("Area3x3", next);
            if (!level.isClientSide) {
                player.displayClientMessage(Component.translatable("text.modtek.multitool.mode_msg", next ? "3×3" : "1×1")
                        .withStyle(ChatFormatting.AQUA), true);
            }
            return InteractionResultHolder.sidedSuccess(stack, level.isClientSide);
        }
        return InteractionResultHolder.pass(stack);
    }

    @Override
    public boolean mineBlock(ItemStack stack, Level level, BlockState state, BlockPos pos, LivingEntity entity) {
        if (!level.isClientSide && entity instanceof ServerPlayer sp) {
            int fe = getEnergy(stack);
            if (fe >= FE_PER_BLOCK) {
                setEnergy(stack, fe - FE_PER_BLOCK);
                if (isAreaMode(stack)) {
                    Direction look = sp.getDirection();
                    Direction right = look.getClockWise();
                    for (int r = -1; r <= 1; r++) {
                        for (int dy = -1; dy <= 1; dy++) {
                            if (r == 0 && dy == 0) continue;
                            BlockPos bp = pos.relative(right, r).above(dy);
                            BlockState bs = level.getBlockState(bp);
                            if (!bs.isAir() && bs.getDestroySpeed(level, bp) >= 0 && level.getBlockEntity(bp) == null
                                    && getEnergy(stack) >= FE_PER_BLOCK
                                    && com.modtek.core.machine.Protection.canBreak((net.minecraft.server.level.ServerLevel) level, bp, bs, sp.getUUID())) {
                                setEnergy(stack, getEnergy(stack) - FE_PER_BLOCK);
                                Block.dropResources(bs, level, bp, null, sp, stack);
                                level.destroyBlock(bp, false, sp);
                            }
                        }
                    }
                }
            }
        }
        return true;
    }

    @Override
    public ICapabilityProvider initCapabilities(ItemStack stack, @Nullable CompoundTag nbt) {
        return new ICapabilityProvider() {
            private final IEnergyStorage storage = new IEnergyStorage() {
                @Override public int receiveEnergy(int maxReceive, boolean simulate) {
                    int cur = getEnergy(stack);
                    int add = Math.min(CAPACITY - cur, maxReceive);
                    if (!simulate && add > 0) setEnergy(stack, cur + add);
                    return add;
                }
                @Override public int extractEnergy(int maxExtract, boolean simulate) {
                    int cur = getEnergy(stack);
                    int sub = Math.min(cur, maxExtract);
                    if (!simulate && sub > 0) setEnergy(stack, cur - sub);
                    return sub;
                }
                @Override public int getEnergyStored() { return getEnergy(stack); }
                @Override public int getMaxEnergyStored() { return CAPACITY; }
                @Override public boolean canExtract() { return true; }
                @Override public boolean canReceive() { return true; }
            };
            private final LazyOptional<IEnergyStorage> opt = LazyOptional.of(() -> storage);
            @Nonnull @Override public <T> LazyOptional<T> getCapability(@Nonnull Capability<T> cap, @Nullable Direction side) {
                return cap == ForgeCapabilities.ENERGY ? opt.cast() : LazyOptional.empty();
            }
        };
    }

    @Override
    public boolean isBarVisible(ItemStack stack) { return true; }
    @Override
    public int getBarWidth(ItemStack stack) { return Math.round(13f * getEnergy(stack) / CAPACITY); }
    @Override
    public int getBarColor(ItemStack stack) { return 0x35D6F0; }

    @Override
    public void appendHoverText(ItemStack stack, @Nullable Level level, List<Component> tip, TooltipFlag flag) {
        tip.add(Component.translatable("text.modtek.multitool.energy", com.modtek.core.energy.EnergyCubeBlockEntity.formatFe(getEnergy(stack)))
                .withStyle(ChatFormatting.AQUA));
        tip.add(Component.translatable("text.modtek.multitool.mode", isAreaMode(stack) ? "3×3" : "1×1")
                .withStyle(ChatFormatting.GOLD));
    }
}
