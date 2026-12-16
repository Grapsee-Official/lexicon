"""Audit immutable CI outputs, including blank hypotheses in quality scores."""
import json
from collections import Counter
from itertools import permutations
from pathlib import Path
from statistics import mean
from sacrebleu.metrics import CHRF

probes = json.loads(Path('src/androidTest/assets/probes.json').read_text())
metric = CHRF()

def inspect(engine,files):
    scores = {}
    blanks = Counter()
    exceptions = []
    for path in files:
        for line in path.read_text().splitlines():
            source,target,texts,ms,error = json.loads(line)
            if error:
                exceptions.append((source,target,error))
            assert len(texts)<=5
            texts.extend(['']*(5-len(texts)))
            for i,value in enumerate(texts):
                if not value.strip():
                    blanks[source,target,i] += 1
            pair = tuple('no' if code=='nb' else code for code in (source,target))
            assert pair not in scores
            scores[pair] = metric.corpus_score(texts,[probes[target]]).score
    codes = {code for pair in scores for code in pair}
    assert scores.keys()==set(permutations(codes,2))
    print(engine,len(scores),'directions',len(scores)*5,'probes',sum(blanks.values()),'missing or blank',len(exceptions),'exceptions')
    print('Blank by target',Counter(k[1] for k in blanks),'by sentence',Counter(k[2] for k in blanks))
    print('Incomplete pairs',sorted({k[:2] for k in blanks}))
    return scores

google = inspect('ML Kit',sorted(Path('evidence').glob('mlkit-[0-5]/pairs.log')))
argos = inspect('Argos',[Path('evidence/argos-evidence/pairs.log')])
shared = google.keys() & argos.keys()
assert len(shared)==1980
print('Shared directions including failures',len(shared))
for engine,own,other in [('Argos',argos,google),('ML Kit',google,argos)]:
    print(engine,'matched mean chrF2',mean(own[k] for k in shared),'wins',sum(own[k]>other[k] for k in shared))
    print('Bengali matched mean chrF2',mean(own[k] for k in shared if 'bn' in k))
