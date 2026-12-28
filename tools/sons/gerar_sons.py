"""
Sons do ModTek por sintese (custo zero, 100% local): numpy + soundfile -> .ogg mono (o Minecraft so posiciona
no espaco sons MONO). Mesmo esquema das texturas: ajustar aqui e rodar de novo.

Cada maquina tem: start (partida), loop (trabalhando, emenda sem clique), stop (desligando) e extras.
Saida: src/main/resources/assets/modtek/sounds/<maquina>/<nome>.ogg  (+ copia de audicao em tools/sons/ouvir/)

Uso: python tools/sons/gerar_sons.py
"""
import os
import shutil

import numpy as np
import soundfile as sf

SR = 44100
HERE = os.path.dirname(os.path.abspath(__file__))
ROOT = os.path.abspath(os.path.join(HERE, "..", ".."))
OUT = os.path.join(ROOT, "src", "main", "resources", "assets", "modtek", "sounds")
LISTEN = os.path.join(HERE, "ouvir")
rng = np.random.default_rng(7)


# ============================================================================================
# Blocos basicos
# ============================================================================================
def t_axis(sec):
    return np.arange(int(sec * SR)) / SR


def tone(freq, sec, phase=0.0):
    """Senoide; `freq` pode ser numero ou vetor (glissando) -> integra a fase."""
    n = int(sec * SR)
    f = np.full(n, float(freq)) if np.isscalar(freq) else np.asarray(freq, float)
    return np.sin(2 * np.pi * np.cumsum(f) / SR + phase)


def noise(sec):
    return rng.standard_normal(int(sec * SR))


def lowpass(x, cutoff):
    """Passa-baixa de 1 polo (cutoff em Hz; pode ser vetor)."""
    c = np.broadcast_to(np.asarray(cutoff, float), x.shape)
    a = 1 - np.exp(-2 * np.pi * c / SR)
    y = np.empty_like(x)
    acc = 0.0
    for i in range(len(x)):
        acc += a[i] * (x[i] - acc)
        y[i] = acc
    return y


def highpass(x, cutoff):
    return x - lowpass(x, cutoff)


def bandpass(x, lo, hi):
    return lowpass(highpass(x, lo), hi)


def env(n, attack=0.01, release=0.05):
    e = np.ones(n)
    a, r = int(attack * SR), int(release * SR)
    if a:
        e[:a] = np.linspace(0, 1, a)
    if r:
        e[-r:] *= np.linspace(1, 0, r)
    return e


def norm(x, peak=0.8):
    m = np.max(np.abs(x)) or 1.0
    return x / m * peak


def seamless(x, fade=0.25):
    """Emenda o fim no comeco (crossfade) para o loop nao estalar."""
    f = int(fade * SR)
    head, body, tail = x[:f], x[f:-f], x[-f:]
    w = np.linspace(0, 1, f)
    return np.concatenate([body, tail * (1 - w) + head * w])


def mains_hum(sec, base=60.0, harmonics=((1, 1.0), (2, .55), (3, .3), (4, .18), (6, .08))):
    """Zumbido eletrico (rede + harmonicos), levemente desafinado para soar vivo."""
    t = t_axis(sec)
    x = np.zeros_like(t)
    for k, a in harmonics:
        x += a * np.sin(2 * np.pi * base * k * t + k) * (1 + .04 * np.sin(2 * np.pi * .37 * k * t))
    return x


def chime(freq, sec, decay=2.5, partials=((1, 1), (2.76, .4), (5.4, .2), (8.93, .08))):
    """Sino de cristal (parciais inarmonicas)."""
    t = t_axis(sec)
    x = np.zeros_like(t)
    for m, a in partials:
        x += a * np.sin(2 * np.pi * freq * m * t) * np.exp(-t * decay * m ** .5)
    return x * env(len(t), .002, .05)


def crackle(sec, rate=30, sharp=2500):
    """Estalos curtos aleatorios (arco, inducao)."""
    n = int(sec * SR)
    x = np.zeros(n)
    for p in rng.integers(0, n - 400, int(rate * sec)):
        L = int(rng.integers(60, 300))
        x[p:p + L] += rng.standard_normal(L) * np.exp(-np.arange(L) / (L / 4)) * rng.uniform(.3, 1)
    return highpass(x, sharp)


def save(machine, name, x, peak=0.8):
    x = norm(x, peak).astype(np.float32)
    d = os.path.join(OUT, machine)
    os.makedirs(d, exist_ok=True)
    path = os.path.join(d, name + ".ogg")
    sf.write(path, x, SR, format="OGG", subtype="VORBIS")
    os.makedirs(LISTEN, exist_ok=True)
    shutil.copy(path, os.path.join(LISTEN, f"{machine}_{name}.ogg"))
    print(f"  {machine}/{name}.ogg  {len(x) / SR:.2f}s")


