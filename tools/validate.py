import csv,json,pathlib
root=pathlib.Path(__file__).resolve().parents[1]
mod=root/'mod'/'just_nick_em'
info=json.loads((mod/'mod_info.json').read_text())
assert info['gameVersion']=='0.98.5a-RC10' and info['version']=='0.2.6'
settings=json.loads((mod/'data/config/settings.json').read_text())
assert settings['jneInfrastructureTransportCapacity']==780
assert settings['jneSolarTransportCapacity']==2000
assert 'jneGenerateTestSystems' not in settings and 'modPlugin' not in info
companion=json.loads((root/'mod/just_nick_em_test_systems/mod_info.json').read_text())
assert companion['id']=='just_nick_em_test_systems'
assert companion['gameVersion']==info['gameVersion'] and companion['version']==info['version']
assert companion['dependencies']==[{'id':'just_nick_em','name':"Just Nick 'Em"}]
assert companion['modPlugin']=='justnickem.testsystems.TestSystemsModPlugin'
with (mod/'data/hullmods/hull_mods.csv').open() as f:
    rows=list(csv.DictReader(f))
assert len(rows)==6 and len({r['id'] for r in rows})==6
assert all(None not in r and r['hidden']=='TRUE' and r['hiddenEverywhere']=='FALSE' for r in rows)
with (mod/'data/campaign/rules.csv').open() as f:
    rules=list(csv.DictReader(f))
assert len(rules)==14 and all(None not in r for r in rules)
assert len({r['id'] for r in rules})==len(rules)
assert {r['trigger'] for r in rules if 'componentRecoveryOption' in r['script']}=={'StellarMirrorOptions','StellarShadeOptions'}
assert all('%' not in r['short'] and r['desc']=='%s' for r in rows)
assert len({r['sprite'] for r in rows})==6 and all(r['sprite'].startswith('graphics/icons/') for r in rows)
for r in rules:
    if r['options']:
        assert len(r['options'].split(':')[-1].split())>2
        assert r['script'] in ('JneCommand describeRecovery','JneCommand describeDeployment')
print('PASS: mod metadata, hullmod definitions, rule IDs and CSV shape')

compile((root/'tools/build.py').read_text(), 'tools/build.py', 'exec')
print('PASS: Python build script syntax')
