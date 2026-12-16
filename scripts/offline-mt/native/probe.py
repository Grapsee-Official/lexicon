"""Feed the app's C++ entry point one FLORES row for each downloaded model."""
import hashlib
import json
from pathlib import Path
import subprocess
import tempfile
import zipfile
from concurrent.futures import ThreadPoolExecutor
from sacrebleu.metrics import CHRF

probes = json.loads(Path('src/androidTest/assets/probes.json').read_text())
catalog = [json.loads(row) for row in Path('../../native/mt/catalog.jsonl').read_text().splitlines()]
assert len(catalog) == 100


def download(entry):
    code, url, size, digest = entry
    path = Path(code + '.zip')
    subprocess.run(['curl','-fsSL','--retry','3',url,'-o',str(path)],check=True)
    assert path.stat().st_size == size and hashlib.sha256(path.read_bytes()).hexdigest() == digest
    return code,path


errors = []
with ThreadPoolExecutor(4) as pool, open('native-results.jsonl','w') as out:
    for code,path in pool.map(download,catalog):
        src,dst = code.split('_')
        with tempfile.TemporaryDirectory() as tmp, zipfile.ZipFile(path) as z:
            for name in z.namelist():
                if '/model/' in name or name.endswith('.model'):
                    z.extract(name,tmp)
            root = next(Path(tmp).glob('*/model')).parent
            proc = subprocess.run(['sudo','unshare','-n','../../build/mt_smoke',str(root),probes[src][0]],
                                  timeout=90, text=True, stdout=subprocess.PIPE)
            value = proc.stdout.strip()
            if proc.returncode or not value or '▁' in value:
                errors.append(code)
            score = CHRF().sentence_score(value,[probes[dst][0]]).score
            print(code,round(score,2),flush=True)
            print(json.dumps([code,probes[src][0],value,probes[dst][0],score]),file=out,flush=True)
        path.unlink()
print('Packs with failed, empty or improperly decoded output:',errors)
assert not errors
