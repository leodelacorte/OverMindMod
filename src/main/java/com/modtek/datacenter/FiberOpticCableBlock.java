package com.modtek.datacenter;

import java.util.EnumMap;
import java.util.Locale;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.util.StringRepresentable;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.level.block.state.properties.EnumProperty;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

/**
 * Fibra Optica (4 niveis: Multimodo, Monomodo, DWDM, Quantica):
 * cabo fino luminoso com tubo continuo em trechos retos (STRAIGHT) e conector optico SFP (PLUG)
 * quando encosta em maquinas/racks/terminais.
 */
public class FiberOpticCableBlock extends Block implements DataLinkBlock, com.modtek.core.TieredCable {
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
    private static final VoxelShape CORE = Block.box(6.5, 6.5, 6.5, 9.5, 9.5, 9.5);
    private static final Map<Direction, VoxelShape> CABLE_SHAPES = new EnumMap<>(Direction.class);
    private static final Map<Direction, VoxelShape> PLUG_SHAPES = new EnumMap<>(Direction.class);

    static {
        for (Direction d : Direction.values()) ARMS.put(d, EnumProperty.create(d.getSerializedName(), Link.class));
        CABLE_SHAPES.put(Direction.DOWN, Block.box(6.75, 0, 6.75, 9.25, 6.5, 9.25));
        CABLE_SHAPES.put(Direction.UP, Block.box(6.75, 9.5, 6.75, 9.25, 16, 9.25));
        CABLE_SHAPES.put(Direction.NORTH, Block.box(6.75, 6.75, 0, 9.25, 9.25, 6.5));
        CABLE_SHAPES.put(Direction.SOUTH, Block.box(6.75, 6.75, 9.5, 9.25, 9.25, 16));
        CABLE_SHAPES.put(Direction.WEST, Block.box(0, 6.75, 6.75, 6.5, 9.25, 9.25));
        CABLE_SHAPES.put(Direction.EAST, Block.box(9.5, 6.75, 6.75, 16, 9.25, 9.25));

        PLUG_SHAPES.put(Direction.DOWN, Shapes.or(CABLE_SHAPES.get(Direction.DOWN), Block.box(5.75, 0, 5.75, 10.25, 3, 10.25)));
        PLUG_SHAPES.put(Direction.UP, Shapes.or(CABLE_SHAPES.get(Direction.UP), Block.box(5.75, 13, 5.75, 10.25, 16, 10.25)));
        PLUG_SHAPES.put(Direction.NORTH, Shapes.or(CABLE_SHAPES.get(Direction.NORTH), Block.box(5.75, 5.75, 0, 10.25, 10.25, 3)));
        PLUG_SHAPES.put(Direction.SOUTH, Shapes.or(CABLE_SHAPES.get(Direction.SOUTH), Block.box(5.75, 5.75, 13, 10.25, 10.25, 16)));
        PLUG_SHAPES.put(Direction.WEST, Shapes.or(CABLE_SHAPES.get(Direction.WEST), Block.box(0, 5.75, 5.75, 3, 10.25, 10.25)));
        PLUG_SHAPES.put(Direction.EAST, Shapes.or(CABLE_SHAPES.get(Direction.EAST), Block.box(13, 5.75, 5.75, 16, 10.25, 10.25)));
    }

    private final Map<BlockState, VoxelShape> shapeCache = new ConcurrentHashMap<>();
    private final int tier;

    @Override
    public int tier() {
        return tier;
    }

    @Override
    @SuppressWarnings("deprecation")
    public net.minecraft.world.InteractionResult use(BlockState state, net.minecraft.world.level.Level level, BlockPos pos,
            net.minecraft.world.entity.player.Player player, net.minecraft.world.InteractionHand hand,
            net.minecraft.world.phys.BlockHitResult hit) {
        return com.modtek.core.TieredCable.tryUpgrade(state, level, pos, player, hand);
    }

    @Override
    public void appendHoverText(net.minecraft.world.item.ItemStack stack, @javax.annotation.Nullable BlockGetter level,
            java.util.List<net.minecraft.network.chat.Component> tip, net.minecraft.world.item.TooltipFlag flag) {
        DataNetwork.tooltip(tip, tier, true);
    }

    public FiberOpticCableBlock(Properties properties, int tier) {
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

    public static Link linkTo(BlockState neighbor) {
        Block b = neighbor.getBlock();
        if (b instanceof FiberOpticCableBlock || b instanceof NetworkCableBlock) return Link.CABLE;
        return b instanceof DataLinkBlock ? Link.PLUG : Link.NONE;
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

    @Override
    public BlockState getStateForPlacement(BlockPlaceContext ctx) {
        BlockState state = defaultBlockState();
        BlockGetter level = ctx.getLevel();
        BlockPos pos = ctx.getClickedPos();
        for (Direction d : Direction.values()) state = state.setValue(ARMS.get(d), linkTo(level.getBlockState(pos.relative(d))));
        return withStraight(state);
    }

    @Override
    @SuppressWarnings("deprecation")
    public BlockState updateShape(BlockState state, Direction dir, BlockState neighbor, LevelAccessor level, BlockPos pos, BlockPos npos) {
        return withStraight(state.setValue(ARMS.get(dir), linkTo(neighbor)));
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
}
