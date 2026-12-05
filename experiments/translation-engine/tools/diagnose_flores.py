"""Per-direction FLORES diagnostic, including candidates and earlier boundary failures.

Independent source attestations are secondary observations, not asserted causes.
No reference target is used to select vocabulary, rules or diagnostic classes.
"""
import argparse,collections,json,hashlib
from pathlib import Path
from diagnose_frozen import load_results,pack_index,source_attestations,inspect,tokens,key
from compile_iberian import acquire

def stage(reason,status):
 if status==0:return "candidate"
 if status==2:return "invalid_input"
 if reason in {"unknown_lexical_form"}:return "lexical_recognition"
 if reason in {"token_budget","input_length","unsupported_numeric_notation","unsupported_token_or_punctuation","invalid_utf8_or_nul","unsupported_clitic_attachment"}:return "tokenisation"
 if any(s in reason for s in ("punctuation","boundary","sentences","quote","passage_sentence")):return "written_boundary"
 if any(s in reason for s in ("target_form","generation","output_integrity","missing_directional_mapping")):return "target_generation_or_transfer"
 if any(s in reason for s in ("agreement","tense","mood","inflection")):return "morphosyntactic_constraint"
 if "ambigu" in reason or "scope" in reason:return "ambiguity_or_scope"
 return "syntactic_or_semantic_parse"

def branch_classes(branches):
 counts=collections.Counter()
 for reason,n in (branches or {}).items():
  if any(x in reason for x in ("agreement","tense","mood","number","gender")):cat="agreement_tense_or_inflection"
  elif "mapping" in reason or "directional" in reason:cat="lexical_transfer"
  elif any(x in reason for x in ("subject","object","recipient","valency","argument","patient")):cat="argument_alignment"
  elif any(x in reason for x in ("preposition","location","temporal","landmark","genitive","spatial")):cat="prepositional_or_modifier_relation"
  elif any(x in reason for x in ("scope","ambigu","clitic")):cat="ambiguity_or_binding"
  else:cat="constituent_or_other_constraint"
  counts[cat]+=n
 return dict(counts)

def main():
 p=argparse.ArgumentParser()
 for k in ("results","pack","cache","out"):p.add_argument("--"+k,type=Path,required=True)
 p.add_argument("--commit",required=True);a=p.parse_args();a.out.mkdir(parents=True,exist_ok=True)
 acquire(a.cache,False)
 rs=load_results(a.results);idx=pack_index(a.pack)
 wanted=collections.defaultdict(set)
 for k,r in rs.items():
  if k[0]=="flores":wanted["pt-BR" if k[1]=="pt" else k[1]].update(key(x[2]) for x in tokens(r["source_text"]) if x[3])
 attest=source_attestations(a.cache,wanted)
 summary={}
 for sl,tl in (("es","pt"),("pt","es")):
  group=sorted((k,r) for k,r in rs.items() if k[:3]==("flores",sl,tl))
  assert len(group)==1012
  stages=collections.Counter();reasons=collections.Counter();unknown=collections.Counter();branch=collections.Counter();overlaps=collections.Counter()
  candidates=0;fully_recognized=0
  with (a.out/f"flores-{sl}-{tl}.jsonl").open("w",encoding="utf-8") as f:
   for k,r in group:
    v=inspect(r,idx,attest,True);v["first_failure_stage"]=stage(v["first_failure"],v["status"])
    v["branch_categories"]=branch_classes(v["runtime_rejected_branches"])
    v["source_language"]="pt-BR" if sl=="pt" else sl;v["target_language"]="pt-BR" if tl=="pt" else tl
    v["row"]=k[3];v["source_text"]=r["source_text"];v["candidate"]=r["output"]
    v["runtime_parse_observed"]=any(x in v["runtime_stages"] for x in ("lexical_lattice_including_multiword_forms","typed_clause_representation"))
    v["downstream_failures_unobserved"]=not v["runtime_parse_observed"] and v["status"]!=0
    candidates+=v["status"]==0;fully_recognized+=not v["unknown_words"]
    stages[v["first_failure_stage"]]+=1;reasons[v["first_failure"]]+=1
    unknown.update(x["category"] for x in v["unknown_words"]);branch.update(v["branch_categories"])
    overlaps.update(v["overlapping_evidence"].keys())
    f.write(json.dumps(v,ensure_ascii=False,sort_keys=True)+"\n")
  summary[f"{sl}-{tl}"]={"rows":len(group),"candidates":candidates,"diagnostic_rows_without_unknown_words":fully_recognized,
    "exclusive_first_stage":dict(stages),"exclusive_first_reason":dict(reasons),"unknown_word_occurrences":dict(unknown),
    "overlapping_sentence_flags":dict(overlaps),"rejected_branch_counts":dict(branch)}
 result={"commit":a.commit,"results_sha256":hashlib.sha256(a.results.read_bytes()).hexdigest(),
   "pack_manifest_sha256":hashlib.sha256((a.pack/"manifest.tsv").read_bytes()).hexdigest(),
   "groups":summary,"total_rows":2024,"quality":"UNREVIEWED",
   "method":"Exclusive actual terminal reason plus independent lexical scan; branch counts are not gold dependency labels. Earlier failure prevents observing downstream parsing/generation; missing syntactic relations are not inferred from a frozen reference."}
 (a.out/"summary.json").write_text(json.dumps(result,ensure_ascii=False,indent=2,sort_keys=True)+"\n")
 print("FLORES_DIAGNOSTICS",json.dumps(result,ensure_ascii=False,sort_keys=True))
if __name__=="__main__":main()
