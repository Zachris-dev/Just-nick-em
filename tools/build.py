"""Build the installable ZIP. Pass the real RC10 starsector-core directory to verify against the game."""
import argparse,pathlib,subprocess,shutil,zipfile,os
root=pathlib.Path(__file__).resolve().parents[1]
p=argparse.ArgumentParser()
p.add_argument('--game-core',type=pathlib.Path,required=True)
a=p.parse_args()
jars=list(a.game_core.glob('*.jar'))+list(a.game_core.glob('**/*.jar'))
jars=list(dict.fromkeys(jars))
if not any(x.name=='starfarer.api.jar' for x in jars): raise SystemExit('starfarer.api.jar not found')
subprocess.run(['bash',str(root/'tools/test.sh')],check=True,cwd=root)
classes=root/'build/classes'
if classes.exists():shutil.rmtree(classes)
classes.mkdir(parents=True)
subprocess.run(['javac','--release','8','-cp',os.pathsep.join(map(str,jars)),'-d',str(classes)]+[str(x) for x in (root/'src/main/java').rglob('*.java')],check=True)
stage=root/'build/stage/just_nick_em'
if stage.exists():shutil.rmtree(stage)
shutil.copytree(root/'mod/just_nick_em',stage)
(stage/'jars').mkdir()
subprocess.run(['jar','cf',str(stage/'jars/just_nick_em.jar'),'-C',str(classes),'.'],check=True)
shutil.copy2(root/'README.md',stage/'README.md')
shutil.copy2(root/'LICENSE',stage/'LICENSE')
out=root/'dist/just_nick_em-0.1.0_for_0.98.5a-RC10.zip'
out.parent.mkdir(exist_ok=True)
with zipfile.ZipFile(out,'w',zipfile.ZIP_DEFLATED) as z:
    for f in sorted(stage.rglob('*')):
        if f.is_file():z.write(f,f.relative_to(stage.parent))
with zipfile.ZipFile(out) as z:
    assert z.testzip() is None
    assert 'just_nick_em/mod_info.json' in z.namelist()
    assert 'just_nick_em/jars/just_nick_em.jar' in z.namelist()
print(out)
