#!/usr/bin/env python3
"""Из распакованного REZ (tools/unrez.py) PC-версии Build-a-Lot делает:
  * app/src/main/assets/pc/**  — WebP-картинки (карты, дома, интерфейс) и ogg-звуки
  * app/src/main/assets/pc/talks.json, lang.json — диалоги мэров и строки
  * core/src/PcLevels.kt — реальные данные 35 уровней (цели, время, деньги, участки на карте)
python3 build_pc_assets.py <rez_dir> <project_dir>"""
import sys, os, re, json, shutil
from PIL import Image
rez, proj = sys.argv[1], sys.argv[2]
out = os.path.join(proj, 'app/src/main/assets/pc')
SKIP_IMG = bool(os.environ.get('SKIP_IMG'))
if not SKIP_IMG: shutil.rmtree(out, ignore_errors=True)
os.makedirs(out, exist_ok=True)
SKIP = ('GAME/IMAGES/PARTICLES', 'GAME/IMAGES/HOUSES/EXPLO')
n = 0
for root in (() if SKIP_IMG else ('GAME', 'GLOBE', 'TITLE', 'PLAY', 'LOGO', 'MAPS/IMAGES', 'MUSIC', 'AMBIENTS', 'HIM')):
    for dp, _, fs in os.walk(os.path.join(rez, root)):
        rel = os.path.relpath(dp, rez).replace('\\', '/')
        if any(rel.startswith(s) for s in SKIP): continue
        for f in fs:
            src = os.path.join(dp, f); base, ext = os.path.splitext(f); ext = ext.lower()
            dst_dir = os.path.join(out, rel.lower()); os.makedirs(dst_dir, exist_ok=True)
            try:
                if ext == '.png': Image.open(src).convert('RGBA').save(os.path.join(dst_dir, base.lower() + '.webp'), lossless=True, method=3); n += 1
                elif ext == '.jp2': Image.open(src).convert('RGB').save(os.path.join(dst_dir, base.lower() + '.webp'), quality=82); n += 1
                elif ext == '.ogg': shutil.copy(src, os.path.join(dst_dir, f.lower())); n += 1
            except Exception as e: print('skip', src, e)
print('assets:', n)

def read_ini(path):
    d, sec = {}, ''
    for ln in open(path, encoding='latin-1').read().replace('\r', '').split('\n'):
        ln = ln.strip()
        if not ln or ln.startswith('#'): continue
        m = re.match(r'\[(.*)\]$', ln)
        if m: sec = m.group(1).strip(); d.setdefault(sec, {}); continue
        if '=' in ln: k, v = ln.split('=', 1); d.setdefault(sec, {})[k.strip()] = v.strip()
    return d

# ---- строки и диалоги ----
lang = {}; cur = None
for ln in open(os.path.join(rez, 'INFO/LANG-ENGLISH.hif'), encoding='latin-1').read().replace('\r', '').split('\n'):
    m = re.match(r'(?i)id=(.*)', ln)
    if m: cur = m.group(1).strip(); continue
    m = re.match(r'(?i)val=(.*)', ln)
    if m and cur: lang[cur] = m.group(1).replace('\\n', '\n'); cur = None
json.dump(lang, open(os.path.join(out, 'lang.json'), 'w', encoding='utf-8'), ensure_ascii=False)
talks = {}
for n_ in range(1, 36):
    d = read_ini(os.path.join(rez, f'TALKS/LEVELS/LEVEL{n_}.hif'))
    talks[str(n_)] = {s.lower(): ' '.join(v for k, v in sorted(kv.items()) if k.lower().startswith('text')).replace('\\n', '\n') for s, kv in d.items()}
    talks[str(n_)]['_mood'] = {s.lower(): kv.get('mood', '') for s, kv in d.items()}
g = read_ini(os.path.join(rez, 'TALKS/GENERAL.hif'))
talks['general'] = {s.lower(): ' '.join(v for k, v in sorted(kv.items()) if k.lower().startswith('text')).replace('\\n', '\n') for s, kv in g.items()}
json.dump(talks, open(os.path.join(out, 'talks.json'), 'w', encoding='utf-8'), ensure_ascii=False)

