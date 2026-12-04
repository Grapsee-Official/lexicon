"""Extract reciprocal, explicitly sense-covered lexical pairs from fixed DBnary dumps.

No enhancement graphs, pivot translations, ranking or sentence text are used.
rdflib is a build-time RDF parser only. The resulting file is data, not code.
"""
import argparse,bz2,collections,hashlib,json,tarfile,unicodedata,urllib.request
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
  with urllib.request.urlopen(url,timeout=120) as response:data=response.read(80_000_001)
  if len(data)>80_000_000:raise ValueError("archive limit")
  if hashlib.md5(data).hexdigest()!=md5:raise ValueError("published archive checksum mismatch")
  path.write_bytes(data)
 data=path.read_bytes()
 if hashlib.md5(data).hexdigest()!=md5:raise ValueError("published archive checksum mismatch")
 return path,{"id":"dbnary-"+lang,"url":url,"record":RECORD,"revision":"20250801","published_md5":md5,"sha256":hashlib.sha256(data).hexdigest(),"bytes":len(data),"license":"Zenodo CC BY 4.0 metadata; Wiktionary contributors' CC BY-SA terms retained in adaptation"}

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
 target_ids={URIRef(f"http://lexvo.org/id/iso639-3/{target}"),URIRef(f"https://lexvo.org/id/iso639-3/{target}")}
 resources=set()
 for ident in target_ids:resources.update(graph.subjects(d.targetLanguage,ident))
 for tr in graph.subjects(RDF.type,d.Translation):
  codes={str(x) for x in graph.objects(tr,d.targetLanguageCode)}
  if target in codes or target_two in codes:resources.add(tr)
 for tr in resources:
  words={norm(str(x)) for x in graph.objects(tr,d.writtenForm) if isinstance(x,Literal) and x.language in (None,target_two,target)}
  # Retain even non-single-token values as ambiguity evidence.
  for entry in graph.objects(tr,d.isTranslationOf):
   if entry in by_entry:translations[entry].update(words)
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
 for key,ids in entries.items():
  if len(ids)!=1:counts["multiple_entries"]+=1;continue
  entry=next(iter(ids))
  senses=set(graph.objects(entry,o.sense))
  if any(len(sense_owners[sense])!=1 for sense in senses):
   counts["shared_sense_node"]+=1;continue
  target_word=covered_target(senses,translations.get(entry,set()),sense_translations)
  if target_word is None:
   counts["missing_or_conflicting_sense_coverage"]+=1;continue
  if not target_word.isalpha():counts["non_single_word_target"]+=1;continue
  result[key]=(target_word,str(entry),sorted(str(sense) if isinstance(sense,URIRef) else "anonymous-sense" for sense in senses))
  counts["single_sense" if len(senses)==1 else "all_senses_agree"]+=1
 return result,{"entry_keys":len(entries),"entries_with_target":len(translations),"senses_with_target":len(sense_translations),"single_entry_single_sense_unique_direct":counts["single_sense"],"complete_multi_sense_unique_direct":counts["all_senses_agree"],"selection":dict(counts)},relations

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
 print("DBNARY_SENSE_REGRESSION PASS")

def main():
 selftest()
 p=argparse.ArgumentParser()
 p.add_argument("--cache",type=Path,required=True);p.add_argument("--out",type=Path,required=True);p.add_argument("--download",action="store_true")
 args=p.parse_args();args.cache.mkdir(parents=True,exist_ok=True)
 sources=[];lex={};stats={};relations={}
 for lang in FILES:
  path,source=fetch(args.cache,lang,args.download)
  graph,member=core_graph(path,lang)
  source["core_member"]=member;sources.append(source)
  lex[lang],stats[lang],relations[lang]=lexical_entries(graph,lang)
  del graph
 pairs=[]
 for (es,pos),(pt,es_entry,es_senses) in sorted(lex["es"].items()):
  reverse=lex["pt-BR"].get((pt,pos))
  if reverse and reverse[0]==es:
   pairs.append({"es":es,"pt-BR":pt,"pos":pos,"es_entry":es_entry,"pt_entry":reverse[1],"es_senses":es_senses,"pt_senses":reverse[2]})
 if not lex["es"] or not lex["pt-BR"]:raise RuntimeError(f"no direct entries extracted: {stats}")
 # Keep independently attested one-way relations as evidence for
 # selecting among already eligible complete-sense WordNet targets.
 # These records alone never create a translation mapping.
 directional=[]
 for sl,tl in (("es","pt-BR"),("pt-BR","es")):
  for (lemma,pos),(target,entry,senses) in sorted(lex[sl].items()):
   directional.append({"source_language":sl,"target_language":tl,"source_lemma":lemma,"target_lemma":target,"pos":pos,"source_entry":entry,"source_senses":senses})
 relation_records=[]
 for sl,tl in (("es","pt-BR"),("pt-BR","es")):
  for (lemma,pos),targets in sorted(relations[sl].items()):
   relation_records.append({"source_language":sl,"target_language":tl,"source_lemma":lemma,"pos":pos,"targets":targets})
 out={"schema":1,"sources":sources,"stats":stats,"pairs":pairs,"directional":directional,"relations":relation_records,"method":"core direct translation; complete unique directional records, reciprocal standalone subset, and explicit relation sets for independent sense-set corroboration; no enhancement graph or inference"}
 args.out.parent.mkdir(parents=True,exist_ok=True)
 args.out.write_text(json.dumps(out,ensure_ascii=False,sort_keys=True,indent=2)+"\n",encoding="utf-8")
 print("DBNARY_DIRECT",json.dumps({"stats":stats,"reciprocal_pairs":len(pairs),"directional_records":len(directional),"relation_records":len(relation_records),"relation_edges":sum(len(x["targets"]) for x in relation_records),"by_pos":dict(collections.Counter(p["pos"] for p in pairs))},sort_keys=True))
if __name__=="__main__":main()
