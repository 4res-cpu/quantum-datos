#!/usr/bin/env python3
"""Convierte los .bbmodel entregados por Quantum a recursos del cliente.

- Formato free (Blockbench): geometría Bedrock + animaciones para GeckoLib (huesos, pivotes, UV y clips tal cual).
- Formato java_block: modelo de objeto vanilla con sus 'display' y texturas animadas por fotogramas (.mcmeta).

Uso: python3 convertir.py <carpeta_bbmodel> <carpeta_resources_del_cliente> [armaduras]
No inventa animaciones: solo exporta los clips que trae cada archivo y lo deja anotado en qd_modelos.json.
"""
import base64, io, json, math, pathlib, re, sys
from PIL import Image

NS = "quantumdungeons"

def ident(nombre):
    return re.sub(r"[^a-z0-9_]", "_", nombre.lower().replace("-", "_"))

def num(v):
    if isinstance(v, (int, float)):
        return float(v)
    s = str(v).strip()
    if s == "":
        return 0.0
    try:
        return float(s)
    except ValueError:
        return s  # expresión molang: GeckoLib la evalúa

def imagen(tex):
    src = tex.get("source", "")
    if not src.startswith("data:image"):
        raise ValueError("textura sin datos embebidos: " + tex.get("name", "?"))
    return Image.open(io.BytesIO(base64.b64decode(src.split(",", 1)[1]))).convert("RGBA")

def atlas(texturas):
    """Une varias texturas en una sola (apiladas en vertical). Devuelve imagen y, por índice, (escala_u, escala_v, desplazamiento_v)."""
    imgs = [imagen(t) for t in texturas]
    ancho = max(i.width for i in imgs)
    alto = sum(i.height for i in imgs)
    out = Image.new("RGBA", (ancho, alto), (0, 0, 0, 0))
    info, y = [], 0
    for t, im in zip(texturas, imgs):
        out.paste(im, (0, y))
        uw = t.get("uv_width") or im.width
        uh = t.get("uv_height") or im.height
        info.append((im.width / uw, im.height / uh, y))
        y += im.height
    return out, info

def bones(d):
    G = {g["uuid"]: g for g in d.get("groups", [])}
    E = {e["uuid"]: e for e in d["elements"]}
    huesos, cubos_de = [], {}
    def walk(lista, padre):
        for c in lista:
            if isinstance(c, str):
                cubos_de.setdefault(padre, []).append(E[c])
                continue
            g = G[c["uuid"]]
            o = g.get("origin", [0, 0, 0]); r = g.get("rotation", [0, 0, 0])
            b = {"name": g["name"], "pivot": [-o[0], o[1], o[2]]}
            if padre:
                b["parent"] = padre
            if any(r):
                b["rotation"] = [-r[0], -r[1], r[2]]
            huesos.append(b)
            walk(c.get("children", []), g["name"])
    walk(d["outliner"], None)
    sueltos = cubos_de.pop(None, [])
    if sueltos:
        huesos.insert(0, {"name": "qd_raiz", "pivot": [0, 0, 0]})
        cubos_de["qd_raiz"] = sueltos
    return huesos, cubos_de

CARAS = ("north", "south", "east", "west", "up", "down")

def cubo(e, info):
    if e.get("type", "cube") == "mesh":
        return malla(e, info)
    f, t = e["from"], e["to"]
    inf = e.get("inflate", 0)
    c = {"origin": [-t[0], f[1], f[2]], "size": [round(t[i] - f[i], 5) for i in range(3)], "uv": {}}
    if inf:
        c["inflate"] = inf
    r = e.get("rotation", [0, 0, 0])
    if any(r):
        o = e.get("origin", [0, 0, 0])
        c["pivot"] = [-o[0], o[1], o[2]]
        c["rotation"] = [-r[0], -r[1], r[2]]
    for nombre in CARAS:
        fa = e.get("faces", {}).get(nombre)
        if not fa or fa.get("texture") is None:
            continue
        su, sv, dv = info[int(fa["texture"])]
        u0, v0, u1, v1 = fa["uv"]
        cara = {"uv": [u0 * su, v0 * sv + dv], "uv_size": [(u1 - u0) * su, (v1 - v0) * sv]}
        if fa.get("rotation"):
            cara["uv_rotation"] = fa["rotation"]
        c["uv"][nombre] = cara
    return c

