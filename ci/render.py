#!/usr/bin/env python3
"""Render sencillo de modelos Bedrock (.geo.json) a PNG, con poses opcionales.
Uso como librería: render(geo, textures(list de capas PIL), pose={bone:{'rot':(x,y,z),'pos':(x,y,z),'scale':s}}, yaw, pitch, size)
"""
import json, math, sys
import numpy as np
from PIL import Image, ImageDraw


def rotmat(rx, ry, rz):
    rx, ry, rz = map(math.radians, (rx, ry, rz))
    cx, sx, cy, sy, cz, sz = math.cos(rx), math.sin(rx), math.cos(ry), math.sin(ry), math.cos(rz), math.sin(rz)
    Rx = np.array([[1, 0, 0], [0, cx, -sx], [0, sx, cx]])
    Ry = np.array([[cy, 0, sy], [0, 1, 0], [-sy, 0, cy]])
    Rz = np.array([[cz, -sz, 0], [sz, cz, 0], [0, 0, 1]])
    return Rz @ Ry @ Rx


def T(R=None, t=(0, 0, 0)):
    M = np.eye(4)
    if R is not None:
        M[:3, :3] = R
    M[:3, 3] = t
    return M


def load_geo(path_or_dict):
    d = json.load(open(path_or_dict)) if isinstance(path_or_dict, str) else path_or_dict
    return d['minecraft:geometry'][0]


def bone_mats(geo, pose=None):
    pose = pose or {}
    bones = {b['name']: b for b in geo['bones']}
    cache = {}

    def mat(name):
        if name in cache:
            return cache[name]
        b = bones[name]
        px, py, pz = b.get('pivot', [0, 0, 0])
        piv = np.array([-px, py, pz])
        rx, ry, rz = b.get('rotation', [0, 0, 0])
        p = pose.get(name, {})
        arx, ary, arz = p.get('rot', (0, 0, 0))
        # animaciones bedrock: x,y se niegan igual que la rotación base al pasar a espacio Blockbench
        R = rotmat(-(rx + arx), -(ry + ary), rz + arz)
        s = p.get('scale', 1.0)
        if not isinstance(s, (tuple, list)):
            s = (s, s, s)
        S = np.diag([s[0], s[1], s[2]])
        ox, oy, oz = p.get('pos', (0, 0, 0))
        local = T(None, piv + np.array([-ox, oy, oz])) @ T(R @ S) @ T(None, -piv)
        par = b.get('parent')
        M = (mat(par) if par in bones else np.eye(4)) @ local
        cache[name] = M
        return M

    return {n: mat(n) for n in bones}


def faces_of_cube(c, tw, th):
    x, y, z = c['origin']
    w, h, d = c['size']
    inf = c.get('inflate', 0)
    fx, fy, fz = -(x + w) - inf, y - inf, z - inf
    tx, ty, tz = -x + inf, y + h + inf, z + d + inf
    mirror = c.get('mirror', False)
    uv = c.get('uv', [0, 0])
    faces = {}
    if isinstance(uv, list):
        u, v = uv
        fw, fh, fd = math.floor(w) if w else 0, math.floor(h) if h else 0, math.floor(d) if d else 0
        fw, fh, fd = w, h, d
        boxes = {
            'east': (u, v + fd, fd, fh),
            'north': (u + fd, v + fd, fw, fh),
            'west': (u + fd + fw, v + fd, fd, fh),
            'south': (u + 2 * fd + fw, v + fd, fw, fh),
            'up': (u + fd, v, fw, fd),
            'down': (u + fd + fw, v, fw, fd),
        }
        if mirror:
            boxes['east'], boxes['west'] = boxes['west'], boxes['east']
        for k, (a, b_, cw, ch) in boxes.items():
            if mirror and k not in ('up', 'down'):
                faces[k] = (a + cw, b_, -cw, ch)
            elif mirror:
                faces[k] = (a + cw, b_, -cw, ch)
            else:
                faces[k] = (a, b_, cw, ch)
        # bedrock: cara inferior invertida verticalmente
        a, b_, cw, ch = faces['down']
        faces['down'] = (a, b_ + ch, cw, -ch)
    else:
        for k, f in uv.items():
            a, b_ = f['uv']
            cw, ch = f.get('uv_size', [0, 0])
            faces[k] = (a, b_, cw, ch)
    # vértices (arriba-izq, arriba-der, abajo-der, abajo-izq) vistos desde fuera
    V = {
        'north': [(tx, ty, fz), (fx, ty, fz), (fx, fy, fz), (tx, fy, fz)],
        'south': [(fx, ty, tz), (tx, ty, tz), (tx, fy, tz), (fx, fy, tz)],
        'east': [(tx, ty, tz), (tx, ty, fz), (tx, fy, fz), (tx, fy, tz)],
        'west': [(fx, ty, fz), (fx, ty, tz), (fx, fy, tz), (fx, fy, fz)],
        'up': [(fx, ty, fz), (tx, ty, fz), (tx, ty, tz), (fx, ty, tz)],
        'down': [(fx, fy, tz), (tx, fy, tz), (tx, fy, fz), (fx, fy, fz)],
    }
    out = []
    for k, uvr in faces.items():
        if k in V:
            out.append((k, np.array(V[k], float), uvr))
    # rotación propia del cubo
    R = None
    if 'rotation' in c:
        rx, ry, rz = c['rotation']
        cp = c.get('pivot', [0, 0, 0])
        piv = np.array([-cp[0], cp[1], cp[2]])
        R = (rotmat(-rx, -ry, rz), piv)
    return out, R


