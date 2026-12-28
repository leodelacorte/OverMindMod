"""Item 22: porta, alcapao, mesa, duto e uma peca propria por paleta. Textura 32x32, formas grandes, sem ruido."""
import os
from PIL import Image, ImageDraw
from lib import *

P = {"workshop": dict(n=("de Oficina", "Workshop"), lo="2b2e33", mid="4a5059", hi="6a727c", face="666e78", d="c89b54", dl="eccb92", dd="8a6630",
                      glow="ffb347", mat="iron_plate"),
     "ceramic": dict(n=("de Cerâmica", "Ceramic"), lo="7f8383", mid="c3bfb4", hi="f1eee6", face="dcd8cd", d="c9a05a", dl="edd09a", dd="8f6a33",
                     glow="b4e8fa", mat="brass_plate"),
     "titanium": dict(n=("de Titânio", "Titanium"), lo="1d2026", mid="363c47", hi="646d7c", face="4d5461", d="aeb6c0", dl="e4e8ec", dd="7a828c",
                      glow="35d6f0", mat="titanium_plate")}
SIG = {"workshop": ("shelf", "Estante de Ferramentas", "Tool Shelf"), "ceramic": ("cabinet", "Armário de Laboratório", "Lab Cabinet"),
       "titanium": ("console", "Console de Controle", "Control Console")}


class Tex:
    def __init__(self, p, bg="face"):
        self.p = p
        self.im = Image.new("RGBA", (32, 32), self.c(bg) if bg else (0, 0, 0, 0))
        self.g = ImageDraw.Draw(self.im)

    def c(self, k):
        s = self.p.get(k, k)
        return tuple(int(s[i:i + 2], 16) for i in (0, 2, 4)) + (255,)

    def r(self, x0, y0, x1, y1, k):
        self.g.rectangle((x0, y0, x1 - 1, y1 - 1), fill=self.c(k))
        return self

    def hole(self, x0, y0, x1, y1):
        self.g.rectangle((x0, y0, x1 - 1, y1 - 1), fill=(0, 0, 0, 0))
        return self

    def plate(self, x0, y0, x1, y1, base="face", inset=False):
        hi, lo = ("lo", "hi") if inset else ("hi", "lo")
        return self.r(x0, y0, x1, y1, base).r(x0, y0, x1, y0 + 1, hi).r(x0, y1 - 1, x1, y1, lo).r(x0, y0, x0 + 1, y1, hi).r(x1 - 1, y0, x1, y1, lo)

    def rivet(self, x, y):
        return self.r(x, y, x + 2, y + 2, "d").r(x, y, x + 1, y + 1, "dl")

    def save(self, name):
        self.im.save(os.path.join(A, "textures/block", name + ".png"))


