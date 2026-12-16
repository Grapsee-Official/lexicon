import hashlib, json, resource, sys, time, urllib.request, zipfile
from pathlib import Path
from corpus import rows

if sys.argv[1] == 'download':
    total = 0
    with open('frozen-models.log','w') as log:
        for pair in ('es_pt','pt_es'):
            url = f'https://argos-net.com/v1/translate-{pair}-1_0.argosmodel'
            path = Path(pair+'.zip')
            import subprocess
            subprocess.run(['curl','-fsSL','--retry','2',url,'-o',str(path)],check=True)
            total += path.stat().st_size
            print(url,path.stat().st_size,hashlib.sha256(path.read_bytes()).hexdigest(),file=log)
            with zipfile.ZipFile(path) as z:
                z.extractall(pair)
                print(z.namelist()[:20])
    Path('size').write_text(str(total))
    sys.exit()

import ctranslate2
import sentencepiece
clients = {}
with open('results','w') as out:
    for row in rows:
        pair = row['source']+'_'+row['target']
        start = time.perf_counter()
        if pair not in clients:
            base = next(Path(pair).rglob('metadata.json')).parent
            meta = json.loads((base/'metadata.json').read_text())
            print(meta,flush=True)
            assert not meta.get('target_prefix')
            clients[pair] = (
                sentencepiece.SentencePieceProcessor(model_file=str(base/'sentencepiece.model')),
                ctranslate2.Translator(str(base/'model'),compute_type='int8',intra_threads=2))
        sp, engine = clients[pair]
        tokens = sp.encode(row['source_text'], out_type=str)
        translated = engine.translate_batch([tokens],beam_size=4,max_input_length=0)[0]
        value = sp.decode(translated.hypotheses[0])
        elapsed = (time.perf_counter()-start)*1000
        print(json.dumps([value,elapsed,resource.getrusage(resource.RUSAGE_SELF).ru_maxrss]),file=out)