def render(geo, layers, pose=None, yaw=35, pitch=20, size=512, bg=(0, 0, 0, 0), light=True, ss=2, fit=None, center=None):
    tw = geo['description']['texture_width']
    th = geo['description']['texture_height']
    texs = [np.array(l.convert('RGBA')) for l in layers]
    mats = bone_mats(geo, pose)
    view = rotmat(-pitch, 0, 0) @ rotmat(0, yaw, 0)
    quads = []
    for b in geo['bones']:
        M = mats[b['name']]
        for c in b.get('cubes', []):
            fs, cr = faces_of_cube(c, tw, th)
            for k, verts, (u0, v0, cw, ch) in fs:
                if cr is not None:
                    R, piv = cr
                    verts = (verts - piv) @ R.T + piv
                vw = (np.c_[verts, np.ones(4)] @ M.T)[:, :3]
                nu, nv = int(round(abs(cw))), int(round(abs(ch)))
                if nu == 0 or nv == 0:
                    continue
                n = np.cross(vw[1] - vw[0], vw[3] - vw[0])
                nn = np.linalg.norm(n)
                if nn < 1e-9:
                    continue
                n /= nn
                nview = view @ n
                backface = nview[2] < 0
                shade = 1.0
                if light:
                    L = np.array([0.3, 0.9, -0.5]); L /= np.linalg.norm(L)
                    shade = 0.62 + 0.38 * max(0.0, float(n @ L)) + 0.1 * max(0, -float(n @ L))
                    shade = min(shade, 1.0)
                for i in range(nu):
                    for j in range(nv):
                        tu = u0 + (i + 0.5) * (1 if cw > 0 else -1)
                        tv = v0 + (j + 0.5) * (1 if ch > 0 else -1)
                        col = None
                        for t in texs:
                            ui = int(math.floor(tu * t.shape[1] / tw)); vi = int(math.floor(tv * t.shape[0] / th))
                            if 0 <= ui < t.shape[1] and 0 <= vi < t.shape[0]:
                                p = t[vi, ui].astype(float)
                                if p[3] > 8:
                                    if col is None:
                                        col = p
                                    else:
                                        a = p[3] / 255
                                        col = np.array([*(col[:3] * (1 - a) + p[:3] * a), max(col[3], p[3])])
                        if col is None:
                            continue
                        if backface:
                            continue
                        a, b2 = i / nu, (i + 1) / nu
                        cA, dB = j / nv, (j + 1) / nv
                        P = lambda s, t_: vw[0] + (vw[1] - vw[0]) * s + (vw[3] - vw[0]) * t_
                        q = np.array([P(a, cA), P(b2, cA), P(b2, dB), P(a, dB)])
                        quads.append((q, tuple(int(min(255, cc * shade)) for cc in col[:3]) + (int(col[3]),)))
    if not quads:
        return Image.new('RGBA', (size, size), bg)
    allp = np.concatenate([q for q, _ in quads]) @ view.T
    proj = []
    for q, col in quads:
        pv = q @ view.T
        proj.append((pv, col))
    xs, ys = allp[:, 0], allp[:, 1]
    if center is None:
        cx, cy = (xs.min() + xs.max()) / 2, (ys.min() + ys.max()) / 2
    else:
        cx, cy = center
    span = fit or max(xs.max() - xs.min(), ys.max() - ys.min()) * 1.15
    S = size * ss
    sc = S / span
    img = Image.new('RGBA', (S, S), bg)
    dr = ImageDraw.Draw(img, 'RGBA')
    proj.sort(key=lambda e: e[0][:, 2].mean(), reverse=True)  # cámara mira hacia +z
    for pv, col in proj:
        pts = [((cx - p[0]) * sc + S / 2, S / 2 - (p[1] - cy) * sc) for p in pv]
        dr.polygon(pts, fill=col, outline=col if col[3] > 250 else None)
    return img.resize((size, size), Image.LANCZOS)


if __name__ == '__main__':
    geo = load_geo(sys.argv[1])
    layers = [Image.open(p) for p in sys.argv[3:]]
    render(geo, layers).save(sys.argv[2])
