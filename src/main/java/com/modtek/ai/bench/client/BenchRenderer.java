package com.modtek.ai.bench.client;

import com.modtek.ai.bench.BenchProject;
import com.modtek.ai.bench.BenchStep;
import com.modtek.ai.bench.NeuralBenchBlock;
import com.modtek.ai.bench.NeuralBenchBlockEntity;
import com.modtek.core.client.Fx;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.PlayerModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.client.renderer.entity.player.PlayerRenderer;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.entity.player.PlayerModelPart;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.api.distmarker.OnlyIn;
import org.joml.Quaternionf;
import org.joml.Vector3f;

import java.util.List;

/** O que se mexe na Bancada Neural: a peca na mesa, o laser, as alavancas, o monitor e, para quem trabalha nela, a mao. */
@OnlyIn(Dist.CLIENT)
public class BenchRenderer implements BlockEntityRenderer<NeuralBenchBlockEntity> {
    public static final List<String> PARTS = List.of("acido", "alavanca", "bico", "bolacha", "caneta", "carro", "cerebro", "ferro", "frio", "garrafa", "lamina", "lampada", "laser", "nucleo_base", "nucleo_dir",
            "nucleo_esq", "nucleo_frente", "nucleo_fundo", "nucleo_topo", "olho_aro", "olho_fundo", "olho_iris", "palpebra", "pinca", "plugue", "ponto", "reserva", "soquete", "vidro");
    private static final float[] OFF = {0, 0, 0}, ON = {1, 1, .8f};

    public BenchRenderer(BlockEntityRendererProvider.Context c) {}

    @Override
    public int getViewDistance() { return 48; }

    @Override
    public void render(NeuralBenchBlockEntity be, float partial, PoseStack ps, MultiBufferSource buf, int light, int overlay) {
        if (!(be.getBlockState().getBlock() instanceof NeuralBenchBlock) || be.getLevel() == null) return;
        boolean on = BenchView.on(be);
        BenchGame game = on ? BenchView.game() : null;
        if (on && Cine.ready()) return;                                             // quem trabalha ve a cena de cinema por cima
        float time = (be.getLevel().getGameTime() % 72000) + partial;
        ps.pushPose();
        Fx.face(ps, be.getBlockState().getValue(NeuralBenchBlock.FACING));
        Pen p = new Pen(ps, buf, be.getBlockState(), dim(light, on ? BenchView.dark : 0), overlay, time);
        scene(p, be, game, on);
        if (game != null && !(game instanceof BenchGames.Idle)) hand(p, game, BenchView.HAND, partial);
        ps.popPose();
    }

    /** Tudo que se mexe, menos as maos. Serve ao desenho comum e a cena de cinema. */
    static void scene(Pen p, NeuralBenchBlockEntity be, BenchGame game, boolean on) {
        BenchProject pr = be.project();
        machine(p, be, game, on);
        if (pr != null) work(p, be, pr, be.step(), game);
        if (game != null) {
            if (!(game instanceof BenchGames.Idle)) game.draw(p, BenchView.HAND);
            BenchView.SPARKS.draw(p);
        }
        p.glass("vidro");
        p.liquid("acido", 15, 15.05, 4.3 * be.acid() / NeuralBenchBlockEntity.BATHS);
    }

    private static int dim(int light, double dark) {
        if (dark < .01) return light;
        float k = (float) (1 - dark * .85);
        return LightTexture.pack((int) (LightTexture.block(light) * k), (int) (LightTexture.sky(light) * k));
    }

    // ------------------------------------------------------------------ a bancada
    private static void machine(Pen p, NeuralBenchBlockEntity be, BenchGame game, boolean on) {
        boolean power = be.stored() > 0;
        Vec3 l = game == null ? null : game.laser();
        double lx = l == null ? 3 : l.x, lz = l == null ? 9 : l.z;                       // parado, o laser recua para tras do prato
        p.part("carro", lx - 3, 0, 0);
        p.part("bico", lx - 3, 0, lz - 6);
        double lamp = !power ? 0 : on ? 1 - BenchView.dark : .55;
        p.lamp(lamp);
        p.glass("reserva");
        float[] v = game != null ? game.levers() : be.past(BenchStep.IGNITE) ? ON : OFF;
        for (int i = 0; i < 3; i++) {
            p.lever(new Vec3(41.3 + 2.2 * i, 17, 7), Mth.lerp(v[i], -42, 42));
            p.box(new Vec3(41.3 + 2.2 * i, 15.3, 1.85), .8, .8, .12, 0, !power ? 0x30343C : v[i] >= 1 || i == 2 && v[i] > .1 ? 0x60F060 : 0xE83A34, power);
        }
        gauge(p, game == null ? 0 : game.needle(), power);
        if (power) monitor(p, be.project() == null ? BenchProject.CORE : be.project(), game == null ? be.project() == null ? -1 : 1 : game.progress());
    }

