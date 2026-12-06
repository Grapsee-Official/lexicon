"""Extract reciprocal, explicitly sense-covered lexical pairs from fixed DBnary dumps.

No enhancement graphs, pivot translations, ranking or sentence text are used.
rdflib is a build-time RDF parser only. The resulting file is data, not code.
"""
import argparse,bz2,collections,hashlib,json,re,tarfile,unicodedata,urllib.request,urllib.error,time
from pathlib import Path

RECORD="https://zenodo.org/records/17686806"
FILES={
 "es":("es_dbnary_all_20250801.tgz","82512db76c5a2fb6cc52ed301c900775","es","spa","por"),
 "pt-BR":("pt_dbnary_all_20250801.tgz","6e759a4df6915491d3c57a884d0cd38b","pt","por","spa"),
}
def norm(s):return unicodedata.normalize("NFC",s).casefold()
def fetch(cache,lang,allow):
 name,md5,*_=FILES[lang]
 path=cache/name
 url=f"{RECORD}/files/{name}?download=1"
 if not path.exists():
  if not allow:raise FileNotFoundError(path)
  # Alternate official Zenodo routes address the same immutable record.
  # Never substitute a different dump or accept unchecked bytes.
  urls=(url,f"https://zenodo.org/api/records/17686806/files/{name}/content",f"{RECORD}/files/{name}")
  failures=[]
  for attempt in range(6):
   candidate=urls[attempt%len(urls)]
   try:
    request=urllib.request.Request(candidate,headers={"User-Agent":"Lexora-reproducible-resource-builder/1.0","Accept":"application/octet-stream"})
    with urllib.request.urlopen(request,timeout=120) as response:data=response.read(80_000_001)
   except (urllib.error.URLError,TimeoutError,ConnectionError) as exc:
    failures.append(f"{candidate}: {exc}")
    print(f"DBNARY_FETCH_RETRY {lang} {attempt+1}: {exc}",flush=True)
    time.sleep(min(2**attempt,16))
    continue
   if len(data)>80_000_000:raise ValueError("archive limit")
   if hashlib.md5(data).hexdigest()!=md5:
    failures.append(f"{candidate}: checksum mismatch")
    continue
   temporary=path.with_suffix(path.suffix+".part")
   temporary.write_bytes(data);temporary.replace(path)
   break
  else:raise RuntimeError("pinned DBnary archive unavailable: "+"; ".join(failures))
 data=path.read_bytes()
 if hashlib.md5(data).hexdigest()!=md5:raise ValueError("published archive checksum mismatch")
 return path,{"id":"dbnary-"+lang,"url":url,"record":RECORD,"revision":"20250801","published_md5":md5,"sha256":hashlib.sha256(data).hexdigest(),"bytes":len(data),"license":"Zenodo CC BY 4.0 metadata; Wiktionary contributors' CC BY-SA terms retained in adaptation"}

def publisher_core(cache,lang,allow,lock=None):
 """Acquire the publisher's original dated core file, not a moving dump.
 An unlocked acquisition is a probe only. A later lock is required for
 normal reproducible use; a published tarball checksum is NOT a core hash.
 """
 _,_,two,_,_=FILES[lang]
 name=f"{two}_dbnary_ontolex_20250801.ttl.bz2"
 path=cache/name
 url=f"https://kaiko.getalp.org/static/ontolex/{two}/{name}"
 if not path.exists():
  if not allow:raise FileNotFoundError(path)
  request=urllib.request.Request(url,headers={"User-Agent":"Lexora-reproducible-resource-builder/1.0","Accept":"application/octet-stream"})
  with urllib.request.urlopen(request,timeout=90) as response:data=response.read(80_000_001)
  if len(data)>80_000_000:raise ValueError("core file limit")
  temporary=path.with_suffix(path.suffix+".part")
  temporary.write_bytes(data);temporary.replace(path)
 data=path.read_bytes()
 sha=hashlib.sha256(data).hexdigest()
 if lock is not None and lock[lang]["sha256"]!=sha:raise ValueError("publisher core checksum mismatch")
 with bz2.BZ2File(path) as source:plain=source.read(500_000_001)
 if len(plain)>500_000_000:raise ValueError("uncompressed core limit")
 plain_sha=hashlib.sha256(plain).hexdigest()
 if lock is not None and lock[lang]["uncompressed_sha256"]!=plain_sha:raise ValueError("publisher core uncompressed checksum mismatch")
 from rdflib import Graph
 graph=Graph();graph.parse(data=plain,format="turtle")
 return graph,{"id":"dbnary-"+lang,"url":url,"revision":"20250801","record":RECORD,
  "core_member":name,"sha256":sha,"uncompressed_sha256":plain_sha,"bytes":len(data),
  "verification":"locked_publisher_core" if lock is not None else "publisher_core_probe_not_archive_equivalence",
  "license":"DBnary dated publisher core; Wiktionary contributors CC BY-SA adaptation; production clearance pending"}

