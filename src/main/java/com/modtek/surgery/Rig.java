package com.modtek.surgery;

import com.modtek.core.ModItems;
import com.modtek.robotics.AiAndroidEntity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;

import javax.annotation.Nullable;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * O que esta montado no corpo robotico: o nucleo de energia e os modulos. Imutavel; viaja com o corpo, com ou sem jogador dentro.
 * {@code ai}: versao da IA do corpo, que da o processamento. {@code mods}: um digito por modulo, 0 = vazio, 1 a 4 = Mk ligado,
 * 5 a 8 = Mk1 a Mk4 desligado. {@code extra}: processamento emprestado pela rede da base; {@code nerve}: modulos que os
 * implantes do jogador ja conhecem (um bit por modulo); {@code marks}: marcas das usinas ({@link Docking.Mark}).
 */
public record Rig(int ai, int core, String mods, int extra, int nerve, int marks) {
    public enum Core {
        BATTERY(100_000, 2_500, 0, 0x5BB8FF), SUPERCAPACITOR(1_000_000, 25_000, 0, 0xFFB030), ARC(20_000_000, 250_000, 200, 0x4DFFE0), ANTIMATTER(500_000_000, 2_500_000, 1_000, 0xFF5AC8);

        /** Carga maxima, recarga por segundo, energia que ele mesmo gera por segundo, e a cor no peito. */
        public final int capacity, rate, makes, color;

        Core(int capacity, int rate, int makes, int color) {
            this.capacity = capacity;
            this.rate = rate;
            this.makes = makes;
            this.color = color;
        }

        @Nullable
        public Item item() {
            return switch (this) {
                case BATTERY -> null;
                case SUPERCAPACITOR -> ModItems.CORE_SUPERCAPACITOR.get();
                case ARC -> ModItems.CORE_ARC.get();
                case ANTIMATTER -> ModItems.CORE_ANTIMATTER.get();
            };
        }
    }

    /** Onde o modulo encaixa. */
    public enum Part { HEAD, TORSO, ARMS, LEGS, BACK }

    /** So acrescentar no fim: a posicao e o que fica gravado no corpo. */
    public enum Module {
        SENSOR(Part.HEAD, 1), SHIELD(Part.TORSO, 2), SERVO(Part.ARMS, 1), LEGS(Part.LEGS, 1), SOLAR(Part.BACK, 1),
        VISION(Part.HEAD, 1, true), TARGET(Part.HEAD, 1, true),
        SUIT(Part.TORSO, 1), MAGNET(Part.TORSO, 1), CHARGER(Part.TORSO, 1), BLAST(Part.TORSO, 2, true),
        DRILL(Part.ARMS, 1, true), PLASMA(Part.ARMS, 2, true), CLAW(Part.ARMS, 1, true), WELDER(Part.ARMS, 1, true),
        DASH(Part.LEGS, 1), GRIP(Part.LEGS, 1),
        TURBO(Part.BACK, 1), BLINK(Part.BACK, 1, true), HOME(Part.BACK, 2, true),
        LIGHT(Part.LEGS, 1, true), WAVE(Part.LEGS, 1, true), ECHO(Part.HEAD, 1, true);

        public final Part part;
        /** Processamento que cada Mk ocupa. */
        public final int cpu;
        /** Usado pela tecla de modulo; os outros agem sozinhos. */
        public final boolean used;

        Module(Part part, int cpu) { this(part, cpu, false); }

        Module(Part part, int cpu, boolean used) {
            this.part = part;
            this.cpu = cpu;
            this.used = used;
        }

        public String id() { return name().toLowerCase(java.util.Locale.ROOT); }

        public Item item() { return ModItems.MODULES.get(this).get(); }
    }

    public static final int MAX_LEVEL = 4, MAX_EXTRA = 14;
    /** Tamanho maximo do texto gravado. */
    public static final int TEXT = 64;
    /** Quantos modulos iguais cada Mk pede. */
    private static final int[] COPIES = {1, 1, 2, 4};
    public static final Rig NONE = new Rig(1, 0, "", 0, 0, 0);
    static final String KEY = "Rig";
    /** So no cliente: o que o servidor contou de cada jogador. */
    private static final Map<UUID, Rig> SEEN = new ConcurrentHashMap<>();

    public Rig {
        ai = Math.max(1, Math.min(4, ai));
        extra = Math.max(0, Math.min(MAX_EXTRA, extra));
        core = Math.max(0, Math.min(Core.values().length - 1, core));
        StringBuilder b = new StringBuilder();
        for (int i = 0; i < Module.values().length; i++) {
            char c = i < mods.length() ? mods.charAt(i) : '0';
            b.append(c >= '0' && c <= '8' ? c : '0');
        }
        mods = b.toString();
    }

    public String save() { return "" + ai + core + mods + (extra + nerve + marks == 0 ? "" : "+" + extra + "," + nerve + "," + marks); }

