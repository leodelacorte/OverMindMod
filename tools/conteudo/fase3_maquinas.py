"""Itens 23 a 26: tambor, plataforma de transporte, motor atomizado, ima, bastao, gancho. Java + assets."""
import os
from PIL import Image, ImageDraw
from lib import *

# ================================================================= Java
java("core/logistics/ItemDrumBlockEntity.java", '''
package com.modtek.core.logistics;

import com.modtek.core.ModBlockEntities;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraftforge.common.capabilities.Capability;
import net.minecraftforge.common.capabilities.ForgeCapabilities;
import net.minecraftforge.common.util.LazyOptional;
import net.minecraftforge.items.IItemHandler;

import javax.annotation.Nonnull;
import javax.annotation.Nullable;

/** Tambor: um tipo de item so, em grande quantidade (64 ou 512 pilhas). O conteudo vai junto ao quebrar. */
public class ItemDrumBlockEntity extends BlockEntity implements IItemHandler {
    private ItemStack type = ItemStack.EMPTY;
    private int count;
    private LazyOptional<IItemHandler> cap = LazyOptional.of(() -> this);

    public ItemDrumBlockEntity(BlockPos pos, BlockState state) {
        super(ModBlockEntities.ITEM_DRUM.get(), pos, state);
    }

    public int count() { return count; }
    public ItemStack type() { return type; }

    public int capacity() {
        int stacks = ((ItemDrumBlock) getBlockState().getBlock()).stacks;
        return stacks * (type.isEmpty() ? 64 : type.getMaxStackSize());
    }

    private void changed() {
        setChanged();
        if (level != null) level.updateNeighbourForOutputSignal(worldPosition, getBlockState().getBlock());
    }

    @Override public int getSlots() { return 1; }

    @Nonnull
    @Override
    public ItemStack getStackInSlot(int slot) {
        return count <= 0 ? ItemStack.EMPTY : type.copyWithCount(count);
    }

    @Nonnull
    @Override
    public ItemStack insertItem(int slot, @Nonnull ItemStack stack, boolean simulate) {
        if (stack.isEmpty() || !isItemValid(slot, stack)) return stack;
        if (count > 0 && !ItemStack.isSameItemSameTags(type, stack)) return stack;
        int room = ((ItemDrumBlock) getBlockState().getBlock()).stacks * stack.getMaxStackSize() - count;
        int moved = Math.min(room, stack.getCount());
        if (moved <= 0) return stack;
        if (!simulate) {
            if (count == 0) type = stack.copyWithCount(1);
            count += moved;
            changed();
        }
        return moved == stack.getCount() ? ItemStack.EMPTY : stack.copyWithCount(stack.getCount() - moved);
    }

    @Nonnull
    @Override
    public ItemStack extractItem(int slot, int amount, boolean simulate) {
        int moved = Math.min(amount, Math.min(count, type.getMaxStackSize()));
        if (moved <= 0) return ItemStack.EMPTY;
        ItemStack out = type.copyWithCount(moved);
        if (!simulate) {
            count -= moved;
            if (count == 0) type = ItemStack.EMPTY;
            changed();
        }
        return out;
    }

    @Override public int getSlotLimit(int slot) { return capacity(); }

    @Override
    public boolean isItemValid(int slot, @Nonnull ItemStack stack) {
        return stack.getTagElement("BlockEntityTag") == null;      // nada de tambor/cubo cheio dentro de tambor
    }

    public int signal() {
        return count == 0 ? 0 : 1 + (int) (14L * count / capacity());
    }

    @Override
    protected void saveAdditional(CompoundTag tag) {
        super.saveAdditional(tag);
        if (count > 0) {
            tag.put("Type", type.save(new CompoundTag()));
            tag.putInt("Count", count);
        }
    }

    @Override
    public void load(CompoundTag tag) {
        super.load(tag);
        type = ItemStack.of(tag.getCompound("Type"));
        count = type.isEmpty() ? 0 : tag.getInt("Count");
    }

    @Nonnull
    @Override
    public <T> LazyOptional<T> getCapability(@Nonnull Capability<T> c, @Nullable Direction side) {
        return c == ForgeCapabilities.ITEM_HANDLER ? cap.cast() : super.getCapability(c, side);
    }

    @Override public void invalidateCaps() { super.invalidateCaps(); cap.invalidate(); }
    @Override public void reviveCaps() { super.reviveCaps(); cap = LazyOptional.of(() -> this); }
}
''')

java("core/logistics/ItemDrumBlock.java", '''
package com.modtek.core.logistics;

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
import net.minecraft.world.level.block.EntityBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.loot.LootParams;
import net.minecraft.world.level.storage.loot.parameters.LootContextParams;
import net.minecraft.world.phys.BlockHitResult;

import javax.annotation.Nullable;
import java.util.List;

/** Tambor de Armazenamento. Com item na mao: guarda. Mao vazia: tira uma pilha. Agachado de mao vazia: conta. */
public class ItemDrumBlock extends Block implements EntityBlock {
    public final int stacks;

    public ItemDrumBlock(Properties props, int stacks) {
        super(props);
        this.stacks = stacks;
    }

    @Override
    @SuppressWarnings("deprecation")
    public InteractionResult use(BlockState state, Level level, BlockPos pos, Player player, InteractionHand hand, BlockHitResult hit) {
        if (!(level.getBlockEntity(pos) instanceof ItemDrumBlockEntity be)) return InteractionResult.PASS;
        if (level.isClientSide) return InteractionResult.SUCCESS;
        ItemStack held = player.getItemInHand(hand);
        if (!held.isEmpty()) {
            player.setItemInHand(hand, be.insertItem(0, held.copy(), false));
        } else if (!player.isShiftKeyDown()) {
            ItemStack out = be.extractItem(0, 64, false);
            if (!out.isEmpty()) player.getInventory().placeItemBackInInventory(out);
        }
        player.displayClientMessage(be.count() == 0 ? Component.translatable("message.modtek.drum.empty")
                : Component.translatable("message.modtek.drum.count", be.type().getHoverName(), be.count(), be.capacity()), true);
        return InteractionResult.CONSUME;
    }

    @Override
    @SuppressWarnings("deprecation")
    public List<ItemStack> getDrops(BlockState state, LootParams.Builder params) {
        ItemStack stack = new ItemStack(this);
        if (params.getOptionalParameter(LootContextParams.BLOCK_ENTITY) instanceof ItemDrumBlockEntity be && be.count() > 0) {
            be.saveToItem(stack);
        }
        return List.of(stack);
    }

    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new ItemDrumBlockEntity(pos, state);
    }

    @Override
    @SuppressWarnings("deprecation")
    public boolean hasAnalogOutputSignal(BlockState state) { return true; }

    @Override
    @SuppressWarnings("deprecation")
    public int getAnalogOutputSignal(BlockState state, Level level, BlockPos pos) {
        return level.getBlockEntity(pos) instanceof ItemDrumBlockEntity be ? be.signal() : 0;
    }

    @Override
    public void appendHoverText(ItemStack stack, @Nullable BlockGetter level, List<Component> tip, TooltipFlag flag) {
        tip.add(Component.translatable("tooltip.modtek.drum", stacks).withStyle(ChatFormatting.GRAY));
        var tag = stack.getTagElement("BlockEntityTag");
        if (tag != null) {
            ItemStack type = ItemStack.of(tag.getCompound("Type"));
            if (!type.isEmpty()) tip.add(Component.literal(tag.getInt("Count") + "x ").append(type.getHoverName()).withStyle(ChatFormatting.AQUA));
        }
    }
}
''')

