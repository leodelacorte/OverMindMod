package com.modtek.surgery;

import java.util.List;
import javax.annotation.Nullable;

import com.modtek.core.ModItems;
import com.modtek.core.ModSounds;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.Containers;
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
 * Estacao de Cirurgia Avancada (Transferencia de Consciencia):
 * 1) Insira um corpo robotico vazio (Chassi de Androide sem IA).
 * 2) Clique com a mao vazia para transferir sua consciencia para o corpo.
 * 3) Shift + clique (enquanto sintetico) reverte a transferencia e devolve o chassi.
 *
 * Sem habilidades hardcoded — pronto para plugar o mod de armadura oficial via {@link PlayerBodyState#registerBodyAdapter}.
 */
public class AdvancedSurgeryStationBlock extends BodyBedBlock {
    public AdvancedSurgeryStationBlock(Properties props) {
        super(props, .5, 12.5);
    }

    @Override
    protected BlockEntity newMaster(BlockPos pos, BlockState state) {
        return new AdvancedSurgeryStationBlockEntity(pos, state);
    }

    @Nullable
    @Override
    public <T extends BlockEntity> net.minecraft.world.level.block.entity.BlockEntityTicker<T> getTicker(
            Level level, BlockState state, net.minecraft.world.level.block.entity.BlockEntityType<T> type) {
        if (level.isClientSide || type != com.modtek.core.ModBlockEntities.ADVANCED_SURGERY_STATION.get()) return null;
        return (lvl, p, st, be) -> ((AdvancedSurgeryStationBlockEntity) be).serverTick(lvl);
    }

    @Override
    @SuppressWarnings("deprecation")
    public InteractionResult use(BlockState state, Level level, BlockPos pos, Player player, InteractionHand hand, BlockHitResult hit) {
        if (level.isClientSide) return InteractionResult.SUCCESS;
        pos = masterPos(state, pos);
        if (!(level.getBlockEntity(pos) instanceof AdvancedSurgeryStationBlockEntity be)) return InteractionResult.PASS;

        ItemStack stack = player.getItemInHand(hand);
        if (SurgeryScene.waiting(player) || be.isTransferring() && player.isShiftKeyDown()) return InteractionResult.CONSUME;

        // Step 1: Reverse transfer if player is already synthetic and sneaking
        if (player.isShiftKeyDown() && PlayerBodyState.isSynthetic(player)) {
            CryoChamberBlockEntity chamber = null;
            if (PlayerBodyState.isOriginalPreserved(player) && !PlayerBodyState.cryoDim(player).isEmpty()) {
                chamber = CryoChamberBlock.chamberOf(player);
                if (chamber == null) PlayerBodyState.markOriginalLost(player);      // destruida enquanto o dono estava fora
            }
            // com o corpo original a salvo, o de carne na mao nao e gasto
            boolean hasFlesh = stack.is(ModItems.SYNTHETIC_FLESH_BODY.get()) && !PlayerBodyState.isOriginalPreserved(player);
            if (PlayerBodyState.isOriginalLost(player) && !hasFlesh) {
                player.displayClientMessage(Component.translatable("text.modtek.advanced_surgery_station_block.1")
                        .withStyle(ChatFormatting.RED), false);
                return InteractionResult.CONSUME;
            }
            if (!hasFlesh && OriginalBody.isOut(player) && !OriginalBody.within(player, pos.getCenter(), 8)) {      // o corpo ficou longe
                player.displayClientMessage(Component.translatable("message.modtek.human_body.bring").withStyle(ChatFormatting.GOLD), false);
                return InteractionResult.CONSUME;
            }
            if (chamber != null && chamber.getLevel() == level && chamber.getBlockPos().closerThan(pos, 16)) {      // o corpo esta na camara ao lado: acorda la
                CryoChamberBlock.wake(level, chamber.getBlockPos(), player);
                return InteractionResult.CONSUME;
            }
            BlockPos table = pos;
            if (!(player instanceof net.minecraft.server.level.ServerPlayer sp)) {
                finishReturn(level, pos, player, hasFlesh);
                return InteractionResult.CONSUME;
            }
            HumanBodyEntity body = hasFlesh ? null : OriginalBody.onTable(sp, be.top(), state.getValue(FACING).getCounterClockWise().toYRot());
            net.minecraft.world.phys.Vec3 spot = SurgeryScene.beside(sp, pos);
            be.returning(true, body != null ? null : player.getUUID());
            ModSounds.play(level, pos, "surgery.start", 0.8f, 0.9f);
            SurgeryScene.back(sp, hasFlesh ? SurgeryScene.FLESH : SurgeryScene.RETURN, pos, spot, () -> finishReturn(level, table, sp, hasFlesh), () -> be.returning(false, null));
            return InteractionResult.CONSUME;
        }

        // Repor o metal liquido do corpo com o lingote da liga (a Estacao faz o papel da forja)
        if (PlayerBodyState.isSynthetic(player) && !stack.isEmpty()) {
            int pct = BodyArmor.refill(player, stack);
            if (pct >= 0) {
                ModSounds.play(level, pos, "build.place", 0.7f, 1.3f);
                player.displayClientMessage(Component.translatable("message.modtek.body.refill", pct).withStyle(ChatFormatting.AQUA), true);
                return InteractionResult.CONSUME;
            }
        }

        // Step 2: Load an empty robotic chassis into the station
        if (stack.is(ModItems.ANDROID_CHASSIS.get())) {
            if (be.hasChassis()) {
                player.displayClientMessage(Component.translatable("text.modtek.advanced_surgery_station_block.4")
                        .withStyle(ChatFormatting.GOLD), true);
                return InteractionResult.CONSUME;
            }
            be.loadChassis(PlayerBodyState.DEFAULT_BODY_ID);
            if (!player.getAbilities().instabuild) stack.shrink(1);
            ModSounds.play(level, pos, "build.place", 0.7f, 1.0f);
            player.displayClientMessage(Component.translatable("text.modtek.advanced_surgery_station_block.5")
                    .withStyle(ChatFormatting.AQUA), false);
            return InteractionResult.CONSUME;
        }

        // Corpo ja montado ao lado da maca: a mente entra nele, com a skin, o chip e a mochila que ele tem
        com.modtek.robotics.AiAndroidEntity ready = stack.isEmpty() && !be.hasChassis() && !PlayerBodyState.isSynthetic(player) ? be.bodyNear(player) : null;
        if (ready != null && !be.isTransferring()) {
            if (!be.confirm(player.getUUID(), level.getGameTime())) {
                player.displayClientMessage(Component.translatable("ai.modtek.body.confirm", ready.aiName()).withStyle(ChatFormatting.AQUA), false);
                player.displayClientMessage((PlayerBodyState.lossEnabled()
                        ? Component.translatable("message.modtek.body.confirm", PlayerBodyState.decayTicks() / 1200L)
                        : Component.translatable("message.modtek.body.confirm_safe")).withStyle(ChatFormatting.GOLD), false);
                ModSounds.play(level, pos, "alarm.warn", 0.5f, 1.1f);
                return InteractionResult.CONSUME;
            }
            be.startTransfer(player.getUUID(), ready);
            ModSounds.play(level, pos, "surgery.start", 0.8f, 1.1f);
            player.displayClientMessage(Component.translatable("text.modtek.advanced_surgery_station_block.8").withStyle(ChatFormatting.AQUA), false);
            return InteractionResult.CONSUME;
        }

        // Step 3: Start 3-second dramatic transfer sequence into the loaded empty body
        if (stack.isEmpty() && be.hasChassis()) {
            if (PlayerBodyState.isSynthetic(player)) {
                player.displayClientMessage(Component.translatable("text.modtek.advanced_surgery_station_block.6")
                        .withStyle(ChatFormatting.GOLD), true);
                return InteractionResult.CONSUME;
            }
            if (be.isTransferring()) {
                player.displayClientMessage(Component.translatable("text.modtek.advanced_surgery_station_block.7")
                        .withStyle(ChatFormatting.AQUA), true);
                return InteractionResult.CONSUME;
            }
            if (!be.confirm(player.getUUID(), level.getGameTime())) {
                player.displayClientMessage((PlayerBodyState.lossEnabled()
                        ? Component.translatable("message.modtek.body.confirm", PlayerBodyState.decayTicks() / 1200L)
                        : Component.translatable("message.modtek.body.confirm_safe")).withStyle(ChatFormatting.GOLD), false);
                ModSounds.play(level, pos, "alarm.warn", 0.5f, 1.1f);
                return InteractionResult.CONSUME;
            }
            be.startTransfer(player.getUUID());
            ModSounds.play(level, pos, "surgery.start", 0.8f, 1.1f);
            player.displayClientMessage(Component.translatable("text.modtek.advanced_surgery_station_block.8")
                    .withStyle(ChatFormatting.AQUA), false);
            return InteractionResult.CONSUME;
        }

        // Status prompt
        if (PlayerBodyState.isSynthetic(player)) {
            if (PlayerBodyState.isOriginalPreserved(player)) {
                BlockPos cp = BlockPos.of(PlayerBodyState.cryoPos(player));
                String coords = PlayerBodyState.cryoPos(player) != 0L
                        ? " [" + cp.getX() + ", " + cp.getY() + ", " + cp.getZ() + "]" : "";
                player.displayClientMessage(Component.translatable("text.modtek.advanced_surgery_station_block.9", coords)
                        .withStyle(ChatFormatting.GREEN), true);
            } else if (PlayerBodyState.isOriginalLost(player)) {
                player.displayClientMessage(Component.translatable("text.modtek.advanced_surgery_station_block.10")
                        .withStyle(ChatFormatting.RED), true);
            } else if (!PlayerBodyState.lossEnabled()) {
                player.displayClientMessage(Component.translatable("message.modtek.body.safe").withStyle(ChatFormatting.GREEN), true);
            } else {
                int sec = PlayerBodyState.remainingSeconds(player);
                player.displayClientMessage(Component.translatable("text.modtek.advanced_surgery_station_block.11", (sec / 60), String.format("%02d", sec % 60)).withStyle(ChatFormatting.GOLD), true);
            }
        } else if (be.hasChassis()) {
            player.displayClientMessage(Component.translatable("text.modtek.advanced_surgery_station_block.12")
                    .withStyle(ChatFormatting.GREEN), true);
        } else {
            player.displayClientMessage(Component.translatable("text.modtek.advanced_surgery_station_block.13")
                    .withStyle(ChatFormatting.GRAY), true);
        }
        return InteractionResult.CONSUME;
    }

    /** A troca em si, no fim da cena: so aqui algo muda. Falso = o que era preciso sumiu no meio do caminho. */
    private static boolean finishReturn(Level level, BlockPos pos, Player player, boolean flesh) {
        if (!(level.getBlockEntity(pos) instanceof AdvancedSurgeryStationBlockEntity be) || !PlayerBodyState.isSynthetic(player)) return false;
        CryoChamberBlockEntity chamber = null;
        if (flesh) {
            int slot = -1;
            for (int i = 0; i < player.getInventory().getContainerSize(); i++) if (player.getInventory().getItem(i).is(ModItems.SYNTHETIC_FLESH_BODY.get())) slot = i;
            if (slot < 0) return false;
            if (!player.getAbilities().instabuild) player.getInventory().getItem(slot).shrink(1);
        } else if (PlayerBodyState.isOriginalLost(player)) return false;
        else if (PlayerBodyState.isOriginalPreserved(player) && !PlayerBodyState.cryoDim(player).isEmpty()) {
            chamber = CryoChamberBlock.chamberOf(player);
            if (chamber == null) return false;
        } else if (OriginalBody.isOut(player) && !OriginalBody.take(player, pos.getCenter(), 8)) return false;
        if (chamber != null) chamber.releaseBody();
        BodyUnit.leaveNear(player, pos);                                      // o corpo fica de pe ali, ou na cabine de skin ligada
        SurgeryScene.wakeAt(player, be.top(), be.getBlockState().getValue(FACING).toYRot());
        ModSounds.play(level, pos, "surgery.done", 0.75f, flesh ? 0.82f : 0.95f);
        if (flesh && level instanceof ServerLevel sl) {
            sl.sendParticles(ParticleTypes.HEART, player.getX(), player.getY() + 1.1, player.getZ(), 12, 0.45, 0.55, 0.45, 0.02);
            sl.playSound(null, pos, SoundEvents.PLAYER_LEVELUP, SoundSource.PLAYERS, 0.45f, 0.85f);
        }
        player.displayClientMessage(Component.translatable(flesh ? "text.modtek.advanced_surgery_station_block.2" : "text.modtek.advanced_surgery_station_block.3")
                .withStyle(ChatFormatting.GREEN), false);
        return true;
    }

    @Override
    @SuppressWarnings("deprecation")
    public void onRemove(BlockState state, Level level, BlockPos pos, BlockState newState, boolean moving) {
        if (!state.is(newState.getBlock()) && !level.isClientSide
                && level.getBlockEntity(pos) instanceof AdvancedSurgeryStationBlockEntity be) {
            if (be.isTransferring()) {
                be.cancelTransfer(level, net.minecraft.network.chat.Component.translatable("message.modtek.transfer.broken"));
            }
            if (be.hasChassis()) {
                Containers.dropItemStack(level, pos.getX() + 0.5, pos.getY() + 0.5, pos.getZ() + 0.5,
                        new ItemStack(ModItems.ANDROID_CHASSIS.get()));
                be.consumeChassis();
            }
        }
        super.onRemove(state, level, pos, newState, moving);
    }

    @Override
    public void appendHoverText(ItemStack stack, @Nullable BlockGetter level, List<Component> tip, TooltipFlag flag) {
        tip.add(Component.translatable("tooltip.modtek.advanced_surgery_station").withStyle(ChatFormatting.AQUA));
        tip.add(Component.translatable("tooltip.modtek.advanced_surgery_station.use").withStyle(ChatFormatting.GRAY));
    }
}