# ============================================================================================
# Forno de Inducao: bobina de alta frequencia + zumbido de rede + estalos do metal esquentando
# ============================================================================================
def forno():
    # loop: 6 s. Zumbido 120 Hz grave + "canto" da bobina (~1,9 kHz com batimento) + rumor + estalos raros
    s = 6.0
    t = t_axis(s)
    hum = mains_hum(s, 60) * .5
    coil = (tone(1900, s) + .6 * tone(1907, s)) * .07 * (1 + .3 * np.sin(2 * np.pi * .5 * t))
    rumble = lowpass(noise(s), 180) * 1.4
    pops = crackle(s, rate=5, sharp=1800) * .5
    save("induction_furnace", "loop", seamless(hum + coil + rumble + pops), .55)

    # start: zumbido subindo (sobe tom e volume) + clique de contator
    s = 1.6
    t = t_axis(s)
    k = np.clip(t / 1.3, 0, 1) ** 1.5
    x = mains_hum(s, 60) * .5 * k + tone(600 + 1300 * k, s) * .06 * k + lowpass(noise(s), 180) * 1.2 * k
    click = np.zeros_like(t)
    click[:300] = rng.standard_normal(300) * np.exp(-np.arange(300) / 40)
    save("induction_furnace", "start", (x + click * .9) * env(len(t), .001, .15), .6)

    # stop: desce o tom e some
    s = 1.8
    t = t_axis(s)
    k = np.clip(1 - t / 1.6, 0, 1) ** 2
    x = mains_hum(s, 60) * .5 * k + tone(1900 * (.4 + .6 * k), s) * .06 * k + lowpass(noise(s), 160) * k
    save("induction_furnace", "stop", x * env(len(t), .005, .2), .55)

    # done: liga fundida pronta = "tim" metalico + chiado de resfriamento
    s = 1.5
    t = t_axis(s)
    ping = chime(880, s, decay=3.5) * .7
    hiss = bandpass(noise(s), 2500, 7000) * np.exp(-t * 2.5) * .5
    save("induction_furnace", "done", ping + hiss, .6)


# ============================================================================================
# Torre de Cristalizacao: frio (chiado de gas), borbulhar suave, sinos de cristal crescendo
# ============================================================================================
def cristalizacao():
    # loop: 8 s. Chiado frio + zumbido baixo + bolhas + sinos aleatorios graves/agudos (escala pentatonica)
    s = 8.0
    t = t_axis(s)
    hiss = bandpass(noise(s), 3000, 9000) * .25 * (1 + .25 * np.sin(2 * np.pi * .2 * t))
    hum = mains_hum(s, 50, ((1, 1), (2, .4), (3, .15))) * .25
    bub = np.zeros_like(t)
    for p in rng.integers(0, len(t) - 4000, 22):
        L = int(rng.integers(1500, 3500))
        f0 = rng.uniform(300, 700)
        tt = np.arange(L) / SR
        bub[p:p + L] += np.sin(2 * np.pi * (f0 + 900 * tt) * tt) * np.exp(-tt * 40) * .25
    chimes = np.zeros_like(t)
    scale = [1318.5, 1568.0, 1760.0, 2093.0, 2349.3, 2637.0]
    for k in range(9):
        p = int(rng.uniform(0, s - 2.2) * SR)
        c = chime(float(rng.choice(scale)), 2.0, decay=2.2) * rng.uniform(.12, .25)
        chimes[p:p + len(c)] += c
    save("crystallizer", "loop", seamless(hiss + hum + bub + chimes), .5)

    # start: rajada de gas frio abrindo (chiado que sobe) + acorde de cristal
    s = 2.0
    t = t_axis(s)
    gas = bandpass(noise(s), 1500, 8000) * np.clip(t / .4, 0, 1) * np.exp(-np.clip(t - .4, 0, None) * 2)
    chord = sum(chime(f, s, 2.0) for f in (1046.5, 1318.5, 1568.0)) * .35
    chord = np.concatenate([np.zeros(int(.25 * SR)), chord[:-int(.25 * SR)]])
    save("crystallizer", "start", gas * .6 + chord, .6)

    # stop: chiado descendo + um sino grave
    s = 1.8
    t = t_axis(s)
    gas = bandpass(noise(s), 1200, 6000) * np.exp(-t * 2.2)
    save("crystallizer", "stop", gas * .5 + chime(659.3, s, 2.5) * .4, .55)

    # pulse (choque termico): "crack" de gelo + cascata de sinos agudos
    s = 2.2
    t = t_axis(s)
    crack = crackle(.25, rate=180, sharp=1200) * 1.5
    crack = np.concatenate([crack, np.zeros(len(t) - len(crack))])
    casc = np.zeros_like(t)
    for i, f in enumerate((2637.0, 2349.3, 2093.0, 1760.0, 1568.0, 1318.5)):
        c = chime(f, 1.6, 3.0) * .3
        p = int((.08 + i * .09) * SR)
        casc[p:p + len(c)] += c[:len(casc) - p]
    save("crystallizer", "pulse", crack + casc, .65)


