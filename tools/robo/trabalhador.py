"""Desenha o Robo Trabalhador: modelos de cubos do Minecraft e a textura, face por face (2 pontos por pixel de modelo).
Uso: python tools/robo/trabalhador.py"""
import json, os
from PIL import Image, ImageDraw
A = 'src/main/resources/assets/modtek/'
N, D = 128, 2
MAT = {  # base, claro, escuro
    'casco': ('#dfe6ec', '#ffffff', '#a9b6c4'), 'laranja': ('#f08a24', '#ffb65c', '#b85c10'), 'grafite': ('#39424f', '#596676', '#232a34'),
    'borracha': ('#20252d', '#333b46', '#15191f'), 'tela': ('#0b1620', '#12303c', '#070d14'), 'aco': ('#8795a5', '#b9c5d1', '#5f6c7b'),
    'luz': ('#ffffff', '#ffffff', '#e6eef2'), 'ciano': ('#35d6f0', '#b8f6ff', '#1ea5c0')}
img = Image.new('RGBA', (N, N)); d = ImageDraw.Draw(img); pen = [0, 0, 0]; seen = {}

def patch(m, w, h):
    w, h = max(1, round(w * D)), max(1, round(h * D))
    if (m, w, h) not in seen:
        if pen[0] + w > N: pen[0], pen[1], pen[2] = 0, pen[1] + pen[2], 0
        x, y = pen[0], pen[1]; assert y + h <= N, 'textura cheia'
        pen[0] += w; pen[2] = max(pen[2], h)
        b, c, e = MAT[m]; r = [x, y, x + w - 1, y + h - 1]
        d.rectangle(r, fill=b)
        if min(w, h) >= 3 and m not in ('luz', 'ciano'):
            d.line([(x, r[3]), (x, y), (r[2], y)], fill=c); d.line([(x, r[3]), (r[2], r[3]), (r[2], y)], fill=e)
        if m == 'casco' and w >= 12 and h >= 10:                       # emenda e parafusos
            d.line([(x + 1, y + h * 2 // 3), (r[2] - 1, y + h * 2 // 3)], fill=e)
            for px in (x + 2, r[2] - 2): d.point((px, r[3] - 2), fill=MAT['aco'][2])
        if m == 'tela':
            for k in range(y + 2, r[3], 3): d.line([(x + 1, k), (r[2] - 1, k)], fill=c)
        seen[m, w, h] = [v * 16 / N for v in (x, y, x + w, y + h)]
    return seen[m, w, h]

def box(m, x0, y0, z0, x1, y1, z1):
    dx, dy, dz = x1 - x0, y1 - y0, z1 - z0
    size = dict(north=(dx, dy), south=(dx, dy), west=(dz, dy), east=(dz, dy), up=(dx, dz), down=(dx, dz))
    return {'from': [x0, y0, z0], 'to': [x1, y1, z1], 'faces': {f: {'uv': patch(m, *s), 'texture': '#0', **({'tintindex': 0} if m == 'luz' else {})} for f, s in size.items()}}

corpo = [box('grafite', 3.5, 4, 5, 12.5, 5.5, 11), box('casco', 3, 5.5, 4.5, 13, 11, 11.5), box('laranja', 2.8, 9, 4.3, 13.2, 10, 11.7),
         box('grafite', 5, 6, 11.5, 11, 10.5, 13.2), box('laranja', 6, 7, 13.2, 10, 7.6, 13.5), box('laranja', 6, 8.6, 13.2, 10, 9.2, 13.5),
         box('grafite', 6, 6, 4.2, 10, 8.4, 4.5), box('grafite', 6, 11, 6, 10, 11.6, 10)]
cabeca = [box('casco', 3.5, 11.5, 4.5, 12.5, 17.5, 11.5), box('tela', 4.25, 12.4, 4.1, 11.75, 16.6, 4.5), box('laranja', 2.7, 13, 6.5, 3.5, 16, 9.5),
          box('laranja', 12.5, 13, 6.5, 13.3, 16, 9.5), box('grafite', 5, 17.5, 6, 11, 18, 10), box('aco', 10, 18, 8, 10.5, 20, 8.5)]
def olhos(m): return [box(m, 5.4, 13.4, 3.95, 7, 15.6, 4.1), box(m, 9, 13.4, 3.95, 10.6, 15.6, 4.1), box(m, 9.8, 20, 7.8, 10.7, 20.9, 8.7)]
fechados = [box('luz', 5.2, 14.1, 3.95, 7.2, 14.6, 4.1), box('luz', 8.8, 14.1, 3.95, 10.8, 14.6, 4.1), box('luz', 9.8, 20, 7.8, 10.7, 20.9, 8.7)]
def luz(m): return [box(m, 6.6, 6.8, 4.05, 9.4, 7.6, 4.2)]
perna = [box('aco', 4.75, 1.8, 7.2, 6.25, 4.4, 8.8), box('borracha', 4, 0, 5.4, 7, 1.8, 10.2), box('laranja', 4.4, 1.8, 6.2, 6.6, 2.3, 9.8)]
braco = [box('grafite', 1.2, 8.8, 7, 3, 10.9, 9), box('casco', 1, 5.6, 6.8, 2.7, 8.8, 9.2), box('borracha', 1.2, 4, 7.1, 2.5, 5.6, 8.9)]

def desloca(l, dx): return [{**e, 'from': [e['from'][0] + dx, *e['from'][1:]], 'to': [e['to'][0] + dx, *e['to'][1:]]} for e in l]
def grava(pasta, nome, els, **extra):
    for e in els:
        for k in ('from', 'to'): e[k] = [round(v, 3) for v in e[k]]
    json.dump({'parent': 'minecraft:block/block', 'render_type': 'minecraft:cutout', 'textures': {'0': 'modtek:block/worker_robot', 'particle': 'modtek:block/worker_robot'}, **extra, 'elements': els},
              open(f'{A}models/{pasta}/{nome}.json', 'w'), separators=(',', ':'))
for n, els in dict(corpo=corpo, cabeca=cabeca, perna=perna, braco=braco, olhos=olhos('luz'), olhos_fechados=fechados, luz=luz('luz')).items(): grava('block', 'worker_robot_' + n, els)
grava('item', 'worker_robot', corpo + cabeca + olhos('ciano') + luz('ciano') + perna + desloca(perna, 5) + braco + desloca(braco, 11.8), gui_light='side', display={
    'gui': {'rotation': [22, 205, 0], 'translation': [0, -1.2, 0], 'scale': [.72] * 3}, 'ground': {'translation': [0, 2, 0], 'scale': [.4] * 3},
    'fixed': {'rotation': [0, 180, 0], 'translation': [0, -1, 0], 'scale': [.7] * 3}, 'firstperson_righthand': {'rotation': [0, 200, 0], 'translation': [0, 1, 0], 'scale': [.45] * 3},
    'thirdperson_righthand': {'rotation': [70, 180, 0], 'translation': [0, 2, 1], 'scale': [.4] * 3}})
img.save(A + 'textures/block/worker_robot.png'); print('pronto, textura usada ate a linha', pen[1] + pen[2])