    /** Mostrador de energia: arco verde = faixa boa. */
    private static void gauge(Pen p, double needle, boolean power) {
        Vec3 c = new Vec3(43.5, 24, 12.6);
        for (int i = 0; i <= 14; i++) {
            double k = i / 14.0, a = Math.toRadians(215 - 250 * k);
            boolean good = k >= BenchGames.Ignite.LO - .03 && k <= BenchGames.Ignite.HI + .03;
            p.wall(c.add(Math.cos(a) * 1.25, Math.sin(a) * 1.25, 0), c.add(Math.cos(a) * 1.65, Math.sin(a) * 1.65, 0), .16, !power ? 0x30343C : good ? 0x60F060 : k > .86 ? 0xFF4030 : 0x7C8696, 1);
        }
        double a = Math.toRadians(215 - 250 * Mth.clamp(needle, 0, 1.04));
        p.wall(c.add(0, 0, -.08), c.add(Math.cos(a) * 1.4, Math.sin(a) * 1.4, -.08), .2, 0xFF9C28, 1);
    }

    /** O monitor do fundo mostra o desenho do que esta sendo feito; {@code done} -1 = descansando. */
    private static void monitor(Pen p, BenchProject pr, double done) {
        double k = done < 0 ? .35 + .1 * Math.sin(p.time() * .05) : 1, r = 4.6;
        Vec3 c = new Vec3(16, 24, 12.85);
        for (var l : pr.lines) for (int i = 1; i < l.size(); i++) p.wall(at(l.get(i - 1), c, r), at(l.get(i), c, r), .28, pr.color, k);
        p.wall(new Vec3(8.6, 18.6, 12.85), new Vec3(23.4, 18.6, 12.85), .3, pr.color, .18);
        if (done > 0) p.wall(new Vec3(8.6, 18.6, 12.8), new Vec3(8.6 + 14.8 * Math.min(1, done), 18.6, 12.8), .3, pr.color, .9);
    }

    private static Vec3 at(float[] q, Vec3 c, double r) { return new Vec3(c.x + q[0] * r, c.y + q[1] * r, c.z); }

    // ------------------------------------------------------------------ a peca na mesa
    private static void work(Pen p, NeuralBenchBlockEntity be, BenchProject pr, BenchStep now, BenchGame game) {
        boolean core = pr.chip == null, live = game != null && !(game instanceof BenchGames.Idle);
        if (core) p.part("nucleo_base");
        boolean cut = be.past(BenchStep.CUT) || live && now == BenchStep.CUT && game.done();
        if (!core || !be.past(BenchStep.ACID) || now == BenchStep.BRAIN && !live) {
            boolean pins = !core && be.past(BenchStep.ACID);
            Vec3 pad = pins ? BenchGame.PAD.add(0, .5, 0) : BenchGame.PAD;
            if (pins) p.loose("soquete", BenchGame.PAD, 0, 0, 1, 0xFFFFFF, false);
            if (!(live && now == BenchStep.ACID)) {
                p.loose(cut ? "lamina" : "bolacha", pad, 0, 0, 1, 0xFFFFFF, false);
                if (be.past(BenchStep.DRAW)) {
                    boolean gold = be.past(BenchStep.ACID);
                    double q = now == BenchStep.IGNITE && live ? game.needle() : 0;
                    BenchGame.circuit(p, pr, pad.add(0, .37, 0), BenchGame.INK, Fx.mix(gold ? BenchGames.GOLD : 0x8A93A6, pr.color, (float) Math.min(1, q * 1.3)), gold);
                    if (q > .05) p.glow(pad.add(0, 1, 0), 5 * q, pr.color, q * .8);
                }
            }
            if (be.past(BenchStep.SOLDER)) for (int i = 0; i < 6; i++) p.box(new Vec3(i < 3 ? -1.3 : 7.3, 15.7, 6 + (i % 3 - 1) * 2.4), .75, .45, .75, .78f, BenchGames.STEEL, false);
        }
        if (core && be.past(BenchStep.BRAIN)) core(p, be, pr, now, game, live);
    }

