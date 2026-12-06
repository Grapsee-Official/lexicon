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

STAGES=("segmentation","tokenisation","lexical_lookup","morphology","pos_features",
 "contextual_sense","constituent_dependency","predicate_arguments","clause_composition",
 "target_morphology","word_order_agreement","candidate_validation")

def pipeline(row,view):
 """Observed runtime evidence, never infer a downstream success from
 recognition or a failed branch. Completed candidate implies whole-input
 completion of every stage; partial compound failures do not."""
 diag=json.loads(row["diagnostic"]);st=set(diag["stages"]);events=diag.get("pipeline_events",{})
 result={name:"not_reached" for name in STAGES}
 if int(row["status"])==0:return dict.fromkeys(STAGES,"completed")
 if "strict_utf8_nfc_casefold_original_byte_offsets" in st:
  result["tokenisation"]="completed";result["segmentation"]="attempted"
 elif diag["lexical_tokens"] or row["reason"]!="input_length":
  result["tokenisation"]="attempted"
 if "accepted_written_boundary" in st:result["segmentation"]="completed"
 if "lexical_morphology_pos_scan_executed" in st:
  for name in ("lexical_lookup","morphology","pos_features"):result[name]="attempted"
 if "lexical_lattice_including_multiword_forms" in st:
  for name in ("lexical_lookup","morphology","pos_features"):result[name]="completed"
 if "constituent_and_clause_search_started" in st or events.get("constituent_search"):
  for name in ("contextual_sense","constituent_dependency","predicate_arguments","clause_composition"):result[name]="attempted"
 if "typed_clause_representation" in st or "complete_clause_chart_analysis" in st:
  for name in ("contextual_sense","constituent_dependency","predicate_arguments","clause_composition"):result[name]="completed"
 if "target_generation_started" in st:result["target_morphology"]="attempted";result["word_order_agreement"]="attempted"
 if "directional_lexical_transfer_and_target_morphology" in st or "directional_sense_transfer_and_target_agreement" in st:
  result["target_morphology"]="completed"
 if "target_word_order_reconstructed" in st:result["word_order_agreement"]="completed"
 if "candidate_validation_started" in st:result["candidate_validation"]="attempted"
 return result

def transfer_index(path):
 """Independent inventory audit, not a runtime context or generation claim."""
 mappings={};forms=collections.defaultdict(list);lemmas=collections.defaultdict(set)
 for file in ("es-ptBR.tsv","ptBR-es.tsv"):
  for line in (path/file).read_text(encoding="utf-8").splitlines():
   l,src,tl,tgt,sp,tp,ob=line.split("\t")
   mappings[l,src,sp]=(tl,tgt,tp,ob)
 for line in (path/"forms.tsv").read_text(encoding="utf-8").splitlines():
  l,i,p,person,number,gender,tense,surface=line.split("\t")
  forms[l,i,p].append((person,number,gender,tense,surface))
 for e in json.loads((path/"provenance.json").read_text())["sense_evidence"]:
  if "source_lemma" in e:lemmas[e["source_language"],e["source_id"]].add(e["source_lemma"])
 return mappings,forms,lemmas

def enrich_reading(reading,sl,tl,index,attested):
 mappings,forms,lemmas=index
 i,p=reading["identity"],reading["pos"]
 reading["source_lemmas"]=sorted(lemmas.get((sl,i),()))
 reading["attested_surface_lemmas"]=sorted({x[1] for x in attested if x[2]==("verb" if p.startswith("v") else p)})
 m=mappings.get((sl,i,p))
 if m:
  dest,tgt,tp,ob=m;mode="explicit_directional_mapping"
 elif reading["directional_mapping"] is None and (tl,i,p) in forms:
  dest,tgt,tp,ob=tl,i,p,"";mode="shared_closed_class_identity"
 else:
  reading["transfer_inventory_status"]="no_explicit_or_shared_identity"
  return
 reading.update(target_language=dest,target_identity=tgt,target_pos=tp,
                target_lemmas=sorted(lemmas.get((dest,tgt),())),
                transfer_inventory_status=mode,argument_constraint=ob)
 available=forms.get((dest,tgt,tp),[])
 requested=tuple(reading[k] for k in ("person","number","gender","tense"))
 reading["target_form_count"]=len(available)
 reading["same_feature_surface_candidates"]=sorted({f[4] for f in available if all(a=="-" or a==b for a,b in zip(requested,f[:4]))})
 reading["number_tense_compatible_surfaces"]=sorted({f[4] for f in available if all(requested[j]=="-" or requested[j]==f[j] for j in (1,3))})
 # Person and gender can change during transfer; neither inventory list
 # certifies a valid target inflection in sentence context.
 reading["contextual_target_selection"]="not_inferred"