def malla(e, info):
    """Solo se admiten planos rectangulares alineados (el brillo del cofre): pasan a un cubo de grosor cero."""
    vs = e["vertices"]
    xs = [v[0] for v in vs.values()]; ys = [v[1] for v in vs.values()]; zs = [v[2] for v in vs.values()]
    if len(vs) != 4 or (max(ys) - min(ys)) > 1e-6:
        raise ValueError("malla no admitida: " + e.get("name", "?"))
    o = e.get("origin", [0, 0, 0])
    f = [min(xs) + o[0], o[1], min(zs) + o[2]]; t = [max(xs) + o[0], o[1], max(zs) + o[2]]
    (cara,) = e["faces"].values()
    su, sv, dv = info[int(cara["texture"])]
    us = [p[0] for p in cara["uv"].values()]; vv = [p[1] for p in cara["uv"].values()]
    uv = {"uv": [min(us) * su, min(vv) * sv + dv], "uv_size": [(max(us) - min(us)) * su, (max(vv) - min(vv)) * sv]}
    c = {"origin": [-t[0], f[1], f[2]], "size": [t[0] - f[0], 0, t[2] - f[2]], "uv": {"up": uv, "down": dict(uv)}}
    r = e.get("rotation", [0, 0, 0])
    if any(r):
        c["pivot"] = [-o[0], o[1], o[2]]
        c["rotation"] = [-r[0], -r[1], r[2]]
    return c

def animaciones(d, mid):
    out, efectos = {}, []
    G = {g["uuid"]: g["name"] for g in d.get("groups", [])}
    for a in d.get("animations", []):
        huesos = {}
        for uid, an in a.get("animators", {}).items():
            if an.get("type") not in (None, "bone"):
                efectos.append(a["name"] + ":" + an.get("type", "?"))
                continue
            nombre = an.get("name") or G.get(uid)
            canales = {}
            for k in an.get("keyframes", []):
                canal = k["channel"]
                if canal not in ("rotation", "position", "scale"):
                    continue
                pts = [[num(p.get(x, 0)) for x in ("x", "y", "z")] for p in k["data_points"]]
                interp = k.get("interpolation", "linear")
                kf = {"pre": pts[0], "post": pts[1]} if len(pts) > 1 else {"vector": pts[0]}
                if interp == "catmullrom":
                    kf["lerp_mode"] = "catmullrom"
                elif interp == "step":
                    kf["lerp_mode"] = "step"
                canales.setdefault(canal, {})["%g" % round(float(k["time"]), 4)] = kf
            if canales:
                huesos[nombre] = {c: dict(sorted(v.items(), key=lambda x: float(x[0]))) for c, v in canales.items()}
        loop = {"loop": True, "hold": "hold_on_last_frame"}.get(a.get("loop"), False)
        out["animation.%s.%s" % (mid, a["name"])] = {"loop": loop, "animation_length": a["length"], "bones": huesos}
    return out, efectos

def limites(cubos):
    mn = [1e9] * 3; mx = [-1e9] * 3
    for c in cubos:
        for i in range(3):
            mn[i] = min(mn[i], c["origin"][i]); mx[i] = max(mx[i], c["origin"][i] + c["size"][i])
    return mn, mx

def libre(d, mid, res, meta):
    tex, info = atlas(d["textures"])
    huesos, cubos_de = bones(d)
    todos = []
    for b in huesos:
        cs = [cubo(e, info) for e in cubos_de.get(b["name"], []) if e.get("export", True)]
        if cs:
            b["cubes"] = cs
            todos += cs
    mn, mx = limites(todos)
    geo = {"format_version": "1.12.0", "minecraft:geometry": [{
        "description": {"identifier": "geometry." + mid, "texture_width": tex.width, "texture_height": tex.height,
                        "visible_bounds_width": math.ceil(max(mx[0] - mn[0], mx[2] - mn[2]) / 16) + 2,
                        "visible_bounds_height": math.ceil((mx[1] - mn[1]) / 16) + 2,
                        "visible_bounds_offset": [0, (mx[1] + mn[1]) / 32, 0]},
        "bones": huesos}]}
    (res / "geo/item").mkdir(parents=True, exist_ok=True)
    (res / "animations/item").mkdir(parents=True, exist_ok=True)
    (res / "textures/item").mkdir(parents=True, exist_ok=True)
    (res / "geo/item" / (mid + ".geo.json")).write_text(json.dumps(geo, separators=(",", ":")))
    anims, efectos = animaciones(d, mid)
    (res / "animations/item" / (mid + ".animation.json")).write_text(json.dumps({"format_version": "1.8.0", "animations": anims}, separators=(",", ":")))
    tex.save(res / "textures/item" / (mid + ".png"))
    # caja y agarre en coordenadas de Blockbench (las mismas con las que dibuja GeckoLib, en píxeles)
    els = [e for e in d["elements"] if e.get("type", "cube") == "cube"]
    bmn = [min(e["from"][i] for e in els) for i in range(3)]; bmx = [max(e["to"][i] for e in els) for i in range(3)]
    G = {g["name"]: g for g in d.get("groups", [])}
    agarre = None
    for n in ("weapon", "handle", "grip", "rig"):
        if n in G:
            agarre = G[n].get("origin"); break
    if agarre is None:
        agarre = [(bmn[0] + bmx[0]) / 2, bmn[1], (bmn[2] + bmx[2]) / 2]
    brillo = [i for i, t in enumerate(d["textures"]) if re.search(r"glow|shine|emissive", t.get("name", ""), re.I)]
    if brillo:
        mask = Image.new("RGBA", tex.size, (0, 0, 0, 0))
        y = 0
        for i, t in enumerate(d["textures"]):
            im = imagen(t)
            if i in brillo:
                mask.paste(im, (0, y))
            y += im.height
        mask.save(res / "textures/item" / (mid + "_glowmask.png"))
    meta[mid] = {"formato": "geo", "clips": [k.split(".")[-1] for k in anims], "efectos_omitidos": efectos,
                 "caja": [[round(x, 3) for x in bmn], [round(x, 3) for x in bmx]], "agarre": [round(x, 3) for x in agarre],
                 "brillo": bool(brillo), "huesos": [b["name"] for b in huesos]}
    (res / "models/item").mkdir(parents=True, exist_ok=True)
    (res / "models/item" / (mid + ".json")).write_text(json.dumps({"parent": "minecraft:builtin/entity", "gui_light": "front"}))

