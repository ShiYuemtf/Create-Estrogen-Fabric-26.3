import zipfile,json,glob,io
from PIL import Image
z=zipfile.ZipFile(glob.glob('build/libs/estrogen-*+26.3.port.2.jar')[0]);assert z.testzip() is None
j={n:json.loads(z.read(n)) for n in z.namelist() if n.endswith('.json')};a='assets/estrogen/'
assert j['fabric.mod.json']['entrypoints']['main'][0].replace('.','/')+'.class' in z.namelist()
items=[n for n in j if n.startswith(a+'items/')];assert len(items)==8
for n in items:
 model=j[a+'models/'+j[n]['model']['model'].split(':')[1]+'.json'];t=model['textures']['layer0'].split(':')[1];Image.open(io.BytesIO(z.read(a+'textures/'+t+'.png'))).verify()
 for l in ['zh_cn','en_us']:
  key='item.estrogen.'+n.split('/')[-1][:-5];assert key in j[a+'lang/'+l+'.json'],key
print('All packaged assets passed')
