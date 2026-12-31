package com.modtek.core.energy;

import java.util.EnumMap;
import java.util.Locale;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

import javax.annotation.Nullable;

import com.modtek.core.ModBlockEntities;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.util.StringRepresentable;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.EntityBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityTicker;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.level.block.state.properties.EnumProperty;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;
import net.minecraftforge.common.capabilities.ForgeCapabilities;

/**
 * Cabo de Energia (4 niveis, {@link #TRANSFER}): leva FE de geradores para maquinas. Cada direcao vale NONE, CABLE (outro cabo de energia:
 * a capa segue reta) ou PLUG (bloco com Forge Energy naquela face: termina num conector de latao e cobre). Os cabos
 * encostados formam uma {@link EnergyCableNetwork}.
 */
public class EnergyCableBlock extends Block implements EntityBlock, com.modtek.core.TieredCable {
    public enum Link implements StringRepresentable {
        NONE, CABLE, PLUG;

        @Override
        public String getSerializedName() {
            return name().toLowerCase(Locale.ROOT);
        }
    }

    public static final BooleanProperty STRAIGHT = BooleanProperty.create("straight");
    /** Exatamente 2 ligacoes em lados vizinhos (curva): o modelo troca a caixa de juncao por um trecho liso. */
    public static final BooleanProperty ELBOW = BooleanProperty.create("elbow");
    public static final Map<Direction, EnumProperty<Link>> ARMS = new EnumMap<>(Direction.class);
    private static final VoxelShape CORE = Block.box(4.5, 4.5, 4.5, 11.5, 11.5, 11.5);
    private static final Map<Direction, VoxelShape> CABLE_SHAPES = new EnumMap<>(Direction.class);
    private static final Map<Direction, VoxelShape> PLUG_SHAPES = new EnumMap<>(Direction.class);

    static {
        for (Direction d : Direction.values()) ARMS.put(d, EnumProperty.create(d.getSerializedName(), Link.class));
        CABLE_SHAPES.put(Direction.DOWN, Block.box(5, 0, 5, 11, 4.5, 11));
        CABLE_SHAPES.put(Direction.UP, Block.box(5, 11.5, 5, 11, 16, 11));
        CABLE_SHAPES.put(Direction.NORTH, Block.box(5, 5, 0, 11, 11, 4.5));
        CABLE_SHAPES.put(Direction.SOUTH, Block.box(5, 5, 11.5, 11, 11, 16));
        CABLE_SHAPES.put(Direction.WEST, Block.box(0, 5, 5, 4.5, 11, 11));
        CABLE_SHAPES.put(Direction.EAST, Block.box(11.5, 5, 5, 16, 11, 11));
        // conector: colar de 6 x 6 px nos ultimos 2 px ate a maquina
        PLUG_SHAPES.put(Direction.DOWN, Shapes.or(CABLE_SHAPES.get(Direction.DOWN), Block.box(4, 0, 4, 12, 4.6, 12)));
        PLUG_SHAPES.put(Direction.UP, Shapes.or(CABLE_SHAPES.get(Direction.UP), Block.box(4, 11.4, 4, 12, 16, 12)));
        PLUG_SHAPES.put(Direction.NORTH, Shapes.or(CABLE_SHAPES.get(Direction.NORTH), Block.box(4, 4, 0, 12, 12, 4.6)));
        PLUG_SHAPES.put(Direction.SOUTH, Shapes.or(CABLE_SHAPES.get(Direction.SOUTH), Block.box(4, 4, 11.4, 12, 12, 16)));
        PLUG_SHAPES.put(Direction.WEST, Shapes.or(CABLE_SHAPES.get(Direction.WEST), Block.box(0, 4, 4, 4.6, 12, 12)));
        PLUG_SHAPES.put(Direction.EAST, Shapes.or(CABLE_SHAPES.get(Direction.EAST), Block.box(11.4, 4, 4, 16, 12, 12)));
    }

