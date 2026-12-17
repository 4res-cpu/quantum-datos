#!/usr/bin/env python3
"""0.5.10 candidate: patch only the explicitly named Combat FX classes over 0.5.9.
Run from the manual build cache after compiling and remapping both modules. No deployment.
"""
from hashlib import sha256
from pathlib import Path
from zipfile import ZipFile, ZIP_DEFLATED

base_hash = {
    "server": "ac5ce8824f8ce865e81da4ad303cdc9d15fc11d6c9ac9f7ca6481cbbf1824e64",
    "client": "d942c8ef29cd27d1f01a80b9f9ee97e6bb98b22d9dcf103503136d8945091cbc",
}
root = "net/quantum/dungeons/"
families = {
    "server": ["boss/AtaquesAlpha", "boss/JefeVivo", "boss/CombatFrame", "boss/CombatFx", "combat/Fx", "red/Red", "core/Defaults", "instance/GengarClasico"],
    "client": ["cliente/ClienteMazmorras", "cliente/CombatFxCliente", "cliente/CombatFxWire"],
}
def selected(name, side):
    return name.endswith(".class") and any(name == root + family + ".class" or
                  name.startswith(root + family + "$") for family in families[side])

for side in ("server", "client"):
    base = Path(side+"-base.jar")
    output = Path(side+"-fx-candidate.jar")
    if sha256(base.read_bytes()).hexdigest() != base_hash[side]:
        raise ValueError("Not the verified 0.5.9 base: "+str(base))
    with ZipFile(base) as old, ZipFile(side+"-classes-inter.jar") as compiled:
        if old.testzip() or compiled.testzip():
            raise ValueError("Invalid input zip")
        entries = {name:compiled.read(name) for name in compiled.namelist() if selected(name,side)}
        for family in families[side]:
            if root+family+".class" not in entries:
                raise ValueError("Missing class "+family)
        preserved = [name for name in old.namelist() if not selected(name,side)]
        if len(set(old.namelist())) != len(old.namelist()):
            raise ValueError("Duplicate base zip entries")
        with ZipFile(output,"w",ZIP_DEFLATED) as dest:
            for name in preserved:
                dest.writestr(name,old.read(name))
            for name,data in sorted(entries.items()):
                dest.writestr(name,data)
        with ZipFile(output) as result:
            if result.testzip() or set(result.namelist()) != set(preserved)|set(entries):
                raise ValueError("Wrong output entries")
            for name in preserved:
                if result.read(name)!=old.read(name):
                    raise ValueError("Unexpected change: "+name)
            print(side, "preserved:",len(preserved),"FX classes:",len(entries),
                  "size:",output.stat().st_size,"SHA256:",sha256(output.read_bytes()).hexdigest())
