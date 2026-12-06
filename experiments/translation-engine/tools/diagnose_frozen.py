"""Read-only per-row diagnosis of frozen failures, before and after.
Uses the original evaluation result CSVs and the compiled packs, and searches
only pinned, checksum-verified source data. No reference text is used to
select resources or edit rules. Source attestations are evidence, not
gold-standard linguistic labels. Several secondary blockers can coexist.
"""
import argparse,collections,csv,hashlib,json,unicodedata
from pathlib import Path
from compile_iberian import acquire
C=collections.Counter
def key(s):return unicodedata.normalize("NFC",s).casefold()
def tokens(s):
 out=[];i=0
 while i<len(s):
  b=i;c=s[i];i+=1
  if c.isalpha():
   while i<len(s) and (s[i].isalpha() or unicodedata.category(s[i]).startswith("M")):i+=1
   out.append((b,i,s[b:i],True))
  elif not c.isspace():out.append((b,i,c,False))
 return out
def load_results(path):
 with path.open(encoding="utf-8-sig",newline="") as f:
  rows=list(csv.DictReader(f))
 assert len(rows)==4024
 data={(r["dataset"],r["source"],r["target"],int(r["row"])):r for r in rows}
 assert len(data)==4024
 return data
def pack_index(path):
 idx=collections.defaultdict(list);mapped=set();lemma_mapped=collections.defaultdict(set)
 for file in ("es-ptBR.tsv","ptBR-es.tsv"):
  for line in (path/file).read_text(encoding="utf-8").splitlines():
   l,src,tl,tgt,sp,tp,ob=line.split("\t");mapped.add((l,src,sp))
 mapped_by_id=collections.defaultdict(set)
 for l,i,p in mapped:mapped_by_id[l,i].add(p)
 provenance=json.loads((path/"provenance.json").read_text())
 for e in provenance["sense_evidence"]:
  if "source_lemma" not in e:continue
  l=e["source_language"];sense=e["source_id"]
  for p in mapped_by_id.get((l,sense),()):
   coarse="verb" if p.startswith("v") else p
   lemma_mapped[l,key(e["source_lemma"])].add(coarse)
 # Mirror the runtime's separate analysis and generation indices.
 generation_only=set()
 if (path/"generation-only-identities.tsv").exists():
  generation_only={tuple(row.split("\t")) for row in (path/"generation-only-identities.tsv").read_text(encoding="utf-8").splitlines()}
 rows=(path/"forms.tsv").read_text(encoding="utf-8").splitlines()
 if (path/"analysis-only-forms.tsv").exists():
  rows.extend("\t".join(row.split("\t")[:8]) for row in (path/"analysis-only-forms.tsv").read_text(encoding="utf-8").splitlines())
 # Full multiword exact span recognition only across whitespace.
 for line in rows:
  l,sense,pos,p,n,g,t,surface=line.split("\t")
  if (l,sense) in generation_only:continue
  words=tuple(key(w) for w in surface.split())
  idx[l,words[0]].append((words,sense,pos,p,n,g,t))
 return idx,mapped,lemma_mapped
def source_attestations(cache,wanted):
 # Source data has already been verified by acquire(). Do not load any
 # executable resources, and never write attestations back into the pack.
 found=collections.defaultdict(set)
 for lang,source,kind in (
  ("es","spa","unimorph"),("es","spa-historical","unimorph"),
  ("pt-BR","por","unimorph"),("pt-BR","portilex-verbs","verb"),
  ("pt-BR","portilex-aux","verb"),("pt-BR","portilex-nouns","noun"),("pt-BR","portilex-adjectives","adj"),
  ("es","wn-es","wordnet"),("pt-BR","wn-pt","wordnet")):
  for line in (cache/source).open(encoding="utf-8"):
   if line.startswith("#"):continue
   r=line.rstrip("\r\n").split("\t")
   if len(r)!=3:continue
   if kind=="unimorph":
    lemma,surface,features=r;tags=set(features.split(";"))
    pos="verb" if ("V" in tags or any(x.startswith("V.") for x in tags)) else "noun" if "N" in tags else "adj" if "ADJ" in tags else "other"
   elif kind=="wordnet":
    syn,tag,surface=r
    if tag not in ("lemma","spa:lemma","por:lemma"):continue
    lemma=surface.replace("_"," ");surface=lemma;features=syn
    pos={"v":"verb","n":"noun","a":"adj","s":"adj"}.get(syn[-1:],"other")
   else:surface,lemma,features=r;pos=kind
   k=key(surface)
   if k in wanted[lang]:found[lang,k].add((source,key(lemma),pos,features))
 return found
