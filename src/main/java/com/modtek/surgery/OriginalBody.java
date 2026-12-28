package com.modtek.surgery;

import com.modtek.core.ModEntities;
import com.modtek.core.ModItems;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

import java.util.UUID;

/**
 * O corpo humano que cai no chao quando a mente sai dele. Existe em um lugar so: caido no mundo ({@link HumanBodyEntity})
 * ou carregado como item. O jogador guarda a senha do corpo que vale; copia ou corpo velho com outra senha some sozinho.
 */
public final class OriginalBody {
    static final String KEY = "ModTekOrigBody";

    private OriginalBody() {}

    /** O corpo esta solto por ai (nem na camara, nem perdido)? Falso tambem em mundos de antes do corpo cair. */
    public static boolean isOut(Player p) {
        return p.getPersistentData().hasUUID(KEY) && PlayerBodyState.isSynthetic(p) && !PlayerBodyState.isOriginalPreserved(p) && !PlayerBodyState.isOriginalLost(p);
    }

    static boolean valid(Player owner, UUID token) { return isOut(owner) && owner.getPersistentData().getUUID(KEY).equals(token); }

    /** O corpo cai onde o jogador esta. Chamar quando a mente acabou de entrar no corpo robotico. */
    public static HumanBodyEntity drop(ServerPlayer p, Vec3 at, float yaw) {
        UUID token = UUID.randomUUID();
        p.getPersistentData().putUUID(KEY, token);
        HumanBodyEntity e = place(p.serverLevel(), at, yaw, p.getUUID(), p.getGameProfile().getName(), token);
        e.fall();
        return e;
    }

    static HumanBodyEntity place(net.minecraft.world.level.Level level, Vec3 at, float yaw, UUID owner, String name, UUID token) {
        HumanBodyEntity e = ModEntities.HUMAN_BODY.get().create(level);
        e.setup(owner, name, token);
        e.moveTo(at.x, at.y, at.z, yaw, 0);
        level.addFreshEntity(e);
        return e;
    }

    public static ItemStack item(UUID owner, String name, UUID token) {
        ItemStack s = new ItemStack(ModItems.HUMAN_BODY.get());
        CompoundTag t = s.getOrCreateTag();
        t.putUUID("Owner", owner);
        t.putString("Name", name);
        t.putUUID("Token", token);
        return s;
    }

    private static boolean mine(Player p, ItemStack s) {
        return s.is(ModItems.HUMAN_BODY.get()) && s.getTag() != null && s.getTag().hasUUID("Token") && valid(p, s.getTag().getUUID("Token"));
    }

    @javax.annotation.Nullable
    private static HumanBodyEntity lying(Player p, Vec3 near, double reach) {
        for (HumanBodyEntity e : p.level().getEntitiesOfClass(HumanBodyEntity.class, AABB.ofSize(near, reach * 2, reach * 2, reach * 2), b -> valid(p, b.token()))) return e;
        return null;
    }

    /** O corpo esta com o dono ou no chao a ate {@code reach} blocos? Nao mexe em nada. */
    public static boolean within(Player p, Vec3 near, double reach) {
        if (!isOut(p)) return false;
        for (int i = 0; i < p.getInventory().getContainerSize(); i++) if (mine(p, p.getInventory().getItem(i))) return true;
        return lying(p, near, reach) != null;
    }

    /** Deita o corpo na mesa para a volta. Se a cena for interrompida ele continua ali, inteiro. Null = o corpo nao esta solto. */
    @javax.annotation.Nullable
    static HumanBodyEntity onTable(ServerPlayer p, Vec3 top, float yaw) {
        if (!isOut(p)) return null;
        for (int i = 0; i < p.getInventory().getContainerSize(); i++) {
            if (!mine(p, p.getInventory().getItem(i))) continue;
            UUID token = p.getInventory().getItem(i).getTag().getUUID("Token");
            p.getInventory().setItem(i, ItemStack.EMPTY);
            return place(p.level(), top, yaw, p.getUUID(), p.getGameProfile().getName(), token);
        }
        HumanBodyEntity e = lying(p, top, 8);
        if (e != null) e.moveTo(top.x, top.y, top.z, yaw, 0);
        return e;
    }

    /** Tira o corpo do inventario do dono ou, ate {@code reach} blocos de {@code near}, do chao. */
    public static boolean take(Player p, Vec3 near, double reach) {
        if (!isOut(p)) return false;
        var inv = p.getInventory();
        for (int i = 0; i < inv.getContainerSize(); i++) {
            if (!mine(p, inv.getItem(i))) continue;
            inv.setItem(i, ItemStack.EMPTY);
            p.getPersistentData().remove(KEY);
            return true;
        }
        HumanBodyEntity e = reach > 0 ? lying(p, near, reach) : null;
        if (e == null) return false;
        e.discard();
        p.getPersistentData().remove(KEY);
        return true;
    }
}
