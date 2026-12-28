"""
Malhas OBJ da Era 1 (curvas de verdade): o loader "forge:obj" do Forge 1.20.1 le .obj + .mtl.

Coordenadas: as funcoes recebem pontos no MESMO sistema dos cubos do era1 (bx 0..16 de quem olha a frente, y, z;
1 unidade = 1 pixel de modelo). Na escrita, x vira 16 - bx (como os JSON) e a ordem dos vertices e invertida para a
face continuar virada para fora; o OBJ sai em unidades de bloco (/16).

Textura: cada face aponta para uma imagem extra do atlas do bloco (`img`) com coordenadas (s, t) de 0..1 dentro
dela; depois que o atlas e montado, (s, t) vira UV do atlas. O material "glow" acende (emissive_ambient: Ka = 1).
"""
import math
import os

import numpy as np


FACE_RETA = [True]      # octogono com face para cima (False: com quina para cima, para cortar arcos ao meio)


class Mesh:
    def __init__(self):
        # cada face: (pontos [(bx, y, z)...] 3 ou 4, sts [(s, t)...], nome da imagem, emissiva)
        self.faces = []

    def add(self, pts, sts, img, glow=False):
        self.faces.append(([tuple(map(float, p)) for p in pts], [tuple(map(float, q)) for q in sts], img, glow))

    def add_out(self, pts, sts, img, glow, out):
        """Como add, mas garante que a face aponta para `out` (inverte a ordem se precisar)."""
        if np.dot(_normal(pts), np.asarray(out, float)) < 0:
            pts, sts = pts[::-1], sts[::-1]
        self.add(pts, sts, img, glow)

    # ------------------------------------------------------------------ formas
    def lathe_z(self, cx, cy, profile, img, segs=24, glow=False, a0=0.0):
        """Superficie de revolucao em torno de um eixo paralelo a Z passando por (cx, cy) (escotilha, aros).
        `profile` = [(r, z), ...]; a face da frente (z menor) e a "base" do perfil."""
        self._revolve(lambda r, ax, t: (cx + r * math.cos(t), cy + r * math.sin(t), ax),
                      lambda dr, dax, t: (dax * math.cos(t), dax * math.sin(t), -dr), profile, img, segs, glow, a0)

    def cylinder(self, p0, p1, r, img, segs=8, glow=False, caps=True):
        """Tubo reto de raio r entre os pontos p0 e p1 (bobinas, tubulacao)."""
        p0, p1 = np.array(p0, float), np.array(p1, float)
        ax = p1 - p0
        L = np.linalg.norm(ax)
        ax /= L
        ref = np.array([0.0, 1.0, 0.0]) if abs(ax[1]) < .9 else np.array([1.0, 0.0, 0.0])
        u = np.cross(ax, ref)
        u /= np.linalg.norm(u)
        v = np.cross(ax, u)
        prof = [(0, 0), (r, 0), (r, L), (0, L)] if caps else [(r, 0), (r, L)]
        self._revolve(lambda rr, h, t: tuple(p0 + ax * h + (u * math.cos(t) + v * math.sin(t)) * rr),
                      lambda dr, dh, t: tuple((u * math.cos(t) + v * math.sin(t)) * dh - ax * dr),
                      prof, img, segs, glow, 0.0)

    def lathe(self, cx, cz, profile, img, segs=24, glow=False, a0=0.0):
        """Superficie de revolucao em torno do eixo Y passando por (cx, cz). `profile` = [(r, y), ...]: subindo pelo
        lado de fora e entrando pelo topo (a orientacao das faces e garantida pela normal do perfil)."""
        self._revolve(lambda r, y, t: (cx + r * math.cos(t), y, cz + r * math.sin(t)),
                      lambda dr, dy, t: (dy * math.cos(t), -dr, dy * math.sin(t)), profile, img, segs, glow, a0)

    def _revolve(self, point, outward, profile, img, segs, glow, a0):
        """point(r, axial, t) -> (bx, y, z); outward(dr, daxial, t) -> direcao para fora da faixa do perfil."""
        lengths = [0.0]
        for (r0, y0), (r1, y1) in zip(profile, profile[1:]):
            lengths.append(lengths[-1] + math.hypot(r1 - r0, y1 - y0))
        total = lengths[-1] or 1.0
        rmax = max(r for r, _ in profile)
        if segs > 6 and rmax <= 9:                       # curva em faces retas (octogono), como pixel art em volume
            segs, a0 = 8, a0 + (math.pi / 8 if FACE_RETA[0] else 0)
        chord = min(1.0, 2 * rmax * math.sin(math.pi / segs) / 8)       # faces com texel do tamanho certo
        for i in range(segs):
            t0, t1 = a0 + 2 * math.pi * i / segs, a0 + 2 * math.pi * (i + 1) / segs
            for j, ((r0, y0), (r1, y1)) in enumerate(zip(profile, profile[1:])):
                if abs(r0 - r1) < 1e-9 and abs(y0 - y1) < 1e-9:
                    continue
                A, B, C, D = point(r0, y0, t0), point(r1, y1, t0), point(r1, y1, t1), point(r0, y0, t1)
                s0, s1 = (0.0, chord) if segs == 8 else (i / segs, (i + 1) / segs)
                v0, v1 = 1 - lengths[j] / total, 1 - lengths[j + 1] / total
                out = outward(r1 - r0, y1 - y0, (t0 + t1) / 2)
                self.add_out([A, B, C, D], [(s0, v0), (s0, v1), (s1, v1), (s1, v0)], img, glow, out)

    def ribbon(self, centers, tangents, radials, width, thick, img, glow=False):
        """Fita varrida (pa helicoidal): em cada estacao k, um retangulo width (na tangente) x thick (no raio)
        centrado em centers[k]. Gera as 4 faces compridas e as 2 tampas."""
        n = len(centers)
        ring = []
        for c, tg, rd in zip(centers, tangents, radials):
            c, tg, rd = np.array(c), np.array(tg), np.array(rd)
            hw, ht = tg * width / 2, rd * thick / 2
            ring.append([c - hw - ht, c + hw - ht, c + hw + ht, c - hw + ht])   # dentro-esq, dentro-dir, fora-dir, fora-esq
        sides = ((3, 2, .25, .75), (1, 0, .25, .75), (2, 1, .75, 1.0), (0, 3, 0.0, .25))  # fora, dentro, borda, borda
        for k in range(n - 1):
            ta, tb = 1 - k / (n - 1), 1 - (k + 1) / (n - 1)
            mid = (np.array(centers[k]) + np.array(centers[k + 1])) / 2
            for (a, b, s0, s1) in sides:
                P0, P1 = ring[k][a], ring[k][b]
                Q0, Q1 = ring[k + 1][a], ring[k + 1][b]
                out = (P0 + P1 + Q0 + Q1) / 4 - mid
                self.add_out([P0, P1, Q1, Q0], [(s0, ta), (s1, ta), (s1, tb), (s0, tb)], img, glow, out)
        for k, nb in ((0, 1), (n - 1, n - 2)):
            q = ring[k]
            out = np.array(centers[k]) - np.array(centers[nb])
            self.add_out([q[0], q[1], q[2], q[3]], [(0, 0), (1, 0), (1, .1), (0, .1)], img, glow, out)

    def box(self, frm, to, img, glow=False):
        """Caixa alinhada (bx, y, z). Cada face usa a imagem inteira."""
        x0, y0, z0 = frm
        x1, y1, z1 = to
        quads = [
            [(x0, y1, z0), (x0, y1, z1), (x1, y1, z1), (x1, y1, z0)],   # cima  (+y)
            [(x0, y0, z1), (x0, y0, z0), (x1, y0, z0), (x1, y0, z1)],   # baixo (-y)
            [(x1, y1, z0), (x1, y0, z0), (x0, y0, z0), (x0, y1, z0)],   # z0
            [(x0, y1, z1), (x0, y0, z1), (x1, y0, z1), (x1, y1, z1)],   # z1
            [(x0, y1, z0), (x0, y0, z0), (x0, y0, z1), (x0, y1, z1)],   # x0
            [(x1, y1, z1), (x1, y0, z1), (x1, y0, z0), (x1, y1, z0)],   # x1
        ]
        for q in quads:
            self.add(q, [(0, 0), (0, 1), (1, 1), (1, 0)], img, glow)

    def moved(self, dx=0.0, dy=0.0, dz=0.0):
        m = Mesh()
        for pts, sts, img, glow in self.faces:
            m.faces.append(([(x + dx, y + dy, z + dz) for x, y, z in pts], sts, img, glow))
        return m


