package com.modtek.powers.photonic;

import com.modtek.core.ModBlocks;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.util.StringRepresentable;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.EntityBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.EnumProperty;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

import javax.annotation.Nullable;
import java.util.Locale;

/**
 * Luz Solida (Fase 5, Fotonica): bloco TEMPORARIO tecido pela Manopla Prismatica ou pelo Tear de Luz. Some sozinho
 * quando vence o prazo ({@link SolidLightBlockEntity#expireAt}); quem alimenta renova. Nao dropa nada, pistao nao
 * empurra. Formas: SOLID (anda em cima), FLOW_* (esteira: empurra quem pisa) e SPIKE (espinhos: fere mobs).
 */
public class SolidLightBlock extends Block implements EntityBlock {
    public enum Kind implements StringRepresentable {
        SOLID, FLOW_NORTH, FLOW_EAST, FLOW_SOUTH, FLOW_WEST, SPIKE;

        @Override
        public String getSerializedName() {
            return name().toLowerCase(Locale.ROOT);
        }

        @Nullable
        public Direction flow() {
            return switch (this) {
                case FLOW_NORTH -> Direction.NORTH;
                case FLOW_EAST -> Direction.EAST;
                case FLOW_SOUTH -> Direction.SOUTH;
                case FLOW_WEST -> Direction.WEST;
                default -> null;
            };
        }

        public static Kind flowing(Direction d) {
            return switch (d) {
                case EAST -> FLOW_EAST;
                case SOUTH -> FLOW_SOUTH;
                case WEST -> FLOW_WEST;
                default -> FLOW_NORTH;
            };
        }
    }

    public static final EnumProperty<Kind> KIND = EnumProperty.create("kind", Kind.class);
    private static final VoxelShape SPIKES = Block.box(1, 0, 1, 15, 10, 15);

    public SolidLightBlock(Properties p) {
        super(p);
        registerDefaultState(stateDefinition.any().setValue(KIND, Kind.SOLID));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> b) {
        b.add(KIND);
    }

    /**
     * Tece (ou renova) Luz Solida em {@code pos} por {@code ticks}, em nome de {@code owner} (terreno protegido recusa).
     * Ocupa ar, planta baixa ou liquido; o liquido volta quando a luz some.
     * @return true se ficou luz ali
     */
    public static boolean weave(Level level, BlockPos pos, Kind kind, int ticks, @Nullable java.util.UUID owner) {
        BlockState cur = level.getBlockState(pos);
        boolean light = cur.is(ModBlocks.SOLID_LIGHT.get());
        if (!light && (!cur.canBeReplaced() || level instanceof ServerLevel sl && !com.modtek.core.machine.Protection.canPlace(sl, pos, owner))) return false;
        if (!light || cur.getValue(KIND) != kind) {
            level.setBlock(pos, ModBlocks.SOLID_LIGHT.get().defaultBlockState().setValue(KIND, kind), Block.UPDATE_ALL);
        }
        if (level.getBlockEntity(pos) instanceof SolidLightBlockEntity be) {
            if (!light && !cur.getFluidState().isEmpty()) be.under = cur.getFluidState().createLegacyBlock();
            long until = level.getGameTime() + ticks;
            if (until > be.expireAt) be.expireAt = until;
            level.scheduleTick(pos, ModBlocks.SOLID_LIGHT.get(), Math.max(1, (int) (be.expireAt - level.getGameTime())));
        }
        return true;
    }

    @Override
    @SuppressWarnings("deprecation")
    public void tick(BlockState state, ServerLevel level, BlockPos pos, RandomSource random) {
        if (level.getBlockEntity(pos) instanceof SolidLightBlockEntity be && level.getGameTime() < be.expireAt) {
            level.scheduleTick(pos, this, (int) (be.expireAt - level.getGameTime()));
            return;
        }
        level.removeBlock(pos, false);
    }

    @Override
    @SuppressWarnings("deprecation")
    public void onRemove(BlockState state, Level level, BlockPos pos, BlockState next, boolean moving) {
        BlockState back = next.isAir() && level.getBlockEntity(pos) instanceof SolidLightBlockEntity be ? be.under : next;
        super.onRemove(state, level, pos, next, moving);
        if (next.isAir() && !back.isAir()) level.setBlock(pos, back, Block.UPDATE_ALL);
    }

    @Override
    public void stepOn(Level level, BlockPos pos, BlockState state, Entity e) {
        Direction d = state.getValue(KIND).flow();
        if (d != null && !e.isShiftKeyDown()) {
            Vec3 v = e.getDeltaMovement();
            double sp = 0.12;
            e.setDeltaMovement(v.x * .6 + d.getStepX() * sp, v.y, v.z * .6 + d.getStepZ() * sp);
        }
        super.stepOn(level, pos, state, e);
    }

    @Override
    @SuppressWarnings("deprecation")
    public void entityInside(BlockState state, Level level, BlockPos pos, Entity e) {
        if (state.getValue(KIND) == Kind.SPIKE && !level.isClientSide && e instanceof LivingEntity le && !(e instanceof Player)
                && le.invulnerableTime == 0) {
            le.hurt(level.damageSources().magic(), 4f);
        }
    }

    @Override
    @SuppressWarnings("deprecation")
    public VoxelShape getCollisionShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext ctx) {
        return state.getValue(KIND) == Kind.SPIKE ? Shapes.empty() : Shapes.block();
    }

    @Override
    @SuppressWarnings("deprecation")
    public VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext ctx) {
        return state.getValue(KIND) == Kind.SPIKE ? SPIKES : Shapes.block();
    }

    @Override
    @SuppressWarnings("deprecation")
    public boolean skipRendering(BlockState state, BlockState other, Direction side) {
        return other.is(this) || super.skipRendering(state, other, side);
    }

    @Override
    @SuppressWarnings("deprecation")
    public float getShadeBrightness(BlockState state, BlockGetter level, BlockPos pos) {
        return 1f;
    }

    @Override
    public boolean propagatesSkylightDown(BlockState state, BlockGetter level, BlockPos pos) {
        return true;
    }

    @Nullable
    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new SolidLightBlockEntity(pos, state);
    }
}
