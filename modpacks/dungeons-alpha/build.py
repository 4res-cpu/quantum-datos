#!/usr/bin/env python3
import hashlib, json, pathlib, sys, zipfile

old, jar, dest = map(pathlib.Path, sys.argv[1:])
entry = "overrides/mods/quantum-dungeons-cliente-1.0.0.jar"
assert hashlib.sha1(old.read_bytes()).hexdigest() == "e08ab84746b7f5f4db4af7f975386daf12a3b737", "Base 0.5.8 invalid"
client = jar.read_bytes()
assert hashlib.sha1(b"blob " + str(len(client)).encode() + b"\x00" + client).hexdigest() == "f2a53323f3ce090ed740285c2a04e2f3e00f3f8c", "Client JAR invalid"
with zipfile.ZipFile(old) as src, zipfile.ZipFile(dest, "w") as out:
    assert src.namelist().count(entry) == 1
    for info in src.infolist():
        data = src.read(info)
        if info.filename == entry:
            data = client
        elif info.filename == "modrinth.index.json":
            index = json.loads(data)
            assert index["versionId"] == "0.5.8"
            index["versionId"] = "0.5.9"
            data = json.dumps(index, ensure_ascii=False, indent=2).encode("utf-8")
        out.writestr(info, data)
with zipfile.ZipFile(old) as src, zipfile.ZipFile(dest) as new:
    assert new.testzip() is None
    assert new.namelist() == src.namelist()
    assert new.read(entry) == client
    for n in src.namelist():
        if n not in (entry, "modrinth.index.json"):
            assert src.read(n) == new.read(n), n
b = dest.read_bytes()
print(json.dumps({"version":"network-0.5.9", "size":len(b), "sha1":hashlib.sha1(b).hexdigest(), "sha512":hashlib.sha512(b).hexdigest()}, indent=2))