# ============================================================================================
# Demais maquinas
# ============================================================================================
def start_stop(machine, loop_fn, up=1.4, down=1.6, click=True):
    """Partida/parada genericas a partir do proprio som de loop: sobe/desce volume e tom (varispeed)."""
    for name, sec, rising in (("start", up, True), ("stop", down, False)):
        base = loop_fn(sec * 1.6)
        t = np.linspace(0, 1, int(sec * SR))
        k = t ** 1.4 if rising else (1 - t) ** 1.8
        rate = .55 + .45 * k                                   # varispeed: le o loop mais devagar no comeco/fim
        pos = np.cumsum(rate)
        pos = pos / pos[-1] * (len(base) - 2)
        x = np.interp(pos, np.arange(len(base)), base) * (0.15 + 0.85 * k)
        if click and rising:
            x[:300] += rng.standard_normal(300) * np.exp(-np.arange(300) / 40) * .8
        save(machine, name, x * env(len(x), .002, .12), .6)


def supercritico():
    def loop(s):
        t = t_axis(s)
        rotor = (tone(95, s) * .6 + tone(190, s) * .35 + tone(285, s) * .15) * (1 + .15 * np.sin(2 * np.pi * 7.5 * t))
        whine = tone(2400 + 40 * np.sin(2 * np.pi * .3 * t), s) * .05
        gas = bandpass(noise(s), 400, 3000) * .35 * (1 + .3 * np.sin(2 * np.pi * .8 * t))
        return rotor + whine + gas
    save("supercritical", "loop", seamless(loop(6.0)), .55)
    start_stop("supercritical", loop)


def reator_arco():
    def loop(s):
        t = t_axis(s)
        buzz = np.sign(tone(120, s)) * .12 + tone(240, s) * .2                 # zumbido de arco (onda quadrada)
        sizzle = bandpass(noise(s), 2000, 9000) * .4 * (1 + .5 * np.abs(np.sin(2 * np.pi * 3.3 * t)))
        zaps = crackle(s, rate=25, sharp=1500) * .9
        return lowpass(buzz, 3000) + sizzle + zaps
    save("arc_reactor", "loop", seamless(loop(5.0)), .55)
    start_stop("arc_reactor", loop)


def eletroquimica():
    def loop(s):
        t = t_axis(s)
        hum = mains_hum(s, 50, ((1, 1), (2, .5))) * .25
        bub = np.zeros_like(t)
        for p in rng.integers(0, len(t) - 4000, int(14 * s)):
            L = int(rng.integers(800, 2500))
            f0 = rng.uniform(250, 900)
            tt = np.arange(L) / SR
            bub[p:p + L] += np.sin(2 * np.pi * (f0 + 1500 * tt) * tt) * np.exp(-tt * 55) * rng.uniform(.15, .4)
        fizz = bandpass(noise(s), 4000, 10000) * .12
        return hum + bub + fizz
    save("electrochem", "loop", seamless(loop(6.0)), .5)
    start_stop("electrochem", loop, click=False)


def acelerador():
    def loop(s):
        t = t_axis(s)
        drone = tone(55, s) * .5 + tone(110.5, s) * .35 + tone(165, s) * .2
        sweep = tone(800 + 500 * np.sin(2 * np.pi * .25 * t), s) * .07         # feixe circulando ("vuuum")
        shimmer = bandpass(noise(s), 5000, 12000) * .08 * (1 + np.sin(2 * np.pi * 1.0 * t))
        return drone * (1 + .1 * np.sin(2 * np.pi * .25 * t)) + sweep + shimmer
    save("accelerator", "loop", seamless(loop(8.0)), .55)
    start_stop("accelerator", loop, up=2.2, down=2.4)
    s = 1.8                                                                    # colisao: estouro grave + brilho
    t = t_axis(s)
    boom = tone(70 * np.exp(-t * 1.5) + 30, s) * np.exp(-t * 3)
    zap = bandpass(noise(s), 1500, 10000) * np.exp(-t * 6) * .6
    save("accelerator", "collision", boom + zap + chime(1760, s, 3) * .2, .7)


def peltier():
    def loop(s):
        t = t_axis(s)
        fan = bandpass(noise(s), 300, 2500) * .5 * (1 + .12 * np.sin(2 * np.pi * 26 * t))   # helice (batida das pas)
        motor = tone(180, s) * .1 + tone(360, s) * .05
        return fan + motor
    save("peltier", "loop", seamless(loop(4.0)), .45)


def turbina():
    s = 6.0
    t = t_axis(s)
    whoosh = bandpass(noise(s), 150, 1200) * (1 + .7 * np.sin(2 * np.pi * 1.5 * t) ** 2)     # pas passando
    creak = lowpass(noise(s), 90) * .8
    bearing = tone(420, s) * .03
    save("wind_turbine", "loop", seamless(whoosh + creak + bearing), .5)