def core_graph(path,lang):
 from rdflib import Graph
 _,_,two,three,_=FILES[lang]
 with tarfile.open(path,"r:gz") as archive:
  names={f"{code}_dbnary_ontolex{suffix}.ttl{comp}" for code in (two,three) for suffix in ("","_20250801") for comp in ("",".bz2")}
  members=[m for m in archive.getmembers() if m.isfile() and Path(m.name).name in names]
  if len(members)!=1:raise ValueError(f"expected exactly one core ontolex member; got {len(members)}; members: {[m.name for m in archive.getmembers()][:30]}")
  with archive.extractfile(members[0]) as raw:
   source=bz2.BZ2File(raw) if members[0].name.endswith(".bz2") else raw
   with source:
    data=source.read(500_000_001)
   if len(data)>500_000_000:raise ValueError("uncompressed core limit")
  graph=Graph()
  graph.parse(data=data,format="turtle")
 return graph,members[0].name

def covered_target(senses,entry_words,sense_words):
 """A single target must cover every explicitly recorded source sense.
 Entry-level links alone cannot establish coverage for polysemous entries.
 Competing translations (including multiword forms) always veto selection.
 """
 if not senses:return None
 if len(senses)==1:
  words=set(entry_words)|set(sense_words.get(next(iter(senses)),set()))
  return next(iter(words)) if len(words)==1 else None
 words=set(entry_words)
 for sense in senses:
  observed=sense_words.get(sense,set())
  if len(observed)!=1:return None
  words.update(observed)
 return next(iter(words)) if len(words)==1 else None

def explicit_sense_numbers(value,available):
 """Literal DBnary senseNumber values only. No fuzzy gloss matching.
 A range is valid only for a complete sequence of integer-numbered
 senses actually present in that one lexical entry."""
 value=value.strip()
 if re.fullmatch(r"[0-9]+(?:\.[0-9]+)*(?:\s*,\s*[0-9]+(?:\.[0-9]+)*)*",value):
  selected={x.strip() for x in value.split(",")}
 elif re.fullmatch(r"[0-9]+\s*[-–]\s*[0-9]+",value):
  lo,hi=map(int,re.split(r"\s*[-–]\s*",value))
  if not 1<=lo<=hi<=1000:return set()
  selected={str(n) for n in range(lo,hi+1)}
 else:return set()
 return selected if selected<=available else set()

