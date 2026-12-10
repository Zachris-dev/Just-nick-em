"""Regression tests for the package validator, without requiring game binaries."""
import json
import pathlib
import tempfile
import zipfile
from check_packages import verify_archive

def main():
    mod_id='just_nick_em'
    version='0.3.7'
    game='0.98.5a-RC10'
    metadata={'id':mod_id,'version':version,'gameVersion':game,'jars':['jars/just_nick_em.jar']}
    files={'mod_info.json':json.dumps(metadata),'jars/just_nick_em.jar':b'test',
           'JustNickEm.version':json.dumps({'modVersion':{'major':0,'minor':3,'patch':7}}),
           'data/config/version/version_files.csv':'version file\nJustNickEm.version\n'}
    with tempfile.TemporaryDirectory() as tmp:
        path=pathlib.Path(tmp)/f'{mod_id}-{version}_for_{game}.zip'
        def make(prefix=mod_id,extra=None,omit=None,filename=path):
            with zipfile.ZipFile(filename,'w') as z:
                for name,content in files.items():
                    if name!=omit: z.writestr(f'{prefix}/{name}',content)
                if extra: z.writestr(extra,'invalid')
            return filename
        def rejects(archive):
            try: verify_archive(archive,mod_id,version,game)
            except (AssertionError,FileNotFoundError): return
            raise AssertionError('Malformed package accepted')
        verify_archive(make(),mod_id,version,game)
        rejects(make(prefix=mod_id+'-'+version))
        rejects(make(prefix='wrapper/'+mod_id))
        rejects(make(extra='extra/readme.txt'))
        rejects(make(extra=mod_id+'/../escape.txt'))
        rejects(make(omit='mod_info.json'))
        rejects(make(filename=path.with_name(f'{mod_id}-{version}.zip')))
    print('PASS: package validator rejects versioned roots, nested wrappers, extra roots, unsafe paths, missing metadata and unversioned game filenames')

if __name__=='__main__': main()