java("core/transport/TransportPadBlockEntity.java", '''
package com.modtek.core.transport;

import com.modtek.core.ModBlockEntities;
import com.modtek.core.machine.UpgradeItem;
import com.modtek.core.machine.UtilityMachine;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraftforge.items.ItemHandlerHelper;

import javax.annotation.Nullable;
import java.util.HashSet;
import java.util.Set;
import java.util.UUID;

/**
 * Plataforma de Transporte: liga-se a outra da mesma dimensao (chave inglesa). Jogador agachado em cima viaja;
 * o que entra nos 9 slots de cima sai nos 9 de baixo da outra. Custa FE pela distancia.
 */
public class TransportPadBlockEntity extends UtilityMachine {
    public static final int CAPACITY = 500_000, BASE_FE = 2_000, FE_PER_BLOCK = 10, SEND = 9;

    @Nullable
    private BlockPos link;
    /** Quem acabou de chegar: so viaja de novo depois de levantar ou sair de cima. */
    private final Set<UUID> arrived = new HashSet<>();

    public TransportPadBlockEntity(BlockPos pos, BlockState state) {
        super(ModBlockEntities.TRANSPORT_PAD.get(), pos, state, "transport_pad", SEND * 2, CAPACITY, 20_000);
    }

    @Nullable
    public BlockPos link() { return link; }

    public void setLink(@Nullable BlockPos other) {
        link = other == null ? null : other.immutable();
        setChanged();
    }

    public int travelCost() {
        return link == null ? 0 : BASE_FE + (int) Math.min(100_000, Math.sqrt(link.distSqr(worldPosition))) * FE_PER_BLOCK;
    }

    @Override protected boolean canInsert(int slot) { return slot < SEND; }
    @Override protected boolean canExtract(int slot) { return slot >= SEND; }
    @Override public boolean accepts(UpgradeItem.Type t) { return false; }

    @Override
    protected Status work(ServerLevel level) {
        AABB above = new AABB(worldPosition.above());
        var players = level.getEntitiesOfClass(Player.class, above, p -> !p.isSpectator());
        arrived.removeIf(id -> players.stream().noneMatch(p -> p.getUUID().equals(id) && p.isShiftKeyDown()));
        if (link == null) return Status.NO_TARGET;
        var waiting = players.stream().filter(p -> p.isShiftKeyDown() && !arrived.contains(p.getUUID())).findFirst();
        boolean cargo = false;
        for (int i = 0; i < SEND; i++) cargo |= !items.getStackInSlot(i).isEmpty();
        boolean cargoTick = cargo && level.getGameTime() % 20 == 0;
        if (waiting.isEmpty() && !cargoTick) return Status.IDLE;
        level.getChunkAt(link);                                     // carrega o destino
        if (!(level.getBlockEntity(link) instanceof TransportPadBlockEntity other)) {
            setLink(null);
            return Status.NO_TARGET;
        }
        int cost = travelCost();
        if (waiting.isPresent()) {
            if (!level.getBlockState(link.above()).getCollisionShape(level, link.above()).isEmpty()
                    || !level.getBlockState(link.above(2)).getCollisionShape(level, link.above(2)).isEmpty()) return Status.BLOCKED;
            if (!energy.consume(cost)) return Status.NO_POWER;
            Player p = waiting.get();
            other.arrived.add(p.getUUID());
            p.teleportTo(link.getX() + 0.5, link.getY() + 0.25, link.getZ() + 0.5);
            level.playSound(null, link, SoundEvents.ENDERMAN_TELEPORT, SoundSource.BLOCKS, 0.6f, 1.4f);
        }
        if (cargoTick) {
            for (int i = 0; i < SEND; i++) {
                ItemStack stack = items.getStackInSlot(i);
                if (stack.isEmpty()) continue;
                ItemStack rest = stack.copy();
                for (int s = SEND; s < SEND * 2 && !rest.isEmpty(); s++) rest = other.items.insertItem(s, rest, false);
                if (rest.getCount() == stack.getCount()) continue;                 // destino cheio
                if (!energy.consume(cost)) return Status.NO_POWER;
                items.setStackInSlot(i, rest);
                return Status.WORKING;                                             // uma pilha por viagem
            }
            return Status.FULL;
        }
        return Status.WORKING;
    }

    @Override
    protected void saveAdditional(CompoundTag tag) {
        super.saveAdditional(tag);
        if (link != null) tag.putLong("Link", link.asLong());
    }

    @Override
    public void load(CompoundTag tag) {
        super.load(tag);
        link = tag.contains("Link") ? BlockPos.of(tag.getLong("Link")) : null;
    }
}
''')

