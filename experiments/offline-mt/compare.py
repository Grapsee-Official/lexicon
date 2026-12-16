"""Compare only identical successful directions, never impute missing scores."""
import csv
import json
from pathlib import Path
from statistics import mean, median

def normalized(lang):
    return 'no' if lang=='nb' else lang

def read(engine):
    path = Path(engine+'-evidence')
    rows = list(csv.DictReader((path/'directions.csv').open()))
    scores = {(normalized(r['source']),normalized(r['target'])):float(r['chrF2'])
              for r in rows if r['complete']=='True'}
    print(engine,'successful / expected:',len(scores),'/',len(rows))
    print('codes:',sorted({r['source'] for r in rows}))
    print('median of direction medians (ms)',median(float(r['median_ms']) for r in rows if r['complete']=='True'))
    if engine=='argos':
        sizes = [json.loads(line)[2] for line in (path/'models.log').read_text().splitlines()]
        print('downloaded archive bytes total, median:',sum(sizes),median(sizes))
    if (path/'report.json').exists():
        print('frozen', (path/'report.json').read_text())
    return scores

google = read('mlkit')
argos = read('argos')
shared = sorted(google.keys() & argos.keys())
assert shared
print('Matched directions:',len(shared))
for name,table,other in [('ML Kit',google,argos),('Argos',argos,google)]:
    print(name,'mean matched chrF2',round(mean(table[k] for k in shared),3),
          'wins',sum(table[k]>other[k] for k in shared),
          'additional completed directions',len(table)-len(shared))
with open('matched.csv','w',newline='') as out:
    writer = csv.writer(out)
    writer.writerow(['source','target','mlkit_chrF2','argos_chrF2'])
    for key in shared:
        writer.writerow([*key,google[key],argos[key]])