    private final Map<BlockState, VoxelShape> shapeCache = new ConcurrentHashMap<>();

    /** FE/t por fonte em cada nivel (Cobre, Latao Reforcado, Titanio Blindado, Supercondutor). */
    public static final int[] TRANSFER = {0, 4_096, 32_768, 262_144, 2_097_152};
    private final int tier;

    @Override
    public int tier() {
        return tier;
    }

    public int transfer() {
        return TRANSFER[tier];
    }

    @Override
    @SuppressWarnings("deprecation")
    public net.minecraft.world.InteractionResult use(BlockState state, Level level, BlockPos pos,
            net.minecraft.world.entity.player.Player player, net.minecraft.world.InteractionHand hand,
            net.minecraft.world.phys.BlockHitResult hit) {
        net.minecraft.world.InteractionResult up = com.modtek.core.TieredCable.tryUpgrade(state, level, pos, player, hand);
        if (up != net.minecraft.world.InteractionResult.PASS) return up;
        if (hand == net.minecraft.world.InteractionHand.MAIN_HAND && player.getItemInHand(hand).isEmpty()) {
            if (!level.isClientSide && level.getBlockEntity(pos) instanceof EnergyCableBlockEntity be) {
                EnergyCableNetwork cableNet = be.network();
                if (cableNet != null && cableNet.hasBottleneck()) {
                    BlockPos bp = cableNet.bottleneckPos();
                    player.displayClientMessage(net.minecraft.network.chat.Component.translatable("text.modtek.energy_cable_block.1", cableNet.minTier(), bp.getX(), bp.getY(), bp.getZ(), cableNet.maxTier(), String.format("%,d", cableNet.transfer()), String.format("%,d", cableNet.movedLastTick()))
                            .withStyle(net.minecraft.ChatFormatting.GOLD), true);
                } else if (cableNet != null) {
                    player.displayClientMessage(net.minecraft.network.chat.Component.translatable("text.modtek.energy_cable_block.2", tier, String.format("%,d", cableNet.movedLastTick()), String.format("%,d", cableNet.transfer()))
                            .withStyle(net.minecraft.ChatFormatting.AQUA), true);
                }
            }
            return net.minecraft.world.InteractionResult.sidedSuccess(level.isClientSide);
        }
        return up;
    }

    @Override
    public void appendHoverText(net.minecraft.world.item.ItemStack stack, @Nullable BlockGetter level,
            java.util.List<net.minecraft.network.chat.Component> tip, net.minecraft.world.item.TooltipFlag flag) {
        tip.add(net.minecraft.network.chat.Component.translatable("tooltip.modtek.cable.tier", tier)
                .withStyle(net.minecraft.ChatFormatting.GOLD));
        tip.add(net.minecraft.network.chat.Component.translatable("tooltip.modtek.cable.energy", String.format("%,d", transfer()))
                .withStyle(net.minecraft.ChatFormatting.GRAY));
        tip.add(net.minecraft.network.chat.Component.translatable("tooltip.modtek.cable.weakest")
                .withStyle(net.minecraft.ChatFormatting.DARK_GRAY));
        tip.add(net.minecraft.network.chat.Component.translatable("tooltip.modtek.cable.upgrade")
                .withStyle(net.minecraft.ChatFormatting.DARK_GRAY));
    }

    public EnergyCableBlock(Properties properties, int tier) {
        super(properties);
        this.tier = tier;
        BlockState s = stateDefinition.any().setValue(STRAIGHT, false).setValue(ELBOW, false);
        for (EnumProperty<Link> p : ARMS.values()) s = s.setValue(p, Link.NONE);
        registerDefaultState(s);
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        ARMS.values().forEach(builder::add);
        builder.add(STRAIGHT, ELBOW);
    }