    /** Texto vazio ou estragado: corpo sem nada. */
    public static Rig load(@Nullable String s) {
        if (s == null || s.length() < 2 || s.length() > TEXT || !Character.isDigit(s.charAt(0)) || !Character.isDigit(s.charAt(1))) return NONE;
        int cut = s.indexOf('+');
        int[] link = new int[3];
        if (cut >= 2) {
            String[] n = s.substring(cut + 1).split(",");
            for (int i = 0; i < Math.min(3, n.length); i++) if (n[i].matches("\\d{1,9}")) link[i] = Integer.parseInt(n[i]);
        }
        return new Rig(s.charAt(0) - '0', s.charAt(1) - '0', cut < 2 ? s.substring(2) : s.substring(2, cut), link[0], link[1], link[2]);
    }

    public Core power() { return Core.values()[core]; }

    /** Mk instalado, ligado ou nao. */
    public int level(Module m) {
        int d = mods.charAt(m.ordinal()) - '0';
        return d > MAX_LEVEL ? d - MAX_LEVEL : d;
    }

    public boolean on(Module m) { return mods.charAt(m.ordinal()) - '0' <= MAX_LEVEL; }

    /** O implante equivalente ja ensinou este modulo ao jogador. */
    public boolean knows(Module m) { return (nerve >> m.ordinal() & 1) != 0; }

    public boolean has(Docking.Mark m) { return (marks >> m.ordinal() & 1) != 0; }

    /** Ligado, mas sem processamento agora: a base caiu ou ficou longe. Acorda sozinho quando ela volta. */
    public boolean asleep(Module m) {
        if (!on(m) || level(m) == 0) return false;
        int room = cpu();
        for (Module x : Module.values()) {
            int n = on(x) ? level(x) * x.cpu : 0;
            if (n > room) {
                if (x == m) return true;
            } else room -= n;
            if (x == m) return false;
        }
        return false;
    }

    /** Mk que esta valendo agora: 0 se vazio, desligado ou dormindo. O implante equivalente soma 1, sem ocupar processamento. */
    public int active(Module m) {
        if (!on(m)) return 0;
        int lv = asleep(m) ? 0 : level(m);
        return knows(m) ? Math.min(MAX_LEVEL, lv + 1) : lv;
    }

    public Rig with(Module m, int level, boolean on) {
        StringBuilder b = new StringBuilder(mods);
        b.setCharAt(m.ordinal(), (char) ('0' + level + (on || level == 0 ? 0 : MAX_LEVEL)));
        return new Rig(ai, core, b.toString(), extra, nerve, marks);
    }

    public Rig withCore(int c) { return new Rig(ai, c, mods, extra, nerve, marks); }

    public Rig withAi(int v) { return v == ai ? this : new Rig(v, core, mods, extra, nerve, marks); }

    public Rig linked(int extra, int nerve) { return extra == this.extra && nerve == this.nerve ? this : new Rig(ai, core, mods, extra, nerve, marks); }

    public Rig mark(Docking.Mark m) { return new Rig(ai, core, mods, extra, nerve, marks | 1 << m.ordinal()); }

    /** Processamento do corpo: cresce com a IA e com o nucleo, e o Data Center da base empresta mais. Nunca da para ligar tudo no maximo. */
    public int cpu() { return 6 + 3 * ai + 4 * core + extra; }

    public int used() {
        int n = 0;
        for (Module m : Module.values()) if (on(m)) n += level(m) * m.cpu;
        return n;
    }

    /** Desliga modulos, do ultimo para o primeiro, ate caber no processamento. */
    public Rig fit() {
        Rig r = this;
        for (int i = Module.values().length - 1; i >= 0 && r.used() > r.cpu(); i--) {
            Module m = Module.values()[i];
            if (r.on(m) && r.level(m) > 0) r = r.with(m, r.level(m), false);
        }
        return r;
    }

    /** Modulos iguais para subir deste Mk para o proximo. */
    public static int copies(int level) { return level >= MAX_LEVEL ? 0 : COPIES[level]; }

    /** Modulos guardados dentro do corpo: e quanto volta ao desmontar. */
    public static int stored(int level) {
        int n = 0;
        for (int i = 0; i < level; i++) n += COPIES[i];
        return n;
    }

    // ------------------------------------------------------------------ de quem
    public static Rig of(LivingEntity e) {
        if (e instanceof AiAndroidEntity b) return b.rig();
        if (!(e instanceof Player p)) return NONE;
        if (p.level().isClientSide) return SEEN.getOrDefault(p.getUUID(), NONE);
        if (!PlayerBodyState.isSynthetic(p)) return NONE;
        var t = p.getPersistentData().getCompound(BodyUnit.KEY);
        return load(t.getString(KEY)).withAi(Math.max(1, t.getInt("AiVersion")));
    }

    public static void set(LivingEntity e, Rig r) {
        if (e instanceof AiAndroidEntity b) b.setRig(r);
        else if (e instanceof Player p) {
            BodyUnit.of(p).putString(KEY, r.save());
            RobotBody.setBattery(p, RobotBody.battery(p));                                       // nucleo menor: a sobra se perde
            PlayerBodyState.sync(p);
        }
    }

    public static void seen(UUID id, @Nullable Rig r) {
        if (r == null) SEEN.remove(id);
        else SEEN.put(id, r);
    }

    public static void forget() { SEEN.clear(); }
}
