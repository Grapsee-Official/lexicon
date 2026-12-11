"""Measure the complete historical Iberian regression corpus; no resource tuning.

Uses v4 rows from the immutable Phase 1 artifact, not newly sampled sentences.
The Portuguese references are historical and not certified Brazilian Portuguese.
This measures coverage and reference matching, never independent quality.
"""
import argparse,csv,hashlib,json,subprocess,unicodedata
from collections import Counter,defaultdict
from pathlib import Path
p=argparse.ArgumentParser()
p.add_argument("--historical",type=Path,required=True)
p.add_argument("--cli",type=Path,required=True)
p.add_argument("--pack",type=Path,required=True)
p.add_argument("--out",type=Path,required=True)
a=p.parse_args();a.out.mkdir(parents=True,exist_ok=True)
historical_sha256=hashlib.sha256(a.historical.read_bytes()).hexdigest()
assert historical_sha256=="e095e77dafd3d75c593a2fe274d640a7f69e796192c91c0ff97f2baa150696e0","frozen artifact content changed"
with a.historical.open(encoding="utf-8-sig",newline="") as f:
 rows=[r for r in csv.DictReader(f) if r["engine"]=="v4" and (r["source"],r["target"]) in {("es","pt"),("pt","es")}]
assert len(rows)==4024
groups=defaultdict(list)
for r in rows:groups[(r["dataset"],r["source"],r["target"])].append(r)
expected={("flores","es","pt"):1012,("flores","pt","es"):1012,("short-tatoeba","es","pt"):1000,("short-tatoeba","pt","es"):1000}
assert {k:len(v) for k,v in groups.items()}==expected
def norm(s):return unicodedata.normalize("NFC",s)
report={}
with (a.out/"native-results.csv").open("w",encoding="utf-8-sig",newline="") as f:
 w=csv.writer(f);w.writerow(["dataset","source","target","row","source_text","reference","output","status","reason","repeatable","reference_literal","reference_trimmed","previous_v4_output"])
 for (dataset,source,target),rs in sorted(groups.items()):
  assert [int(r["row"]) for r in rs]==list(range(1,len(rs)+1))
  stats=Counter(total=len(rs))
  for r in rs:
   cmd=[str(a.cli.resolve()),str(a.pack.resolve()),"pt-BR" if source=="pt" else source,"pt-BR" if target=="pt" else target,r["source_text"]]
   run=subprocess.run(cmd,capture_output=True,check=False,timeout=5)
   again=subprocess.run(cmd,capture_output=True,check=False,timeout=5)
   assert run.returncode==again.returncode and run.stdout==again.stdout,(dataset,source,r["row"],"nonrepeatable")
   data=json.loads(run.stdout)
   status=data["status"];out=data["text"]
   assert run.returncode=={0:0,1:3,2:2}[status],(status,run.stderr)
   assert bool(out)==(status==0)
   stats["repeatable"]+=1;stats["candidate"]+=status==0;stats["abstain"]+=status==1;stats["invalid_input"]+=status==2
   stats["reason:"+data["reason"]]+=1
   literal=bool(out) and norm(out)==norm(r["reference"])
   trimmed=bool(out) and norm(out.strip())==norm(r["reference"].strip())
   stats["literal_exact"]+=literal;stats["boundary_exact"]+=trimmed
   w.writerow([dataset,source,target,r["row"],r["source_text"],r["reference"],out,status,data["reason"],True,literal,trimmed,r["output"]])
  stats["coverage"]=stats["candidate"]/stats["total"]
  report[dataset+"/"+source+"-"+target]=dict(stats)
result={"historical_csv_sha256":hashlib.sha256(a.historical.read_bytes()).hexdigest(),"historical_run":47303376564,"historical_artifact":15825471480,"results":report,"human_evaluation":"PENDING","locked_acceptance_corpus":"NOT AVAILABLE","reference_locale":"Historical Portuguese, not certified pt-BR","note":"Stage A engineering fixture only. Coverage is measured on all historical Iberian rows, no exclusions, no quality claim, no evaluation tuning."}
(a.out/"report.json").write_text(json.dumps(result,ensure_ascii=False,indent=2)+"\n")
print("STAGE_A_FROZEN",json.dumps(result,ensure_ascii=False))