def lexical_entries(graph,lang):
 from rdflib import Namespace,URIRef,Literal
 from rdflib.namespace import RDF
 d=Namespace("http://kaiko.getalp.org/dbnary#")
 o=Namespace("http://www.w3.org/ns/lemon/ontolex#")
 lime=Namespace("http://www.w3.org/ns/lemon/lime#")
 _,_,two,three,target=FILES[lang]
 target_two="pt" if target=="por" else "es"
 li=[Namespace(f"http://www.lexinfo.net/ontology/{v}/lexinfo#") for v in ("2.0","3.0")]
 entries=collections.defaultdict(set);by_entry={}
 for lexinfo in li:
  for pos,name in (("n","noun"),("a","adjective"),("v","verb")):
   for entry in graph.subjects(lexinfo.partOfSpeech,lexinfo[name]):
    if not isinstance(entry,URIRef):continue
    langs={str(x) for x in graph.objects(entry,lime.language)}
    if langs and not langs<={two,three}:continue
    reps={norm(str(rep)) for form in graph.objects(entry,o.canonicalForm) for rep in graph.objects(form,o.writtenRep)
          if isinstance(rep,Literal) and (rep.language in (two,three) or (rep.language is None and langs))}
    if len(reps)!=1:continue
    lemma=next(iter(reps))
    if not lemma.isalpha():continue
    key=(lemma,pos)
    entries[key].add(entry);by_entry[entry]=key
 sense_owners=collections.defaultdict(set)
 for entry in by_entry:
  for sense in graph.objects(entry,o.sense):sense_owners[sense].add(entry)
 translations=collections.defaultdict(set)
 sense_translations=collections.defaultdict(set)
 sense_links=collections.defaultdict(set)
 gloss_stats=collections.Counter()
 numbered=collections.defaultdict(lambda:collections.defaultdict(set))
 for sense,owners in sense_owners.items():
  if len(owners)!=1:continue
  entry=next(iter(owners))
  numbers={str(n).strip() for n in graph.objects(sense,d.senseNumber) if isinstance(n,Literal)}
  if len(numbers)==1:numbered[entry][next(iter(numbers))].add(sense)
 target_ids={URIRef(f"http://lexvo.org/id/iso639-3/{target}"),URIRef(f"https://lexvo.org/id/iso639-3/{target}")}
 resources=set()
 for ident in target_ids:resources.update(graph.subjects(d.targetLanguage,ident))
 for tr in graph.subjects(RDF.type,d.Translation):
  codes={str(x) for x in graph.objects(tr,d.targetLanguageCode)}
  if target in codes or target_two in codes:resources.add(tr)
 for tr in resources:
  words={norm(str(x)) for x in graph.objects(tr,d.writtenForm) if isinstance(x,Literal) and x.language in (None,target_two,target)}
  # Retain even non-single-token values as ambiguity evidence.
  linked=set(graph.objects(tr,d.isTranslationOf))
  for entry in linked:
   if entry in by_entry:
    translations[entry].update(words)
    # The ontology explicitly defines senseNumber on lexical senses and
    # on numbered translation glosses. Match only literal numbers within
    # the SAME entry; never infer sense from text, rank or similarity.
    # https://kaiko.getalp.org/static/datamodel/2.1.1/index-en.html
    labels={str(n).strip() for g in graph.objects(tr,d.gloss) for n in graph.objects(g,d.senseNumber) if isinstance(n,Literal)}
    if not labels:continue
    gloss_stats["numbered_entry_translations"]+=1
    if len(labels)!=1:
     gloss_stats["conflicting_gloss_numbers"]+=1;continue
    label=next(iter(labels));available=numbered[entry]
    selected=explicit_sense_numbers(label,set(available))
    if not selected or any(len(available[n])!=1 for n in selected):
     gloss_stats["unresolved_gloss_numbers"]+=1;continue
    senses={next(iter(available[n])) for n in selected}
    explicit={x for x in linked if x in sense_owners}
    if explicit and explicit!=senses:
     gloss_stats["conflicting_explicit_sense_link"]+=1;continue
    for n in sorted(selected):
     sense=next(iter(available[n]))
     sense_translations[sense].update(words)
     for word in words:sense_links[entry].add((str(sense) if isinstance(sense,URIRef) else "anonymous-sense",n,word,"explicit_numbered_gloss"))
    gloss_stats["resolved_numbered_glosses"]+=1
   elif entry in sense_owners:sense_translations[entry].update(words)
 # Keep direct lexical relation sets for corroboration. An entry-level
 # relation is never itself proof of complete source-sense coverage.
 relations={}
 for key,ids in entries.items():
  words=collections.defaultdict(set)
  for entry in ids:
   for word in translations.get(entry,set()):words[word].add(str(entry))
   for sense in graph.objects(entry,o.sense):
    if sense_owners[sense]!={entry}:continue
    for word in sense_translations.get(sense,set()):words[word].add(str(entry))
  single={word:sorted(owners) for word,owners in sorted(words.items()) if word.isalpha()}
  if single:relations[key]=single
 result={};counts=collections.Counter()
 for key,ids in sorted(entries.items()):
  # Homographic lexical entries may be admitted only when every
  # separately documented entry AND every sense selects one identical
  # target. The original single-entry checks remain unchanged.
  plans=[];all_senses=set();links=set();rejection=None
  for entry in sorted(ids,key=str):
   senses=set(graph.objects(entry,o.sense))
   if any(len(sense_owners[sense])!=1 for sense in senses):
    rejection="shared_sense_node";break
   target_word=covered_target(senses,translations.get(entry,set()),sense_translations)
   if target_word is None:
    rejection="missing_or_conflicting_sense_coverage";break
   if not target_word.isalpha():rejection="non_single_word_target";break
   plans.append(target_word);all_senses.update(senses);links.update(sense_links[entry])
  if rejection or len(set(plans))!=1:
   counts[rejection or "competing_entry_targets"]+=1
   if len(ids)>1:counts["multiple_entries_withheld"]+=1
   continue
  owners=sorted(map(str,ids));target_word=plans[0]
  result[key]=(target_word,owners[0],sorted(str(sense) if isinstance(sense,URIRef) else "anonymous-sense" for sense in all_senses),owners,sorted(links))
  if len(ids)>1:counts["all_entries_agree"]+=1
  if len(ids)==1 and len(all_senses)==1:counts["single_sense"]+=1
  elif len(all_senses)>1:counts["all_senses_agree"]+=1
 return result,{"entry_keys":len(entries),"entries_with_target":len(translations),"senses_with_target":len(sense_translations),"single_entry_single_sense_unique_direct":counts["single_sense"],"complete_multi_sense_unique_direct":counts["all_senses_agree"],"complete_multiple_entries_unique_direct":counts["all_entries_agree"],"numbered_gloss_evidence":dict(gloss_stats),"selection":dict(counts)},relations