def piezo():
    s = .9                                                                      # pisada: "toc" + estalo de cristal
    t = t_axis(s)
    thud = lowpass(noise(s), 300) * np.exp(-t * 25) * 2
    snap = crackle(.06, rate=400, sharp=3000)
    snap = np.concatenate([np.zeros(int(.02 * SR)), snap, np.zeros(len(t) - len(snap) - int(.02 * SR))])
    save("piezo_generator", "strike", thud + snap * .7 + chime(2093, s, 7) * .25, .7)


def torno():
    s = 4.0
    t = t_axis(s)
    spindle = tone(330, s) * .3 + tone(660, s) * .12
    cut = bandpass(noise(s), 2500, 8000) * .35 * (.6 + .4 * np.abs(np.sin(2 * np.pi * 2 * t)))
    save("cnc_lathe", "loop", seamless(spindle + cut), .5)


def corte_arco():
    s = 4.0
    t = t_axis(s)
    sizzle = bandpass(noise(s), 1500, 9000) * .5 * (1 + .4 * np.sin(2 * np.pi * 9 * t))
    hum = np.sign(tone(100, s)) * .05
    save("arc_cutter", "loop", seamless(sizzle + crackle(s, 30, 2000) * .7 + lowpass(hum, 2000)), .5)


def cirurgia():
    """Camara Cirurgica: servos de precisao + monitor cardiaco (bipe a ~70 bpm) + zumbido do laser."""
    s = 6.0
    t = t_axis(s)
    servo = bandpass(noise(s), 600, 3000) * .25 * (.5 + .5 * np.abs(np.sin(2 * np.pi * .6 * t)))
    whine = tone(1400 + 300 * np.sin(2 * np.pi * .6 * t), s) * .04
    beep = np.zeros_like(t)
    for k in range(7):
        p0 = int(k * 0.857 * SR)
        L = int(.09 * SR)
        if p0 + L < len(t):
            beep[p0:p0 + L] += tone(1046.5, L / SR) * env(L, .005, .03) * .35
    laser = tone(3200, s) * .02 * (1 + np.sin(2 * np.pi * 9 * t))
    save("surgery", "loop", seamless(servo + whine + beep + laser), .5)
    s = 1.6
    save("surgery", "start", chime(880, s, 2.5) * .4 + chime(1318.5, s, 2.5) * .3 + bandpass(noise(s), 800, 4000) * np.exp(-t_axis(s) * 4) * .4, .6)
    s = 2.0
    save("surgery", "done", sum(chime(f, s, 2.2) * .3 for f in (1046.5, 1318.5, 1568.0, 2093.0)), .6)
    s = 1.4
    t = t_axis(s)
    save("surgery", "fail", (np.sign(tone(220 * (1 - .3 * t), s)) * .25 + crackle(s, 40, 1500) * .5) * np.exp(-t * 2), .6)


def fotonica():
    """Tecer luz: acorde cristalino com 'shimmer' subindo. Prisma: zumbido etereo em loop."""
    s = 1.4
    t = t_axis(s)
    sweep = tone(600 + 1800 * t / s, s) * .12 * np.exp(-t * 1.5)
    chord = sum(chime(f, s, 3.0) * .25 for f in (987.8, 1318.5, 1975.5))
    sh = bandpass(noise(s), 6000, 12000) * .15 * np.exp(-t * 3)
    save("photonic", "weave", sweep + chord + sh, .6)
    s = 6.0
    t = t_axis(s)
    pad = (tone(220, s) * .3 + tone(330.5, s) * .2 + tone(440.8, s) * .12) * (1 + .3 * np.sin(2 * np.pi * .4 * t))
    save("photon_prism", "loop", seamless(pad + bandpass(noise(s), 5000, 11000) * .05), .35)


def martelo():
    """Martelo Ressonante: batidas metalicas ritmadas + zumbido de cristal (sino grave)."""
    s = 4.0
    t = t_axis(s)
    hits = np.zeros_like(t)
    for k in range(8):
        p0 = int(k * .5 * SR)
        L = int(.3 * SR)
        hits[p0:p0 + L] += (chime(523.25, .3, 9) * .5 + lowpass(noise(.3), 600) * np.exp(-np.arange(L) / SR * 30) * 1.5)[:len(hits) - p0]
    hum = tone(196, s) * .12 * (1 + .3 * np.sin(2 * np.pi * 2 * t))
    save("resonant_hammer", "loop", seamless(hits + hum, .1), .55)


def beats(s, every, make):
    """Repete um golpe a cada `every` segundos."""
    x = np.zeros(int(s * SR))
    k = 0.0
    while k < s - .02:
        h = make()
        i = int(k * SR)
        x[i:i + len(h)] += h[:len(x) - i]
        k += every
    return x


