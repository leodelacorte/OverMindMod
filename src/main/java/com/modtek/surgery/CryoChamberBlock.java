package com.modtek.surgery;

import java.util.List;
import javax.annotation.Nullable;

import com.modtek.core.ModSounds;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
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
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;

/**
 * Camara Criogenica: clique com botao direito estando em corpo cibernetico dentro dos
 * 15 minutos iniciais para congelar e preservar seu corpo humano original para sempre.
 */
public class CryoChamberBlock extends BodyBedBlock {
    public CryoChamberBlock(Properties props) {
        super(props, .5, 15);
    }

    @Override
    protected BlockEntity newMaster(BlockPos pos, BlockState state) {
        return new CryoChamberBlockEntity(pos, state);
    }

    @Override
    @SuppressWarnings("deprecation")
    public InteractionResult use(BlockState state, Level level, BlockPos pos, Player player, InteractionHand hand, BlockHitResult hit) {
        if (level.isClientSide) return InteractionResult.SUCCESS;
        pos = masterPos(state, pos);
        if (!(level.getBlockEntity(pos) instanceof CryoChamberBlockEntity be)) return InteractionResult.PASS;
        if (SurgeryScene.waiting(player)) return InteractionResult.CONSUME;

        if (!PlayerBodyState.isSynthetic(player)) {
            if (player.getUUID().equals(be.storedOwner())) {                          // sobra de antes: o dono ja voltou ao corpo
                be.releaseBody();
                player.displayClientMessage(Component.translatable("message.modtek.cryo.freed").withStyle(ChatFormatting.GREEN), true);
                return InteractionResult.CONSUME;
            }
            player.displayClientMessage(Component.translatable("text.modtek.cryo_chamber_block.1")
                    .withStyle(ChatFormatting.GRAY), true);
            return InteractionResult.CONSUME;
        }
        if (be.hasBody()) {
            // Retorno direto ao corpo humano na propria Camara Criogenica!
            if (player.isShiftKeyDown() && player.getUUID().equals(be.storedOwner()) && PlayerBodyState.isSynthetic(player)) {
                wake(level, pos, player);
                return InteractionResult.CONSUME;
            }
            if (player.getUUID().equals(be.storedOwner())) {
                player.displayClientMessage(Component.translatable("text.modtek.cryo_chamber_block.3")
                        .withStyle(ChatFormatting.GREEN), true);
            } else {
                player.displayClientMessage(Component.translatable("text.modtek.cryo_chamber_block.4", be.storedName())
                        .withStyle(ChatFormatting.AQUA), true);
            }
            return InteractionResult.CONSUME;
        }
        if (PlayerBodyState.isOriginalLost(player)) {
            player.displayClientMessage(Component.translatable("text.modtek.cryo_chamber_block.5")
                    .withStyle(ChatFormatting.RED), false);
            return InteractionResult.CONSUME;
        }
        if (PlayerBodyState.isOriginalPreserved(player)) {
            player.displayClientMessage(Component.translatable("text.modtek.cryo_chamber_block.6")
                    .withStyle(ChatFormatting.GREEN), true);
            return InteractionResult.CONSUME;
        }
        if (OriginalBody.isOut(player) && !OriginalBody.take(player, pos.getCenter(), 0)) {
            player.displayClientMessage(Component.translatable("message.modtek.human_body.fetch").withStyle(ChatFormatting.GOLD), false);
            return InteractionResult.CONSUME;
        }
        be.storeBody(player.getUUID(), player.getName().getString());
        PlayerBodyState.preserveOriginalBody(player, level.dimension().location().toString(), pos.asLong());
        ModSounds.play(level, pos, "cryo_plant.loop", 0.7f, 1.0f);
        if (player instanceof net.minecraft.server.level.ServerPlayer sp) SurgeryScene.show(sp, SurgeryScene.FREEZE, pos, player.position(), 0, SurgeryScene.FREEZE_TICKS);
        player.displayClientMessage(Component.translatable("text.modtek.cryo_chamber_block.7")
                .withStyle(ChatFormatting.AQUA), false);
        return InteractionResult.CONSUME;
    }

    /** O dono volta ao corpo que esta aqui: a cena do descongelamento e, no fim dela, a troca. */
    static void wake(Level level, BlockPos pos, Player player) {
        if (!(player instanceof net.minecraft.server.level.ServerPlayer sp)) {
            finishWake(level, pos, player);
            return;
        }
        ModSounds.play(level, pos, "surgery.start", 0.8f, 0.8f);
        SurgeryScene.back(sp, SurgeryScene.THAW, pos, SurgeryScene.beside(sp, pos), () -> finishWake(level, pos, sp), () -> {});
    }