def selftest():
 from rdflib import Graph,Namespace,URIRef,Literal
 from rdflib.namespace import RDF
 d=Namespace("http://kaiko.getalp.org/dbnary#")
 o=Namespace("http://www.w3.org/ns/lemon/ontolex#")
 li=Namespace("http://www.lexinfo.net/ontology/2.0/lexinfo#")
 ex=Namespace("https://example.invalid/fixture/")
 g=Graph()
 def entry(name,word):
  e=ex[name];form=ex[name+"form"]
  g.add((e,li.partOfSpeech,li.noun));g.add((e,o.canonicalForm,form))
  g.add((form,o.writtenRep,Literal(word,lang="es")))
  return e
 def sense(e,name):
  s=ex[name];g.add((e,o.sense,s));return s
 def translation(node,name,word):
  t=ex[name];g.add((t,RDF.type,d.Translation));g.add((t,d.targetLanguageCode,Literal("por")))
  g.add((t,d.isTranslationOf,node));g.add((t,d.writtenForm,Literal(word,lang="pt")))
 e=entry("e","nube");s=sense(e,"s")
 translation(s,"t","nuvem")
 assert lexical_entries(g,"es")[0][("nube","n")][0]=="nuvem"
 s2=sense(e,"s2")
 assert ("nube","n") not in lexical_entries(g,"es")[0]
 translation(s2,"t2","nuvem")
 assert lexical_entries(g,"es")[0][("nube","n")][2]==sorted([str(s),str(s2)])
 translation(s2,"t3","neblina")
 assert ("nube","n") not in lexical_entries(g,"es")[0]
 assert set(lexical_entries(g,"es")[2][("nube","n")])=={"nuvem","neblina"}
 assert covered_target({"a"},{"x"},{"a":{"x"}})=="x"
 assert covered_target({"a"},{"x"},{"a":{"y"}}) is None
 assert covered_target({"a","b"},{"x"},{}) is None
 assert covered_target({"a","b"},{"x"},{"a":{"x"},"b":{"x","y"}}) is None
 assert covered_target({"a","b"},{"x"},{"a":{"x"},"b":{"x"}})=="x"
 # Numbered gloss evidence must resolve exactly within the source
 # entry. Text similarity, unknown numbers and competing alternatives
 # never license a source sense.
 g2=Graph()
 old=g;g=g2
 e=entry("numbered","casa");a=sense(e,"numbered1");b=sense(e,"numbered2")
 g.add((a,d.senseNumber,Literal("1")));g.add((b,d.senseNumber,Literal("2")))
 translation(e,"nt","casa");gloss=ex["gloss"]
 g.add((ex["nt"],d.gloss,gloss));g.add((gloss,d.senseNumber,Literal("1")))
 assert ("casa","n") not in lexical_entries(g,"es")[0]
 translation(e,"nt2","casa");gloss2=ex["gloss2"]
 g.add((ex["nt2"],d.gloss,gloss2));g.add((gloss2,d.senseNumber,Literal("2")))
 assert lexical_entries(g,"es")[0][("casa","n")][0]=="casa"
 e2=entry("numbered_other","casa");s3=sense(e2,"third_entry_sense")
 translation(s3,"other_translation","casa")
 assert len(lexical_entries(g,"es")[0][("casa","n")][3])==2
 translation(s3,"other_conflict","lar")
 assert ("casa","n") not in lexical_entries(g,"es")[0]
 assert explicit_sense_numbers("1, 2",{"1","2"})=={"1","2"}
 assert explicit_sense_numbers("1–3",{"1","2","3"})=={"1","2","3"}
 assert not explicit_sense_numbers("1–3",{"1","3"})
 assert not explicit_sense_numbers("first sense",{"1"})
 print("DBNARY_SENSE_REGRESSION PASS")

