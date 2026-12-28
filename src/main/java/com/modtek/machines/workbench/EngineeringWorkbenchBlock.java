package com.modtek.machines.workbench;

import java.util.EnumMap;
import java.util.Map;

import javax.annotation.Nullable;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.HorizontalDirectionalBlock;
import net.minecraft.world.level.block.Mirror;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.EnumProperty;
import net.minecraft.world.level.material.PushReaction;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

/**
 * Bancada de Engenharia 1x2. Dois blocos (LEFT/RIGHT) com a mesma FACING, que aponta para a frente da bancada.
 * Quem olha de frente ve LEFT a esquerda e RIGHT a direita: RIGHT fica em {@code facing.getCounterClockWise()}.
 * Os modelos e a textura sao gerados por {@code tools/bancada/gerar_bancada.py}.
 */
public class EngineeringWorkbenchBlock extends HorizontalDirectionalBlock {
    public static final EnumProperty<WorkbenchPart> PART = EnumProperty.create("part", WorkbenchPart.class);

    private static final Map<Direction, VoxelShape> LEFT_SHAPES = new EnumMap<>(Direction.class);
    private static final Map<Direction, VoxelShape> RIGHT_SHAPES = new EnumMap<>(Direction.class);

    static {
        VoxelShape left = buildShape(true);
        VoxelShape right = buildShape(false);
        for (Direction dir : Direction.Plane.HORIZONTAL) {
            int turns = (dir.get2DDataValue() + 2) % 4; // NORTH=0, EAST=1, SOUTH=2, WEST=3 (giros de 90 graus)
            LEFT_SHAPES.put(dir, rotate(left, turns));
            RIGHT_SHAPES.put(dir, rotate(right, turns));
        }
    }

    public EngineeringWorkbenchBlock(Properties properties) {
        super(properties);
        registerDefaultState(stateDefinition.any().setValue(FACING, Direction.NORTH).setValue(PART, WorkbenchPart.LEFT));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(FACING, PART);
    }

    /** Direcao desta metade ate a outra. */
    public static Direction partnerDirection(BlockState state) {
        Direction facing = state.getValue(FACING);
        return state.getValue(PART) == WorkbenchPart.LEFT ? facing.getCounterClockWise() : facing.getClockWise();
    }

    @Nullable
    @Override
    public BlockState getStateForPlacement(BlockPlaceContext ctx) {
        Direction facing = ctx.getHorizontalDirection().getOpposite();
        BlockPos rightPos = ctx.getClickedPos().relative(facing.getCounterClockWise());
        Level level = ctx.getLevel();
        if (level.getWorldBorder().isWithinBounds(rightPos) && level.getBlockState(rightPos).canBeReplaced(ctx)) {
            return defaultBlockState().setValue(FACING, facing).setValue(PART, WorkbenchPart.LEFT);
        }
        return null; // sem espaco para a segunda metade
    }

    @Override
    public void setPlacedBy(Level level, BlockPos pos, BlockState state, @Nullable LivingEntity placer, ItemStack stack) {
        super.setPlacedBy(level, pos, state, placer, stack);
        if (!level.isClientSide) {
            BlockPos rightPos = pos.relative(partnerDirection(state));
            level.setBlock(rightPos, state.setValue(PART, WorkbenchPart.RIGHT), Block.UPDATE_ALL);
            level.blockUpdated(pos, Blocks.AIR);
            state.updateNeighbourShapes(level, pos, Block.UPDATE_ALL);
        }
    }

    @Override
    public BlockState updateShape(BlockState state, Direction dir, BlockState neighbor, LevelAccessor level, BlockPos pos, BlockPos neighborPos) {
        if (dir == partnerDirection(state)) {
            boolean intact = neighbor.is(this)
                    && neighbor.getValue(PART) != state.getValue(PART)
                    && neighbor.getValue(FACING) == state.getValue(FACING);
            if (!intact) {
                return Blocks.AIR.defaultBlockState(); // a metade orfa some (e dropa pela loot table se for LEFT)
            }
        }
        return super.updateShape(state, dir, neighbor, level, pos, neighborPos);
    }

    @Override
    public void playerWillDestroy(Level level, BlockPos pos, BlockState state, Player player) {
        // No criativo, quebrar a metade RIGHT apaga a LEFT sem dropar (igual a cama vanilla).
        if (!level.isClientSide && player.isCreative() && state.getValue(PART) == WorkbenchPart.RIGHT) {
            BlockPos other = pos.relative(partnerDirection(state));
            BlockState otherState = level.getBlockState(other);
            if (otherState.is(this) && otherState.getValue(PART) == WorkbenchPart.LEFT) {
                level.setBlock(other, Blocks.AIR.defaultBlockState(), Block.UPDATE_ALL | Block.UPDATE_SUPPRESS_DROPS);
                level.levelEvent(player, 2001, other, Block.getId(otherState));
            }
        }
        super.playerWillDestroy(level, pos, state, player);
    }