def inspect(row,index,source,include_readings=False):
 idx,mapped,lemma_mapped=index
 l="pt-BR" if row["source"]=="pt" else row["source"]
 ts=tokens(row["source_text"]);flags=C();unknown=[];recognized=set();start_readings=collections.defaultdict(list)
 for i,(b,e,s,word) in enumerate(ts):
  if not word:continue
  for words,sense,pos,p,n,g,t in idx.get((l,key(s)),[]):
   if i+len(words)>len(ts):continue
   seg=ts[i:i+len(words)]
   if not all(x[3] for x in seg) or tuple(key(x[2]) for x in seg)!=words:continue
   start_readings[i].append((sense,pos,p,n,g,t))
   recognized.update(range(i,i+len(words)))
   if pos in ("noun","adj","vt","vi","vp","vc","vcl") and (l,sense,pos) not in mapped:
    flags["unmapped_runtime_lexical_reading"]+=1
 for i,(b,e,s,word) in enumerate(ts):
  if not word:
   if s==",":flags["comma"]+=1
   elif s in ".?!¿¡":
    if 0<i<len(ts)-1:flags["internal_sentence_punctuation"]+=1
   elif s.isdigit():flags["numeric_character"]+=1
   elif s in "'’-‐‑":flags["apostrophe_or_hyphen"]+=1
   elif s in "()[]{}":flags["bracket"]+=1
   elif s in "«»\"“”‘’":flags["quotation_mark"]+=1
   elif s in ":;":flags["colon_or_semicolon"]+=1
   else:flags["other_nonlexical_character"]+=1
   continue
  readings=start_readings.get(i,[])
  if len(readings)>1:flags["multiple_runtime_readings"]+=1
  for p,name in (("pron","pronoun_reading"),("clitic","clitic_reading"),("neg","negation_reading"),("conj","conjunction_reading")):
   if any(x[1]==p for x in readings):flags[name]+=1
  if i in recognized:continue
  att=sorted(source.get((l,key(s)),()))
  # "Missing inflection/variant" requires the observed surface to have a
  # pinned analysis whose lemma and POS have a compiled directional mapping.
  compatible=[x for x in att if x[2] in lemma_mapped.get((l,x[1]),set())]
  if compatible:kind="attested_form_of_mapped_lemma_outside_pack"
  elif att:kind="attested_lexical_item_without_loaded_compatible_mapping"
  else:kind="surface_absent_from_inspected_sources"
  flags[kind]+=1
  for pos in {x[2] for x in att}:
   flags["unknown_with_source_"+pos+"_reading"]+=1
  unknown.append({"surface":s,"start_codepoint":b,"end_codepoint":e,"category":kind,"attestations":[{"source":a,"lemma":m,"pos":p,"features":f} for a,m,p,f in att]})
 if not any(x[1] in ("vt","vi","vp","vc","vcl","aux") and x[-1] not in ("infinitive","gerund") for v in start_readings.values() for x in v):flags["no_loaded_finite_predicate_reading"]+=1
 d=json.loads(row["diagnostic"])
 result={"first_failure":row["reason"],"status":int(row["status"]),"runtime_parse_count":d["parse_count"],"runtime_unknown_token_indices":d["unknown_token_indices"],"runtime_stages":d["stages"],"runtime_rejected_branches":d.get("rejected_branches"),"overlapping_evidence":dict(flags),"unknown_words":unknown}
 if include_readings:
  result["word_lattice"]=[{"surface":s,"start_codepoint":b,"end_codepoint":e,"lexical":word,
   "covered_by_loaded_form":i in recognized,
   "readings":[{"identity":sense,"pos":pos,"person":p,"number":n,"gender":g,"tense":t,
                "directional_mapping":(l,sense,pos) in mapped if pos in ("noun","adj","vt","vi","vp","vc","vcl","place","person_name") else None}
               for sense,pos,p,n,g,t in sorted(start_readings.get(i,[]))]}
   for i,(b,e,s,word) in enumerate(ts)]
 return result
