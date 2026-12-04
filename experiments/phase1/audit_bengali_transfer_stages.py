"""Independent post-run diagnosis of the full frozen held-out pipeline.

No source/target modifications, no learned tagger, no alternative selection.
A bilingual transducer is queried only for diagnostic evidence. All original
abstentions and output statuses are retained. Distinguish lexical alternatives
from chunk construction errors; never run a rejected stream through postchunk.
"""
import argparse,collections,json,re,xml.etree.ElementTree as ET
from pathlib import Path
from bengali_unambiguous_transfer import invoke,fields,ToolFailure,validate_transfer_stream,Abstain
UNIT=re.compile(r"\^((?:\\.|[^\\$])*)\$")
STAGES=("deformat","morphology","unique_morphology","pretransfer","t1x","t2x","t3x","generation","reformat")

def classify_bilingual(stream):
 units=[]
 for match in UNIT.finditer(stream):
  f=fields(match.group(1))
  if len(f)<2:kind="missing_target"
  elif any(x.startswith(("*","@","#")) or not x for x in f[1:]):kind="unknown_target"
  elif len(set(f[1:]))>1:kind="multiple_targets"
  else:kind="unique_target"
  units.append({"source":f[0],"targets":f[1:],"classification":kind})
 return units

def main():
 p=argparse.ArgumentParser()
 p.add_argument("--traces",type=Path,required=True);p.add_argument("--fst",type=Path,required=True)
 p.add_argument("--upstream",type=Path,required=True);p.add_argument("--out",type=Path,required=True)
 a=p.parse_args();a.out.mkdir(parents=True,exist_ok=True)
 groups=collections.defaultdict(collections.Counter);rule_counts={};rows=0;errors=[]
 for direction in ("bn-en","en-bn"):
  rule_counts[direction]={}
  for stage in ("t1x","t2x","t3x"):
   root=ET.parse(a.upstream/f"apertium-bn-en.{direction}.{stage}").getroot()
   rules=root.findall("./section-rules/rule")
   rule_counts[direction][stage]={"root":root.tag,"rules":len(rules),"patterns":[len(rule.findall("./pattern/pattern-item")) for rule in rules]}
 with (a.out/"bilingual-details.jsonl").open("w",encoding="utf-8") as out:
  for line in a.traces.open(encoding="utf-8"):
   r=json.loads(line);rows+=1
   key=r["dataset"]+"/"+r["direction"];s=groups[key];s["total"]+=1
   s["status:"+r["status"]]+=1
   stages=r["stages"]
   for stage in STAGES:
    if stage in stages:s["reached:"+stage]+=1
   # Identify the first actual invalid chunk output, rather than
   # inferring the stage from a generic abstention status.
   for stage in ("t1x","t2x","t3x"):
    if stage not in stages:break
    try:validate_transfer_stream(stages[stage])
    except Abstain as e:
     s["first_invalid:"+stage+":"+str(e)]+=1
     assert r["status"]==str(e), (key,r["row"],r["status"],str(e))
     break
   if "pretransfer" not in stages:continue
   try:
    raw=invoke(["lt-proc","-b",a.fst/(r["direction"]+".autobil.bin")],stages["pretransfer"])
    units=classify_bilingual(raw)
    if not units:s["biltrans:no_units"]+=1
    types=collections.Counter(u["classification"] for u in units)
    for k,n in types.items():s["biltrans_units:"+k]+=n
    if any(k!="unique_target" for k in types):s["biltrans:unresolved_sentence"]+=1
    elif units:s["biltrans:all_unique_sentence"]+=1
    if units and all(k=="unique_target" for k in types) and r["status"]!="candidate":
     s["unique_lexical_but_failed_transfer_or_generation"]+=1
    out.write(json.dumps({"dataset":r["dataset"],"direction":r["direction"],"row":r["row"],"status":r["status"],"biltrans":raw,"units":units},ensure_ascii=False)+"\n")
   except ToolFailure as e:
    s["biltrans:tool_error"]+=1
    errors.append({"dataset":r["dataset"],"direction":r["direction"],"row":r["row"],**e.detail})
 assert rows==4024
 assert {k:v["total"] for k,v in groups.items()}=={"flores/bn-en":1012,"flores/en-bn":1012,"short-tatoeba/bn-en":1000,"short-tatoeba/en-bn":1000}
 report={"total":rows,"groups":groups,"upstream_rule_counts":rule_counts,"diagnostic_processor_errors":errors,
         "note":"Counts describe observed stages and bilingual lexical lookup, not sentence accuracy. The diagnostic does not select an arbitrary target, patch external rules, or execute rejected streams."}
 (a.out/"stage-audit.json").write_text(json.dumps(report,ensure_ascii=False,indent=2)+"\n")
 print("STAGE_AUDIT",json.dumps(report,ensure_ascii=False),flush=True)
 return int(bool(errors))
if __name__=="__main__":raise SystemExit(main())
