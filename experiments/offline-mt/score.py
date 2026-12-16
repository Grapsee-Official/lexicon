import csv, json, math, sys
from pathlib import Path
from sacrebleu.metrics import CHRF, BLEU
from corpus import rows

engine = sys.argv[1]
results = [json.loads(line) for line in Path('results').read_text().splitlines()]
assert len(results)==len(rows)
groups = {}
for r,(value,ms,mem) in zip(rows,results,strict=True):
    r.update(engine=engine,output=value,ms=ms)
    for group in ('all',r['dataset'],r['dataset']+'/'+r['source']+'-'+r['target']):
        groups.setdefault(group,[]).append(r)
report = dict(engine=engine,bytes=int(Path('size').read_text()),memory_kib=max(x[2] for x in results),
              memory='sampled Android PSS' if engine=='mlkit' else 'Linux peak RSS',
              size='app data delta' if engine=='mlkit' else 'downloaded archives',
              independent_review='PENDING',license_clearance='PENDING',physical_device='PENDING')
for name,items in groups.items():
    hyp = [r['output'] for r in items]
    ref = [[r['reference'] for r in items]]
    times = sorted(r['ms'] for r in items)
    report[name] = dict(n=len(items),empty=sum(not h.strip() for h in hyp),
        chrf2=round(CHRF().corpus_score(hyp,ref).score,2),
        bleu=round(BLEU().corpus_score(hyp,ref).score,2),
        p50_ms=round(times[math.ceil(len(times)*.5)-1],2),
        p95_ms=round(times[math.ceil(len(times)*.95)-1],2))
with open('review.csv','w',newline='') as f:
    writer = csv.DictWriter(f,fieldnames=list(rows[0]))
    writer.writeheader()
    writer.writerows(rows)
Path('report.json').write_text(json.dumps(report,indent=2))
print('~~~json',json.dumps(report,indent=2),'~~~',sep='\n')