UTIL_BLOCK = '''
    @Nullable
    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new %(be)s(pos, state);
    }

    @Nullable
    @Override
    public <T extends BlockEntity> BlockEntityTicker<T> getTicker(Level level, BlockState state, BlockEntityType<T> type) {
        if (type != ModBlockEntities.%(t)s.get()) return null;
        return level.isClientSide
                ? (lvl, p, st, be) -> ((%(be)s) be).clientTick()
                : (lvl, p, st, be) -> ((%(be)s) be).serverTick(lvl);
    }

    @Override
    public void setPlacedBy(Level level, BlockPos pos, BlockState state, @Nullable LivingEntity by, ItemStack stack) {
        UtilityMachine.placed(level, pos, by);
    }

    @Override
    @SuppressWarnings("deprecation")
    public void onRemove(BlockState state, Level level, BlockPos pos, BlockState now, boolean moved) {
        if (!state.is(now.getBlock()) && level.getBlockEntity(pos) instanceof UtilityMachine m) m.dropContents();
        super.onRemove(state, level, pos, now, moved);
    }

    @Override
    @SuppressWarnings("deprecation")
    public boolean hasAnalogOutputSignal(BlockState state) { return true; }

    @Override
    @SuppressWarnings("deprecation")
    public int getAnalogOutputSignal(BlockState state, Level level, BlockPos pos) { return UtilityMachine.comparator(level, pos); }

    @Override
    public void appendHoverText(ItemStack stack, @Nullable BlockGetter level, List<Component> tip, TooltipFlag flag) {
        tip.add(Component.translatable("tooltip.modtek.%(id)s").withStyle(ChatFormatting.GRAY));
    }
}
'''
IMPORTS = '''
import com.modtek.core.ModBlockEntities;
import com.modtek.core.machine.UtilityMachine;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.EntityBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityTicker;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;

import javax.annotation.Nullable;
import java.util.List;
'''

java("core/transport/TransportPadBlock.java", '''
package com.modtek.core.transport;
''' + IMPORTS + '''import com.modtek.core.item.EngineeringWrenchItem;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;

/** Bloco baixo da Plataforma de Transporte. Chave inglesa: marca uma e clica na outra para ligar as duas. */
public class TransportPadBlock extends Block implements EntityBlock {
    private static final VoxelShape SHAPE = Block.box(0, 0, 0, 16, 4, 16);

    public TransportPadBlock(Properties props) {
        super(props);
    }

    @Override
    @SuppressWarnings("deprecation")
    public VoxelShape getShape(BlockState s, BlockGetter l, BlockPos at, CollisionContext c) { return SHAPE; }

    @Override
    @SuppressWarnings("deprecation")
    public InteractionResult use(BlockState state, Level level, BlockPos pos, Player player, InteractionHand hand, BlockHitResult hit) {
        ItemStack held = player.getItemInHand(hand);
        if (!(held.getItem() instanceof EngineeringWrenchItem)) {
            UtilityMachine.open(level, pos, player);
            return InteractionResult.sidedSuccess(level.isClientSide);
        }
        if (level.isClientSide) return InteractionResult.SUCCESS;
        if (!(level.getBlockEntity(pos) instanceof TransportPadBlockEntity here)) return InteractionResult.PASS;
        var tag = held.getOrCreateTag();
        String dim = level.dimension().location().toString();
        BlockPos other = tag.contains("PadPos") && dim.equals(tag.getString("PadDim")) ? BlockPos.of(tag.getLong("PadPos")) : null;
        if (other != null && !other.equals(pos) && level.getBlockEntity(other) instanceof TransportPadBlockEntity there) {
            here.setLink(other);
            there.setLink(pos);
            tag.remove("PadPos");
            player.displayClientMessage(Component.translatable("message.modtek.pad.linked", here.travelCost()), true);
        } else {
            tag.putLong("PadPos", pos.asLong());
            tag.putString("PadDim", dim);
            player.displayClientMessage(Component.translatable("message.modtek.pad.marked"), true);
        }
        return InteractionResult.CONSUME;
    }
''' + UTIL_BLOCK % dict(be="TransportPadBlockEntity", t="TRANSPORT_PAD", id="transport_pad"))

