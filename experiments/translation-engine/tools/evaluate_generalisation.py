"""Held-out annotated UD development folds, never used in resource compilation.

Sample by syntactic structure and length, before invoking the engine. Preserve
source IDs, exact pinned Git blob identity and source SHA256, but do not
redistribute the underlying news text. Candidate coverage is not accuracy.
"""
import argparse,collections,hashlib,json,subprocess,urllib.request
from pathlib import Path
from compile_iberian import verify_blob
SOURCES=(
 ("es","pt-BR","UniversalDependencies/UD_Spanish-AnCora","3ea1f747220979d91787a6d04b85734a42bf22a4","es_ancora-ud-dev.conllu","54033f2907bc3638fb6a8d17577582de168e9e11"),
 ("pt-BR","es","UniversalDependencies/UD_Portuguese-Porttinari","36e089fdf03ee8c2b4b6f643347b675b5d0f9d3f","pt_porttinari-ud-dev.conllu","19e5a75cec5087a7aa92dc112e21e9f9d74bdaa7"),
)
def sentences(data):
 for block in data.decode("utf-8").split("\n\n"):
  meta={};nodes=[]
  for line in block.splitlines():
   if line.startswith("# ") and " = " in line: k,v=line[2:].split(" = ",1);meta[k]=v
   elif not line.startswith("#"):
    cells=line.split("\t")
    if len(cells)==10 and cells[0].isdigit():nodes.append(cells)
  if not meta.get("sent_id") or not meta.get("text") or not nodes:continue
  text=meta["text"]
  if "\n" in text or "\r" in text:continue
  relations={r[7] for r in nodes};base={r.split(":")[0] for r in relations};n=len(nodes)
  graph={int(r[0]):r for r in nodes};clause_depth=0
  for row in nodes:
   depth=0;seen=set();current=row
   while current and current[0] not in seen:
    seen.add(current[0])
    if current[7].split(":")[0] in ("ccomp","xcomp","advcl","acl"):depth+=1
    current=graph.get(int(current[6])) if current[6].isdigit() else None
   clause_depth=max(clause_depth,depth)
  tags={"length_short" if n<=8 else "length_medium" if n<=18 else "length_long"}
  if "conj" in base:tags.add("coordination")
  if "advcl" in base:tags.add("adverbial_clause")
  if "ccomp" in base or "xcomp" in base:tags.add("complement_clause")
  if any(r.startswith("acl:relcl") for r in relations):tags.add("relative_clause")
  if clause_depth>=2:tags.add("nested_clauses")
  if "aux:pass" in relations or "nsubj:pass" in relations:tags.add("passive")
  if "obl" in base and "obj" in base:tags.add("argument_plus_adjunct")
  if "nmod" in base and "amod" in base:tags.add("combined_nominal_modifiers")
  if any("Polarity=Neg" in r[5] for r in nodes):tags.add("negation")
  if text.endswith("?"):tags.add("question")
  if len(tags)>=4:tags.add("unseen_structure_combination")
  yield meta["sent_id"],text,n,sorted(tags),sorted(relations)
def main():
 p=argparse.ArgumentParser()
 for k in ("cli","pack","cache","out"):p.add_argument("--"+k,type=Path,required=True)
 a=p.parse_args();a.out.mkdir(parents=True,exist_ok=True);a.cache.mkdir(parents=True,exist_ok=True)
 report={}
 for sl,tl,repo,rev,path,sha in SOURCES:
  url=f"https://raw.githubusercontent.com/{repo}/{rev}/{path}"
  cache=a.cache/path
  if not cache.exists():
   with urllib.request.urlopen(url,timeout=120) as stream:data=stream.read(20_000_001)
   assert len(data)<=20_000_000;verify_blob(data,sha);cache.write_bytes(data)
  data=cache.read_bytes();verify_blob(data,sha)
  pools=collections.defaultdict(list)
  for row in sentences(data):
   for tag in row[3]:pools[tag].append(row)
  selected={}
  for tag,rows in sorted(pools.items()):
   ordered=sorted(rows,key=lambda x:hashlib.sha256((sha+"|"+tag+"|"+x[0]).encode()).digest())
   for row in ordered[:12]:selected[row[0]]=row
  rows=[selected[k] for k in sorted(selected)]
  assert rows
  cmd=[str(a.cli.resolve()),str(a.pack.resolve()),sl,tl,"--batch"]
  def evaluate(rs):
   raw=subprocess.run(cmd,input="".join(x[1]+"\n" for x in rs).encode(),capture_output=True,check=True,timeout=120).stdout.splitlines()
   assert len(raw)==len(rs);return raw
  outputs=evaluate(rows);assert outputs==list(reversed(evaluate(list(reversed(rows))))),"nonrepeatable held-out output"
  counts=collections.defaultdict(collections.Counter)
  with (a.out/f"{sl}-{tl}.jsonl").open("w",encoding="utf-8") as f:
   for (sid,src,n,tags,rels),raw in zip(rows,outputs):
    d=json.loads(raw);assert bool(d["text"])==(d["status"]==0)
    for tag in tags:
     counts[tag]["rows"]+=1;counts[tag]["candidate"]+=d["status"]==0;counts[tag]["reason:"+d["reason"]]+=1
    f.write(json.dumps({"sent_id":sid,"source_sha256":hashlib.sha256(src.encode()).hexdigest(),"tokens":n,"structures":tags,"dependency_relations":rels,
     "status":d["status"],"reason":d["reason"],"output":d["text"],"quality":"UNREVIEWED"},ensure_ascii=False,sort_keys=True)+"\n")
  report[f"{sl}-{tl}"]={"source":url,"git_blob_sha1":sha,"source_license":"CC BY 4.0; existing upstream README and LICENSE retained in pack",
    "sample_size":len(rows),"repeatable":len(rows),"structural_counts":counts,"candidates":sum(json.loads(x)["status"]==0 for x in outputs)}
 result={"method":"Pinned held-out UD development fold; deterministic stratification by annotated dependency relation and length; no reference translations; not a quality score. These sentences are excluded from compiler inputs.","groups":report,"human_review":"PENDING"}
 (a.out/"summary.json").write_text(json.dumps(result,ensure_ascii=False,indent=2,sort_keys=True)+"\n")
 print("HELDOUT_GENERALISATION",json.dumps(result,ensure_ascii=False,sort_keys=True))
if __name__=="__main__":main()
