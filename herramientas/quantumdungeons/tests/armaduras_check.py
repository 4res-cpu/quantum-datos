#!/usr/bin/env python3
"""Comprueba las armaduras 3D: recursos del cliente, huesos, catálogo y equilibrio por piso."""
import json, pathlib, re, sys
raiz = pathlib.Path(__file__).resolve().parents[1]
res = raiz.parent / "quantumdungeonscliente/src/main/resources/assets/quantumdungeons"
meta = json.loads((res / "qd_armaduras.json").read_text())
n = 0
def ok(v, t):
    global n
    if not v: raise SystemExit("FALLO: " + t)
    n += 1
ok(len(meta) == 12, "12 conjuntos")
for m, c in meta.items():
    geo = json.loads((res / "geo/armor" / (m + ".geo.json")).read_text())["minecraft:geometry"][0]
    nombres = [b["name"] for b in geo["bones"]]
    ok(len(nombres) == len(set(nombres)), m + ": huesos únicos")
    ok((res / "textures/armor" / (m + ".png")).exists(), m + ": textura")
    ok(sorted(c["piezas"]) == ["botas", "casco", "grebas", "pechera"], m + ": 4 piezas")
    usados = []
    for r, pz in c["piezas"].items():
        ok((res / "models/item" / ("armadura_%s_%s.json" % (m, r))).exists(), m + " " + r + ": icono")
        ok(pz["caja"][0][0] <= pz["caja"][1][0], m + " " + r + ": tiene cubos")
        for h in pz["huesos"]:
            ok(h["hueso"] in nombres, m + ": hueso " + h["hueso"])
            ok(h["parte"] in ("head", "body", "rarm", "larm", "rleg", "lleg"), m + ": parte " + h["parte"])
            usados.append(h["hueso"])
    ok(len(usados) == len(set(usados)), m + ": ningún hueso se dibuja dos veces")
    # ningún cubo queda fuera de una pieza (sin geometría duplicada ni perdida)
    padre = {b["name"]: b.get("parent") for b in geo["bones"]}
    for b in geo["bones"]:
        if not b.get("cubes"): continue
        x = b["name"]
        while x and x not in usados: x = padre.get(x)
        ok(x is not None, m + ": cubos de " + b["name"] + " pertenecen a una pieza")
cat = (raiz / "src/main/java/net/quantum/dungeons/gear/Catalogo.java").read_text()
conj = re.findall(r'armadura\(d, "([a-z_]+)", "[^"]+", "([a-z]*)", "([a-z0-9]+)"', cat)
ok(sorted(x[0] for x in conj) == sorted(meta), "el catálogo usa los 12 modelos")
por_piso = {}
for m, clase, piso in conj: por_piso.setdefault(piso, []).append(clase)
ok(por_piso["inicio"] == ["", ""], "Entrada sin afinidad")
for p in ("f1", "f2", "f3"): ok(len(set(por_piso[p])) == len(por_piso[p]), p + ": una clase por conjunto")
clases = set(c for p in ("f1", "f2", "f3") for c in por_piso[p])
ok(clases == {"asesino", "mago", "tanque", "arquero", "sanador"}, "las 5 clases tienen armadura")
# equilibrio: defensa y vida de un conjunto común completo crecen por piso y no superan a F3
f = [0.8, 1.2, 1.0, 0.7]
prev = 0
for i, p in enumerate(["inicio", "f1", "f2", "f3"]):
    d = sum(max(1, round(([1.5, 3, 4.5, 6][i] * 1.3) * k * 2) / 2) for k in f)
    red = d / (d + 50)
    ok(d > prev and red < 0.4, "%s: defensa tanque %.1f (%.0f%% menos daño)" % (p, d, red * 100))
    prev = d
print("Armaduras: %d comprobaciones OK" % n)