def main():
 selftest()
 p=argparse.ArgumentParser()
 p.add_argument("--cache",type=Path,required=True);p.add_argument("--out",type=Path,required=True);p.add_argument("--download",action="store_true");p.add_argument("--baseline",type=Path)
 p.add_argument("--publisher-core-probe",action="store_true")
 p.add_argument("--publisher-core-lock",type=Path)
 args=p.parse_args();args.cache.mkdir(parents=True,exist_ok=True)
 if args.publisher_core_probe and args.publisher_core_lock:p.error("choose a probe or locked publisher core")
 if (args.publisher_core_probe or args.publisher_core_lock) and not args.baseline:p.error("publisher core requires archived extraction comparison")
 lock=json.loads(args.publisher_core_lock.read_text(encoding="utf-8")) if args.publisher_core_lock else None
 if lock is not None:
  if set(lock)!=set(FILES):raise ValueError("publisher core lock languages")
  for l in FILES:
   if not all(re.fullmatch(r"[0-9a-f]{64}",lock[l][k]) for k in ("sha256","uncompressed_sha256")):raise ValueError("publisher core lock hashes")
 sources=[];lex={};stats={};relations={}
 for lang in FILES:
  if args.publisher_core_probe or lock is not None:
   graph,source=publisher_core(args.cache,lang,args.download,lock)
  else:
   path,source=fetch(args.cache,lang,args.download)
   graph,member=core_graph(path,lang)
   source["core_member"]=member
  sources.append(source)
  lex[lang],stats[lang],relations[lang]=lexical_entries(graph,lang)
  del graph
 pairs=[]
 for (es,pos),(pt,es_entry,es_senses,es_entries,es_links) in sorted(lex["es"].items()):
  reverse=lex["pt-BR"].get((pt,pos))
  if reverse and reverse[0]==es:
   pairs.append({"es":es,"pt-BR":pt,"pos":pos,"es_entry":es_entry,"pt_entry":reverse[1],"es_senses":es_senses,"pt_senses":reverse[2]})
 if not lex["es"] or not lex["pt-BR"]:raise RuntimeError(f"no direct entries extracted: {stats}")
 # Keep independently attested one-way relations as evidence for
 # selecting among already eligible complete-sense WordNet targets.
 # These records alone never create a translation mapping.
 directional=[]
 for sl,tl in (("es","pt-BR"),("pt-BR","es")):
  for (lemma,pos),(target,entry,senses,entries,links) in sorted(lex[sl].items()):
   record={"source_language":sl,"target_language":tl,"source_lemma":lemma,"target_lemma":target,"pos":pos,"source_entry":entry,"source_senses":senses}
   if len(entries)>1:record["source_entries"]=entries
   if links:record["numbered_gloss_witnesses"]=[list(x) for x in links]
   directional.append(record)
 relation_records=[]
 for sl,tl in (("es","pt-BR"),("pt-BR","es")):
  for (lemma,pos),targets in sorted(relations[sl].items()):
   relation_records.append({"source_language":sl,"target_language":tl,"source_lemma":lemma,"pos":pos,"targets":targets})
 out={"schema":1,"sources":sources,"stats":stats,"pairs":pairs,"directional":directional,"relations":relation_records,"method":"core direct translation; complete unique directional records, reciprocal standalone subset, and explicit relation sets for independent sense-set corroboration; no enhancement graph or inference"}
 if args.baseline:
  incoming=json.loads(args.baseline.read_text(encoding="utf-8"))
  def key(x):return x["source_language"],x["source_lemma"],x["pos"]
  current={key(x):x for x in directional};prior={key(x):x for x in incoming["directional"]}
  # An extraction change may never silently replace a previously
  # accepted direct relation. If the same pinned data now contradicts
  # an earlier record, stop with an explicit integrity failure.
  for k,record in sorted(prior.items()):
   new=current.get(k)
   if not new or new["target_lemma"]!=record["target_lemma"] or new["source_senses"]!=record["source_senses"]:
    raise ValueError(f"incoming lexical evidence changed: {k}")
  if args.publisher_core_probe or lock is not None:
   # Prove continuity of the independently archived relation inventory,
   # not just the subset of globally unique directional mappings.
   current_rel={key(x):x["targets"] for x in relation_records}
   for record in incoming["relations"]:
    k=key(record);observed=current_rel.get(k,{})
    for target,owners in record["targets"].items():
     if not set(owners)<=set(observed.get(target,[])):
      raise ValueError(f"publisher core does not preserve archived relation: {k}/{target}")
   for record in incoming["pairs"]:
    es=lex["es"].get((record["es"],record["pos"]))
    pt=lex["pt-BR"].get((record["pt-BR"],record["pos"]))
    if not es or not pt or es[0]!=record["pt-BR"] or pt[0]!=record["es"]:
     raise ValueError("publisher core does not preserve archived reciprocal pair")
   print("DBNARY_PUBLISHER_CORE_HASHES",json.dumps({l:{k:sources[i][k] for k in ("sha256","uncompressed_sha256")} for i,l in enumerate(FILES)},sort_keys=True))
  additions=[x for x in directional if key(x) not in prior]
  out["directional"]=sorted([*incoming["directional"],*additions],key=key)
  # Preserve the earlier reciprocal subset and relation inventory
  # exactly, so added direction-specific evidence cannot reassign an
  # unrelated established reciprocal identity.
  out["pairs"]=incoming["pairs"];out["relations"]=incoming["relations"]
  out["incoming_preserved"]={"sha256":hashlib.sha256(args.baseline.read_bytes()).hexdigest(),"directional_records":len(prior),"new_directional_records":len(additions),"new_records_by_direction":dict(collections.Counter(x["source_language"]+"/"+x["pos"] for x in additions))}
  print("DBNARY_ADDITIVE",json.dumps(out["incoming_preserved"],sort_keys=True))
  out["method"]+="; additive explicit numbered-gloss and all-entry complete sense coverage; no fuzzy or probabilistic disambiguation"
 args.out.parent.mkdir(parents=True,exist_ok=True)
 args.out.write_text(json.dumps(out,ensure_ascii=False,sort_keys=True,indent=2)+"\n",encoding="utf-8")
 print("DBNARY_DIRECT",json.dumps({"stats":stats,"reciprocal_pairs":len(pairs),"directional_records":len(directional),"relation_records":len(relation_records),"relation_edges":sum(len(x["targets"]) for x in relation_records),"by_pos":dict(collections.Counter(p["pos"] for p in pairs))},sort_keys=True))
if __name__=="__main__":main()
