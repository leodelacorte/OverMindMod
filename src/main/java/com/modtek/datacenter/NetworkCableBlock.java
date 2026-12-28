package com.modtek.datacenter;

import java.util.EnumMap;
import java.util.concurrent.ConcurrentHashMap;
import java.util.Map;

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
 * Cabo de Rede (4 niveis: Cat5e, Cat6, Cat7, Cat8; ver {@link DataNetwork#tooltip}): cabo fino que liga servidores, gabinetes, terminal, monitor e roteador na mesma rede de
 * dados que a Fibra Optica ({@link DataNetwork}). Cada direcao vale NONE, CABLE (outro cabo ou fibra: a capa segue
 * reta) ou PLUG (uma maquina de rede: termina num plugue RJ45 encaixado na face dela). ACTIVE (posto pelo Terminal
 * de IA e pelo Monitor a cada segundo, {@link DataNetwork#updateCables}) acende a faixa ciano e o LED dos plugues.
 */
public class NetworkCableBlock extends Block implements DataLinkBlock, com.modtek.core.TieredCable {
    public enum Link implements StringRepresentable {
        NONE, CABLE, PLUG;

        @Override
        public String getSerializedName() {
            return name().toLowerCase(java.util.Locale.ROOT);
        }
    }

    /** Trafego na rede (rack rodando, PC ligado ou IA online): faixa ciano e LED do plugue acesos. */
    public static final BooleanProperty ACTIVE = BooleanProperty.create("active");
    public static final BooleanProperty STRAIGHT = BooleanProperty.create("straight");
    /** Exatamente 2 ligacoes em lados vizinhos (curva): o modelo troca a caixa de juncao por um trecho liso. */
    public static final BooleanProperty ELBOW = BooleanProperty.create("elbow");
    public static final Map<Direction, EnumProperty<Link>> ARMS = new EnumMap<>(Direction.class);
    private static final VoxelShape CORE = Block.box(7, 7, 7, 9, 9, 9);
    private static final Map<Direction, VoxelShape> CABLE_SHAPES = new EnumMap<>(Direction.class);
    private static final Map<Direction, VoxelShape> PLUG_SHAPES = new EnumMap<>(Direction.class);

    static {
        for (Direction d : Direction.values()) ARMS.put(d, EnumProperty.create(d.getSerializedName(), Link.class));
        CABLE_SHAPES.put(Direction.DOWN, Block.box(7, 0, 7, 9, 7, 9));
        CABLE_SHAPES.put(Direction.UP, Block.box(7, 9, 7, 9, 16, 9));
        CABLE_SHAPES.put(Direction.NORTH, Block.box(7, 7, 0, 9, 9, 7));
        CABLE_SHAPES.put(Direction.SOUTH, Block.box(7, 7, 9, 9, 9, 16));
        CABLE_SHAPES.put(Direction.WEST, Block.box(0, 7, 7, 7, 9, 9));
        CABLE_SHAPES.put(Direction.EAST, Block.box(9, 7, 7, 16, 9, 9));
        // plugue: 4 x 3 px nos ultimos 4 px ate a maquina
        PLUG_SHAPES.put(Direction.DOWN, Shapes.or(CABLE_SHAPES.get(Direction.DOWN), Block.box(6, 0, 6, 10, 4, 10)));
        PLUG_SHAPES.put(Direction.UP, Shapes.or(CABLE_SHAPES.get(Direction.UP), Block.box(6, 12, 6, 10, 16, 10)));
        PLUG_SHAPES.put(Direction.NORTH, Shapes.or(CABLE_SHAPES.get(Direction.NORTH), Block.box(6, 6, 0, 10, 10, 4)));
        PLUG_SHAPES.put(Direction.SOUTH, Shapes.or(CABLE_SHAPES.get(Direction.SOUTH), Block.box(6, 6, 12, 10, 10, 16)));
        PLUG_SHAPES.put(Direction.WEST, Shapes.or(CABLE_SHAPES.get(Direction.WEST), Block.box(0, 6, 6, 4, 10, 10)));
        PLUG_SHAPES.put(Direction.EAST, Shapes.or(CABLE_SHAPES.get(Direction.EAST), Block.box(12, 6, 6, 16, 10, 10)));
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
        DataNetwork.tooltip(tip, tier, false);
    }

    public NetworkCableBlock(Properties properties, int tier) {
        super(properties);
        this.tier = tier;
        BlockState s = stateDefinition.any();
        for (EnumProperty<Link> p : ARMS.values()) s = s.setValue(p, Link.NONE);
        s = s.setValue(ACTIVE, false).setValue(STRAIGHT, false).setValue(ELBOW, false);
        registerDefaultState(s);
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        ARMS.values().forEach(builder::add);
        builder.add(ACTIVE);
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

    /** Cabo ou fibra = segue o cabo; qualquer outro bloco de rede = plugue; resto = nada. */
    public static Link linkTo(BlockState neighbor) {
        Block b = neighbor.getBlock();
        if (b instanceof NetworkCableBlock || b instanceof FiberOpticCableBlock) return Link.CABLE;
        return b instanceof DataLinkBlock ? Link.PLUG : Link.NONE;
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
        return shapeCache.computeIfAbsent(state.setValue(ACTIVE, false), s -> {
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
