import csv
import json
import statistics
import sys
from pathlib import Path
from itertools import permutations
from sacrebleu.metrics import CHRF

probes = json.loads(Path('src/androidTest/assets/probes.json').read_text())
metric = CHRF()
engine = sys.argv[1]
if engine=='argos':
    languages = {lang for p in json.loads(Path('index.json').read_text()) for lang in (p['from_code'],p['to_code'])}
else:
    languages = {'en'} | {line.split()[0] for line in Path('packs.log').read_text().splitlines()}
expected = set(permutations(languages,2))
scores,latencies = [],[]
with open('directions.csv','w',newline='') as f:
    writer = csv.writer(f)
    writer.writerow(['source','target','complete','chrF2','median_ms','copies','error'])
    for line in Path('pairs.log').read_text().splitlines():
        src,tgt,out,times,error = json.loads(line)
        expected.remove((src,tgt))
        ok = not error and len(out)==len(times)==len(probes[tgt]) and all(t.strip() for t in out)
        score = median = ''
        if ok:
            score = metric.corpus_score(out,[probes[tgt]]).score
            median = statistics.median(times)
            scores.append(score)
            latencies.extend(times)
        writer.writerow([src,tgt,ok,score,median,sum(a==b for a,b in zip(out,probes[src])),error])
assert not expected, len(expected)
print(engine,len(languages),'codes',len(scores),'complete of',len(languages)*(len(languages)-1))
if scores:
    print('Mean direction chrF2',statistics.mean(scores),'median ms',statistics.median(latencies))
assert len(scores)==len(languages)*(len(languages)-1), 'incomplete routes'
