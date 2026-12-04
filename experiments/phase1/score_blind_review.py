"""Score externally supplied human ratings; refuse missing or invalid reviews."""
import argparse,csv,json,statistics
from pathlib import Path
from collections import defaultdict,Counter
SCORES=("adequacy_1_to_5","grammar_1_to_5","naturalness_1_to_5")
def load(path,key):
 rows=list(csv.DictReader(path.open(encoding="utf-8-sig",newline="")))
 data={r["review_id"]:r for r in rows}
 if len(data)!=len(rows) or data.keys()!=key.keys():raise ValueError("review IDs missing, duplicated or unexpected")
 reviewers={r["reviewer_id"].strip() for r in rows}
 if len(reviewers)!=1 or "" in reviewers:raise ValueError("one nonempty reviewer identifier required")
 for rid,r in data.items():
  k=key[rid]
  if r["source_text"]!=k["source_text"] or r["reference"]!=k["reference"] or r["candidate"]!=k["output"]:raise ValueError("review payload modified "+rid)
  if k["output"]:
   if any(r[f] not in ("1","2","3","4","5") for f in SCORES):raise ValueError("missing/invalid human rating "+rid)
  elif any(r[f].strip() for f in SCORES):raise ValueError("abstention must not receive quality rating "+rid)
 return next(iter(reviewers)),data
def score(keypath,apath,bpath):
 entries=json.loads(keypath.read_text());key={r["review_id"]:r for r in entries}
 if len(key)!=len(entries):raise ValueError("duplicate coordinator IDs")
 a,ra=load(apath,key);b,rb=load(bpath,key)
 if a==b:raise ValueError("distinct reviewers required")
 groups=defaultdict(list)
 for rid,k in key.items():groups[(k["dataset"],k["engine"],k["source"],k["target"])].append(rid)
 result={}
 for group,ids in sorted(groups.items()):
  emitted=[i for i in ids if key[i]["output"]]
  item={"sample_rows":len(ids),"emitted_reviewed":len(emitted),"abstentions":len(ids)-len(emitted),"scores":{}}
  for field in SCORES:
   if not emitted:continue
   vals=[(int(ra[i][field]),int(rb[i][field])) for i in emitted]
   # Separate each reviewer, agreement, and disagreement; not full corpus accuracy.
   item["scores"][field]={"reviewer_A_mean":statistics.mean(a for a,b in vals),"reviewer_B_mean":statistics.mean(b for a,b in vals),"exact_agreement":sum(a==b for a,b in vals)/len(vals),"within_one":sum(abs(a-b)<=1 for a,b in vals)/len(vals),"mean_absolute_disagreement":statistics.mean(abs(a-b) for a,b in vals)}
  result["/".join(group)]=item
 return {"reviewers":[a,b],"groups":result,"note":"Externally provided ratings, stratified sample; reviewer independence must be confirmed by coordinator. Do not infer full-corpus accuracy from conditional ratings."}
if __name__=="__main__":
 p=argparse.ArgumentParser();p.add_argument("--key",type=Path,required=True);p.add_argument("--a",type=Path,required=True);p.add_argument("--b",type=Path,required=True);p.add_argument("--out",type=Path,required=True);a=p.parse_args()
 a.out.write_text(json.dumps(score(a.key,a.a,a.b),ensure_ascii=False,indent=2)+"\n")
