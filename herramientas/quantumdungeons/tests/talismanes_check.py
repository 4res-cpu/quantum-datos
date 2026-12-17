#!/usr/bin/env python3
"""Talismanes: 30 objetos de colección con textura/modelo exactos y sin estadísticas; CMD del catálogo sin choques."""
import re, json, os, sys
from PIL import Image
R = os.path.dirname(os.path.abspath(__file__)) + '/..'
C = R + '/../quantumdungeonscliente/src/main/resources/assets/quantumdungeons'
src = open(R + '/src/main/java/net/quantum/dungeons/gear/Catalogo.java').read()
ok = 0
def chk(c, m):
    global ok
    if not c: print('FALLO:', m); sys.exit(1)
    ok += 1
t = re.findall(r't\(d, "(talisman_\d\d)", "([^"]+)", "(\w+)", "(\w+)"\)', src)
chk(len(t) == 30, 'hay 30 talismanes')
chk(len({x[0] for x in t}) == 30 and len({x[1] for x in t}) == 30, 'ids y nombres únicos')
pisos = {}
for i, n, r, p in t: pisos[p] = pisos.get(p, 0) + 1
chk(pisos == {'inicio': 6, 'f1': 8, 'f2': 8, 'f3': 8}, 'reparto por piso')
chk('!tipo.equals("talisman")' in src, 'no equipable')
chk(re.search(r'"talisman", "", rareza, piso, "minecraft:paper", ""', src), 'sin estadísticas ni clase')
mods = json.load(open(C + '/qd_modelos.json'))
for i, n, r, p in t:
    chk(mods.get(i, {}).get('formato') == 'java', i + ' en qd_modelos')
    m = json.load(open(f'{C}/models/item/{i}.json'))
    chk(m['textures']['layer0'] == f'quantumdungeons:item/{i}', i + ' modelo')
    a = Image.open(f'{C}/textures/item/{i}.png').convert('RGBA'); b = Image.open(f'/home/claude/recursos/talismanes/{i}.png').convert('RGBA') if os.path.exists('/home/claude/recursos') else None
    chk(a.size == (128, 128), i + ' 128x128')
    if b:
        bb = a.getbbox(); chk(a.crop(bb).tobytes() == b.crop(b.getbbox()).tobytes(), i + ' píxeles idénticos al original')
cmds = [int(x) for x in re.findall(r'"minecraft:[a-z_]+", (\d{5})', src)]
chk(len(cmds) == len(set(cmds)), 'CustomModelData del catálogo sin repetir: %s' % sorted(cmds))
print('Talismanes: %d comprobaciones OK' % ok)