java("machines/engine/AtomizedEngineBlockEntity.java", '''
package com.modtek.machines.engine;

import com.modtek.core.ModBlockEntities;
import com.modtek.core.ModItems;
import com.modtek.core.energy.EnergyCableNetwork;
import com.modtek.core.machine.UpgradeItem;
import com.modtek.core.machine.UtilityMachine;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraftforge.energy.IEnergyStorage;

/**
 * Motor de Combustivel Atomizado (docs/GERADORES_ENERGIA.md, gerador 3). So aceita po atomizado (Martelo
 * Ressonante) e precisa do escapamento livre atras. 140 FE/t; com po purificado, 280 FE/t.
 */
public class AtomizedEngineBlockEntity extends UtilityMachine {
    public static final int CAPACITY = 100_000, FE_PLAIN = 140, FE_PURE = 280, BURN = 200, PUSH = 1_000;

    private int burn, rate;

    public AtomizedEngineBlockEntity(BlockPos pos, BlockState state) {
        super(ModBlockEntities.ATOMIZED_ENGINE.get(), pos, state, "atomized_engine", 1, CAPACITY, 0);
    }

    private static int output(ItemStack s) {
        return s.is(ModItems.ATOMIZED_FUEL.get()) ? FE_PLAIN : s.is(ModItems.PURE_FUEL.get()) ? FE_PURE : 0;
    }

    @Override protected boolean validItem(int slot, ItemStack s) { return output(s) > 0; }
    @Override protected boolean canExtract(int slot) { return false; }
    @Override public boolean accepts(UpgradeItem.Type t) { return false; }
    @Override public boolean hasInfo() { return true; }
    @Override public int info(int i) { return i == 0 ? (burn > 0 ? rate : 0) : burn / 20; }

    private Direction back() {
        return getBlockState().getValue(AtomizedEngineBlock.FACING).getOpposite();
    }

    @Override
    protected void alwaysTick(ServerLevel level) {                       // entrega o que ja gerou, queimando ou nao
        for (Direction d : Direction.values()) {
            if (energy.getEnergyStored() <= 0) return;
            if (d == back()) continue;
            IEnergyStorage sink = EnergyCableNetwork.findSink(level, worldPosition, d);
            if (sink == null) continue;
            int moved = sink.receiveEnergy(Math.min(PUSH, energy.getEnergyStored()), false);
            if (moved > 0) energy.consume(moved);
        }
    }

    @Override
    protected Status work(ServerLevel level) {
        BlockPos exhaust = worldPosition.relative(back());
        if (!level.getBlockState(exhaust).getCollisionShape(level, exhaust).isEmpty()) return Status.BLOCKED;
        if (energy.getEnergyStored() + FE_PURE > CAPACITY) return Status.FULL;
        if (burn <= 0) {
            ItemStack fuel = items.getStackInSlot(0);
            int fe = output(fuel);
            if (fe == 0) return Status.NO_INPUT;
            rate = fe;
            burn = BURN;
            items.extractItem(0, 1, false);
        }
        burn--;
        energy.setStored(energy.getEnergyStored() + rate);
        if (level.getGameTime() % 5 == 0) {
            level.sendParticles(ParticleTypes.SMOKE, exhaust.getX() + 0.5, exhaust.getY() + 0.4, exhaust.getZ() + 0.5, 2, 0.1, 0.1, 0.1, 0.01);
        }
        return Status.WORKING;
    }

    @Override
    protected void saveAdditional(CompoundTag tag) {
        super.saveAdditional(tag);
        tag.putInt("Burn", burn);
        tag.putInt("Rate", rate);
    }

    @Override
    public void load(CompoundTag tag) {
        super.load(tag);
        burn = tag.getInt("Burn");
        rate = tag.getInt("Rate");
    }
}
''')

java("machines/engine/AtomizedEngineBlock.java", '''
package com.modtek.machines.engine;
''' + IMPORTS + '''import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.HorizontalDirectionalBlock;
import net.minecraft.world.level.block.state.StateDefinition;

public class AtomizedEngineBlock extends HorizontalDirectionalBlock implements EntityBlock {
    public AtomizedEngineBlock(Properties props) {
        super(props);
        registerDefaultState(stateDefinition.any().setValue(FACING, net.minecraft.core.Direction.NORTH));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> b) { b.add(FACING); }

    @Override
    public BlockState getStateForPlacement(BlockPlaceContext c) {
        return defaultBlockState().setValue(FACING, c.getHorizontalDirection().getOpposite());
    }

    @Override
    @SuppressWarnings("deprecation")
    public InteractionResult use(BlockState state, Level level, BlockPos pos, Player player, InteractionHand hand, BlockHitResult hit) {
        UtilityMachine.open(level, pos, player);
        return InteractionResult.sidedSuccess(level.isClientSide);
    }
''' + UTIL_BLOCK % dict(be="AtomizedEngineBlockEntity", t="ATOMIZED_ENGINE", id="atomized_engine"))

java("core/item/FeItem.java", '''
package com.modtek.core.item;

import com.modtek.core.energy.EnergyCubeBlockEntity;
import net.minecraft.ChatFormatting;
import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.Level;
import net.minecraftforge.common.capabilities.Capability;
import net.minecraftforge.common.capabilities.ForgeCapabilities;
import net.minecraftforge.common.capabilities.ICapabilityProvider;
import net.minecraftforge.common.util.LazyOptional;
import net.minecraftforge.energy.IEnergyStorage;

import javax.annotation.Nonnull;
import javax.annotation.Nullable;
import java.util.List;

/** Base das ferramentas a FE: nasce descarregada e carrega clicando num Cubo de Energia com ela na mao. */
public class FeItem extends Item {
    public final int capacity;

    public FeItem(int capacity) {
        super(new Properties().stacksTo(1));
        this.capacity = capacity;
    }

    public static int energy(ItemStack s) {
        CompoundTag t = s.getTag();
        return t == null ? 0 : t.getInt("Energy");
    }

    /** Gasta {@code fe} se houver. */
    public static boolean use(ItemStack s, int fe) {
        int have = energy(s);
        if (have < fe) return false;
        s.getOrCreateTag().putInt("Energy", have - fe);
        return true;
    }

    @Override
    public ICapabilityProvider initCapabilities(ItemStack stack, @Nullable CompoundTag nbt) {
        IEnergyStorage storage = new IEnergyStorage() {
            @Override public int receiveEnergy(int max, boolean simulate) {
                int add = Math.max(0, Math.min(capacity - energy(stack), max));
                if (!simulate && add > 0) stack.getOrCreateTag().putInt("Energy", energy(stack) + add);
                return add;
            }
            @Override public int extractEnergy(int max, boolean simulate) { return 0; }
            @Override public int getEnergyStored() { return energy(stack); }
            @Override public int getMaxEnergyStored() { return capacity; }
            @Override public boolean canExtract() { return false; }
            @Override public boolean canReceive() { return true; }
        };
        return new ICapabilityProvider() {
            private final LazyOptional<IEnergyStorage> opt = LazyOptional.of(() -> storage);
            @Nonnull @Override public <T> LazyOptional<T> getCapability(@Nonnull Capability<T> cap, @Nullable Direction side) {
                return cap == ForgeCapabilities.ENERGY ? opt.cast() : LazyOptional.empty();
            }
        };
    }

    @Override public boolean isBarVisible(ItemStack s) { return true; }
    @Override public int getBarWidth(ItemStack s) { return Math.round(13f * energy(s) / capacity); }
    @Override public int getBarColor(ItemStack s) { return 0xFF9F1C; }

    @Override
    public void appendHoverText(ItemStack s, @Nullable Level level, List<Component> tip, TooltipFlag flag) {
        tip.add(Component.translatable(getDescriptionId() + ".tip").withStyle(ChatFormatting.GRAY));
        tip.add(Component.translatable("text.modtek.multitool.energy", EnergyCubeBlockEntity.formatFe(energy(s))).withStyle(ChatFormatting.AQUA));
    }
}
''')

