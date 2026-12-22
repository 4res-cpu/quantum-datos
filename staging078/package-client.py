import zipfile,json,hashlib,io,pathlib
base=pathlib.Path('base.mrpack')
out=pathlib.Path('Quantum_Network_0.7.8.mrpack')
with zipfile.ZipFile('staging078/client-delta.zip') as d:
 changes={n:d.read(n) for n in d.namelist()}
assert set(changes)=={'fabric.mod.json','com/quantum/quantumpad/progreso/MasteryScreen.class','assets/quantumpad/textures/onyx/backgrounds/bg_mastery_sanctuary.png'}
with zipfile.ZipFile(base) as a,zipfile.ZipFile(out,'w',zipfile.ZIP_DEFLATED) as b:
 old=[n for n in a.namelist() if n.endswith('/QuantumPad-3.4.3.jar')]
 assert len(old)==1
 for i in a.infolist():
  if i.filename==old[0]:
   jar=io.BytesIO()
   with zipfile.ZipFile(io.BytesIO(a.read(i))) as src,zipfile.ZipFile(jar,'w',zipfile.ZIP_DEFLATED,compresslevel=6) as dst:
    for entry in src.infolist():
     if entry.filename not in changes:dst.writestr(entry,src.read(entry))
    for n,v in changes.items():dst.writestr(n,v)
   with zipfile.ZipFile(jar) as test:assert test.testzip() is None
   b.writestr(old[0].replace('3.4.3','3.4.4'),jar.getvalue())
  elif i.filename=='modrinth.index.json':
   m=json.loads(a.read(i));m['versionId']='network-0.7.8';b.writestr(i,json.dumps(m,ensure_ascii=False,indent=2))
  else:b.writestr(i,a.read(i))
with zipfile.ZipFile(out) as z:assert z.testzip() is None
with zipfile.ZipFile(base) as a,zipfile.ZipFile(out) as b:
 for n in a.namelist():
  if n not in old+['modrinth.index.json']:assert a.read(n)==b.read(n),n
data=out.read_bytes()
print('PACK_META='+json.dumps({'size':len(data),**{x:hashlib.new(x,data).hexdigest() for x in ('sha256','sha512','sha1')}}))