def main():
 p=argparse.ArgumentParser()
 for k in ("results","pack","cache","out"):p.add_argument("--"+k,type=Path,required=True)
 p.add_argument("--commit",required=True)
 p.add_argument("--dataset",choices=("flores","short-tatoeba"),default="flores")
 a=p.parse_args();a.out.mkdir(parents=True,exist_ok=True)
 acquire(a.cache,False)
 rs=load_results(a.results);idx=pack_index(a.pack);transfer=transfer_index(a.pack)
 wanted=collections.defaultdict(set)
 for k,r in rs.items():
  if k[0]==a.dataset:wanted["pt-BR" if k[1]=="pt" else k[1]].update(key(x[2]) for x in tokens(r["source_text"]) if x[3])
 attest=source_attestations(a.cache,wanted)
 summary={}
 for sl,tl in (("es","pt"),("pt","es")):
  group=sorted((k,r) for k,r in rs.items() if k[:3]==(a.dataset,sl,tl))
  assert len(group)==(1012 if a.dataset=="flores" else 1000)
  stages=collections.Counter();reasons=collections.Counter();unknown=collections.Counter();branch=collections.Counter();overlaps=collections.Counter()
  candidates=0;fully_recognized=0
  pipeline_counts={name:collections.Counter() for name in STAGES}
  event_counts=collections.Counter();rows_with_events=collections.Counter()
  lexical_reading_counts=collections.Counter()
  with (a.out/f"{a.dataset}-{sl}-{tl}.jsonl").open("w",encoding="utf-8") as f:
   for k,r in group:
    v=inspect(r,idx,attest,True);v["first_failure_stage"]=stage(v["first_failure"],v["status"])
    v["branch_categories"]=branch_classes(v["runtime_rejected_branches"])
    v["unknown_category_counts"]=dict(collections.Counter(x["category"] for x in v["unknown_words"]))
    # Secondary inventory evidence must not be promoted to a causal
    # parser diagnosis. In particular, unsupported boundaries can
    # hide lexical, syntactic and generation failures downstream.
    v["failure_stage_certainty"]="observed_terminal_checkpoint"
    if v["first_failure"]=="unknown_lexical_form":
     kinds=set(v["unknown_category_counts"])
     v["lexical_inventory_substage"]=("missing_attested_morphology_only" if kinds=={"attested_form_of_mapped_lemma_outside_pack"} else
      "missing_compatible_transfer_inventory_only" if kinds=={"attested_lexical_item_without_loaded_compatible_mapping"} else
      "mixed_or_unresolved_lexical_inventory")
    else:v["lexical_inventory_substage"]="not_inferred"
    v["source_language"]="pt-BR" if sl=="pt" else sl;v["target_language"]="pt-BR" if tl=="pt" else tl
    v["row"]=k[3];v["source_text"]=r["source_text"];v["candidate"]=r["output"]
    v["pipeline"]=pipeline(r,v)
    raw=json.loads(r["diagnostic"])
    v["runtime_pipeline_events"]=raw.get("pipeline_events",{})
    event_counts.update(v["runtime_pipeline_events"]);rows_with_events.update(v["runtime_pipeline_events"].keys())
    for name,state in v["pipeline"].items():pipeline_counts[name][state]+=1
    v["runtime_parse_observed"]=v["pipeline"]["constituent_dependency"]!="not_reached"
    v["downstream_failures_unobserved"]=v["pipeline"]["target_morphology"]=="not_reached" and v["status"]!=0
    for word in v["word_lattice"]:
     for reading in word["readings"]:
      enrich_reading(reading,v["source_language"],v["target_language"],transfer,attest.get((v["source_language"],key(word["surface"])),()))
      lexical_reading_counts["inventory:"+reading["transfer_inventory_status"]]+=1
      if reading.get("target_form_count",0):lexical_reading_counts["target_forms_available"]+=1
      if reading.get("same_feature_surface_candidates"):lexical_reading_counts["same_feature_cell_available"]+=1
      if reading.get("number_tense_compatible_surfaces"):lexical_reading_counts["number_tense_cell_available"]+=1
      lexical_reading_counts["readings"]+=1
      lexical_reading_counts["mapped" if reading["directional_mapping"] is True else "unmapped" if reading["directional_mapping"] is False else "closed_class"]+=1
    candidates+=v["status"]==0;fully_recognized+=not v["unknown_words"]
    stages[v["first_failure_stage"]]+=1;reasons[v["first_failure"]]+=1
    unknown.update(x["category"] for x in v["unknown_words"]);branch.update(v["branch_categories"])
    overlaps.update(v["overlapping_evidence"].keys())
    f.write(json.dumps(v,ensure_ascii=False,sort_keys=True)+"\n")
  summary[f"{sl}-{tl}"]={"rows":len(group),"candidates":candidates,"diagnostic_rows_without_unknown_words":fully_recognized,
    "exclusive_first_stage":dict(stages),"exclusive_first_reason":dict(reasons),"unknown_word_occurrences":dict(unknown),
    "overlapping_sentence_flags":dict(overlaps),"rejected_branch_counts":dict(branch),
    "pipeline_stage_counts":{name:{k:counts[k] for k in ("not_reached","attempted","completed")} for name,counts in pipeline_counts.items()},
    "runtime_events":dict(event_counts),"rows_with_runtime_events":dict(rows_with_events),"lexical_readings":dict(lexical_reading_counts)}
 result={"commit":a.commit,"results_sha256":hashlib.sha256(a.results.read_bytes()).hexdigest(),
   "pack_manifest_sha256":hashlib.sha256((a.pack/"manifest.tsv").read_bytes()).hexdigest(),
   "dataset":a.dataset,"groups":summary,"total_rows":2024 if a.dataset=="flores" else 2000,"quality":"UNREVIEWED",
   "method":"Exclusive actual terminal reason plus independent lexical scan; branch counts are not gold dependency labels. Earlier failure prevents observing downstream parsing/generation; missing syntactic relations are not inferred from a frozen reference. Lexical transfer inventory and target feature-cell availability are secondary observations, not contextual generation results. Integrated search stages share runtime checkpoints and are not independent serial passes."}
 (a.out/"summary.json").write_text(json.dumps(result,ensure_ascii=False,indent=2,sort_keys=True)+"\n")
 print("FLORES_DIAGNOSTICS" if a.dataset=="flores" else "TATOEBA_DIAGNOSTICS",json.dumps(result,ensure_ascii=False,sort_keys=True))
if __name__=="__main__":main()