def java(d, mid, res, meta):
    w = d["resolution"]["width"]; h = d["resolution"]["height"]
    texs = {}
    (res / "textures/item").mkdir(parents=True, exist_ok=True)
    for i, t in enumerate(d["textures"]):
        im = imagen(t)
        nombre = mid if i == 0 else "%s_%d" % (mid, i)
        im.save(res / "textures/item" / (nombre + ".png"))
        frames = im.height // im.width if im.width and im.height > im.width else 1
        if frames > 1:
            (res / "textures/item" / (nombre + ".png.mcmeta")).write_text(json.dumps({"animation": {"frametime": int(t.get("frame_time") or 1), "interpolate": bool(t.get("frame_interpolate", False))}}))
        texs[str(i)] = "%s:item/%s" % (NS, nombre)
        texs.setdefault("particle", texs[str(i)])
    els = []
    for e in d["elements"]:
        if not e.get("export", True):
            continue
        el = {"from": e["from"], "to": e["to"], "faces": {}}
        r = e.get("rotation", [0, 0, 0])
        ejes = [(i, a) for i, a in enumerate(r) if a]
        if len(ejes) > 1:
            raise ValueError("java_block con rotación en varios ejes: " + mid)
        if ejes:
            i, a = ejes[0]
            el["rotation"] = {"angle": a, "axis": "xyz"[i], "origin": e.get("origin", [8, 8, 8])}
        for n, fa in e.get("faces", {}).items():
            if fa.get("texture") is None:
                continue
            u0, v0, u1, v1 = fa["uv"]
            cara = {"uv": [u0 * 16 / w, v0 * 16 / h, u1 * 16 / w, v1 * 16 / h], "texture": "#%d" % int(fa["texture"])}
            if fa.get("rotation"):
                cara["rotation"] = fa["rotation"]
            el["faces"][n] = cara
        els.append(el)
    modelo = {"textures": texs, "elements": els}
    if d.get("display"):
        modelo["display"] = d["display"]
    (res / "models/item").mkdir(parents=True, exist_ok=True)
    (res / "models/item" / (mid + ".json")).write_text(json.dumps(modelo, indent=1))
    meta[mid] = {"formato": "java", "clips": [], "textura_animada": any((res / "textures/item" / (n.split("/")[-1] + ".png.mcmeta")).exists() for n in texs.values())}


# ---------------------------------------------------------------- armaduras (plantilla de armadura de GeckoLib)
# Cada hueso armorX pertenece a una pieza (ranura) y se pega a una parte del cuerpo del jugador.
PARTES = [("armorhead", "casco", "head"), ("armorrightboot", "botas", "rleg"), ("armorleftboot", "botas", "lleg"),
          ("armorrightarm", "pechera", "rarm"), ("armorleftarm", "pechera", "larm"), ("armorrightleg", "grebas", "rleg"),
          ("armorleftleg", "grebas", "lleg"), ("armorwaist", "grebas", "body"), ("bipedwaist", "grebas", "body"),
          ("waist", "grebas", "body"), ("armorbelt", "grebas", "body"), ("armorbody", "pechera", "body")]

def parte(nombre):
    n = nombre.lower()
    for pre, ranura, cuerpo in PARTES:
        if n.startswith(pre):
            return ranura, cuerpo
    return None

