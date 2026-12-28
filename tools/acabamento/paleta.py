"""
Troca os tons antigos pelos novos direto nas texturas prontas, sem tocar em modelo nem UV: cada pixel acha seu lugar na rampa antiga
da familia do bloco e recebe o mesmo lugar na rampa nova. Parte sempre da copia em originais/texturas.
Uso: python tools/acabamento/paleta.py
"""
import glob, json, os, shutil
from concurrent.futures import ProcessPoolExecutor
import numpy as np
from PIL import Image, ImageFilter
AQUI = os.path.dirname(os.path.abspath(__file__)); T = os.path.join(AQUI, "..", "..", "src", "main", "resources", "assets", "modtek", "textures", "block"); O = os.path.join(AQUI, "originais", "texturas")
A, N = (json.load(open(os.path.join(AQUI, f"paleta_{x}.json"))) for x in ("antiga", "nova"))
FORA = ("acabamento", "neural_bench", "engineering_workbench", "cnc_lathe", "arc_cutter", "induction_furnace", "resonant_hammer", "conveyor", "mechanical_arm", "mechanical_saw", "mechanical_drill", "mechanical_harvester",
        "atomized_engine", "peltier_generator", "piezo_generator", "wind_turbine", "item_drum.", "workshop_", "ceramic_", "titanium_")               # ja feitas, ou pintadas por decoracao/novo_estilo.py


def kits():
    """nome -> (rampas antigas, rampas novas)"""
    k = {}
    for base, over in (("neutra", "familias"), ("era2", "usinas")):
        k[base] = (A[base], N[base])
        for f in A[over]: k[base + ":" + f] = ({**A[base], **A[over][f]}, {**N[base], **N[over][f]})
    return k


def projeta(c, R):
    """Distancia de cada cor a linha da rampa e a posicao nela (0..4)."""
    R = np.array(R, float); d, t = np.full(len(c), 1e9), np.zeros(len(c))
    for i in range(4):
        v = R[i + 1] - R[i]; s = np.clip(((c - R[i]) @ v) / max(1e-6, v @ v), 0, 1); e = np.linalg.norm(c - R[i] - s[:, None] * v, axis=1); m = e < d; d[m] = e[m]; t[m] = i + s[m]
    return d, t


def limpo(im):
    """Tira o chuvisco das chapas (diferenca fraca para os vizinhos), sem tocar em linha nem borda."""
    a = np.array(im)
    if im.width > 64: return a
    m = np.array(im.convert("RGB").filter(ImageFilter.MedianFilter(5))); fraco = (np.abs(a[..., :3].astype(int) - m).max(2) < (90 if os.path.basename(im.filename_).startswith("sg_frame") else 20)) & (a[..., 3] > 200); a[..., :3][fraco] = m[fraco]; return a


def faz(f):
    n = os.path.basename(f); o = os.path.join(O, n)
    if not os.path.exists(o): shutil.copyfile(f, o)
    im = Image.open(o).convert("RGBA"); im.filename_ = n; im = limpo(im); px = im.reshape(-1, 4); vis = px[:, 3] > 8; cor, inv = np.unique(px[:, :3], axis=0, return_inverse=True); inv = inv.ravel(); c = cor.astype(float); peso = np.bincount(inv, vis, len(cor)); melhor = None
    for nome, (a, b) in KITS.items():
        ks = [k for k in a if k != "K"]; D, Tt = map(np.array, zip(*(projeta(c, a[k]) for k in ks))); i = D.argmin(0); d = D.min(0); nota = (np.minimum(d, 30) * peso).sum()
        if melhor is None or nota < melhor[0] - 1e-6: melhor = (nota, nome, ks, i, d, Tt[i, np.arange(len(c))], b)
    nota, nome, ks, i, d, t, b = melhor; R = np.array([b[k] for k in ks], float); j = np.minimum(3, t.astype(int)); g = (t - j)[:, None]; novo = R[i, j] * (1 - g) + R[i, j + 1] * g
    forca = np.clip((26 - d) / 10, 0, 1)[:, None]; r = np.clip(c * (1 - forca) + novo * forca, 0, 255).round().astype("uint8"); q = im.copy(); q[..., :3] = r[inv].reshape(im.shape[:2] + (3,)); Image.fromarray(q, "RGBA").save(f)
    return n, nome, round(float(nota / max(1, peso.sum())), 1)


KITS = kits()
if __name__ == "__main__":
    os.makedirs(O, exist_ok=True); fs = [f for f in sorted(glob.glob(os.path.join(T, "*.png"))) if not os.path.basename(f).startswith(FORA)]
    with ProcessPoolExecutor(14) as ex: R = list(ex.map(faz, fs, chunksize=4))
    print(len(R), "texturas"); print(" ".join(f"{n[:-4]}={k}({d})" for n, k, d in R if d > 8))