def motor(s, f, rough=.5, wob=1.5):
    """Motor eletrico: fundamental com harmonicos e ronco filtrado."""
    t = t_axis(s)
    x = sum(a * np.sin(2 * np.pi * f * k * t + k + .25 * np.sin(2 * np.pi * wob * t)) for k, a in ((1, .6), (2, .35), (3, .2), (5, .08)))
    return x + lowpass(noise(s), f * 5) * rough


def automacao():
    """Maquinas utilitarias, drone e os efeitos avulsos que antes eram sons do Minecraft."""
    s = 4.0
    t = t_axis(s)
    servo = tone(310 + 60 * np.sin(2 * np.pi * .5 * t), s) * .16 + tone(620 + 120 * np.sin(2 * np.pi * .5 * t), s) * .07
    save("mechanical_arm", "loop", seamless(servo + motor(s, 70, .25) * .25), .3)
    clamp = lambda f: (chime(f, .16, 22) * .5 + lowpass(noise(.16), 1600) * np.exp(-t_axis(.16) * 45))
    save("mechanical_arm", "grab", np.concatenate([tone(np.linspace(420, 640, int(.09 * SR)), .09) * .15, clamp(900)]), .5)
    save("mechanical_arm", "drop", np.concatenate([clamp(700), tone(np.linspace(600, 380, int(.11 * SR)), .11) * .15]), .5)
    grind = bandpass(noise(s), 500, 2600) * (.5 + .5 * np.abs(np.sin(2 * np.pi * 7 * t)))
    rock = beats(s, .18, lambda: lowpass(noise(.12), 700) * np.exp(-t_axis(.12) * 40) * rng.uniform(.6, 1.4))
    save("mechanical_drill", "loop", seamless(motor(s, 62, .8) * .5 + grind * .5 + rock), .5)
    blade = motor(s, 118, .3, 3) * .45 + bandpass(noise(s), 2500, 7000) * .22 * (1 + .4 * np.sin(2 * np.pi * 23 * t))
    save("mechanical_saw", "loop", seamless(blade + tone(1480 + 15 * np.sin(2 * np.pi * 2 * t), s) * .07), .45)
    sw = beats(s, .1, lambda: bandpass(noise(.07), 1500, 6000) * np.hanning(int(.07 * SR)))
    save("mechanical_harvester", "loop", seamless(motor(s, 54, .3) * .45 + sw * .5), .4)
    laser = tone(88, s) * .4 + tone(176.6, s) * .25 + tone(1320 + 30 * np.sin(2 * np.pi * 5 * t), s) * .07 + bandpass(noise(s), 3000, 9000) * .06
    save("laser_quarry", "loop", seamless(laser * (1 + .25 * np.sin(2 * np.pi * 2 * t))), .45)
    hit = tone(np.linspace(2400, 500, int(.22 * SR)), .22) * np.exp(-t_axis(.22) * 14) * .5 + crackle(.22, 60, 1500) * .4
    save("laser_quarry", "hit", hit, .5)
    syn = tone(147, s) * .3 + tone(220.6, s) * .22 + tone(441, s) * .1 * (1 + np.sin(2 * np.pi * 1.5 * t)) + beats(s, .25, lambda: chime(1760, .1, 30) * .12)
    save("matter_synthesizer", "loop", seamless(syn, .1), .4)
    save("matter_synthesizer", "done", sum(np.pad(chime(f, 1.0, 4), (int(k * .07 * SR), int((3 - k) * .07 * SR))) for k, f in enumerate((659, 988, 1319, 1976))) * .3, .6)
    bub = beats(s, .13, lambda: np.sin(2 * np.pi * np.cumsum(np.linspace(rng.uniform(180, 420), rng.uniform(500, 900), int(.07 * SR))) / SR) * np.hanning(int(.07 * SR)) * rng.uniform(.2, 1))
    save("leaching_vat", "loop", seamless(bub * .6 + lowpass(noise(s), 500) * .5 + motor(s, 40, .1) * .12), .4)
    save("leaching_vat", "done", np.concatenate([bub[:int(.35 * SR)] * .6, chime(740, .6, 6) * .4]), .5)
    pump = beats(s, .5, lambda: lowpass(noise(.22), 420) * np.hanning(int(.22 * SR)) * 2)
    save("acid_recycler", "loop", seamless(pump + bub * .25 + motor(s, 50, .2) * .25, .1), .4)
    save("cryo_plant", "loop", seamless(bandpass(noise(s), 900, 5000) * .3 + motor(s, 48, .3) * .4 + tone(2100, s) * .015), .4)
    s2 = 2.0
    t2 = t_axis(s2)
    rot = sum(a * np.sin(2 * np.pi * f * t2 + .6 * np.sin(2 * np.pi * 4 * t2)) for f, a in ((190, .5), (203, .4), (381, .25), (760, .1)))
    save("drone", "hover", (rot + bandpass(noise(s2), 800, 4000) * .2) * env(len(t2), .25, .25), .35)
    save("build", "place", chime(1320, .28, 12) * .4 + tone(np.linspace(500, 1500, int(.28 * SR)), .28) * .12 * np.exp(-t_axis(.28) * 12), .45)
    save("shaping", "done", chime(1046, .5, 8) * .5 + np.pad(clamp(600), (0, int(.5 * SR) - int(.16 * SR))) * .6, .55)


