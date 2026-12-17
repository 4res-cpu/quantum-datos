#!/usr/bin/env python3
"""Package remapped Dungeon modules; optionally patch current production base JARs (never deploy)."""
from pathlib import Path
import json
import sys
import zipfile

mods = Path(sys.argv[1])
for side, mod in (("server", "quantumdungeons"), ("client", "quantumdungeonscliente")):
    root = mods / mod / "src/main/resources"
    with zipfile.ZipFile(side + "-classes-inter.jar") as classes, zipfile.ZipFile(side + "-standalone.jar", "w", zipfile.ZIP_DEFLATED) as out:
        for n in classes.namelist():
            if n.endswith(".class"):
                out.writestr(n, classes.read(n))
        for p in root.rglob("*"):
            if p.is_file():
                out.write(p, p.relative_to(root).as_posix())

    base = Path(side + "-base.jar")
    if not base.is_file():
        continue
    prefix = "net/quantum/dungeons/"
    with zipfile.ZipFile(base) as old, zipfile.ZipFile(side + "-standalone.jar") as new, zipfile.ZipFile(side + "-patched.jar", "w", zipfile.ZIP_DEFLATED) as out:
        replace = {n for n in new.namelist() if n.startswith(prefix)
            or (side == "server" and (n.startswith("data/quantumdungeons/") or n.startswith("data/minecraft/tags/damage_type/")))
            or (side == "client" and n.startswith("assets/quantumdungeonscliente/lang/"))
            or n == mod + ".mixins.json"}
        stale = {n for n in old.namelist() if n.startswith(prefix)
            or n == ("quantumdungeons-refmap.json" if side == "server" else "quantum-dungeons-cliente-refmap.json")}
        # If future base versions already have these shared damage tags, merge rather than silently overwrite them.
        for n in old.namelist():
            if n not in replace and n not in stale and not n.endswith("/"):
                out.writestr(n, old.read(n))
        for n in sorted(replace):
            if side == "server" and n.startswith("data/minecraft/tags/damage_type/") and n in old.namelist():
                a, b = json.loads(old.read(n)), json.loads(new.read(n))
                if a.get("replace") or b.get("replace"):
                    raise ValueError("Review replace=true before merging shared damage tag: " + n)
                for element in b["values"]:
                    if element not in a["values"]:
                        a["values"].append(element)
                out.writestr(n, json.dumps(a, indent=2))
            else:
                out.writestr(n, new.read(n))
    with zipfile.ZipFile(base) as old, zipfile.ZipFile(side + "-patched.jar") as patched:
        if patched.testzip() is not None:
            raise ValueError("Corrupted output")
        preserved = [n for n in old.namelist() if n not in replace and n not in stale and not n.endswith("/")]
        for n in preserved:
            if old.read(n) != patched.read(n):
                raise ValueError("Unexpected change: " + n)
        print(side, "preserved entries:", len(preserved))