java("core/item/CoilMagnetItem.java", '''
package com.modtek.core.item;

import net.minecraft.network.chat.Component;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;

/** Ima de Bobina: ligado, puxa os itens soltos num raio de 6 blocos. 2 FE por tick puxando. */
public class CoilMagnetItem extends FeItem {
    public static final int RADIUS = 6, FE_PER_TICK = 2;

    public CoilMagnetItem() {
        super(100_000);
    }

    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        ItemStack s = player.getItemInHand(hand);
        if (!level.isClientSide) {
            boolean on = !s.getOrCreateTag().getBoolean("On");
            s.getOrCreateTag().putBoolean("On", on);
            player.displayClientMessage(Component.translatable(on ? "message.modtek.magnet.on" : "message.modtek.magnet.off"), true);
        }
        return InteractionResultHolder.sidedSuccess(s, level.isClientSide);
    }

    @Override
    public boolean isFoil(ItemStack s) {
        return s.hasTag() && s.getTag().getBoolean("On");
    }

    @Override
    public void inventoryTick(ItemStack s, Level level, Entity holder, int slot, boolean selected) {
        if (level.isClientSide || !isFoil(s) || !(holder instanceof Player p) || p.isShiftKeyDown()) return;
        var near = level.getEntitiesOfClass(ItemEntity.class, p.getBoundingBox().inflate(RADIUS), e -> !e.hasPickUpDelay());
        if (near.isEmpty() || !use(s, FE_PER_TICK)) return;
        for (ItemEntity e : near) {
            e.setDeltaMovement(p.position().add(0, 0.5, 0).subtract(e.position()).normalize().scale(0.45));
            e.hurtMarked = true;
        }
    }
}
''')

java("core/item/ShockBatonItem.java", '''
package com.modtek.core.item;

import com.modtek.core.ModParticles;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;

/** Bastao de Choque: cada golpe carregado da 6 de dano extra e atordoa. 800 FE por golpe. */
public class ShockBatonItem extends FeItem {
    public static final int FE_PER_HIT = 800;
    public static final float DAMAGE = 6f;

    public ShockBatonItem() {
        super(200_000);
    }

    @Override
    public boolean hurtEnemy(ItemStack s, LivingEntity target, LivingEntity attacker) {
        if (attacker.level() instanceof ServerLevel level && use(s, FE_PER_HIT)) {
            target.invulnerableTime = 0;
            target.hurt(attacker instanceof Player p ? level.damageSources().playerAttack(p) : level.damageSources().mobAttack(attacker), DAMAGE);
            target.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 40, 2));
            level.sendParticles(ModParticles.ARC_SPARK.get(), target.getX(), target.getY() + 1, target.getZ(), 12, 0.3, 0.4, 0.3, 0.05);
        }
        return true;
    }
}
''')

java("core/item/GrappleHookItem.java", '''
package com.modtek.core.item;

import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

/** Gancho de Cabo: clique num bloco a ate 32 para ser puxado. 500 FE por disparo. */
public class GrappleHookItem extends FeItem {
    public static final int RANGE = 32, FE_PER_SHOT = 500;

    public GrappleHookItem() {
        super(100_000);
    }

    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        ItemStack s = player.getItemInHand(hand);
        Vec3 eye = player.getEyePosition();
        BlockHitResult hit = level.clip(new ClipContext(eye, eye.add(player.getLookAngle().scale(RANGE)),
                ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, player));
        if (hit.getType() != HitResult.Type.BLOCK || (!player.isCreative() && !use(s, FE_PER_SHOT))) return InteractionResultHolder.fail(s);
        Vec3 to = hit.getLocation().subtract(player.position());
        player.setDeltaMovement(to.normalize().scale(Math.min(2.4, 0.6 + to.length() * 0.07)).add(0, 0.2, 0));
        player.fallDistance = 0;
        player.getCooldowns().addCooldown(this, 20);
        level.playSound(null, player.blockPosition(), SoundEvents.FISHING_BOBBER_RETRIEVE, SoundSource.PLAYERS, 0.8f, 0.6f);
        return InteractionResultHolder.sidedSuccess(s, level.isClientSide);
    }
}
''')

# ---------------------------------------------------------------- carregar item no Cubo de Energia
C = "core/energy/EnergyCubeBlock.java"
sub(C, """        if (!level.isClientSide && level.getBlockEntity(pos) instanceof EnergyCubeBlockEntity be) {
            int pct""", """        if (!level.isClientSide && level.getBlockEntity(pos) instanceof EnergyCubeBlockEntity be) {
            chargeHeld(be, player.getItemInHand(hand));
            int pct""")
sub(C, """    @Override
    public void appendHoverText(""", """    /** Passa FE do cubo para a ferramenta que o jogador esta segurando. */
    private static void chargeHeld(EnergyCubeBlockEntity be, ItemStack held) {
        if (held.isEmpty() || held.getItem() instanceof net.minecraft.world.item.BlockItem) return;
        be.getCapability(net.minecraftforge.common.capabilities.ForgeCapabilities.ENERGY, null).ifPresent(from ->
                held.getCapability(net.minecraftforge.common.capabilities.ForgeCapabilities.ENERGY).ifPresent(to -> {
                    for (int i = 0; i < 1000; i++) {                       // o cubo entrega em parcelas
                        int can = to.receiveEnergy(from.extractEnergy(Integer.MAX_VALUE, true), true);
                        if (can <= 0) break;
                        to.receiveEnergy(from.extractEnergy(can, false), false);
                    }
                }));
    }

    @Override
    public void appendHoverText(""")