def textures(e, p):
    frame = lambda: Tex(p, "mid").plate(0, 0, 32, 32, "mid")
    top, bot = frame().plate(3, 3, 29, 32), frame().plate(3, 0, 29, 29)
    if e == "workshop":            # janela quadrada com grade e duas chapas rebitadas
        top.plate(8, 7, 24, 21, "lo", True).hole(10, 9, 22, 19).r(15, 9, 17, 19, "mid").r(10, 13, 22, 15, "mid")
        bot.plate(7, 4, 25, 14).plate(7, 17, 25, 26)
        for x in (8, 22):
            for y in (5, 11, 18, 23):
                bot.rivet(x, y)
    elif e == "ceramic":           # vigia redonda com aro de latao
        top.g.ellipse((8, 6, 23, 21), fill=top.c("dd"))
        top.g.ellipse((9, 7, 22, 20), fill=top.c("d"))
        top.g.ellipse((11, 9, 20, 18), fill=(0, 0, 0, 0))
        bot.plate(8, 6, 24, 22, "mid", True).r(10, 13, 22, 15, "d")
    else:                          # duas folhas com faixa de luz no meio
        for t in (top, bot):
            t.r(14, 0, 18, 32, "lo").r(15, 0, 17, 32, "glow")
            t.plate(5, 6, 12, 26, "mid").plate(20, 6, 27, 26, "mid")
    top.r(24, 26, 28, 30, "d")
    bot.r(24, 1, 28, 6, "d").r(24, 1, 25, 6, "dl")
    top.save(e + "_door_top"), bot.save(e + "_door_bottom")
    ic = Image.new("RGBA", (32, 32), (0, 0, 0, 0))
    both = Image.new("RGBA", (32, 64))
    both.paste(top.im, (0, 0)), both.paste(bot.im, (0, 32))
    ic.paste(both.resize((16, 32), Image.NEAREST), (8, 0))
    ic.save(os.path.join(A, "textures/item", e + "_door.png"))

    t = frame().plate(3, 3, 29, 29)
    if e == "workshop":
        for y in (7, 13, 19):
            t.plate(7, y, 25, y + 4, "lo", True).hole(8, y + 1, 24, y + 3)
    elif e == "ceramic":
        for x in (6, 18):
            for y in (6, 18):
                t.plate(x, y, x + 8, y + 8, "mid", True).hole(x + 2, y + 2, x + 6, y + 6)
    else:
        t.r(6, 15, 26, 17, "glow").plate(8, 7, 24, 12, "mid", True).plate(8, 20, 24, 25, "mid", True)
    for x in (4, 26):
        for y in (4, 26):
            t.rivet(x, y)
    t.save(e + "_trapdoor")

    Tex(p, "face").plate(0, 0, 32, 32).plate(3, 3, 29, 29).r(3, 14, 29, 18, "d").r(3, 14, 29, 15, "dl").save(e + "_table_top")
    Tex(p, "mid").plate(0, 0, 32, 32, "mid").r(0, 0, 32, 4, "hi").save(e + "_table_side")
    duct = Tex(p, "mid").plate(0, 0, 32, 32, "mid").r(9, 0, 13, 32, "hi").r(23, 0, 26, 32, "lo")
    for y in (2, 26):
        duct.plate(0, y, 32, y + 4, "d")
    duct.save(e + "_duct")
    Tex(p, "mid").plate(0, 0, 32, 32, "mid").plate(6, 6, 26, 26, "lo", True).plate(12, 12, 20, 20, "d").save(e + "_duct_end")

    side = Tex(p).plate(0, 0, 32, 32).plate(3, 3, 29, 29, "face", True)
    side.save(e + "_" + SIG[e][0] + "_side")
    f = Tex(p, "mid").plate(0, 0, 32, 32, "mid")
    if e == "workshop":            # duas prateleiras com ferramentas penduradas
        f.plate(3, 3, 29, 29, "lo", True).r(3, 15, 29, 18, "d").r(3, 15, 29, 16, "dl")
        f.r(7, 5, 9, 13, "hi").r(5, 5, 11, 8, "hi").r(15, 6, 17, 14, "d").r(14, 5, 18, 7, "hi").r(23, 5, 25, 14, "hi").r(21, 5, 27, 7, "hi")
        f.plate(5, 20, 14, 28, "face").plate(17, 22, 27, 28, "d")
    elif e == "ceramic":           # portas de vidro com frascos e gaveta
        for x in (3, 17):
            f.plate(x, 3, x + 12, 22, "face").plate(x + 2, 5, x + 10, 20, "lo", True)
            f.r(x + 3, 13, x + 6, 19, "glow").r(x + 4, 10, x + 5, 13, "hi").r(x + 7, 15, x + 9, 19, "d")
        f.plate(3, 23, 29, 29, "face").r(13, 25, 19, 27, "d")
    else:                          # tela com grafico e teclas
        f.plate(3, 3, 29, 20, "lo", True).r(5, 5, 27, 18, "101418")
        for x, h in ((6, 4), (10, 7), (14, 5), (18, 10), (22, 8)):
            f.r(x, 18 - h, x + 3, 18, "glow")
        f.plate(3, 21, 29, 29, "face")
        for x in range(5, 26, 4):
            f.plate(x, 23, x + 3, 27, "d")
    f.save(e + "_" + SIG[e][0] + "_front")


