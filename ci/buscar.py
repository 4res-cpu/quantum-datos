import json, sys, zipfile, io, urllib.request, os
idx = json.load(open(sys.argv[1]))
claves = sys.argv[2:]
for f in idx['files']:
    if not f['path'].endswith(('.jar', '.zip')):
        continue
    try:
        data = urllib.request.urlopen(f['downloads'][0], timeout=120).read()
        z = zipfile.ZipFile(io.BytesIO(data))
        hits = [n for n in z.namelist() if any(k in n.lower() for k in claves) and ('bedrock' in n or 'textures' in n or 'species' in n)]
        if hits:
            print(f['path'], len(hits), [h for h in hits if 'particle' not in h][:40], flush=True)
    except Exception as e:
        print('error', f['path'], e, flush=True)
for p in sys.argv[3:0]:
    pass
