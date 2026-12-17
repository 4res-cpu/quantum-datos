#!/usr/bin/env python3
"""Populate a local cache using the official Minecraft, Fabric and Modrinth artifact URLs."""
import concurrent.futures as cf
import hashlib
import io
import json
import pathlib
import urllib.request
import zipfile

D = pathlib.Path.cwd()
FABRIC = "https://maven.fabricmc.net/"

def get(url, name, sha1=None):
    p = D / name
    if p.is_file() and p.stat().st_size and (not sha1 or hashlib.sha1(p.read_bytes()).hexdigest() == sha1):
        return p
    with urllib.request.urlopen(url, timeout=180) as response:
        data = response.read()
    if sha1 and hashlib.sha1(data).hexdigest() != sha1:
        raise ValueError("SHA-1 mismatch: " + name)
    tmp = p.with_suffix(p.suffix + ".part")
    tmp.write_bytes(data)
    tmp.replace(p)
    print(name, len(data), flush=True)
    return p

manifest = json.loads(get("https://piston-meta.mojang.com/mc/game/version_manifest_v2.json", "manifest.json").read_text())
ver = next(v for v in manifest["versions"] if v["id"] == "1.21.1")
meta = json.loads(get(ver["url"], "version.json", ver.get("sha1")).read_text())
jobs = [(meta["downloads"][side]["url"], f"minecraft-{side}.jar", meta["downloads"][side]["sha1"]) for side in ("client", "server")]
for path, name in [
    ("net/fabricmc/intermediary/1.21.1/intermediary-1.21.1-v2.jar", "intermediary.jar"),
    ("net/fabricmc/yarn/1.21.1+build.3/yarn-1.21.1+build.3-v2.jar", "yarn.jar"),
    ("net/fabricmc/tiny-remapper/0.10.3/tiny-remapper-0.10.3-fat.jar", "tiny-remapper.jar"),
    ("net/fabricmc/stitch/0.6.2/stitch-0.6.2.jar", "stitch.jar"),
    ("net/fabricmc/fabric-loader/0.16.5/fabric-loader-0.16.5.jar", "fabric-loader.jar"),
    ("net/fabricmc/sponge-mixin/0.15.3+mixin.0.8.7/sponge-mixin-0.15.3+mixin.0.8.7.jar", "mixin.jar"),
    ("net/fabricmc/fabric-api/fabric-api/0.116.0+1.21.1/fabric-api-0.116.0+1.21.1.jar", "fabric-api.jar"),
]:
    jobs.append((FABRIC + path, name, None))
jobs += [
    ("https://cdn.modrinth.com/data/MdwFAVRL/versions/PdOzYHKU/Cobblemon-fabric-1.8.4%2B1.21.1.jar", "cobblemon.jar", None),
    ("https://cdn.modrinth.com/data/Ha28R6CL/versions/SKW1BTL3/fabric-language-kotlin-1.14.2%2Bkotlin.2.4.21.jar", "flk.jar", None),
]
for lib in meta["libraries"]:
    art = lib.get("downloads", {}).get("artifact")
    if art is None:
        continue
    name = art["path"].split("/")[-1]
    if "natives-" in name:
        continue
    jobs.append((art["url"], "lib-" + name, art["sha1"]))
with cf.ThreadPoolExecutor(max_workers=10) as pool:
    list(pool.map(lambda job: get(*job), jobs))

with zipfile.ZipFile("fabric-api.jar") as source, zipfile.ZipFile("fabric-api-classes.jar", "w", zipfile.ZIP_DEFLATED) as dest:
    seen = set()
    for name in source.namelist():
        if name.startswith("META-INF/jars/") and name.endswith(".jar"):
            with zipfile.ZipFile(io.BytesIO(source.read(name))) as nested:
                for entry in nested.namelist():
                    if entry.endswith(".class") and entry not in seen:
                        seen.add(entry)
                        dest.writestr(entry, nested.read(entry))
with zipfile.ZipFile("cobblemon.jar") as source, zipfile.ZipFile("cobblemon-classes.jar", "w", zipfile.ZIP_DEFLATED) as dest:
    for name in source.namelist():
        if name.endswith(".class"):
            dest.writestr(name, source.read(name))
with zipfile.ZipFile("flk.jar") as flk:
    pathlib.Path("kotlin-stdlib.jar").write_bytes(flk.read("META-INF/jars/kotlin-stdlib-2.4.21.jar"))
