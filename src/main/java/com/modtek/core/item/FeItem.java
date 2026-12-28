package com.modtek.core.item;

import com.modtek.core.energy.EnergyCubeBlockEntity;
import net.minecraft.ChatFormatting;
import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.Level;
import net.minecraftforge.common.capabilities.Capability;
import net.minecraftforge.common.capabilities.ForgeCapabilities;
import net.minecraftforge.common.capabilities.ICapabilityProvider;
import net.minecraftforge.common.util.LazyOptional;
import net.minecraftforge.energy.IEnergyStorage;

import javax.annotation.Nonnull;
import javax.annotation.Nullable;
import java.util.List;

/** Base das ferramentas a FE: nasce descarregada e carrega clicando num Cubo de Energia com ela na mao. */
public class FeItem extends Item {
    public final int capacity;

    public FeItem(int capacity) {
        super(new Properties().stacksTo(1));
        this.capacity = capacity;
    }

    public static int energy(ItemStack s) {
        CompoundTag t = s.getTag();
        return t == null ? 0 : t.getInt("Energy");
    }

    /** Gasta {@code fe} se houver. */
    public static boolean use(ItemStack s, int fe) {
        int have = energy(s);
        if (have < fe) return false;
        s.getOrCreateTag().putInt("Energy", have - fe);
        return true;
    }

    @Override
    public ICapabilityProvider initCapabilities(ItemStack stack, @Nullable CompoundTag nbt) {
        IEnergyStorage storage = new IEnergyStorage() {
            @Override public int receiveEnergy(int max, boolean simulate) {
                int add = Math.max(0, Math.min(capacity - energy(stack), max));
                if (!simulate && add > 0) stack.getOrCreateTag().putInt("Energy", energy(stack) + add);
                return add;
            }
            @Override public int extractEnergy(int max, boolean simulate) { return 0; }
            @Override public int getEnergyStored() { return energy(stack); }
            @Override public int getMaxEnergyStored() { return capacity; }
            @Override public boolean canExtract() { return false; }
            @Override public boolean canReceive() { return true; }
        };
        return new ICapabilityProvider() {
            private final LazyOptional<IEnergyStorage> opt = LazyOptional.of(() -> storage);
            @Nonnull @Override public <T> LazyOptional<T> getCapability(@Nonnull Capability<T> cap, @Nullable Direction side) {
                return cap == ForgeCapabilities.ENERGY ? opt.cast() : LazyOptional.empty();
            }
        };
    }

    @Override public boolean isBarVisible(ItemStack s) { return true; }
    @Override public int getBarWidth(ItemStack s) { return Math.round(13f * energy(s) / capacity); }
    @Override public int getBarColor(ItemStack s) { return 0xFF9F1C; }

    @Override
    public void appendHoverText(ItemStack s, @Nullable Level level, List<Component> tip, TooltipFlag flag) {
        tip.add(Component.translatable(getDescriptionId() + ".tip").withStyle(ChatFormatting.GRAY));
        tip.add(Component.translatable("text.modtek.multitool.energy", EnergyCubeBlockEntity.formatFe(energy(s))).withStyle(ChatFormatting.AQUA));
    }
}