def main():
 p=argparse.ArgumentParser()
 for k in ("before","before-replay","after","before-pack","after-pack","cache","out"):p.add_argument("--"+k,type=Path,required=True)
 a=p.parse_args();a.out.mkdir(parents=True,exist_ok=True)
 assert hashlib.sha256(a.before.read_bytes()).hexdigest()=="df2f91c6003d68e9378cf5da996fb071efab49c14386392ceaf91358adfed700","baseline CSV changed"
 assert hashlib.sha256((a.before_pack/"forms.tsv").read_bytes()).hexdigest()=="59b82fbac97c32ee38ae1a8c97396588b27ca24098a76db6e44ef49530e4d5a0","baseline forms changed"
 before=load_results(a.before);after=load_results(a.after);replay=load_results(a.before_replay)
 assert before.keys()==after.keys()==replay.keys()
 for k,b in before.items():
  assert all(b[field]==replay[k][field] for field in ("source_text","reference","output","status","reason")),("baseline replay diverged",k)
 wanted=collections.defaultdict(set)
 for k,r in before.items():
  assert r["source_text"]==after[k]["source_text"] and r["reference"]==after[k]["reference"]
  lang="pt-BR" if r["source"]=="pt" else r["source"]
  wanted[lang].update(key(x[2]) for x in tokens(r["source_text"]) if x[3])
 acquire(a.cache,False);attest=source_attestations(a.cache,wanted)
 indices=[pack_index(a.before_pack),pack_index(a.after_pack)]
 summary=collections.defaultdict(lambda:{"before_first_failure":C(),"after_first_failure":C(),"before_overlapping_sentence_counts":C(),"after_overlapping_sentence_counts":C(),"before_rejected_branch_counts":C(),"after_rejected_branch_counts":C(),"transitions":C()})
 newly=[]
 with (a.out/"abstention-diagnosis.jsonl").open("w",encoding="utf-8") as out:
  for k,b in sorted(before.items()):
   x=after[k];g=summary[k[0]+"/"+k[1]+"-"+k[2]]
   old,new=inspect(replay[k],indices[0],attest),inspect(x,indices[1],attest)
   for name,v in (("before",old),("after",new)):
    if v["status"]!=0:
     g[name+"_first_failure"][v["first_failure"]]+=1
     g[name+"_overlapping_sentence_counts"].update(v["overlapping_evidence"].keys())
   for label,v in (("before",old),("after",new)):
    if v["status"]!=0 and v["runtime_rejected_branches"]:g[label+"_rejected_branch_counts"].update(v["runtime_rejected_branches"])
   g["transitions"][f'{old["status"]}->{new["status"]}']+=1
   # Exactly one record per prior or current noncandidate, not an
   # exclusion or a substitute for the original 4,024-result CSV.
   if old["status"]!=0 or new["status"]!=0:
    out.write(json.dumps({"dataset":k[0],"source_language":k[1],"target_language":k[2],"row":k[3],"source_text":b["source_text"],"before":old,"after":new},ensure_ascii=False,sort_keys=True)+"\n")
   if old["status"]!=0 and new["status"]==0:
    newly.append({"id":f"{k[0]}-{k[1]}-{k[2]}-{k[3]}","source_language":k[1],"target_language":k[2],"source":b["source_text"],"candidate":x["output"],"reference":b["reference"],"meaning_1_to_5":"","grammar_1_to_5":"","naturalness_1_to_5":"","lexical_accuracy_1_to_5":"","omission":"","insertion":"","critical_semantic_error":"","reviewer_id":"","notes":""})
 assert sum(sum(v["before_first_failure"].values()) for v in summary.values())==3997
 result={"before_commit":"f7a6cb7d4f5dcbdc9aba3226c7668c3f0dbb2f2f","total_rows":4024,"baseline_abstentions":3997,"baseline_replay_exact_status_output_reason_rows":4024,"groups":summary,"newly_emitted":len(newly),"human_review":"PENDING","methodology":"First-failure counts are exclusive. Secondary token and source attestation flags overlap; absent surface is not proof of a nonexistent word. Original historical diagnostics lacked per-branch counters. An instrumented replay with the unchanged baseline resource pack has identical output, status and terminal reason for all 4024 rows. Before/after counters count rejected candidate search branches, not unique sentences or gold-standard error labels. No references used for rule selection. Corpus comparison verifies exact source and reference equality for all rows."}
 (a.out/"diagnosis-summary.json").write_text(json.dumps(result,ensure_ascii=False,indent=2,sort_keys=True)+"\n")
 for name in ("new-candidate-reviewer-A.csv","new-candidate-reviewer-B.csv"):
  if newly:
   with (a.out/name).open("w",encoding="utf-8-sig",newline="") as f:
    w=csv.DictWriter(f,fieldnames=list(newly[0]));w.writeheader();w.writerows(newly)
 print("ABSTENTION_AUDIT",json.dumps({"groups":summary,"newly_emitted":len(newly)},ensure_ascii=False,sort_keys=True))
if __name__=="__main__":main()
