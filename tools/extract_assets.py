#!/usr/bin/env python3
"""Извлечение ресурсов из Build-a-Lot (распакованный APK, Glu Mobile).
Использование: python3 extract_assets.py <папка_с_распакованным_apk> <выходная_папка>
Формат .glu: либо чистый PNG, либо контейнер (0x80 + заголовок смещений + несколько PNG),
либо бинарные данные (анимации/уровни) — их копируем как есть в data/raw.
Строки: r_2.glu = [u32 count][count * (u8 type, u8 idx, u16 offset)] + данные (latin-1)."""
import sys, os, io, json, struct, shutil
from PIL import Image

SIG = b'\x89PNG\r\n\x1a\n'
src, out = sys.argv[1], sys.argv[2]
raw = os.path.join(src, 'res', 'raw')
for d in ('images', 'audio', 'data/raw'):
    os.makedirs(os.path.join(out, d), exist_ok=True)

manifest = {'images': {}, 'audio': [], 'raw': []}

def split_pngs(b):
    pos, res = 0, []
    while True:
        i = b.find(SIG, pos)
        if i < 0: break
        j = b.find(b'IEND', i)
        if j < 0: break
        e = j + 8
        try:
            im = Image.open(io.BytesIO(b[i:e])); im.load(); res.append(im.convert('RGBA'))
        except Exception:
            pass
        pos = e
    return res

for f in sorted(os.listdir(raw), key=lambda s: (len(s), s)):
    p = os.path.join(raw, f); n = os.path.splitext(f)[0]
    if f.endswith(('.mp3', '.mid')):
        shutil.copy(p, os.path.join(out, 'audio', f)); manifest['audio'].append(f); continue
    if not f.endswith('.glu'):
        shutil.copy(p, os.path.join(out, 'data/raw', f)); continue
    b = open(p, 'rb').read()
    ims = split_pngs(b)
    if ims:
        manifest['images'][n] = []
        for k, im in enumerate(ims):
            name = f'{n}_{k}.png'; im.save(os.path.join(out, 'images', name))
            manifest['images'][n].append({'file': name, 'w': im.width, 'h': im.height})
    else:
        shutil.copy(p, os.path.join(out, 'data/raw', f)); manifest['raw'].append(f)

# Строки
b = open(os.path.join(raw, 'r_2.glu'), 'rb').read()
cnt = struct.unpack('>I', b[:4])[0]
offs = [struct.unpack('>H', b[6+4*i:8+4*i])[0] for i in range(cnt)] + [len(b)]
strings = [b[offs[i]:offs[i+1]].decode('latin-1') for i in range(cnt)]
json.dump(strings, open(os.path.join(out, 'data/strings.json'), 'w', encoding='utf-8'), ensure_ascii=False, indent=1)

# Имена из dex (ресурсные константы: анимации, архетипы, уровни)
d = open(os.path.join(src, 'classes.dex'), 'rb').read()
n, off = struct.unpack('<II', d[56:64]); names = []
for i in range(n):
    o = struct.unpack('<I', d[off+4*i:off+4*i+4])[0]; r = s = 0
    while True:
        c = d[o]; o += 1; r |= (c & 0x7f) << s; s += 7
        if c < 0x80: break
    names.append(d[o:o+r].decode('utf8', 'replace'))
json.dump([x for x in names if x.startswith(('ANIMATION___', 'ARCHETYPE___', 'BIN_', 'BAL'))],
          open(os.path.join(out, 'data/dex_names.json'), 'w'), indent=1)

# Категории по размеру (ярлыки для разработчика)
cat = {'toolbar_icons_49x45': [], 'small_icons_30x24': [], 'portraits_87x95': [], 'town_cards_300x200': [], 'tabs_72x4x': []}
for k, v in manifest['images'].items():
    for fr in v:
        s = (fr['w'], fr['h'])
        key = {(49,45):'toolbar_icons_49x45',(30,24):'small_icons_30x24',(87,95):'portraits_87x95',(300,200):'town_cards_300x200'}.get(s)
        if key: cat[key].append(fr['file'])
        elif fr['w'] == 72 and fr['h'] in (40, 41): cat['tabs_72x4x'].append(fr['file'])
manifest['categories'] = cat
json.dump(manifest, open(os.path.join(out, 'manifest.json'), 'w'), indent=1)
print('images:', sum(len(v) for v in manifest['images'].values()), 'audio:', len(manifest['audio']),
      'raw data:', len(os.listdir(os.path.join(out, 'data/raw'))), 'strings:', cnt)
