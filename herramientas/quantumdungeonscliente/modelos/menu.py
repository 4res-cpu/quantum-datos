"""Ajuste técnico de las piezas del menú: quita el texto incrustado rellenando con el propio fondo de la pieza
(se repite el tramo limpio de la misma fila). Además mide dónde va cada pieza dentro de menu_completo.png."""
import json, sys
from PIL import Image
SRC, DST = sys.argv[1], sys.argv[2]
def blanco(p): return min(p[:3]) > 200
def naranja(p): return p[0] > 190 and p[1] > 90 and p[2] < 120
def morado(p): return p[2] > 150 and p[0] > 90 and p[1] < 110
REGLAS = {  # pieza: (detector de texto, rango x relativo donde buscar)
 'progresos': (blanco, (0.08, 0.92)), 'estadisticas': (blanco, (0.08, 0.92)), 'sugerencias': (blanco, (0.08, 0.92)),
 'reportes': (blanco, (0.05, 0.80)), 'opciones': (blanco, (0.22, 0.92)), 'web': (blanco, (0.08, 0.92)),
 'salir': (blanco, (0.12, 0.88)), 'volver': (naranja, (0.10, 0.90)),
}
# tramo limpio de cada pieza del que se copia el fondo (sin personajes, cadenas ni bordes)
FUENTE = {'progresos': (8, 30), 'estadisticas': (10, 55), 'sugerencias': (8, 28), 'reportes': (8, 39), 'opciones': (156, 218),
          'web': (8, 39), 'salir': (50, 146), 'volver': (40, 122), 'panel': (16, 46)}
def limpiar(im, cajas, fuente):
    px = im.load(); s0, s1 = fuente; Q = s1 - s0
    for x0, y0, x1, y1 in cajas:
        for y in range(y0, y1 + 1):
            for x in range(x0, x1 + 1):
                k = (x - x0) % (2 * Q); k = k if k < Q else 2 * Q - 1 - k   # ida y vuelta: sin cortes bruscos
                px[x, y] = px[s1 - 1 - k, y]
def caja(im, f, rx, ry=(0.0, 1.0), m=3):
    px = im.load(); w, h = im.size
    pts = [(x, y) for y in range(int(h * ry[0]), int(h * ry[1])) for x in range(int(w * rx[0]), int(w * rx[1])) if px[x, y][3] > 200 and f(px[x, y])]
    xs = [p[0] for p in pts]; ys = [p[1] for p in pts]
    return (max(1, min(xs) - m), max(0, min(ys) - m), min(w - 2, max(xs) + m), min(h - 1, max(ys) + m))
out = {}
for n, (f, rx) in REGLAS.items():
    im = Image.open(f'{SRC}/{n}.png').convert('RGBA'); c = caja(im, f, rx, (0.15, 0.85)); limpiar(im, [c], FUENTE[n]); im.save(f'{DST}/{n}.png'); out[n] = {'texto': c}
# panel: cuatro líneas (blanco, morado, blanco, naranja); el personaje de la derecha queda fuera
im = Image.open(f'{SRC}/panel.png').convert('RGBA'); w, h = im.size; cs = []
for f, ry in ((blanco, (0.08, 0.30)), (morado, (0.30, 0.48)), (blanco, (0.48, 0.66)), (naranja, (0.66, 0.90))):
    cs.append(caja(im, f, (0.05, 0.86), ry)); 
limpiar(im, cs, FUENTE['panel']); im.save(f'{DST}/panel.png'); out['panel'] = {'texto': cs}
Image.open(f'{SRC}/jaula.png').convert('RGBA').save(f'{DST}/jaula.png'); out['jaula'] = {}
# posición de cada pieza en la composición original (búsqueda exacta por píxeles opacos)
comp = Image.open(f'{SRC}/menu_completo.png').convert('RGBA'); cw, ch = comp.size; cp = comp.load()
for n in out:
    pz = Image.open(f'{SRC}/{n}.png').convert('RGBA'); pw, ph = pz.size; pp = pz.load()
    mues = [(x, y) for y in range(0, ph, 3) for x in range(0, pw, 3) if pp[x, y][3] > 250][:400]
    mejor = None
    for oy in range(0, ch - ph + 1):
        for ox in range(0, cw - pw + 1):
            e = 0
            for x, y in mues[:40]:
                q = cp[ox + x, oy + y]; p = pp[x, y]; e += abs(q[0] - p[0]) + abs(q[1] - p[1]) + abs(q[2] - p[2])
                if mejor and e >= mejor[0]: break
            if mejor is None or e < mejor[0]: mejor = (e, ox, oy)
    out[n].update({'x': mejor[1], 'y': mejor[2], 'w': pw, 'h': ph, 'err': mejor[0]})
out['_lienzo'] = {'w': cw, 'h': ch}
json.dump(out, open(f'{DST}/menu.json', 'w'), indent=1)
print(json.dumps(out))