# ================================================================= registro
B = ["ITEM_DRUM", "ITEM_DRUM_LARGE", "TRANSPORT_PAD", "ATOMIZED_ENGINE"]
sub("core/ModBlocks.java", "    public static final RegistryObject<com.modtek.core.logistics.ItemPipeBlock> ITEM_PIPE =", """    public static final RegistryObject<com.modtek.core.logistics.ItemDrumBlock> ITEM_DRUM = BLOCKS.register("item_drum",
            () -> new com.modtek.core.logistics.ItemDrumBlock(BlockBehaviour.Properties.of().mapColor(MapColor.COLOR_GRAY).strength(2.5F, 8.0F).requiresCorrectToolForDrops().sound(SoundType.METAL), 64));
    public static final RegistryObject<com.modtek.core.logistics.ItemDrumBlock> ITEM_DRUM_LARGE = BLOCKS.register("item_drum_large",
            () -> new com.modtek.core.logistics.ItemDrumBlock(BlockBehaviour.Properties.of().mapColor(MapColor.COLOR_GRAY).strength(3.0F, 8.0F).requiresCorrectToolForDrops().sound(SoundType.METAL), 512));
    public static final RegistryObject<com.modtek.core.transport.TransportPadBlock> TRANSPORT_PAD = BLOCKS.register("transport_pad",
            () -> new com.modtek.core.transport.TransportPadBlock(BlockBehaviour.Properties.of().mapColor(MapColor.COLOR_BLACK).strength(3.0F, 8.0F).requiresCorrectToolForDrops().sound(SoundType.METAL).noOcclusion()));
    public static final RegistryObject<com.modtek.machines.engine.AtomizedEngineBlock> ATOMIZED_ENGINE = BLOCKS.register("atomized_engine",
            () -> new com.modtek.machines.engine.AtomizedEngineBlock(BlockBehaviour.Properties.of().mapColor(MapColor.COLOR_GRAY).strength(3.0F, 8.0F).requiresCorrectToolForDrops().sound(SoundType.METAL)));
    public static final RegistryObject<com.modtek.core.logistics.ItemPipeBlock> ITEM_PIPE =""")
sub("core/ModBlockEntities.java", "    public static final RegistryObject<BlockEntityType<com.modtek.core.logistics.ItemPipeBlockEntity>> ITEM_PIPE =", """    public static final RegistryObject<BlockEntityType<com.modtek.core.logistics.ItemDrumBlockEntity>> ITEM_DRUM = TYPES.register("item_drum",
            () -> BlockEntityType.Builder.of(com.modtek.core.logistics.ItemDrumBlockEntity::new, ModBlocks.ITEM_DRUM.get(), ModBlocks.ITEM_DRUM_LARGE.get()).build(null));
    public static final RegistryObject<BlockEntityType<com.modtek.core.transport.TransportPadBlockEntity>> TRANSPORT_PAD = TYPES.register("transport_pad",
            () -> BlockEntityType.Builder.of(com.modtek.core.transport.TransportPadBlockEntity::new, ModBlocks.TRANSPORT_PAD.get()).build(null));
    public static final RegistryObject<BlockEntityType<com.modtek.machines.engine.AtomizedEngineBlockEntity>> ATOMIZED_ENGINE = TYPES.register("atomized_engine",
            () -> BlockEntityType.Builder.of(com.modtek.machines.engine.AtomizedEngineBlockEntity::new, ModBlocks.ATOMIZED_ENGINE.get()).build(null));
    public static final RegistryObject<BlockEntityType<com.modtek.core.logistics.ItemPipeBlockEntity>> ITEM_PIPE =""")
decl = "".join("    public static final RegistryObject<BlockItem> %s = block(ModBlocks.%s);\n" % (b, b) for b in B)
decl += '    public static final RegistryObject<Item> ATOMIZED_FUEL = simple("atomized_fuel");\n    public static final RegistryObject<Item> PURE_FUEL = simple("pure_fuel");\n'
for name, cls in [("coil_magnet", "CoilMagnetItem"), ("shock_baton", "ShockBatonItem"), ("grapple_hook", "GrappleHookItem")]:
    decl += '    public static final RegistryObject<Item> %s = ITEMS.register("%s", com.modtek.core.item.%s::new);\n' % (name.upper(), name, cls)
sub("core/ModItems.java", "    private static RegistryObject<BlockItem> block(", decl + "\n    private static RegistryObject<BlockItem> block(")
NEW = B + ["ATOMIZED_FUEL", "PURE_FUEL", "COIL_MAGNET", "SHOCK_BATON", "GRAPPLE_HOOK"]
sub("core/ModCreativeTabs.java", "output.accept(ModItems.ITEM_PIPE.get());\n",
    "output.accept(ModItems.ITEM_PIPE.get());\n" + "".join("                output.accept(ModItems.%s.get());\n" % n for n in NEW))


# ================================================================= assets
def c(s):
    return tuple(int(s[i:i + 2], 16) for i in (0, 2, 4)) + (255,)


class Tex:
    def __init__(self, bg="4a5059"):
        self.im = Image.new("RGBA", (32, 32), c(bg) if bg else (0, 0, 0, 0))
        self.g = ImageDraw.Draw(self.im)

    def r(self, x0, y0, x1, y1, k):
        self.g.rectangle((x0, y0, x1 - 1, y1 - 1), fill=c(k))
        return self

    def plate(self, x0, y0, x1, y1, base="4a5059", inset=False):
        hi, lo = ("2b2e33", "6a727c") if inset else ("6a727c", "2b2e33")
        return self.r(x0, y0, x1, y1, base).r(x0, y0, x1, y0 + 1, hi).r(x0, y1 - 1, x1, y1, lo).r(x0, y0, x0 + 1, y1, hi).r(x1 - 1, y0, x1, y1, lo)

    def save(self, kind, name):
        self.im.save(os.path.join(A, "textures", kind, name + ".png"))


LAT, LATL, AMB, CIA = "c89b54", "eccb92", "ff9f1c", "35d6f0"
frame = lambda: Tex().plate(0, 0, 32, 32)
# motor
t = frame().plate(4, 4, 28, 28, "363a41", True)
for y in range(7, 25, 4):
    t.r(6, y, 26, y + 2, "6a727c")
