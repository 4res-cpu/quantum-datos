#!/usr/bin/env python3
"""Fotos y GIF de Pokémon de Cobblemon sobre el cojín de exhibición.
Uso: render_cojin.py <carpeta assets/cobblemon> <carpeta del cojín> <salida> especie [especie...]"""
import sys, os, json, glob
import numpy as np
sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
from render import render, load_geo, bone_mats
from anim import pose
from PIL import Image

ROOT, COJ, OUT = sys.argv[1], sys.argv[2], sys.argv[3]
ESPECIES = sys.argv[4:]
BG = (34, 30, 52, 255)
os.makedirs(OUT, exist_ok=True)

def jload(p):
    try:
        return json.load(open(p, encoding='utf-8'))
    except Exception:
        return None

resolvers = {}
for f in glob.glob(f'{ROOT}/bedrock/pokemon/resolvers/**/*.json', recursive=True):
    d = jload(f)
    if isinstance(d, dict) and 'species' in d:
        resolvers.setdefault(d['species'].split(':')[-1], []).append(d)
models = {os.path.basename(f)[:-len('.geo.json')]: f for f in glob.glob(f'{ROOT}/bedrock/pokemon/models/**/*.geo.json', recursive=True)}
anims = {}
for f in glob.glob(f'{ROOT}/bedrock/pokemon/animations/**/*.json', recursive=True):
    d = jload(f)
    if isinstance(d, dict):
        anims.update(d.get('animations', {}))

cg = load_geo(f'{COJ}/cojin_exhibicion.geo.json'); ct = Image.open(f'{COJ}/cojin_exhibicion.png')
cidle = json.load(open(f'{COJ}/cojin_exhibicion.animation.json'))['animations']['animation.cojin_exhibicion.idle']


def base_variation(sp):
    rs = sorted(resolvers.get(sp, []), key=lambda r: r.get('order', 0))
    model = tex = None
    for r in rs:
        for v in r.get('variations', []):
            if v.get('aspects'):
                continue
            model = v.get('model', model); tex = v.get('texture', tex)
            if isinstance(tex, dict):
                tex = (tex.get('frames') or [None])[0]
    return model, tex


posers = {}
for f in glob.glob(f'{ROOT}/bedrock/pokemon/posers/**/*.json', recursive=True):
    d = jload(f)
    if isinstance(d, dict):
        posers[os.path.splitext(os.path.basename(f))[0]] = d


def idle_de(sp, group):
    """Junta las animaciones de la pose de reposo del poser (como hace Cobblemon), no solo ground_idle."""
    import re
    po = posers.get(sp) or posers.get(group) or {}
    elegida = None
    for nombre, p in po.get('poses', {}).items():
        tipos = p.get('poseTypes', [])
        if p.get('isBattle') is True:
            continue
        if 'STAND' in tipos or 'NONE' in tipos:
            elegida = p; break
    usadas = []
    if elegida:
        for a in elegida.get('animations', []):
            if not isinstance(a, str):
                continue
            m = re.search(r"bedrock\(\s*'?([\w]+)'?\s*,\s*'?([\w]+)'?", a)
            if m and 'primary' not in a and 'stateful' not in a:
                k = f'animation.{m.group(1)}.{m.group(2)}'
                if k in anims:
                    usadas.append(anims[k])
    if not usadas:
        for k in (f'animation.{group}.ground_idle', f'animation.{sp}.ground_idle', f'animation.{group}.air_idle'):
            if k in anims:
                usadas.append(anims[k]); break
    # una sola animación combinada: rotación y posición se suman, escala se multiplica (lo hace anim.pose)
    return {'_varias': usadas}


hoja = []
for sp in ESPECIES:
    model, tex = base_variation(sp)
    if not model or not tex:
        # sin variación base: probar la primera que tenga modelo y textura (formas como Shaymin tierra)
        for r in sorted(resolvers.get(sp, []), key=lambda r: r.get('order', 0)):
            for v in r.get('variations', []):
                model = model or v.get('model'); t0 = v.get('texture')
                if isinstance(t0, dict): t0 = (t0.get('frames') or [None])[0]
                tex = tex or t0
    if not model or not tex:
        print('sin modelo:', sp, '| resolvers:', len(resolvers.get(sp, [])), '| modelos parecidos:', [k for k in models if sp in k][:5]); continue
    mname = model.split(':')[-1][:-4] if model.endswith('.geo') else model.split(':')[-1]
    g = load_geo(models[mname])
    t = Image.open(f'{ROOT}/' + tex.split(':')[-1])
    group = g['description']['identifier'].split('.')[-1]
    idle = idle_de(sp, group)
    root = next(b['name'] for b in g['bones'] if not b.get('parent'))
    # medir para que quepa sobre el cojín (unos 10 píxeles de alto)
    M = bone_mats(g, pose([(a, 0.5) for a in idle['_varias']], 0.5))
    pts = []
    for b in g['bones']:
        m = M[b['name']]
        if abs(np.linalg.det(m[:3, :3])) < 1e-6:
            continue
        for c in b.get('cubes', []):
            x, y, z = c['origin']; w, h, d = c['size']
            for v in [(-x, y, z), (-x - w, y + h, z + d)]:
                pts.append((m @ np.array([*v, 1]))[:3])
    p = np.array(pts)
    H = p[:, 1].max() - p[:, 1].min(); W = max(np.ptp(p[:, 0]), np.ptp(p[:, 2]))
    sc = min(10 / H, 12 / W); y0 = p[:, 1].min()

    def frame(tt, yaw, pitch, size):
        P = pose([(a, tt) for a in idle['_varias']], tt)
        r = P.setdefault(root, {'rot': (0, 0, 0), 'pos': (0, 0, 0), 'scale': (1, 1, 1)})
        r['scale'] = tuple(s * sc for s in r['scale'])
        r['pos'] = (r['pos'][0] * sc, 4 - y0 * sc + r['pos'][1] * sc, r['pos'][2] * sc)
        cp = pose([(cidle, tt)], tt)
        kw = dict(yaw=yaw, pitch=pitch, size=size, fit=22, center=(0, 7))
        im = render(cg, [ct], pose=cp, **kw)
        im.alpha_composite(render(g, [t], pose=P, **kw))
        f = Image.new('RGBA', im.size, BG); f.alpha_composite(im)
        return f

    foto = Image.new('RGBA', (1200, 600), BG)
    foto.alpha_composite(frame(0.5, -25, 16, 600), (0, 0))
    for (x, y, yw) in [(600, 0, 0), (900, 0, 70), (600, 300, 160), (900, 300, 35)]:
        foto.alpha_composite(frame(0.5, yw, 12, 300), (x, y))
    foto.convert('RGB').save(f'{OUT}/cojin_{sp}_foto.png')
    fr = [frame(3.0 * k / 36, -25, 14, 300).convert('P', palette=Image.ADAPTIVE) for k in range(36)]
    fr[0].save(f'{OUT}/cojin_{sp}_reposo.gif', save_all=True, append_images=fr[1:], duration=83, loop=0)
    hoja.append(frame(0.5, -25, 16, 400))
    print('ok', sp, round(sc, 3))

if hoja:
    s = Image.new('RGBA', (400 * len(hoja), 400), BG)
    for i, im in enumerate(hoja):
        s.alpha_composite(im, (i * 400, 0))
    s.convert('RGB').save(f'{OUT}/cojines_hoja.png')
