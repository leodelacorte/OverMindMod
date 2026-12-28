"""Monta o video curto com as tomadas do modo de gravacao (./gradlew runFotos -Pso=video). Tudo local e gratis.
Uso: python tools/video/montar.py          -> run-fotos/video/modtek_01_pt.mp4 e modtek_01_en.mp4
So usa sons do proprio mod. Musica: colocar no app na hora de postar."""
import os, subprocess, imageio_ffmpeg
from PIL import Image, ImageDraw, ImageFont, ImageFilter

FF = imageio_ffmpeg.get_ffmpeg_exe()
V, S = 'run-fotos/video/', 'src/main/resources/assets/modtek/sounds/'
W, H, FPS = 1080, 1920, 60
WHITE, CYAN = (255, 255, 255), (120, 235, 255)

# tomada, de, ate
CUTS = [('1_liga', .5, 5.3), ('2_holo', .4, 3.8), ('3_prototipo', .5, 6.7), ('4_mente', 1.9, 6.0), ('5_mecha', .9, 6.7)]
CARD = 2.6
START = []
_t = 0
for _, a, b in CUTS:
    START.append(_t)
    _t += b - a
TOTAL = _t + CARD


def at(cut, sec):
    """Segundo da tomada -> segundo do video."""
    return START[cut] + sec - CUTS[cut][1]


# de, ate, cor, pt, en
TEXTS = [
    (.15, 4.6, WHITE, 'Eu construí uma IA\nno Minecraft.', 'I built an AI\nin Minecraft.'),
    (START[1] + .2, START[1] + 1.6, CYAN, '"eu quero\numa coisa."', '"I want\nsomething."'),
    (START[1] + 1.7, START[1] + 3.3, CYAN, '"um corpo."', '"a body."'),
    (START[2] + .2, START[2] + 3.2, WHITE, 'Então eu montei\num pra ela.', 'So I built\nher one.'),
    (START[2] + 4.0, START[2] + 6.0, CYAN, '"oi."', '"hi."'),
    (START[3] + .2, START[3] + 3.9, WHITE, 'Aí eu quis\num também.', 'Then I wanted\none too.'),
    (at(4, 2.4), at(4, 6.5), WHITE, 'Talvez eu tenha\nexagerado.', 'I may have\noverdone it.'),
]
# som, quando, volume, dura
SOUNDS = [
    ('machine/hum', 0, .5, START[4]), ('ai_terminal/loop', at(0, 2.2), .5, 6), ('mod/energy_charge', at(0, 1.6), .7, 3), ('gui/open', at(0, 2.2), 1, 3), ('mod/chime', START[1] + 1.7, .8, 3),
    *[('build/place', at(2, .8 + i * 1.1), 1, 2) for i in range(4)], ('mod/servo_open', at(2, 3.0), .8, 2), ('surgery/done', at(2, 4.1), .9, 3),
    ('surgery/start', START[3], .8, 3), ('surgery/loop', START[3] + .3, .5, 3.6), ('mod/energy_pulse', START[3] + 2.6, .9, 2),
    ('mechanical_arm/grab', at(4, 1.8), 1, 3), ('mod/impact_heavy', at(4, 2.5), 1, 3), ('arc_reactor/start', at(4, 1.8), .6, 5), ('mod/impact_metal', START[4] + CUTS[4][2] - CUTS[4][1], 1, 2.5),
]


def font(size, bold=True):
    for f in ('seguibl.ttf', 'arialbd.ttf') if bold else ('seguisb.ttf', 'arial.ttf'):
        if os.path.exists('C:/Windows/Fonts/' + f): return ImageFont.truetype('C:/Windows/Fonts/' + f, size)
    return ImageFont.load_default(size)


def words(d, text, y, f, fill):
    d.multiline_text((W / 2, y), text, font=f, fill=fill, anchor='mm', align='center', spacing=14, stroke_width=10, stroke_fill=(0, 0, 0))


def caption(text, color, out):
    im = Image.new('RGBA', (W, H))
    words(ImageDraw.Draw(im), text, 1370, font(92), color)
    glow = im.filter(ImageFilter.GaussianBlur(14))
    Image.alpha_composite(glow, im).save(out)


