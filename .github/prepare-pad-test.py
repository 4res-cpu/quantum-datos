import hashlib, json, zipfile, datetime, pathlib, copy
old=pathlib.Path('Quantum_Network_0.6.0.mrpack')
new=pathlib.Path('Quantum_Network_0.6.1-rc.1.mrpack')
jar=pathlib.Path('candidatos/QuantumPad-2.0.0-rc.1.jar')
with zipfile.ZipFile(jar) as j:
    assert j.testzip() is None
    mod=json.loads(j.read('fabric.mod.json'))
    assert mod['id']=='quantumpad' and mod['environment']=='client' and mod['version']=='2.0.0-rc.1'
with zipfile.ZipFile(old) as src:
    assert src.testzip() is None
    hits=[n for n in src.namelist() if n.startswith(('overrides/mods/','client-overrides/mods/')) and pathlib.PurePosixPath(n).name.lower().startswith('quantumpad-') and n.lower().endswith('.jar')]
    assert len(hits)==1, f'Esperaba exactamente un QuantumPad: {hits}'
    prev=hits[0]
    dst=str(pathlib.PurePosixPath(prev).parent / jar.name)
    with zipfile.ZipFile(new,'w',compression=zipfile.ZIP_DEFLATED,compresslevel=6) as z:
        for info in src.infolist():
            if info.filename==prev: continue
            z.writestr(copy.copy(info),src.read(info.filename))
        z.write(jar,dst)
    with zipfile.ZipFile(new) as z:
        assert z.testzip() is None
        assert set(z.namelist())==set(src.namelist())-{prev}|{dst}
        for n in src.namelist():
            if n!=prev: assert hashlib.sha256(src.read(n)).digest()==hashlib.sha256(z.read(n)).digest(), n
        assert z.read(dst)==jar.read_bytes()
manifest=json.loads(pathlib.Path('manifest.json').read_text())
assert manifest['modpack']['version']=='network-0.6.0'
data=new.read_bytes()
manifest['modpack'].update(version='network-0.6.1-rc.1',url='https://github.com/4res-cpu/quantum-datos/releases/download/modpack-network-0.6.1-rc.1/'+new.name,size=len(data),sha1=hashlib.sha1(data).hexdigest(),sha256=hashlib.sha256(data).hexdigest(),sha512=hashlib.sha512(data).hexdigest(),publicado=datetime.datetime.now(datetime.timezone.utc).isoformat(),nota='QuantumPad 2.0 RC1 para pruebas; Dungeons 0.5.18 intacto.')
pathlib.Path('manifest-candidato.json').write_text(json.dumps(manifest,ensure_ascii=False,indent=2)+'\n')
print('Modpack candidato validado:',len(data),hashlib.sha256(data).hexdigest())
