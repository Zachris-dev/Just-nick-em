"""Build the installable ZIP. Pass the real RC10 starsector-core directory to verify against the game."""
import argparse,pathlib,subprocess,shutil,zipfile,os,csv,json
root=pathlib.Path(__file__).resolve().parents[1]
p=argparse.ArgumentParser()
p.add_argument('--game-core',type=pathlib.Path,required=True)
p.add_argument('--market-conditions',type=pathlib.Path,help='Vanilla RC10 data/campaign/market_conditions.csv; defaults to game-core/data/campaign or its parent')
a=p.parse_args()
jars=list(a.game_core.glob('*.jar'))+list(a.game_core.glob('**/*.jar'))
jars=list(dict.fromkeys(jars))
if not any(x.name=='starfarer.api.jar' for x in jars): raise SystemExit('starfarer.api.jar not found')
subprocess.run(['bash',str(root/'tools/test.sh')],check=True,cwd=root)
classes=root/'build/classes'
if classes.exists():shutil.rmtree(classes)
classes.mkdir(parents=True)
subprocess.run(['javac','--release','8','-cp',os.pathsep.join(map(str,jars)),'-d',str(classes)]+[str(x) for x in (root/'src/main/java').rglob('*.java')],check=True)
# Exercise production solar code and the real raid class against stateful API doubles.
test_classes=root/'build/api-test'
test_classes.mkdir(parents=True,exist_ok=True)
api_cp=os.pathsep.join([str(classes)]+[str(j) for j in jars])
subprocess.run(['javac','--release','8','-cp',api_cp,'-d',str(test_classes),str(root/'src/test/java/justnickem/SolarLifecycleTest.java')],check=True)
subprocess.run(['java','-cp',os.pathsep.join([str(test_classes),api_cp]),'justnickem.SolarLifecycleTest'],check=True)
stage=root/'build/stage/just_nick_em'
if stage.exists():shutil.rmtree(stage)
shutil.copytree(root/'mod/just_nick_em',stage)
# Preserve the exact vanilla condition metadata and ID, replacing only its plugin.
candidates=[a.market_conditions] if a.market_conditions else [a.game_core/'data/campaign/market_conditions.csv',a.game_core.parent/'data/campaign/market_conditions.csv']
source=next((x for x in candidates if x.is_file()),None)
if source is None: raise SystemExit('Vanilla market_conditions.csv not found; pass --market-conditions')
with source.open(encoding='utf-8-sig',newline='') as f:
    reader=csv.DictReader(f)
    fields=reader.fieldnames
    solar=next((r for r in reader if r.get('id')=='solar_array'),None)
if solar is None: raise SystemExit('Vanilla solar_array row not found')
script_fields=[k for k,v in solar.items() if isinstance(v,str) and v.endswith('.SolarArray')]
if len(script_fields)!=1: raise SystemExit('Unexpected vanilla solar array script registration')
solar[script_fields[0]]='justnickem.JneSolarCondition'
with (stage/'data/campaign/market_conditions.csv').open('w',encoding='utf-8',newline='') as f:
    writer=csv.DictWriter(f,fieldnames=fields)
    writer.writeheader()
    writer.writerow(solar)
(stage/'jars').mkdir()
subprocess.run(['jar','cf',str(stage/'jars/just_nick_em.jar'),'-C',str(classes),'.'],check=True)
shutil.copy2(root/'README.md',stage/'README.md')
shutil.copy2(root/'LICENSE',stage/'LICENSE')
out=root/'dist/just_nick_em-0.2.3_for_0.98.5a-RC10.zip'
out.parent.mkdir(exist_ok=True)
with zipfile.ZipFile(out,'w',zipfile.ZIP_DEFLATED) as z:
    for f in sorted(stage.rglob('*')):
        if f.is_file():z.write(f,f.relative_to(stage.parent))
with zipfile.ZipFile(out) as z:
    assert z.testzip() is None
    assert 'just_nick_em/mod_info.json' in z.namelist()
    assert 'just_nick_em/jars/just_nick_em.jar' in z.namelist()
print(out)

# Separate test-system companion, with its own mod ID, plugin and jar.
companion_classes=root/'build/testsystems-classes'
if companion_classes.exists(): shutil.rmtree(companion_classes)
companion_classes.mkdir(parents=True)
# Deliberately compile against game jars alone: no coupling to production Java classes.
subprocess.run(['javac','--release','8','-cp',os.pathsep.join(map(str,jars)),'-d',str(companion_classes)]+[str(x) for x in (root/'src/testsystems/java').rglob('*.java')],check=True)
companion=root/'build/stage/just_nick_em_test_systems'
if companion.exists(): shutil.rmtree(companion)
shutil.copytree(root/'mod/just_nick_em_test_systems',companion)
(companion/'jars').mkdir()
subprocess.run(['jar','cf',str(companion/'jars/just_nick_em_test_systems.jar'),'-C',str(companion_classes),'.'],check=True)
shutil.copy2(root/'README.md',companion/'README.md')
shutil.copy2(root/'LICENSE',companion/'LICENSE')
test_out=out.with_name('just_nick_em_test_systems-0.2.3_for_0.98.5a-RC10.zip')
with zipfile.ZipFile(test_out,'w',zipfile.ZIP_DEFLATED) as z:
    for f in sorted(companion.rglob('*')):
        if f.is_file(): z.write(f,f.relative_to(companion.parent))
with zipfile.ZipFile(test_out) as test:
    assert test.testzip() is None
    assert all(n.startswith('just_nick_em_test_systems/') for n in test.namelist())
    meta=json.loads(test.read('just_nick_em_test_systems/mod_info.json'))
    assert meta['id']=='just_nick_em_test_systems'
    assert meta['dependencies'][0]['id']=='just_nick_em'
    assert 'just_nick_em_test_systems/jars/just_nick_em_test_systems.jar' in test.namelist()
with zipfile.ZipFile(stage/'jars/just_nick_em.jar') as jar:
    assert not any('TestSystems' in n or 'JneModPlugin' in n for n in jar.namelist())
print(test_out)
