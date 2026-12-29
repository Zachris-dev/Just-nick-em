import csv,json,pathlib
root=pathlib.Path(__file__).resolve().parents[1]
mod=root/'mod'/'just_nick_em'
info=json.loads((mod/'mod_info.json').read_text())
assert info['gameVersion']=='0.98.5a-RC10' and info['version']=='0.3.8'
version_info=json.loads((mod/'JustNickEm.version').read_text())
v=version_info['modVersion']
assert f"{v['major']}.{v['minor']}.{v['patch']}"==info['version']
assert version_info['modName']==info['name']
assert version_info['githubOwner']=='Zachris-dev' and version_info['githubRepo']=='Just-nick-em'
assert version_info['masterVersionFile']=='https://raw.githubusercontent.com/Zachris-dev/Just-nick-em/main/mod/just_nick_em/JustNickEm.version'
assert not version_info['automaticGithubVersioning']
with (mod/'data/config/version/version_files.csv').open() as f:
    assert list(csv.DictReader(f))==[{'version file':'JustNickEm.version'}]
settings=json.loads((mod/'data/config/settings.json').read_text())
assert settings['jneInfrastructureTransportCapacity']==780
assert settings['jneSolarTransportCapacity']==2000
assert 'jneGenerateTestSystems' not in settings and info['modPlugin']=='justnickem.JneModPlugin'
assert settings['jneDisabledPayloadLossProbability']==0.65
assert settings['jneDeploymentScope']=='player_only'
assert not any(x['id']=='lunalib' for x in info.get('dependencies',[]))
with (mod/'data/config/LunaSettings.csv').open() as f:
    luna=list(csv.DictReader(f))
assert len(luna)==4 and all(None not in row for row in luna)
luna={row['fieldID']:row for row in luna}
assert luna['jneDeploymentScope']['fieldType']=='Radio'
assert luna['jneDeploymentScope']['defaultValue']=='Player controlled only'
assert [x.strip() for x in luna['jneDeploymentScope']['secondaryValue'].split(',')]==['Player controlled only','Neutral or player controlled','Every valid target']
for key in ('jneInfrastructureTransportCapacity','jneSolarTransportCapacity'):
    assert luna[key]['fieldType']=='String' and int(luna[key]['defaultValue'])==settings[key]
    assert not luna[key]['minValue'] and not luna[key]['maxValue']
assert luna['jneDisabledPayloadLossPercent']['fieldType']=='Int'
assert int(luna['jneDisabledPayloadLossPercent']['defaultValue'])/100==settings['jneDisabledPayloadLossProbability']
assert luna['jneDisabledPayloadLossPercent']['minValue']=='0' and luna['jneDisabledPayloadLossPercent']['maxValue']=='100'
companion=json.loads((root/'mod/just_nick_em_test_systems/mod_info.json').read_text())
assert companion['id']=='just_nick_em_test_systems'
assert companion['gameVersion']==info['gameVersion'] and companion['version']==info['version']
assert companion['dependencies']==[{'id':'just_nick_em','name':"Just Nick 'Em"}]
assert companion['modPlugin']=='justnickem.testsystems.TestSystemsModPlugin'
with (mod/'data/hullmods/hull_mods.csv').open() as f:
    rows=list(csv.DictReader(f))
assert len(rows)==8 and len({r['id'] for r in rows})==8
intact=[r for r in rows if r['id'].startswith('jne_payload_')]
damaged=[r for r in rows if r['id'].startswith('jne_destroyed_')]
assert len(intact)==6 and len(damaged)==2
assert all('dmod' in r['tags'].replace(' ','').split(',') and 'damage' not in r['tags'].replace(' ','').split(',') and 'destroyedDamageAlways' not in r['tags'] for r in damaged)
assert all(None not in r and r['hidden']=='TRUE' and r['hiddenEverywhere']=='FALSE' for r in rows)
with (mod/'data/campaign/rules.csv').open() as f:
    rules=list(csv.DictReader(f))
assert len(rules)==19 and all(None not in r for r in rules)
assert len({r['id'] for r in rules})==len(rules)
assert {r['trigger'] for r in rules if 'componentRecoveryOption' in r['script']}=={'StellarMirrorOptions','StellarShadeOptions'}
assert {r['trigger'] for r in rules if r['script']=='JneCommand destroyedArrayOption'}=={'PopulateOptions','StellarMirrorOptions','StellarShadeOptions'}
assert all(r['conditions']=='JneCommand destroyedArray' and not r['options'] for r in rules if r['script']=='JneCommand destroyedArrayOption')
wandering=[r for r in rules if r['script']=='JneCommand wanderingArrayOption']
assert len(wandering)==2 and {r['trigger'] for r in wandering}=={'StellarMirrorOptions','StellarShadeOptions'}
assert all(r['conditions']=='JneCommand wanderingArray' and not r['options'] for r in wandering)
assert all('%' not in r['short'] and r['desc']=='%s' for r in rows)
assert len({r['sprite'] for r in intact})==6 and all(r['sprite'].startswith('graphics/icons/') for r in rows)
for r in rules:
    if r['options']:
        assert len(r['options'].split(':')[-1].split())>2
        assert r['script'] in ('JneCommand describeRecovery','JneCommand describeDeployment')
print('PASS: mod metadata, hullmod definitions, rule IDs and CSV shape')

compile((root/'tools/build.py').read_text(), 'tools/build.py', 'exec')
print('PASS: Python build script syntax')
