import csv,json,pathlib
root=pathlib.Path(__file__).resolve().parents[1]
mod=root/'mod'/'just_nick_em'
info=json.loads((mod/'mod_info.json').read_text())
assert info['gameVersion']=='0.98.5a-RC10' and info['version']=='0.2.0'
settings=json.loads((mod/'data/config/settings.json').read_text())
assert settings['jneInfrastructureTransportCapacity']==800
assert settings['jneGenerateTestSystems'] is False
assert info['modPlugin']=='justnickem.JneModPlugin'
with (mod/'data/hullmods/hull_mods.csv').open() as f:
    rows=list(csv.DictReader(f))
assert len(rows)==6 and len({r['id'] for r in rows})==6
assert all(None not in r and r['hidden']=='TRUE' and r['hiddenEverywhere']=='FALSE' for r in rows)
with (mod/'data/campaign/rules.csv').open() as f:
    rules=list(csv.DictReader(f))
assert len(rules)==11 and all(None not in r for r in rules)
assert len({r['id'] for r in rules})==len(rules)
print('PASS: mod metadata, hullmod definitions, rule IDs and CSV shape')
