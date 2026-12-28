"""Muestreo de animaciones Bedrock/GeckoLib (con Molang simple) para previsualizar."""
import math, re

def _molang(expr, t):
    if isinstance(expr, (int, float)):
        return float(expr)
    e = expr.strip().lower()
    e = e.replace('query.', 'q.').replace('q.anim_time', '(T)').replace('q.life_time', '(T)')
    e = re.sub(r'math\.sin\(', 'SIN(', e)
    e = re.sub(r'math\.cos\(', 'COS(', e)
    e = e.replace('math.clamp(', 'CLAMP(').replace('math.abs(', 'abs(').replace('math.pi', str(math.pi))
    e = e.replace('math.lerp(', 'LERP(').replace('math.min(', 'min(').replace('math.max(', 'max(').replace('math.sqrt(', 'math.sqrt(')
    env = {'T': t, 'SIN': lambda d: math.sin(math.radians(d)), 'COS': lambda d: math.cos(math.radians(d)),
           'CLAMP': lambda v, a, b: max(a, min(b, v)), 'LERP': lambda a, b, k: a + (b - a) * k, 'abs': abs, 'min': min, 'max': max, 'math': math}
    try:
        return float(eval(e, {'__builtins__': {}}, env))
    except Exception:
        return 0.0

def _vec(v, t):
    if isinstance(v, dict):
        v = v.get('vector', v.get('post', v.get('pre')))
        if isinstance(v, dict):
            v = v.get('vector')
    if isinstance(v, (int, float, str)):
        x = _molang(v, t)
        return [x, x, x]
    return [_molang(c, t) for c in v]

def _pre_post(v):
    if isinstance(v, dict) and ('pre' in v or 'post' in v):
        return v.get('pre', v.get('post')), v.get('post', v.get('pre'))
    return v, v

def sample(ch, t):
    if ch is None:
        return None
    if not isinstance(ch, dict) or 'vector' in ch:
        return _vec(ch, t)
    try:
        ks = sorted((float(k), v) for k, v in ch.items())
    except ValueError:
        return _vec(ch, t)
    if t <= ks[0][0]:
        return _vec(_pre_post(ks[0][1])[0], t)
    for (t0, v0), (t1, v1) in zip(ks, ks[1:]):
        if t0 <= t <= t1:
            a = (t - t0) / (t1 - t0) if t1 > t0 else 0
            A = _vec(_pre_post(v0)[1], t); B = _vec(_pre_post(v1)[0], t)
            smooth = isinstance(v1, dict) and v1.get('lerp_mode') == 'catmullrom'
            if smooth:
                a = a * a * (3 - 2 * a)
            return [A[i] + (B[i] - A[i]) * a for i in range(3)]
    return _vec(_pre_post(ks[-1][1])[1], t)

def pose(anims, t):
    """anims: lista de (anim_dict, tiempo_local). Combina: rot/pos suman, escala multiplica."""
    out = {}
    for a, tl in anims:
        L = a.get('animation_length')
        if a.get('loop') is True and L:
            tl = tl % L
        for bone, ch in a.get('bones', {}).items():
            p = out.setdefault(bone, {'rot': [0, 0, 0], 'pos': [0, 0, 0], 'scale': [1, 1, 1]})
            r = sample(ch.get('rotation'), tl)
            if r: p['rot'] = [p['rot'][i] + r[i] for i in range(3)]
            q = sample(ch.get('position'), tl)
            if q: p['pos'] = [p['pos'][i] + q[i] for i in range(3)]
            s = sample(ch.get('scale'), tl)
            if s: p['scale'] = [p['scale'][i] * s[i] for i in range(3)]
    return {b: {'rot': tuple(v['rot']), 'pos': tuple(v['pos']), 'scale': tuple(v['scale'])} for b, v in out.items()}
