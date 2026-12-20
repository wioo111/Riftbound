"""Verify authoring regeneration on a disposable copy, never the working tree."""
from io import BytesIO
from pathlib import Path
from tempfile import TemporaryDirectory
import hashlib
import os
import shutil
import subprocess
import sys
from PIL import Image

RELATIVE_RESOURCES = Path('src/main/resources')

def normalized(path, data):
    return data.replace(b'\r\n', b'\n') if path.suffix == '.json' else data

def asset_files(directory):
    return {p.relative_to(directory): p for p in directory.rglob('*')
            if p.is_file() and p.suffix in ('.json', '.png', '.ogg')}

def generation_digest(path):
    data = path.read_bytes()
    if path.suffix != '.png':
        return hashlib.sha256(normalized(path, data)).digest()
    # Different Pillow/libpng releases can encode identical Minecraft pixels differently.
    # Preserve metadata that affects rendering, alpha and strict PNG validity.
    with Image.open(BytesIO(data)) as image:
        assert image.format == 'PNG' and image.n_frames == 1, path
        image.verify()
    with Image.open(BytesIO(data)) as image:
        semantic = repr((image.size, sorted((key, image.info[key]) for key in
                         ('icc_profile', 'gamma', 'chromaticity', 'srgb') if key in image.info)))
        return hashlib.sha256(semantic.encode() + image.convert('RGBA').tobytes()).digest()

def assert_regeneration(root, module, selected=None):
    original_root = root / RELATIVE_RESOURCES
    original = asset_files(original_root) if selected is None else {
        p.relative_to(original_root):p for p in selected}
    with TemporaryDirectory(prefix='riftstrata-resource-verify-') as temporary:
        scratch = Path(temporary)
        for rel in ('tools', 'src/main/resources', 'src/main/java', 'art'):
            if (root / rel).is_dir():
                shutil.copytree(root / rel, scratch / rel, ignore=shutil.ignore_patterns('__pycache__'))
        shutil.copy2(root/'gradle.properties', scratch/'gradle.properties')
        env = dict(os.environ, PYTHONPATH=str(scratch/'tools'), PYTHONDONTWRITEBYTECODE='1', PYTHONUTF8='1')
        subprocess.run([sys.executable,str(scratch/'tools'/module)],cwd=scratch,env=env,check=True)
        result = scratch / RELATIVE_RESOURCES
        generated = asset_files(result)
        if selected is not None:
            generated = {p:v for p,v in generated.items() if p in original}
        missing = sorted(str(p) for p in original.keys()-generated.keys())
        added = sorted(str(p) for p in generated.keys()-original.keys())
        altered = sorted(str(p) for p in original.keys()&generated.keys()
                         if generation_digest(original[p]) != generation_digest(generated[p]))
        assert not (missing or added or altered), f'Regeneration changed assets: missing={missing}, added={added}, altered={altered}'
