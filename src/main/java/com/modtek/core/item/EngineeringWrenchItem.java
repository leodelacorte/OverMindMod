package com.modtek.core.item;

import java.util.List;
import javax.annotation.Nonnull;
import javax.annotation.Nullable;

import com.modtek.ModTek;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.HorizontalDirectionalBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraftforge.registries.ForgeRegistries;

/**
 * Chave Inglesa de Engenharia (estilo Mekanism Configurator / Create Wrench):
 * - Clique direito: gira maquinas / cubos de energia.
 * - Agachar + Clique direito em blocos do ModTek: desmonta na hora preservando energia/fluido no item!
 */
public class EngineeringWrenchItem extends Item {
    public EngineeringWrenchItem() {
        super(new Properties().stacksTo(1));
    }

    @Nonnull
    @Override
    public InteractionResult useOn(UseOnContext ctx) {
        Level level = ctx.getLevel();
        BlockPos pos = ctx.getClickedPos();
        Player player = ctx.getPlayer();
        BlockState state = level.getBlockState(pos);
        if (player == null) return InteractionResult.PASS;
        if (state.getBlock() instanceof com.modtek.core.MultiCellBlock big) {                     // bloco de varias casas: vale pela mestra e nao gira
            if (!player.isShiftKeyDown()) return InteractionResult.PASS;
            pos = big.masterPos(state, pos);
            state = level.getBlockState(pos);
        }

        ResourceLocation id = ForgeRegistries.BLOCKS.getKey(state.getBlock());
        boolean isModTek = id != null && ModTek.MOD_ID.equals(id.getNamespace());

        // Configuracao do Braco Mecanico: clique no braco para iniciar, depois em baús/maquinas (agachar = destino)
        if (state.getBlock() instanceof com.modtek.automation.MechanicalArmBlock) {
            if (!level.isClientSide) {
                CompoundTag tag = ctx.getItemInHand().getOrCreateTag();
                tag.putLong("ArmPos", pos.asLong());
                player.displayClientMessage(Component.translatable("message.modtek.arm.selected",
                        pos.getX(), pos.getY(), pos.getZ()).withStyle(ChatFormatting.AQUA), true);
            }
            return InteractionResult.sidedSuccess(level.isClientSide);
        }
        CompoundTag wrenchTag = ctx.getItemInHand().getTag();
        if (wrenchTag != null && wrenchTag.contains("ArmPos")) {
            BlockPos armPos = BlockPos.of(wrenchTag.getLong("ArmPos"));
            BlockEntity targetBe = level.getBlockEntity(pos);
            if (targetBe != null && targetBe.getCapability(net.minecraftforge.common.capabilities.ForgeCapabilities.ITEM_HANDLER, null).isPresent()
                    && level.getBlockEntity(armPos) instanceof com.modtek.automation.MechanicalArmBlockEntity arm) {
                if (!level.isClientSide) {
                    boolean isDest = player.isShiftKeyDown();
                    int res = arm.toggleLink(pos, isDest);
                    if (res == 1) {
                        player.displayClientMessage(Component.translatable(
                                isDest ? "message.modtek.arm.linked_dst" : "message.modtek.arm.linked_src")
                                .withStyle(isDest ? ChatFormatting.GOLD : ChatFormatting.AQUA), true);
                    } else if (res == 0) {
                        player.displayClientMessage(Component.translatable("message.modtek.arm.unlinked")
                                .withStyle(ChatFormatting.GRAY), true);
                    } else if (res == -1) {
                        player.displayClientMessage(Component.translatable("message.modtek.arm.too_far")
                                .withStyle(ChatFormatting.RED), true);
                    } else {
                        player.displayClientMessage(Component.translatable("message.modtek.arm.full")
                                .withStyle(ChatFormatting.RED), true);
                    }
                }
                return InteractionResult.sidedSuccess(level.isClientSide);
            }
        }

        // Agachar + Clique direito: desmonta instantaneamente blocos do ModTek preservando NBT (energia/fluido)
        if (player.isShiftKeyDown() && isModTek) {
            BlockEntity be = level.getBlockEntity(pos);
            if (be instanceof com.modtek.surgery.CryoChamberBlockEntity cryo && cryo.hasBody()) {      // desmontar perderia o corpo de alguem
                player.displayClientMessage(Component.translatable("message.modtek.wrench.cryo_occupied").withStyle(ChatFormatting.RED), true);
                return InteractionResult.sidedSuccess(level.isClientSide);
            }
            if (!level.isClientSide) {
                ItemStack drop = new ItemStack(state.getBlock().asItem());
                if (be != null && (be instanceof com.modtek.core.energy.EnergyCubeBlockEntity
                        || be instanceof com.modtek.core.logistics.FluidTankBlockEntity)) {
                    CompoundTag saved = be.saveWithoutMetadata();
                    drop.getOrCreateTag().put("BlockEntityTag", saved);
                }
                else if (be != null) {                                                  // as outras maquinas levam a energia guardada
                    CompoundTag saved = be.saveWithoutMetadata();
                    if (saved.getInt("Energy") > 0) {
                        CompoundTag keep = new CompoundTag();
                        keep.putInt("Energy", saved.getInt("Energy"));
                        drop.getOrCreateTag().put("BlockEntityTag", keep);
                    }
                }
                if (be instanceof com.modtek.core.logistics.ItemDrumBlockEntity drum && drum.count() > 0) drum.saveToItem(drop);
                // sem removeBlockEntity antes: o onRemove de cada maquina precisa dela para soltar itens e modulos
                level.setBlock(pos, Blocks.AIR.defaultBlockState(), Block.UPDATE_ALL);
                if (!player.getInventory().add(drop)) player.drop(drop, false);
                level.playSound(null, pos, SoundEvents.ITEM_FRAME_REMOVE_ITEM, SoundSource.BLOCKS, 0.8f, 1.15f);
            }
            return InteractionResult.sidedSuccess(level.isClientSide);
        }

        // Clique direito normal: gira blocos com FACING horizontal
        if (state.hasProperty(HorizontalDirectionalBlock.FACING)) {
            if (!level.isClientSide) {
                Direction next = state.getValue(HorizontalDirectionalBlock.FACING).getClockWise();
                level.setBlock(pos, state.setValue(HorizontalDirectionalBlock.FACING, next), Block.UPDATE_ALL);
                level.playSound(null, pos, SoundEvents.DISPENSER_DISPENSE, SoundSource.BLOCKS, 0.5f, 1.4f);
            }
            return InteractionResult.sidedSuccess(level.isClientSide);
        }
        if (state.hasProperty(BlockStateProperties.FACING)) {
            if (!level.isClientSide) {
                Direction cur = state.getValue(BlockStateProperties.FACING);
                Direction next = Direction.values()[(cur.ordinal() + 1) % Direction.values().length];
                level.setBlock(pos, state.setValue(BlockStateProperties.FACING, next), Block.UPDATE_ALL);
                level.playSound(null, pos, SoundEvents.DISPENSER_DISPENSE, SoundSource.BLOCKS, 0.5f, 1.4f);
            }
            return InteractionResult.sidedSuccess(level.isClientSide);
        }
        return InteractionResult.PASS;
    }

