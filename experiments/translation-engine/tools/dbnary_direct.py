"""Extract direct, reciprocal, single-sense lexical pairs from fixed DBnary dumps.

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
 translations=collections.defaultdict(set)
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
 result={}
 for key,ids in entries.items():
  if len(ids)!=1:continue
  entry=next(iter(ids))
  if len(set(graph.objects(entry,o.sense)))!=1:continue
  words=translations.get(entry,set())
  if len(words)!=1:continue
  target_word=next(iter(words))
  if not target_word.isalpha():continue
  result[key]=(target_word,str(entry))
 return result,{"entry_keys":len(entries),"entries_with_target":len(translations),"single_entry_single_sense_unique_direct":len(result)}

def main():
 p=argparse.ArgumentParser()
 p.add_argument("--cache",type=Path,required=True);p.add_argument("--out",type=Path,required=True);p.add_argument("--download",action="store_true")
 args=p.parse_args();args.cache.mkdir(parents=True,exist_ok=True)
 sources=[];lex={};stats={}
 for lang in FILES:
  path,source=fetch(args.cache,lang,args.download)
  graph,member=core_graph(path,lang)
  source["core_member"]=member;sources.append(source)
  lex[lang],stats[lang]=lexical_entries(graph,lang)
  del graph
 pairs=[]
 for (es,pos),(pt,es_entry) in sorted(lex["es"].items()):
  reverse=lex["pt-BR"].get((pt,pos))
  if reverse and reverse[0]==es:
   pairs.append({"es":es,"pt-BR":pt,"pos":pos,"es_entry":es_entry,"pt_entry":reverse[1]})
 if not lex["es"] or not lex["pt-BR"]:raise RuntimeError(f"no direct entries extracted: {stats}")
 out={"schema":1,"sources":sources,"stats":stats,"pairs":pairs,"method":"core direct translation, independent reciprocal single-entry single-sense unique target; no enhancement graph or inference"}
 args.out.parent.mkdir(parents=True,exist_ok=True)
 args.out.write_text(json.dumps(out,ensure_ascii=False,sort_keys=True,indent=2)+"\n",encoding="utf-8")
 print("DBNARY_DIRECT",json.dumps({"stats":stats,"reciprocal_pairs":len(pairs),"by_pos":dict(collections.Counter(p["pos"] for p in pairs))},sort_keys=True))
if __name__=="__main__":main()
