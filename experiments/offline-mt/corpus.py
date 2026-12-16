import csv, hashlib, json
from pathlib import Path

fixture = Path('../translation-engine/fixtures/frozen/human_review.csv')
assert hashlib.sha256(fixture.read_bytes()).hexdigest() == 'e095e77dafd3d75c593a2fe274d640a7f69e796192c91c0ff97f2baa150696e0'
rows = list(csv.DictReader(fixture.open(encoding='utf-8', newline='')))
assert len(rows) == 4024 and sum(r['dataset']=='flores' for r in rows)==2024
assert {(r['source'], r['target']) for r in rows} == {('es','pt'),('pt','es')}
if __name__ == '__main__':
    path = Path('src/androidTest/assets/input.jsonl')
    path.parent.mkdir(exist_ok=True)
    with path.open('w') as f:
        for r in rows:
            print(json.dumps([r['source'],r['target'],r['source_text']]),file=f)
