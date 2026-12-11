"""Full frozen regression with a persistent native process; no new sampling.

CPU wall latency includes IPC/JSON and diagnostic processing, excludes pack
loading (separately measured). The historical PT corpus is not locale-certified.
No human quality inference from output, token or reference counts.
"""
import argparse,csv,hashlib,json,math,subprocess,time,unicodedata,resource,sys
from collections import Counter,defaultdict
from pathlib import Path
p=argparse.ArgumentParser()
for k in ("historical","cli","pack","out"):p.add_argument("--"+k,type=Path,required=True)
a=p.parse_args();a.out.mkdir(parents=True,exist_ok=True)
assert hashlib.sha256(a.historical.read_bytes()).hexdigest()=="e45045990f1a375d5894fd96936c4761be17025fc779d67962435ba83b95b45a"
with a.historical.open(encoding="utf-8-sig",newline="") as f:rows=[r for r in csv.DictReader(f) if r["engine"]=="v4" and {r["source"],r["target"]}=={"es","pt"}]
groups=defaultdict(list)
for r in rows:groups[r["dataset"],r["source"],r["target"]].append(r)
assert {k:len(v) for k,v in groups.items()}=={("flores","es","pt"):1012,("flores","pt","es"):1012,("short-tatoeba","es","pt"):1000,("short-tatoeba","pt","es"):1000}
def pct(xs,p):
 xs=sorted(xs);return xs[max(0,math.ceil(len(xs)*p)-1)]
def lang(s):return "pt-BR" if s=="pt" else s
report={};review=[];all_ms=[]
with (a.out/"native-results.csv").open("w",encoding="utf-8-sig",newline="") as f:
 w=csv.writer(f);w.writerow(["dataset","source","target","row","source_text","reference","output","status","reason","lexical_tokens","recognized_tokens","morphology_tokens","ambiguous_tokens","resolved_ambiguous_tokens","parse_count","latency_ms","boundary_exact","diagnostic"])
 for (dataset,sl,tl),rs in sorted(groups.items()):
  assert [int(r["row"]) for r in rs]==list(range(1,len(rs)+1))
  assert all("\n" not in r["source_text"] and "\r" not in r["source_text"] for r in rs)
  cmd=[str(a.cli.resolve()),str(a.pack.resolve()),lang(sl),lang(tl),"--batch"]
  stats=Counter(total=len(rs));times=[]
  load_start=time.perf_counter_ns()
  with subprocess.Popen(cmd,stdin=subprocess.PIPE,stdout=subprocess.PIPE,text=True,encoding="utf-8",bufsize=1) as proc:
   # One warmup outside measured cases, not an evaluation exclusion.
   proc.stdin.write(" \n");proc.stdin.flush();warm=json.loads(proc.stdout.readline());assert warm["status"]==2
   process_initialization_ms=(time.perf_counter_ns()-load_start)/1e6
   for r in rs:
    outputs=[]
    for repeat in range(2):
     start=time.perf_counter_ns();proc.stdin.write(r["source_text"]+"\n");proc.stdin.flush();line=proc.stdout.readline();elapsed=(time.perf_counter_ns()-start)/1e6
     assert line;outputs.append(line)
     if repeat==0:times.append(elapsed);all_ms.append(elapsed)
    assert outputs[0]==outputs[1],("nonrepeatable",dataset,sl,r["row"])
    d=json.loads(outputs[0]);status=d["status"];out=d["text"]
    assert status in (0,1,2) and bool(out)==(status==0),d
    stats["repeatable"]+=1;stats["candidate"]+=status==0;stats["abstain"]+=status==1;stats["invalid"]+=status==2
    stats["reason:"+d["reason"]]+=1
    for key in ("lexical_tokens","recognized_tokens","morphology_tokens","ambiguous_tokens","resolved_ambiguous_tokens"):stats[key]+=d[key]
    stats["fully_recognized_sentences"]+=d["lexical_tokens"]>0 and d["recognized_tokens"]==d["lexical_tokens"]
    stats["source_parse_unique"]+=("typed_clause_representation" in d["stages"])
    exact=bool(out) and unicodedata.normalize("NFC",out.strip())==unicodedata.normalize("NFC",r["reference"].strip())
    stats["boundary_exact"]+=exact
    w.writerow([dataset,sl,tl,r["row"],r["source_text"],r["reference"],out,status,d["reason"],*[d[k] for k in ("lexical_tokens","recognized_tokens","morphology_tokens","ambiguous_tokens","resolved_ambiguous_tokens","parse_count")],times[-1],exact,outputs[0].strip()])
    review.append({"review_id":f"{dataset}-{sl}-{tl}-{r['row']}","source_language":lang(sl),"target_language":lang(tl),"source":r["source_text"],"reference":r["reference"],"candidate":out,"reviewer_id":"","adequacy_1_to_5":"","meaning_1_to_5":"","grammar_1_to_5":"","naturalness_1_to_5":"","appropriate_abstention":"","major_error":"","critical_error":"","notes":""})
   proc.stdin.close();assert proc.wait(timeout=10)==0
  stats["coverage"]=stats["candidate"]/stats["total"]
  report[dataset+"/"+sl+"-"+tl]={**stats,"process_initialization_ms":process_initialization_ms,"latency_ms":{"p50":pct(times,.5),"p95":pct(times,.95),"p99":pct(times,.99),"max":max(times)}}
# Reviewers get all emitted cases plus up to 50 abstentions per direction/dataset
# for qualitative diagnostics, never as a replacement for the locked evaluation.
import random
rng=random.Random(20261204);selected=[]
for key in sorted(groups):
 dataset,sl,tl=key;prefix=f"{dataset}-{sl}-{tl}-"
 pool=[r for r in review if r["review_id"].startswith(prefix)]
 selected += [r for r in pool if r["candidate"]]
 abstained=[r for r in pool if not r["candidate"]];selected+=rng.sample(abstained,min(50,len(abstained)))
rng.shuffle(selected)
for name in ("reviewer-A.csv","reviewer-B.csv"):
 with (a.out/name).open("w",encoding="utf-8-sig",newline="") as f:
  w=csv.DictWriter(f,fieldnames=list(selected[0]));w.writeheader();w.writerows(selected)
result={"results":report,"total":len(rows),"review_rows":len(selected),"host_child_peak_rss_kib":resource.getrusage(resource.RUSAGE_CHILDREN).ru_maxrss//(1024 if sys.platform=="darwin" else 1),"pack_bytes":sum(x.stat().st_size for x in a.pack.iterdir() if x.is_file()),"human_review":"PENDING","human_acceptable":None,"critical_semantic_errors":None,"locked_acceptance_corpus":"PENDING independent evaluator","note":"Recognition is runtime lexical-form coverage (multiword where parseable); morphological analysis means at least one feature-bearing reading, not correctness; resolved ambiguity is contextual single parse, not gold-annotated accuracy. Latency is warm host CLI roundtrip, not physical mobile. No corpus exclusions or tuning."}
(a.out/"report.json").write_text(json.dumps(result,ensure_ascii=False,indent=2)+"\n")
print("STAGE_B_FROZEN",json.dumps(result,ensure_ascii=False))