def armadura(d, mid, res, meta):
    if len(d["textures"]) != 1:
        raise ValueError("armadura con varias texturas: " + mid)
    tex, info = atlas(d["textures"])
    G = {g["uuid"]: g for g in d.get("groups", [])}
    E = {e["uuid"]: e for e in d["elements"]}
    raices, avisos, cubos_raiz = [], [], {}
    def walk(lista, ancestros, actual):
        for c in lista:
            if isinstance(c, str):
                e = E[c]
                if not e.get("export", True):
                    continue
                if actual is None:
                    avisos.append("cubo fuera de las piezas: " + e.get("name", "?"))
                else:
                    cubos_raiz[actual].append(e)
                continue
            g = G[c["uuid"]]
            p = parte(g["name"])
            nuevo = actual
            if p and (actual is None or raices[actual][1:] != p):
                giro = [a["name"] for a in ancestros if any(a.get("rotation", [0, 0, 0]))]
                if giro:
                    raise ValueError("%s: %s cuelga de grupos girados %s" % (mid, g["name"], giro))
                raices.append((g["name"],) + p); nuevo = len(raices) - 1; cubos_raiz[nuevo] = []
            walk(c.get("children", []), ancestros + [g], nuevo)
    walk(d["outliner"], [], None)
    huesos, cubos_de = bones(d)
    nombres = [b["name"] for b in huesos]
    if len(set(nombres)) != len(nombres):
        raise ValueError("huesos repetidos en " + mid)
    for b in huesos:
        cs = [cubo(e, info) for e in cubos_de.get(b["name"], []) if e.get("export", True)]
        if cs:
            b["cubes"] = cs
    geo = {"format_version": "1.12.0", "minecraft:geometry": [{
        "description": {"identifier": "geometry." + mid, "texture_width": tex.width, "texture_height": tex.height,
                        "visible_bounds_width": 3, "visible_bounds_height": 3, "visible_bounds_offset": [0, 1, 0]},
        "bones": huesos}]}
    for sub in ("geo/armor", "textures/armor", "models/item"):
        (res / sub).mkdir(parents=True, exist_ok=True)
    (res / "geo/armor" / (mid + ".geo.json")).write_text(json.dumps(geo, separators=(",", ":")))
    tex.save(res / "textures/armor" / (mid + ".png"))
    piezas = {}
    for i, (hueso, ranura, cuerpo) in enumerate(raices):
        pz = piezas.setdefault(ranura, {"huesos": [], "caja": [[1e9] * 3, [-1e9] * 3]})
        pz["huesos"].append({"hueso": hueso, "parte": cuerpo})
        for e in cubos_raiz[i]:
            for k in range(3):
                pz["caja"][0][k] = round(min(pz["caja"][0][k], e["from"][k]), 3)
                pz["caja"][1][k] = round(max(pz["caja"][1][k], e["to"][k]), 3)
    for ranura, pz in piezas.items():
        if pz["caja"][0][0] > pz["caja"][1][0]:
            avisos.append("pieza %s sin cubos" % ranura)
        (res / "models/item" / ("armadura_%s_%s.json" % (mid, ranura))).write_text(json.dumps({"parent": "minecraft:builtin/entity", "gui_light": "front"}))
    faltan = [r for r in ("casco", "pechera", "grebas", "botas") if r not in piezas]
    if faltan:
        raise ValueError("%s sin piezas %s" % (mid, faltan))
    meta[mid] = {"piezas": piezas, "avisos": avisos}

def main_armaduras(src, res):
    meta = {}
    for f in sorted(src.glob("*.bbmodel")):
        mid = ident(re.sub(r"[-_]armor$", "", f.stem))
        armadura(json.loads(f.read_text()), mid, res, meta)
        print(mid, {k: len(v["huesos"]) for k, v in meta[mid]["piezas"].items()}, meta[mid]["avisos"])
    (res / "qd_armaduras.json").write_text(json.dumps(meta, indent=1, ensure_ascii=False))

def main():
    src, dst = pathlib.Path(sys.argv[1]), pathlib.Path(sys.argv[2])
    res = dst / "assets" / NS
    if len(sys.argv) > 3 and sys.argv[3] == "armaduras":
        return main_armaduras(src, res)
    meta = {}
    for f in sorted(src.glob("*.bbmodel")):
        d = json.loads(f.read_text())
        mid = ident(f.stem)
        fmt = d["meta"]["model_format"]
        (libre if fmt != "java_block" else java)(d, mid, res, meta)
        print(mid, fmt, meta[mid].get("clips"))
    (res / "qd_modelos.json").write_text(json.dumps(meta, indent=1, ensure_ascii=False))

if __name__ == "__main__":
    main()