# ============================================================================================
# Rodada de sons 2: partida/parada de quem nao tinha, blocos mudos, alarme, telas, tubos, sino
# Variantes: arquivo <nome>_v1.._v3 vira UM evento com 3 sons (o jogo sorteia) - ver sounds_json().
# ============================================================================================
def loop_de(machine):
    """Le o loop ja gerado da maquina e devolve uma funcao loop(s) que repete ele (para start_stop)."""
    x, _ = sf.read(os.path.join(OUT, machine, "loop.ogg"))
    def f(sec):
        n = int(sec * SR)
        return np.tile(x, n // len(x) + 1)[:n]
    return f


def rodada2():
    for m in ("cnc_lathe", "arc_cutter", "mechanical_drill", "mechanical_saw", "mechanical_harvester", "laser_quarry",
              "matter_synthesizer", "leaching_vat", "acid_recycler", "cryo_plant", "peltier", "resonant_hammer",
              "photon_prism", "mechanical_arm"):
        start_stop(m, loop_de(m), up=1.0, down=1.2)

    s = 4.0
    t = t_axis(s)
    # cubo de energia: zumbido de transformador (o volume acompanha a carga no jogo)
    save("energy_cube", "loop", seamless(mains_hum(s, 50) * .5 + bandpass(noise(s), 2000, 6000) * .03), .3)
    # datacenter: ventoinhas (ruido filtrado com batimento das pas) + zumbido
    fan = lambda f0, b: bandpass(noise(s), f0, f0 * 4) * (1 + .15 * np.sin(2 * np.pi * b * t))
    save("datacenter_rack", "loop", seamless(fan(500, 37) * .6 + mains_hum(s, 60) * .15 + tone(3200, s) * .01), .3)
    save("rack_cooler", "loop", seamless(fan(300, 23) * .8 + motor(s, 46, .1) * .2), .35)
    save("datacenter_ups", "loop", seamless(mains_hum(s, 60, ((1, 1), (2, .7), (3, .2))) * .6 + tone(15000 / 4, s) * .01), .25)
    save("pc_case", "loop", seamless(fan(700, 51) * .5 + tone(1900, s) * .01), .25)
    # roteador: zumbido baixo + bips curtos de pacote
    bips = beats(s, .21, lambda: tone(rng.choice((1800, 2400, 3000)), .025) * np.hanning(int(.025 * SR)) * rng.uniform(0, 1))
    save("network_router", "loop", seamless(mains_hum(s, 60) * .2 + bips * .5, .05), .25)
    save("uplink_antenna", "loop", seamless(tone(110 + 4 * np.sin(2 * np.pi * .25 * t), s) * .3 + bandpass(noise(s), 3000, 8000) * .05
                                            + beats(s, 1.0, lambda: tone(np.linspace(900, 1400, int(.15 * SR)), .15) * np.hanning(int(.15 * SR)) * .3)), .3)
    save("infinite_network_core", "loop", seamless(sum(tone(f, s) * a for f, a in ((55, .5), (82.5, .3), (110.3, .25), (220, .1)))
                                                    * (1 + .3 * np.sin(2 * np.pi * .2 * t)) + chime(1760, s, .7) * .05), .4)
    save("ai_terminal", "loop", seamless(mains_hum(s, 60) * .15 + tone(440 + 20 * np.sin(2 * np.pi * .3 * t), s) * .06
                                         + beats(s, .37, lambda: tone(rng.uniform(1200, 2600), .03) * np.hanning(int(.03 * SR)) * rng.uniform(0, .6))), .25)
    save("holo_projector", "loop", seamless(tone(660 + 8 * np.sin(2 * np.pi * 3 * t), s) * .15 + tone(990, s) * .08
                                            + bandpass(noise(s), 4000, 10000) * .05 * (1 + np.sin(2 * np.pi * .5 * t))), .25)
    save("echo_coil", "loop", seamless(sum(tone(f * (1 + .01 * np.sin(2 * np.pi * .3 * t)), s) * a for f, a in ((196, .4), (294, .25), (392.5, .15)))
                                       * (1 + .5 * np.sin(2 * np.pi * .5 * t))), .3)
    save("light_loom", "loop", seamless(tone(523, s) * .15 + tone(784.5, s) * .1 + beats(s, .5, lambda: chime(2093, .3, 10) * .15)), .3)
    # camera: servo (o volume acompanha o giro)
    save("security_camera", "servo", seamless(tone(520 + 40 * np.sin(2 * np.pi * 1.3 * t), s) * .25 + motor(s, 90, .15) * .2), .25)
    # sino ressonante: 3 badaladas diferentes (antes usava o sino do Minecraft)
    for k, f in enumerate((392, 440, 349), 1):
        save("resonant_bell", f"ring_v{k}", chime(f, 2.5, 1.4, ((1, 1), (2.4, .5), (3.9, .3), (5.4, .15), (8.9, .05))), .6)
    # alarme de maquina parada com problema (2 bipes curtos, discreto)
    a = t_axis(.09)
    bip = tone(1250, .09) * np.hanning(len(a))
    save("machine", "alarm", np.concatenate([bip, np.zeros(int(.07 * SR)), bip * .8]), .35)
    # telas: abrir e fechar (clique mecanico + tom)
    clic = lambda f: np.pad(lowpass(noise(.05), 3000) * np.exp(-t_axis(.05) * 90), (0, int(.12 * SR) - int(.05 * SR))) + chime(f, .12, 30) * .3
    save("gui", "open", np.concatenate([clic(1400), np.zeros(200)]), .3)
    save("gui", "close", np.concatenate([clic(1000), np.zeros(200)]), .25)
    # tubos: golfada de fluido e item batendo (3 variantes cada)
    for k in range(1, 4):
        g = beats(.35, .07, lambda: np.sin(2 * np.pi * np.cumsum(np.linspace(rng.uniform(150, 300), rng.uniform(400, 700), int(.06 * SR))) / SR) * np.hanning(int(.06 * SR)) * rng.uniform(.3, 1))
        save("pipe", f"fluid_v{k}", lowpass(g, 2500) * env(len(g), .01, .1), .3)
        save("pipe", f"item_v{k}", chime(rng.uniform(700, 1100), .12, 35) * .4 + lowpass(noise(.12), 2000) * np.exp(-t_axis(.12) * 60) * .5, .25)


def sounds_json():
    """sounds.json: um evento por arquivo, id <maquina>.<nome> -> modtek:<maquina>/<nome>."""
    import json
    ev = {}
    for m in sorted(os.listdir(OUT)):
        d = os.path.join(OUT, m)
        if not os.path.isdir(d):
            continue
        for f in sorted(os.listdir(d)):
            if f.endswith(".ogg"):
                n = f[:-4]
                evn = n.rsplit("_v", 1)[0] if "_v" in n and n.rsplit("_v", 1)[1].isdigit() else n   # variantes -> 1 evento
                ev.setdefault(f"{m}.{evn}", {"sounds": []})["sounds"].append({"name": f"modtek:{m}/{n}", "stream": False})
    path = os.path.join(os.path.dirname(OUT), "sounds.json")
    if os.path.exists(path):                                    # eventos escritos a mao (nomes proprios, volumes) continuam
        with open(path, encoding="utf-8") as fh:
            old = json.load(fh)
        nome = lambda q: q["name"] if isinstance(q, dict) else q
        usados = {nome(q) for v in old.values() for q in v["sounds"]}
        ev = {**{k: v for k, v in ev.items() if k in old or not any(nome(q) in usados for q in v["sounds"])}, **{k: v for k, v in old.items() if k not in ev or v != ev[k]}}
    with open(path, "w", encoding="utf-8", newline="\n") as fh:
        json.dump(ev, fh, indent=2)
    print("sounds.json:", len(ev), "eventos")


# ============================================================================================
# Area 8 da beleza: camadas tocadas POR BAIXO do loop de cada maquina (MachineSounds), no volume da intensidade
# ============================================================================================
def camadas():
    """machine/gears: engrenagens e corrente (Era 1, mecanicas). machine/hum: zumbido eletrico com transformador (Era 3)."""
    s = 4.0
    t = t_axis(s)
    # engrenagens: dentes batendo (cliques secos ~18/s com acento a cada 6), rangido de corrente e ronco de eixo
    def dente():
        n = int(.012 * SR)
        return bandpass(noise(.012), 1800, 5200) * np.exp(-np.linspace(0, 9, n))
    k = np.zeros(int(s * SR))
    for i in range(int(s * 18)):
        h = dente() * (1.0 if i % 6 == 0 else .45)
        j = int(i / 18 * SR + rng.uniform(-.002, .002) * SR)
        k[max(0, j):max(0, j) + len(h)] += h[:len(k) - max(0, j)]
    corrente = bandpass(noise(s), 300, 900) * (.35 + .25 * np.sin(2 * np.pi * 3 * t) ** 2)
    eixo = motor(s, 38, rough=.6, wob=.8) * .5
    save("machine", "gears", seamless(k * 1.2 + corrente * .6 + eixo * .5), .55)
    # zumbido: rede 60 Hz com harmonicos + "canto" de transformador e chiado de ventilacao fraco
    canto = (tone(240, s) + .5 * tone(241.3, s)) * .12
    vent = lowpass(highpass(noise(s), 400), 2500) * .18
    save("machine", "hum", seamless(mains_hum(s, 60) * .7 + canto + vent), .5)


def bancada_neural():
    """Bancada Neural: lacos curtos do que a mao esta fazendo e batidas secas de encaixe."""
    s, t = 2.0, t_axis(2.0)
    n = lambda x, L: np.pad(x, (0, max(0, L - len(x))))[:L]
    save("bench", "laser", seamless(tone(118, s) * .25 + bandpass(noise(s), 2600, 7200) * (.5 + .2 * np.sin(2 * np.pi * 31 * t)) + crackle(s, 45, 3000) * .5), .5)
    save("bench", "trace", seamless(bandpass(noise(s), 1400, 3000) * .35 + tone(392, s) * .10 + tone(588, s) * .05), .35)
    bolhas = np.zeros(len(t))
    for _ in range(46):
        L = int(rng.uniform(.03, .09) * SR); j = int(rng.integers(0, len(t) - L)); u = np.arange(L) / SR; f0 = rng.uniform(260, 620)
        bolhas[j:j + L] += np.sin(2 * np.pi * (f0 * u + f0 * 5 * u ** 2)) * np.sin(np.pi * np.arange(L) / L) * rng.uniform(.2, .7)
    save("bench", "fizz", seamless(bandpass(noise(s), 3500, 9000) * .22 + bolhas * .6), .5)
    save("bench", "solder", seamless(crackle(s, 90, 2200) * .8 + bandpass(noise(s), 1800, 5200) * .3), .5)
    agua = np.zeros(len(t))
    for _ in range(90):
        L = int(rng.uniform(.02, .06) * SR); j = int(rng.integers(0, len(t) - L)); u = np.arange(L) / SR; f0 = rng.uniform(420, 1300)
        agua[j:j + L] += np.sin(2 * np.pi * (f0 * u + f0 * 4 * u ** 2)) * np.sin(np.pi * np.arange(L) / L) * rng.uniform(.1, .5)
    save("bench", "pour", seamless(agua + bandpass(noise(s), 700, 2600) * .16), .5)
    save("bench", "charge", seamless(mains_hum(s, 50) * .8 + tone(200, s) * .15 * (1 + .4 * np.sin(2 * np.pi * 4 * t)) + crackle(s, 8, 3000) * .5), .55)

    def batida(sec, grave, agudo, corpo=30, brilho=70):
        u = t_axis(sec)
        return np.sin(2 * np.pi * (grave * u + 40 * np.exp(-u * 60) / 60)) * np.exp(-u * corpo) + bandpass(noise(sec), agudo * .6, agudo * 1.5) * np.exp(-u * brilho) * .7
    save("bench", "grab", batida(.16, 320, 3200, 60, 120), .45)
    save("bench", "snap", np.concatenate([batida(.05, 420, 4200, 90, 160), batida(.3, 170, 2400, 26, 80)]), .75)
    save("bench", "plug", np.concatenate([batida(.035, 620, 5200, 120, 200), batida(.2, 300, 3000, 40, 110)]), .65)
    save("bench", "lever", np.concatenate([batida(.09, 210, 1800, 50, 90), batida(.4, 92, 1100, 14, 50)]), .85)
    q = t_axis(1.1)
    save("bench", "trip", batida(1.1, 58, 1500, 5, 14) + n(crackle(.7, 160, 1800), len(q)) * np.exp(-q * 4) + np.sin(2 * np.pi * (170 * q - 60 * q ** 2)) * np.exp(-q * 3.2) * .4, .85)
    d = t_axis(.9)
    save("bench", "done", (tone(294, .9) * .5 + tone(440, .9) * .4 + tone(587, .9) * .22) * np.minimum(1, d * 60) * np.exp(-d * 4.6), .5)
    w = t_axis(4.0); sobe = np.clip(w / 1.6, 0, 1) ** 2 * np.clip((4 - w) / 1.4, 0, 1)
    grave = np.sin(2 * np.pi * 41 * w) + .6 * np.sin(2 * np.pi * 61.7 * w + .7 * np.sin(2 * np.pi * .7 * w)) + .35 * np.sin(2 * np.pi * 82.9 * w)
    sopro = bandpass(noise(4.0), 180, 900) * (.3 + .25 * np.sin(2 * np.pi * .5 * w) ** 2)
    save("bench", "wake", (grave * .6 + sopro) * sobe, .85)


def main():
    import sys
    if len(sys.argv) > 1:                       # so alguns grupos: python gerar_sons.py automacao
        for n in sys.argv[1:]:
            globals()[n]()
        sounds_json()
        return
    print("Gerando sons ->", OUT)
    forno()
    cristalizacao()
    supercritico()
    reator_arco()
    eletroquimica()
    acelerador()
    peltier()
    turbina()
    piezo()
    torno()
    corte_arco()
    cirurgia()
    fotonica()
    martelo()
    automacao()
    rodada2()
    camadas()
    bancada_neural()
    sounds_json()
    print("Para ouvir:", LISTEN)


if __name__ == "__main__":
    main()
