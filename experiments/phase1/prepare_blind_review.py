"""Create bilingual reviewer sheets; do not generate or infer ratings."""
import argparse,csv,hashlib,json,random
from pathlib import Path
from collections import defaultdict
p=argparse.ArgumentParser();p.add_argument("--results",type=Path,required=True);p.add_argument("--out",type=Path,required=True);a=p.parse_args()
a.out.mkdir(parents=True,exist_ok=True)
rows=list(csv.DictReader(a.results.open(encoding="utf-8-sig",newline="")))
groups=defaultdict(list)
for r in rows:
 if r["engine"] not in ("v3","v4"):continue
 groups[(r["source"],r["target"],r["dataset"],r["engine"],bool(r["output"]))].append(r)
assert len(groups)>0
for pair in (("bn","en"),("en","bn"),("es","pt"),("pt","es")):
 rng=random.Random("phase1-review:"+":".join(pair));selection=[]
 for key,rs in sorted(groups.items()):
  if key[:2]!=pair:continue
  # Keep all rare emitted translations; sample abstentions separately.
  selection.extend(rng.sample(rs,min(len(rs),50 if key[-1] else 25)))
 rng.shuffle(selection);assert selection
 folder=a.out/("-".join(pair));folder.mkdir(exist_ok=True)
 blinded=[];key=[]
 for i,r in enumerate(selection,1):
  rid=f"{pair[0]}-{pair[1]}-{i:04d}"
  blinded.append({"review_id":rid,"source_text":r["source_text"],"reference":r["reference"],"candidate":r["output"],"reviewer_id":"","adequacy_1_to_5":"","grammar_1_to_5":"","naturalness_1_to_5":"","meaning_error":"","notes":""})
  key.append({"review_id":rid,**r})
 for name in ("reviewer-A.csv","reviewer-B.csv"):
  with (folder/name).open("w",encoding="utf-8-sig",newline="") as out:
   w=csv.DictWriter(out,fieldnames=list(blinded[0]));w.writeheader();w.writerows(blinded)
 (folder/"coordinator-key.json").write_text(json.dumps(key,ensure_ascii=False,indent=2)+"\n")
 print("BLINDED",pair,"rows",len(blinded),"emitted",sum(bool(x["candidate"]) for x in blinded),"human_ratings=0")
(a.out/"provenance.json").write_text(json.dumps({"results_sha256":hashlib.sha256(a.results.read_bytes()).hexdigest(),"sample_policy":"deterministic sample up to 50 emitted, 25 abstentions per engine/direction/dataset","human_review":"NOT RUN"},indent=2)+"\n")