def card(lang, out):
    frame = V + '_fim.png'
    subprocess.run([FF, '-y', '-loglevel', 'error', '-ss', str(CUTS[4][2]), '-i', V + '5_mecha.mp4', '-frames:v', '1', frame], check=True)
    im = Image.eval(Image.open(frame).convert('RGB').filter(ImageFilter.GaussianBlur(22)), lambda v: int(v * .45))
    d = ImageDraw.Draw(im)
    words(d, 'ModTek', 850, font(210), CYAN)
    words(d, 'Ela quer um corpo.' if lang == 'pt' else 'She wants a body.', 1030, font(72, False), WHITE)
    words(d, 'Mod grátis · em breve' if lang == 'pt' else 'Free mod · coming soon', 1180, font(60), (255, 200, 90))
    im.save(out)
    os.remove(frame)


def build(lang):
    k = 3 if lang == 'pt' else 4
    cmd, fl, tmp = [FF, '-y', '-loglevel', 'error'], [], []
    for n, a, b in CUTS: cmd += ['-ss', f'{a}', '-t', f'{b - a}', '-i', V + n + '.mp4']
    c = V + f'_card_{lang}.png'
    card(lang, c)
    tmp.append(c)
    cmd += ['-loop', '1', '-t', f'{CARD}', '-r', f'{FPS}', '-i', c]
    n = len(CUTS) + 1
    for i in range(n): fl.append(f'[{i}:v]scale={W}:{H},setsar=1,fps={FPS},format=yuv420p[c{i}]')
    fl.append(''.join(f'[c{i}]' for i in range(n)) + f'concat=n={n}:v=1:a=0[v0]')
    for i, t in enumerate(TEXTS):
        f = V + f'_t{i}_{lang}.png'
        caption(t[k], t[2], f)
        tmp.append(f)
        d = t[1] - t[0]
        cmd += ['-loop', '1', '-t', f'{d}', '-r', f'{FPS}', '-i', f]
        fl.append(f'[{n + i}:v]format=rgba,fade=in:st=0:d=0.15:alpha=1,fade=out:st={d - .2}:d=0.2:alpha=1,setpts=PTS+{t[0]}/TB[t{i}]')
        fl.append(f'[v{i}][t{i}]overlay=eof_action=pass[v{i + 1}]')
    m = n + len(TEXTS)
    for i, (s, when, vol, dur) in enumerate(SOUNDS):
        loop = ['-stream_loop', '-1'] if s.endswith(('loop', 'hum')) else []
        cmd += loop + ['-t', f'{dur}', '-i', S + s + '.ogg']
        fade = f',afade=in:d=0.4,afade=out:st={max(0, dur - .6)}:d=0.6' if loop else ''
        fl.append(f'[{m + i}:a]aresample=48000,aformat=channel_layouts=stereo,volume={vol}{fade},adelay={int(when * 1000)}:all=1[a{i}]')
    fl.append(''.join(f'[a{i}]' for i in range(len(SOUNDS))) + f'amix=inputs={len(SOUNDS)}:normalize=0,apad,atrim=0:{TOTAL},loudnorm=I=-15:TP=-1.5,aresample=48000[a]')
    out = V + f'modtek_01_{lang}.mp4'
    subprocess.run(cmd + ['-filter_complex', ';'.join(fl), '-map', f'[v{len(TEXTS)}]', '-map', '[a]', '-t', f'{TOTAL}', '-c:v', 'libx264', '-preset', 'veryfast', '-crf', '19', '-pix_fmt', 'yuv420p',
                          '-c:a', 'aac', '-b:a', '192k', '-map_metadata', '-1', '-movflags', '+faststart', out], check=True)
    for f in tmp: os.remove(f)
    print(out, round(TOTAL, 1), 's', os.path.getsize(out) // 1_000_000, 'MB')


if __name__ == '__main__':
    from concurrent.futures import ThreadPoolExecutor
    with ThreadPoolExecutor(1) as ex: list(ex.map(build, ('pt', 'en')))