    /** O Nucleo montado, da etapa dos nervos em diante. */
    private static void core(Pen p, NeuralBenchBlockEntity be, BenchProject pr, BenchStep now, BenchGame game, boolean live) {
        for (String s : new String[]{"nucleo_fundo", "nucleo_esq", "nucleo_dir", "nucleo_topo"}) p.part(s);
        double close = be.past(BenchStep.COOL) ? 1 : live && game instanceof BenchGames.Pour g ? g.close() : 0;
        if (close < 1) {
            for (int i = 0; i < 3; i++) p.part("cerebro", 0, BenchGames.Brain.floor(i), 0);
            mind(p, pr, 3, 1);
            if (be.past(BenchStep.NERVES)) BenchGames.Nerves.still(p);
            double level = live && game instanceof BenchGames.Pour g ? g.level() : 0;
            p.liquid("frio", 0, 16.9, Math.min(1.1, level) * 3);
            if (level > .02) p.glow(new Vec3(16, 17 + level * 3, 0), 5, BenchGames.ICE, .35 * Math.min(1, level * 2));
        }
        if (close <= 0) return;
        double e = 1 - Math.pow(1 - close, 3);
        Vec3 off = new Vec3(0, 7 * (1 - e), -15 * (1 - e));
        p.part("nucleo_frente", off.x, off.y, off.z);
        double power = live && now == BenchStep.IGNITE ? game.needle() : 0, lid = 0, near = 0;
        Vec3 look = Vec3.ZERO;
        if (live && game instanceof BenchGames.Wake w) {
            lid = w.lid();
            look = w.look();
            near = w.near();
            power = .8;
        } else if (now == BenchStep.WAKE) power = .5;
        p.eye(off, lid, look, power, near);
    }

    /** A lamina corroida: no prato ate os tres andares estarem prontos, depois em cima deles, ligando tudo. */
    static void mind(Pen p, BenchProject pr, int floors, double land) {
        if (floors < 3) {
            p.loose("lamina", BenchGame.PAD, 0, 0, 1, 0xFFFFFF, false);
            BenchGame.circuit(p, pr, BenchGame.PAD.add(0, .37, 0), BenchGame.INK, BenchGames.GOLD, true);
        } else {
            Vec3 at = new Vec3(16, 25.6 + 3 * (1 - land), 6);
            p.loose("lamina", at, 0, 0, .62f, 0xFFFFFF, false);
            BenchGame.circuit(p, pr, at.add(0, .24, 0), BenchGame.INK * .62, BenchGames.GOLD, true);
        }
        for (int i = 0; i < Math.min(2, floors - 1); i++) for (int k = 0; k < 4; k++) {
            double x = 16 + (k % 2 == 0 ? -1.9 : 1.9), z = 6 + (k < 2 ? -1.9 : 1.9), y = BenchGames.Brain.floor(i);
            p.box(new Vec3(x, y + .5, z), .24, 1.5, .24, 0, 0x50CEEC, true);
            double q = (p.time() * .05 + k * .25 + i * .5) % 1;                                   // um pulso sobe por cada perna
            p.box(new Vec3(x, y + .5 + q * 1.3, z), .42, .3, .42, 0, 0xE8FCFF, true);
        }
    }

