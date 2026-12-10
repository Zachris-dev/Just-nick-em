"""Verify the actual installable archives, including their extracted layout."""
import json
import pathlib
import tempfile
import zipfile
import argparse

def verify_archive(archive, mod_id, version, game_version):
    archive = pathlib.Path(archive)
    assert archive.name == f'{mod_id}-{version}_for_{game_version}.zip', f'Incorrect archive filename: {archive.name}'
    with zipfile.ZipFile(archive) as z:
        assert z.testzip() is None, 'Corrupt archive'
        entries = z.infolist()
        assert entries, 'Empty archive'
        assert len({e.filename for e in entries}) == len(entries), 'Duplicate archive entries'
        for entry in entries:
            name = entry.filename
            p = pathlib.PurePosixPath(name)
            assert not p.is_absolute() and '\\' not in name and '..' not in p.parts and ':' not in name, f'Unsafe path: {name}'
            assert p.parts and p.parts[0] == mod_id, f'Unexpected top-level path: {name}'
            assert len(p.parts)>1 or entry.is_dir(), f'Unexpected root file: {name}'
            assert (entry.external_attr >> 16) & 0o170000 != 0o120000, f'Symlink: {name}'
        with tempfile.TemporaryDirectory() as tmp:
            mods = pathlib.Path(tmp) / 'mods'
            mods.mkdir()
            z.extractall(mods)
            assert sorted(p.name for p in mods.iterdir()) == [mod_id], 'Expected exactly one unversioned mod folder'
            installed = mods / mod_id
            assert installed.is_dir()
            meta = json.loads((installed / 'mod_info.json').read_text(encoding='utf-8'))
            assert meta['id'] == mod_id and meta['version'] == version and meta['gameVersion'] == game_version
            assert meta['jars'] == [f'jars/{mod_id}.jar']
            for jar in meta['jars']:
                assert (installed / jar).is_file()
            if mod_id == 'just_nick_em':
                data = json.loads((installed / 'JustNickEm.version').read_text(encoding='utf-8'))
                v = data['modVersion']
                assert f"{v['major']}.{v['minor']}.{v['patch']}" == version
                assert (installed / 'data/config/version/version_files.csv').read_text(encoding='utf-8').splitlines() == ['version file','JustNickEm.version']
            else:
                assert not list(installed.rglob('*.version')), 'Development companion must not advertise main mod updates'
    print(f'PASS: {archive.name} extracts directly to mods/{mod_id}/')

if __name__ == '__main__':
    parser = argparse.ArgumentParser()
    parser.add_argument('archive',type=pathlib.Path)
    parser.add_argument('mod_id')
    parser.add_argument('version')
    parser.add_argument('game_version')
    a = parser.parse_args()
    verify_archive(a.archive,a.mod_id,a.version,a.game_version)
