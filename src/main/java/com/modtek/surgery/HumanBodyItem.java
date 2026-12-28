package com.modtek.surgery;

import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.client.extensions.common.IClientItemExtensions;

import javax.annotation.Nullable;
import java.util.List;
import java.util.UUID;
import java.util.function.Consumer;

/** O corpo humano no colo. Solto no chao (ou jogado com Q) ele volta a ser o corpo caido. */
public class HumanBodyItem extends Item {
    public HumanBodyItem() { super(new Properties().stacksTo(1).fireResistant()); }

    private static boolean real(ItemStack s) { return s.getTag() != null && s.getTag().hasUUID("Token") && s.getTag().hasUUID("Owner"); }

    public static UUID owner(ItemStack s) { return real(s) ? s.getTag().getUUID("Owner") : net.minecraft.Util.NIL_UUID; }

    private static HumanBodyEntity put(Level level, Vec3 at, float yaw, ItemStack s) {
        return OriginalBody.place(level, at, yaw, owner(s), s.getTag().getString("Name"), s.getTag().getUUID("Token"));
    }

    @Override
    public InteractionResult useOn(UseOnContext c) {
        if (!real(c.getItemInHand())) return InteractionResult.PASS;
        if (!c.getLevel().isClientSide) {
            put(c.getLevel(), Vec3.atBottomCenterOf(c.getClickedPos().relative(c.getClickedFace())), c.getRotation(), c.getItemInHand());
            c.getItemInHand().shrink(1);
        }
        return InteractionResult.sidedSuccess(c.getLevel().isClientSide);
    }

    @Override
    public boolean hasCustomEntity(ItemStack s) { return real(s); }

    /** Largado no mundo, vira o corpo em 3D no lugar do item. */
    @Nullable
    @Override
    public Entity createEntity(Level level, Entity dropped, ItemStack s) {
        HumanBodyEntity e = com.modtek.core.ModEntities.HUMAN_BODY.get().create(level);
        e.setup(owner(s), s.getTag().getString("Name"), s.getTag().getUUID("Token"));
        e.moveTo(dropped.getX(), dropped.getY(), dropped.getZ(), dropped.getYRot(), 0);
        e.setDeltaMovement(dropped.getDeltaMovement());
        return e;
    }

    /** O dono ja voltou a um corpo humano, ou o prazo acabou: este nao serve mais. */
    @Override
    public void inventoryTick(ItemStack s, Level level, Entity e, int slot, boolean selected) {
        if (level.isClientSide || e.tickCount % 20 != 0 || !(e instanceof Player p) || !p.getUUID().equals(owner(s))) return;
        if (!OriginalBody.valid(p, s.getTag().getUUID("Token"))) s.setCount(0);
    }

    @Override
    public Component getName(ItemStack s) {
        return real(s) ? Component.translatable("item.modtek.human_body.of", s.getTag().getString("Name")) : super.getName(s);
    }

    @Override
    public void appendHoverText(ItemStack s, @Nullable Level level, List<Component> tip, TooltipFlag flag) {
        tip.add(Component.translatable("tooltip.modtek.human_body").withStyle(ChatFormatting.AQUA));
        tip.add(Component.translatable("tooltip.modtek.human_body.use").withStyle(ChatFormatting.GRAY));
    }

    @Override
    public void initializeClient(Consumer<IClientItemExtensions> c) {
        c.accept(new IClientItemExtensions() {
            @Override
            public net.minecraft.client.renderer.BlockEntityWithoutLevelRenderer getCustomRenderer() { return com.modtek.surgery.client.HumanBodyItemRenderer.get(); }
        });
    }
}