    private static BlockState withStraight(BlockState s) {
        boolean n = s.getValue(ARMS.get(Direction.NORTH)) != Link.NONE;
        boolean so = s.getValue(ARMS.get(Direction.SOUTH)) != Link.NONE;
        boolean e = s.getValue(ARMS.get(Direction.EAST)) != Link.NONE;
        boolean w = s.getValue(ARMS.get(Direction.WEST)) != Link.NONE;
        boolean u = s.getValue(ARMS.get(Direction.UP)) != Link.NONE;
        boolean d = s.getValue(ARMS.get(Direction.DOWN)) != Link.NONE;
        int count = (n ? 1 : 0) + (so ? 1 : 0) + (e ? 1 : 0) + (w ? 1 : 0) + (u ? 1 : 0) + (d ? 1 : 0);
        boolean straight = count == 2 && ((n && so) || (e && w) || (u && d));
        return s.setValue(STRAIGHT, straight).setValue(ELBOW, count == 2 && !straight);
    }

    /** Cabo de energia = segue o cabo; bloco com FE naquela face = conector; resto = nada. */
    public static Link linkTo(BlockGetter level, BlockPos pos, Direction dir) {
        BlockPos n = pos.relative(dir);
        if (level.getBlockState(n).getBlock() instanceof EnergyCableBlock) return Link.CABLE;
        BlockEntity be = EnergyCableNetwork.energyEntity(level, n);
        return be != null && !(be instanceof EnergyCableBlockEntity) && be.getCapability(ForgeCapabilities.ENERGY, dir.getOpposite()).isPresent() ? Link.PLUG : Link.NONE;
    }

    BlockState withArms(BlockGetter level, BlockPos pos, BlockState state) {
        for (Direction d : Direction.values()) state = state.setValue(ARMS.get(d), linkTo(level, pos, d));
        return withStraight(state);
    }

    @Override
    public BlockState getStateForPlacement(BlockPlaceContext ctx) {
        return withArms(ctx.getLevel(), ctx.getClickedPos(), defaultBlockState());
    }

    @Override
    @SuppressWarnings("deprecation")
    public BlockState updateShape(BlockState state, Direction dir, BlockState neighbor, LevelAccessor level, BlockPos pos, BlockPos npos) {
        if (level.getBlockEntity(pos) instanceof EnergyCableBlockEntity be) be.invalidateNetwork();
        return withStraight(state.setValue(ARMS.get(dir), linkTo(level, pos, dir)));
    }

    @Override
    @SuppressWarnings("deprecation")
    public void onPlace(BlockState state, Level level, BlockPos pos, BlockState old, boolean moving) {
        super.onPlace(state, level, pos, old, moving);
        for (Direction d : Direction.values()) {
            if (level.getBlockEntity(pos.relative(d)) instanceof EnergyCableBlockEntity be) be.invalidateNetwork();
        }
    }

    @Override
    @SuppressWarnings("deprecation")
    public void neighborChanged(BlockState state, Level level, BlockPos pos, Block block, BlockPos from, boolean moving) {
        super.neighborChanged(state, level, pos, block, from, moving);
        if (level.getBlockEntity(pos) instanceof EnergyCableBlockEntity be) be.invalidateNetwork();
    }

    @Override
    @SuppressWarnings("deprecation")
    public VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext ctx) {
        return shapeCache.computeIfAbsent(state, s -> {
            VoxelShape v = CORE;
            for (Direction d : Direction.values()) {
                Link l = s.getValue(ARMS.get(d));
                if (l == Link.CABLE) v = Shapes.or(v, CABLE_SHAPES.get(d));
                else if (l == Link.PLUG) v = Shapes.or(v, PLUG_SHAPES.get(d));
            }
            return v.optimize();
        });
    }

    @Nullable
    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new EnergyCableBlockEntity(pos, state);
    }

    @Nullable
    @Override
    public <T extends BlockEntity> BlockEntityTicker<T> getTicker(Level level, BlockState state, BlockEntityType<T> type) {
        if (level.isClientSide || type != ModBlockEntities.ENERGY_CABLE.get()) return null;
        return (lvl, p, st, be) -> ((EnergyCableBlockEntity) be).serverTick(lvl);
    }
}
