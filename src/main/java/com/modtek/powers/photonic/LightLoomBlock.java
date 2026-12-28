package com.modtek.powers.photonic;

import com.modtek.datacenter.DataLinkBlock;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.*;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityTicker;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.fml.DistExecutor;

import javax.annotation.Nullable;

/**
 * Tear de Luz (Fotonica, fabrica): clique escolhe a forma na Biblioteca de Simulacao; agachar + clique alterna
 * ESTRUTURA / ESTEIRA. Com sinal de redstone, mantem a forma em Luz Solida em cima dele (paga fotons pela rede).
 */
public class LightLoomBlock extends HorizontalDirectionalBlock implements EntityBlock, DataLinkBlock {

    /** Colisao gerada do proprio modelo (tools/gerar_formas.py). */
    @Override
    public net.minecraft.world.phys.shapes.VoxelShape getShape(BlockState state, net.minecraft.world.level.BlockGetter level,
            net.minecraft.core.BlockPos pos, net.minecraft.world.phys.shapes.CollisionContext ctx) {
        return com.modtek.core.ModelShapes.get(net.minecraftforge.registries.ForgeRegistries.BLOCKS.getKey(this).getPath(), state);
    }
    public static final BooleanProperty ACTIVE = BooleanProperty.create("active");

    public LightLoomBlock(Properties p) {
        super(p);
        registerDefaultState(stateDefinition.any().setValue(FACING, Direction.NORTH).setValue(ACTIVE, false));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> b) {
        b.add(FACING, ACTIVE);
    }

    @Nullable
    @Override
    public BlockState getStateForPlacement(BlockPlaceContext ctx) {
        return defaultBlockState().setValue(FACING, ctx.getHorizontalDirection().getOpposite());
    }

    @Override
    @SuppressWarnings("deprecation")
    public InteractionResult use(BlockState state, Level level, BlockPos pos, Player player, InteractionHand hand, BlockHitResult hit) {
        if (!(level.getBlockEntity(pos) instanceof LightLoomBlockEntity be)) return InteractionResult.PASS;
        if (player.isShiftKeyDown()) {
            if (!level.isClientSide) {
                be.toggleConveyor();
                player.displayClientMessage(Component.translatable(be.conveyor() ? "message.modtek.loom.conveyor" : "message.modtek.loom.structure")
                        .withStyle(ChatFormatting.GOLD), true);
            }
        } else if (level.isClientSide) {
            DistExecutor.unsafeRunWhenOn(Dist.CLIENT, () -> () -> com.modtek.simulation.client.SimulationScreen.open(pos));
        } else {
            player.displayClientMessage(be.statusLine(), true);
        }
        return InteractionResult.sidedSuccess(level.isClientSide);
    }

    @Nullable
    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new LightLoomBlockEntity(pos, state);
    }

    @Nullable
    @Override
    public <T extends BlockEntity> BlockEntityTicker<T> getTicker(Level level, BlockState state, BlockEntityType<T> type) {
        return level.isClientSide ? null : (l, p, s, be) -> {
            if (be instanceof LightLoomBlockEntity loom) loom.serverTick(l);
        };
    }
}