def _normal(pts):
    # soma de todas as arestas (Newell): acerta tambem quando dois vertices coincidem (tampa de cilindro)
    v = np.array(pts, float)
    n = sum((np.cross(v[i] - v[0], v[(i + 1) % len(v)] - v[0]) for i in range(1, len(v) - 1)), np.zeros(3))
    ln = np.linalg.norm(n)
    return n / ln if ln > 1e-12 else np.array([0.0, 1.0, 0.0])


def to_local(mesh, yoff=0.0, mirror=True):
    """Faces em coordenadas locais do bloco (x = 16 - bx, y - yoff), em pixels, com a ordem corrigida."""
    out = []
    for pts, sts, img, glow in mesh.faces:
        lp = [((16 - x) if mirror else x, y - yoff, z) for x, y, z in pts]
        lsts = list(sts)
        if mirror:
            lp, lsts = lp[::-1], lsts[::-1]
        out.append((lp, lsts, img, glow))
    return out


def atlas_uv(img_pos, size, pad, img, s, t):
    """(s, t) dentro da imagem `img` -> UV do atlas (0..1, v de cima para baixo)."""
    (ox, oy), (w, h) = img_pos[img]
    return (ox + pad + s * w) / size, (oy + pad + t * h) / size


def write_obj(path_obj, faces_local, img_pos, size, pad, name):
    """Escreve .obj + .mtl (materiais: metal e glow). UV com v invertido (o JSON usa flip_v)."""
    os.makedirs(os.path.dirname(path_obj), exist_ok=True)
    mtl = os.path.splitext(os.path.basename(path_obj))[0] + ".mtl"
    vs, vts, vns, fs = [], [], [], {"metal": [], "glow": []}
    for pts, sts, img, glow in faces_local:
        n = _normal(pts)
        vns.append(n)
        ids = []
        for p, (s, t) in zip(pts, sts):
            vs.append(p)
            u, v = atlas_uv(img_pos, size, pad, img, s, t)
            vts.append((u, 1 - v))
            ids.append((len(vs), len(vts), len(vns)))
        fs["glow" if glow else "metal"].append(ids)
    with open(path_obj, "w", encoding="utf-8", newline="\n") as fh:
        norm = path_obj.replace(os.sep, "/")
        rel = norm.split("/assets/modtek/", 1)[1] if "/assets/modtek/" in norm else mtl
        mtl_rl = "modtek:" + os.path.dirname(rel) + "/" + mtl     # caminho completo: o Forge nao adivinha a pasta
        fh.write(f"# ModTek Era 1 - {name} (gerado por tools/era1/obj3d.py)\nmtllib {mtl_rl}\n")
        for x, y, z in vs:
            fh.write(f"v {x / 16:.5f} {y / 16:.5f} {z / 16:.5f}\n")
        for u, v in vts:
            fh.write(f"vt {u:.6f} {v:.6f}\n")
        for n in vns:
            fh.write(f"vn {n[0]:.4f} {n[1]:.4f} {n[2]:.4f}\n")
        for matname, faces in fs.items():
            if not faces:
                continue
            fh.write(f"usemtl {matname}\n")
            for ids in faces:
                fh.write("f " + " ".join(f"{a}/{b}/{c}" for a, b, c in ids) + "\n")
    with open(os.path.join(os.path.dirname(path_obj), mtl), "w", encoding="utf-8", newline="\n") as fh:
        fh.write("newmtl metal\nKa 0 0 0\nKd 1 1 1\nmap_Kd #0\n\nnewmtl glow\nKa 1 1 1\nKd 1 1 1\nmap_Kd #0\n")


def obj_model_json(obj_rl, tex_ref, render_type="minecraft:cutout"):
    """Modelo JSON que carrega o .obj pelo loader do Forge."""
    return {"loader": "forge:obj", "model": obj_rl, "flip_v": True, "automatic_culling": False,
            "shade_quads": True, "emissive_ambient": True, "render_type": render_type,
            "textures": {"0": tex_ref, "particle": tex_ref}}


def preview_tris(faces_local, img_pos, size, pad):
    """Triangulos para a previa: (vertices em px locais 3x3, uvs do atlas 3x2, emissiva)."""
    tris = []
    for pts, sts, img, glow in faces_local:
        uvs = [atlas_uv(img_pos, size, pad, img, s, t) for s, t in sts]
        for a, b, c in ((0, 1, 2), (0, 2, 3)) if len(pts) == 4 else ((0, 1, 2),):
            tris.append((np.array([pts[a], pts[b], pts[c]], float), np.array([uvs[a], uvs[b], uvs[c]], float), glow))
    return tris
