"""Exact frozen row comparison, with no linguistic rule selection or scoring."""
import argparse,csv,json,math,hashlib,re
from pathlib import Path
from collections import Counter,defaultdict
p=argparse.ArgumentParser()
for name in ("original","incoming","current","out"):p.add_argument("--"+name,type=Path,required=True)
for label in ("original","incoming","current"):
 p.add_argument("--"+label+"-commit")
a=p.parse_args();a.out.mkdir(parents=True,exist_ok=True)
for label in ("original","incoming","current"):
 sha=getattr(a,label+"_commit")
 if sha is not None and not re.fullmatch(r"[0-9a-f]{40}",sha):p.error("invalid full commit SHA for "+label)
def load(path):
 with path.open(encoding="utf-8-sig",newline="") as f:rows=list(csv.DictReader(f))
 keyed={(r["dataset"],r["source"],r["target"],int(r["row"])):r for r in rows}
 assert len(rows)==len(keyed)==4024
 return keyed
old,inc,new=map(load,(a.original,a.incoming,a.current))
assert old.keys()==inc.keys()==new.keys()
def metrics(rows):
 times=sorted(float(r["latency_ms"]) for r in rows)
 cnt=Counter(r["reason"] for r in rows if r["status"]!="0")
 return {"total":len(rows),"candidates":sum(r["status"]=="0" for r in rows),"abstentions":sum(r["status"]=="1" for r in rows),"invalid":sum(r["status"]=="2" for r in rows),"first_failures":dict(cnt),
 "lexical_tokens":sum(int(r["lexical_tokens"]) for r in rows),"recognized_tokens":sum(int(r["recognized_tokens"]) for r in rows),"morphology_tokens":sum(int(r["morphology_tokens"]) for r in rows),
 "latency_ms":{label:times[math.ceil(len(times)*q)-1] for label,q in (("p50",.5),("p95",.95),("p99",.99))}}
keys=sorted(old)
for k in keys:
 for field in ("source_text","reference"):assert old[k][field]==inc[k][field]==new[k][field],(k,field)
groups=defaultdict(list)
for k in keys:groups[k[0]+"/"+k[1]+"-"+k[2]].append(k);groups[k[1]+"-"+k[2]].append(k)
summary={g:{name:metrics([data[k] for k in ks]) for name,data in (("original",old),("incoming",inc),("current",new))} for g,ks in groups.items()}
changes=[];reviews=[]
for k in keys:
 x,y,z=old[k],inc[k],new[k]
 if (y["status"],y["output"])!=(z["status"],z["output"]):
  changes.append({"id":"/".join(map(str,k)),"source":z["source_text"],"incoming_status":y["status"],"incoming_output":y["output"],"current_status":z["status"],"current_output":z["output"],"current_reason":z["reason"]})
 if z["status"]=="0" and (y["status"]!="0" or y["output"]!=z["output"] or x["status"]!="0" or x["output"]!=z["output"]):
  reviews.append({"id":"/".join(map(str,k)),"source_language":k[1],"target_language":k[2],"source":z["source_text"],"candidate":z["output"],"reference":z["reference"],"new_relative_to_incoming":str(y["status"]!="0"),"changed_existing_candidate":str(y["status"]=="0" and y["output"]!=z["output"]),"reviewer_id":"","meaning_1_to_5":"","grammar_1_to_5":"","naturalness_1_to_5":"","lexical_accuracy_1_to_5":"","omission":"","insertion":"","critical_semantic_error":"","notes":""})
report={"rows_verified":4024,"source_and_reference_unchanged":True,"original_commit":a.original_commit,"incoming_commit":a.incoming_commit,"current_commit":a.current_commit,"frozen_source_reference_sha256":hashlib.sha256(json.dumps([[list(k),new[k]["source_text"],new[k]["reference"]] for k in keys],ensure_ascii=False,separators=(",",":")).encode("utf-8")).hexdigest(),"input_sha256":{n:hashlib.sha256(getattr(a,n).read_bytes()).hexdigest() for n in ("original","incoming","current")},"groups":summary,"incoming_new_candidates":sum(x["incoming_status"]!="0" and x["current_status"]=="0" for x in changes),"incoming_lost_candidates":sum(x["incoming_status"]=="0" and x["current_status"]!="0" for x in changes),"incoming_changed_candidates":sum(x["incoming_status"]=="0" and x["current_status"]=="0" for x in changes),"review_rows":len(reviews),"human_review":"PENDING"}
(a.out/"comparison.json").write_text(json.dumps(report,ensure_ascii=False,indent=2)+"\n",encoding="utf-8")
(a.out/"changed-outcomes.json").write_text(json.dumps(changes,ensure_ascii=False,indent=2)+"\n",encoding="utf-8")
for label in ("A","B"):
 with (a.out/f"reviewer-{label}.csv").open("w",encoding="utf-8-sig",newline="") as f:
  if reviews:
   # Review packets contain no previous output, status or engine labels.
   fields=[k for k in reviews[0] if k not in ("new_relative_to_incoming","changed_existing_candidate")]
   w=csv.DictWriter(f,fieldnames=fields,extrasaction="ignore");w.writeheader();w.writerows(reviews)
print("FROZEN_COMPARISON",json.dumps(report,ensure_ascii=False,sort_keys=True))
