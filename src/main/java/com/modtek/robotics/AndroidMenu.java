package com.modtek.robotics;

import javax.annotation.Nullable;

import com.modtek.core.ModMenus;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.world.Container;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;

/**
 * Menu proprio do Androide Robotico:
 * - 9 slots reais da mochila interna (shift-click suportado!)
 * - Botoes clicaveis de modo (0..4) via clickMenuButton (sem pacote extra!)
 */
public class AndroidMenu extends AbstractContainerMenu {
    public static final int BACKPACK_SLOTS = AiAndroidEntity.BACKPACK_SIZE;

    @Nullable
    public final AiAndroidEntity android;
    private final Container bag;

    public AndroidMenu(int id, Inventory inv, FriendlyByteBuf buf) {
        this(id, inv, lookup(inv.player, buf));
    }

    /** O corpo em que o jogador esta: uma copia fora do mundo, que grava a mochila no proprio jogador a cada mudanca. */
    @Nullable
    private net.minecraft.nbt.CompoundTag worn;

    public static AndroidMenu ofBody(int id, Inventory inv) {
        AndroidMenu m = new AndroidMenu(id, inv, com.modtek.surgery.BodyUnit.build(inv.player, inv.player.level()));
        m.worn = com.modtek.surgery.BodyUnit.of(inv.player);
        m.android.backpack().addListener(c -> m.worn.put("Backpack", m.android.backpack().createTag()));
        return m;
    }

    /** No cliente: esta tela e a do corpo em uso? (a copia nao esta no mundo) */
    public boolean wearing() { return worn != null || android != null && android.level().isClientSide && android.level().getEntity(android.getId()) != android; }

    /** Botoes: 0 a 5 modos; 20 em diante minerar; 40 parar. */
    public static final int MINE = 20, STOP = 40;


    public AndroidMenu(int id, Inventory inv, @Nullable AiAndroidEntity android) {
        super(ModMenus.ANDROID.get(), id);
        this.android = android;
        this.bag = android != null ? android.backpack() : new SimpleContainer(BACKPACK_SLOTS);

        // 9 slots da mochila do Androide (1 linha centralizada)
        for (int i = 0; i < BACKPACK_SLOTS; i++) {
            addSlot(new Slot(bag, i, 8 + i * 18, 66));
        }
        // Inventario do jogador (3x9 + hotbar)
        for (int r = 0; r < 3; r++) {
            for (int c = 0; c < 9; c++) {
                addSlot(new Slot(inv, c + r * 9 + 9, 8 + c * 18, 96 + r * 18));
            }
        }
        for (int c = 0; c < 9; c++) {
            addSlot(new Slot(inv, c, 8 + c * 18, 154));
        }
    }

    @Nullable
    private static AiAndroidEntity lookup(Player player, FriendlyByteBuf buf) {
        int entityId = buf.readVarInt();
        if (entityId == -1) {
            AiAndroidEntity body = com.modtek.core.ModEntities.AI_ANDROID.get().create(player.level());
            net.minecraft.nbt.CompoundTag t = buf.readNbt();
            if (body != null && t != null) body.readAdditionalSaveData(t);
            return body;
        }
        Entity e = player.level().getEntity(entityId);
        return e instanceof AiAndroidEntity bot ? bot : null;
    }

    @Override
    public boolean clickMenuButton(Player player, int id) {
        if (android != null && player instanceof net.minecraft.server.level.ServerPlayer sp && (worn != null || id >= AiAndroidEntity.MODES)) {
            if (!stillValid(player)) return false;
            BodyOrders.Order o = id == STOP ? new BodyOrders.Order(null, 0, -2)
                    : id >= MINE && id < MINE + MineJob.Ore.values().length ? new BodyOrders.Order(MineJob.Ore.values()[id - MINE], MineJob.Ore.values()[id - MINE].amount, -1)
                    : id >= AiAndroidEntity.MODE_SENTINEL && id < AiAndroidEntity.MODES ? new BodyOrders.Order(null, 0, id) : null;
            if (o == null) return false;
            return BodyOrders.give(sp, o, worn != null ? null : android, line -> sp.displayClientMessage(line, false));
        }
        if (android != null && id >= 0 && id < AiAndroidEntity.MODES && !player.level().isClientSide) {
            android.setMode(id);
            var p = android.personality();
            player.displayClientMessage(p.prefix().append(p.modeLine(android.modeName())).withStyle(p.chatColor), true);
            return true;
        }
        return false;
    }

    @Override
    public ItemStack quickMoveStack(Player player, int index) {
        ItemStack empty = ItemStack.EMPTY;
        Slot slot = slots.get(index);
        if (!slot.hasItem()) return empty;
        ItemStack stack = slot.getItem();
        ItemStack copy = stack.copy();
        if (index < BACKPACK_SLOTS) {
            if (!moveItemStackTo(stack, BACKPACK_SLOTS, slots.size(), true)) return empty;
        } else {
            if (!moveItemStackTo(stack, 0, BACKPACK_SLOTS, false)) return empty;
        }
        if (stack.isEmpty()) slot.set(empty);
        else slot.setChanged();
        return copy;
    }

    @Override
    public boolean stillValid(Player player) {
        if (worn != null) return com.modtek.surgery.PlayerBodyState.isSynthetic(player) && !player.isSpectator() && player.getPersistentData().getCompound("ModTekBodyUnit") == worn;
        return android != null && android.isAlive() && android.isOwner(player) && player.distanceToSqr(android) < 64.0;
    }
}
