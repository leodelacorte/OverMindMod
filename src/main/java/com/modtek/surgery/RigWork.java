package com.modtek.surgery;

import com.modtek.robotics.AiAndroidEntity;
import com.modtek.surgery.Rig.Module;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;

import javax.annotation.Nullable;

/** Montar e desmontar: as regras, iguais na tela e no servidor. */
public final class RigWork {
    /** Sobe um Mk; desmonta o modulo inteiro; liga ou desliga; troca o nucleo (0 = volta a bateria de fabrica). */
    public static final int INSTALL = 0, REMOVE = 1, TOGGLE = 2, CORE = 3;

    private RigWork() {}

    /** Por que nao da (chave do aviso), ou null se da. */
    @Nullable
    public static String check(Player p, Rig r, int action, int i) {
        if (action == CORE) {
            if (i < 0 || i >= Rig.Core.values().length) return "bad";
            if (i == r.core()) return "core_same";
            return i == 0 || has(p, Rig.Core.values()[i].item(), 1) ? null : "missing";
        }
        if (i < 0 || i >= Module.values().length) return "bad";
        Module m = Module.values()[i];
        int lv = r.level(m);
        return switch (action) {
            case INSTALL -> lv >= Rig.MAX_LEVEL ? "max" : !has(p, m.item(), Rig.copies(lv)) ? "missing"
                    : (r.on(m) || lv == 0) && r.used() + m.cpu > r.cpu() ? "cpu" : null;
            case REMOVE -> lv == 0 ? "empty" : null;
            case TOGGLE -> lv == 0 ? "empty" : !r.on(m) && r.used() + lv * m.cpu > r.cpu() ? "cpu" : null;
            default -> "bad";
        };
    }

    private static boolean has(Player p, Item it, int n) { return p.getAbilities().instabuild || p.getInventory().countItem(it) >= n; }

    /** Confere de novo e faz a troca: gasta e devolve os itens. So no servidor. */
    public static boolean commit(Player p, LivingEntity who, int action, int i) {
        if (who instanceof Player q && !PlayerBodyState.isSynthetic(q)) return false;
        Rig r = Rig.of(who);
        if (check(p, r, action, i) != null) return false;
        if (action == CORE) {
            take(p, Rig.Core.values()[i].item(), 1);
            give(p, r.power().item(), 1);
            Rig.set(who, r.withCore(i).fit());
            return true;
        }
        Module m = Module.values()[i];
        int lv = r.level(m);
        switch (action) {
            case INSTALL -> {
                take(p, m.item(), Rig.copies(lv));
                Rig.set(who, r.with(m, lv + 1, r.on(m)));
                if (p instanceof net.minecraft.server.level.ServerPlayer sp) com.modtek.core.diary.Diary.event(sp, "rig_module");
            }
            case REMOVE -> {
                give(p, m.item(), Rig.stored(lv));
                Rig.set(who, r.with(m, 0, true));
            }
            default -> Rig.set(who, r.with(m, lv, !r.on(m)));
        }
        return true;
    }

    private static void take(Player p, @Nullable Item it, int n) {
        if (it == null || p.getAbilities().instabuild) return;
        for (ItemStack s : p.getInventory().items) {
            if (n <= 0) return;
            if (!s.is(it)) continue;
            int k = Math.min(n, s.getCount());
            s.shrink(k);
            n -= k;
        }
        if (n > 0 && p.getOffhandItem().is(it)) p.getOffhandItem().shrink(n);
    }

    private static void give(Player p, @Nullable Item it, int n) {
        if (it != null) net.minecraftforge.items.ItemHandlerHelper.giveItemToPlayer(p, new ItemStack(it, n));
    }

    /** Corpo destruido ou recolhido: o que estava montado cai junto. */
    public static java.util.List<ItemStack> contents(AiAndroidEntity b) {
        var out = new java.util.ArrayList<ItemStack>();
        Rig r = b.rig();
        if (r.power().item() != null) out.add(new ItemStack(r.power().item()));
        for (Module m : Module.values()) if (r.level(m) > 0) out.add(new ItemStack(m.item(), Rig.stored(r.level(m))));
        return out;
    }
}
