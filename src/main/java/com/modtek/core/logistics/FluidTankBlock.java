package com.modtek.core.logistics;

import java.util.List;
import javax.annotation.Nullable;

import com.modtek.core.ModBlockEntities;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.EntityBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityTicker;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraftforge.fluids.FluidStack;
import net.minecraftforge.fluids.FluidUtil;

/** Tanque Industrial de Fluidos (64 baldes). */
public class FluidTankBlock extends Block implements EntityBlock {

    /** Colisao gerada do proprio modelo (tools/gerar_formas.py). */
    @Override
    public net.minecraft.world.phys.shapes.VoxelShape getShape(BlockState state, net.minecraft.world.level.BlockGetter level,
            net.minecraft.core.BlockPos pos, net.minecraft.world.phys.shapes.CollisionContext ctx) {
        return com.modtek.core.ModelShapes.get(net.minecraftforge.registries.ForgeRegistries.BLOCKS.getKey(this).getPath(), state);
    }
    public FluidTankBlock(Properties props) {
        super(props);
    }

    @Override
    @SuppressWarnings("deprecation")
    public InteractionResult use(BlockState state, Level level, BlockPos pos, Player player, InteractionHand hand, BlockHitResult hit) {
        if (FluidUtil.interactWithFluidHandler(player, hand, level, pos, hit.getDirection())) {
            return InteractionResult.sidedSuccess(level.isClientSide);
        }
        if (!level.isClientSide && level.getBlockEntity(pos) instanceof FluidTankBlockEntity be) {
            FluidStack fs = be.tank().getFluid();
            String desc = fs.isEmpty()
                    ? "Vazio (0 / " + FluidTankBlockEntity.CAPACITY + " mB)"
                    : fs.getDisplayName().getString() + " — " + String.format("%,d / %,d mB", fs.getAmount(), FluidTankBlockEntity.CAPACITY);
            player.displayClientMessage(Component.translatable("text.modtek.tank.status", desc).withStyle(ChatFormatting.AQUA), true);
        }
        return InteractionResult.sidedSuccess(level.isClientSide);
    }

    @Override
    public void appendHoverText(ItemStack stack, @Nullable BlockGetter level, List<Component> tip, TooltipFlag flag) {
        CompoundTag bet = stack.getTagElement("BlockEntityTag");
        if (bet != null && bet.contains("Tank")) {
            FluidStack fs = FluidStack.loadFluidStackFromNBT(bet.getCompound("Tank"));
            if (!fs.isEmpty()) {
                tip.add(Component.literal(fs.getDisplayName().getString() + ": " + String.format("%,d / %,d mB", fs.getAmount(), FluidTankBlockEntity.CAPACITY))
                        .withStyle(ChatFormatting.AQUA));
            }
        }
        tip.add(Component.translatable("text.modtek.tank.capacity").withStyle(ChatFormatting.GRAY));
        tip.add(Component.translatable("text.modtek.tank.use").withStyle(ChatFormatting.DARK_GRAY));
    }

    @Nullable
    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new FluidTankBlockEntity(pos, state);
    }

    @Nullable
    @Override
    public <T extends BlockEntity> BlockEntityTicker<T> getTicker(Level level, BlockState state, BlockEntityType<T> type) {
        if (level.isClientSide || type != ModBlockEntities.FLUID_TANK.get()) return null;
        return (lvl, p, st, be) -> ((FluidTankBlockEntity) be).serverTick(lvl);
    }
}