    private static boolean finishWake(Level level, BlockPos pos, Player player) {
        if (!(level.getBlockEntity(pos) instanceof CryoChamberBlockEntity be) || !player.getUUID().equals(be.storedOwner()) || !PlayerBodyState.isSynthetic(player)) return false;
        be.releaseBody();
        BodyUnit.leaveNear(player, pos);                                      // o corpo robotico fica de pe, com tudo que e dele
        SurgeryScene.wakeAt(player, area(level.getBlockState(pos), pos).getCenter().with(net.minecraft.core.Direction.Axis.Y, pos.getY() + 15 / 16.0), level.getBlockState(pos).getValue(FACING).toYRot());
        ModSounds.play(level, pos, "surgery.done", 0.75f, 1.0f);
        player.displayClientMessage(Component.translatable("text.modtek.cryo_chamber_block.2").withStyle(ChatFormatting.GREEN), false);
        return true;
    }

    /** A camara que guarda o corpo deste jogador, mesmo longe (carrega o pedaco do mundo onde ela esta), ou null. */
    @Nullable
    public static CryoChamberBlockEntity chamberOf(Player player) {
        if (player.getServer() == null) return null;
        BlockPos pos = BlockPos.of(PlayerBodyState.cryoPos(player));
        for (var sl : player.getServer().getAllLevels()) {
            if (sl.dimension().location().toString().equals(PlayerBodyState.cryoDim(player))
                    && sl.getChunkAt(pos).getBlockEntity(pos) instanceof CryoChamberBlockEntity be
                    && player.getUUID().equals(be.storedOwner())) return be;
        }
        return null;
    }

    @Override
    @SuppressWarnings("deprecation")
    public void attack(BlockState state, Level level, BlockPos pos, Player attacker) {
        pos = masterPos(state, pos);
        if (!level.isClientSide && level.getBlockEntity(pos) instanceof CryoChamberBlockEntity be && be.hasBody()) {
            java.util.UUID ownerId = be.storedOwner();
            if (ownerId != null && !ownerId.equals(attacker.getUUID()) && be.tryClaimTamperAlert(level.getGameTime())) {
                if (level.getServer() != null) {
                    var owner = level.getServer().getPlayerList().getPlayer(ownerId);
                    if (owner != null) {
                        owner.displayClientMessage(Component.translatable("text.modtek.cryo_chamber_block.8", attacker.getName().getString(), pos.getX(), pos.getY(), pos.getZ())
                                .withStyle(ChatFormatting.RED, ChatFormatting.BOLD), false);
                    }
                    com.modtek.ai.AiMemorySavedData.get(level.getServer())
                            .record("seguranca", Component.translatable("ai.modtek.log.cryo_attack", attacker.getName().getString(), be.storedName(), pos.toShortString()));
                }
                ModSounds.play(level, pos, "alarm.warn", 0.7f, 1.25f);
            }
        }
        super.attack(state, level, pos, attacker);
    }

    @Override
    @SuppressWarnings("deprecation")
    public void onRemove(BlockState state, Level level, BlockPos pos, BlockState newState, boolean moving) {
        if (!state.is(newState.getBlock()) && !level.isClientSide
                && level.getBlockEntity(pos) instanceof CryoChamberBlockEntity be && be.hasBody()) {
            java.util.UUID ownerId = be.storedOwner();
            if (ownerId != null && level.getServer() != null) {
                var owner = level.getServer().getPlayerList().getPlayer(ownerId);
                if (owner != null && PlayerBodyState.isSynthetic(owner) && PlayerBodyState.isOriginalPreserved(owner)) {
                    PlayerBodyState.markOriginalLost(owner);
                    owner.displayClientMessage(Component.translatable("text.modtek.cryo_chamber_block.9")
                            .withStyle(ChatFormatting.RED), false);
                }
                com.modtek.ai.AiMemorySavedData.get(level.getServer())
                        .record("cirurgia", Component.translatable("ai.modtek.log.cryo_lost", be.storedName()));
            }
        }
        super.onRemove(state, level, pos, newState, moving);
    }

    /** Camara de 1 bloco de um mundo antigo: cresce sozinha se houver espaco. */
    @Nullable
    @Override
    public <T extends BlockEntity> net.minecraft.world.level.block.entity.BlockEntityTicker<T> getTicker(Level level, BlockState state, net.minecraft.world.level.block.entity.BlockEntityType<T> type) {
        if (level.isClientSide || !isMaster(state)) return null;
        return (l, p, st, be) -> { if (l.getGameTime() % 100 == 0) fill(l, st, p); };
    }

    @Override
    public void appendHoverText(ItemStack stack, @Nullable BlockGetter level, List<Component> tip, TooltipFlag flag) {
        tip.add(Component.translatable("tooltip.modtek.cryo_chamber").withStyle(ChatFormatting.AQUA));
        tip.add(Component.translatable("tooltip.modtek.cryo_chamber.use").withStyle(ChatFormatting.GRAY));
    }
}