def models(e, p):
    n = lambda s: e + "_" + s
    B = lambda s: "modtek:block/" + n(s)
    M = lambda name, o: wj(os.path.join(A, "models/block", name + ".json"), o)
    I = lambda name, o: wj(os.path.join(A, "models/item", name + ".json"), o)
    S = lambda name, o: wj(os.path.join(A, "blockstates", name + ".json"), o)
    cut = {"render_type": "minecraft:cutout"}
    # porta
    tex = {"top": B("door_top"), "bottom": B("door_bottom")}
    for half, h in (("bottom", "lower"), ("top", "upper")):
        for side in ("left", "right"):
            for o in ("", "_open"):
                M(n("door_%s_%s%s" % (half, side, o)), dict({"parent": "minecraft:block/door_%s_%s%s" % (half, side, o), "textures": tex}, **cut))
    var = {}
    base = {"east": 0, "south": 90, "west": 180, "north": 270}
    for facing, y in base.items():
        for half, h in (("lower", "bottom"), ("upper", "top")):
            for hinge in ("left", "right"):
                for opened in (False, True):
                    rot = y if not opened else (y + (90 if hinge == "left" else 270)) % 360
                    v = {"model": B("door_%s_%s%s" % (h, hinge, "_open" if opened else ""))}
                    if rot:
                        v["y"] = rot
                    var["facing=%s,half=%s,hinge=%s,open=%s" % (facing, half, hinge, str(opened).lower())] = v
    S(n("door"), {"variants": var})
    I(n("door"), {"parent": "minecraft:item/generated", "textures": {"layer0": "modtek:item/" + n("door")}})
    # alcapao
    for kind in ("bottom", "top", "open"):
        M(n("trapdoor_" + kind), dict({"parent": "minecraft:block/template_orientable_trapdoor_" + kind, "textures": {"texture": B("trapdoor")}}, **cut))
    var = {}
    for facing, y in {"north": 0, "east": 90, "south": 180, "west": 270}.items():
        for half in ("bottom", "top"):
            for opened in (False, True):
                v = {"model": B("trapdoor_" + ("open" if opened else half))}
                rot = y
                if opened and half == "top":
                    v["x"], rot = 180, (y + 180) % 360
                if rot:
                    v["y"] = rot
                var["facing=%s,half=%s,open=%s" % (facing, half, str(opened).lower())] = v
    S(n("trapdoor"), {"variants": var})
    I(n("trapdoor"), {"parent": B("trapdoor_bottom")})

    def box(a, b, faces):
        return {"from": a, "to": b, "faces": {f: {"texture": t} for f, t in faces.items()}}
    all6 = lambda t, top=None: {f: (top if top and f in ("up", "down") else t) for f in ("north", "south", "east", "west", "up", "down")}
    legs = [box([x, 0, z], [x + 2, 13, z + 2], all6("#side")) for x in (1, 13) for z in (1, 13)]
    M(n("table"), {"parent": "minecraft:block/block", "textures": {"top": B("table_top"), "side": B("table_side"), "particle": B("table_side")},
                   "elements": [box([0, 13, 0], [16, 16, 16], all6("#side", "#top"))] + legs})
    S(n("table"), {"variants": {"": {"model": B("table")}}})
    I(n("table"), {"parent": B("table")})
    M(n("duct"), {"parent": "minecraft:block/block", "textures": {"side": B("duct"), "end": B("duct_end"), "particle": B("duct")},
                  "elements": [box([4, 0, 4], [12, 16, 12], all6("#side", "#end"))]})
    S(n("duct"), {"variants": {"axis=y": {"model": B("duct")}, "axis=z": {"model": B("duct"), "x": 90},
                               "axis=x": {"model": B("duct"), "x": 90, "y": 90}}})
    I(n("duct"), {"parent": B("duct")})
    sig = SIG[e][0]
    M(n(sig), {"parent": "minecraft:block/orientable", "textures": {"front": B(sig + "_front"), "side": B(sig + "_side"), "top": B(sig + "_side")}})
    S(n(sig), {"variants": {"facing=" + f: ({"model": B(sig), "y": y} if y else {"model": B(sig)})
                            for f, y in {"north": 0, "east": 90, "south": 180, "west": 270}.items()}})
    I(n(sig), {"parent": B(sig)})


def data(e, p):
    pieces = {"door": ("Porta", "Door", ["MM", "MM", "MM"], 3), "trapdoor": ("Alçapão", "Trapdoor", ["MMM", "MMM"], 2),
              "table": ("Mesa", "Table", ["MMM", "M M"], 3), "duct": ("Duto", "Duct", ["M", "M", "M"], 8),
              SIG[e][0]: (SIG[e][1], SIG[e][2], ["MMM", "MCM", "MMM"], 2)}
    names = {}
    for k, (pt, en, pattern, count) in pieces.items():
        bid = e + "_" + k
        bench(bid, pattern, {"M": p["mat"], "C": "minecraft:chest"} if "C" in "".join(pattern) else {"M": p["mat"]}, count=count, kind="minecraft:crafting_shaped")
        entry = {"type": "minecraft:item", "name": "modtek:" + bid}
        if k == "door":
            entry["conditions"] = [{"condition": "minecraft:block_state_property", "block": "modtek:" + bid, "properties": {"half": "lower"}}]
        wj(os.path.join(D, "loot_tables/blocks", bid + ".json"), {"type": "minecraft:block", "pools": [
            {"rolls": 1, "entries": [entry], "conditions": [{"condition": "minecraft:survives_explosion"}]}]})
        full = k in ("shelf", "cabinet", "console")
        names["block.modtek." + bid] = (pt if full else pt + " " + p["n"][0], en if full else p["n"][1] + " " + en)
    lang(names)
    return ["modtek:%s_%s" % (e, k) for k in pieces]


ids = []
for e, p in P.items():
    textures(e, p), models(e, p)
    ids += data(e, p)
