package com.modtek.robotics;

import com.modtek.core.ModBlockEntities;
import com.modtek.core.ModItems;
import com.modtek.core.ModSounds;
import com.modtek.core.MultiCellBlock;
import com.modtek.surgery.PlayerBodyState;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityTicker;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.fml.DistExecutor;

import javax.annotation.Nullable;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Estacao de Skin, 3x3x3: o corpo robotico fica de pe no meio e o jogador muda cores, silhueta e skin nele.
 * Conversa com a Estacao de Cirurgia e a Camara Criogenica por perto (cabo no chao).
 * Casas: X 0..2 da esquerda para a direita de quem olha a frente, Y 0..2 para cima, Z 0..2 da frente para o fundo.
 */
public class AndroidSkinStationBlock extends MultiCellBlock {
    public static final IntegerProperty X = IntegerProperty.create("x", 0, 2), Y = IntegerProperty.create("y", 0, 2), Z = IntegerProperty.create("z", 0, 2);
    private final Map<BlockState, VoxelShape> shapes = new java.util.HashMap<>();

    public AndroidSkinStationBlock(Properties props) {
        super(props);
        registerDefaultState(stateDefinition.any().setValue(FACING, Direction.NORTH).setValue(X, 1).setValue(Y, 0).setValue(Z, 1));
        for (BlockState s : stateDefinition.getPossibleStates())
            shapes.put(s, com.modtek.core.ShapeUtil.rotateFromNorth(shape(s.getValue(X), s.getValue(Y), s.getValue(Z)).optimize(), s.getValue(FACING)));
    }

    /** Colisao de cada casa com a frente no norte: a esquerda de quem olha e o leste (x maior). */
    private static VoxelShape shape(int x, int y, int z) {
        VoxelShape s = Shapes.empty();
        if (y == 0) s = Block.box(0, 0, 0, 16, 5, 16);
        if (y == 2 && !(x == 1 && z == 1)) s = Block.box(0, 11, 0, 16, 16, 16);
        if (z == 2) s = Shapes.or(s, x == 1 ? Block.box(0, 0, 8, 16, 16, 13) : x == 0 ? Block.box(0, 0, 4, 9, 16, 13) : Block.box(7, 0, 4, 16, 16, 13));
        if (z == 1 && x != 1 && y < 2) s = Shapes.or(s, x == 0 ? Block.box(7, 0, 0, 14, y == 0 ? 16 : 8, 16) : Block.box(2, 0, 0, 9, y == 0 ? 16 : 8, 16));
        if (z == 0 && x == 0 && y == 0) s = Shapes.or(s, Block.box(4, 5, 4, 12, 16, 12));
        if (z == 0 && x == 2 && y < 2) s = Shapes.or(s, Block.box(4, 0, 4.5, 12, y == 0 ? 16 : 8.6, 12.5));                       // tanque de metal
        return s;
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> b) { b.add(FACING, X, Y, Z); }

    @Override
    @SuppressWarnings("deprecation")
    public VoxelShape getShape(BlockState s, BlockGetter level, BlockPos pos, CollisionContext c) { return shapes.get(s); }

    @Override
    public boolean isMaster(BlockState s) { return s.getValue(X) == 1 && s.getValue(Y) == 0 && s.getValue(Z) == 1; }

    private static BlockPos offset(BlockPos from, Direction facing, int x, int y, int z) {
        return from.relative(facing.getCounterClockWise(), x).above(y).relative(facing.getOpposite(), z);
    }

    @Override
    public BlockPos masterPos(BlockState s, BlockPos pos) { return offset(pos, s.getValue(FACING), 1 - s.getValue(X), -s.getValue(Y), 1 - s.getValue(Z)); }

    @Override
    public Map<BlockPos, BlockState> cells(BlockState s, BlockPos master) {
        Map<BlockPos, BlockState> out = new LinkedHashMap<>();
        for (int y = 0; y < 3; y++) for (int x = 0; x < 3; x++) for (int z = 0; z < 3; z++)
            out.put(offset(master, s.getValue(FACING), x - 1, y, z - 1), s.setValue(X, x).setValue(Y, y).setValue(Z, z));
        return out;
    }