t.r(13, 13, 19, 19, AMB).r(14, 14, 17, 17, "ffd9a0").save("block", "atomized_engine_front")
t = frame()
t.g.ellipse((6, 6, 25, 25), fill=c(LAT))
t.g.ellipse((10, 10, 21, 21), fill=c("14161a"))
t.save("block", "atomized_engine_back")
frame().plate(3, 8, 29, 24, "535a63").r(3, 14, 29, 18, LAT).r(3, 14, 29, 15, LATL).save("block", "atomized_engine_side")
t = frame().plate(6, 6, 26, 26, "363a41", True)
for x in (9, 15, 21):
    t.r(x, 8, x + 2, 24, "6a727c")
t.save("block", "atomized_engine_top")
# tambores
for name, band in (("item_drum", LAT), ("item_drum_large", CIA)):
    t = Tex("535a63")
    t.r(0, 0, 6, 32, "666e78").r(26, 0, 32, 32, "3a3f46")
    for y in (3, 24):
        t.r(0, y, 32, y + 5, band).r(0, y, 32, y + 1, "f1eee6" if band == CIA else LATL).r(0, y + 4, 32, y + 5, "2b2e33")
    t.plate(10, 11, 22, 21, "363a41", True).r(12, 14, 20, 18, band).save("block", name + "_side")
    Tex("4a5059").plate(0, 0, 32, 32).plate(5, 5, 27, 27, "535a63").r(13, 13, 19, 19, band).save("block", name + "_top")
# plataforma
t = Tex("363a41").plate(0, 0, 32, 32, "363a41")
t.g.ellipse((3, 3, 28, 28), fill=c("2b2e33"), outline=c(CIA), width=2)
t.g.ellipse((11, 11, 20, 20), fill=c("363a41"), outline=c(CIA), width=2)
for x, y in ((1, 1), (28, 1), (1, 28), (28, 28)):
    t.r(x, y, x + 3, y + 3, LAT)
t.save("block", "transport_pad_top")
Tex("4a5059").r(0, 24, 32, 32, "4a5059").r(0, 24, 32, 25, "6a727c").r(0, 27, 32, 29, CIA).r(0, 31, 32, 32, "2b2e33").save("block", "transport_pad_side")

# icones 32x32
for name, pal in (("atomized_fuel", ("3a2a1c", "6b4a2c", "a0713f")), ("pure_fuel", ("7a3c00", "c26a08", "ffb347"))):
    t = Tex(None)
    t.g.polygon([(3, 26), (10, 15), (16, 10), (22, 16), (28, 26)], fill=c(pal[1]))
    t.g.polygon([(10, 15), (16, 10), (18, 18), (12, 22)], fill=c(pal[2]))
    t.r(3, 26, 29, 28, pal[0])
    for x, y in ((7, 8), (24, 9), (20, 5)):
        t.r(x, y, x + 2, y + 2, pal[2])
    t.save("item", name)
t = Tex(None).r(6, 4, 12, 22, "c0392b").r(20, 4, 26, 22, "2f6fd6").r(6, 4, 12, 9, "e4e8ec").r(20, 4, 26, 9, "e4e8ec")
t.r(6, 20, 26, 27, "6a727c").r(6, 20, 26, 21, "aeb6c0").r(14, 22, 18, 25, LAT).save("item", "coil_magnet")
t = Tex(None)
t.g.line((5, 27, 14, 18), fill=c("2b2e33"), width=5)
t.g.line((14, 18, 25, 7), fill=c("aeb6c0"), width=3)
t.g.line((12, 20, 16, 16), fill=c(LAT), width=6)
for x, y in ((26, 4), (21, 6), (27, 10)):
    t.r(x, y, x + 2, y + 3, CIA)
t.save("item", "shock_baton")
t = Tex(None)
t.g.line((5, 27, 12, 20), fill=c("2b2e33"), width=6)
t.g.line((12, 20, 22, 10), fill=c("6a727c"), width=2)
for seg in (((22, 10), (28, 4)), ((22, 10), (20, 3)), ((22, 10), (29, 12))):
    t.g.line(seg, fill=c("aeb6c0"), width=2)
t.r(9, 18, 15, 24, LAT).save("item", "grapple_hook")

M = lambda n, o: wj(os.path.join(A, "models/block", n + ".json"), o)
I = lambda n, o: wj(os.path.join(A, "models/item", n + ".json"), o)
S = lambda n, o: wj(os.path.join(A, "blockstates", n + ".json"), o)
tx = lambda s: "modtek:block/" + s
rot = {"north": 0, "east": 90, "south": 180, "west": 270}


def box(a, b, faces):
    return {"from": a, "to": b, "faces": {f: {"texture": t} for f, t in faces.items()}}


FACES = ("north", "south", "east", "west", "up", "down")
M("atomized_engine", {"parent": "minecraft:block/block", "textures": {"f": tx("atomized_engine_front"), "b": tx("atomized_engine_back"),
  "s": tx("atomized_engine_side"), "t": tx("atomized_engine_top"), "particle": tx("atomized_engine_side")},
  "elements": [box([0, 0, 0], [16, 16, 15], {"north": "#f", "south": "#s", "east": "#s", "west": "#s", "up": "#t", "down": "#t"}),
               box([4, 4, 15], [12, 12, 16], {"south": "#b", "east": "#s", "west": "#s", "up": "#s", "down": "#s"})]})
S("atomized_engine", {"variants": {"facing=" + f: ({"model": tx("atomized_engine"), "y": y} if y else {"model": tx("atomized_engine")}) for f, y in rot.items()}})
for n in ("item_drum", "item_drum_large"):
    faces = {f: ("#top" if f in ("up", "down") else "#side") for f in FACES}
    M(n, {"parent": "minecraft:block/block", "textures": {"side": tx(n + "_side"), "top": tx(n + "_top"), "particle": tx(n + "_side")},
          "elements": [box([1, 0, 3], [15, 16, 13], faces), box([3, 0, 1], [13, 16, 15], faces)]})
    S(n, {"variants": {"": {"model": tx(n)}}})