    /** Agachar + clique esquerdo copia os ajustes da maquina; clique esquerdo cola em outra. Falso = segue como golpe normal. */
    public static boolean config(Player player, ItemStack wrench, BlockPos pos) {
        Level level = player.level();
        if (!(level.getBlockEntity(pos) instanceof com.modtek.core.machine.Configurable m)) return false;
        if (player.isShiftKeyDown()) {
            if (!level.isClientSide) {
                wrench.getOrCreateTag().put("Config", m.copyConfig());
                say(player, "message.modtek.wrench.copied", ChatFormatting.AQUA);
            }
            return true;
        }
        CompoundTag tag = wrench.getTag();
        if (tag == null || !tag.contains("Config")) return false;
        if (!level.isClientSide) {
            boolean ok = player.mayBuild() && m.pasteConfig(tag.getCompound("Config"));
            say(player, ok ? "message.modtek.wrench.pasted" : "message.modtek.wrench.no_match", ok ? ChatFormatting.GREEN : ChatFormatting.RED);
            if (ok) level.playSound(null, pos, SoundEvents.UI_BUTTON_CLICK.value(), SoundSource.BLOCKS, 0.4f, 1.5f);
        }
        return true;
    }

    private static void say(Player p, String key, ChatFormatting color) {
        p.displayClientMessage(Component.translatable(key).withStyle(color), true);
    }

    @net.minecraftforge.fml.common.Mod.EventBusSubscriber(modid = ModTek.MOD_ID)
    public static final class Clicks {
        @net.minecraftforge.eventbus.api.SubscribeEvent
        public static void onLeft(net.minecraftforge.event.entity.player.PlayerInteractEvent.LeftClickBlock e) {
            if (!(e.getItemStack().getItem() instanceof EngineeringWrenchItem) || e.getEntity().isSpectator()) return;
            boolean first = e.getAction() == net.minecraftforge.event.entity.player.PlayerInteractEvent.LeftClickBlock.Action.START;
            boolean ours = first ? config(e.getEntity(), e.getItemStack(), e.getPos())
                    : e.getEntity().level().getBlockEntity(e.getPos()) instanceof com.modtek.core.machine.Configurable
                    && (e.getEntity().isShiftKeyDown() || e.getItemStack().getTag() != null && e.getItemStack().getTag().contains("Config"));
            if (ours) e.setCanceled(true);
        }
    }

    @Override
    public void appendHoverText(ItemStack stack, @Nullable Level level, List<Component> tip, TooltipFlag flag) {
        tip.add(Component.translatable("text.modtek.wrench.rotate").withStyle(ChatFormatting.AQUA));
        tip.add(Component.translatable("text.modtek.wrench.dismantle").withStyle(ChatFormatting.GOLD));
        tip.add(Component.translatable("text.modtek.wrench.copy").withStyle(ChatFormatting.GREEN));
    }
}
