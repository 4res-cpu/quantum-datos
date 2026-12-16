#!/usr/bin/env python3
import hashlib, json, pathlib, sys, zipfile

old, jar, dest = map(pathlib.Path, sys.argv[1:])
entry = "overrides/mods/quantum-dungeons-cliente-1.0.0.jar"
assert hashlib.sha1(old.read_bytes()).hexdigest() == "9df6a899e969f5c906af2dc181909dbc994b2d93", "Base 0.5.9 invalid"
client = jar.read_bytes()
assert hashlib.sha1(b"blob " + str(len(client)).encode() + b"\x00" + client).hexdigest() == "bb42c5e966667d746cc58e0f1777fe12e19256cd", "Client JAR invalid"
with zipfile.ZipFile(old) as src, zipfile.ZipFile(dest, "w") as out:
    assert src.namelist().count(entry) == 1
    for info in src.infolist():
        data = src.read(info)
        if info.filename == entry:
            data = client
        elif info.filename == "modrinth.index.json":
            index = json.loads(data)
            assert index["versionId"] == "0.5.9"
            index["versionId"] = "0.5.10"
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
print(json.dumps({"version":"network-0.5.10", "size":len(b), "sha1":hashlib.sha1(b).hexdigest(), "sha512":hashlib.sha512(b).hexdigest()}, indent=2))