    /** O bloco clicado vira o meio da frente: a estacao cresce para longe do jogador. */
    @Override
    protected BlockPos masterFor(BlockPos clicked, Direction look) { return clicked.relative(look); }

    @Override
    protected String size() { return "3x3x3"; }

    @Override
    protected BlockEntity newMaster(BlockPos pos, BlockState state) { return new AndroidSkinStationBlockEntity(pos, state); }

    @Nullable
    @Override
    public <T extends BlockEntity> BlockEntityTicker<T> getTicker(Level level, BlockState state, BlockEntityType<T> type) {
        if (type != ModBlockEntities.ANDROID_SKIN_STATION.get()) return null;
        return (l, p, s, be) -> ((AndroidSkinStationBlockEntity) be).tick();
    }

    @Override
    @SuppressWarnings("deprecation")
    public boolean triggerEvent(BlockState s, Level level, BlockPos pos, int id, int param) {
        return level.getBlockEntity(pos) instanceof AndroidSkinStationBlockEntity be && be.triggerEvent(id, param);
    }

    @Override
    @SuppressWarnings("deprecation")
    public InteractionResult use(BlockState state, Level level, BlockPos pos, Player player, InteractionHand hand, BlockHitResult hit) {
        BlockPos at = masterPos(state, pos);
        if (!(level.getBlockEntity(at) instanceof AndroidSkinStationBlockEntity be)) return InteractionResult.PASS;
        ItemStack held = player.getItemInHand(hand);
        boolean shift = player.isShiftKeyDown();
        if (held.is(ModItems.ANDROID_CHASSIS.get())) {
            if (!level.isClientSide) say(player, be.deploy(player, held) ? "deployed" : "busy");
            return InteractionResult.sidedSuccess(level.isClientSide);
        }
        if (shift) {
            if (!level.isClientSide) {
                if (be.body() != null && !be.body().isOwner(player)) say(player, "not_yours");
                else if (be.body() != null) {
                    be.release();
                    say(player, "released");
                } else say(player, be.call(player) ? "docked" : "none");
            }
            return InteractionResult.sidedSuccess(level.isClientSide);
        }
        if (!level.isClientSide) {
            if (be.body() == null && !PlayerBodyState.isSynthetic(player)) be.call(player);        // o corpo por perto vem para o meio
        } else DistExecutor.unsafeRunWhenOn(Dist.CLIENT, () -> () -> com.modtek.robotics.client.AndroidSkinScreen.open(be));
        return InteractionResult.sidedSuccess(level.isClientSide);
    }

    @Override
    public void onRemove(BlockState state, Level level, BlockPos pos, BlockState now, boolean moved) {
        if (!state.is(now.getBlock()) && !level.isClientSide && level.getBlockEntity(pos) instanceof AndroidSkinStationBlockEntity be) {
            be.cancelRepair();
            Block.popResource(level, pos, be.drain());
        }
        super.onRemove(state, level, pos, now, moved);
    }

    private static void say(Player p, String key) {
        ModSounds.play(p.level(), p.blockPosition(), "build.place", 0.6f, 1.2f);
        p.displayClientMessage(Component.translatable("message.modtek.skin_station." + key).withStyle(ChatFormatting.AQUA), true);
    }

    @Override
    public void appendHoverText(ItemStack stack, @Nullable BlockGetter level, List<Component> tip, TooltipFlag flag) {
        tip.add(Component.translatable("tooltip.modtek.android_skin_station").withStyle(ChatFormatting.AQUA));
        tip.add(Component.translatable("tooltip.modtek.android_skin_station.use").withStyle(ChatFormatting.GRAY));
        tip.add(Component.translatable("tooltip.modtek.android_skin_station.metal").withStyle(ChatFormatting.GRAY));
        tip.add(Component.translatable("tooltip.modtek.android_skin_station.link").withStyle(ChatFormatting.GRAY));
    }
}
