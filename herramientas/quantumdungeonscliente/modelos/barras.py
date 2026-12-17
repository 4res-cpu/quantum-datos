"""Ajuste técnico de las barras de jefe: quita el nombre incrustado y separa marco/relleno. No dibuja nada nuevo."""
import json, sys
from PIL import Image
SRC, DST = sys.argv[1], sys.argv[2]
# nombre: (cajas de texto x0,x1,y0,y1), (filas del relleno y0,y1)
B = {
 'large_knight': ([(122,215,0,31),(294,425,0,31)], (32,43)),
 'vampire_count': ([(115,239,0,29),(295,370,0,29)], (32,43)),
 'sea_serpent': ([(178,237,8,40),(301,423,12,40)], (41,49)),
 'lich_lord': ([(170,242,8,38),(294,361,10,38)], (39,48)),
}
# emblemas cuyo color se parece al del relleno: rango medido a mano en la imagen
EMB = {'vampire_count': (229, 307), 'sea_serpent': (246, 289)}
meta = {}
for n, (cajas, (by0, by1)) in B.items():
    im = Image.open(f'{SRC}/{n}.png').convert('RGBA'); w, h = im.size; o = im.copy(); px = im.load(); q = o.load()
    for x0, x1, y0, y1 in cajas:
        for y in range(y0, y1 + 1):
            L, R = px[x0 - 2, y], px[x1 + 2, y]
            for x in range(x0, x1 + 1):
                # dentro del borde del marco: se continúa el propio borde con los píxeles vecinos; por encima, transparente
                igual = L[3] > 200 and R[3] > 200 and sum(abs(L[i] - R[i]) for i in range(3)) < 60
                q[x, y] = (L if x - x0 < x1 - x else R) if igual else (0, 0, 0, 0)
    ym = (by0 + by1) // 2
    ref = [px[x, ym] for x in range(w // 2 - 120, w // 2 - 60)]
    c = tuple(sorted(p[i] for p in ref)[len(ref) // 2] for i in range(3))
    def es(x): p = px[x, ym]; return p[3] > 200 and sum(abs(p[i] - c[i]) for i in range(3)) < 100
    # columnas de relleno: tramos contiguos que salen del emblema central hacia cada lado (sin tocar los remates)
    centro = [x for x in range(w // 2 - 80, w // 2 + 80) if not es(x)]
    cols = []
    for ini, paso in ((min(centro), -1), (max(centro), 1)):
        x, hueco = ini + paso, 0
        while 0 < x < w - 1 and hueco <= 6:
            if es(x): cols.append(x); hueco = 0
            elif cols and abs(x - ini) > 5: hueco += 1
            x += paso
    a0, a1 = min(cols), max(cols)
    # emblema = tramo más largo de columnas sin relleno cerca del centro (las marcas finas del relleno no cuentan)
    runs, r0 = [], centro[0]
    for i in range(1, len(centro) + 1):
        if i == len(centro) or centro[i] - centro[i - 1] > 2: runs.append((r0, centro[i - 1])); r0 = centro[i] if i < len(centro) else 0
    largos = [t for t in runs if t[1] - t[0] >= 4]
    e0, e1 = EMB.get(n) or (min(t[0] for t in largos), max(t[1] for t in largos))
    cols = [x for x in range(a0, a1 + 1) if not e0 <= x <= e1]
    fondo = o.copy(); rel = Image.new('RGBA', (w, h)); f = fondo.load(); r = rel.load()
    for x in cols:
        for y in range(by0, by1 + 1):
            p = q[x, y]; r[x, y] = p
            f[x, y] = (p[0] * 30 // 100, p[1] * 30 // 100, p[2] * 30 // 100, p[3])
    fondo.save(f'{DST}/{n}_marco.png'); rel.save(f'{DST}/{n}_relleno.png')
    meta[n] = {'ancho': w, 'alto': h, 'x0': min(cols), 'x1': max(cols) + 1, 'y0': by0, 'y1': by1 + 1, 'e0': e0, 'e1': e1 + 1}
json.dump(meta, open(f'{DST}/barras.json', 'w'), indent=1)
print(meta)