    // ------------------------------------------------------------------ a mao
    private static void hand(Pen p, BenchGame game, Hand h, float partial) {
        AbstractClientPlayer pl = Minecraft.getInstance().player;
        if (pl == null) return;
        int side = pl.getMainArm() == HumanoidArm.LEFT ? -1 : 1;
        Vec3 cam = BenchView.cam(), right = BenchView.camRight(), up = BenchView.camUp(), fwd = BenchView.camForward();
        // solta, a ponta sobe NA DIRECAO DA CAMERA: na tela ela continua exatamente em cima de onde vai encostar
        Vec3 away = cam.subtract(h.tip).normalize(), tip = h.tip.add(away.scale(game.hover() * (1 - h.depth()))).add(h.tremble());
        Vec3 lag = h.lag();
        String tool = game.tool();
        double pour = game instanceof BenchGames.Pour g ? g.flow() : -1;
        Vec3 dir;
        if (pour >= 0) {                                                             // a garrafa fica em pe e vira para despejar
            double r = Math.toRadians(side * (150 - 115 * pour) + h.roll() * .6);
            dir = new Vec3(Math.sin(r), Math.cos(r), 0);
        } else {
            // cabo para o lado e para a camera, como quem escreve: a ponta fica sempre a vista, a esquerda do punho (destro)
            double tilt = side * .74 + h.roll() * .012;
            dir = right.scale(tilt).add(away.scale(.78)).add(up.scale(-.1 - Mth.clamp(lag.z * .06, -.2, .2))).normalize();
            if (dir.y < .3) dir = new Vec3(dir.x, .3, dir.z).normalize();
        }
        double size = pour >= 0 ? 1 : 1.15, far = cam.distanceTo(tip), w = Mth.clamp(far * .026, .42, .8);
        if (!tool.isEmpty()) p.loose(tool, tip, (float) Math.toDegrees(Math.asin(Mth.clamp(dir.z, -1, 1))), (float) Math.toDegrees(Math.atan2(dir.x, dir.y)), (float) size, 0xFFFFFF, false);
        shadow(p, h, game);
        // sem ferramenta, quem encosta e o canto do punho (a ponta dos dedos), nao o meio dele
        Vec3 fist = tool.isEmpty() ? tip.add(away.scale(.5)).add(right.scale(side * 1.1 * w)).add(up.scale(-1.2 * w))
                : pour >= 0 ? tip.add(dir.scale(3.1)).add(right.scale(side * 1.5)).add(away.scale(.9)) : tip.add(dir.scale(4.6)).add(up.scale(-.4));
        // o ombro anda junto com a mao: o braco desce quase reto e nao atravessa a peca quando ela vai para o outro lado
        double across = tip.subtract(cam).dot(right);
        Vec3 shoulder = cam.add(right.scale(across * .8 + side * (2.2 + far * .1))).add(up.scale(-13)).add(fwd.scale(far * .3)).add(lag.scale(1.6));
        arm(p, pl, side, fist, shoulder, w, h.roll() * .5f, partial);
    }

    /** Sombra de contato: fecha e escurece quando a ponta chega. Diz a altura sem precisar de texto. */
    private static void shadow(Pen p, Hand h, BenchGame game) {
        if (game.plane().normal().y < .95) return;
        double k = Mth.clamp(h.depth(), 0, 1), r = 1.1 - .75 * k;
        for (int i = 0; i < 8; i++) {
            double a = Math.PI / 4 * i, b = a + Math.PI / 4;
            p.line(h.tip.add(Math.cos(a) * r, .1, Math.sin(a) * r), h.tip.add(Math.cos(b) * r, .1, Math.sin(b) * r), .07 + .05 * k, .02, Fx.mix(0x7C8696, 0xFFFFFF, (float) k), true);
        }
    }

    /** O braco do proprio jogador, com a skin dele, do punho ate o ombro fora da tela. */
    private static void arm(Pen p, AbstractClientPlayer pl, int side, Vec3 fist, Vec3 shoulder, double w, float twist, float partial) {
        if (!(Minecraft.getInstance().getEntityRenderDispatcher().getRenderer(pl) instanceof PlayerRenderer pr)) return;
        PlayerModel<AbstractClientPlayer> m = pr.getModel();
        ModelPart bone = side < 0 ? m.leftArm : m.rightArm, sleeve = side < 0 ? m.leftSleeve : m.rightSleeve;
        boolean slim = pl.getModelName().equals("slim");
        PoseStack ps = p.ps();
        Vector3f d = new Vector3f((float) -(fist.x - shoulder.x), (float) (fist.y - shoulder.y), (float) (fist.z - shoulder.z));
        double len = d.length();
        ps.pushPose();
        ps.translate(Pen.X(fist.x), Pen.U(fist.y), Pen.U(fist.z));
        ps.mulPose(new Quaternionf().rotationTo(new Vector3f(0, 1, 0), d.normalize()));
        ps.mulPose(Axis.YP.rotationDegrees(180 + twist));
        ps.scale((float) w, (float) (len / 12), (float) w);
        ps.translate(side * (slim ? .5f : 1f) / 16f, -9.3f / 16f, 0);
        var vc = p.buf().getBuffer(RenderType.entityTranslucent(pr.getTextureLocation(pl)));
        for (ModelPart part : new ModelPart[]{bone, sleeve}) {
            boolean seen = part.visible, skip = part.skipDraw;
            var was = part.storePose();
            part.visible = part == bone || pl.isModelPartShown(side < 0 ? PlayerModelPart.LEFT_SLEEVE : PlayerModelPart.RIGHT_SLEEVE);
            part.skipDraw = false;
            part.setPos(0, 0, 0);
            part.setRotation(0, 0, 0);
            part.render(ps, vc, p.light(), OverlayTexture.NO_OVERLAY);
            part.loadPose(was);
            part.visible = seen;
            part.skipDraw = skip;
        }
        ps.popPose();
    }
}