M("transport_pad", {"parent": "minecraft:block/block", "textures": {"top": tx("transport_pad_top"), "side": tx("transport_pad_side"), "particle": tx("transport_pad_top")},
  "elements": [box([0, 0, 0], [16, 4, 16], {f: ("#top" if f in ("up", "down") else "#side") for f in FACES})]})
S("transport_pad", {"variants": {"": {"model": tx("transport_pad")}}})
ids = [b.lower() for b in B]
for n in ids:
    I(n, {"parent": tx(n)})
    if not n.startswith("item_drum"):
        wj(os.path.join(D, "loot_tables/blocks", n + ".json"), {"type": "minecraft:block", "pools": [
            {"rolls": 1, "entries": [{"type": "minecraft:item", "name": "modtek:" + n}], "conditions": [{"condition": "minecraft:survives_explosion"}]}]})
for n in ("atomized_fuel", "pure_fuel", "coil_magnet", "shock_baton", "grapple_hook"):
    held = n in ("shock_baton", "grapple_hook")
    I(n, {"parent": "minecraft:item/" + ("handheld" if held else "generated"), "textures": {"layer0": "modtek:item/" + n}})
tag = os.path.join(RES, "data/minecraft/tags/blocks/mineable/pickaxe.json")
t = json.load(open(tag, encoding="utf-8"))
t["values"] += ["modtek:" + i for i in ids if "modtek:" + i not in t["values"]]
wj(tag, t)

# ================================================================= receitas e textos
bench("item_drum", ["P P", "PCP", "PPP"], dict(P="iron_plate", C="minecraft:barrel"))
bench("item_drum_large", ["PRP", "PDP", "PRP"], dict(P="steel_plate", R="reinforced_steel_beam", D="item_drum"))
bench("transport_pad", ["EDE", "PAP"], dict(E="minecraft:ender_pearl", D="circuit_die", P="titanium_plate", A="armored_bearing"))
bench("atomized_engine", ["PVP", "BSB", "PFP"], dict(P="iron_plate", V="steel_vent_grille", B="conductive_bushing", S="precision_shaft", F="minecraft:furnace"))
bench("coil_magnet", ["P P", "B B", "PRP"], dict(P="iron_plate", B="conductive_bushing", R="minecraft:redstone_block"))
bench("shock_baton", ["  S", " H ", "C  "], dict(S="copper_contact_strip", H="instrument_housing", C="hardened_shaft"))
bench("grapple_hook", [" CB", " SC", "P  "], dict(C="minecraft:chain", B="bearing_ring", S="precision_shaft", P="steel_plate"))
for fuel in ("coal", "charcoal"):
    wj(os.path.join(D, "recipes/resonant_crushing", "atomized_fuel_%s.json" % fuel), {"type": "modtek:resonant_crushing",
       "input": {"item": "minecraft:" + fuel}, "count": 1, "profile": "crush", "tier": 1, "time": 3, "result": {"item": "modtek:atomized_fuel", "count": 2}})
wj(os.path.join(D, "recipes/pure_fuel.json"), {"type": "minecraft:crafting_shapeless", "ingredients": [{"item": "modtek:atomized_fuel"},
   {"item": "modtek:atomized_fuel"}, {"item": "minecraft:blaze_powder"}], "result": {"item": "modtek:pure_fuel", "count": 2}})

lang({
    "block.modtek.item_drum": ("Tambor de Armazenamento", "Storage Drum"),
    "block.modtek.item_drum_large": ("Tambor de Armazenamento Reforçado", "Reinforced Storage Drum"),
    "block.modtek.transport_pad": ("Plataforma de Transporte", "Transport Pad"),
    "block.modtek.atomized_engine": ("Motor de Combustível Atomizado", "Atomized Fuel Engine"),
    "item.modtek.atomized_fuel": ("Pó Combustível Atomizado", "Atomized Fuel Dust"),
    "item.modtek.pure_fuel": ("Combustível Atomizado Puro", "Pure Atomized Fuel"),
    "item.modtek.coil_magnet": ("Ímã de Bobina", "Coil Magnet"),
    "item.modtek.shock_baton": ("Bastão de Choque", "Shock Baton"),
    "item.modtek.grapple_hook": ("Gancho de Cabo", "Cable Grapple"),
    "item.modtek.coil_magnet.tip": ("Clique liga/desliga · carregue clicando num Cubo de Energia", "Click to toggle · charge by clicking an Energy Cube"),
    "item.modtek.shock_baton.tip": ("Golpe com choque · carregue num Cubo de Energia", "Shocking hit · charge on an Energy Cube"),
    "item.modtek.grapple_hook.tip": ("Clique num bloco para ser puxado · carregue num Cubo de Energia", "Click a block to be pulled · charge on an Energy Cube"),
    "tooltip.modtek.drum": ("Um tipo de item, até %s pilhas. Mantém o conteúdo ao quebrar.", "One item type, up to %s stacks. Keeps contents when broken."),
    "tooltip.modtek.transport_pad": ("Ligue duas com a chave inglesa. Agache em cima para viajar.", "Link two with the wrench. Sneak on top to travel."),
    "tooltip.modtek.atomized_engine": ("Queima pó atomizado. O escapamento atrás precisa ficar livre.", "Burns atomized fuel. The rear exhaust must stay clear."),
    "message.modtek.drum.empty": ("Tambor vazio", "Drum is empty"),
    "message.modtek.drum.count": ("%s: %s de %s", "%s: %s of %s"),
    "message.modtek.pad.marked": ("Plataforma marcada. Clique na outra com a chave.", "Pad marked. Click the other one with the wrench."),
    "message.modtek.pad.linked": ("Plataformas ligadas: %s FE por viagem", "Pads linked: %s FE per trip"),
    "gui.modtek.machine.info.atomized_engine": ("Gerando %s FE/t · resta %s s", "Generating %s FE/t · %s s left"),
    "gui.modtek.machine.info.transport_pad": ("", ""),
})