    @Override
    public VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext ctx) {
        Direction facing = state.getValue(FACING);
        return state.getValue(PART) == WorkbenchPart.LEFT ? LEFT_SHAPES.get(facing) : RIGHT_SHAPES.get(facing);
    }

    @Override
    public PushReaction getPistonPushReaction(BlockState state) {
        return PushReaction.BLOCK; // pistao nao separa as metades
    }

    @Override
    public BlockState rotate(BlockState state, Rotation rotation) {
        return state.setValue(FACING, rotation.rotate(state.getValue(FACING)));
    }

    @Override
    public BlockState mirror(BlockState state, Mirror mirror) {
        return state.rotate(mirror.getRotation(state.getValue(FACING)));
    }

    // ------------------------------------------------------------------------------------------
    // VoxelShape (frente para o NORTE), em coordenadas da bancada como no gerador:
    // bx 0..32 da esquerda para a direita de quem olha de frente; LEFT usa x = 16 - bx, RIGHT x = 32 - bx.
    // ------------------------------------------------------------------------------------------
    private static VoxelShape box(boolean left, double bx1, double bx2, double y1, double y2, double z1, double z2) {
        double base = left ? 16 : 32;
        return Block.box(base - bx2, y1, z1, base - bx1, y2, z2);
    }

    private static VoxelShape buildShape(boolean left) {
        if (left) {
            return Shapes.or(
                    box(true, 1, 16, 13, 16, 1, 15),          // tampo
                    box(true, 0.5, 4, 12.5, 16.5, 0.5, 4),    // cantoneiras
                    box(true, 0.5, 4, 12.5, 16.5, 12, 15.5),
                    box(true, 5, 9, 15.5, 18, 13.5, 16),      // encaixes U
                    box(true, 10, 14, 15.5, 18, 13.5, 16),
                    box(true, 2, 15, 16, 17, 2, 15),          // moldura + engrenagem
                    box(true, 6.5, 10.5, 13.5, 18, 0, 3.5),   // morsa
                    box(true, 7.5, 9.5, 8.5, 13.5, 0, 1.5),   // fuso e manopla
                    box(true, 1, 4, 0, 13, 1, 4),             // pernas
                    box(true, 1, 4, 0, 13, 12, 15),
                    box(true, 14, 16, 0, 13, 1, 4),
                    box(true, 14, 16, 0, 13, 12, 15),
                    box(true, 2, 14, 2, 13, 1, 14),           // gabinete + gaveta
                    box(true, 7, 11, 5, 6, 0, 1)              // puxador
            ).optimize();
        }
        return Shapes.or(
                box(false, 16, 31, 13, 16, 1, 15),            // tampo
                box(false, 28, 31.5, 12.5, 16.5, 0.5, 4),     // cantoneiras
                box(false, 28, 31.5, 12.5, 16.5, 12, 15.5),
                box(false, 18, 22, 15.5, 18, 13.5, 16),       // encaixes U
                box(false, 23, 27, 15.5, 18, 13.5, 16),
                box(false, 18.5, 25.5, 16, 18, 3, 13),        // planta + rolo
                box(false, 16, 18, 0, 13, 1, 4),             // pernas
                box(false, 16, 18, 0, 13, 12, 15),
                box(false, 28, 31, 0, 13, 1, 4),
                box(false, 28, 31, 0, 13, 12, 15),
                box(false, 18, 30, 9, 13, 2, 14),             // faixa superior
                box(false, 19, 28, 9, 12.5, 0.5, 2),          // tubo, placa, lampada
                box(false, 30, 31.75, 10, 12, 5, 10.5),       // tubo lateral
                box(false, 18, 30, 1, 3, 1, 15),              // prateleira + trilhos
                box(false, 19, 27.5, 3, 8, 4, 13)             // pecas soltas
        ).optimize();
    }

    /** Gira a forma em passos de 90 graus no sentido horario (visto de cima), como o "y" do blockstate. */
    private static VoxelShape rotate(VoxelShape shape, int turns) {
        VoxelShape out = shape;
        for (int i = 0; i < turns; i++) {
            VoxelShape[] acc = {Shapes.empty()};
            out.forAllBoxes((minX, minY, minZ, maxX, maxY, maxZ) ->
                    acc[0] = Shapes.or(acc[0], Shapes.box(1 - maxZ, minY, minX, 1 - minZ, maxY, maxX)));
            out = acc[0].optimize();
        }
        return out;
    }

    @Override
    @SuppressWarnings("deprecation")
    public net.minecraft.world.InteractionResult use(BlockState state, Level level, BlockPos pos, Player player,
                                                      net.minecraft.world.InteractionHand hand, net.minecraft.world.phys.BlockHitResult hit) {
        if (!level.isClientSide && player instanceof net.minecraft.server.level.ServerPlayer sp) {
            net.minecraftforge.network.NetworkHooks.openScreen(sp, new net.minecraft.world.SimpleMenuProvider(
                    (id, inv, p) -> new WorkbenchMenu(id, inv, pos), net.minecraft.network.chat.Component.translatable("block.modtek.engineering_workbench")),
                    buf -> buf.writeBlockPos(pos));
        }
        return net.minecraft.world.InteractionResult.sidedSuccess(level.isClientSide);
    }
}
