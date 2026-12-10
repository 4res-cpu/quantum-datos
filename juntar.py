#!/usr/bin/env python3
"""Junta los 8 packs de CobbleTCG en dos (GitHub no deja archivos de más de 2 GB).
El orden se respeta: si un archivo está en varios, gana el pack con número mayor (como en el juego)."""
import json, sys, zipfile, hashlib, os
packs = sorted(sys.argv[1:], key=lambda p: int(''.join(c for c in os.path.basename(p) if c.isdigit()) or 0))
grupos = [packs[:4], packs[4:]]
info = []
for n, grupo in enumerate(grupos, 1):
    salida = f'Quantum_Cartas_{n}.zip'
    archivos = {}
    for p in grupo:
        with zipfile.ZipFile(p) as z:
            for i in z.infolist():
                if i.is_dir() or i.filename in ('pack.mcmeta', 'pack.png'):
                    continue
                archivos[i.filename] = (p, i.filename)
    mcmeta = None
    with zipfile.ZipFile(grupo[0]) as z:
        try:
            mcmeta = json.loads(z.read('pack.mcmeta').decode('utf-8-sig'))
        except Exception:
            mcmeta = {'pack': {'pack_format': 34}}
    mcmeta.setdefault('pack', {})['description'] = f'Quantum Network · Cartas {n}/2'
    abiertos = {p: zipfile.ZipFile(p) for p in grupo}
    with zipfile.ZipFile(salida, 'w', zipfile.ZIP_STORED) as out:
        out.writestr('pack.mcmeta', json.dumps(mcmeta, ensure_ascii=False, indent=1))
        out.writestr('CREDITOS.txt', 'Texturas de cartas: CobbleTCG ResourcePacks de SorEscopeta\n'
                     'Licencia: Creative Commons Attribution-NonCommercial 3.0 (CC BY-NC 3.0)\n'
                     'https://www.curseforge.com/minecraft/texture-packs/cobbletcg-resourcepack4\n'
                     'Quantum Network solo las junta en menos archivos, sin cambios y sin cobrar por ellas.\n')
        try:
            out.writestr('pack.png', abiertos[grupo[0]].read('pack.png'))
        except KeyError:
            pass
        for nombre, (p, interno) in sorted(archivos.items()):
            out.writestr(nombre, abiertos[p].read(interno))
    b = open(salida, 'rb')
    h1, h5 = hashlib.sha1(), hashlib.sha512()
    for blk in iter(lambda: b.read(1 << 20), b''):
        h1.update(blk); h5.update(blk)
    info.append({'archivo': salida, 'size': os.path.getsize(salida), 'sha1': h1.hexdigest(), 'sha512': h5.hexdigest(), 'packs': [os.path.basename(x) for x in grupo]})
    print(salida, os.path.getsize(salida) // (1 << 20), 'MB')
json.dump(info, open('texturas.json', 'w'), indent=1)