# ---- уровни ----
MAYORS = ['RUSH01'] * 3 + ['HUDSON02'] * 3 + ['OBRIEN03'] * 4 + ['BUCKLEY04'] * 5 + ['CRAWFORD05'] * 5 + ['STANTON06'] * 5 + ['STALLMIRE07'] * 5 + ['DANNER08'] * 5
TOWNS = ['Meadow Dale'] * 3 + ['Pleasant Valley'] * 3 + ['River Glen'] * 4 + ['Evergreen Park'] * 5 + ['Lakeside'] * 5 + ['Granite Springs'] * 5 + ['Summit Ridge'] * 5 + ['Palm Grove'] * 5
TUTORIAL = {  # уровней 1-3 нет в LEVELS (скриптованные туториалы): цели восстановлены по их текстам
    1: dict(time=600, money=50000, mats=300, workers=3, goals=[('HOUSE', 1, 2)]),
    2: dict(time=600, money=60000, mats=400, workers=3, goals=[('UPGRADE1', 2, 1), ('RENT', 3000, 0)]),
    3: dict(time=720, money=30000, mats=100, workers=3, goals=[('SELL', 2, 0), ('MONEY', 100000, 0)]),
}
levels = []
for n_ in range(1, 36):
    if n_ in TUTORIAL: t = dict(TUTORIAL[n_]); goals = t.pop('goals'); ex = int(t['time'] * 0.8)
    else:
        d = read_ini(os.path.join(rez, f'MAPS/LEVELS/CAREER{n_:02d}.hif')); G = d['Goals']
        t = dict(time=int(G['LevelTimeSecs']), money=int(G['PlayerStartMoney']), mats=int(G['PlayerStartMaterials']), workers=int(G['PlayerStartWorkers']))
        ex = int(G.get('LevelExpertTimeSecs', t['time'] * 0.8)); goals = []
        for i in range(1, 6):
            ty = G.get(f'Goal{i}_Type')
            if ty and ty.upper() != 'NONE': goals.append((ty.upper(), int(G[f'Goal{i}_Data1']), int(G[f'Goal{i}_Data2'])))
    pl = read_ini(os.path.join(rez, f'MAPS/PLOTS/LEVEL{n_:02d}.hif')); plots = []
    for i in range(1, int(pl['Plots']['NumPlots']) + 1):
        s = pl[f'Plot {i}']; plots.append((int(s['xMap']), int(s['yMap']), (1 if int(s.get('Prime', 0)) > 0 else 0)))
    ly = read_ini(os.path.join(rez, f'MAPS/LAYOUTS/LEVEL{n_:02d}.hif'))
    gm = [int(ly['Game Plots'].get(f'HouseModel{k}', 0)) for k in range(7)]; pm = [int(ly['Player Plots'].get(f'HouseModel{k}', 0)) for k in range(7)]
    levels.append(dict(n=n_, town=TOWNS[n_ - 1], mayor=MAYORS[n_ - 1], **t, expert=ex, goals=goals, plots=plots, game=gm, player=pm))
# открытые модели: объединение моделей из целей ПРЕДЫДУЩИХ уровней (+ Rambler)
seen = {1}
for L in levels:
    L['bp'] = sorted(seen)
    for ty, a, b in L['goals']:
        if ty in ('HOUSE', 'PREMIER'): seen.add(a if ty == 'PREMIER' else a)
        if ty == 'BLUEPRINT': seen.add(a)
        if ty.startswith('UPGRADE') and ty != 'UPGRADE1': seen.add(b)
    # HOUSE(model,count): модель — первое число
def kt(L):
    g = ', '.join(f'PG("{a}",{b},{c})' for a, b, c in L['goals'])
    p = ', '.join(f'Pt({x},{y},{pr})' for x, y, pr in L['plots'])
    return (f'    PcLevel({L["n"]},"{L["town"]}","{L["mayor"]}",{L["time"]},{L["expert"]},{L["money"]},{L["mats"]},{L["workers"]},\n'
            f'        listOf({g}),\n        listOf({p}),\n        listOf({",".join(map(str, L["game"]))}), listOf({",".join(map(str, L["player"]))}), listOf({",".join(map(str, L["bp"]))}))')
src = ('package com.buildalot.core\n\n// СГЕНЕРИРОВАНО tools/build_pc_assets.py из данных PC-версии (MAPS/LEVELS, PLOTS, LAYOUTS). Не править вручную.\n'
       'val PC_LEVELS: List<PcLevel> = listOf(\n' + ',\n'.join(kt(L) for L in levels) + '\n)\n')
open(os.path.join(proj, 'core/src/PcLevels.kt'), 'w', encoding='utf-8').write(src)
print('levels:', len(levels), 'plots total:', sum(len(L['plots']) for L in levels))
