"""One pass per Argos pack. Cache the English stage for identical source probes."""
import hashlib
import json
import resource
import subprocess
import sys
import time
import zipfile
from concurrent.futures import ThreadPoolExecutor
from pathlib import Path

INDEX = 'https://raw.githubusercontent.com/argosopentech/argospm-index/ff90de60728f7c1338ff6b75974e4c89b2442d22/index.json'
probes = json.loads(Path('src/androidTest/assets/probes.json').read_text())


def fetch(url, path):
    subprocess.run(['curl','--max-time','180','--retry','2','--retry-all-errors',
                    '-fsSL',url,'-o',str(path)],check=True)


def install(item):
    pair = item['from_code']+'_'+item['to_code']
    path = Path(pair+'.zip')
    url = item['links'][0]
    assert url.startswith('https://argos-net.com/v1/')
    try:
        fetch(url,path)
        with zipfile.ZipFile(path) as z:
            z.extractall(pair)
        return [pair,url,path.stat().st_size,hashlib.sha256(path.read_bytes()).hexdigest()]
    except Exception as exc:
        return [pair,url,0,str(exc)]
    finally:
        path.unlink(missing_ok=True)


if sys.argv[1]=='download':
    fetch(INDEX,'index.json')
packages = json.loads(Path('index.json').read_text())
edges = {(p['from_code'],p['to_code']) for p in packages}
languages = sorted({lang for edge in edges for lang in edge})
assert all((lang,'en') in edges and ('en',lang) in edges for lang in languages if lang!='en')
assert set(languages)<=probes.keys()
if sys.argv[1]=='download':
    with ThreadPoolExecutor(4) as pool, open('models.log','w') as log:
        for entry in pool.map(install,packages):
            print(json.dumps(entry),file=log,flush=True)
            print(entry[:3],flush=True)
    sys.exit()

import ctranslate2
from argostranslate.tokenizer import SentencePieceTokenizer, BPETokenizer


def translate(source,target,inputs):
    base = next(Path(source+'_'+target).rglob('metadata.json')).parent
    meta = json.loads((base/'metadata.json').read_text())
    assert (meta['from_code'],meta['to_code'])==(source,target)
    sp = base/'sentencepiece.model'
    tokenizer = SentencePieceTokenizer(sp) if sp.exists() else BPETokenizer(base/'bpe.model',source,target)
    engine = ctranslate2.Translator(str(base/'model'),compute_type='int8',intra_threads=2)
    prefix = meta.get('target_prefix')
    for lang,(texts,times,error) in inputs.items():
        if error:
            yield lang,([],[],error)
            continue
        values,elapsed = [],[]
        for text,previous in zip(texts,times,strict=True):
            start = time.perf_counter()
            result = engine.translate_batch([tokenizer.encode(text)],beam_size=4,max_input_length=0,
                                           target_prefix=[[prefix]] if prefix else None)[0]
            tokens = result.hypotheses[0]
            if prefix and tokens[:1]==[prefix]:
                tokens = tokens[1:]
            values.append(tokenizer.decode(tokens))
            elapsed.append(previous+(time.perf_counter()-start)*1000)
        yield lang,(values,elapsed,'')


def run(source,target,inputs):
    try:
        return dict(translate(source,target,inputs))
    except Exception as exc:
        error = f'{source}-{target}: {type(exc).__name__} {exc}'
        print(error,flush=True)
        return {key:([],[],error) for key in inputs}


raw = {lang:(probes[lang],[0]*len(probes[lang]),'') for lang in languages}
english = {'en':raw['en']}
for lang in languages:
    if lang!='en':
        english.update(run(lang,'en',{lang:raw[lang]}))
with open('pairs.log','w') as out:
    for target in languages:
        print('Target',target,flush=True)
        inputs = {src:v for src,v in english.items() if src!=target}
        outputs = inputs if target=='en' else run('en',target,inputs)
        for src in inputs:
            if 'en' not in (src,target) and (src,target) in edges:
                outputs.update(run(src,target,{src:raw[src]}))
            print(json.dumps([src,target,*outputs[src]]),file=out,flush=True)
print('Linux matrix peak RSS KiB',resource.getrusage(resource.RUSAGE_SELF).ru_maxrss)