tag = os.path.join(RES, "data/minecraft/tags/blocks/mineable/pickaxe.json")
t = json.load(open(tag, encoding="utf-8"))
t["values"] += [i for i in ids if i not in t["values"]]
wj(tag, t)

# previa
names = [e + "_" + k for e in P for k in ("door_top", "door_bottom", "trapdoor", "table_top", "duct", SIG[e][0] + "_front")]
sheet = Image.new("RGBA", (6 * 132, 3 * 132), (30, 33, 38, 255))
for i, nm in enumerate(names):
    im = Image.open(os.path.join(A, "textures/block", nm + ".png")).resize((128, 128), Image.NEAREST)
    sheet.paste(im, (i % 6 * 132 + 2, i // 6 * 132 + 2), im)
sheet.save(os.path.join(os.path.dirname(__file__), "previa_decor.png"))

J = "core/ModDecor.java"
sub(J, "        add(e + \"_panel_smooth\", () -> new Block(p.get()));                                // painel liso que se junta\n",
"""        add(e + "_panel_smooth", () -> new Block(p.get()));                                // painel liso que se junta
        RegistryObject<Block> door = BLOCKS.register(e + "_door", () -> new DoorBlock(open.get(), BlockSetType.STONE));
        ITEMS.register(e + "_door", () -> new DoubleHighBlockItem(door.get(), new Item.Properties()));
        ALL.put(e + "_door", door);
        add(e + "_trapdoor", () -> new TrapDoorBlock(open.get(), BlockSetType.STONE));
        add(e + "_table", () -> new ShapedDecor.Table(p.get().noOcclusion()));
        add(e + "_duct", () -> new ShapedDecor.Duct(p.get().noOcclusion()));
        add(e + "_" + signature, () -> new ShapedDecor.Front(p.get()));
""")
sub(J, "int light) {\n        Supplier", "int light, String signature) {\n        Supplier")
sub(J, "SoundType.METAL, 14);", "SoundType.METAL, 14, \"shelf\");")
sub(J, "SoundType.DEEPSLATE_TILES, 15);", "SoundType.DEEPSLATE_TILES, 15, \"cabinet\");")
sub(J, "SoundType.NETHERITE_BLOCK, 15);", "SoundType.NETHERITE_BLOCK, 15, \"console\");")
sub(J, "import net.minecraft.world.item.BlockItem;\n", "import net.minecraft.world.item.BlockItem;\nimport net.minecraft.world.item.DoubleHighBlockItem;\n"
    "import net.minecraft.world.level.block.DoorBlock;\nimport net.minecraft.world.level.block.TrapDoorBlock;\n"
    "import net.minecraft.world.level.block.state.properties.BlockSetType;\n")
java("core/ShapedDecor.java", '''
package com.modtek.core;

import net.minecraft.core.BlockPos;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.HorizontalDirectionalBlock;
import net.minecraft.world.level.block.RotatedPillarBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

/** Blocos de decoracao com formato proprio: mesa, duto (gira nos 3 eixos) e pecas com frente. */
public final class ShapedDecor {
    private ShapedDecor() {}

    public static class Table extends Block {
        private static final VoxelShape SHAPE = Shapes.or(Block.box(0, 13, 0, 16, 16, 16), Block.box(1, 0, 1, 3, 13, 3),
                Block.box(13, 0, 1, 15, 13, 3), Block.box(1, 0, 13, 3, 13, 15), Block.box(13, 0, 13, 15, 13, 15));

        public Table(Properties p) { super(p); }

        @Override
        @SuppressWarnings("deprecation")
        public VoxelShape getShape(BlockState s, BlockGetter l, BlockPos at, CollisionContext c) { return SHAPE; }
    }

    public static class Duct extends RotatedPillarBlock {
        private static final VoxelShape X = Block.box(0, 4, 4, 16, 12, 12), Y = Block.box(4, 0, 4, 12, 16, 12), Z = Block.box(4, 4, 0, 12, 12, 16);

        public Duct(Properties p) { super(p); }

        @Override
        @SuppressWarnings("deprecation")
        public VoxelShape getShape(BlockState s, BlockGetter l, BlockPos at, CollisionContext c) {
            return switch (s.getValue(AXIS)) {
                case X -> X;
                case Y -> Y;
                case Z -> Z;
            };
        }
    }

    public static class Front extends HorizontalDirectionalBlock {
        public Front(Properties p) {
            super(p);
            registerDefaultState(stateDefinition.any().setValue(FACING, net.minecraft.core.Direction.NORTH));
        }

        @Override
        protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> b) { b.add(FACING); }

        @Override
        public BlockState getStateForPlacement(BlockPlaceContext c) {
            return defaultBlockState().setValue(FACING, c.getHorizontalDirection().getOpposite());
        }
    }
}
''')
