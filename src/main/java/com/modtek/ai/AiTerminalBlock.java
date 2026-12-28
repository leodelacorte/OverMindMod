package com.modtek.ai;

import javax.annotation.Nullable;

import com.modtek.core.ModBlockEntities;
import com.modtek.datacenter.DataLinkBlock;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.EntityBlock;
import net.minecraft.world.level.block.HorizontalDirectionalBlock;
import net.minecraft.world.level.block.Mirror;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityTicker;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;
import net.minecraftforge.network.NetworkHooks;

/** Terminal de IA 1x1: FACING + ONLINE (holograma aceso) + TRAINING (holograma acelerado). Nome do item = nome da rede. */
public class AiTerminalBlock extends HorizontalDirectionalBlock implements EntityBlock, DataLinkBlock {

    /** Pixels de dados subindo enquanto online (so cliente; a opcao "particulas" reduz). */
    @Override
    public void animateTick(net.minecraft.world.level.block.state.BlockState state, net.minecraft.world.level.Level level,
                            net.minecraft.core.BlockPos pos, net.minecraft.util.RandomSource r) {
        if (!(state.getValue(ONLINE)) || r.nextInt(2) != 0) return;
        level.addParticle(com.modtek.core.ModParticles.DATA_PIXEL.get(), pos.getX() + .2 + r.nextDouble() * .6, pos.getY() + 1.0,
                pos.getZ() + .2 + r.nextDouble() * .6, 0, .03, 0);
    }
    public static final BooleanProperty ONLINE = BooleanProperty.create("online");
    public static final BooleanProperty TRAINING = BooleanProperty.create("training");
    private static final VoxelShape SHAPE = Shapes.or(Block.box(1, 0, 1, 15, 9, 15), Block.box(0, 9, 0, 16, 15, 16));

    public AiTerminalBlock(Properties properties) {
        super(properties);
        registerDefaultState(stateDefinition.any().setValue(FACING, Direction.NORTH).setValue(ONLINE, false).setValue(TRAINING, false));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(FACING, ONLINE, TRAINING);
    }

    @Nullable
    @Override
    public BlockState getStateForPlacement(BlockPlaceContext ctx) {
        return defaultBlockState().setValue(FACING, ctx.getHorizontalDirection().getOpposite());
    }

    @Override
    public void setPlacedBy(Level level, BlockPos pos, BlockState state, @Nullable LivingEntity placer, ItemStack stack) {
        if (stack.hasCustomHoverName() && level.getBlockEntity(pos) instanceof AiTerminalBlockEntity be) {
            be.setCustomName(stack.getHoverName().getString());
        }
        if (placer instanceof Player && level instanceof net.minecraft.server.level.ServerLevel sl) {
            ModNetworkSavedData.get(sl.getServer()).setOwner(level.dimension().location().toString(), pos.asLong(), placer.getUUID());
        }
    }

    @Nullable
    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new AiTerminalBlockEntity(pos, state);
    }

    @Nullable
    @Override
    @SuppressWarnings("unchecked")
    public <T extends BlockEntity> BlockEntityTicker<T> getTicker(Level level, BlockState state, BlockEntityType<T> type) {
        if (type != ModBlockEntities.AI_TERMINAL.get()) return null;
        return level.isClientSide
                ? (lvl, p, st, be) -> ((AiTerminalBlockEntity) be).clientTick()
                : (lvl, p, st, be) -> ((AiTerminalBlockEntity) be).serverTick(lvl);
    }

    @Override
    @SuppressWarnings("deprecation")
    public InteractionResult use(BlockState state, Level level, BlockPos pos, Player player, InteractionHand hand, BlockHitResult hit) {
        ItemStack stack = player.getItemInHand(hand);
        if (stack.getItem() instanceof PersonalityChipItem chip && level.getBlockEntity(pos) instanceof AiTerminalBlockEntity be) {
            if (!level.isClientSide && !be.allows(player)) {
                player.displayClientMessage(AiCommands.denied(), true);
            } else if (!level.isClientSide) {
                boolean giveBack = be.chipInstalled();
                AiPersonality old = be.personality();
                AiPersonality next = chip.personality();
                int oldQuality = be.chipQuality();
                be.installChip(next, com.modtek.ai.bench.BenchQuality.of(stack));
                if (!player.getAbilities().instabuild) {
                    stack.shrink(1);
                    if (giveBack) {
                    ItemStack oldChip = com.modtek.ai.bench.BenchQuality.put(new ItemStack(com.modtek.robotics.AiAndroidEntity.chipItemFor(old)), oldQuality);
                    if (!player.getInventory().add(oldChip)) player.drop(oldChip, false);
                    }
                }
                com.modtek.core.ModSounds.play(level, pos, "surgery.done", 0.7f, 1.2f);
                player.displayClientMessage(next.prefix().append(next.greeting(be.networkName(), Math.max(1, be.effectiveVersion().ordinal()), false))
                        .withStyle(next.chatColor), false);
            }
            return InteractionResult.sidedSuccess(level.isClientSide);
        }
        if (stack.getItem() instanceof com.modtek.robotics.NeuralDriveItem || stack.getItem() instanceof com.modtek.ai.bench.AiCoreItem) {
            return InteractionResult.PASS; // deixa o NeuralDriveItem.useOn copiar a IA
        }
        if (!level.isClientSide && player instanceof ServerPlayer sp && level.getBlockEntity(pos) instanceof AiTerminalBlockEntity be) {
            NetworkHooks.openScreen(sp, be, pos);
        }
        return InteractionResult.sidedSuccess(level.isClientSide);
    }

    @Override
    @SuppressWarnings("deprecation")
    public void onRemove(BlockState state, Level level, BlockPos pos, BlockState newState, boolean moving) {
        if (!state.is(newState.getBlock()) && level.getBlockEntity(pos) instanceof AiTerminalBlockEntity be) {
            if (!level.isClientSide) Block.popResource(level, pos, be.takeCore());
            be.onBroken();
        }
        super.onRemove(state, level, pos, newState, moving);
    }

    @Override
    @SuppressWarnings("deprecation")
    public VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext ctx) {
        return SHAPE;
    }

    @Override
    public BlockState rotate(BlockState state, Rotation rotation) {
        return state.setValue(FACING, rotation.rotate(state.getValue(FACING)));
    }

    @Override
    public void appendHoverText(ItemStack stack, @Nullable BlockGetter level,
                                java.util.List<net.minecraft.network.chat.Component> tip, net.minecraft.world.item.TooltipFlag flag) {
        tip.add(net.minecraft.network.chat.Component.translatable("tooltip.modtek.ai.link").withStyle(net.minecraft.ChatFormatting.GRAY));
        tip.add(net.minecraft.network.chat.Component.translatable("tooltip.modtek.ai.web").withStyle(net.minecraft.ChatFormatting.AQUA));
    }

    @Override
    public BlockState mirror(BlockState state, Mirror mirror) {
        return state.rotate(mirror.getRotation(state.getValue(FACING)));
    }
}
