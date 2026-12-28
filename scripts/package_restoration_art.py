"""Rebuild reviewed, whole transparent Android watercolors with ImageMagick."""
from hashlib import sha256
import json
from pathlib import Path
import subprocess
from tempfile import TemporaryDirectory

ROOT = Path(__file__).resolve().parents[1]
MANIFEST = ROOT / 'docs/restoration/artwork-provenance.json'


def package():
    entries = json.loads(MANIFEST.read_text())["watercolors"]
    with TemporaryDirectory() as folder:
        for entry in entries:
            source, target = ROOT / entry['master'], ROOT / entry['path']
            if sha256(source.read_bytes()).hexdigest() != entry['masterSha256']:
                raise ValueError(f'Unreviewed master {source}')
            out = Path(folder) / target.name
            subprocess.run(['magick', str(source), '-resize', f"{entry['maxWidth']}x>",
                            '-quality', '91', '-define', 'webp:alpha-quality=100', str(out)], check=True)
            if sha256(out.read_bytes()).hexdigest() != entry['sha256']:
                raise ValueError(f'Encoder output changed for {target.name}. Review before updating hashes.')
        for entry in entries:
            target = ROOT / entry['path']
            target.write_bytes((Path(folder) / target.name).read_bytes())


if __name__ == '__main__':
    package()
